package com.temog.notminelegacy.mixedblessings.effect;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;

/** Vertigo — sways and rolls a player's camera; mobs under it stagger erratically. */
public class VertigoEffect extends MobEffect {

    public VertigoEffect() {
        super(MobEffectCategory.HARMFUL, 0x58C7B6);
    }
}
