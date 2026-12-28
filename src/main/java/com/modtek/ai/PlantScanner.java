package com.modtek.ai;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import com.modtek.machines.MonitoredPlant;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;

/** Acha as usinas do mod (Eras 1 a 3) nos chunks carregados em volta da base do Data Center. */
public final class PlantScanner {
    private PlantScanner() {}

    public record Found(BlockPos pos, MonitoredPlant plant, Component name) {}

    public static List<Found> scan(ServerLevel level, BlockPos center, int radius) {
        List<Found> out = new ArrayList<>();
        int c0x = (center.getX() - radius) >> 4, c1x = (center.getX() + radius) >> 4;
        int c0z = (center.getZ() - radius) >> 4, c1z = (center.getZ() + radius) >> 4;
        long r2 = (long) radius * radius;
        for (int cx = c0x; cx <= c1x; cx++) {
            for (int cz = c0z; cz <= c1z; cz++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
                if (chunk == null) continue;
                for (BlockEntity be : chunk.getBlockEntities().values()) {
                    if (be instanceof MonitoredPlant plant && be.getBlockPos().distSqr(center) <= r2) {
                        out.add(new Found(be.getBlockPos(), plant, be.getBlockState().getBlock().getName()));
                    }
                }
            }
        }
        out.sort(Comparator.comparingDouble(f -> f.pos().distSqr(center)));
        return out;
    }

    /** Raio de visao da IA: v1-v3 64 blocos, v4 128. */
    public static int radius(AiVersion v) {
        return v == AiVersion.V4 ? 128 : 64;
    }
}
