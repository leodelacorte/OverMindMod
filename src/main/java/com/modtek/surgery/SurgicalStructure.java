package com.modtek.surgery;

import com.modtek.core.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import javax.annotation.Nullable;
import java.util.function.BiConsumer;

/**
 * Forma da Camara Cirurgica (3 largura x 4 altura x 3 fundo). O controlador fica no centro da frente da base,
 * virado para fora; o paciente fica no centro (camadas 1-2) e entra pela frente (porta aberta).
 * <pre>
 *  camada 3: moldura + Luz Cirurgica no centro
 *  camada 2: moldura, Bracos de Precisao a esquerda/direita do paciente (altura da cabeca), centro e porta vazios
 *  camada 1: moldura, centro e porta vazios
 *  camada 0: Base Cirurgica, controlador no centro da frente
 * </pre>
 */
public final class SurgicalStructure {
    private SurgicalStructure() {}

    /** Bloco esperado em (a lateral, b profundidade: -1 frente .. 1 fundo, y), ou null = tem que ser vazio. */
    @Nullable
    public static Block expected(int a, int b, int y) {
        boolean center = a == 0 && b == 0, door = a == 0 && b == -1;
        return switch (y) {
            case 0 -> ModBlocks.SURGICAL_BASE.get();
            case 1 -> center || door ? null : ModBlocks.SURGICAL_FRAME.get();
            case 2 -> center || door ? null : (b == 0 ? ModBlocks.PRECISION_ARM.get() : ModBlocks.SURGICAL_FRAME.get());
            default -> center ? ModBlocks.OPERATING_LAMP.get() : ModBlocks.SURGICAL_FRAME.get();
        };
    }

    /** Percorre as 35 posicoes (todas menos o controlador) com o bloco esperado. */
    public static void forEach(BlockPos controller, Direction facing, BiConsumer<BlockPos, Block> visit) {
        Direction back = facing.getOpposite(), side = back.getClockWise();
        BlockPos center = controller.relative(back);
        for (int y = 0; y <= 3; y++)
            for (int a = -1; a <= 1; a++)
                for (int b = -1; b <= 1; b++) {
                    BlockPos p = center.relative(back, b).relative(side, a).above(y);
                    if (p.equals(controller)) continue;
                    visit.accept(p, expected(a, b, y));
                }
    }

    public static boolean matches(BlockState s, @Nullable Block want) {
        return want == null ? s.isAir() : s.is(want);
    }

    /** Primeira posicao errada, ou null se a estrutura fecha. */
    @Nullable
    public static BlockPos firstWrong(Level level, BlockPos controller, Direction facing) {
        BlockPos[] bad = {null};
        forEach(controller, facing, (p, want) -> {
            if (bad[0] == null && !matches(level.getBlockState(p), want)) bad[0] = p;
        });
        return bad[0];
    }

    /** Centro dos pes do paciente. */
    public static BlockPos patientCell(BlockPos controller, Direction facing) {
        return controller.relative(facing.getOpposite()).above();
    }
}
