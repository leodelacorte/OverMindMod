package com.modtek.machines.lathe;

import com.modtek.core.ModBlockEntities;
import com.modtek.machines.MachineBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Torno CNC. Usinagem em ShapingMachineBlockEntity; aqui fica a animacao (cliente): o fuso gira e o carro-ferramenta vai e
 * volta no eixo X. 
 */
public class CncLatheBlockEntity extends com.modtek.machines.shaping.ShapingMachineBlockEntity {
    @Override
    public com.modtek.machines.shaping.ShapingKind kind() {
        return com.modtek.machines.shaping.ShapingKind.LATHE;
    }

    /** Graus por tick na rotacao maxima do fuso. */
    private static final float MAX_SPIN = 42f;

    private float angle, prevAngle, phase, prevPhase;

    public CncLatheBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.CNC_LATHE.get(), pos, state);
    }

    @Override
    protected void animate() {
        prevAngle = angle;
        prevPhase = phase;
        angle = (angle + speed * MAX_SPIN) % 360f;
        phase += speed * 0.06f;
    }

    /** Angulo do fuso (graus) interpolado para o frame atual. */
    public float spindleAngle(float partialTick) {
        float a = prevAngle, b = angle;
        if (b < a) b += 360f;
        return Mth.lerp(partialTick, a, b);
    }

    /** Deslocamento do carro-ferramenta em pixels de modelo (-1.5 .. +1.5). */
    /** Quanto o carro andou do lugar, em pixels: acompanha o ponto que esta sendo usinado. */
    public float toolOffset(float partialTick) {
        return hasInput() ? -1.1f + 3.7f * shownProgress(partialTick) + carriageOffset(partialTick) * .12f : carriageOffset(partialTick) * .2f;
    }

    public float carriageOffset(float partialTick) {
        return Mth.sin(Mth.lerp(partialTick, prevPhase, phase)) * 1.5f;
    }

    @Override
    protected String soundId() {
        return "cnc_lathe";
    }
}
