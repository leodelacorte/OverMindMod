package com.modtek.machines.arc;

import javax.annotation.Nullable;

import com.modtek.machines.MachineBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.Shapes;

/**
 * Camara de Corte a Arco (1x1): portico em U invertido sobre mesa grelhada. O modelo fixo vem do JSON
 * (tools/corte/gerar_corte.py); a cabeca de corte e o eletrodo sao modelos parciais animados pelo
 * {@code ArcCutterRenderer}. O corte de verdade (chapas, placas, perfis) entra na Fase 2.
 */
public class ArcCutterBlock extends MachineBlock {
    /** Ponta do eletrodo em repouso (pixels, frente para o norte). */
    private static final double TIP_X = 8, TIP_Y = 8, TIP_Z = 9.5;

    public ArcCutterBlock(Properties properties) {
        super(properties, Shapes.or(
                Block.box(0, 0, 0, 16, 7.5, 16),            // base e mesa
                Block.box(0, 7.5, 7.6, 2.4, 16.4, 12.4),    // colunas do portico
                Block.box(13.6, 7.5, 7.6, 16, 16.4, 12.4),
                Block.box(5.6, 8, 7, 10.4, 16.4, 12),       // cabeca
                Block.box(0, 16.4, 7.2, 16, 20, 12.8)));    // viga
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (!state.getValue(RUNNING) || !(level.getBlockEntity(pos) instanceof ArcCutterBlockEntity be) || be.speed() < 0.3f) {
            return;
        }
        double lx = (TIP_X + be.headX(0)) / 16, ly = TIP_Y / 16, lz = (TIP_Z + be.headZ(0)) / 16;
        double[] w = toWorld(state.getValue(FACING), lx, lz);
        double x = pos.getX() + w[0], y = pos.getY() + ly, z = pos.getZ() + w[1];
        for (int i = 0; i < 3; i++) {
            level.addParticle(com.modtek.core.ModParticles.BRASS_SPARK.get(), x, y, z,
                    (random.nextDouble() - 0.5) * 0.2, random.nextDouble() * 0.1, (random.nextDouble() - 0.5) * 0.2);
        }
        if (random.nextInt(4) == 0) {
            level.addParticle(ParticleTypes.SMOKE, x, y + 0.05, z, 0, 0.02, 0);
        }
        if (random.nextInt(8) == 0) {
            level.playLocalSound(x, y, z, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.08f, 1.9f, false);
        }
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ArcCutterBlockEntity(pos, state);
    }
}
