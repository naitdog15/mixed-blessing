package com.temog.notminelegacy.mixedblessings.mixin.client;

import com.temog.notminelegacy.mixedblessings.client.masquerade.MasqueradePoseGraft;

import net.minecraft.client.model.AbstractZombieModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.world.entity.monster.Monster;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * While a masquerade standin renders a real skeleton-family entity disguised in a zombie-family
 * body, overwrites the zombie rig's arms with the skeleton's own bow-draw/punch pose so the
 * disguise fights the way its real wearer actually fights. See {@link MasqueradePoseGraft}.
 *
 * <p>The explicit descriptor targets {@code AbstractZombieModel}'s own generic-erased
 * ({@code Monster}-typed) {@code setupAnim} rather than the synthetic, wider-erased bridge
 * method javac generates to satisfy {@code HumanoidModel<T extends LivingEntity>}'s override.
 */
@Mixin(AbstractZombieModel.class)
public abstract class MasqueradeSkeletonPoseGraftMixin {

    @Inject(
            method = "setupAnim(Lnet/minecraft/world/entity/monster/Monster;FFFFF)V",
            at = @At("TAIL")
    )
    private void mixedblessings$graftSkeletonPose(
            Monster entity, float limbSwing, float limbSwingAmount, float ageInTicks,
            float netHeadYaw, float headPitch, CallbackInfo ci) {
        if (!MasqueradePoseGraft.isCurrentStyle(MasqueradePoseGraft.AttackStyle.SKELETON_BOW)
                || !entity.isAggressive()) {
            return;
        }
        HumanoidModel<?> self = (HumanoidModel<?>) (Object) this;
        MasqueradePoseGraft.applySkeletonBowPose(
                self.head, self.rightArm, self.leftArm, entity, self.attackTime, ageInTicks);
    }
}
