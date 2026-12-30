package com.modtek.colony;

/** As classes da colonia. So acrescentar no fim: a posicao fica gravada. */
public enum AntRole {
    CARRIER("ant_carrier"), ASSEMBLER("ant_assembler");

    public final String id;

    AntRole(String id) { this.id = id; }
}
