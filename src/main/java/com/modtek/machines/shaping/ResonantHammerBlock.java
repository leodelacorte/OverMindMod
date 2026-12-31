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
        super(p, Shapes.or(Block.box(0, 0, 0, 16, 8, 16), Block.box(2.8, 8, 3, 13.2, 21, 13),
                Block.box(0, 8, 5.4, 2.6, 25.4, 10.6), Block.box(13.4, 8, 5.4, 16, 25.4, 10.6), Block.box(0, 25.4, 4.6, 16, 29, 11.4)));
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ResonantHammerBlockEntity(pos, state);
    }
}
