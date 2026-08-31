package com.temog.notminelegacy.mixedblessings.effect;

import java.util.List;

import com.temog.notminelegacy.mixedblessings.MixedBlessings;
import com.temog.notminelegacy.mixedblessings.registry.MixedBlessingsEffects;
import com.temog.notminelegacy.mixedblessings.registry.MixedBlessingsParticles;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.living.LivingChangeTargetEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Server-side logic for the Masquerade effect (SE-01): reshifts a Masquerade'd mob's attack
 * target to another living thing (mob or player — this is meant to represent the same illusion
 * the client-side visual scramble gives the player, just experienced as "attacking the wrong
 * thing" instead of "seeing the wrong thing") in its own POV — same view-cone-and-distance
 * definition ({@link MasqueradeConfig}) the client-side visual scramble uses — and emits the
 * swirl particle around any Masquerade'd entity. AI pathing/movement itself is untouched; only
 * the chosen target changes. If the mob's POV only contains one visible thing (i.e. nothing to
 * mistake its target for), no reshift happens — see {@link #decideScrambledTarget}. The
 * client-side model-swap illusion (player-only, since mobs have no screen to scramble) lives in
 * {@link com.temog.notminelegacy.mixedblessings.client.masquerade.MasqueradeClientState}.
 */
@Mod.EventBusSubscriber(modid = MixedBlessings.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class MasqueradeServerHandler {

    private MasqueradeServerHandler() {}

    /** Chance per re-roll that the mob simply forgets its target instead of picking a new one. */
    private static final float FORGET_CHANCE = 0.15f;
    private static final int PARTICLE_INTERVAL_TICKS = 6;

    /** Guards re-entrancy: set while this handler is itself driving mob.setTarget(...). */
    private static final ThreadLocal<Boolean> SCRAMBLING = ThreadLocal.withInitial(() -> Boolean.FALSE);

    @SubscribeEvent
    public static void onChangeTarget(LivingChangeTargetEvent event) {
        if (Boolean.TRUE.equals(SCRAMBLING.get())) return;
        if (!(event.getEntity() instanceof Mob mob)) return;
        if (mob.level().isClientSide) return;
        if (event.getNewTarget() == null) return;
        if (!mob.hasEffect(MixedBlessingsEffects.MASQUERADE.get())) return;

        ScrambleDecision decision = decideScrambledTarget(mob);
        if (!decision.changed()) return;
        LivingEntity picked = decision.target();
        // BEHAVIOR_TARGET flows into Brain.setMemory(..., Optional.of(target)) via
        // StartAttacking, which NPEs on null — only MOB_TARGET tolerates a null "forget"
        if (picked == null && event.getTargetType() != LivingChangeTargetEvent.LivingTargetType.MOB_TARGET) return;
        event.setNewTarget(picked);
    }

    @SubscribeEvent
    public static void onLivingTick(LivingEvent.LivingTickEvent event) {
        LivingEntity entity = event.getEntity();
        Level level = entity.level();
        if (level.isClientSide) return;
        if (!entity.hasEffect(MixedBlessingsEffects.MASQUERADE.get())) return;

        if (entity instanceof Mob mob && mob.getTarget() != null) {
            int amplifier = mob.getEffect(MixedBlessingsEffects.MASQUERADE.get()).getAmplifier();
            int interval = Math.max(20, 60 - 20 * amplifier);
            if ((mob.tickCount + mob.getId()) % interval == 0) {
                ScrambleDecision decision = decideScrambledTarget(mob);
                if (decision.changed()) {
                    SCRAMBLING.set(Boolean.TRUE);
                    try {
                        LivingEntity picked = decision.target();
                        mob.setTarget(picked);
                        // Brain-driven mobs (piglin, hoglin, warden, ...) ignore Mob.target and
                        // read ATTACK_TARGET memory instead; setMemory no-ops on brains without it
                        if (picked != null) {
                            mob.getBrain().setMemory(MemoryModuleType.ATTACK_TARGET, picked);
                        } else {
                            mob.getBrain().eraseMemory(MemoryModuleType.ATTACK_TARGET);
                        }
                    } finally {
                        SCRAMBLING.set(Boolean.FALSE);
                    }
                }
            }
        }

        if ((entity.tickCount + entity.getId()) % PARTICLE_INTERVAL_TICKS == 0) {
            ((ServerLevel) level).sendParticles(MixedBlessingsParticles.MASQUERADE_SWIRL.get(),
                    entity.getRandomX(0.7), entity.getRandomY(), entity.getRandomZ(0.7),
                    1, 0.0, 0.0, 0.0, 0.0);
        }
    }

    /**
     * {@code changed=false} means "leave the target exactly as vanilla/current state has it" —
     * used both when there's nothing visible to redirect to (the thresholder) and, implicitly,
     * never otherwise: once there's a legitimate pool to pick from, a decision is always made
     * (including the {@link #FORGET_CHANCE} roll, which is itself a {@code changed=true} result
     * carrying a null target).
     */
    private record ScrambleDecision(boolean changed, LivingEntity target) {
        static ScrambleDecision unchanged() {
            return new ScrambleDecision(false, null);
        }

        static ScrambleDecision of(LivingEntity target) {
            return new ScrambleDecision(true, target);
        }
    }

    private static ScrambleDecision decideScrambledTarget(Mob mob) {
        List<LivingEntity> visible = ((ServerLevel) mob.level()).getEntitiesOfClass(
                LivingEntity.class,
                mob.getBoundingBox().inflate(MasqueradeConfig.VIEW_DISTANCE),
                e -> e.isAlive() && e != mob
                        && !(e instanceof Player p && (p.isCreative() || p.isSpectator()))
                        && !(mob instanceof OwnableEntity owned && e == owned.getOwner())
                        && isInView(mob, e));

        // Thresholder: with at most one thing visible (typically just the current target
        // itself), there's nothing else to mistake it for — leave the target alone.
        if (visible.size() < 2) return ScrambleDecision.unchanged();

        if (mob.getRandom().nextFloat() < FORGET_CHANCE) return ScrambleDecision.of(null);

        return ScrambleDecision.of(visible.get(mob.getRandom().nextInt(visible.size())));
    }

    /** Approximates "in the mob's POV": within a forward-facing cone of its own look direction. */
    private static boolean isInView(Mob mob, LivingEntity target) {
        Vec3 toTarget = target.position().subtract(mob.getEyePosition());
        if (toTarget.lengthSqr() < 1.0E-6) return true;
        return toTarget.normalize().dot(mob.getViewVector(1.0f)) >= MasqueradeConfig.VIEW_COS_THRESHOLD;
    }
}
