package com.temog.notminelegacy.mixedblessings.client.event;

import com.temog.notminelegacy.mixedblessings.MixedBlessings;
import com.temog.notminelegacy.mixedblessings.client.masquerade.MasqueradeClientState;
import com.temog.notminelegacy.mixedblessings.client.masquerade.MasqueradeGlitchFx;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.event.TickEvent;

/**
 * Client-side tick events for Mixed Blessings.
 */
@Mod.EventBusSubscriber(modid = MixedBlessings.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class MixedBlessingsClientTickEvents {
    private MixedBlessingsClientTickEvents() {}

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase == TickEvent.Phase.END) {
            MasqueradeClientState.tick();
            ClientLevel level = Minecraft.getInstance().level;
            if (level != null) MasqueradeGlitchFx.tick(level);
        }
    }
}
