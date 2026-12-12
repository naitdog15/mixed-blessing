package com.temog.notminelegacy.mixedblessings.client;

import com.temog.notminelegacy.mixedblessings.MixedBlessings;
import com.temog.notminelegacy.mixedblessings.client.particle.FreezingParticle;
import com.temog.notminelegacy.mixedblessings.client.particle.GlitchBarParticle;
import com.temog.notminelegacy.mixedblessings.client.particle.GlitchFleckParticle;
import com.temog.notminelegacy.mixedblessings.client.particle.MindSwirlParticle;
import com.temog.notminelegacy.mixedblessings.registry.MixedBlessingsParticles;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.event.RegisterParticleProvidersEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = MixedBlessings.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class MixedBlessingsClientModEvents {
    private MixedBlessingsClientModEvents() {}

    @SubscribeEvent
    public static void onRegisterParticleProviders(RegisterParticleProvidersEvent event) {
        event.registerSpriteSet(MixedBlessingsParticles.MASQUERADE_SWIRL.get(), MindSwirlParticle.Provider::new);
        event.registerSpriteSet(MixedBlessingsParticles.VERTIGO_SWIRL.get(), MindSwirlParticle.Provider::new);
        event.registerSpriteSet(MixedBlessingsParticles.FREEZING.get(), FreezingParticle.Provider::new);
        event.registerSpriteSet(MixedBlessingsParticles.GLITCH_FLECK.get(), GlitchFleckParticle.Provider::new);
        event.registerSpriteSet(MixedBlessingsParticles.GLITCH_BAR.get(), GlitchBarParticle.Provider::new);
    }

    @SubscribeEvent
    public static void onRegisterGuiOverlays(RegisterGuiOverlaysEvent event) {
        event.registerAbove(VanillaGuiOverlay.PLAYER_HEALTH.id(), "bleeding_wound", new BleedingHudOverlay());
    }
}
