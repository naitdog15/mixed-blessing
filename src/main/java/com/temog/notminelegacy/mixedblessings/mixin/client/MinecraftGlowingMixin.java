package com.temog.notminelegacy.mixedblessings.mixin.client;

import com.temog.notminelegacy.mixedblessings.client.HeightenedSensesClientState;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Adds only the cached Heightened Senses result to vanilla's glow decision. Returning nothing for
 * an unsensed entity preserves normal glowing, spectator outlines and any other mod's decision;
 * outline colour remains vanilla's team colour (white when the entity has no team).
 */
@Mixin(Minecraft.class)
public abstract class MinecraftGlowingMixin {

    @Inject(
            method = "shouldEntityAppearGlowing(Lnet/minecraft/world/entity/Entity;)Z",
            at = @At("HEAD"),
            cancellable = true
    )
    private void mixedblessings$showSensedEntityOutline(
            Entity entity, CallbackInfoReturnable<Boolean> cir) {
        if (HeightenedSensesClientState.isSensed(entity.getId())) {
            cir.setReturnValue(true);
        }
    }
}
