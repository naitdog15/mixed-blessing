package com.temog.notminelegacy.mixedblessings.effect;

import com.temog.notminelegacy.mixedblessings.MixedBlessings;
import com.temog.notminelegacy.mixedblessings.mixin.common.NearestAttackableTargetGoalAccessor;
import com.temog.notminelegacy.mixedblessings.registry.MixedBlessingsEffects;

import java.util.Comparator;
import java.util.Map;
import java.util.WeakHashMap;
import javax.annotation.Nullable;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NonTameRandomTargetGoal;
import net.minecraft.world.entity.ai.goal.target.TargetGoal;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.MemoryStatus;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Server-side Heightened Senses investigation for goal-driven mobs. Occluded entities are never
 * installed as attack targets: {@code MeleeAttackGoal} does not require line of sight at its hit
 * point, so doing so would permit attacks through a one-block wall. The owned state contains only
 * a sensed entity, its last known position and the navigation path created for that position.
 *
 * <p>Combat driven by {@link MemoryModuleType#ATTACK_TARGET} is deliberately excluded, as are
 * mobs with no target goal. The former need Brain memory integration and the latter have no
 * native hostility policy to preserve; this component is for goal-driven, navigation-capable
 * combat mobs rather than passive or Brain-based AI.</p>
 */
@Mod.EventBusSubscriber(modid = MixedBlessings.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class HeightenedSensesServerHandler {

    private static final int INVESTIGATE_INTERVAL_TICKS = 10;
    private static final double INVESTIGATE_SPEED_MODIFIER = 0.85D;
    private static final TargetingConditions SENSE_TARGETING =
            TargetingConditions.forCombat()
                    .range(HeightenedSensesSensePredicate.SENSE_RADIUS)
                    .ignoreLineOfSight();
    private static final Map<Mob, Investigation> INVESTIGATIONS = new WeakHashMap<>();

    private HeightenedSensesServerHandler() {}

    @SubscribeEvent
    public static void onLivingTick(LivingEvent.LivingTickEvent event) {
        if (!(event.getEntity() instanceof Mob mob) || mob.level().isClientSide) {
            return;
        }

        Investigation investigation = INVESTIGATIONS.get(mob);
        if (!mob.hasEffect(MixedBlessingsEffects.HEIGHTENED_SENSES.get())
                || !isSupportedGoalDrivenMob(mob)) {
            release(mob, investigation);
            return;
        }

        // A target installed by vanilla or another feature always wins. This handler never owns,
        // replaces or clears Mob.target.
        if (mob.getTarget() != null) {
            release(mob, investigation);
            return;
        }

        if (investigation != null) {
            LivingEntity sensed = investigation.sensedEntity;
            if (!isStillValid(mob, sensed) || mob.getSensing().hasLineOfSight(sensed)) {
                release(mob, investigation);
                return;
            }

            if (isInvestigationTick(mob)) {
                if (!passesNativeCombatPolicy(mob, sensed)) {
                    release(mob, investigation);
                    return;
                }

                // Movement discovers or refreshes a position, but stopping does not cancel an
                // investigation: the mob continues toward the last position it sensed.
                if (HeightenedSensesSensePredicate.isMovingWithinRange(mob, sensed)) {
                    investigation.lastKnownPosition = sensed.position();
                }
                moveToLastKnownPosition(mob, investigation);
            }
            return;
        }

        if (!isInvestigationTick(mob)) {
            return;
        }

        LivingEntity sensed = findSensedCandidate(mob);
        if (sensed == null) {
            return;
        }

        Investigation started = new Investigation(sensed, sensed.position());
        if (moveToLastKnownPosition(mob, started)) {
            INVESTIGATIONS.put(mob, started);
        }
    }

    private static boolean isInvestigationTick(Mob mob) {
        return (mob.tickCount + mob.getId()) % INVESTIGATE_INTERVAL_TICKS == 0;
    }

    private static boolean isSupportedGoalDrivenMob(Mob mob) {
        if (mob.getBrain().checkMemory(MemoryModuleType.ATTACK_TARGET, MemoryStatus.REGISTERED)) {
            return false;
        }
        return mob.targetSelector.getAvailableGoals().stream()
                .map(wrapped -> wrapped.getGoal())
                .anyMatch(TargetGoal.class::isInstance);
    }

    @Nullable
    private static LivingEntity findSensedCandidate(Mob mob) {
        return mob.level().getEntitiesOfClass(LivingEntity.class,
                        mob.getBoundingBox().inflate(HeightenedSensesSensePredicate.SENSE_RADIUS),
                        candidate -> candidate.isAlive()
                                && HeightenedSensesSensePredicate.isMovingWithinRange(mob, candidate)
                                && passesNativeCombatPolicy(mob, candidate)
                                && !mob.getSensing().hasLineOfSight(candidate))
                .stream()
                .min(Comparator.comparingDouble(mob::distanceToSqr))
                .orElse(null);
    }

    private static boolean isStillValid(Mob mob, LivingEntity sensed) {
        return sensed.isAlive()
                && !sensed.isRemoved()
                && sensed.level() == mob.level()
                && HeightenedSensesSensePredicate.isWithinRange(mob, sensed);
    }

    private static boolean passesNativeCombatPolicy(Mob mob, LivingEntity candidate) {
        if (!SENSE_TARGETING.test(mob, candidate)) {
            return false;
        }
        if (candidate instanceof Player player && (player.isCreative() || player.isSpectator())) {
            return false;
        }
        if (mob instanceof OwnableEntity ownable && candidate == ownable.getOwner()) {
            return false;
        }
        if (mob.isAlliedTo(candidate)) {
            return false;
        }

        return matchesReactiveTarget(mob, candidate) || matchesStandardNearestTargetGoal(mob, candidate);
    }

    private static boolean matchesReactiveTarget(Mob mob, LivingEntity candidate) {
        if (candidate == mob.getLastHurtByMob()) {
            return true;
        }
        if (mob instanceof OwnableEntity ownable) {
            LivingEntity owner = ownable.getOwner();
            return owner != null
                    && (candidate == owner.getLastHurtByMob() || candidate == owner.getLastHurtMob());
        }
        return false;
    }

    private static boolean matchesStandardNearestTargetGoal(Mob mob, LivingEntity candidate) {
        for (var wrapped : mob.targetSelector.getAvailableGoals()) {
            Goal goal = wrapped.getGoal();
            if (!(goal instanceof NearestAttackableTargetGoal<?> nearestGoal)) {
                continue;
            }

            // Stateful subclasses (daylight-only spiders, Johnny vindicators, defensive shulkers,
            // and similar policies) keep gates in canUse(), outside their TargetingConditions.
            // Calling canUse() here would perform a second, state-mutating target search, while
            // ignoring it could invent aggression. Stay conservative: standard declared policy
            // plus the one tame-aware variant whose separate gate can be reproduced exactly.
            if (goal.getClass() != NearestAttackableTargetGoal.class
                    && !(goal instanceof NonTameRandomTargetGoal<?>)) {
                continue;
            }
            if (goal instanceof NonTameRandomTargetGoal<?> && mob instanceof TamableAnimal tamable
                    && tamable.isTame()) {
                continue;
            }

            NearestAttackableTargetGoalAccessor accessor =
                    (NearestAttackableTargetGoalAccessor) nearestGoal;
            if (!accessor.mixedblessings$getTargetType().isInstance(candidate)) {
                continue;
            }

            TargetingConditions nativePolicy = accessor.mixedblessings$getTargetConditions()
                    .copy()
                    .range(HeightenedSensesSensePredicate.SENSE_RADIUS)
                    .ignoreLineOfSight();
            if (nativePolicy.test(mob, candidate)) {
                return true;
            }
        }
        return false;
    }

    private static boolean moveToLastKnownPosition(Mob mob, Investigation investigation) {
        Vec3 position = investigation.lastKnownPosition;
        PathNavigation navigation = mob.getNavigation();
        if (!navigation.moveTo(position.x, position.y, position.z, INVESTIGATE_SPEED_MODIFIER)) {
            investigation.ownedPath = null;
            return false;
        }
        investigation.ownedPath = navigation.getPath();
        return investigation.ownedPath != null;
    }

    private static void release(Mob mob, @Nullable Investigation investigation) {
        if (investigation == null) {
            return;
        }
        INVESTIGATIONS.remove(mob);

        PathNavigation navigation = mob.getNavigation();
        if (investigation.ownedPath != null && navigation.getPath() == investigation.ownedPath) {
            navigation.stop();
        }
    }

    private static final class Investigation {
        private final LivingEntity sensedEntity;
        private Vec3 lastKnownPosition;
        @Nullable
        private Path ownedPath;

        private Investigation(LivingEntity sensedEntity, Vec3 lastKnownPosition) {
            this.sensedEntity = sensedEntity;
            this.lastKnownPosition = lastKnownPosition;
        }
    }
}
