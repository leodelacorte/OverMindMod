package com.modtek.machines.workbench;

import net.minecraft.util.StringRepresentable;

/** Metade da Bancada de Engenharia 1x2, vista de quem esta de frente para ela. */
public enum WorkbenchPart implements StringRepresentable {
    /** Morsa, engrenagem e gaveta. E a metade que dropa o item. */
    LEFT("left"),
    /** Planta tecnica, ferramentas e prateleira. */
    RIGHT("right");

    private final String name;

    WorkbenchPart(String name) {
        this.name = name;
    }

    @Override
    public String getSerializedName() {
        return name;
    }
}
