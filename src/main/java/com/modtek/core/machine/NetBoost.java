package com.modtek.core.machine;

import com.modtek.ai.AiTerminalBlockEntity;
import com.modtek.core.ModConfig;
import com.modtek.datacenter.DataNetwork;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;

/** Fase 3, itens 5 e 6: maquina encostada na rede trabalha mais rapido pela CPU (+1% por ponto, com teto) e no Overclock. O corpo robotico acoplado e o Prototipo somam por cima. */
public final class NetBoost {
    private NetBoost() {}

    public static float of(Level level, BlockPos pos) {
        return of(DataNetwork.adjacent(level, pos)) * com.modtek.surgery.Docking.boost(level, pos);
    }

    public static float of(@Nullable DataNetwork.Cluster c) {
        if (c == null || c.runningRacks() == 0) return 1f;
        float f = 1f + (float) Math.min(ModConfig.CPU_SPEED_CAP.get(), c.cpuScore() * 0.01);
        for (AiTerminalBlockEntity t : c.terminals()) {
            if (t.overclocked()) return f + ModConfig.OVERCLOCK_SPEED.get().floatValue();
        }
        return f;
    }
}
