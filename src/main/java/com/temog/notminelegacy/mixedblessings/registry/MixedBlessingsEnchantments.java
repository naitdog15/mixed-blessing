package com.temog.notminelegacy.mixedblessings.registry;

import com.temog.notminelegacy.mixedblessings.MixedBlessings;
import com.temog.notminelegacy.mixedblessings.enchantment.LacerationEnchantment;
import com.temog.notminelegacy.mixedblessings.enchantment.MasqueradeAspectEnchantment;

import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/**
 * Registry for Mixed Blessings pack enchantments.
 */
public final class MixedBlessingsEnchantments {
    public static final DeferredRegister<Enchantment> ENCHANTMENTS =
        DeferredRegister.create(ForgeRegistries.ENCHANTMENTS, MixedBlessings.MODID);

    /**
     * Masquerade Aspect: melee weapon enchantment that applies Masquerade to struck targets.
     */
    public static final RegistryObject<MasqueradeAspectEnchantment> MASQUERADE_ASPECT =
        ENCHANTMENTS.register("masquerade_aspect", MasqueradeAspectEnchantment::new);

    /** Laceration: Sharpness-applicable weapon enchantment that can open a Bleeding wound. */
    public static final RegistryObject<LacerationEnchantment> LACERATION =
        ENCHANTMENTS.register("laceration", LacerationEnchantment::new);

    public static void register(IEventBus modEventBus) {
        ENCHANTMENTS.register(modEventBus);
    }

    private MixedBlessingsEnchantments() {}
}
