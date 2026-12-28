package com.modtek.sovereign.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.modtek.ModTek;
import com.modtek.sovereign.client.ArmorColors;
import com.modtek.sovereign.client.fx.ArmorPalette;
import com.modtek.sovereign.client.fx.LiquidShade;
import com.modtek.sovereign.client.fx.WeaponShapes;
import com.modtek.sovereign.energy.ForgedMetal;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** Desenha as armas como metal líquido na liga do peitoral, com o reflexo acompanhando a câmera. */
public final class WeaponRender {
    private static final ResourceLocation WHITE =
            new ResourceLocation(ModTek.MOD_ID, "textures/armor/sovereign_liquid.png");

    private WeaponRender() {
    }

    /** Desenha as partes de uma peça ({@link WeaponShapes#ARM}, {@link WeaponShapes#HAND} ou {@link WeaponShapes#BODY}). */
    public static void draw(PoseStack pose, MultiBufferSource buffers, int packedLight, int weapon, int anchor,
                            float spin, float charge, float progress, float time, ForgedMetal metal, ForgedMetal detail) {
        Matrix4f matrix = pose.last().pose();
        Matrix3f normals = pose.last().normal();
        // As placas usam a mesma camada da armadura: mesma textura, mesma sombra por face, mesma luz
        VertexConsumer solid = buffers.getBuffer(RenderType.armorCutoutNoCull(ArmorColors.skin(metal, detail)));
        WeaponShapes.build(weapon, anchor, spin, charge, progress, time, (role, molten, p, normal) -> {
            if (role == WeaponShapes.GLOW || role == WeaponShapes.LIQUID) {
                return;
            }
            float[] uv = ArmorPalette.uv(role, p, normal);
            // Recém-brotado, o metal ainda guarda um pouco do brilho da energia
            int color = LiquidShade.mix(0xFFFFFF, metal.glow(), molten * molten * 0.55F);
            for (int i = 0; i < 4; i++) {
                solid.vertex(matrix, p[i * 3] / 16.0F, p[i * 3 + 1] / 16.0F, p[i * 3 + 2] / 16.0F)
                        .color((color >> 16) & 0xFF, (color >> 8) & 0xFF, color & 0xFF, 255)
                        .uv(uv[i * 2], uv[i * 2 + 1])
                        .overlayCoords(OverlayTexture.NO_OVERLAY)
                        .uv2(packedLight)
                        .normal(normals, normal[i * 3], normal[i * 3 + 1], normal[i * 3 + 2])
                        .endVertex();
            }
        });
        // Depois a energia e o metal vivo, que têm luz própria
        VertexConsumer lights = buffers.getBuffer(SolidLayer.of(WHITE));
        float light = Math.max(0.35F, Math.max(LightTexture.block(packedLight), LightTexture.sky(packedLight)) / 15.0F);
        ArmorPalette palette = ArmorColors.of(metal, detail);
        Vector3f n = new Vector3f();
        WeaponShapes.build(weapon, anchor, spin, charge, progress, time, (role, molten, p, normal) -> {
            if (role != WeaponShapes.GLOW && role != WeaponShapes.LIQUID) {
                return;
            }
            int[] colors = new int[4];
            for (int i = 0; i < 4; i++) {
                n.set(normal[i * 3], normal[i * 3 + 1], normal[i * 3 + 2]).mul(normals).normalize();
                colors[i] = LiquidShade.weapon(role, molten, palette.shell(), palette.trim(), metal.glow(), n.x, n.y, n.z,
                        p[i * 3], p[i * 3 + 1], p[i * 3 + 2], time, light);
            }
            int lit = role == WeaponShapes.GLOW ? LightTexture.FULL_BRIGHT
                    : LightTexture.pack(Math.max(7, LightTexture.block(packedLight)), LightTexture.sky(packedLight));
            for (int i = 0; i < 4; i++) {
                put(lights, matrix, p, i, colors[i], lit);
            }
        });
        // Efeitos elementais 3D vivos sobre a própria arma de Metal Líquido (visível em 1ª e 3ª pessoa!)
        if (anchor != WeaponShapes.BODY && progress > 0.35F
                && metal.ordinal() >= ForgedMetal.ZARKIO.ordinal() && !metal.detailOnly()) {
            drawElementalOverlay(lights, matrix, metal, time, progress);
        }
    }

    /** Desenha arcos elétricos 3D (Zárkio), cristais de gelo (Súlen), brasas (Bárkon), esporos (Tárnio) ou prismas (Kíral) na arma! */
    private static void drawElementalOverlay(VertexConsumer lights, Matrix4f matrix, ForgedMetal metal, float time, float progress) {
        int lit = LightTexture.FULL_BRIGHT;
        int col = metal.glow();
        int step = (int) (time * 0.65F);

        if (metal == ForgedMetal.ZARKIO) {
            // 4 raiozinhos 3D em zigue-zague correndo pelo comprimento da arma de Metal Líquido!
            for (int arc = 0; arc < 4; arc++) {
                int seed = step * 31 + arc * 97;
                float a0 = (arc * 1.57F) + time * 0.12F;
                float r0 = 2.6F + (hash(seed) * 0.9F);
                float yStart = 2.0F + arc * 1.4F;
                float prevX = (float) Math.cos(a0) * r0;
                float prevY = yStart;
                float prevZ = (float) Math.sin(a0) * r0;
                for (int seg = 1; seg <= 4; seg++) {
                    float ang = a0 + seg * 0.55F + (hash(seed + seg * 13) - 0.5F) * 0.8F;
                    float rad = 2.3F + hash(seed + seg * 29) * 1.3F;
                    float nx = (float) Math.cos(ang) * rad;
                    float ny = yStart + seg * 2.1F + (hash(seed + seg * 7) - 0.5F) * 0.9F;
                    float nz = (float) Math.sin(ang) * rad;
                    int segCol = (seg % 2 == 0) ? 0xD8FCFF : col;
                    drawBoltRibbon(lights, matrix, prevX, prevY, prevZ, nx, ny, nz, 0.22F * progress, segCol, lit);
                    prevX = nx; prevY = ny; prevZ = nz;
                }
            }
            return;
        }

        // Cristais/faíscas/esporos/prismas 3D orbitando o cano da arma (Súlen, Bárkon, Tárnio, Kíral)
        int count = metal == ForgedMetal.BARKON ? 6 : 5;
        for (int i = 0; i < count; i++) {
            float speed = metal == ForgedMetal.BARKON ? 0.14F : 0.08F;
            float ang = time * speed + i * (6.283F / count);
            float rad = 2.7F + (float) Math.sin(time * 0.11F + i * 1.7F) * 0.5F;
            float cx = (float) Math.cos(ang) * rad;
            float cz = (float) Math.sin(ang) * rad;
            float cy = metal == ForgedMetal.BARKON
                    ? 2.0F + ((time * 0.45F + i * 2.2F) % 9.5F)
                    : 3.0F + i * 1.6F + (float) Math.sin(time * 0.15F + i) * 0.6F;
            float sz = (metal == ForgedMetal.SULEN ? 0.45F : 0.35F) * progress;
            int shardCol = (i % 2 == 0) ? col : (metal == ForgedMetal.BARKON ? 0xFFB84D : 0xFFFFFF);
            drawBoltRibbon(lights, matrix, cx, cy - sz * 2.2F, cz, cx, cy + sz * 2.2F, cz, sz, shardCol, lit);
        }
    }

    private static void drawBoltRibbon(VertexConsumer buf, Matrix4f m, float x1, float y1, float z1,
                                       float x2, float y2, float z2, float w, int rgb, int lit) {
        int r = (rgb >> 16) & 255, g = (rgb >> 8) & 255, b = rgb & 255;
        // 2 planos cruzados para ser visível de qualquer ângulo (1ª e 3ª pessoa!)
        emitQuad(buf, m, x1 - w, y1, z1, x1 + w, y1, z1, x2 + w, y2, z2, x2 - w, y2, z2, r, g, b, lit);
        emitQuad(buf, m, x1, y1, z1 - w, x1, y1, z1 + w, x2, y2, z2 + w, x2, y2, z2 - w, r, g, b, lit);
    }

    private static void emitQuad(VertexConsumer buf, Matrix4f m, float x0, float y0, float z0,
                                 float x1, float y1, float z1, float x2, float y2, float z2,
                                 float x3, float y3, float z3, int r, int g, int b, int lit) {
        buf.vertex(m, x0 / 16.0F, y0 / 16.0F, z0 / 16.0F).color(r, g, b, 255).uv(0.5F, 0.5F).uv2(lit).endVertex();
        buf.vertex(m, x1 / 16.0F, y1 / 16.0F, z1 / 16.0F).color(r, g, b, 255).uv(0.5F, 0.5F).uv2(lit).endVertex();
        buf.vertex(m, x2 / 16.0F, y2 / 16.0F, z2 / 16.0F).color(r, g, b, 255).uv(0.5F, 0.5F).uv2(lit).endVertex();
        buf.vertex(m, x3 / 16.0F, y3 / 16.0F, z3 / 16.0F).color(r, g, b, 255).uv(0.5F, 0.5F).uv2(lit).endVertex();
    }

    private static float hash(int n) {
        n = (n << 13) ^ n;
        return ((n * (n * n * 15731 + 789221) + 1376312589) & 0x7FFFFFFF) / 2147483647.0F;
    }

    private static void put(VertexConsumer buffer, Matrix4f matrix, float[] p, int i, int color, int light) {
        buffer.vertex(matrix, p[i * 3] / 16.0F, p[i * 3 + 1] / 16.0F, p[i * 3 + 2] / 16.0F)
                .color((color >> 16) & 0xFF, (color >> 8) & 0xFF, color & 0xFF, 255)
                .uv(0.5F, 0.5F)
                .uv2(light)
                .endVertex();
    }
}
