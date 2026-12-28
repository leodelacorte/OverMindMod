package com.modtek.machines;

import net.minecraft.util.StringRepresentable;

/** Bloco de uma maquina vertical de 3 de altura. BOTTOM e o colocado pelo jogador (mestre, dropa o item). */
public enum TallPart implements StringRepresentable {
    BOTTOM("bottom", 0),
    MIDDLE("middle", 1),
    TOP("top", 2);

    private final String name;
    private final int index;

    TallPart(String name, int index) {
        this.name = name;
        this.index = index;
    }

    /** Altura deste bloco acima do BOTTOM. */
    public int index() {
        return index;
    }

    @Override
    public String getSerializedName() {
        return name;
    }
}
