package com.temog.notminelegacy.mixedblessings.mixin.common;

import com.temog.notminelegacy.mixedblessings.registry.MixedBlessingsEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(Player.class)
public class ImmobilizedPlayerTravelMixin {

    // Player.travel() overrides LivingEntity.travel(), so we must target it here directly.
    // jumpFromGround() is not overridden in Player, so the LivingEntity inject covers jumps.
    @ModifyVariable(method = "travel", at = @At("HEAD"), argsOnly = true)
    private Vec3 mixedblessings$suppressInput(Vec3 travelVector) {
        Player self = (Player)(Object)this;
        if (!self.hasEffect(MixedBlessingsEffects.IMMOBILIZED.get())) return travelVector;
        return Vec3.ZERO;
    }
}
