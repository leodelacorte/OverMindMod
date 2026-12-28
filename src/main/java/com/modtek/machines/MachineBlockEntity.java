package com.modtek.machines;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Base dos block entities de maquina: guarda a "velocidade" da animacao (0..1), que sobe e desce suave
 * quando a maquina liga/desliga. Cada maquina avanca suas fases em {@link #animate()} (so no cliente).
 */
public abstract class MachineBlockEntity extends BlockEntity {
    protected float speed;

    protected MachineBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    final void clientTick(BlockState state) {
        boolean running = state.getValue(MachineBlock.RUNNING);
        speed = Mth.clamp(speed + (running ? 0.05f : -0.03f), 0f, 1f);
        animate();
        String snd = soundId();
        if (snd != null) com.modtek.core.client.MachineSounds.tick(this, snd, worldPosition, speed, 0.7f, 0.6f, 1.1f);
    }

    /** Prefixo do som desta maquina (ex.: "cnc_lathe"), ou null para nenhum. */
    protected String soundId() {
        return null;
    }

    /** Avanca as fases da animacao em um tick (usar {@link #speed}). */
    protected abstract void animate();

    public float speed() {
        return speed;
    }
}
