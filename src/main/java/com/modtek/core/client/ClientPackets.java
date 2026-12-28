package com.modtek.core.client;

import com.modtek.powers.client.OpticHudOverlay;
import com.modtek.powers.cymatic.client.ScanHighlight;
import com.modtek.simulation.Simulation;
import com.modtek.simulation.client.SimulationClient;
import com.modtek.surgery.PlayerImplants;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;

import java.util.List;

/** Lado do cliente dos pacotes de {@code ModNetwork}. Separado porque o servidor dedicado nao tem estas classes. */
public final class ClientPackets {
    private ClientPackets() {}

    public static void implants(CompoundTag data) {
        if (Minecraft.getInstance().player != null) PlayerImplants.data(Minecraft.getInstance().player).deserializeNBT(data);
    }

    public static void probe(BlockPos pos, String line1, String line2) {
        OpticHudOverlay.updateProbe(pos, line1, line2);
    }

    public static void library(List<Simulation> sims) {
        SimulationClient.set(sims);
    }

    public static void scan(List<BlockPos> hits) {
        ScanHighlight.show(hits);
    }
}
