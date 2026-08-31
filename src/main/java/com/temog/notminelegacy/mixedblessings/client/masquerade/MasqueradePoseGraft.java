package com.temog.notminelegacy.mixedblessings.client.masquerade;

import net.minecraft.client.model.AnimationUtils;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.AbstractSkeleton;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.Items;

/**
 * Grafts a masquerade standin's <b>real</b> entity's native attack pose onto whatever rig the
 * disguise happens to be wearing, for the two vanilla humanoid families whose attack poses are
 * hardcoded per model class rather than driven by the generic {@code attackAnim}/{@code
 * swingTime} state that {@link MasqueradeAnimationProjector} already mirrors for free:
 * zombie-family "reach for target" ({@code AnimationUtils.animateZombieArms}) and skeleton-
 * family bow-draw/punch ({@code SkeletonModel}). Without this, a real bow-wielding skeleton
 * disguised as a zombie would just show the zombie's own perpetual reach pose (no visible aim),
 * and a real zombie disguised as a skeleton would draw a bow it never had.
 *
 * <p>Every other humanoid pairing (villagers, piglins, players, illagers…) already gets a
 * correct generic melee swing for free via the mirrored attack-swing state, so grafting is
 * scoped to just these two families rather than hand-modelling every mob's bespoke pose.
 *
 * <p>{@link #forRender} records which style the entity currently being turned into a standin
 * needs; the two pose-graft mixins ({@code MasqueradeSkeletonPoseGraftMixin} and
 * {@code MasqueradeZombiePoseGraftMixin}) consult {@link #isCurrentStyle} from inside the
 * disguise model's own {@code setupAnim}, gated on {@link MasqueradeClientState#RENDERING_STANDIN}
 * so a normal (non-disguised) skeleton or zombie rendering through the very same model classes
 * is never affected.
 */
public final class MasqueradePoseGraft {

    private static final ThreadLocal<AttackStyle> CURRENT_STYLE =
            ThreadLocal.withInitial(() -> AttackStyle.DEFAULT);

    public enum AttackStyle { DEFAULT, ZOMBIE_REACH, SKELETON_BOW }

    private MasqueradePoseGraft() {}

    /** Called once per standin, right before its render dispatch, from {@link MasqueradeAnimationProjector}. */
    static void forRender(LivingEntity real) {
        CURRENT_STYLE.set(styleOf(real));
    }

    private static AttackStyle styleOf(LivingEntity real) {
        if (real instanceof AbstractSkeleton) return AttackStyle.SKELETON_BOW;
        if (real instanceof Zombie) return AttackStyle.ZOMBIE_REACH;
        return AttackStyle.DEFAULT;
    }

    /** True only while a standin is actually being rendered and it wants this style grafted in. */
    public static boolean isCurrentStyle(AttackStyle style) {
        return MasqueradeClientState.RENDERING_STANDIN.get() == Boolean.TRUE
                && CURRENT_STYLE.get() == style;
    }

    /**
     * Skeleton's own bow-draw (holding {@code Items.BOW}) / punch (otherwise) pose, lifted
     * directly from {@code SkeletonModel}'s {@code prepareMobModel}/{@code setupAnim} math and
     * applied onto whatever rig is currently rendering. Caller must already have confirmed the
     * entity is aggressive — matches {@code SkeletonModel}'s own gating exactly.
     */
    public static void applySkeletonBowPose(
            ModelPart head, ModelPart rightArm, ModelPart leftArm,
            Mob entity, float attackTime, float ageInTicks) {
        if (entity.getMainHandItem().is(Items.BOW)) {
            if (entity.getMainArm() == HumanoidArm.RIGHT) {
                rightArm.yRot = -0.1F + head.yRot;
                leftArm.yRot = 0.1F + head.yRot + 0.4F;
            } else {
                rightArm.yRot = -0.1F + head.yRot - 0.4F;
                leftArm.yRot = 0.1F + head.yRot;
            }
            rightArm.xRot = (-(float) Math.PI / 2F) + head.xRot;
            leftArm.xRot = (-(float) Math.PI / 2F) + head.xRot;
        } else {
            float f = Mth.sin(attackTime * (float) Math.PI);
            float f1 = Mth.sin((1.0F - (1.0F - attackTime) * (1.0F - attackTime)) * (float) Math.PI);
            rightArm.zRot = 0.0F;
            leftArm.zRot = 0.0F;
            rightArm.yRot = -(0.1F - f * 0.6F);
            leftArm.yRot = 0.1F - f * 0.6F;
            rightArm.xRot = (-(float) Math.PI / 2F) - (f * 1.2F - f1 * 0.4F);
            leftArm.xRot = (-(float) Math.PI / 2F) - (f * 1.2F - f1 * 0.4F);
            AnimationUtils.bobArms(rightArm, leftArm, ageInTicks);
        }
    }

    /**
     * Zombie's own reach-for-target pose — just the vanilla utility, already public and exact.
     * Caller must already have confirmed the entity is aggressive.
     */
    public static void applyZombieReachPose(
            ModelPart rightArm, ModelPart leftArm, float attackTime, float ageInTicks) {
        AnimationUtils.animateZombieArms(leftArm, rightArm, true, attackTime, ageInTicks);
    }
}
