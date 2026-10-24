package com.temog.notminelegacy.mixedblessings.mixin.client;

import com.temog.notminelegacy.mixedblessings.client.BleedingHudOverlay;

import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Defer the original heart pixels so transparent wound sprites cannot expose vanilla fill. */
@Mixin(Gui.class)
public abstract class BleedingHeartMixin {

    @Inject(method = "renderHearts", at = @At("HEAD"))
    private void mixedblessings$beginHearts(GuiGraphics g, Player player, int x, int y,
            int rowHeight, int regen, float maxHealth, int health, int displayHealth,
            int absorption, boolean highlight, CallbackInfo ci) {
        BleedingHudOverlay.begin(player, maxHealth, absorption);
    }

    @Inject(method = "renderHearts", at = @At("RETURN"))
    private void mixedblessings$endHearts(GuiGraphics g, Player player, int x, int y,
            int rowHeight, int regen, float maxHealth, int health, int displayHealth,
            int absorption, boolean highlight, CallbackInfo ci) {
        BleedingHudOverlay.end();
    }

    @Redirect(method = "renderHeart", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphics;blit(Lnet/minecraft/resources/ResourceLocation;IIIIII)V"))
    private void mixedblessings$captureHeart(GuiGraphics g, ResourceLocation texture,
            int x, int y, int u, int v, int width, int height) {
        BleedingHudOverlay.blit(g, texture, x, y, u, v, width, height);
    }
}
