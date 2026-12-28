package com.modtek.core.machine;

import net.minecraft.nbt.CompoundTag;

/** Maquina cuja configuracao a Chave copia e cola em outra. So ajustes: nunca itens, energia ou dono. */
public interface Configurable {
    /** Os ajustes atuais, com "Kind" dizendo de que familia sao. */
    CompoundTag copyConfig();

    /** Aplica o que servir. Falso se nada serve para esta maquina. */
    boolean pasteConfig(CompoundTag config);
}
