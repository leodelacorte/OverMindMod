package com.modtek.core.machine;

import net.minecraft.network.chat.Component;

import javax.annotation.Nullable;

/** Maquina que sabe dizer por que nao esta trabalhando (a IA usa isto para achar a causa). */
public interface Explains {
    /** Motivo da parada, ou null se esta trabalhando. */
    @Nullable
    Component whyStopped();

    /** Falta energia? Entao a causa de verdade pode estar nas usinas. */
    boolean starved();

    /** Parada por falta de servico, sem defeito nenhum. */
    boolean resting();

    /** Itens feitos nos ultimos 60 s, ou -1 se a maquina nao produz item. */
    default int perMinute() { return -1; }
}
