package com.modtek.core;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Formas de colisao geradas a partir do proprio modelo (tools/gerar_formas.py ->
 * data/modtek/shapes/&lt;bloco&gt;.json). Cada chave e uma variante do blockstate ("facing=north,powered=true");
 * vale a primeira variante cujas propriedades batem com o estado. Sem arquivo: cubo inteiro.
 */
public final class ModelShapes {
    private ModelShapes() {}

    private record Entry(Map<String, String> props, VoxelShape shape) {}

    private static final Map<String, List<Entry>> FILES = new ConcurrentHashMap<>();
    private static final Map<BlockState, VoxelShape> CACHE = new ConcurrentHashMap<>();

    public static VoxelShape get(String id, BlockState state) {
        return CACHE.computeIfAbsent(state, s -> find(FILES.computeIfAbsent(id, ModelShapes::load), s));
    }

    private static VoxelShape find(List<Entry> entries, BlockState state) {
        for (Entry e : entries) {
            if (matches(e.props, state)) return e.shape;
        }
        return Shapes.block();
    }

    private static boolean matches(Map<String, String> props, BlockState state) {
        for (Map.Entry<String, String> p : props.entrySet()) {
            Property<?> prop = state.getBlock().getStateDefinition().getProperty(p.getKey());
            if (prop == null || !name(prop, state).equals(p.getValue())) return false;
        }
        return true;
    }

    private static <T extends Comparable<T>> String name(Property<T> prop, BlockState state) {
        return prop.getName(state.getValue(prop));
    }

    private static List<Entry> load(String id) {
        List<Entry> out = new ArrayList<>();
        try (InputStream in = ModelShapes.class.getResourceAsStream("/data/modtek/shapes/" + id + ".json")) {
            if (in == null) return out;
            JsonObject root = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            for (Map.Entry<String, JsonElement> v : root.entrySet()) {
                Map<String, String> props = new java.util.HashMap<>();
                for (String kv : v.getKey().split(",")) {
                    int i = kv.indexOf('=');
                    if (i > 0) props.put(kv.substring(0, i), kv.substring(i + 1));
                }
                VoxelShape shape = Shapes.empty();
                for (JsonElement b : v.getValue().getAsJsonArray()) {
                    JsonArray a = b.getAsJsonArray();
                    shape = Shapes.or(shape, Block.box(a.get(0).getAsDouble(), a.get(1).getAsDouble(), a.get(2).getAsDouble(),
                            a.get(3).getAsDouble(), a.get(4).getAsDouble(), a.get(5).getAsDouble()));
                }
                out.add(new Entry(props, shape.isEmpty() ? Shapes.block() : shape.optimize()));
            }
        } catch (Exception e) {
            com.modtek.ModTek.LOGGER.warn("Forma do bloco {} nao carregou: {}", id, e.toString());
        }
        return out;
    }
}
