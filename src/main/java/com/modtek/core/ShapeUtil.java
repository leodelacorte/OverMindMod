package com.modtek.core;

import net.minecraft.core.Direction;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Utilidades de VoxelShape compartilhadas pelos blocos do ModTek. */
public final class ShapeUtil {
    private ShapeUtil() {}

    /**
     * Gira uma forma desenhada com a frente para o NORTE ate a direcao dada, igual ao "y" do blockstate
     * (N=0, E=90, S=180, W=270, sentido horario visto de cima).
     */
    public static VoxelShape rotateFromNorth(VoxelShape shape, Direction facing) {
        int turns = (facing.get2DDataValue() + 2) % 4;
        VoxelShape out = shape;
        for (int i = 0; i < turns; i++) {
            VoxelShape[] acc = {Shapes.empty()};
            out.forAllBoxes((minX, minY, minZ, maxX, maxY, maxZ) ->
                    acc[0] = Shapes.or(acc[0], Shapes.box(1 - maxZ, minY, minX, 1 - minZ, maxY, maxX)));
            out = acc[0].optimize();
        }
        return out;
    }
}
