package com.temog.notminelegacy.mixedblessings.mixin.common;

import com.temog.notminelegacy.mixedblessings.registry.MixedBlessingsEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntity.class)
public class ImmobilizedTravelMixin {

    // Zero the entire input vector — blocks WASD, swim-up (space in water), and AI pathfinding.
    // Gravity is applied directly to deltaMovement inside travel(), not via travelVector, so it
    // still works. External forces (knockback, water current, beam pull) live in deltaMovement
    // and are untouched — they decay naturally through friction over subsequent ticks.
    @ModifyVariable(method = "travel", at = @At("HEAD"), argsOnly = true)
    private Vec3 mixedblessings$suppressInput(Vec3 travelVector) {
        LivingEntity self = (LivingEntity)(Object)this;
        if (!self.hasEffect(MixedBlessingsEffects.IMMOBILIZED.get())) return travelVector;
        return Vec3.ZERO;
    }

    // Block ground jumps, which bypass travelVector and set deltaMovement.y directly.
    @Inject(method = "jumpFromGround", at = @At("HEAD"), cancellable = true)
    private void mixedblessings$blockJump(CallbackInfo ci) {
        LivingEntity self = (LivingEntity)(Object)this;
        if (self.hasEffect(MixedBlessingsEffects.IMMOBILIZED.get())) ci.cancel();
    }
}
