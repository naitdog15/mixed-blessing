package com.temog.notminelegacy.mixedblessings.effect;

import com.temog.notminelegacy.mixedblessings.MixedBlessings;
import com.temog.notminelegacy.mixedblessings.registry.MixedBlessingsEffects;
import com.temog.notminelegacy.mixedblessings.registry.MixedBlessingsParticles;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Server-side logic for the Vertigo effect (SE-02): emits the swirl particle around any
 * Vertigo'd entity and staggers Vertigo'd mobs with erratic yaw jolts, drifting impulses and
 * the occasional dropped path. Camera sway/roll for a Vertigo'd player is handled client-side.
 */
@Mod.EventBusSubscriber(modid = MixedBlessings.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class VertigoServerHandler {

    private VertigoServerHandler() {}

    private static final int PARTICLE_INTERVAL_TICKS = 6;
    private static final int STAGGER_INTERVAL_TICKS = 15;
    private static final int NAV_DROP_INTERVAL_TICKS = 40;
    private static final float NAV_DROP_CHANCE = 0.25f;

    @SubscribeEvent
    public static void onLivingTick(LivingEvent.LivingTickEvent event) {
        LivingEntity entity = event.getEntity();
        Level level = entity.level();
        if (level.isClientSide) return;
        if (!entity.hasEffect(MixedBlessingsEffects.VERTIGO.get())) return;

        if ((entity.tickCount + entity.getId()) % PARTICLE_INTERVAL_TICKS == 0) {
            ((ServerLevel) level).sendParticles(MixedBlessingsParticles.VERTIGO_SWIRL.get(),
                    entity.getRandomX(0.7), entity.getRandomY(), entity.getRandomZ(0.7),
                    1, 0.0, 0.0, 0.0, 0.0);
        }

        if (entity instanceof Mob mob && !mob.isPassenger()) {
            stagger(mob, mob.getEffect(MixedBlessingsEffects.VERTIGO.get()).getAmplifier());
        }
    }

    private static void stagger(Mob mob, int amplifier) {
        double magnitude = 1.0 + 0.5 * amplifier;

        if ((mob.tickCount + mob.getId()) % STAGGER_INTERVAL_TICKS == 0) {
            float yawJolt = (mob.getRandom().nextFloat() - 0.5f) * 80f * (float) magnitude;
            mob.setYRot(mob.getYRot() + yawJolt);
            mob.yHeadRot = mob.getYRot();
            mob.yBodyRot = mob.getYRot();

            double dx = (mob.getRandom().nextDouble() - 0.5) * 0.12 * magnitude;
            double dz = (mob.getRandom().nextDouble() - 0.5) * 0.12 * magnitude;
            mob.setDeltaMovement(mob.getDeltaMovement().add(dx, 0.0, dz));
        }

        if ((mob.tickCount + mob.getId()) % NAV_DROP_INTERVAL_TICKS == 0 && mob.getRandom().nextFloat() < NAV_DROP_CHANCE) {
            mob.getNavigation().stop();
        }
    }
}
