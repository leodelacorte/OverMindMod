package com.modtek.hardware.client;

import com.modtek.ModTek;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/**
 * Pinta caixas coloridas em coordenadas da mesa, em pixels: u para a direita de quem senta, h para cima, v para longe.
 * O topo da mesa fica em h = {@link #TOP}.
 */
public final class HwPaint {
    static final float TOP = 14;
    static final int BRIGHT = 0xF000F0;
    private static final ResourceLocation WHITE = ModTek.id("textures/block/hw_white.png");

    final PoseStack pose;
    private final VertexConsumer out;
    private final int light;

    public HwPaint(PoseStack pose, MultiBufferSource buf, int light) {
        this.pose = pose;
        this.out = buf.getBuffer(RenderType.entityCutoutNoCull(WHITE));
        this.light = light;
    }

    public void box(double u0, double h0, double v0, double u1, double h1, double v1, int rgb) { cube(u0, h0, v0, u1, h1, v1, rgb, light); }

    /** Peca acesa: nao escurece. */
    public void glow(double u0, double h0, double v0, double u1, double h1, double v1, int rgb) { cube(u0, h0, v0, u1, h1, v1, rgb, BRIGHT); }

    /** Caixa pelo centro, com a base em h. */
    public void at(double u, double h, double v, double du, double dh, double dv, int rgb) { box(u - du / 2, h, v - dv / 2, u + du / 2, h + dh, v + dv / 2, rgb); }

    public void light(double u, double h, double v, double du, double dh, double dv, int rgb) { glow(u - du / 2, h, v - dv / 2, u + du / 2, h + dh, v + dv / 2, rgb); }

    /** Desenha girado em volta do eixo vertical que passa por (u, v). */
    public void turn(double u, double h, double v, double deg, Runnable draw) { rotate(Axis.YP, u, h, v, deg, draw); }

    /** Inclinado para os lados (em volta do eixo que aponta para o jogador). */
    void tilt(double u, double h, double v, double deg, Runnable draw) { rotate(Axis.ZP, u, h, v, deg, draw); }

    /** Inclinado para a frente e para tras. */
    void lean(double u, double h, double v, double deg, Runnable draw) { rotate(Axis.XP, u, h, v, deg, draw); }

    private void rotate(Axis axis, double u, double h, double v, double deg, Runnable draw) {
        pose.pushPose();
        pose.translate(u / 16, h / 16, -v / 16);
        pose.mulPose(axis.rotationDegrees((float) deg));
        pose.translate(-u / 16, -h / 16, v / 16);
        draw.run();
        pose.popPose();
    }

    private void cube(double u0, double h0, double v0, double u1, double h1, double v1, int rgb, int lm) {
        float x0 = (float) u0 / 16, x1 = (float) u1 / 16, y0 = (float) h0 / 16, y1 = (float) h1 / 16, z0 = (float) -v1 / 16, z1 = (float) -v0 / 16;
        boolean flat = lm == BRIGHT;
        face(rgb, lm, 1f, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0);
        face(rgb, lm, flat ? .9f : .8f, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1);      // frente
        face(rgb, lm, flat ? .85f : .5f, x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0);     // fundo
        face(rgb, lm, flat ? .85f : .65f, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0);
        face(rgb, lm, flat ? .85f : .65f, x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1);
        face(rgb, lm, .4f, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1);
    }

    private void face(int rgb, int lm, float shade, float ax, float ay, float az, float bx, float by, float bz, float cx, float cy, float cz, float dx, float dy, float dz) {
        Matrix4f m = pose.last().pose();
        Matrix3f n = pose.last().normal();
        int r = (int) ((rgb >> 16 & 255) * shade), g = (int) ((rgb >> 8 & 255) * shade), b = (int) ((rgb & 255) * shade);
        vertex(m, n, ax, ay, az, r, g, b, 0, 0, lm);
        vertex(m, n, bx, by, bz, r, g, b, 0, 1, lm);
        vertex(m, n, cx, cy, cz, r, g, b, 1, 1, lm);
        vertex(m, n, dx, dy, dz, r, g, b, 1, 0, lm);
    }

    private void vertex(Matrix4f m, Matrix3f n, float x, float y, float z, int r, int g, int b, float tu, float tv, int lm) {
        out.vertex(m, x, y, z).color(r, g, b, 255).uv(tu, tv).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(lm).normal(n, 0, 1, 0).endVertex();
    }
}
