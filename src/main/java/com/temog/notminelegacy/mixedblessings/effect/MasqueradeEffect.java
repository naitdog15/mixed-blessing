package com.temog.notminelegacy.mixedblessings.effect;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;

/** Masquerade — scrambles a mob's attack targeting; a player under it sees nearby entities visually swap models with each other. */
public class MasqueradeEffect extends MobEffect {

    public MasqueradeEffect() {
        super(MobEffectCategory.HARMFUL, 0xA845C8);
    }
}
