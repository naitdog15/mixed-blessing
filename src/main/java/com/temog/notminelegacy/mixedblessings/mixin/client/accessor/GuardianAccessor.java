package com.temog.notminelegacy.mixedblessings.mixin.client.accessor;

import net.minecraft.world.entity.monster.Guardian;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(Guardian.class)
public interface GuardianAccessor {

    @Accessor("clientSideTailAnimation")
    void mixedblessings$setClientSideTailAnimation(float clientSideTailAnimation);

    @Accessor("clientSideTailAnimationO")
    void mixedblessings$setClientSideTailAnimationO(float clientSideTailAnimationO);

    @Accessor("clientSideSpikesAnimation")
    void mixedblessings$setClientSideSpikesAnimation(float clientSideSpikesAnimation);

    @Accessor("clientSideSpikesAnimationO")
    void mixedblessings$setClientSideSpikesAnimationO(float clientSideSpikesAnimationO);
}
