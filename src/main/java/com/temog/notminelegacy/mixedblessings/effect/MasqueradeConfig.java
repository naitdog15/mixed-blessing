package com.temog.notminelegacy.mixedblessings.effect;

/**
 * Shared tuning for Masquerade (SE-01), common-side so both the client-only visual scramble
 * ({@code MasqueradeClientState}) and the server-side mob retarget ({@link MasqueradeServerHandler})
 * use one "how far/how wide is a POV" definition instead of drifting apart.
 */
public final class MasqueradeConfig {

    private MasqueradeConfig() {}

    /** How far away something can be and still be a scramble/retarget candidate. */
    public static final double VIEW_DISTANCE = 32.0;

    /** Minimum dot product between look direction and direction-to-target to count as "in view". */
    public static final double VIEW_COS_THRESHOLD = 0.6;

    /** Build-time switch for both Masquerade glitch jitter and every glitch-particle emission. */
    public static final boolean GLITCH_FX_ENABLED = true;

    /** Maximum horizontal whole-entity corruption offset, scaled by the quantized intensity. */
    public static final double GLITCH_JITTER_HORIZONTAL_AMPLITUDE = 0.05;

    /** Maximum vertical whole-entity corruption offset, scaled by the quantized intensity. */
    public static final double GLITCH_JITTER_VERTICAL_AMPLITUDE = 0.015;

    /** Sliding one-second attempted-spawn budget for each glitching real entity. */
    public static final int GLITCH_PARTICLE_ENTITY_ATTEMPTS_PER_SECOND = 40;

    /** Sliding one-second attempted-spawn budget shared by every glitching entity. */
    public static final int GLITCH_PARTICLE_GLOBAL_ATTEMPTS_PER_SECOND = 480;

    /**
     * The censor bar's rendered half-width, as a fraction of the entity's SMALLEST bbox
     * dimension (not width alone) — a camera-facing billboard can present any combination of
     * the box's axes depending on view angle, so sizing off the tightest axis is what actually
     * guarantees the flash never pokes out past the model on any side.
     */
    public static final double GLITCH_BAR_HALFWIDTH_FRACTION = 0.35;
    public static final double GLITCH_BAR_MIN_HALFWIDTH = 0.05;
    public static final double GLITCH_BAR_MAX_HALFWIDTH = 0.45;

    /** Build-time switch for the additional per-body-segment jitter (independent of the FX above). */
    public static final boolean GLITCH_MODEL_PART_JITTER_ENABLED = true;

    /** Per-part corruption offset as a fraction of the entity's LARGEST bbox dimension. */
    public static final double GLITCH_MODEL_PART_JITTER_FRACTION = 0.05;

    /** Per-part vertical jitter is damped relative to horizontal, matching the lateral "slip" look. */
    public static final double GLITCH_MODEL_PART_VERTICAL_DAMPING = 0.3;
}
