package com.modtek.sovereign.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Servidor para cliente: tiros, feixe, carga, projéteis em voo, explosões e a barra da arma. */
public record ArtilleryFxPacket(int kind, int casterId, float value, double[] data) {
    /** data = ponto final; value 1 se acertou uma criatura. */
    public static final int SHOT = 0;
    /** value 1 liga o feixe, 0 desliga. */
    public static final int BEAM = 1;
    /** value = carga do canhão, 0 a 1. */
    public static final int CHARGE = 2;
    /** data = para cada projétil: tipo, posição e velocidade (7 valores). */
    public static final int PROJECTILES = 3;
    /** data = centro; value = raio. */
    public static final int BLAST = 4;
    /** Só para o dono: value = barra, data[0] = 1 se está recarregando. */
    public static final int METER = 5;
    /** Placa de defesa automática: data = direção do golpe (x, z). */
    /** Golpe do Guerreiro: value = arma. */
    public static final int SWING = 7;
    /** Pancada da marreta: data = ponto no chão; value = raio. */
    public static final int SLAM = 8;
    /** Chicotada: data = ponta; value 1 se agarrou. */
    public static final int LASH = 9;
    /** Drone: data = posição e rumo; value 1 voando, 0 recolhido. */
    public static final int DRONE = 10;
    /** Skills planetárias em metal líquido 3D: value = tipo do efeito, data = coordenadas/parâmetros. */
    public static final int PLANETARY = 11;

    private static final int MAX_DATA = 7 * 32;

    public static void encode(ArtilleryFxPacket msg, FriendlyByteBuf buf) {
        buf.writeVarInt(msg.kind);
        buf.writeVarInt(msg.casterId);
        buf.writeFloat(msg.value);
        int length = Math.min(MAX_DATA, msg.data.length);
        buf.writeVarInt(length);
        for (int i = 0; i < length; i++) {
            buf.writeDouble(msg.data[i]);
        }
    }

    public static ArtilleryFxPacket decode(FriendlyByteBuf buf) {
        int kind = buf.readVarInt();
        int caster = buf.readVarInt();
        float value = buf.readFloat();
        double[] data = new double[Math.max(0, Math.min(MAX_DATA, buf.readVarInt()))];
        for (int i = 0; i < data.length; i++) {
            data[i] = buf.readDouble();
        }
        return new ArtilleryFxPacket(kind, caster, value, data);
    }

    public static void handle(ArtilleryFxPacket msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> com.modtek.sovereign.client.ArtilleryFx.accept(msg)));
        ctx.get().setPacketHandled(true);
    }
}
