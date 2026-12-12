package com.temog.notminelegacy.mixedblessings.registry;

import com.temog.notminelegacy.mixedblessings.MixedBlessings;

import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

@SuppressWarnings("null")
public final class MixedBlessingsParticles {
    private MixedBlessingsParticles() {}

    public static final DeferredRegister<ParticleType<?>> PARTICLES = DeferredRegister.create(ForgeRegistries.PARTICLE_TYPES, MixedBlessings.MODID);

    // Masquerade: swirling potion particle emitted by entities under the Masquerade effect.
    public static final RegistryObject<SimpleParticleType> MASQUERADE_SWIRL = PARTICLES.register(
        "masquerade_swirl",
        () -> new SimpleParticleType(false)
    );

    // Vertigo: swirling potion particle emitted by entities under the Vertigo effect.
    public static final RegistryObject<SimpleParticleType> VERTIGO_SWIRL = PARTICLES.register(
        "vertigo_swirl",
        () -> new SimpleParticleType(false)
    );

    // Masquerade glitch FX: one-shot pixel-burst fleck for the signal-corruption formation/dissolution windows.
    public static final RegistryObject<SimpleParticleType> GLITCH_FLECK = PARTICLES.register(
        "glitch_fleck",
        () -> new SimpleParticleType(false)
    );

    // Masquerade glitch FX: 1-tick opaque censor-bar occlusion flash for the same windows.
    public static final RegistryObject<SimpleParticleType> GLITCH_BAR = PARTICLES.register(
        "glitch_bar",
        () -> new SimpleParticleType(false)
    );

    // Freezing: snowflake shed by entities under the Freezing effect.
    public static final RegistryObject<SimpleParticleType> FREEZING = PARTICLES.register(
        "freezing",
        () -> new SimpleParticleType(false)
    );

    public static void register(IEventBus bus) {
        PARTICLES.register(bus);
    }
}
