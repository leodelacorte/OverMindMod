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
                Block.box(1, 0, 1.5, 15, 7.5, 14.5),        // base + mesa
                Block.box(0.5, 1, 1, 15.5, 7.5, 15),        // cantoneiras da base
                Block.box(1, 7.5, 3, 2, 10.5, 10),          // abas defletoras
                Block.box(14, 7.5, 3, 15, 10.5, 10),
                Block.box(0.5, 7.5, 9.5, 15.5, 16.5, 15),   // portico (colunas + viga + trilhos)
                Block.box(1, 2, 0, 6.5, 6, 1.5)));          // painel de controle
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
