package com.temog.notminelegacy.mixedblessings.mixin.client.accessor;

import net.minecraft.world.entity.animal.Squid;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(Squid.class)
public interface SquidAccessor {

    @Accessor("xBodyRot")
    void mixedblessings$setXBodyRot(float xBodyRot);

    @Accessor("xBodyRotO")
    void mixedblessings$setXBodyRotO(float xBodyRotO);

    @Accessor("zBodyRot")
    void mixedblessings$setZBodyRot(float zBodyRot);

    @Accessor("zBodyRotO")
    void mixedblessings$setZBodyRotO(float zBodyRotO);

    @Accessor("tentacleMovement")
    void mixedblessings$setTentacleMovement(float tentacleMovement);

    @Accessor("oldTentacleMovement")
    void mixedblessings$setOldTentacleMovement(float oldTentacleMovement);

    @Accessor("tentacleAngle")
    void mixedblessings$setTentacleAngle(float tentacleAngle);

    @Accessor("oldTentacleAngle")
    void mixedblessings$setOldTentacleAngle(float oldTentacleAngle);
}
