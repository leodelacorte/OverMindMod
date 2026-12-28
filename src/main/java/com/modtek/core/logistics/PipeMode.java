package com.modtek.core.logistics;

import java.util.Locale;

import net.minecraft.util.StringRepresentable;

/** Modo de conexao de uma ponta de tubo logistico (Item ou Fluido). */
public enum PipeMode implements StringRepresentable {
    NONE, NORMAL, EXTRACT, LOCKED;

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }

    public boolean connects() {
        return this == NORMAL || this == EXTRACT;
    }

    public PipeMode toggle() {
        return switch (this) {
            case NORMAL -> EXTRACT;
            case EXTRACT -> LOCKED;
            case LOCKED -> NORMAL;
            default -> NORMAL;
        };
    }
}
