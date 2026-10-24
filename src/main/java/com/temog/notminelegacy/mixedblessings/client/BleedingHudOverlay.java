package com.temog.notminelegacy.mixedblessings.client;

import java.util.ArrayList;
import java.util.List;

import com.mojang.blaze3d.systems.RenderSystem;
import com.temog.notminelegacy.mixedblessings.MixedBlessings;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.client.gui.overlay.IGuiOverlay;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Replays vanilla heart draws with wound sprites replacing the compromised slices. Capturing the
 * actual draw positions preserves Forge's leftHeight, absorption rows, shake and regeneration.
 */
@Mod.EventBusSubscriber(modid = MixedBlessings.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class BleedingHudOverlay implements IGuiOverlay {
    private static final ResourceLocation WOUNDS =
            new ResourceLocation(MixedBlessings.MODID, "textures/gui/bleeding_hearts.png");
    private static final ResourceLocation FLASH =
            new ResourceLocation(MixedBlessings.MODID, "textures/gui/bleeding_flash.png");
    /** Vanilla icons.png full-heart u per variant row: normal, poison, wither, frozen. */
    private static final int[] FULL_HEART_U = { 52, 88, 124, 178 };
    private static final int[] QUARTER_X = { 0, 2, 5, 7, 9 };
    private static final List<HeartDraw> DRAWS = new ArrayList<>();
    private static boolean capturing;
    private static int heart;
    private static int healthHearts;
    private static float currentHealth;
    private static float floor;
    /** Sheet row: 0 normal, 1 poison, 2 wither, 3 frozen (vanilla priority: poison, wither, frozen); +4 in hardcore. */
    private static int variantRow;

    @SubscribeEvent
    public static void onFrame(RenderGuiEvent.Pre event) {
        DRAWS.clear();
        capturing = false;
    }

    public static void begin(Player player, float layoutMaxHealth, int absorption) {
        Minecraft mc = Minecraft.getInstance();
        DRAWS.clear();
        floor = BleedingClientState.getFloor(player);
        capturing = player == mc.player && mc.getCameraEntity() == player
                && !mc.options.hideGui && mc.gui instanceof ForgeGui gui && gui.shouldDrawSurvivalElements()
                && floor >= 0F && mc.getResourceManager().getResource(WOUNDS).isPresent();
        healthHearts = Mth.ceil(player.getMaxHealth() / 2F);
        heart = Mth.ceil(layoutMaxHealth / 2F) + Mth.ceil(absorption / 2F);
        currentHealth = player.getHealth();
        variantRow = player.hasEffect(MobEffects.POISON) ? 1 : player.hasEffect(MobEffects.WITHER) ? 2
                : player.isFullyFrozen() ? 3 : 0;
        if (player.level().getLevelData().isHardcore()) variantRow += 4;
        floor = Math.min(floor, player.getMaxHealth());
    }

    public static void end() {
        capturing = false;
    }

    /** Called only for Gui.renderHeart's 9x9 icon blit. Containers begin each descending heart. */
    public static void blit(GuiGraphics g, ResourceLocation texture, int x, int y,
            int u, int v, int width, int height) {
        if (!capturing) {
            g.blit(texture, x, y, u, v, width, height);
            return;
        }
        boolean container = u == 16 || u == 25;
        if (container) heart--;
        DRAWS.add(new HeartDraw(texture, x, y, u, v, heart, container));
    }

    @Override
    public void render(ForgeGui gui, GuiGraphics g, float partialTick, int width, int height) {
        if (DRAWS.isEmpty()) return;
        gui.setupOverlayRenderState(true, false);
        try {
            for (HeartDraw draw : DRAWS) {
                int cut = draw.index < 0 || draw.index >= healthHearts ? 9
                        : QUARTER_X[Mth.clamp(Math.round((floor - draw.index * 2F) * 2F), 0, 4)];
                // Preserve vanilla variants and damage highlights only on the healthy slice.
                boolean boundary = cut > 0 && cut < 9;
                int quarters = Mth.clamp(Math.round((currentHealth - draw.index * 2F) * 2F), 0, 4);
                // The boundary heart's vanilla fill is rounded to whole HP, so it disagrees with the wounded
                // slice's exact quarters; skip it and draw the healthy fill from the same quarters instead.
                if (cut > 0 && !(boundary && !draw.container)) {
                    g.blit(draw.texture, draw.x, draw.y, draw.u, draw.v, cut, 9);
                }
                if (boundary && draw.container) {
                    int fill = Math.min(cut, QUARTER_X[quarters]);
                    if (fill > 0) g.blit(draw.texture, draw.x, draw.y, FULL_HEART_U[variantRow & 3], draw.v, fill, 9);
                }
                if (cut < 9 && draw.container) {
                    int sprite = quarters >= 3 ? 0 : quarters >= 1 ? 9 : 18;
                    if (quarters == 1 || quarters == 3) {
                        int split = Math.max(cut, QUARTER_X[quarters]);
                        woundSlice(g, draw.x, draw.y, sprite, cut, split);
                        woundSlice(g, draw.x, draw.y, 18, split, 9);
                    } else {
                        woundSlice(g, draw.x, draw.y, sprite, cut, 9);
                    }
                    if (draw.u == 25) {
                        // Vanilla blink (container u=25) whitens the outline; carry it onto the wounded slice.
                        g.blit(FLASH, draw.x + cut, draw.y, cut, 0, 9 - cut, 9, 9, 9);
                    }
                }
            }
        } finally {
            DRAWS.clear();
            RenderSystem.disableBlend();
        }
    }

    private static void woundSlice(GuiGraphics g, int x, int y, int sprite, int from, int to) {
        if (to > from) g.blit(WOUNDS, x + from, y, sprite + from, variantRow * 9, to - from, 9, 27, 72);
    }

    private record HeartDraw(ResourceLocation texture, int x, int y, int u, int v,
            int index, boolean container) {}
}
