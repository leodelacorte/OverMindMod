package com.modtek.machines.piezo;

import com.modtek.core.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.AmethystBlock;
import net.minecraft.world.level.block.AmethystClusterBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BuddingAmethystBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;

/**
 * Matriz de Cristal Piezoeletrico: como a ametista brotante, faz crescer o aglomerado nas faces livres (1 chance em
 * 5 por tick aleatorio): broto pequeno -> medio -> grande -> aglomerado completo.
 */
public class BuddingPiezoBlock extends AmethystBlock {

    /** Brilho de cristal enquanto existe (so cliente; a opcao "particulas" reduz). */
    @Override
    public void animateTick(net.minecraft.world.level.block.state.BlockState state, net.minecraft.world.level.Level level,
                            net.minecraft.core.BlockPos pos, net.minecraft.util.RandomSource r) {
        if (!(true) || r.nextInt(8) != 0) return;
        level.addParticle(com.modtek.core.ModParticles.GLINT.get(), pos.getX() + .2 + r.nextDouble() * .6, pos.getY() + 1.05,
                pos.getZ() + .2 + r.nextDouble() * .6, 0, 0, 0);
    }
    private static final Direction[] DIRECTIONS = Direction.values();

    public BuddingPiezoBlock(Properties properties) {
        super(properties);
    }

    @Override
    @SuppressWarnings("deprecation")
    public void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (random.nextInt(5) != 0) return;
        Direction dir = DIRECTIONS[random.nextInt(DIRECTIONS.length)];
        BlockPos at = pos.relative(dir);
        BlockState there = level.getBlockState(at);
        Block next = null;
        if (BuddingAmethystBlock.canClusterGrowAtState(there)) {
            next = ModBlocks.SMALL_PIEZO_BUD.get();
        } else if (there.is(ModBlocks.SMALL_PIEZO_BUD.get()) && there.getValue(AmethystClusterBlock.FACING) == dir) {
            next = ModBlocks.MEDIUM_PIEZO_BUD.get();
        } else if (there.is(ModBlocks.MEDIUM_PIEZO_BUD.get()) && there.getValue(AmethystClusterBlock.FACING) == dir) {
            next = ModBlocks.LARGE_PIEZO_BUD.get();
        } else if (there.is(ModBlocks.LARGE_PIEZO_BUD.get()) && there.getValue(AmethystClusterBlock.FACING) == dir) {
            next = ModBlocks.PIEZO_CLUSTER.get();
        }
        if (next != null) {
            level.setBlockAndUpdate(at, next.defaultBlockState().setValue(AmethystClusterBlock.FACING, dir)
                    .setValue(AmethystClusterBlock.WATERLOGGED, there.getFluidState().getType() == Fluids.WATER));
        }
    }
}
