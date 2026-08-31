package com.temog.notminelegacy.mixedblessings.mixin.client;

import com.temog.notminelegacy.mixedblessings.client.masquerade.MasqueradePoseGraft;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.SkeletonModel;
import net.minecraft.world.entity.Mob;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Mirror of {@link MasqueradeSkeletonPoseGraftMixin}: while a masquerade standin renders a real
 * zombie-family entity disguised in a skeleton-family body, overwrites the skeleton rig's arms
 * with the zombie's own reach-for-target pose, replacing whatever bow-draw/punch pose
 * {@code SkeletonModel}'s own {@code setupAnim} just computed for a bow/attack it doesn't have.
 *
 * <p>The explicit descriptor targets {@code SkeletonModel}'s own generic-erased
 * ({@code Mob}-typed, from the {@code T extends Mob & RangedAttackMob} bound) {@code setupAnim}
 * rather than the synthetic, wider-erased bridge method javac generates to satisfy
 * {@code HumanoidModel<T extends LivingEntity>}'s override.
 */
@Mixin(SkeletonModel.class)
public abstract class MasqueradeZombiePoseGraftMixin {

    @Inject(
            method = "setupAnim(Lnet/minecraft/world/entity/Mob;FFFFF)V",
            at = @At("TAIL")
    )
    private void mixedblessings$graftZombiePose(
            Mob entity, float limbSwing, float limbSwingAmount, float ageInTicks,
            float netHeadYaw, float headPitch, CallbackInfo ci) {
        if (!MasqueradePoseGraft.isCurrentStyle(MasqueradePoseGraft.AttackStyle.ZOMBIE_REACH)
                || !entity.isAggressive()) {
            return;
        }
        HumanoidModel<?> self = (HumanoidModel<?>) (Object) this;
        MasqueradePoseGraft.applyZombieReachPose(
                self.rightArm, self.leftArm, self.attackTime, ageInTicks);
    }
}
