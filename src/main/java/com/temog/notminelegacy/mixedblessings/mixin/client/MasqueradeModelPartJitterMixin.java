package com.temog.notminelegacy.mixedblessings.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.temog.notminelegacy.mixedblessings.client.masquerade.MasqueradeClientState;
import com.temog.notminelegacy.mixedblessings.client.masquerade.MasqueradeClientState.ModelJitterContext;
import com.temog.notminelegacy.mixedblessings.effect.MasqueradeConfig;

import net.minecraft.client.model.geom.ModelPart;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Masquerade (SE-01) per-segment glitch: while {@link MasqueradeClientState#MODEL_JITTER_CONTEXT}
 * is set (only true for the duration of a jittered Masquerade dispatch — see
 * {@code MasqueradeDispatchSwapMixin}), every {@link ModelPart} of the entity being rendered gets
 * its own small, independently-directed translation before it and its cubes/children render, so
 * body segments appear to corrupt/slip separately rather than the whole model moving as one
 * rigid block. Outside that window this mixin is a single {@code ThreadLocal.get() == null} check
 * and nothing else — every other entity's model render is untouched.
 *
 * <p>Targets the vanilla, generic {@code ModelPart} class rather than any specific model, so it
 * covers every vanilla-rig renderer (humanoids, quadrupeds, etc.) for free. GeckoLib entities
 * (Naturalist bears, Mermorphs) render through {@code GeoBone}, not {@code ModelPart}, so they
 * don't get per-segment jitter — they still get the existing whole-entity jitter and particles,
 * which is an accepted, documented gap rather than a bug.
 *
 * <p>HEAD pushes an extra pose frame and translates it by this part's jitter offset; RETURN pops
 * it. Both injections independently re-read the same (unchanging, for the life of this single
 * call) ThreadLocal, so the push/pop stays balanced regardless of which internal branch of
 * {@code ModelPart.render} actually executes (invisible part, empty part, or a normal draw).
 */
@Mixin(ModelPart.class)
public abstract class MasqueradeModelPartJitterMixin {

    @Inject(
            method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;IIFFFF)V",
            at = @At("HEAD")
    )
    private void mixedblessings$jitterHead(
            PoseStack poseStack, VertexConsumer buffer, int packedLight, int packedOverlay,
            float red, float green, float blue, float alpha, CallbackInfo ci) {
        ModelJitterContext ctx = MasqueradeClientState.MODEL_JITTER_CONTEXT.get();
        if (ctx == null) return;

        poseStack.pushPose();
        float[] offset = mixedblessings$partOffset(ctx, this);
        poseStack.translate(offset[0], offset[1], offset[2]);
    }

    @Inject(
            method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;IIFFFF)V",
            at = @At("RETURN")
    )
    private void mixedblessings$jitterReturn(
            PoseStack poseStack, VertexConsumer buffer, int packedLight, int packedOverlay,
            float red, float green, float blue, float alpha, CallbackInfo ci) {
        if (MasqueradeClientState.MODEL_JITTER_CONTEXT.get() == null) return;
        poseStack.popPose();
    }

    /**
     * Deterministic per-part offset: direction is keyed by the part's own identity (stable across
     * frames for the same baked {@code ModelPart} instance) combined with the glitching entity's
     * id (so parts shared across multiple entities of one type, e.g. a cached zombie model, still
     * diverge between simultaneously-glitching entities) and the same two-tick hold used by the
     * whole-entity jitter. Magnitude is a small fraction of the entity's own current model scale,
     * so it shrinks/grows automatically for babies, differently sized species, etc.
     */
    @Unique
    private static float[] mixedblessings$partOffset(ModelJitterContext ctx, Object part) {
        if (ctx.intensity() <= 0.0F) return new float[]{0.0F, 0.0F, 0.0F};

        long hash = ((long) ctx.entityId() * 0x9E3779B97F4A7C15L)
                ^ ((long) System.identityHashCode(part) * 0xC2B2AE3D27D4EB4FL)
                ^ ctx.quantizedTick();
        hash ^= hash >>> 30;
        hash *= 0xBF58476D1CE4E5B9L;
        hash ^= hash >>> 27;
        hash *= 0x94D049BB133111EBL;
        hash ^= hash >>> 31;

        int direction = (int) (hash & 7L);
        double dx = switch (direction) {
            case 0, 4, 6 -> 1.0;
            case 1, 5, 7 -> -1.0;
            default -> 0.0;
        };
        double dz = switch (direction) {
            case 2, 4, 5 -> 1.0;
            case 3, 6, 7 -> -1.0;
            default -> 0.0;
        };
        if (dx != 0.0 && dz != 0.0) {
            dx *= 0.7071067811865476;
            dz *= 0.7071067811865476;
        }
        double dy = ((hash >>> 8) % 3L) - 1.0;

        double magnitude = ctx.referenceScale()
                * MasqueradeConfig.GLITCH_MODEL_PART_JITTER_FRACTION * ctx.intensity();
        return new float[]{
                (float) (dx * magnitude),
                (float) (dy * magnitude * MasqueradeConfig.GLITCH_MODEL_PART_VERTICAL_DAMPING),
                (float) (dz * magnitude)
        };
    }
}
