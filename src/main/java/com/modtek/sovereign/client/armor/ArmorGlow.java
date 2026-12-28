package com.modtek.sovereign.client.armor;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.platform.TextureUtil;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.modtek.ModTek;
import com.modtek.sovereign.client.fx.DetailPaint;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;

import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.function.Predicate;
import java.util.Set;
import java.util.function.Function;

/**
 * Luzes da armadura. Os pixels marcados na máscara {@code _glowmask} são recortados da textura base e
 * desenhados só na camada de luz, com a cor da base: assim as duas camadas não disputam o mesmo ponto
 * da tela e o visor e as linhas de energia brilham mesmo no escuro.
 */
public final class ArmorGlow extends RenderType {
    private static final Set<ResourceLocation> PREPARED = new HashSet<>();

    private static final Function<ResourceLocation, RenderType> LAYER = Util.memoize(texture -> create(
            "technocosmos_armor_glow", DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS, 256, false, true,
            CompositeState.builder()
                    .setShaderState(RENDERTYPE_ENTITY_TRANSLUCENT_EMISSIVE_SHADER)
                    .setTextureState(new TextureStateShard(texture, false, false))
                    .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                    .setWriteMaskState(COLOR_DEPTH_WRITE)
                    .createCompositeState(false)));

    /** Nunca é instanciada: a herança só dá acesso às peças de montagem de um tipo de render. */
    private ArmorGlow() {
        super("technocosmos_unused", DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS, 256, false, false,
                () -> {
                }, () -> {
                });
    }

    private static final Map<String, Predicate<ArmorMesh.Quad>> LIT = new HashMap<>();

    /** Diz quais faces do modelo têm algum pixel aceso na máscara de luz desta liga. */
    public static Predicate<ArmorMesh.Quad> lit(String metal) {
        return LIT.computeIfAbsent(metal, ArmorGlow::scan);
    }

    /** Esquece as respostas, quando os recursos são recarregados. */
    public static void forget() {
        LIT.clear();
    }

    private static Predicate<ArmorMesh.Quad> scan(String metal) {
        Map<ArmorMesh.Quad, Boolean> known = new IdentityHashMap<>();
        boolean[] mask;
        int width, height;
        try (InputStream stream = Minecraft.getInstance().getResourceManager()
                .getResourceOrThrow(file("sovereign_armor_" + metal + "_glowmask")).open();
             NativeImage image = NativeImage.read(stream)) {
            width = image.getWidth();
            height = image.getHeight();
            mask = new boolean[width * height];
            for (int x = 0; x < width; x++) {
                for (int y = 0; y < height; y++) {
                    mask[y * width + x] = (image.getPixelRGBA(x, y) >>> 24) != 0;
                }
            }
        } catch (IOException missing) {
            return quad -> true;
        }
        return quad -> known.computeIfAbsent(quad, q -> {
            float u0 = 1.0F, v0 = 1.0F, u1 = 0.0F, v1 = 0.0F;
            for (ArmorMesh.Vertex v : q.vertices()) {
                u0 = Math.min(u0, v.u());
                v0 = Math.min(v0, v.v());
                u1 = Math.max(u1, v.u());
                v1 = Math.max(v1, v.v());
            }
            // Um pixel de folga em volta
            for (int x = Math.max(0, (int) (u0 * width) - 1); x <= Math.min(width - 1, (int) Math.ceil(u1 * width)); x++) {
                for (int y = Math.max(0, (int) (v0 * height) - 1); y <= Math.min(height - 1, (int) Math.ceil(v1 * height)); y++) {
                    if (mask[y * width + x]) {
                        return true;
                    }
                }
            }
            return false;
        });
    }

    public static RenderType layer(ResourceLocation mask) {
        return LAYER.apply(mask);
    }

    /** As texturas prontas para desenhar uma peça: base sem as luzes e camada de luzes. */
    public record Skin(ResourceLocation base, ResourceLocation lights) {
    }

    /**
     * Prepara, uma única vez por combinação, a textura base e a das luzes de uma liga, com os detalhes
     * pintados em outra quando houver. Depois disso o próprio jogo as refaz quando os recursos são
     * recarregados.
     *
     * @param detail liga dos detalhes, ou nulo
     */
    public static Skin skin(String metal, String detail) {
        ResourceLocation base = file("sovereign_armor_" + metal);
        ResourceLocation mask = file("sovereign_armor_" + metal + "_glowmask");
        // Sem detalhe, as versões separadas entram no lugar dos próprios arquivos
        Skin skin = detail == null ? new Skin(base, mask) : new Skin(file("dynamic/armor_" + metal + "_" + detail),
                file("dynamic/armor_" + metal + "_" + detail + "_glow"));
        if (PREPARED.add(skin.base())) {
            Minecraft.getInstance().getTextureManager().register(skin.base(), new Composed(base, null, mask, detail, Layer.BASE, armorMarks()));
            Minecraft.getInstance().getTextureManager().register(skin.lights(), new Composed(base, null, mask, detail, Layer.LIGHTS, armorMarks()));
        }
        return skin;
    }

    /** Textura avariada, com os detalhes na liga escolhida (a avaria continua aparecendo por cima). */
    public static ResourceLocation damaged(String metal, String detail) {
        ResourceLocation damaged = file("sovereign_armor_" + metal + "_damaged");
        if (detail == null) {
            return damaged;
        }
        ResourceLocation target = file("dynamic/armor_" + metal + "_" + detail + "_damaged");
        if (PREPARED.add(target)) {
            Minecraft.getInstance().getTextureManager().register(target,
                    new Composed(damaged, file("sovereign_armor_" + metal), null, detail, Layer.WHOLE, armorMarks()));
        }
        return target;
    }

    /**
     * Textura do manto (ou do forro) de uma liga; com liga de detalhe, ganha a gola, os filetes, o aro do
     * emblema e os enfeites nela.
     */
    public static ResourceLocation cape(String metal, String detail, boolean lining) {
        String name = "sovereign_cape_" + metal + (lining ? "_lining" : "");
        if (detail == null) {
            return file(name);
        }
        ResourceLocation target = file("dynamic/cape_" + metal + "_" + detail + (lining ? "_lining" : ""));
        if (PREPARED.add(target)) {
            Minecraft.getInstance().getTextureManager().register(target, new Composed(file(name), null, null, detail,
                    Layer.WHOLE, file(lining ? "sovereign_cape_detail_lining" : "sovereign_cape_detail")));
        }
        return target;
    }

    private static ResourceLocation file(String name) {
        return new ResourceLocation(ModTek.MOD_ID, "textures/armor/" + name + ".png");
    }

    private enum Layer { BASE, LIGHTS, WHOLE }

    /** Máscara dos detalhes cinza da armadura. */
    private static ResourceLocation armorMarks() {
        return file("sovereign_armor_detail");
    }

    private static final class Composed extends AbstractTexture {
        private final ResourceLocation source;
        /** Versão inteira da mesma liga, quando {@code source} é a avariada. */
        private final ResourceLocation clean;
        private final ResourceLocation lights;
        private final String detail;
        private final Layer layer;
        /** Onde a liga de detalhe é aplicada. */
        private final ResourceLocation ornaments;

        private Composed(ResourceLocation source, ResourceLocation clean, ResourceLocation lights, String detail, Layer layer,
                         ResourceLocation ornaments) {
            this.source = source;
            this.clean = clean;
            this.lights = lights;
            this.detail = detail;
            this.layer = layer;
            this.ornaments = ornaments;
        }

        @Override
        public void load(ResourceManager manager) throws IOException {
            try (NativeImage colors = read(manager, source)) {
                if (detail != null) {
                    paintDetail(manager, colors);
                }
                if (layer != Layer.WHOLE) {
                    separateLights(manager, colors);
                }
                TextureUtil.prepareImage(getId(), colors.getWidth(), colors.getHeight());
                colors.upload(0, 0, 0, false);
            }
        }

        private void paintDetail(ResourceManager manager, NativeImage colors) throws IOException {
            int[] ramp = DetailPaint.ramp(detail);
            try (NativeImage marks = read(manager, ornaments);
                 NativeImage whole = clean == null ? null : read(manager, clean)) {
                for (int x = 0; x < colors.getWidth(); x++) {
                    for (int y = 0; y < colors.getHeight(); y++) {
                        int mark = marks.getPixelRGBA(x, y);
                        int pixel = colors.getPixelRGBA(x, y);
                        if ((mark >>> 24) == 0 || (pixel >>> 24) == 0) {
                            continue;
                        }
                        float wear = whole == null ? 1.0F : light(pixel) / Math.max(1.0F, light(whole.getPixelRGBA(x, y)));
                        // A imagem guarda as cores na ordem azul, verde, vermelho
                        int rgb = DetailPaint.color(ramp, mark & 0xFF, wear);
                        colors.setPixelRGBA(x, y, (pixel & 0xFF000000) | ((rgb & 0xFF) << 16) | (rgb & 0xFF00)
                                | ((rgb >> 16) & 0xFF));
                    }
                }
            }
        }

        /** Na base, apaga os pixels luminosos; na camada de luz, deixa só eles. */
        private void separateLights(ResourceManager manager, NativeImage colors) throws IOException {
            try (NativeImage marks = read(manager, lights)) {
                for (int x = 0; x < colors.getWidth(); x++) {
                    for (int y = 0; y < colors.getHeight(); y++) {
                        int color = colors.getPixelRGBA(x, y);
                        int alpha = marks.getPixelRGBA(x, y) >>> 24;
                        if (layer == Layer.LIGHTS) {
                            colors.setPixelRGBA(x, y, alpha == 0 ? 0 : (alpha << 24) | (color & 0xFFFFFF));
                        } else if (alpha != 0) {
                            colors.setPixelRGBA(x, y, 0);
                        }
                    }
                }
            }
        }

        private static float light(int abgr) {
            return DetailPaint.light(abgr & 0xFF, (abgr >> 8) & 0xFF, (abgr >> 16) & 0xFF);
        }

        private static NativeImage read(ResourceManager manager, ResourceLocation location) throws IOException {
            try (InputStream stream = manager.getResourceOrThrow(location).open()) {
                return NativeImage.read(stream);
            }
        }
    }
}
