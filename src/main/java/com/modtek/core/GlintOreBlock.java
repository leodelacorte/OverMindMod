package com.modtek.core;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Minerio do mod (area 7 da beleza): de vez em quando um brilho de cristal pisca numa face exposta, para o veio ser
 * visto de longe numa caverna. So no cliente (animateTick), sem custo no servidor.
 */
public class GlintOreBlock extends Block {
    public GlintOreBlock(Properties properties) {
        super(properties);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource r) {
        if (r.nextInt(6) != 0) return;
        Direction d = Direction.getRandom(r);
        BlockPos n = pos.relative(d);
        if (level.getBlockState(n).isSolidRender(level, n)) return;               // so na face que se ve
        double x = pos.getX() + .5 + d.getStepX() * .52 + (d.getStepX() == 0 ? (r.nextDouble() - .5) * .8 : 0);
        double y = pos.getY() + .5 + d.getStepY() * .52 + (d.getStepY() == 0 ? (r.nextDouble() - .5) * .8 : 0);
        double z = pos.getZ() + .5 + d.getStepZ() * .52 + (d.getStepZ() == 0 ? (r.nextDouble() - .5) * .8 : 0);
        level.addParticle(ModParticles.GLINT.get(), x, y, z, 0, 0, 0);
    }
}
