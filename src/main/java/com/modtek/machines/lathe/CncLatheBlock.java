package com.modtek.machines.lathe;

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
 * Torno CNC de Precisao (1x1). O modelo fixo vem do JSON (tools/torno/gerar_torno.py); mandris, barra e
 * carro-ferramenta sao modelos parciais animados pelo {@code CncLatheRenderer}.
 */
public class CncLatheBlock extends MachineBlock {
    /** Ponta da ferramenta no modelo (pixels, frente para o norte): x local, y, z. */
    private static final double TIP_X = 8.2, TIP_Y = 9.3, TIP_Z = 6.4;

    public CncLatheBlock(Properties properties) {
        super(properties, Shapes.or(
                Block.box(0, 0, 0, 16, 6, 16),            // base
                Block.box(0, 6, 12, 16, 16.4, 16),        // parede e viga da luz
                Block.box(0, 6, 2.6, 3.2, 15, 12),        // cabecote
                Block.box(13.2, 6, 3.6, 16, 13.6, 12),    // contraponta
                Block.box(3.2, 6, 1.6, 13.2, 14, 12)));   // fuso e carro
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (!state.getValue(RUNNING) || !(level.getBlockEntity(pos) instanceof CncLatheBlockEntity be)) {
            return;
        }
        double lx = (TIP_X + be.toolOffset(0)) / 16, ly = TIP_Y / 16, lz = TIP_Z / 16;
        double[] w = toWorld(state.getValue(FACING), lx, lz);
        for (int i = 0; i < 2; i++) {
            level.addParticle(i == 0 ? com.modtek.core.ModParticles.BRASS_SPARK.get() : com.modtek.core.ModParticles.METAL_CHIP.get(), pos.getX() + w[0], pos.getY() + ly, pos.getZ() + w[1],
                    (random.nextDouble() - 0.5) * 0.12, random.nextDouble() * 0.08, (random.nextDouble() - 0.5) * 0.12);
        }
        if (random.nextInt(6) == 0) {
            level.playLocalSound(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, SoundEvents.GRINDSTONE_USE,
                    SoundSource.BLOCKS, 0.15f, 1.8f, false);
        }
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new CncLatheBlockEntity(pos, state);
    }
}
