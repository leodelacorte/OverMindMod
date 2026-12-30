package com.modtek.ai.brain;

import net.minecraft.world.item.Item;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** O fio da conversa com cada jogador: de que usina e de que item estavam falando, e o que ela acabou de perguntar. Esquece em 3 minutos. */
public final class AiMemory {
    private static final long FORGET = 3_600;
    private static final Map<UUID, AiMemory> ALL = new ConcurrentHashMap<>();

    enum Ask { TURN_ON, TURN_OFF, RECIPE, TOPIC, OFFER_ON }

    /** Pergunta em aberto. {@code options}: posicao da usina (Long), Item ou Topic. */
    record Question(Ask kind, List<Object> options, int quantity) {}

    List<Long> plants = List.of();
    Item item;
    boolean aboutItem;
    Item orderItem;
    int orderRate;
    Question question;
    private String network = "";
    private long stamp;

    public static AiMemory of(UUID player, String network, long now) {
        AiMemory m = ALL.get(player);
        if (m == null || !m.network.equals(network) || now < m.stamp || now - m.stamp > FORGET) {
            m = new AiMemory();
            m.network = network;
            ALL.put(player, m);
        }
        m.stamp = now;
        return m;
    }
}
