package com.temog.notminelegacy.mixedblessings.effect;

import java.util.Map;
import java.util.WeakHashMap;

import com.temog.notminelegacy.environment.temperature.NmlTemperature;

import net.minecraft.world.entity.LivingEntity;

/**
 * Scales Freezing by where the victim stands, using the NML thermal field (ambient climate plus
 * nearby heat and cold sources, in thermal units: snowy plains 0.0, plains 0.8, desert 2.0).
 * The result is a frost rate in frost-ticks per tick: 1.0 is the plain effect, above 1 it bites
 * harder (cold biomes, ice and snow sources), below 0 the victim thaws (hot biomes, fire, lava).
 * The thermal read happens once per {@link #SAMPLE_INTERVAL} ticks per victim (id-staggered) and is
 * cached; the ticks in between cost one map lookup. Server thread only.
 */
public final class FreezingClimate {

    private FreezingClimate() {}

    public static final int SAMPLE_INTERVAL = 10;
    public static final float MAX_RATE = 2.0F;
    public static final float MIN_RATE = -1.0F;

    private static final class State {
        float rate = 1.0F;
        float carry;
    }

    private static final Map<LivingEntity, State> STATES = new WeakHashMap<>();

    /** Frost rate for a thermal reading: 1.5 at 0.0 TU, 1.0 at 0.5, 0.0 at 1.5, clamped to [-1, 2]. */
    public static float rateForTemperature(float tu) {
        if (Float.isNaN(tu)) return 1.0F;
        return Math.max(MIN_RATE, Math.min(MAX_RATE, 1.5F - tu));
    }

    private static State state(LivingEntity entity) {
        State s = STATES.get(entity);
        boolean fresh = s == null;
        if (fresh) {
            s = new State();
            STATES.put(entity, s);
        }
        if (fresh || NmlTemperature.isSamplePhase(entity, SAMPLE_INTERVAL)) {
            s.rate = rateForTemperature(NmlTemperature.effective(entity.level(), entity.blockPosition()));
        }
        return s;
    }

    /** Current rate for this victim (resamples on its phase tick). */
    public static float rate(LivingEntity entity) {
        return state(entity).rate;
    }

    /** Whole frost ticks to apply this tick (may be negative = thaw); fractional rates accumulate. */
    public static int frostThisTick(LivingEntity entity) {
        State s = state(entity);
        s.carry += s.rate;
        int whole = (int) s.carry;
        s.carry -= whole;
        return whole;
    }
}
