package com.temog.notminelegacy.mixedblessings.mixin.client.accessor;

import net.minecraft.world.entity.animal.TropicalFish;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(TropicalFish.class)
public interface TropicalFishAccessor {

    /** Packs pattern + base color + pattern color — see {@code TropicalFish#packVariant}. */
    @Invoker("setPackedVariant")
    void mixedblessings$invokeSetPackedVariant(int packedVariant);
}
