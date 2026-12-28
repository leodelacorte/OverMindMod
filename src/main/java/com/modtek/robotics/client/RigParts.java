package com.modtek.robotics.client;

import com.modtek.ModTek;
import com.modtek.surgery.Rig;
import com.modtek.surgery.Rig.Module;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/**
 * Os modulos no corpo, por cima da skin ou da pintura: poucas pecas grandes, com luz na cor do nucleo. Medidas em pixels do
 * modelo de jogador, no encaixe de cada parte (y para baixo, frente = -z). Quantas luzes acendem diz o Mk.
 */
@OnlyIn(Dist.CLIENT)
public final class RigParts {
    private static final RenderType PLATE = RenderType.entityCutoutNoCull(ModTek.id("textures/entity/rig.png"));
    private static final int STEEL = 0x8A97A6, DARK = 0x39434F, CELL = 0x2F63B8;

    private RigParts() {}

    /** Todas as partes, com o modelo ja na pose. */
    public static void all(PoseStack ps, MultiBufferSource buf, PlayerModel<?> m, Rig r, boolean painted, int light) {
        if (r.equals(Rig.NONE)) return;
        on(ps, buf, m.head, "head", false, r, light);
        ps.pushPose();
        m.body.translateAndRotate(ps);
        bone(ps, buf, "body", false, r, painted, light);
        ps.popPose();
        on(ps, buf, m.rightArm, "arm", false, r, light);
        on(ps, buf, m.leftArm, "arm", true, r, light);
        on(ps, buf, m.rightLeg, "leg", false, r, light);
        on(ps, buf, m.leftLeg, "leg", true, r, light);
    }

    public static void on(PoseStack ps, MultiBufferSource buf, ModelPart at, String bone, boolean left, Rig r, int light) {
        ps.pushPose();
        at.translateAndRotate(ps);
        bone(ps, buf, bone, left, r, light);
        ps.popPose();
    }

    public static void bone(PoseStack ps, MultiBufferSource buf, String bone, boolean left, Rig r, int light) { bone(ps, buf, bone, left, r, false, light); }

    private static boolean lit(Rig r, Module m) { return r.on(m) && !r.asleep(m); }

    /** {@code painted}: corpo sem skin, que ja tem luzes saltadas no peito e nas costas; as pecas saem mais para cobri-las. */
    public static void bone(PoseStack ps, MultiBufferSource buf, String bone, boolean left, Rig r, boolean painted, int light) {
        if (r.core() == 0 && r.marks() == 0 && r.mods().chars().allMatch(c -> c == '0')) return;
        VertexConsumer v = buf.getBuffer(PLATE);
        float k = painted ? 1 : 0;
        int glow = r.power().color, side = left ? 1 : -1;
        switch (bone) {
            case "head" -> {
                if (r.level(Module.SENSOR) > 0) {
                    box(ps, v, -5.8f, -6.4f, -2.6f, -4.3f, -2.6f, 1.8f, STEEL, light);
                    box(ps, v, -5.5f, -10.6f, .4f, -4.8f, -6.4f, 1.1f, DARK, light);
                    lamp(ps, v, -5.7f, -11.4f, .2f, -4.6f, -10.4f, 1.3f, glow, lit(r, Module.SENSOR), light);
                    lamp(ps, v, -5.5f, -5.6f, -3, -4.6f, -3.4f, -2.6f, glow, lit(r, Module.SENSOR), light);
                }
                if (r.level(Module.VISION) > 0) {                                              // oculos levantados na testa
                    box(ps, v, -4.7f, -8.2f, -4.8f, 4.7f, -6.4f, 4.7f, DARK, light);
                    for (int s = -1; s <= 1; s += 2) {
                        box(ps, v, s * 2.1f - 1.7f, -8.6f, -5.8f, s * 2.1f + 1.7f, -5.8f, -4.7f, STEEL, light);
                        lamp(ps, v, s * 2.1f - 1.1f, -8, -6.1f, s * 2.1f + 1.1f, -6.4f, -5.7f, 0x58E08A, lit(r, Module.VISION), light);
                    }
                }
                if (r.level(Module.ECHO) > 0) {                                                // disco do eco na nuca
                    box(ps, v, -3, -7.6f, 4.2f, 3, -1.8f, 5.3f, DARK, light);
                    lamp(ps, v, -1.8f, -6.5f, 5.3f, 1.8f, -2.9f, 5.8f, 0xC48CFF, lit(r, Module.ECHO), light);
                }
                if (r.level(Module.TARGET) > 0) {                                              // luneta na tempora esquerda
                    box(ps, v, 4.3f, -5.2f, -4.6f, 5.9f, -3.2f, 1.4f, STEEL, light);
                    lamp(ps, v, 4.6f, -4.9f, -5, 5.6f, -3.5f, -4.5f, 0xFF5A4A, lit(r, Module.TARGET), light);
                }
            }
            case "body" -> {
                if (r.core() > 0) {                                                            // o reator no peito
                    box(ps, v, -2.3f, 2, -3.1f - k, 2.3f, 6.6f, -2, DARK, light);
                    box(ps, v, -1.7f, 1.6f, -3 - k, 1.7f, 7, -2.1f, STEEL, light);
                    lamp(ps, v, -1.2f, 3.1f, -3.5f - k, 1.2f, 5.5f, -3 - k, glow, true, light);
                }
                int sh = r.level(Module.SHIELD);
                if (sh > 0) {                                                                  // cinto emissor
                    box(ps, v, -4.7f, 9.4f, -2.7f, 4.7f, 11.8f, 2.7f, STEEL, light);
                    for (int i = 0; i < 4; i++) lamp(ps, v, -3.9f + i * 2.05f, 10, -3.1f, -2.4f + i * 2.05f, 11.2f, -2.7f, glow, i < sh && lit(r, Module.SHIELD), light);
                }
                if (r.level(Module.SUIT) > 0) {                                                // gola blindada
                    box(ps, v, -4.8f, -.7f, -2.8f - k, 4.8f, 1.3f, 2.8f, STEEL, light);
                    lamp(ps, v, -1.4f, -.2f, -3.2f - k, 1.4f, .6f, -2.8f - k, glow, lit(r, Module.SUIT), light);
                }
                if (r.level(Module.MAGNET) > 0) for (int s = 0; s < 2; s++) box(ps, v, -4.2f + s * 1.3f, 7, -3 - k, -3.2f + s * 1.3f, 9.2f, -2, s == 0 ? 0xD84038 : 0x3C68D8, light);
                if (r.level(Module.CHARGER) > 0) {
                    box(ps, v, 1.9f, 7, -2.9f - k, 4.2f, 9.2f, -2, DARK, light);
                    lamp(ps, v, 2.4f, 7.5f, -3.2f - k, 3.7f, 8.7f, -2.9f - k, 0xFFD84A, lit(r, Module.CHARGER), light);
                }
                if (r.level(Module.BLAST) > 0) {
                    box(ps, v, -1.8f, 8, 2, 1.8f, 11, 3.6f + k, DARK, light);
                    lamp(ps, v, -.9f, 8.8f, 3.6f + k, .9f, 10.3f, 4.1f + k, 0xFF3A2A, lit(r, Module.BLAST), light);
                }
                if (r.level(Module.TURBO) > 0) for (int s = -1; s <= 1; s += 2) {              // dois bocais
                    box(ps, v, s * 3.4f - 1.1f, 4.6f, 2.1f, s * 3.4f + 1.1f, 9, 4.8f + k, STEEL, light);
                    lamp(ps, v, s * 3.4f - .7f, 9, 2.6f, s * 3.4f + .7f, 9.6f, 4.3f + k, glow, lit(r, Module.TURBO), light);
                }
                if (r.level(Module.BLINK) > 0) {
                    box(ps, v, -1.3f, -2.6f, 2.2f, 1.3f, 1.2f, 3.8f + k, DARK, light);
                    lamp(ps, v, -.7f, -3.4f, 2.6f, .7f, -2.6f, 3.4f + k, 0xB070FF, lit(r, Module.BLINK), light);
                }
                if (r.level(Module.HOME) > 0) {                                                // farol no ombro
                    box(ps, v, 3, -1.6f, .6f, 4.6f, 0, 2.6f, STEEL, light);
                    lamp(ps, v, 3.3f, -3, .9f, 4.3f, -1.6f, 2.3f, 0x7CF0A8, lit(r, Module.HOME), light);
                }
                int sun = r.level(Module.SOLAR);
                if (sun > 0) {                                                                 // mochila com duas asas de paineis
                    box(ps, v, -2.4f, 1.4f, 2.2f, 2.4f, 7.6f, 3.8f + k, STEEL, light);
                    lamp(ps, v, -1, 2.4f, 3.8f + k, 1, 6.6f, 4.2f + k, glow, lit(r, Module.SOLAR), light);
                    for (int s = -1; s <= 1; s += 2) {
                        ps.pushPose();
                        ps.translate(s * 2.4f / 16, 0, 3.2f / 16);
                        ps.mulPose(Axis.YP.rotationDegrees(s * -24));
                        float w = 3.5f + sun * 1.3f;
                        box(ps, v, Math.min(0, s * w), .4f, 0, Math.max(0, s * w), 8.4f, .5f, STEEL, light);
                        for (int i = 0; i < 2; i++) {
                            float a = .5f + i * (w - .5f) / 2, b = a + (w - .5f) / 2 - .5f;
                            box(ps, v, Math.min(s * a, s * b), 1, -.15f, Math.max(s * a, s * b), 7.8f, .65f, CELL, lit(r, Module.SOLAR) ? Math.max(light, 0x90) : light);
                        }
                        ps.popPose();
                    }
                }
            }
            case "arm" -> {
                int row = 0;                                                                   // marcas das usinas: faixas acesas no ombro
                for (com.modtek.surgery.Docking.Mark m : com.modtek.surgery.Docking.Mark.values()) if (r.has(m) && m.ordinal() % 2 == (left ? 1 : 0)) {
                    float x = left ? 3 : -4.1f, y = -1.4f + row++ * 1.7f;
                    lamp(ps, v, x, y, -1.8f, x + 1.1f, y + 1.1f, 1.8f, m.color, true, light);
                }
                Module tool = left ? r.level(Module.PLASMA) > 0 ? Module.PLASMA : r.level(Module.CLAW) > 0 ? Module.CLAW : null : r.level(Module.DRILL) > 0 ? Module.DRILL : r.level(Module.WELDER) > 0 ? Module.WELDER : null;
                if (tool != null) tool(ps, v, tool, left ? 1 : -1, glow, lit(r, tool), light);
                int lv = r.level(Module.SERVO);
                if (lv == 0) return;
                float x0 = left ? -1.6f : -3.6f, x1 = x0 + 5.2f;
                box(ps, v, x0, 4.2f, -2.6f, x1, 8.2f, 2.6f, STEEL, light);
                float out = left ? x1 : x0;
                for (int i = 0; i < 4; i++) lamp(ps, v, Math.min(out, out + side * .4f), 4.8f + i * .8f, -1.6f, Math.max(out, out + side * .4f), 5.3f + i * .8f, 1.6f, glow, i < lv && lit(r, Module.SERVO), light);
            }
            case "leg" -> {
                if (r.level(Module.LIGHT) > 0) {                                               // prisma na canela
                    box(ps, v, -1.7f, 7.9f, -3.2f, 1.7f, 10.7f, -2, DARK, light);
                    lamp(ps, v, -1, 8.5f, -3.6f, 1, 10.1f, -3.2f, 0xFFD070, lit(r, Module.LIGHT), light);
                }
                if (r.level(Module.WAVE) > 0) {                                                // tambor no calcanhar
                    box(ps, v, -2.3f, 9, 2, 2.3f, 12, 3.4f, STEEL, light);
                    lamp(ps, v, -1.4f, 9.7f, 3.4f, 1.4f, 11.3f, 3.8f, 0x5FD8FF, lit(r, Module.WAVE), light);
                }
                if (r.level(Module.GRIP) > 0) {                                                // sola larga, acesa na borda
                    box(ps, v, -2.4f, 11, -3, 2.4f, 12.3f, 2.6f, DARK, light);
                    lamp(ps, v, -1.5f, 11.3f, -3.3f, 1.5f, 11.9f, -3, glow, lit(r, Module.GRIP), light);
                }
                if (r.level(Module.DASH) > 0) {                                                // propulsor do lado da canela
                    float x = left ? 2 : -3.2f;
                    box(ps, v, x, 7.4f, -1.2f, x + 1.2f, 10.8f, 1.8f, STEEL, light);
                    lamp(ps, v, x + .2f, 8, 1.8f, x + 1, 10.2f, 2.2f, glow, lit(r, Module.DASH), light);
                }
                int lv = r.level(Module.LEGS);
                if (lv == 0) return;
                box(ps, v, -2, 4, -3.1f, 2, 7.6f, -2, STEEL, light);
                lamp(ps, v, -1.1f, 5, -3.5f, 1.1f, 6.4f, -3.1f, glow, lit(r, Module.LEGS), light);
                box(ps, v, -1, 3.4f, 2, 1, 7, 3.4f, DARK, light);                               // pistao da panturrilha
                box(ps, v, -.6f, 7, 2.3f, .6f, 8 + lv * .8f, 3.1f, STEEL, light);
            }
            default -> {}
        }
    }

    // ------------------------------------------------------------------ forma mecha
    /** As placas grandes do gigante, formadas de metal liquido: {@code k} de 0 a 1 e o quanto ja se montou. */
    public static void mecha(PoseStack ps, MultiBufferSource buf, PlayerModel<?> m, int[] ramp, int glow, float k, int light) {
        ModelPart[] at = {m.head, m.body, m.rightArm, m.leftArm, m.rightLeg, m.leftLeg};
        String[] name = {"head", "body", "arm", "arm", "leg", "leg"};
        for (int i = 0; i < at.length; i++) {
            ps.pushPose();
            at[i].translateAndRotate(ps);
            mechaBone(ps, buf, name[i], i == 3 || i == 5, ramp, glow, k, light);
            ps.popPose();
        }
    }

    public static void mechaBone(PoseStack ps, MultiBufferSource buf, String bone, boolean left, int[] ramp, int glow, float k, int light) {
        VertexConsumer v = buf.getBuffer(PLATE);
        int plate = ramp[1], edge = ramp[2], dark = 0x2A323C, s = left ? 1 : -1;
        switch (bone) {
            case "head" -> {
                grow(ps, v, k, -5, -9.2f, -5, 5, -5.4f, 5, plate, light);                            // elmo
                grow(ps, v, k, -5.2f, -2.6f, -5.4f, 5.2f, .6f, 2, plate, light);                     // queixo
                for (int i = -1; i <= 1; i += 2) {                                                   // antenas em V
                    ps.pushPose();
                    ps.translate(i * 1.2f / 16, -8.4f / 16, -4.6f / 16);
                    ps.mulPose(com.mojang.math.Axis.ZP.rotationDegrees(i * 48));
                    grow(ps, v, k, -.8f, -6.4f, -.8f, .8f, 0, .6f, edge, light);
                    ps.popPose();
                }
                grow(ps, v, k, -1.4f, -9.8f, -5.8f, 1.4f, -7, -4.8f, mix(glow), LightTexture.FULL_BRIGHT);
                grow(ps, v, k, -4.4f, -5.2f, -5.3f, 4.4f, -3, -4.4f, mix(glow), LightTexture.FULL_BRIGHT);   // visor
            }
            case "body" -> {
                grow(ps, v, k, -5.6f, -.8f, -4.6f, 5.6f, 6.4f, -1.8f, plate, light);
                grow(ps, v, k, -2, 1.2f, -5.4f, 2, 5, -4.4f, mix(glow), LightTexture.FULL_BRIGHT);   // reator
                grow(ps, v, k, -3.6f, 6.4f, -3.6f, 3.6f, 10.2f, -1.8f, dark, light);
                grow(ps, v, k, -5, 10, -3.4f, 5, 13, 3.4f, plate, light);                            // cintura
                grow(ps, v, k, -5, -.6f, 2, 5, 9, 6, dark, light);                                   // mochila de voo
                for (int i = -1; i <= 1; i += 2) {
                    grow(ps, v, k, i * 3.4f - 1.7f, -3, 5.4f, i * 3.4f + 1.7f, 8, 8.6f, plate, light);
                    grow(ps, v, k, i * 3.4f - 1.1f, 8, 6, i * 3.4f + 1.1f, 9.4f, 8, mix(glow), LightTexture.FULL_BRIGHT);
                }
            }
            case "arm" -> {
                grow(ps, v, k, s - 3.6f, -4.6f, -4, s + 3.6f, 1.6f, 4, plate, light);                // ombro
                grow(ps, v, k, s * 4.2f - 1, -3.6f, -2.6f, s * 4.2f + 1, .6f, 2.6f, edge, light);
                grow(ps, v, k, s - 2.9f, 4.4f, -3, s + 2.9f, 10, 3, plate, light);                   // manopla
                grow(ps, v, k, s - 3.2f, 9.4f, -3.3f, s + 3.2f, 12.8f, 3.3f, dark, light);
                grow(ps, v, k, s * 3 - .5f, 5.2f, -1.4f, s * 3 + .5f, 9, 1.4f, mix(glow), LightTexture.FULL_BRIGHT);
            }
            default -> {
                grow(ps, v, k, -2.8f, 1, -2.9f, 2.8f, 5, 2.9f, dark, light);
                grow(ps, v, k, -3, 4.6f, -3.6f, 3, 10.4f, 2.8f, plate, light);                       // canela
                grow(ps, v, k, -1.8f, 3.8f, -4.4f, 1.8f, 6.6f, -3.4f, edge, light);                  // joelho
                grow(ps, v, k, -3.2f, 10.2f, -5, 3.2f, 12.6f, 3.4f, dark, light);                    // pe
            }
        }
    }

    /** Uma placa que nasce do proprio centro. */
    private static void grow(PoseStack ps, VertexConsumer v, float k, float x0, float y0, float z0, float x1, float y1, float z1, int rgb, int light) {
        float cx = (x0 + x1) / 2, cy = (y0 + y1) / 2, cz = (z0 + z1) / 2;
        box(ps, v, cx + (x0 - cx) * k, cy + (y0 - cy) * k, cz + (z0 - cz) * k, cx + (x1 - cx) * k, cy + (y1 - cy) * k, cz + (z1 - cz) * k, rgb, light);
    }

    /** Bola preta que engole a luz; raio em blocos. */
    public static void ball(PoseStack ps, MultiBufferSource buf, float r) {
        VertexConsumer v = buf.getBuffer(PLATE);
        int n = 10;
        for (int i = 0; i < n; i++) for (int j = 0; j < n * 2; j++) {
            double a0 = Math.PI * i / n, a1 = Math.PI * (i + 1) / n, b0 = Math.PI * j / n, b1 = Math.PI * (j + 1) / n;
            face(ps, v, 0x020106, 0, 0, 1, 0, dot(a0, b0, r, 0), dot(a0, b0, r, 1), dot(a0, b0, r, 2), dot(a1, b0, r, 0), dot(a1, b0, r, 1), dot(a1, b0, r, 2),
                    dot(a1, b1, r, 0), dot(a1, b1, r, 1), dot(a1, b1, r, 2), dot(a0, b1, r, 0), dot(a0, b1, r, 1), dot(a0, b1, r, 2));
        }
    }

    /** Aro chato e opaco no chao da pose, com a cor passando de dentro para fora. */
    public static void band(PoseStack ps, MultiBufferSource buf, float in, float out, int rgb) {
        VertexConsumer v = buf.getBuffer(PLATE);
        int n = 28;
        for (int i = 0; i < n; i++) {
            double a = Math.PI * 2 * i / n, b = Math.PI * 2 * (i + 1) / n;
            float ca = (float) Math.cos(a), sa = (float) Math.sin(a), cb = (float) Math.cos(b), sb = (float) Math.sin(b);
            float[][] q = {{ca * in, sa * in}, {ca * out, sa * out}, {cb * out, sb * out}, {cb * in, sb * in}};
            for (int j = 0; j < 8; j++) {                                                          // os dois lados, sem a borda da textura
                float[] c = q[j < 4 ? j : 7 - j];
                v.vertex(ps.last().pose(), c[0], 0, c[1]).color(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, 255).uv(.5f, .5f).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(ps.last().normal(), 0, 1, 0).endVertex();
            }
        }
    }

    private static float dot(double a, double b, float r, int axis) { return (float) (r * (axis == 1 ? Math.cos(a) : Math.sin(a) * (axis == 0 ? Math.cos(b) : Math.sin(b)))); }

    /** Uma ferramenta por braco, a primeira que houver: esquerda plasma ou garra, direita broca ou solda. */
    private static void tool(PoseStack ps, VertexConsumer v, Module m, int side, int glow, boolean on, int light) {
        float x = side;
        switch (m) {
            case PLASMA -> {
                box(ps, v, x - 1.3f, 3, -4.6f, x + 1.3f, 11, -2.3f, DARK, light);
                box(ps, v, x - 1.6f, 9, -4.9f, x + 1.6f, 10.4f, -2, STEEL, light);
                lamp(ps, v, x - .7f, 11, -4, x + .7f, 11.8f, -2.7f, glow, on, light);
            }
            case CLAW -> {
                box(ps, v, x - 2.2f, 9.2f, -2.4f, x + 2.2f, 10.6f, 2.4f, STEEL, light);
                for (int i = -1; i <= 1; i++) box(ps, v, x + i * 1.5f - .4f, 10.6f, -2.2f, x + i * 1.5f + .4f, 13.4f, -1.2f, DARK, light);
            }
            case DRILL -> {
                box(ps, v, x - 2.3f, 9.4f, -2.3f, x + 2.3f, 10.8f, 2.3f, DARK, light);
                box(ps, v, x - 1.7f, 10.8f, -1.7f, x + 1.7f, 12.2f, 1.7f, STEEL, light);
                box(ps, v, x - 1.1f, 12.2f, -1.1f, x + 1.1f, 13.5f, 1.1f, STEEL, light);
                box(ps, v, x - .5f, 13.5f, -.5f, x + .5f, 14.8f, .5f, STEEL, light);
            }
            default -> {
                box(ps, v, x - .8f, 6, -4, x + .8f, 10.6f, -2.3f, STEEL, light);
                lamp(ps, v, x - .4f, 10.6f, -3.6f, x + .4f, 11.6f, -2.8f, 0x8FD8FF, on, light);
            }
        }
    }

    private static void lamp(PoseStack ps, VertexConsumer v, float x0, float y0, float z0, float x1, float y1, float z1, int rgb, boolean on, int light) {
        box(ps, v, x0, y0, z0, x1, y1, z1, on ? mix(rgb) : 0x1C232B, on ? LightTexture.FULL_BRIGHT : light);
    }

    /** Um pouco para o branco: aceso. */
    private static int mix(int c) { return (c >> 16 & 255) + (255 - (c >> 16 & 255)) / 3 << 16 | (c >> 8 & 255) + (255 - (c >> 8 & 255)) / 3 << 8 | (c & 255) + (255 - (c & 255)) / 3; }

    private static void box(PoseStack ps, VertexConsumer v, float x0, float y0, float z0, float x1, float y1, float z1, int rgb, int light) {
        x0 /= 16; y0 /= 16; z0 /= 16; x1 /= 16; y1 /= 16; z1 /= 16;
        face(ps, v, rgb, light, 0, 0, -1, x0, y0, z0, x1, y0, z0, x1, y1, z0, x0, y1, z0);
        face(ps, v, rgb, light, 0, 0, 1, x1, y0, z1, x0, y0, z1, x0, y1, z1, x1, y1, z1);
        face(ps, v, rgb, light, -1, 0, 0, x0, y0, z1, x0, y0, z0, x0, y1, z0, x0, y1, z1);
        face(ps, v, rgb, light, 1, 0, 0, x1, y0, z0, x1, y0, z1, x1, y1, z1, x1, y1, z0);
        face(ps, v, rgb, light, 0, -1, 0, x0, y0, z1, x1, y0, z1, x1, y0, z0, x0, y0, z0);
        face(ps, v, rgb, light, 0, 1, 0, x0, y1, z0, x1, y1, z0, x1, y1, z1, x0, y1, z1);
    }

    private static void face(PoseStack ps, VertexConsumer v, int rgb, int light, float nx, float ny, float nz, float... p) {
        for (int i = 0; i < 4; i++) v.vertex(ps.last().pose(), p[i * 3], p[i * 3 + 1], p[i * 3 + 2]).color(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, 255).uv(i == 1 || i == 2 ? 1 : 0, i > 1 ? 1 : 0)
                .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(ps.last().normal(), nx, ny, nz).endVertex();
    }
}
