package com.modtek.core.logistics;

/** As pecas de logistica: todas sao esteiras com um comportamento a mais. */
public enum LogisticsPiece {
    SPLITTER("belt_splitter"), FILTER("belt_filter"), LIFT("belt_lift"), BRIDGE("belt_bridge"), PRESS("belt_press"), SAW("belt_saw"), BENCH("drone_bench");

    public final String id;

    LogisticsPiece(String id) { this.id = id; }
}
