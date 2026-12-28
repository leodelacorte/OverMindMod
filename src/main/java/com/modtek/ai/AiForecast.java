package com.modtek.ai;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Previsao da IA v4: olha quanto cada estoque caiu e diz em quanto tempo acaba. Conta simples, so com o que ela viu desde a
 * ultima reposicao; se o consumo parou, ela nao inventa um prazo.
 */
public final class AiForecast {
    /** O que ja entra no aviso, em segundos; e o tempo minimo olhando antes de falar. */
    public static final int SOON = 600, LOOK = 30;
    private static final int KEEP = 180, HEAT_LIMIT = 95;

    /** {@code stock}: final de ai.modtek.stock.*. */
    public record Soon(String id, Component where, String stock, int seconds) {
        public Component text() {
            return Component.translatable(stock.equals("heat") ? "ai.modtek.soon.heat" : "ai.modtek.soon.line", Component.translatable("ai.modtek.stock." + stock), where, time(seconds));
        }
    }

    private static final class Track {
        /** {segundo, quantidade}, uma entrada por mudanca. */
        final Deque<double[]> drops = new ArrayDeque<>();
        Component where = Component.empty();
        String stock = "";
    }

    private final Map<String, Track> tracks = new HashMap<>();
    private final Map<String, Integer> told = new HashMap<>();
    private final Set<String> seen = new HashSet<>();
    private int now;

    /** Quanto ainda sobra de um item que gasta. */
    public static double left(ItemStack s) { return s.isEmpty() ? 0 : s.isDamageableItem() ? (s.getCount() - 1) * (double) s.getMaxDamage() + s.getMaxDamage() - s.getDamageValue() : s.getCount(); }

    /** Comeca um segundo; depois vem um {@link #see} por estoque e {@link #end}. */
    public void begin(int second) {
        now = second;
        seen.clear();
    }

    public void see(String place, Component where, String stock, double amount) {
        String id = place + "/" + stock;
        seen.add(id);
        Track t = tracks.computeIfAbsent(id, k -> new Track());
        t.where = where;
        t.stock = stock;
        double[] last = t.drops.peekLast();
        if (last == null || amount > last[1]) {                                                    // repuseram: comeca a conta de novo
            t.drops.clear();
            t.drops.add(new double[]{now, amount});
        } else if (amount < last[1]) t.drops.add(new double[]{now, amount});
        while (t.drops.size() > KEEP) t.drops.pollFirst();
    }

    /** Calor: conta ao contrario, quanto falta para os racks desarmarem. */
    public void heat(String place, Component where, float temp) { if (temp >= 60 && temp < HEAT_LIMIT) see(place, where, "heat", HEAT_LIMIT - temp); }

    public void end() {
        tracks.keySet().retainAll(seen);
        told.keySet().retainAll(tracks.keySet());
    }

    /** Segundos ate acabar, ou -1 se nao da para dizer. */
    private int eta(Track t) {
        if (t.drops.size() < 3) return -1;
        double[] a = t.drops.peekFirst(), b = t.drops.peekLast();
        double span = b[0] - a[0], used = a[1] - b[1];
        if (span < LOOK || used <= 0) return -1;
        double gap = span / (t.drops.size() - 1);
        if (now - b[0] > Math.max(10, gap * 3)) return -1;                                          // parou de gastar
        return (int) Math.max(0, b[1] / (used / span) - (now - b[0]));
    }

    /** Tudo que vai acabar, do mais perto para o mais longe. */
    public List<Soon> all() {
        List<Soon> out = new ArrayList<>();
        tracks.forEach((id, t) -> {
            int s = eta(t);
            if (s >= 0) out.add(new Soon(id, t.where, t.stock, s));
        });
        out.sort(Comparator.comparingInt(Soon::seconds));
        return out;
    }

    /** O proximo aviso a dar, uma vez a cada 10 minutos por estoque; null = nada urgente. */
    @javax.annotation.Nullable
    public Soon warn() {
        for (Soon s : all()) if (s.seconds <= SOON && now - told.getOrDefault(s.id, -9999) >= SOON) {
            told.put(s.id, now);
            return s;
        }
        return null;
    }

    public static Component time(int s) {
        return s < 60 ? Component.translatable("ai.modtek.time.s", s) : s < 5400 ? Component.translatable(s < 90 ? "ai.modtek.time.1m" : "ai.modtek.time.m", Math.round(s / 60f)) : Component.translatable("ai.modtek.time.h", Math.round(s / 3600f));
    }
}
