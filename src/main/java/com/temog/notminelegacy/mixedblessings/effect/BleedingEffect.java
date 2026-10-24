package com.temog.notminelegacy.mixedblessings.effect;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;

/**
 * Bleeding — a wound-floor affliction. Each application rolls a floor somewhere in the victim's
 * health pool; the effect then drains quarter-hearts (0.5 HP) down to that floor and never
 * below it. Floor storage, rolling and sync live in {@link BleedingWounds}.
 */
public class BleedingEffect extends MobEffect {

    /** Ratified ticks between drains, per amplifier (I, II, III). */
    private static final int[] INTERVAL_TICKS = { 17, 15, 13 };

    public BleedingEffect() {
        super(MobEffectCategory.HARMFUL, 0x8a0303);
    }

    @Override
    public boolean isDurationEffectTick(int duration, int amplifier) {
        return duration % interval(amplifier) == 0;
    }

    @Override
    public void applyEffectTick(LivingEntity entity, int amplifier) {
        if (entity.level().isClientSide || !entity.isAlive()) return;
        BleedingWounds.drain(entity);
    }

    private static int interval(int amplifier) {
        return INTERVAL_TICKS[Math.max(0, Math.min(amplifier, INTERVAL_TICKS.length - 1))];
    }
}
