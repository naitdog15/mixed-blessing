package com.temog.notminelegacy.mixedblessings.mixin.common;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * Exposes the policy already declared by a standard native target goal. Heightened Senses can
 * then ignore only line of sight while preserving the goal's target class and selector instead
 * of inventing a second, broader definition of what that mob considers hostile.
 */
@Mixin(NearestAttackableTargetGoal.class)
public interface NearestAttackableTargetGoalAccessor {

    @Accessor("targetType")
    Class<? extends LivingEntity> mixedblessings$getTargetType();

    @Accessor("targetConditions")
    TargetingConditions mixedblessings$getTargetConditions();
}
