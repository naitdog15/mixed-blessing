package com.temog.notminelegacy.mixedblessings.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.temog.notminelegacy.mixedblessings.client.masquerade.MasqueradeClientState;
import com.temog.notminelegacy.mixedblessings.client.masquerade.MasqueradeClientState.RenderDecision;
import com.temog.notminelegacy.mixedblessings.client.masquerade.MasqueradeClientState.RenderForm;
import com.temog.notminelegacy.mixedblessings.effect.MasqueradeConfig;
import com.temog.notminelegacy.mixedblessings.registry.MixedBlessingsEffects;
import com.mojang.logging.LogUtils;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

import org.slf4j.Logger;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Masquerade (SE-01) render swap: while the local player has the effect, cancels the dispatch
 * render for a swapped entity and re-dispatches its standin (see {@link MasqueradeClientState})
 * through the same dispatcher.
 *
 * <p>Interception happens at {@link EntityRenderDispatcher#render} — NOT at
 * {@code LivingEntityRenderer.render} — for two load-bearing reasons:
 * <ul>
 *   <li><b>Coverage:</b> GeckoLib renderers ({@code GeoEntityRenderer}) extend
 *       {@code EntityRenderer} directly and never pass through {@code LivingEntityRenderer},
 *       so a LivingEntityRenderer mixin can't swap Naturalist/Mermorph-style mobs at all. Every
 *       world entity render goes through the dispatcher.</li>
 *   <li><b>Isolation:</b> cancelling upstream of {@code LivingEntityRenderer.render} means the
 *       ~35 NAS/BB model-swap HEAD/RETURN mixin pairs never see the cancelled render, so their
 *       ThreadLocal model stacks stay balanced with no priority ordering games; they apply
 *       normally to the standin's own dispatch instead.</li>
 * </ul>
 *
 * <p>The nested dispatch runs on a detached copy of the top pose because dispatcher failures can
 * otherwise unbalance the shared frame stack. Projected dummies use {@code RENDERING_STANDIN};
 * true-form jitter uses the separate {@code REDISPATCHING} recursion guard so pose grafts never
 * mistake a real entity for a dummy.
 */
@Mixin(EntityRenderDispatcher.class)
public abstract class MasqueradeDispatchSwapMixin {

    @Unique
    private static final Logger MIXEDBLESSINGS$LOGGER = LogUtils.getLogger();
    @Unique
    private static boolean mixedblessings$jitterKilled;

    @Inject(
            method = "render(Lnet/minecraft/world/entity/Entity;DDDFFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At("HEAD"), cancellable = true
    )
    private void mixedblessings$renderMasqueradeStandin(
            Entity entity, double x, double y, double z, float rotationYaw, float partialTick,
            PoseStack poseStack, MultiBufferSource buffer, int packedLight, CallbackInfo ci) {
        if (MasqueradeClientState.REDISPATCHING.get() == Boolean.TRUE) return;
        if (MasqueradeClientState.RENDERING_STANDIN.get() == Boolean.TRUE) return;
        if (!(entity instanceof LivingEntity living)) return;
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || living == player) return;
        if (!player.hasEffect(MixedBlessingsEffects.MASQUERADE.get())) return;

        RenderDecision decision = MasqueradeClientState.resolveRenderDecision(living, partialTick);
        if (decision.form() == RenderForm.NO_SWAP) return;

        boolean jitter = MasqueradeConfig.GLITCH_FX_ENABLED
                && !mixedblessings$jitterKilled && decision.glitching();
        if (decision.form() == RenderForm.REAL) {
            if (!jitter) return;
            mixedblessings$redispatchReal(living, x, y, z, rotationYaw, partialTick,
                    poseStack, buffer, packedLight, decision.jitterIntensity(), ci);
            return;
        }

        LivingEntity standin = decision.standin();
        if (standin == null) return;
        double[] offset = jitter
                ? mixedblessings$jitterOffset(living, decision.jitterIntensity())
                : new double[]{0.0, 0.0, 0.0};

        Boolean previousStandin = MasqueradeClientState.RENDERING_STANDIN.get();
        MasqueradeClientState.RENDERING_STANDIN.set(Boolean.TRUE);
        MasqueradeClientState.ModelJitterContext previousModelJitter =
                MasqueradeClientState.MODEL_JITTER_CONTEXT.get();
        if (jitter && MasqueradeConfig.GLITCH_MODEL_PART_JITTER_ENABLED) {
            MasqueradeClientState.MODEL_JITTER_CONTEXT.set(
                    MasqueradeClientState.buildModelJitterContext(living, decision.jitterIntensity()));
        } else {
            MasqueradeClientState.MODEL_JITTER_CONTEXT.set(null);
        }
        try {
            ((EntityRenderDispatcher) (Object) this)
                    .render(standin, x + offset[0], y + offset[1], z + offset[2],
                            rotationYaw, partialTick, mixedblessings$detached(poseStack),
                            buffer, packedLight);
            MasqueradeClientState.noteSwapRendered(living, standin);
            ci.cancel();
        } catch (Throwable t) {
            // Fall through to the normal render; this type never swaps again this session.
            MasqueradeClientState.blacklist(standin.getType(), t);
        } finally {
            MasqueradeClientState.RENDERING_STANDIN.set(previousStandin);
            MasqueradeClientState.MODEL_JITTER_CONTEXT.set(previousModelJitter);
        }
    }

    @Unique
    private void mixedblessings$redispatchReal(
            LivingEntity living, double x, double y, double z,
            float rotationYaw, float partialTick, PoseStack poseStack,
            MultiBufferSource buffer, int packedLight, float intensity, CallbackInfo ci) {
        Boolean previousRedispatching = MasqueradeClientState.REDISPATCHING.get();
        MasqueradeClientState.REDISPATCHING.set(Boolean.TRUE);
        MasqueradeClientState.ModelJitterContext previousModelJitter =
                MasqueradeClientState.MODEL_JITTER_CONTEXT.get();
        if (MasqueradeConfig.GLITCH_MODEL_PART_JITTER_ENABLED) {
            MasqueradeClientState.MODEL_JITTER_CONTEXT.set(
                    MasqueradeClientState.buildModelJitterContext(living, intensity));
        }
        try {
            double[] offset = mixedblessings$jitterOffset(living, intensity);
            ((EntityRenderDispatcher) (Object) this)
                    .render(living, x + offset[0], y + offset[1], z + offset[2],
                            rotationYaw, partialTick, mixedblessings$detached(poseStack),
                            buffer, packedLight);
            ci.cancel();
        } catch (Throwable t) {
            // Submitted vertices are not transactional; never retry the outer vanilla dispatch.
            ci.cancel();
            if (!mixedblessings$jitterKilled) {
                mixedblessings$jitterKilled = true;
                MIXEDBLESSINGS$LOGGER.warn(
                        "[MixedBlessings] Masquerade: real-form jitter dispatch failed; jitter disabled for this session",
                        t);
            }
        } finally {
            MasqueradeClientState.REDISPATCHING.set(previousRedispatching);
            MasqueradeClientState.MODEL_JITTER_CONTEXT.set(previousModelJitter);
        }
    }

    @Unique
    private static PoseStack mixedblessings$detached(PoseStack poseStack) {
        PoseStack detached = new PoseStack();
        detached.last().pose().set(poseStack.last().pose());
        detached.last().normal().set(poseStack.last().normal());
        return detached;
    }

    /** Deterministic eight-way digital offset held by the same two-tick step as its amplitude. */
    @Unique
    private static double[] mixedblessings$jitterOffset(LivingEntity entity, float intensity) {
        long hash = ((long) entity.getId() * 0x9E3779B97F4A7C15L)
                ^ (entity.level().getGameTime() >> 1);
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
        double dy = (int) ((hash >>> 8) % 3L) - 1.0;
        return new double[]{
                dx * intensity * MasqueradeConfig.GLITCH_JITTER_HORIZONTAL_AMPLITUDE,
                dy * intensity * MasqueradeConfig.GLITCH_JITTER_VERTICAL_AMPLITUDE,
                dz * intensity * MasqueradeConfig.GLITCH_JITTER_HORIZONTAL_AMPLITUDE
        };
    }
}
