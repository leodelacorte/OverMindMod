package com.modtek.hardware;

/** Os minijogos: gravar as camadas, soldar, ligar as trilhas, apertar parafusos e o teste de partida. */
public enum HwStep {
    LITHO, SOLDER, TRACE, SCREW, BOOT;

    public String key() { return "gui.modtek.hw.step." + name().toLowerCase(java.util.Locale.ROOT); }
}
