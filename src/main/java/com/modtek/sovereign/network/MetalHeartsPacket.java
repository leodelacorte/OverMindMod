package com.modtek.sovereign.network;

import com.modtek.sovereign.client.MetalHeartsHud;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Servidor para o dono: quanto de vida de metal ele tem agora e por quantos ticks. */
public record MetalHeartsPacket(float pool, int ticks) {
    public static void encode(MetalHeartsPacket m, FriendlyByteBuf buf) {
        buf.writeFloat(m.pool);
        buf.writeVarInt(m.ticks);
    }

    public static MetalHeartsPacket decode(FriendlyByteBuf buf) {
        return new MetalHeartsPacket(buf.readFloat(), buf.readVarInt());
    }

    public static void handle(MetalHeartsPacket m, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> MetalHeartsHud.set(m.pool, m.ticks)));
        ctx.get().setPacketHandled(true);
    }
}
