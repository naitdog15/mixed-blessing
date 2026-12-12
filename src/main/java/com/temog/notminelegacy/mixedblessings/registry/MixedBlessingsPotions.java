package com.temog.notminelegacy.mixedblessings.registry;

import com.temog.notminelegacy.mixedblessings.MixedBlessings;

import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class MixedBlessingsPotions {
    private MixedBlessingsPotions() {}

    public static final DeferredRegister<Potion> POTIONS =
            DeferredRegister.create(ForgeRegistries.POTIONS, MixedBlessings.MODID);

    public static final RegistryObject<Potion> MASQUERADE =
            POTIONS.register("masquerade", () -> new Potion("masquerade",
                    new MobEffectInstance(MixedBlessingsEffects.MASQUERADE.get(), 1800, 0, false, false, true)));

    public static final RegistryObject<Potion> LONG_MASQUERADE =
            POTIONS.register("long_masquerade", () -> new Potion("masquerade",
                    new MobEffectInstance(MixedBlessingsEffects.MASQUERADE.get(), 4800, 0, false, false, true)));

    public static final RegistryObject<Potion> VERTIGO =
            POTIONS.register("vertigo", () -> new Potion("vertigo",
                    new MobEffectInstance(MixedBlessingsEffects.VERTIGO.get(), 900, 0, false, false, true)));

    public static final RegistryObject<Potion> LONG_VERTIGO =
            POTIONS.register("long_vertigo", () -> new Potion("vertigo",
                    new MobEffectInstance(MixedBlessingsEffects.VERTIGO.get(), 2400, 0, false, false, true)));

    public static final RegistryObject<Potion> FREEZING =
            POTIONS.register("freezing", () -> new Potion("freezing",
                    new MobEffectInstance(MixedBlessingsEffects.FREEZING.get(), 900, 0, false, false, true)));

    public static final RegistryObject<Potion> LONG_FREEZING =
            POTIONS.register("long_freezing", () -> new Potion("freezing",
                    new MobEffectInstance(MixedBlessingsEffects.FREEZING.get(), 1800, 0, false, false, true)));

    public static void register(IEventBus bus) {
        POTIONS.register(bus);
    }
}
