package com.modtek.ai;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * Memoria persistente da IA no mundo (data/modtek_ai_memory.dat).
 * Guarda historico de incidentes e eventos importantes por rede entre reinicios.
 */
public class AiMemorySavedData extends SavedData {
    private static final String NAME = "modtek_ai_memory";
    private static final int MAX_EVENTS_PER_NET = 40;

    private final Map<String, List<String>> incidents = new LinkedHashMap<>();

    public static AiMemorySavedData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(AiMemorySavedData::load, AiMemorySavedData::new, NAME);
    }

    /** O que a IA sabe de cada base: ver {@link AiPast}. */
    private final Map<String, CompoundTag> past = new LinkedHashMap<>();

    public CompoundTag past(String network) { return past.computeIfAbsent(network == null || network.isBlank() ? "default" : network, k -> new CompoundTag()); }

    /** Guarda uma fala que cada jogador le na propria lingua. */
    public void record(String network, net.minecraft.network.chat.Component text) { record(network, net.minecraft.network.chat.Component.Serializer.toJson(text)); }

    /** Uma linha guardada: fala traduzivel, ou o texto simples de um mundo antigo. */
    public static net.minecraft.network.chat.Component read(String s) {
        if (s.startsWith("{")) try {
            net.minecraft.network.chat.Component c = net.minecraft.network.chat.Component.Serializer.fromJson(s);
            if (c != null) return c;
        } catch (com.google.gson.JsonParseException e) {
            return net.minecraft.network.chat.Component.literal(s);
        }
        return net.minecraft.network.chat.Component.literal(s);
    }

    public void record(String network, String text) {
        String key = (network == null || network.isBlank()) ? "default" : network;
        List<String> list = incidents.computeIfAbsent(key, k -> new ArrayList<>());
        list.add(text);
        while (list.size() > MAX_EVENTS_PER_NET) list.remove(0);
        setDirty();
    }

    public List<String> recent(String network, int max) {
        String key = (network == null || network.isBlank()) ? "default" : network;
        List<String> list = incidents.get(key);
        if (list == null || list.isEmpty()) return List.of();
        int from = Math.max(0, list.size() - Math.max(1, max));
        return new ArrayList<>(list.subList(from, list.size()));
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        CompoundTag nets = new CompoundTag();
        for (Map.Entry<String, List<String>> e : incidents.entrySet()) {
            ListTag l = new ListTag();
            for (String s : e.getValue()) l.add(StringTag.valueOf(s));
            nets.put(e.getKey(), l);
        }
        tag.put("Incidents", nets);
        CompoundTag all = new CompoundTag();
        past.forEach((k, v) -> all.put(k, v.copy()));
        tag.put("Past", all);
        return tag;
    }

    public static AiMemorySavedData load(CompoundTag tag) {
        AiMemorySavedData d = new AiMemorySavedData();
        CompoundTag nets = tag.getCompound("Incidents");
        for (String key : nets.getAllKeys()) {
            List<String> list = new ArrayList<>();
            for (Tag raw : nets.getList(key, Tag.TAG_STRING)) {
                list.add(raw.getAsString());
            }
            d.incidents.put(key, list);
        }
        CompoundTag all = tag.getCompound("Past");
        for (String k : all.getAllKeys()) d.past.put(k, all.getCompound(k).copy());
        return d;
    }
}
