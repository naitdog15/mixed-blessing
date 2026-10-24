package com.temog.notminelegacy.mixedblessings.network;

import java.util.function.Supplier;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

/** Server -> owning player: floor and merged amplifier, both negative when inactive. */
public record BleedingFloorPacket(int entityId, ResourceLocation dimension, float floor, int amplifier) {

    public static void encode(BleedingFloorPacket pkt, FriendlyByteBuf buf) {
        buf.writeVarInt(pkt.entityId);
        buf.writeResourceLocation(pkt.dimension);
        buf.writeFloat(pkt.floor);
        buf.writeVarInt(pkt.amplifier);
    }

    public static BleedingFloorPacket decode(FriendlyByteBuf buf) {
        return new BleedingFloorPacket(buf.readVarInt(), buf.readResourceLocation(),
                buf.readFloat(), buf.readVarInt());
    }

    public static void handle(BleedingFloorPacket pkt, Supplier<NetworkEvent.Context> ctx) {
        NetworkEvent.Context context = ctx.get();
        context.enqueueWork(() ->
                DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientHandler.handle(pkt)));
        context.setPacketHandled(true);
    }

    private static final class ClientHandler {
        private static void handle(BleedingFloorPacket pkt) {
            com.temog.notminelegacy.mixedblessings.client.BleedingClientState.setState(pkt);
        }
    }
}
