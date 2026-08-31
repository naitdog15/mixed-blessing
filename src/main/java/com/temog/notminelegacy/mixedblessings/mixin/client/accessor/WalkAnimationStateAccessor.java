package com.temog.notminelegacy.mixedblessings.mixin.client.accessor;

import net.minecraft.world.entity.WalkAnimationState;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(WalkAnimationState.class)
public interface WalkAnimationStateAccessor {

    @Accessor("position")
    void mixedblessings$setPosition(float position);

    @Accessor("speedOld")
    void mixedblessings$setSpeedOld(float speedOld);
}
