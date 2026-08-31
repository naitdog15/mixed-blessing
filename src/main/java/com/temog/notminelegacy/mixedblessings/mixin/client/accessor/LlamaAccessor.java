package com.temog.notminelegacy.mixedblessings.mixin.client.accessor;

import net.minecraft.world.entity.animal.horse.Llama;
import net.minecraft.world.item.DyeColor;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(Llama.class)
public interface LlamaAccessor {

    /** {@code Llama#setSwag} is private — only reachable normally via its carpet inventory slot. */
    @Invoker("setSwag")
    void mixedblessings$invokeSetSwag(DyeColor swag);
}
