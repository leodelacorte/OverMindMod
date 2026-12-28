package com.modtek.sovereign.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.modtek.ModTek;
import com.modtek.sovereign.client.fx.ArmorPalette;
import com.modtek.sovereign.client.fx.DetailPaint;
import com.modtek.sovereign.client.fx.LiquidShade;
import com.modtek.sovereign.energy.ForgedMetal;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;

import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;

/** As cores da armadura vestida e a claridade do lugar, para o que é desenhado combinar com ela. */
public final class ArmorColors {
    private static final Map<String, ArmorPalette> CACHE = new HashMap<>();

    private ArmorColors() {
    }

    public static ArmorPalette of(ForgedMetal metal, ForgedMetal detail) {
        String key = metal.id() + "/" + (detail == null ? "" : detail.id());
        return CACHE.computeIfAbsent(key, k -> {
            int[] base = pixels("sovereign_armor_" + metal.id());
            int[] glow = pixels("sovereign_armor_" + metal.id() + "_glowmask");
            int[] mask = pixels("sovereign_armor_detail");
            int[] paint = detail == null ? null : DetailPaint.ramp(detail.id());
            if (base == null || glow == null || mask == null || base.length != glow.length || base.length != mask.length) {
                return new ArmorPalette(metal.ramp(), paint == null ? LiquidShade.PLAIN_TRIM : paint);
            }
            return ArmorPalette.of(base, glow, mask, paint);
        });
    }

    private static int[] pixels(String name) {
        ResourceLocation id = new ResourceLocation(ModTek.MOD_ID, "textures/armor/" + name + ".png");
        try (InputStream in = Minecraft.getInstance().getResourceManager().open(id); NativeImage image = NativeImage.read(in)) {
            int[] result = new int[image.getWidth() * image.getHeight()];
            for (int y = 0; y < image.getHeight(); y++) {
                for (int x = 0; x < image.getWidth(); x++) {
                    // O NativeImage guarda como ABGR
                    int c = image.getPixelRGBA(x, y);
                    result[y * image.getWidth() + x] = c & 0xFF00FF00 | (c & 0xFF) << 16 | (c >> 16) & 0xFF;
                }
            }
            return result;
        } catch (Exception e) {
            return null;
        }
    }

    private static final Map<String, ResourceLocation> SKINS = new HashMap<>();

    /** A textura das armas nas cores desta armadura, criada na primeira vez. */
    public static ResourceLocation skin(ForgedMetal metal, ForgedMetal detail) {
        String key = metal.id() + "_" + (detail == null ? "plain" : detail.id());
        return SKINS.computeIfAbsent(key, k -> {
            int[] base = pixels("sovereign_armor_" + metal.id());
            int[] glow = pixels("sovereign_armor_" + metal.id() + "_glowmask");
            int[] mask = pixels("sovereign_armor_detail");
            int width = ArmorPalette.TILE * ArmorPalette.TILES;
            int[] skin = base == null || glow == null || mask == null || base.length != glow.length || base.length != mask.length
                    ? null : ArmorPalette.skin(base, glow, mask, detail == null ? null : DetailPaint.ramp(detail.id()));
            NativeImage image = new NativeImage(width, ArmorPalette.TILE, false);
            for (int y = 0; y < ArmorPalette.TILE; y++) {
                for (int x = 0; x < width; x++) {
                    int c = skin == null ? 0xFF000000 | metal.ramp()[1] : skin[y * width + x];
                    image.setPixelRGBA(x, y, c & 0xFF00FF00 | (c & 0xFF) << 16 | (c >> 16) & 0xFF);
                }
            }
            ResourceLocation id = new ResourceLocation(ModTek.MOD_ID, "dynamic/weapon_" + k);
            Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(image));
            return id;
        });
    }

    /** Claridade de 0 a 1 para o que não passa pelo mapa de luz do jogo, já contada a hora do dia. */
    public static float brightness(int packedLight, float partialTick) {
        Minecraft mc = Minecraft.getInstance();
        float day = mc.level == null ? 1.0F : mc.level.getSkyDarken(partialTick) * 0.95F + 0.05F;
        float block = LightTexture.block(packedLight) / 15.0F;
        float sky = LightTexture.sky(packedLight) / 15.0F;
        return Math.max(curve(block), curve(sky) * day);
    }

    private static float curve(float level) {
        return level / (4.0F - 3.0F * level);
    }
}
