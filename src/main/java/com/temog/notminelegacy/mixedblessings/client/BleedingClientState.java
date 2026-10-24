package com.temog.notminelegacy.mixedblessings.client;

import com.temog.notminelegacy.mixedblessings.MixedBlessings;
import com.temog.notminelegacy.mixedblessings.network.BleedingFloorPacket;

import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Client-thread-only mirror. Identity prevents a previous world's wound from reaching the HUD. */
@Mod.EventBusSubscriber(modid = MixedBlessings.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class BleedingClientState {
    private static BleedingFloorPacket state;

    private BleedingClientState() {}

    public static float getFloor(Player player) {
        if (state == null || state.entityId() != player.getId()
                || !state.dimension().equals(player.level().dimension().location())) return -1F;
        return state.floor();
    }

    public static void setState(BleedingFloorPacket value) {
        state = Float.isFinite(value.floor()) && value.floor() > 0F && value.amplifier() >= 0 ? value : null;
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        state = null;
    }
}
