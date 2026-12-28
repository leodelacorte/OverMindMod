package com.modtek.machines.arc;

import com.modtek.core.ModBlockEntities;
import com.modtek.machines.MachineBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Camara de Corte a Arco. Corte em ShapingMachineBlockEntity; aqui fica a animacao (cliente): a cabeca percorre um caminho de corte
 * (vai e volta em X nos trilhos e avanca/recua em Z).
 */
public class ArcCutterBlockEntity extends com.modtek.machines.shaping.ShapingMachineBlockEntity {
    @Override
    public com.modtek.machines.shaping.ShapingKind kind() {
        return com.modtek.machines.shaping.ShapingKind.ARC;
    }

    private float phase, prevPhase;

    public ArcCutterBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.ARC_CUTTER.get(), pos, state);
    }

    @Override
    protected void animate() {
        prevPhase = phase;
        phase += speed * 0.045f;
    }

    private float phase(float partialTick) {
        return Mth.lerp(partialTick, prevPhase, phase);
    }

    /** Deslocamento da cabeca no eixo X, em pixels de modelo (-3 .. +3). */
    public float headX(float partialTick) {
        return Mth.sin(phase(partialTick)) * 3f;
    }

    /** Deslocamento da cabeca no eixo Z, em pixels de modelo (-1 .. +1). */
    public float headZ(float partialTick) {
        return Mth.sin(phase(partialTick) * 2.3f) * 1f;
    }

    @Override
    protected String soundId() {
        return "arc_cutter";
    }
}
