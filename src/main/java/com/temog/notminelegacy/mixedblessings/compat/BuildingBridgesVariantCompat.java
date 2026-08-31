package com.temog.notminelegacy.mixedblessings.compat;

import com.temog.notminelegacy.buildingbridges.client.VariantCombinerHelper;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;

/**
 * Sole holder of the compile-time reference to BuildingBridges'
 * {@link VariantCombinerHelper} for the Masquerade illusion system.
 *
 * <p><b>Classload isolation contract:</b> this class must ONLY ever be touched from behind a
 * {@code ModList.get().isLoaded("buildingbridges")} check performed in a <em>different</em>
 * class (see {@code MasqueradeVariantProjector#BUILDING_BRIDGES_LOADED}). Because Java resolves
 * classes lazily, the mere existence of the import above breaks nothing — but the JVM must load
 * (and verify) this class the moment any caller references
 * {@link #projectHerdVariantTexture(LivingEntity, LivingEntity)}, and verification of a class
 * that itself hard-references {@code buildingbridges} classes commonly throws
 * {@code NoClassDefFoundError} on that first touch if BuildingBridges isn't on the classpath.
 * Keeping the gate check and this import in separate classes guarantees this class is never
 * loaded at all — not merely "never does anything harmful" — when BuildingBridges is absent,
 * since the calling class never even reaches the line that references
 * {@code BuildingBridgesVariantCompat}.
 */
public final class BuildingBridgesVariantCompat {

    private BuildingBridgesVariantCompat() {}

    /**
     * Resolves the partner's true Quark/Vanilla-Backport herd texture and forces it onto the
     * standin dummy's entity id for this frame. Mirrors what {@code VariantCombinerHelper}'s own
     * Cow/Pig/ChickenRendererMixin picks up automatically. See
     * {@code MasqueradeVariantProjector#projectVariant} for the caller-side gate.
     */
    public static void projectHerdVariantTexture(LivingEntity partner, LivingEntity dummy) {
        ResourceLocation forcedTexture = VariantCombinerHelper.getCombinedTexture(partner);
        VariantCombinerHelper.forceMasqueradeVariant(dummy.getId(), forcedTexture);
    }
}
