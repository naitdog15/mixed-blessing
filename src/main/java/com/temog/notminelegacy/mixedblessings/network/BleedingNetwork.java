package com.temog.notminelegacy.mixedblessings.network;

import java.util.Optional;

import com.temog.notminelegacy.mixedblessings.MixedBlessings;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

public final class BleedingNetwork {
    private static final String PROTOCOL = "2";

    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(MixedBlessings.MODID, "main"), () -> PROTOCOL, PROTOCOL::equals, PROTOCOL::equals);

    private BleedingNetwork() {}

    public static void register() {
        CHANNEL.registerMessage(0, BleedingFloorPacket.class, BleedingFloorPacket::encode,
                BleedingFloorPacket::decode, BleedingFloorPacket::handle, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }

    public static void sendTo(ServerPlayer player, BleedingFloorPacket pkt) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), pkt);
    }
}
