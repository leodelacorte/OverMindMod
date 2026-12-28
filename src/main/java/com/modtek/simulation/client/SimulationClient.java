package com.modtek.simulation.client;

import com.modtek.simulation.Simulation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.List;
import java.util.Optional;

/** Copia da biblioteca de simulacao no cliente (chega pelo SimLibraryPacket). */
@OnlyIn(Dist.CLIENT)
public final class SimulationClient {
    private static List<Simulation> library = List.of();

    private SimulationClient() {}

    public static void set(List<Simulation> sims) {
        library = List.copyOf(sims);
    }

    public static List<Simulation> all() {
        return library;
    }

    public static Optional<Simulation> byId(String id) {
        return library.stream().filter(s -> s.id().equals(id)).findFirst();
    }
}
