package com.modtek.machines.shaping;

import com.modtek.machines.MachineBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.Shapes;

import javax.annotation.Nullable;

/** Martelo Ressonante (Cimatica, fabrica): estilhaca minerio em po por ressonancia. Mesma base do Torno/Corte. */
public class ResonantHammerBlock extends MachineBlock {
    public ResonantHammerBlock(Properties p) {
        super(p, Shapes.or(Block.box(0.5, 0, 0.5, 15.5, 8, 15.5), Block.box(2, 8, 2, 14, 16, 14)));
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ResonantHammerBlockEntity(pos, state);
    }
}
