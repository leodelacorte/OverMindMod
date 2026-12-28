package com.modtek.robotics.client;

import com.modtek.ModTek;
import com.modtek.core.ModNetwork;
import com.modtek.robotics.BodySkin;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.fml.loading.FMLPaths;

import javax.annotation.Nullable;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Skins dos corpos roboticos neste computador: le PNG da pasta modtek_skins do jogo, vira textura e pede ao servidor do
 * mundo as que ainda nao tem. O mod nao baixa nada da internet: quem poe o PNG na pasta e o jogador.
 */
@OnlyIn(Dist.CLIENT)
public final class BodySkins {
    /** Skin pronta para mostrar e aplicar. */
    public record Picked(String id, byte[] rgba, boolean slim) {}

    private static final Map<String, ResourceLocation> LOADED = new HashMap<>();
    private static final Map<String, byte[]> PIXELS = new HashMap<>();
    private static final Map<String, Long> ASKED = new HashMap<>();
    private static final long MAX_FILE = 4L << 20;

    private BodySkins() {}

    /** Textura da skin, ou null enquanto ela nao chegou (o corpo aparece com a pintura robotica). */
    @Nullable
    public static ResourceLocation get(String id) {
        if (id.isEmpty()) return null;
        ResourceLocation have = LOADED.get(id);
        if (have != null || Minecraft.getInstance().getConnection() == null) return have;
        long now = System.currentTimeMillis();
        if (now - ASKED.getOrDefault(id, 0L) > 2000) {
            ASKED.put(id, now);
            ModNetwork.CHANNEL.sendToServer(new ModNetwork.AskSkinPacket(id));
        }
        return null;
    }

    /** Os pontos da skin ja carregada, ou null. */
    @Nullable
    public static byte[] pixels(String id) { return PIXELS.get(id); }

    public static void receive(String id, byte[] rgba) {
        if (rgba.length == BodySkin.BYTES && BodySkin.valid(id) && BodySkin.id(rgba, BodySkin.slim(id)).equals(id)) load(id, rgba);
    }

    private static void load(String id, byte[] rgba) {
        if (LOADED.containsKey(id)) return;
        NativeImage im = RobotSkin.image(rgba);
        PIXELS.put(id, rgba);
        ResourceLocation at = ModTek.id("body_skin/" + id);
        Minecraft.getInstance().getTextureManager().register(at, new DynamicTexture(im));
        LOADED.put(id, at);
    }

    /** Ao sair do mundo. */
    public static void clear() {
        for (ResourceLocation r : LOADED.values()) Minecraft.getInstance().getTextureManager().release(r);
        LOADED.clear();
        PIXELS.clear();
        RobotSkin.clear();
        ASKED.clear();
    }

    // ------------------------------------------------------------------ escolher uma skin
    public static Path folder() { return FMLPaths.GAMEDIR.get().resolve("modtek_skins"); }

    public static List<Path> files() {
        try {
            Files.createDirectories(folder());
            try (var st = Files.list(folder())) {
                return st.filter(p -> p.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".png")).sorted().limit(500).toList();
            }
        } catch (IOException e) {
            return List.of();
        }
    }

    /** Arquivo solto em cima da janela: vai para a pasta. Devolve onde ficou, ou null. */
    @Nullable
    public static Path adopt(Path from) {
        try {
            if (!from.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".png") || Files.size(from) > MAX_FILE) return null;
            Files.createDirectories(folder());
            Path to = folder().resolve(from.getFileName().toString());
            if (!from.toAbsolutePath().equals(to.toAbsolutePath())) Files.copy(from, to, StandardCopyOption.REPLACE_EXISTING);
            return to;
        } catch (IOException e) {
            return null;
        }
    }

    /** Le um PNG de skin; {@code slim} null = descobre pelo desenho. Null se nao for uma skin de Minecraft. */
    @Nullable
    public static Picked read(Path file, @Nullable Boolean slim) {
        try {
            if (Files.size(file) > MAX_FILE) return null;
            try (InputStream in = Files.newInputStream(file); NativeImage im = NativeImage.read(in)) { return pick(im, slim); }
        } catch (IOException | RuntimeException e) {
            return null;
        }
    }

    /** A skin da conta do jogador, ja carregada pelo jogo. */
    @Nullable
    public static Picked own(AbstractClientPlayer p) {
        var tex = Minecraft.getInstance().getTextureManager().getTexture(p.getSkinTextureLocation());
        try (NativeImage im = new NativeImage(64, 64, false)) {
            RenderSystem.bindTexture(tex.getId());
            if (com.mojang.blaze3d.platform.GlStateManager._getTexLevelParameter(3553, 0, 4096) != 64 || com.mojang.blaze3d.platform.GlStateManager._getTexLevelParameter(3553, 0, 4097) != 64) return null;
            im.downloadTexture(0, false);
            return pick(im, "slim".equals(p.getModelName()));
        }
    }

    @Nullable
    private static Picked pick(NativeImage im, @Nullable Boolean slim) {
        int w = im.getWidth(), h = im.getHeight();
        if (w > 2048 || h > 2048) return null;
        int[] argb = new int[w * h];
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
            int c = im.getPixelRGBA(x, y);                                                     // ABGR
            argb[y * w + x] = c & 0xFF00FF00 | (c & 255) << 16 | c >> 16 & 255;
        }
        byte[] raw = BodySkin.fromImage(argb, w, h);
        if (raw == null) return null;
        boolean thin = slim != null ? slim : w == h && BodySkin.looksSlim(raw);
        byte[] rgba = BodySkin.clean(raw);
        Picked out = new Picked(BodySkin.id(rgba, thin), rgba, thin);
        load(out.id, rgba);
        return out;
    }
}
