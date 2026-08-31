package com.temog.notminelegacy.mixedblessings.mixin.client.accessor;

import net.minecraft.world.entity.LivingEntity;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(LivingEntity.class)
public interface LivingEntityAccessor {

    @Accessor("fallFlyTicks")
    void mixedblessings$setFallFlyTicks(int fallFlyTicks);

    @Accessor("swimAmount")
    float mixedblessings$getSwimAmount();

    @Accessor("swimAmount")
    void mixedblessings$setSwimAmount(float swimAmount);

    @Accessor("swimAmountO")
    float mixedblessings$getSwimAmountO();

    @Accessor("swimAmountO")
    void mixedblessings$setSwimAmountO(float swimAmountO);
}
