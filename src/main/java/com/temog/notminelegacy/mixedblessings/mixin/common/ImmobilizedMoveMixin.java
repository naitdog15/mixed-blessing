package com.temog.notminelegacy.mixedblessings.mixin.common;

import com.temog.notminelegacy.mixedblessings.registry.MixedBlessingsEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(Entity.class)
public class ImmobilizedMoveMixin {

    // Intercept Entity.move() — the single chokepoint for all position-changing movement.
    // This catches every source: player input, mob AI, water current, leash pull, squid
    // thrust, etc. Vertical movement (gravity, vertical knockback) passes through unchanged.
    // Teleportation (setPos / teleportTo) bypasses move() entirely and is unaffected.
    @ModifyVariable(method = "move", at = @At("HEAD"), argsOnly = true)
    private Vec3 mixedblessings$blockHorizontalMove(Vec3 pos) {
        if (!(((Object)this) instanceof LivingEntity entity)) return pos;
        if (!entity.hasEffect(MixedBlessingsEffects.IMMOBILIZED.get())) return pos;
        return new Vec3(0.0, pos.y, 0.0);
    }
}
