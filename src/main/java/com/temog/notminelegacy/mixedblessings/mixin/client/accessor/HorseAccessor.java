package com.temog.notminelegacy.mixedblessings.mixin.client.accessor;

import net.minecraft.world.entity.animal.horse.Horse;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(Horse.class)
public interface HorseAccessor {

    /** Packs {@code Variant.getId() & 255 | Markings.getId() << 8 & 0xFF00} — see {@code Horse}. */
    @Invoker("setTypeVariant")
    void mixedblessings$invokeSetTypeVariant(int packedVariant);
}
