package com.modtek.robotics;

import com.modtek.ModTek;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;

import javax.annotation.Nullable;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** As skins dos corpos roboticos, guardadas dentro do mundo (data/modtek_skins). Nada vem da internet nem sai para ela. */
public final class BodySkinStore {
    /** Passou disto, a mais antiga sai (cada uma ocupa 16 KB). */
    private static final int MAX = 1000;
    private static final Map<Path, byte[]> CACHE = Collections.synchronizedMap(new LinkedHashMap<>(16, .75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Path, byte[]> e) { return size() > 128; }
    });

    private BodySkinStore() {}

    private static Path dir(MinecraftServer s) { return s.getWorldPath(LevelResource.ROOT).resolve("data").resolve("modtek_skins"); }

    /** Guarda e devolve o nome, ou null se os pontos nao tiverem o tamanho certo. */
    @Nullable
    public static String put(MinecraftServer s, byte[] rgba, boolean slim) {
        if (rgba.length != BodySkin.BYTES) return null;
        byte[] clean = BodySkin.clean(rgba);
        String id = BodySkin.id(clean, slim);
        Path file = dir(s).resolve(id + ".bin");
        try {
            if (!Files.exists(file)) {
                Files.createDirectories(file.getParent());
                trim(file.getParent());
                Files.write(file, clean);
            }
            CACHE.put(file, clean);
            return id;
        } catch (IOException e) {
            ModTek.LOGGER.warn("Nao deu para guardar a skin {}: {}", id, e.toString());
            return null;
        }
    }

    @Nullable
    public static byte[] get(MinecraftServer s, String id) {
        if (!BodySkin.valid(id)) return null;
        Path file = dir(s).resolve(id + ".bin");
        byte[] have = CACHE.get(file);
        if (have != null) return have;
        try {
            if (!Files.exists(file) || Files.size(file) != BodySkin.BYTES) return null;
            byte[] data = Files.readAllBytes(file);
            CACHE.put(file, data);
            return data;
        } catch (IOException e) {
            ModTek.LOGGER.warn("Nao deu para ler a skin {}: {}", id, e.toString());
            return null;
        }
    }

    private static void trim(Path dir) throws IOException {
        List<Path> all;
        try (var st = Files.list(dir)) { all = st.filter(f -> f.toString().endsWith(".bin")).toList(); }
        if (all.size() < MAX) return;
        Path old = all.stream().min(Comparator.comparingLong(f -> f.toFile().lastModified())).orElseThrow();
        Files.deleteIfExists(old);
        CACHE.remove(old);
    }
}
