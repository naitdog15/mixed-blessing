package com.temog.notminelegacy.mixedblessings;

import com.mojang.logging.LogUtils;
import com.temog.notminelegacy.mixedblessings.network.BleedingNetwork;
import com.temog.notminelegacy.mixedblessings.registry.MixedBlessingsBrewing;
import com.temog.notminelegacy.mixedblessings.registry.MixedBlessingsEffects;
import com.temog.notminelegacy.mixedblessings.registry.MixedBlessingsEnchantments;
import com.temog.notminelegacy.mixedblessings.registry.MixedBlessingsParticles;
import com.temog.notminelegacy.mixedblessings.registry.MixedBlessingsSounds;
import com.temog.notminelegacy.mixedblessings.registry.MixedBlessingsPotions;

import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;

/**
 * Entry point for <b>Not Mine Legacy: Mixed Blessings</b>.
 * <p>
 * Temog-pack-specific enchantments and status effects — the blessings and the
 * afflictions alike. Home of the Masquerade and Vertigo effect stacks (effects,
 * potion families, brewing recipes, swirl particles, client-side illusions) and
 * the Masquerade Aspect weapon enchantment.
 * <p>
 * Blight-tied content deliberately stays with Remnant Stars: the Blight effect,
 * the Flashguard shield enchantment, and the ritual-only Lunar Restoration.
 */
@Mod(MixedBlessings.MODID)
public class MixedBlessings {

    public static final String MODID = "mixedblessings";
    private static final Logger LOGGER = LogUtils.getLogger();

    @SuppressWarnings("removal")
    public MixedBlessings() {
        IEventBus modEventBus = FMLJavaModLoadingContext.get().getModEventBus();

        MixedBlessingsEffects.register(modEventBus);
        MixedBlessingsEnchantments.register(modEventBus);
        MixedBlessingsPotions.register(modEventBus);
        MixedBlessingsParticles.register(modEventBus);
        MixedBlessingsSounds.register(modEventBus);
        modEventBus.addListener(MixedBlessingsBrewing::registerBrewingRecipes);

        BleedingNetwork.register();

        LOGGER.info("[MixedBlessings] Initialized — pack enchantments and status effects active");
    }
}
