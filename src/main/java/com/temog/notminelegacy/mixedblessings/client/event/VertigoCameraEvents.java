package com.temog.notminelegacy.mixedblessings.client.event;

import com.temog.notminelegacy.mixedblessings.MixedBlessings;
import com.temog.notminelegacy.mixedblessings.registry.MixedBlessingsEffects;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ComputeFovModifierEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Vertigo (SE-02): seasick first-person camera sway/roll for the local player while afflicted.
 * Mirrors {@code CrocodileDeathRollCameraEvents}' use of {@code ViewportEvent.ComputeCameraAngles}
 * for player-own camera roll (rather than a mixin), and {@code MinecartClientEvents.CameraShake}'s
 * game-time-driven jitter formula — but ramped via {@link #rampTicks} instead of snapping on/off,
 * so the sway eases in while the effect is active and eases back out smoothly even after it expires.
 */
@Mod.EventBusSubscriber(modid = MixedBlessings.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class VertigoCameraEvents {

    private static int rampTicks = 0;
    private static int lastAmplifier = 0;

    private VertigoCameraEvents() {}

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;

        LocalPlayer player = Minecraft.getInstance().player;
        MobEffectInstance inst = player != null ? player.getEffect(MixedBlessingsEffects.VERTIGO.get()) : null;

        if (inst != null) {
            rampTicks = Math.min(60, rampTicks + 1);
            lastAmplifier = inst.getAmplifier();
        } else {
            rampTicks = Math.max(0, rampTicks - 3);
        }
    }

    @SubscribeEvent
    public static void onCameraSetup(ViewportEvent.ComputeCameraAngles event) {
        if (rampTicks == 0) return;

        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) return;

        double t = player.level().getGameTime() + event.getPartialTick();

        // May be null right after expiry — rampTicks is still decaying, so fall back to the
        // amplifier last observed while the effect was active.
        MobEffectInstance inst = player.getEffect(MixedBlessingsEffects.VERTIGO.get());
        int amplifier = inst != null ? inst.getAmplifier() : lastAmplifier;

        float amp = 1f + 0.5f * amplifier;
        float intensity = (rampTicks / 60f) * amp;
        if (inst != null && inst.getDuration() < 40) {
            intensity *= inst.getDuration() / 40f;
        }

        event.setRoll(event.getRoll() + (float) (Math.sin(t * 0.05) * 7 + Math.sin(t * 0.013 + 1.7) * 3) * intensity);
        event.setPitch(event.getPitch() + (float) (Math.sin(t * 0.041 + 0.9) * 2.5) * intensity);
        event.setYaw(event.getYaw() + (float) (Math.cos(t * 0.033) * 3.5) * intensity);
    }

    @SubscribeEvent
    public static void onComputeFov(ComputeFovModifierEvent event) {
        Player player = event.getPlayer();
        if (player.hasEffect(MixedBlessingsEffects.VERTIGO.get())) {
            float wobble = 1f + 0.05f * (float) Math.sin(System.currentTimeMillis() / 700.0) * (rampTicks / 60f);
            event.setNewFovModifier(event.getNewFovModifier() * wobble);
        }
    }
}
