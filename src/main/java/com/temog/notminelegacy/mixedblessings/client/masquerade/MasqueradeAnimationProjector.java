package com.temog.notminelegacy.mixedblessings.client.masquerade;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

import com.mojang.logging.LogUtils;
import com.temog.notminelegacy.mixedblessings.mixin.client.accessor.EntityAccessor;
import com.temog.notminelegacy.mixedblessings.mixin.client.accessor.GuardianAccessor;
import com.temog.notminelegacy.mixedblessings.mixin.client.accessor.LivingEntityAccessor;
import com.temog.notminelegacy.mixedblessings.mixin.client.accessor.SquidAccessor;
import com.temog.notminelegacy.mixedblessings.mixin.client.accessor.WalkAnimationStateAccessor;

import net.minecraft.client.player.RemotePlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.ambient.Bat;
import net.minecraft.world.entity.animal.Squid;
import net.minecraft.world.entity.animal.camel.Camel;
import net.minecraft.world.entity.animal.frog.Frog;
import net.minecraft.world.entity.monster.Guardian;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.fml.ModList;

import org.slf4j.Logger;

/**
 * Projects one real entity's render-time animation state onto its isolated standin dummy.
 * Pose/animation/behaviour state comes from the <b>real</b> entity (the standin moves, swings
 * and burns exactly like the thing it replaces); the <b>partner</b> lends only its type (and
 * skin/profile for players) plus its own appearance data — see
 * {@link MasqueradeVariantProjector}. Weapons, armor, handedness and combat pose all travel with
 * the <b>real</b> entity across the swap — see {@link #projectEquipment} and
 * {@link MasqueradePoseGraft} — so a disguise fights the way its actual wearer fights instead of
 * however the borrowed body would.
 */
final class MasqueradeAnimationProjector {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final int FALL_FLYING_SHARED_FLAG = 7;
    private static final float PI = (float) Math.PI;
    private static final float TWO_PI = PI * 2.0F;
    private static final CitadelAnimationResetter CITADEL = CitadelAnimationResetter.create();

    private MasqueradeAnimationProjector() {}

    static void projectState(LivingEntity real, LivingEntity partner, LivingEntity dummy) {
        dummy.setPos(real.getX(), real.getY(), real.getZ());
        dummy.xo = real.xo;
        dummy.yo = real.yo;
        dummy.zo = real.zo;
        dummy.xOld = real.xOld;
        dummy.yOld = real.yOld;
        dummy.zOld = real.zOld;
        dummy.setYRot(real.getYRot());
        dummy.yRotO = real.yRotO;
        dummy.setXRot(real.getXRot());
        dummy.xRotO = real.xRotO;
        dummy.yBodyRot = real.yBodyRot;
        dummy.yBodyRotO = real.yBodyRotO;
        dummy.yHeadRot = real.yHeadRot;
        dummy.yHeadRotO = real.yHeadRotO;

        dummy.tickCount = real.tickCount;
        dummy.hurtTime = real.hurtTime;
        dummy.deathTime = real.deathTime;
        dummy.attackAnim = real.attackAnim;
        dummy.oAttackAnim = real.oAttackAnim;
        dummy.swinging = real.swinging;
        dummy.swingTime = real.swingTime;

        dummy.walkAnimation.setSpeed(real.walkAnimation.speed());
        WalkAnimationStateAccessor dummyWalk = (WalkAnimationStateAccessor) (Object) dummy.walkAnimation;
        dummyWalk.mixedblessings$setPosition(real.walkAnimation.position());
        dummyWalk.mixedblessings$setSpeedOld(real.walkAnimation.speed(0.0F));

        LivingEntityAccessor realLiving = (LivingEntityAccessor) (Object) real;
        LivingEntityAccessor dummyLiving = (LivingEntityAccessor) (Object) dummy;
        dummyLiving.mixedblessings$setFallFlyTicks(real.getFallFlyingTicks());
        dummyLiving.mixedblessings$setSwimAmount(realLiving.mixedblessings$getSwimAmount());
        dummyLiving.mixedblessings$setSwimAmountO(realLiving.mixedblessings$getSwimAmountO());

        dummy.setDeltaMovement(real.getDeltaMovement());
        ((EntityAccessor) (Object) dummy).mixedblessings$setWasTouchingWater(real.isInWater());
        dummy.setSprinting(real.isSprinting());
        ((EntityAccessor) (Object) dummy).mixedblessings$invokeSetSharedFlag(
                FALL_FLYING_SHARED_FLAG, real.isFallFlying());
        dummy.xxa = real.xxa;
        dummy.yya = real.yya;
        dummy.zza = real.zza;

        dummy.setPose(real.getPose());
        dummy.setOnGround(real.onGround());
        dummy.setRemainingFireTicks(real.getRemainingFireTicks());
        if (dummy instanceof Mob mob) {
            mob.setBaby(real.isBaby());
            Mob realMob = real instanceof Mob rm ? rm : null;
            // isAggressive + handedness both feed the disguise's combat arm pose (bow-draw,
            // zombie reach) — see MasqueradePoseGraft — so they must come from the real
            // entity's own combat state, not the borrowed identity's.
            mob.setAggressive(realMob != null && realMob.isAggressive());
            if (realMob != null) {
                mob.setLeftHanded(realMob.isLeftHanded());
            }
        }
        if (dummy instanceof RemotePlayer) {
            dummy.setShiftKeyDown(real.isCrouching());
        }

        MasqueradePoseGraft.forRender(real);
        projectEquipment(real, dummy);
        MasqueradeVariantProjector.projectVariant(partner, dummy);
        projectFrameworkState(dummy);
    }

    /**
     * The standin wears its own real entity's actual held items and armor, so gear visibly
     * travels with the disguise instead of staying behind on the borrowed identity — a real
     * armed skeleton disguised as a zombie still draws its own bow, and a real unarmed zombie
     * disguised as a skeleton stays empty-handed. Only projected when the disguise's own rig can
     * plausibly display it ({@link MasqueradeClientState#isHumanoid}) — a non-humanoid dummy
     * (e.g. a real skeleton paired with a chicken) has no item/armor layers to show it on
     * anyway. Render-only: the dummy is never added to the level or ticked, so nothing
     * gameplay-side changes hands. Reference-compared per slot so a steady loadout costs nothing
     * per frame.
     */
    private static void projectEquipment(LivingEntity real, LivingEntity dummy) {
        if (!MasqueradeClientState.isHumanoid(dummy)) return;
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            ItemStack stack = real.getItemBySlot(slot);
            if (dummy.getItemBySlot(slot) != stack) {
                dummy.setItemSlot(slot, stack);
            }
        }
    }

    private static void projectFrameworkState(LivingEntity dummy) {
        if (dummy instanceof Camel camel) {
            camel.idleAnimationState.startIfStopped(dummy.tickCount);
        } else if (dummy instanceof Frog frog) {
            frog.swimIdleAnimationState.animateWhen(
                    dummy.isInWaterOrBubble() && !dummy.walkAnimation.isMoving(), dummy.tickCount);
        }

        if (dummy instanceof Bat bat) {
            bat.setResting(false);
        } else if (dummy instanceof Squid squid) {
            projectSquidState(squid);
        } else if (dummy instanceof Guardian guardian) {
            projectGuardianState(guardian);
        }

        CITADEL.reset(dummy);
    }

    private static void projectSquidState(Squid squid) {
        SquidAccessor squidState = (SquidAccessor) (Object) squid;
        float tentacleMovement = (squid.tickCount * 0.15F) % TWO_PI;
        float tentacleAngle = 0.0F;
        if (tentacleMovement < PI) {
            float cycle = tentacleMovement / PI;
            tentacleAngle = Mth.sin(cycle * cycle * PI) * PI * 0.25F;
        }

        Vec3 movement = squid.getDeltaMovement();
        float movementInfluence = Mth.clamp((float) movement.length() * 8.0F, 0.0F, 1.0F);
        float targetPitch = movementInfluence == 0.0F
                ? 0.0F
                : -((float) Mth.atan2(movement.horizontalDistance(), movement.y)) * Mth.RAD_TO_DEG;
        float xBodyRot = Mth.clamp(Mth.wrapDegrees(targetPitch), -35.0F, 35.0F)
                * movementInfluence;
        float zBodyRot = Mth.sin(squid.tickCount * 0.075F) * 4.0F;

        squidState.mixedblessings$setXBodyRot(xBodyRot);
        squidState.mixedblessings$setXBodyRotO(xBodyRot);
        squidState.mixedblessings$setZBodyRot(zBodyRot);
        squidState.mixedblessings$setZBodyRotO(zBodyRot);
        squidState.mixedblessings$setTentacleMovement(tentacleMovement);
        squidState.mixedblessings$setOldTentacleMovement(tentacleMovement);
        squidState.mixedblessings$setTentacleAngle(tentacleAngle);
        squidState.mixedblessings$setOldTentacleAngle(tentacleAngle);
    }

    private static void projectGuardianState(Guardian guardian) {
        GuardianAccessor guardianState = (GuardianAccessor) (Object) guardian;
        float tailAnimation = guardian.tickCount * 0.25F;
        float spikesAnimation = 0.85F + Mth.sin(guardian.tickCount * 0.1F) * 0.15F;

        guardianState.mixedblessings$setClientSideTailAnimation(tailAnimation);
        guardianState.mixedblessings$setClientSideTailAnimationO(tailAnimation);
        guardianState.mixedblessings$setClientSideSpikesAnimation(spikesAnimation);
        guardianState.mixedblessings$setClientSideSpikesAnimationO(spikesAnimation);
    }

    /** Cached, optional reflection bridge; Citadel's absence or API mismatch is always harmless. */
    private static final class CitadelAnimationResetter {

        private static final CitadelAnimationResetter DISABLED =
                new CitadelAnimationResetter(null, null, null, null);

        private final Class<?> animatedEntityClass;
        private final Object noAnimation;
        private final Method setAnimation;
        private final Method setAnimationTick;
        private boolean failed;

        private CitadelAnimationResetter(
                Class<?> animatedEntityClass, Object noAnimation,
                Method setAnimation, Method setAnimationTick) {
            this.animatedEntityClass = animatedEntityClass;
            this.noAnimation = noAnimation;
            this.setAnimation = setAnimation;
            this.setAnimationTick = setAnimationTick;
        }

        private static CitadelAnimationResetter create() {
            if (!ModList.get().isLoaded("citadel")) return DISABLED;

            try {
                Class<?> animatedEntityClass = Class.forName(
                        "com.github.alexthe666.citadel.animation.IAnimatedEntity");
                Field noAnimationField = animatedEntityClass.getField("NO_ANIMATION");
                Object noAnimation = noAnimationField.get(null);
                Method setAnimation = null;
                for (Method method : animatedEntityClass.getMethods()) {
                    if (method.getName().equals("setAnimation") && method.getParameterCount() == 1) {
                        setAnimation = method;
                        break;
                    }
                }
                if (setAnimation == null) {
                    throw new NoSuchMethodException("IAnimatedEntity.setAnimation");
                }
                Method setAnimationTick = animatedEntityClass.getMethod("setAnimationTick", int.class);
                return new CitadelAnimationResetter(
                        animatedEntityClass, noAnimation, setAnimation, setAnimationTick);
            } catch (Throwable t) {
                LOGGER.warn("[MixedBlessings] Masquerade: Citadel animation projection disabled", t);
                return DISABLED;
            }
        }

        private void reset(LivingEntity dummy) {
            if (failed || animatedEntityClass == null || !animatedEntityClass.isInstance(dummy)) return;

            try {
                setAnimation.invoke(dummy, noAnimation);
                setAnimationTick.invoke(dummy, 0);
            } catch (Throwable t) {
                failed = true;
                LOGGER.warn("[MixedBlessings] Masquerade: Citadel animation projection disabled", t);
            }
        }
    }
}
