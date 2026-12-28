package com.modtek.machines;

import net.minecraft.util.StringRepresentable;

/**
 * Metade de uma maquina 1x2, vista de quem esta de frente para ela. LEFT e o bloco colocado pelo jogador (guarda
 * o block entity "mestre" e dropa o item); RIGHT fica em {@code facing.getCounterClockWise()}.
 */
public enum PairPart implements StringRepresentable {
    LEFT("left"),
    RIGHT("right");

    private final String name;

    PairPart(String name) {
        this.name = name;
    }

    @Override
    public String getSerializedName() {
        return name;
    }
}
