package com.temog.notminelegacy.mixedblessings.registry;

import com.temog.notminelegacy.mixedblessings.MixedBlessings;
import com.temog.notminelegacy.mixedblessings.effect.BleedingEffect;
import com.temog.notminelegacy.mixedblessings.effect.FreezingEffect;
import com.temog.notminelegacy.mixedblessings.effect.HeightenedSensesEffect;
import com.temog.notminelegacy.mixedblessings.effect.ImmobilizedEffect;
import com.temog.notminelegacy.mixedblessings.effect.MasqueradeEffect;
import com.temog.notminelegacy.mixedblessings.effect.VertigoEffect;

import net.minecraft.world.effect.MobEffect;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class MixedBlessingsEffects {

    public static final DeferredRegister<MobEffect> MOB_EFFECTS =
            DeferredRegister.create(ForgeRegistries.MOB_EFFECTS, MixedBlessings.MODID);

    public static final RegistryObject<MobEffect> MASQUERADE =
            MOB_EFFECTS.register("masquerade", MasqueradeEffect::new);

    public static final RegistryObject<MobEffect> VERTIGO =
            MOB_EFFECTS.register("vertigo", VertigoEffect::new);

    public static final RegistryObject<MobEffect> IMMOBILIZED =
            MOB_EFFECTS.register("immobilized", ImmobilizedEffect::new);

    public static final RegistryObject<MobEffect> HEIGHTENED_SENSES =
            MOB_EFFECTS.register("heightened_senses", HeightenedSensesEffect::new);

    public static final RegistryObject<MobEffect> BLEEDING =
            MOB_EFFECTS.register("bleeding", BleedingEffect::new);

    public static final RegistryObject<MobEffect> FREEZING =
            MOB_EFFECTS.register("freezing", FreezingEffect::new);

    public static void register(IEventBus eventBus) {
        MOB_EFFECTS.register(eventBus);
    }

    private MixedBlessingsEffects() {}
}
