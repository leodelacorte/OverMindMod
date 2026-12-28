package com.modtek.machines;

/**
 * Usina que aparece no Monitor de Usinas do PC (IA v2.0+): geracao atual, se esta rodando e, nas que tem
 * liga/desliga, o controle remoto (IA v3.0+) e o reinicio automatico (IA v4.0).
 */
public interface MonitoredPlant {
    /** FE/t gerados agora. */
    float plantOutput();

    boolean plantRunning();

    /** Por que nao gera (ou gera mal) agora: final de ai.modtek.cause.*; "" = tudo certo, "off" = so falta ligar. */
    default String plantIssue() {
        return "";
    }

    /** O que ela gasta e quanto sobra: final de ai.modtek.stock.* -> quantidade. A IA v4 usa para prever quando acaba. */
    default java.util.Map<String, Double> plantStocks() {
        return java.util.Map.of();
    }

    default boolean plantControllable() {
        return false;
    }

    default void plantSetRunning(boolean on) {
    }
}
