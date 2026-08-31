package com.temog.notminelegacy.mixedblessings.client.masquerade;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.temog.notminelegacy.mixedblessings.client.masquerade.MasqueradeClientState.GlitchSnapshot;
import com.temog.notminelegacy.mixedblessings.effect.MasqueradeConfig;
import com.temog.notminelegacy.mixedblessings.registry.MixedBlessingsParticles;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Tick-driven signal-corruption particles for Masquerade's validated formation and dissolution
 * snapshots. Plain client {@code addParticle} is intentional: Minimal particle settings reject
 * the FX entirely, and particles beyond 32 blocks from the camera are also rejected, leaving the
 * jitter and existing strobe as the accepted degradation in both cases.
 */
public final class MasqueradeGlitchFx {

    private static final int TICKS_PER_SECOND = 20;
    private static final Map<Integer, ArrayDeque<Long>> ENTITY_ATTEMPT_TICKS = new HashMap<>();
    private static final ArrayDeque<Long> GLOBAL_ATTEMPT_TICKS = new ArrayDeque<>();

    private MasqueradeGlitchFx() {}

    public static void tick(ClientLevel level) {
        if (!MasqueradeConfig.GLITCH_FX_ENABLED) return;

        List<GlitchSnapshot> snapshots = MasqueradeClientState.glitchSnapshots(level);
        RandomSource random = level.random;

        // Category passes preserve the global priority when simultaneous entities contend.
        for (GlitchSnapshot snapshot : snapshots) {
            if (snapshot.hardEdgeNow()) spawnHardEdge(level, snapshot, random);
        }
        for (GlitchSnapshot snapshot : snapshots) {
            if (snapshot.flipNow() && !snapshot.hardEdgeNow()) {
                spawnFlip(level, snapshot, random);
            }
        }
        for (GlitchSnapshot snapshot : snapshots) {
            spawnAmbient(level, snapshot, random);
        }

        long cutoff = level.getGameTime() - TICKS_PER_SECOND;
        ENTITY_ATTEMPT_TICKS.entrySet().removeIf(entry -> {
            pruneAttempts(entry.getValue(), cutoff);
            return entry.getValue().isEmpty();
        });
    }

    /** Drops every sliding-window attempt counter on effect loss or a client-level change. */
    public static void reset() {
        ENTITY_ATTEMPT_TICKS.clear();
        GLOBAL_ATTEMPT_TICKS.clear();
    }

    private static void spawnAmbient(
            ClientLevel level, GlitchSnapshot snapshot, RandomSource random) {
        float expected = snapshot.intensity() * 2.0F;
        int count = (int) Math.floor(expected);
        if (random.nextFloat() < expected - count) count++;

        for (int i = 0; i < count; i++) {
            Vec3 position = viewerShellPoint(snapshot.real(), random);
            Vec3 velocity = horizontalDrift(random, 0.03, 0.01);
            addFleck(level, snapshot.real(), position, velocity);
        }
    }

    private static void spawnFlip(
            ClientLevel level, GlitchSnapshot snapshot, RandomSource random) {
        if (snapshot.intensity() >= 0.7F || random.nextFloat() < 0.3F) {
            addBar(level, snapshot.real());
        }
        int flecks = 2 + Math.round(snapshot.intensity() * 2.0F);
        for (int i = 0; i < flecks; i++) {
            Vec3 position = viewerShellPoint(snapshot.real(), random);
            Vec3 velocity = horizontalDrift(random, 0.08, 0.015);
            addFleck(level, snapshot.real(), position, velocity);
        }
    }

    private static void spawnHardEdge(
            ClientLevel level, GlitchSnapshot snapshot, RandomSource random) {
        addBar(level, snapshot.real());
        Vec3 center = snapshot.real().getBoundingBox().getCenter();
        for (int i = 0; i < 6; i++) {
            Vec3 position = viewerShellPoint(snapshot.real(), random);
            // Outward direction flattened onto the horizontal plane — a hard edge should read as
            // a lateral scatter, not a vertical pop, and it keeps the burst inside the box's own
            // footprint instead of launching flecks up past the model's height.
            Vec3 outward = new Vec3(position.x - center.x, 0.0, position.z - center.z);
            if (outward.lengthSqr() < 1.0E-6) {
                outward = new Vec3(randomBetween(random, -1.0, 1.0), 0.0,
                        randomBetween(random, -1.0, 1.0));
            }
            Vec3 velocity = outward.normalize().scale(randomBetween(random, 0.2, 0.28));
            addFleck(level, snapshot.real(), position, velocity);
        }
    }

    /** Small, mostly-horizontal drift with a much smaller, symmetric vertical component. */
    private static Vec3 horizontalDrift(RandomSource random, double horizontal, double vertical) {
        return new Vec3(randomBetween(random, -horizontal, horizontal),
                randomBetween(random, -vertical, vertical),
                randomBetween(random, -horizontal, horizontal));
    }

    /**
     * Samples a bbox face, then nudges it toward the viewer for depth survival — clamped so the
     * nudge can never push the point past the box's own bounds on any axis, keeping every spawn
     * confined to the entity's actual footprint instead of floating outside its model.
     */
    private static Vec3 viewerShellPoint(LivingEntity entity, RandomSource random) {
        AABB box = entity.getBoundingBox();
        double x = randomBetween(random, box.minX, box.maxX);
        double y = randomBetween(random, box.minY, box.maxY);
        double z = randomBetween(random, box.minZ, box.maxZ);
        Vec3 camera = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        Vec3 center = box.getCenter();
        switch (random.nextInt(3)) {
            case 0 -> x = camera.x < center.x ? box.minX : box.maxX;
            case 1 -> y = camera.y < center.y ? box.minY : box.maxY;
            default -> z = camera.z < center.z ? box.minZ : box.maxZ;
        }
        Vec3 nudged = towardCamera(new Vec3(x, y, z), randomBetween(random, 0.02, 0.08));
        return clampToBox(nudged, box);
    }

    /**
     * The 1-tick bar's half-width scales with the entity's own smallest bbox dimension (see
     * {@link MasqueradeConfig#GLITCH_BAR_HALFWIDTH_FRACTION}), clamped to a sane absolute range,
     * so the flash sits inside the model's footprint whether it's a chicken or a horse. The
     * forward nudge is a small fraction of that same half-width rather than a chunk of the box,
     * and is clamped into the box for the same containment guarantee as the flecks above.
     */
    private static void addBar(ClientLevel level, LivingEntity entity) {
        AABB box = entity.getBoundingBox();
        double minDimension = Math.min(box.getXsize(), Math.min(box.getYsize(), box.getZsize()));
        double halfWidth = Mth.clamp(minDimension * MasqueradeConfig.GLITCH_BAR_HALFWIDTH_FRACTION,
                MasqueradeConfig.GLITCH_BAR_MIN_HALFWIDTH, MasqueradeConfig.GLITCH_BAR_MAX_HALFWIDTH);
        Vec3 position = clampToBox(towardCamera(box.getCenter(), halfWidth * 0.25), box);
        if (!spendAttempt(entity.getId(), level.getGameTime())) return;
        level.addParticle(MixedBlessingsParticles.GLITCH_BAR.get(),
                position.x, position.y, position.z, halfWidth, 0.0, 0.0);
    }

    private static Vec3 clampToBox(Vec3 position, AABB box) {
        return new Vec3(
                Mth.clamp(position.x, box.minX, box.maxX),
                Mth.clamp(position.y, box.minY, box.maxY),
                Mth.clamp(position.z, box.minZ, box.maxZ));
    }

    private static void addFleck(
            ClientLevel level, LivingEntity entity, Vec3 position, Vec3 velocity) {
        if (!spendAttempt(entity.getId(), level.getGameTime())) return;
        level.addParticle(MixedBlessingsParticles.GLITCH_FLECK.get(),
                position.x, position.y, position.z, velocity.x, velocity.y, velocity.z);
    }

    private static Vec3 towardCamera(Vec3 position, double distance) {
        Vec3 camera = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        Vec3 toward = camera.subtract(position);
        if (toward.lengthSqr() < 1.0E-6) return position;
        return position.add(toward.normalize().scale(distance));
    }

    /** Counters record attempted {@code addParticle} calls; the API exposes no success result. */
    private static boolean spendAttempt(int entityId, long now) {
        long cutoff = now - TICKS_PER_SECOND;
        pruneAttempts(GLOBAL_ATTEMPT_TICKS, cutoff);
        ArrayDeque<Long> entityAttempts = ENTITY_ATTEMPT_TICKS.computeIfAbsent(
                entityId, ignored -> new ArrayDeque<>());
        pruneAttempts(entityAttempts, cutoff);

        if (entityAttempts.size() >= MasqueradeConfig.GLITCH_PARTICLE_ENTITY_ATTEMPTS_PER_SECOND
                || GLOBAL_ATTEMPT_TICKS.size()
                >= MasqueradeConfig.GLITCH_PARTICLE_GLOBAL_ATTEMPTS_PER_SECOND) {
            return false;
        }
        entityAttempts.addLast(now);
        GLOBAL_ATTEMPT_TICKS.addLast(now);
        return true;
    }

    private static void pruneAttempts(ArrayDeque<Long> attempts, long cutoff) {
        while (!attempts.isEmpty() && attempts.peekFirst() <= cutoff) {
            attempts.removeFirst();
        }
    }

    private static double randomBetween(RandomSource random, double min, double max) {
        return min + random.nextDouble() * (max - min);
    }
}
