package com.temog.notminelegacy.mixedblessings.effect;

import net.minecraft.world.entity.Entity;

/**
 * Side-neutral geometry shared by the player outline and mob investigation paths. Visibility
 * and combat policy stay with their respective side handlers; keeping them out of this class
 * prevents a client-only dependency from leaking into dedicated-server effect handling.
 */
public final class HeightenedSensesSensePredicate {

    public static final double SENSE_RADIUS = 12.0D;
    private static final double SENSE_RADIUS_SQUARED = SENSE_RADIUS * SENSE_RADIUS;
    private static final double MOVEMENT_THRESHOLD_SQUARED = 1.0E-4D;

    private HeightenedSensesSensePredicate() {}

    public static boolean isMovingWithinRange(Entity observer, Entity candidate) {
        if (observer == candidate || observer.distanceToSqr(candidate) > SENSE_RADIUS_SQUARED) {
            return false;
        }

        double dx = candidate.getX() - candidate.xo;
        double dy = candidate.getY() - candidate.yo;
        double dz = candidate.getZ() - candidate.zo;
        return dx * dx + dy * dy + dz * dz > MOVEMENT_THRESHOLD_SQUARED;
    }

    public static boolean isWithinRange(Entity observer, Entity candidate) {
        return observer != candidate && observer.distanceToSqr(candidate) <= SENSE_RADIUS_SQUARED;
    }
}
