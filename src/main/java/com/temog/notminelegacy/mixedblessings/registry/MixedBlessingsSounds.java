package com.temog.notminelegacy.mixedblessings.registry;

import com.temog.notminelegacy.mixedblessings.MixedBlessings;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

@SuppressWarnings("null")
public final class MixedBlessingsSounds {
    private MixedBlessingsSounds() {}

    public static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, MixedBlessings.MODID);

    // Freezing: played once when the effect is first applied (vanilla 26.4 mob_effects/freezing).
    public static final RegistryObject<SoundEvent> FREEZING = SOUNDS.register(
        "effect.freezing",
        () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(MixedBlessings.MODID, "effect.freezing"))
    );

    public static void register(IEventBus bus) {
        SOUNDS.register(bus);
    }
}
