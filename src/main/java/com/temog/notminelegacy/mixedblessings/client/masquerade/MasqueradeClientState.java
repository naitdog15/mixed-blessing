package com.temog.notminelegacy.mixedblessings.client.masquerade;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import org.slf4j.Logger;
import com.mojang.logging.LogUtils;

import com.temog.notminelegacy.mixedblessings.effect.MasqueradeConfig;
import com.temog.notminelegacy.mixedblessings.registry.MixedBlessingsEffects;

/**
 * Client-only state for the Masquerade effect (SE-01): while the local player has the effect,
 * every living entity currently in the player's POV (in front of the camera, within
 * {@link MasqueradeConfig#VIEW_DISTANCE}) is paired up with another and each renders as its
 * partner's identity — same position and animation as the real entity, wearing the partner's
 * model (and skin/name for players), but keeping its own weapons, armor and combat pose where
 * the disguise's rig can display them (see {@link MasqueradeAnimationProjector} and
 * {@link MasqueradePoseGraft}). Purely visual; hitboxes, AI pathing and the actual entities are
 * untouched.
 *
 * <p>Every {@link #REBUILD_INTERVAL} ticks, newly-visible <b>unpaired</b> entities are sorted by
 * distance from the player and matched within small same-distance buckets by body-plan
 * similarity ({@link #pairScore}): closest bounding-box silhouette wins, matching humanoid rigs
 * (skeleton↔zombie) beat cross-plan swaps (skeleton↔chicken), pairs with an identical
 * {@link MasqueradeVariantProjector#visualSignature visual signature} — same type, variant/
 * color, name and baby-ness, e.g. two default white sheep (a swap that renders as no swap) —
 * are a last resort, and re-pairing last cycle's partner is penalized so identities migrate over
 * a long effect.
 *
 * <p>Pairings are not permanent: each pair lives {@link #PAIR_LIFETIME_MIN_TICKS}–
 * {@code +}{@link #PAIR_LIFETIME_JITTER_TICKS} ticks, strobe-flickers between true and false
 * form as it forms and again just before it dissolves ({@link #isFlickeredOut}), then both
 * sides drop back to their real identity and re-enter the pairing pool against whatever is in
 * range/view now. A pair still dies early if either side becomes invalid (dies, despawns, or
 * unloads client-side); see {@link #pruneInvalidPairings}.
 *
 * <p>The viewing player can also break a single side of a pairing early, on purpose: touching a
 * disguised entity's collision box, or hitting it (fist or weapon/tool), immediately reveals ITS
 * true form — see {@link #revealEntity}. Only that one entity's own pairing entry is removed;
 * its partner keeps rendering exactly as it did before (partner disguises are sourced from the
 * partner's own real type/variant data, never from the partner's current pairing state, so this
 * is naturally one-sided with no extra bookkeeping). The revealed entity is locked out of
 * re-pairing for {@link #REVEAL_LOCK_TICKS} ticks, after which — if it's still in view at that
 * moment — it re-enters the normal pairing pool and can get a new disguise again.
 */
public final class MasqueradeClientState {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final int REBUILD_INTERVAL = 100;
    private static final int MAX_SWAPPED = 32;
    /** Candidates are grouped by distance into buckets this size before being matched within it. */
    private static final int DISTANCE_BUCKET_SIZE = 4;
    /**
     * A bucket grows past {@link #DISTANCE_BUCKET_SIZE} (up to this cap) until it holds at least
     * two visually distinct entities (see {@link MasqueradeVariantProjector#visualSignature}) —
     * a same-look swap renders identically to no swap at all, so a herd of one species (or two
     * indistinguishable individuals, e.g. same-colored sheep) must reach further for something
     * that actually looks different to trade identities with.
     */
    private static final int MAX_BUCKET_SIZE = 12;

    /** How long a pairing holds before dissolving and freeing both sides to re-pair. */
    private static final int PAIR_LIFETIME_MIN_TICKS = 500;
    private static final int PAIR_LIFETIME_JITTER_TICKS = 300;
    /** Strobe windows at each end of a pairing's life: true/false form alternate every few ticks. */
    private static final int FLICKER_IN_TICKS = 12;
    private static final int FLICKER_OUT_TICKS = 30;
    /** Hold per form before toggling; raised from 3 to slow the strobe rate (was ~6.7 flips/sec). */
    private static final int FLICKER_STEP_TICKS = 4;

    /** Same-visual-signature swaps are invisible — only ever paired when a bucket holds nothing else. */
    private static final double SAME_TYPE_PENALTY = 100.0;
    /** Humanoid-rig vs non-humanoid mismatch: a skeleton should trade with a zombie, not a cow. */
    private static final double BODY_PLAN_MISMATCH_PENALTY = 2.0;
    /** Discourage (but don't forbid) re-forming exactly last cycle's pair. */
    private static final double REPEAT_PARTNER_PENALTY = 1.25;
    /** Mildly prefer armed-with-armed so gear visibly trades hands with the disguise. */
    private static final double ARMED_MISMATCH_PENALTY = 0.35;

    /** Set only while a projected dummy is being dispatched; pose-graft mixins rely on this meaning. */
    public static final ThreadLocal<Boolean> RENDERING_STANDIN = ThreadLocal.withInitial(() -> Boolean.FALSE);
    /** Separate recursion guard for a real entity being re-dispatched through the jitter path. */
    public static final ThreadLocal<Boolean> REDISPATCHING = ThreadLocal.withInitial(() -> Boolean.FALSE);

    /**
     * Set only around a jittered dispatch (standin or real-form redispatch) so the
     * {@code ModelPart} render mixin knows to apply per-segment corruption and by how much; null
     * everywhere else, including every non-glitching dispatch, so the mixin is a pure no-op there.
     */
    public static final ThreadLocal<ModelJitterContext> MODEL_JITTER_CONTEXT = new ThreadLocal<>();

    /** Per-part jitter input: which entity is glitching, how strongly, and its current model scale. */
    public record ModelJitterContext(int entityId, float intensity, double referenceScale, long quantizedTick) {}

    /**
     * Builds the per-part jitter context from the real entity's CURRENT bounding box, so the
     * effect automatically tracks whatever the model's present size is (baby scale, differently
     * sized species, etc.) rather than assuming a fixed reference.
     */
    public static ModelJitterContext buildModelJitterContext(LivingEntity real, float intensity) {
        var box = real.getBoundingBox();
        double referenceScale = Math.max(box.getXsize(), Math.max(box.getYsize(), box.getZsize()));
        long quantizedTick = real.level().getGameTime() >> 1;
        return new ModelJitterContext(real.getId(), intensity, referenceScale, quantizedTick);
    }

    public enum RenderForm { NO_SWAP, REAL, STANDIN }

    /** Validated render choice, including the two-tick-quantized window intensity used by jitter. */
    public record RenderDecision(
            RenderForm form, LivingEntity standin, boolean glitching, float jitterIntensity) {}

    /** Immutable per-tick input for the glitch particle driver. */
    public record GlitchSnapshot(
            LivingEntity real, float intensity, boolean forming, boolean flipNow,
            boolean hardEdgeNow, boolean showingReal) {}

    /** A live identity trade: who the real entity renders as, and the tick window it exists in. */
    private record Pairing(int partnerId, long formedTick, long expiryTick) {}

    /** real entity id -> its current pairing. */
    private static final Map<Integer, Pairing> PAIRINGS = new HashMap<>();
    /** real entity id -> its isolated standin dummy. */
    private static final Map<Integer, LivingEntity> DUMMIES = new HashMap<>();
    /** real entity id -> the partner its last (expired) pairing used; penalized on re-pair. */
    private static final Map<Integer, Integer> LAST_PARTNER = new HashMap<>();
    /** Types whose delegate render threw once — never swapped again this session. */
    private static final Set<EntityType<?>> BLACKLIST = new HashSet<>();

    /** How long a touch/hit-revealed entity stays out of the pairing pool before it can reshuffle. */
    private static final int REVEAL_LOCK_TICKS = 200;
    /** real entity id -> the tick its reveal lock expires; entity id is absent once unlocked. */
    private static final Map<Integer, Long> REVEAL_LOCKS = new HashMap<>();

    private static ClientLevel lastLevel;
    private static long lastRebuildBucket = Long.MIN_VALUE;
    private static int lastLoggedPairCount = -1;
    private static boolean loggedFirstSwap = false;

    private MasqueradeClientState() {}

    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        ClientLevel level = mc.level;
        if (player == null || level == null || !player.hasEffect(MixedBlessingsEffects.MASQUERADE.get())) {
            clear();
            lastLevel = level;
            return;
        }
        if (level != lastLevel) {
            clear();
            lastLevel = level;
        }

        long now = level.getGameTime();
        checkTouchReveals(player, level);
        triggerReshuffleForExpiredLocks(mc, player, level, now);

        long bucket = now / REBUILD_INTERVAL;
        if (bucket != lastRebuildBucket) {
            rebuildPairings(mc, player, level, bucket);
            lastRebuildBucket = bucket;

            if (PAIRINGS.size() != lastLoggedPairCount) {
                LOGGER.info("[MixedBlessings] Masquerade: {} model-swap pairings active",
                        PAIRINGS.size());
                lastLoggedPairCount = PAIRINGS.size();
            }
        }

    }

    /**
     * Forces {@code real} back to its true form immediately — the viewing player just touched or
     * hit it. Only {@code real}'s OWN pairing entry is removed; its partner's entry is left
     * completely untouched, so the partner keeps disguising as {@code real} exactly as before
     * (partner disguises are always sourced from the partner's own real type/variant data — see
     * {@link MasqueradeVariantProjector} — never from {@code real}'s current pairing state, so
     * this one-sided removal is naturally correct with no extra propagation needed). The old
     * partner id is stamped into {@link #LAST_PARTNER} — the same bookkeeping {@link #dissolve}
     * already does on a normal expiry — so a later reshuffle doesn't immediately re-pick the same
     * partner, and {@code real}'s cached standin dummy is dropped so a stale disguise (built for
     * the old partner) can never leak into whatever {@code real} is paired with next.
     */
    public static void revealEntity(LivingEntity real, ClientLevel level) {
        Pairing pairing = PAIRINGS.remove(real.getId());
        if (pairing == null) return;
        DUMMIES.remove(real.getId());
        LAST_PARTNER.put(real.getId(), pairing.partnerId());
        REVEAL_LOCKS.put(real.getId(), level.getGameTime() + REVEAL_LOCK_TICKS);
    }

    /**
     * Every currently-disguised entity whose real (undisguised) collision box now overlaps the
     * viewing player's own is revealed on the spot — this is deliberately keyed off the REAL
     * entity's hitbox, which is also exactly where its standin renders, so "touching the
     * disguise" and "touching the real thing" are the same event. Snapshotted before iterating
     * since {@link #revealEntity} mutates {@link #PAIRINGS} mid-pass (matches the existing
     * snapshot-before-mutate pattern in {@link #glitchSnapshots}).
     */
    private static void checkTouchReveals(LocalPlayer player, ClientLevel level) {
        if (PAIRINGS.isEmpty()) return;
        AABB playerBox = player.getBoundingBox();
        List<Integer> disguisedIds = new ArrayList<>(PAIRINGS.keySet());
        for (int id : disguisedIds) {
            if (!PAIRINGS.containsKey(id)) continue; // already revealed earlier in this same pass
            if (!(level.getEntity(id) instanceof LivingEntity real) || real.isRemoved()) continue;
            if (playerBox.intersects(real.getBoundingBox())) {
                revealEntity(real, level);
            }
        }
    }

    /**
     * At the exact moment a reveal lock's 200 ticks elapse, if that entity is in view right then,
     * immediately runs the same silhouette-matching pairing pass the periodic 100-tick rebuild
     * uses (rather than waiting for that pass's own cadence to happen to catch it) — this is the
     * literal "start a timer; if still in view, reshuffle" requirement. An entity that unlocks
     * while out of view is simply left unpaired; the normal periodic rebuild (or a later call to
     * this method, for a different entity) will pick it up whenever it does come back into view.
     */
    private static void triggerReshuffleForExpiredLocks(
            Minecraft mc, LocalPlayer player, ClientLevel level, long now) {
        if (REVEAL_LOCKS.isEmpty()) return;
        boolean anyReadyInView = false;
        Iterator<Map.Entry<Integer, Long>> it = REVEAL_LOCKS.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<Integer, Long> entry = it.next();
            if (now < entry.getValue()) continue;
            it.remove();
            if (level.getEntity(entry.getKey()) instanceof LivingEntity e && isSwappable(mc, player, e)) {
                anyReadyInView = true;
            }
        }
        if (anyReadyInView) {
            rebuildPairings(mc, player, level, now);
        }
    }

    private static boolean isRevealLocked(int id, long now) {
        Long unlockTick = REVEAL_LOCKS.get(id);
        if (unlockTick == null) return false;
        if (now >= unlockTick) {
            REVEAL_LOCKS.remove(id);
            return false;
        }
        return true;
    }

    /**
     * Resolves a pairing without conflating a valid true-form strobe tick with an invalid swap.
     * Invalid, invisible, expired, blacklisted and unconstructable pairings retain the original
     * plain-vanilla fall-through behavior.
     */
    public static RenderDecision resolveRenderDecision(LivingEntity real, float partialTick) {
        Pairing pairing = PAIRINGS.get(real.getId());
        if (pairing == null) return noSwap();
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) return noSwap();

        long now = level.getGameTime();
        if (now >= pairing.expiryTick()) {
            dissolve(real.getId(), pairing);
            return noSwap();
        }

        Entity partnerEntity = level.getEntity(pairing.partnerId());
        if (!(partnerEntity instanceof LivingEntity partner) || partner.isRemoved()) {
            PAIRINGS.remove(real.getId());
            DUMMIES.remove(real.getId());
            return noSwap();
        }
        if (real.isInvisible()) return noSwap();

        // A real-form jitter redispatch is valid only if this pairing could also render its
        // projected form. This keeps dummy-create failure and blacklist fall-through unchanged.
        LivingEntity dummy = resolveDummy(level, real.getId(), partner, true);
        if (dummy == null) return noSwap();

        GlitchWindow window = glitchWindow(now, pairing);
        float jitterIntensity = window == null ? 0.0F
                : quantizedJitterIntensity(now, pairing, window);
        if (isFlickeredOut(now, pairing)) {
            return new RenderDecision(RenderForm.REAL, null, window != null, jitterIntensity);
        }
        try {
            MasqueradeAnimationProjector.projectState(real, partner, dummy);
        } catch (Throwable t) {
            blacklist(dummy.getType(), t);
            return noSwap();
        }
        return new RenderDecision(RenderForm.STANDIN, dummy, window != null, jitterIntensity);
    }

    /**
     * Returns a detached, validated snapshot of every pairing currently inside either exact
     * glitch window. Callers never iterate the live pairing map and never re-derive lifecycle
     * edges or strobe flips.
     */
    public static List<GlitchSnapshot> glitchSnapshots(ClientLevel level) {
        long now = level.getGameTime();
        List<Integer> realIds = new ArrayList<>(PAIRINGS.keySet());
        List<GlitchSnapshot> snapshots = new ArrayList<>();
        for (int realId : realIds) {
            Pairing pairing = PAIRINGS.get(realId);
            if (pairing == null || now >= pairing.expiryTick()) continue;

            Entity realEntity = level.getEntity(realId);
            Entity partnerEntity = level.getEntity(pairing.partnerId());
            if (!(realEntity instanceof LivingEntity real) || real.isRemoved() || !real.isAlive()
                    || !(partnerEntity instanceof LivingEntity partner)
                    || partner.isRemoved() || !partner.isAlive()
                    || real.isInvisible() || BLACKLIST.contains(partner.getType())) {
                continue;
            }
            GlitchWindow window = glitchWindow(now, pairing);
            if (window == null) continue;

            // In-window snapshot FX must fall through when the projected form cannot be constructed.
            if (resolveDummy(level, realId, partner, true) == null) continue;
            boolean showingReal = isFlickeredOut(now, pairing);
            boolean flipNow = !window.hardEdgeNow()
                    && showingReal != isFlickeredOut(now - 1L, pairing);
            snapshots.add(new GlitchSnapshot(real, window.intensity(), window.forming(),
                    flipNow, window.hardEdgeNow(), showingReal));
        }
        return List.copyOf(snapshots);
    }

    private static RenderDecision noSwap() {
        return new RenderDecision(RenderForm.NO_SWAP, null, false, 0.0F);
    }

    private record GlitchWindow(float intensity, boolean forming, boolean hardEdgeNow) {}

    /** Exact expiry-exclusive formation/dissolution semantics from the H1 window table. */
    private static GlitchWindow glitchWindow(long now, Pairing pairing) {
        long age = now - pairing.formedTick();
        if (age >= 0L && age < FLICKER_IN_TICKS) {
            return new GlitchWindow((FLICKER_IN_TICKS - 1L - age)
                    / (float) (FLICKER_IN_TICKS - 1), true, age == 0L);
        }
        long remaining = pairing.expiryTick() - now;
        if (remaining >= 1L && remaining <= FLICKER_OUT_TICKS) {
            return new GlitchWindow((FLICKER_OUT_TICKS - remaining)
                    / (float) (FLICKER_OUT_TICKS - 1), false, remaining == 1L);
        }
        return null;
    }

    /** Samples amplitude at the same absolute two-tick step used by the jitter direction hash. */
    private static float quantizedJitterIntensity(
            long now, Pairing pairing, GlitchWindow currentWindow) {
        long sampledTick = (now >> 1) << 1;
        long windowStart = currentWindow.forming()
                ? pairing.formedTick() : pairing.expiryTick() - FLICKER_OUT_TICKS;
        GlitchWindow sampled = glitchWindow(Math.max(sampledTick, windowStart), pairing);
        return sampled == null ? currentWindow.intensity() : sampled.intensity();
    }

    /** Ends a pairing at end-of-life, remembering the partner so re-pairing them is penalized. */
    private static void dissolve(int realId, Pairing pairing) {
        PAIRINGS.remove(realId);
        DUMMIES.remove(realId);
        LAST_PARTNER.put(realId, pairing.partnerId());
    }

    /**
     * True on the "show the real entity" ticks of the strobe windows that open and close a
     * pairing's life. Both sides of a ring share formed/expiry ticks, so a trade visibly
     * glitches in and back out as one unit.
     */
    private static boolean isFlickeredOut(long now, Pairing pairing) {
        long age = now - pairing.formedTick();
        if (age < FLICKER_IN_TICKS) {
            return (age / FLICKER_STEP_TICKS) % 2 == 0;
        }
        long remaining = pairing.expiryTick() - now;
        if (remaining <= FLICKER_OUT_TICKS) {
            return (remaining / FLICKER_STEP_TICKS) % 2 == 0;
        }
        return false;
    }

    public static void blacklist(EntityType<?> type, Throwable cause) {
        if (BLACKLIST.add(type)) {
            LOGGER.warn("[MixedBlessings] Masquerade: standin render failed for {}; type blacklisted for this session",
                    EntityType.getKey(type), cause);
        }
        DUMMIES.entrySet().removeIf(entry -> entry.getValue().getType() == type);
    }

    /** One-shot proof (per effect application) that the full render-swap pipeline executed. */
    public static void noteSwapRendered(LivingEntity real, LivingEntity standin) {
        if (loggedFirstSwap) return;
        loggedFirstSwap = true;
        LOGGER.info("[MixedBlessings] Masquerade: model swap rendering active ({} now drawn as {})",
                EntityType.getKey(real.getType()), EntityType.getKey(standin.getType()));
    }

    public static void clear() {
        PAIRINGS.clear();
        DUMMIES.clear();
        LAST_PARTNER.clear();
        REVEAL_LOCKS.clear();
        MasqueradeGlitchFx.reset();
        lastRebuildBucket = Long.MIN_VALUE;
        lastLoggedPairCount = -1;
        loggedFirstSwap = false;
    }

    private static void rebuildPairings(Minecraft mc, LocalPlayer player, ClientLevel level, long seed) {
        long now = level.getGameTime();
        pruneInvalidPairings(level, now);

        // Bound total live pairings, not just this round's batch — expired pairs free room back
        // up over the effect's lifetime, so identities keep migrating instead of saturating.
        int room = MAX_SWAPPED - PAIRINGS.size();
        if (room < 2) return;

        List<LivingEntity> candidates = level.getEntitiesOfClass(LivingEntity.class,
                player.getBoundingBox().inflate(MasqueradeConfig.VIEW_DISTANCE),
                e -> !PAIRINGS.containsKey(e.getId()) && !isRevealLocked(e.getId(), now)
                        && isSwappable(mc, player, e));
        // Thresholder: a lone newly-visible entity has nothing to swap with yet — wait for company.
        if (candidates.size() < 2) return;

        candidates.sort(Comparator.comparingDouble(e -> e.distanceToSqr(player)));
        if (candidates.size() > room) {
            candidates = new ArrayList<>(candidates.subList(0, room));
        }

        // Distance-sorted, then similarity-matched within small buckets: every new swap trades
        // identities between two things at roughly the same range, and a lone leftover (would
        // strand itself unpaired) is folded into the previous bucket instead of being dropped.
        Random random = new Random(seed);
        int index = 0;
        while (index < candidates.size()) {
            int end = Math.min(index + DISTANCE_BUCKET_SIZE, candidates.size());
            // Grow until the bucket holds two visually distinct entities (same type AND same
            // variant/name/baby-ness — e.g. two default white sheep — swaps as "nothing
            // happened", so it's not enough for the bucket to merely span 2 EntityTypes).
            while (end < candidates.size() && end - index < MAX_BUCKET_SIZE
                    && countDistinctSignatures(candidates, index, end) < 2) {
                end++;
            }
            if (candidates.size() - end == 1) end = candidates.size();
            pairBySilhouette(candidates.subList(index, end), now, random);
            index = end;
        }
    }

    private static int countDistinctSignatures(List<LivingEntity> list, int from, int to) {
        Set<String> signatures = new HashSet<>();
        for (int i = from; i < to; i++) {
            signatures.add(MasqueradeVariantProjector.visualSignature(list.get(i)));
        }
        return signatures.size();
    }

    /**
     * Pairs a distance bucket by body-plan similarity: every unordered pair is scored by
     * {@link #pairScore} (bounding-box silhouette + humanoid-rig match, with same-visual-
     * signature and repeat-partner pairs pushed to the back), then the best-scoring mutual pairs
     * are locked greedily. An odd leftover joins the pair it matches best as a ring of three
     * rather than stranding unpaired. All members of one ring share a lifetime, so a trade
     * dissolves as a unit.
     */
    private static void pairBySilhouette(List<LivingEntity> bucket, long now, Random random) {
        int n = bucket.size();
        if (n < 2) return;

        boolean[] humanoid = new boolean[n];
        boolean[] armed = new boolean[n];
        String[] signatures = new String[n];
        for (int i = 0; i < n; i++) {
            humanoid[i] = isHumanoid(bucket.get(i));
            armed[i] = hasVisibleGear(bucket.get(i));
            signatures[i] = MasqueradeVariantProjector.visualSignature(bucket.get(i));
        }

        record Cand(int a, int b, double score) {}
        List<Cand> cands = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            for (int j = i + 1; j < n; j++) {
                cands.add(new Cand(i, j, pairScore(bucket, humanoid, armed, signatures, i, j)));
            }
        }
        cands.sort(Comparator.comparingDouble(Cand::score));

        boolean[] matched = new boolean[n];
        List<int[]> pairs = new ArrayList<>();
        for (Cand cand : cands) {
            if (matched[cand.a()] || matched[cand.b()]) continue;
            matched[cand.a()] = true;
            matched[cand.b()] = true;
            pairs.add(new int[]{cand.a(), cand.b()});
        }

        // Odd bucket: exactly one member is left unmatched — fold it into its best-fitting pair.
        int leftover = -1;
        for (int i = 0; i < n; i++) {
            if (!matched[i]) {
                leftover = i;
                break;
            }
        }
        int foldInto = -1;
        if (leftover >= 0 && !pairs.isEmpty()) {
            double best = Double.MAX_VALUE;
            for (int k = 0; k < pairs.size(); k++) {
                int[] pair = pairs.get(k);
                double d = Math.min(pairScore(bucket, humanoid, armed, signatures, leftover, pair[0]),
                        pairScore(bucket, humanoid, armed, signatures, leftover, pair[1]));
                if (d < best) {
                    best = d;
                    foldInto = k;
                }
            }
        }

        for (int k = 0; k < pairs.size(); k++) {
            int[] pair = pairs.get(k);
            long expiry = now + PAIR_LIFETIME_MIN_TICKS + random.nextInt(PAIR_LIFETIME_JITTER_TICKS);
            if (k == foldInto) {
                lockRing(now, expiry, bucket.get(pair[0]), bucket.get(pair[1]), bucket.get(leftover));
            } else {
                lockRing(now, expiry, bucket.get(pair[0]), bucket.get(pair[1]));
            }
        }
    }

    /** Lower = better match. Symmetric in {@code i}/{@code j}. */
    private static double pairScore(List<LivingEntity> bucket, boolean[] humanoid, boolean[] armed,
            String[] signatures, int i, int j) {
        LivingEntity a = bucket.get(i);
        LivingEntity b = bucket.get(j);
        double score = Math.abs(Math.log(dim(a.getBbHeight()) / dim(b.getBbHeight())))
                + Math.abs(Math.log(dim(a.getBbWidth()) / dim(b.getBbWidth())));
        // Same visual signature (type + variant/color + name + baby-ness) — not just same
        // EntityType — renders as "nothing happened" (e.g. two default white sheep).
        if (signatures[i].equals(signatures[j])) score += SAME_TYPE_PENALTY;
        if (humanoid[i] != humanoid[j]) score += BODY_PLAN_MISMATCH_PENALTY;
        if (armed[i] != armed[j]) score += ARMED_MISMATCH_PENALTY;
        if (wasLastPartner(a, b) || wasLastPartner(b, a)) score += REPEAT_PARTNER_PENALTY;
        return score;
    }

    /** Bounding boxes are trusted-but-clamped: a degenerate modded size must not produce NaN. */
    private static double dim(float value) {
        return Math.max(value, 0.05F);
    }

    private static boolean wasLastPartner(LivingEntity a, LivingEntity b) {
        Integer last = LAST_PARTNER.get(a.getId());
        return last != null && last == b.getId();
    }

    /**
     * Humanoid-rig check: players, plus anything rendered with a vanilla {@code HumanoidModel}
     * (covers vanilla zombies/skeletons/piglins and modded mobs on vanilla humanoid rigs).
     * GeckoLib humanoids fall through to the silhouette terms, which is close enough.
     */
    static boolean isHumanoid(LivingEntity e) {
        if (e instanceof Player) return true;
        EntityRenderer<?> renderer = Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(e);
        return renderer instanceof LivingEntityRenderer<?, ?> living
                && living.getModel() instanceof HumanoidModel;
    }

    private static boolean hasVisibleGear(LivingEntity e) {
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            if (!e.getItemBySlot(slot).isEmpty()) return true;
        }
        return false;
    }

    private static void lockRing(long now, long expiry, LivingEntity... ring) {
        for (int i = 0; i < ring.length; i++) {
            PAIRINGS.put(ring[i].getId(),
                    new Pairing(ring[(i + 1) % ring.length].getId(), now, expiry));
        }
    }

    /**
     * Drops any pairing that has expired (remembering the partner for the repeat penalty) or
     * where either side has died, despawned or unloaded client-side (a genuine departure) —
     * looking away from a still-loaded entity does NOT prune it, since it's still resolvable via
     * {@code level.getEntity(id)} and never re-enters this scan. Standin dummies are retained
     * only while their specific real-entity pairing survives.
     */
    private static void pruneInvalidPairings(ClientLevel level, long now) {
        PAIRINGS.entrySet().removeIf(entry -> {
            if (now >= entry.getValue().expiryTick()) {
                LAST_PARTNER.put(entry.getKey(), entry.getValue().partnerId());
                return true;
            }
            Entity real = level.getEntity(entry.getKey());
            Entity partner = level.getEntity(entry.getValue().partnerId());
            return !(real instanceof LivingEntity) || real.isRemoved()
                    || !(partner instanceof LivingEntity living) || living.isRemoved()
                    || BLACKLIST.contains(living.getType());
        });

        DUMMIES.keySet().retainAll(PAIRINGS.keySet());
        LAST_PARTNER.keySet().removeIf(id ->
                !(level.getEntity(id) instanceof LivingEntity e) || e.isRemoved());
    }

    private static boolean isSwappable(Minecraft mc, LocalPlayer player, LivingEntity e) {
        return e != player
                && !e.hasIndirectPassenger(player)
                && !player.hasIndirectPassenger(e)
                && e != mc.getCameraEntity()
                && !e.isSpectator()
                && !e.isInvisible()
                && e.deathTime <= 0
                && !(e instanceof ArmorStand)
                && !BLACKLIST.contains(e.getType())
                && isInView(player, e);
    }

    /** Approximates "on screen": within a forward-facing cone of the player's look direction. */
    private static boolean isInView(LocalPlayer player, LivingEntity e) {
        Vec3 toEntity = e.position().subtract(player.getEyePosition());
        if (toEntity.lengthSqr() < 1.0E-6) return true;
        return toEntity.normalize().dot(player.getViewVector(1.0f)) >= MasqueradeConfig.VIEW_COS_THRESHOLD;
    }

    private static LivingEntity resolveDummy(
            ClientLevel level, int realId, LivingEntity partner, boolean create) {
        EntityType<?> type = partner.getType();
        if (BLACKLIST.contains(type)) return null;

        LivingEntity dummy = DUMMIES.get(realId);
        if (dummy != null || !create) return dummy;

        if (partner instanceof AbstractClientPlayer clientPlayer) {
            dummy = new RemotePlayer(level, clientPlayer.getGameProfile());
            DUMMIES.put(realId, dummy);
            return dummy;
        }

        try {
            Entity created = type.create(level);
            if (created instanceof LivingEntity living) {
                dummy = living;
                DUMMIES.put(realId, dummy);
            } else {
                if (created != null) created.discard();
                blacklist(type, null);
            }
        } catch (Throwable t) {
            blacklist(type, t);
        }
        return dummy;
    }
}
