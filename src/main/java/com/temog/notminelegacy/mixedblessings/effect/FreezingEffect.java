package com.temog.notminelegacy.mixedblessings.effect;

import com.temog.notminelegacy.mixedblessings.registry.MixedBlessingsParticles;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;

/**
 * Freezing — the powder-snow chill as a status effect. Every tick it adds frost (scaled by the local temperature, see FreezingClimate) to the
 * victim (and suppresses the usual thaw), so the frost bar fills at powder-snow speed, the screen
 * frosts over, the frozen-heart row and movement penalty kick in, and once fully frozen the
 * victim takes freeze damage every two seconds (1.5x while the effect lasts). The decay
 * suppression lives in FreezingAiStepMixin; the damage bonus and immunities in FreezingHandler.
 */
public class FreezingEffect extends MobEffect {

    public static final float DAMAGE_MULTIPLIER = 1.5F;

    public FreezingEffect() {
        super(MobEffectCategory.HARMFUL, 10415854);
    }

    @Override
    public boolean isDurationEffectTick(int duration, int amplifier) {
        return true;
    }

    @Override
    public void applyEffectTick(LivingEntity entity, int amplifier) {
        if (!(entity.level() instanceof ServerLevel level) || !entity.canFreeze()) return;
        int frost = FreezingClimate.frostThisTick(entity);
        entity.setTicksFrozen(Math.max(0, Math.min(entity.getTicksRequiredToFreeze(), entity.getTicksFrozen() + frost)));
        if (FreezingClimate.rate(entity) > 0.0F && entity.tickCount % 3 == 0 && entity.getRandom().nextInt(3) == 0) {
            level.sendParticles(MixedBlessingsParticles.FREEZING.get(),
                    entity.getRandomX(0.6), entity.getRandomY(), entity.getRandomZ(0.6), 1, 0.0, 0.0, 0.0, 0.0);
        }
    }
}
