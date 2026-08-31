package com.temog.notminelegacy.mixedblessings.mixin.client.accessor;

import net.minecraft.world.entity.Entity;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(Entity.class)
public interface EntityAccessor {

    @Accessor("wasTouchingWater")
    void mixedblessings$setWasTouchingWater(boolean wasTouchingWater);

    @Invoker("setSharedFlag")
    void mixedblessings$invokeSetSharedFlag(int flag, boolean value);
}
