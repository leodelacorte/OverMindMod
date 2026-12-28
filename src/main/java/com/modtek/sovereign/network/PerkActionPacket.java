package com.modtek.sovereign.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Cliente para servidor: uma tecla de habilidade da armadura. */
public record PerkActionPacket(int action) {
    public static final int OVERLOAD = 0, REPAIR = 1, COLLECT = 2, MARK = 3;

    public static void encode(PerkActionPacket m, FriendlyByteBuf buf) {
        buf.writeByte(m.action);
    }

    public static PerkActionPacket decode(FriendlyByteBuf buf) {
        return new PerkActionPacket(buf.readByte());
    }

    public static void handle(PerkActionPacket m, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> {
            ServerPlayer player = ctx.get().getSender();
            if (player == null) {
                return;
            }
            switch (m.action) {
                case OVERLOAD -> com.modtek.sovereign.event.PerkActions.overload(player);
                case REPAIR -> com.modtek.sovereign.event.PerkActions.startRepair(player);
                case COLLECT -> com.modtek.sovereign.sentinel.SentinelServer.toggleCollect(player);
                case MARK -> com.modtek.sovereign.event.TargetMarking.mark(player);
                default -> {
                }
            }
        });
        ctx.get().setPacketHandled(true);
    }
}
