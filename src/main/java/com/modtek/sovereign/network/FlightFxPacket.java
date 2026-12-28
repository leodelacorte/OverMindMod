package com.modtek.sovereign.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Servidor para cliente: poeira da decolagem e do pouso, e o giro da esquiva. */
public record FlightFxPacket(int kind, int casterId, double x, double y, double z, float size) {
    /** Tamanho 1 na decolagem, 2 no pouso de impacto. */
    public static final int DUST = 0;
    /** Tamanho positivo gira para a direita, negativo para a esquerda. */
    public static final int ROLL = 1;

    public static void encode(FlightFxPacket msg, FriendlyByteBuf buf) {
        buf.writeVarInt(msg.kind);
        buf.writeVarInt(msg.casterId);
        buf.writeDouble(msg.x);
        buf.writeDouble(msg.y);
        buf.writeDouble(msg.z);
        buf.writeFloat(msg.size);
    }

    public static FlightFxPacket decode(FriendlyByteBuf buf) {
        return new FlightFxPacket(buf.readVarInt(), buf.readVarInt(),
                buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readFloat());
    }

    public static void handle(FlightFxPacket msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> com.modtek.sovereign.client.FlightEffects.accept(msg)));
        ctx.get().setPacketHandled(true);
    }
}
