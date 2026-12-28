package com.modtek.machines.peltier;

import com.modtek.machines.furnace.InductionFurnaceBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;

/** Leitura das fontes quente (frente) e fria (tras) da Celula Peltier. Tabelas em docs/GERADORES_ENERGIA.md. */
public final class PeltierSources {
    private PeltierSources() {}

    /** Fontes de calor encostadas na boca de latao. */
    public enum Hot {
        NONE(25f), CAMPFIRE(450f), MAGMA(450f), LAVA_FLOWING(800f), LAVA(950f), FURNACE(1200f),
        /** Camara de Corte a Arco cortando a toda. Baixo de proposito: 4 Peltiers nao pagam o proprio arco. */
        ARC_CUTTER(200f);

        /** Temperatura da fonte (C); o Forno de Inducao usa a temperatura real dele, ate 1200 C. */
        public final float temp;

        Hot(float temp) {
            this.temp = temp;
        }
    }

    /** Fontes frias encostadas no radiador. base = temperatura (C); dissipation = capacidade de tirar calor. */
    public enum Cold {
        AIR(25f, 0f), WATER_STILL(15f, 10f), WATER_FLOWING(10f, 17f), SNOW(-5f, 12f), ICE(0f, 14f),
        PACKED_ICE(-15f, 25f), BLUE_ICE(-40f, 40f);

        public final float base;
        public final float dissipation;

        Cold(float base, float dissipation) {
            this.base = base;
            this.dissipation = dissipation;
        }
    }

    public static Hot hot(Level level, BlockPos pos) {
        BlockState s = level.getBlockState(pos);
        FluidState f = level.getFluidState(pos);
        if (f.is(FluidTags.LAVA)) {
            return f.isSource() ? Hot.LAVA : Hot.LAVA_FLOWING;
        }
        if (s.is(Blocks.MAGMA_BLOCK)) {
            return Hot.MAGMA;
        }
        if (s.getBlock() instanceof CampfireBlock && s.getValue(CampfireBlock.LIT)) {
            return Hot.CAMPFIRE;
        }
        if (level.getBlockEntity(pos) instanceof InductionFurnaceBlockEntity be && be.master() != null) {
            return Hot.FURNACE;
        }
        if (level.getBlockEntity(pos) instanceof com.modtek.machines.arc.ArcCutterBlockEntity cutter && cutter.atFullPower()) {
            return Hot.ARC_CUTTER;
        }
        return Hot.NONE;
    }

    /** Temperatura real da fonte quente (o forno varia com a fusao). */
    public static float hotTemp(Level level, BlockPos pos, Hot hot) {
        if (hot == Hot.FURNACE && level.getBlockEntity(pos) instanceof InductionFurnaceBlockEntity be && be.master() != null) {
            return Math.min(Hot.FURNACE.temp, be.master().temperature());
        }
        return hot.temp;
    }

    public static Cold cold(Level level, BlockPos pos) {
        BlockState s = level.getBlockState(pos);
        FluidState f = level.getFluidState(pos);
        if (f.is(FluidTags.WATER)) {
            return f.isSource() && s.is(Blocks.WATER) ? Cold.WATER_STILL : Cold.WATER_FLOWING;
        }
        if (s.is(Blocks.BLUE_ICE)) return Cold.BLUE_ICE;
        if (s.is(Blocks.PACKED_ICE)) return Cold.PACKED_ICE;
        if (s.is(Blocks.ICE)) return Cold.ICE;
        if (s.is(Blocks.SNOW_BLOCK) || s.is(Blocks.POWDER_SNOW)) return Cold.SNOW;
        return Cold.AIR;
    }
}
