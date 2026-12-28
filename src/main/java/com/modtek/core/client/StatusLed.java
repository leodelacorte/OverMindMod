package com.modtek.core.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.joml.Matrix4f;

/**
 * Luz de estado padrao do mod (verde respirando = trabalhando, ambar piscando = parada com problema, cinza = sem nada
 * para fazer), para as maquinas com renderizador proprio. Fica no canto da frente (x 1,5..2, y 3..5,5 px), por cima
 * da lampada ambar que o Torno e o Corte a Arco ja tinham. O pose ja deve estar virado como o bloco (frente = norte).
 */
@OnlyIn(Dist.CLIENT)
public final class StatusLed {
    public enum State { WORKING, PROBLEM, IDLE }

    private StatusLed() {}

    /** @param z profundidade da face da frente naquele ponto, em pixels do modelo */
    public static void draw(PoseStack pose, MultiBufferSource buf, BlockPos at, State st, float time, float z) {
        draw(pose, buf, at, st, time, 1.5f, 3f, 2f, 5.5f, z);
    }

    public static void draw(PoseStack pose, MultiBufferSource buf, BlockPos at, State st, float time,
                            float x0, float y0, float x1, float y1, float z) {
        int rgb;
        float b;
        switch (st) {
            case WORKING -> { rgb = 0x6CF08C; b = 0.78f + 0.22f * Mth.sin(time * 0.09f); }
            case PROBLEM -> { rgb = 0xFFA830; b = time % 20 < 11 ? 1f : 0.3f; }
            default -> { rgb = 0x3A3F46; b = 1f; }
        }
        int r = (int) ((rgb >> 16 & 255) * b), g = (int) ((rgb >> 8 & 255) * b), bl = (int) ((rgb & 255) * b);
        float zz = (z - 0.03f) / 16f;
        VertexConsumer vc = buf.getBuffer(RenderType.debugQuads());          // cor pura, sem sombra: parece acesa
        Matrix4f m = pose.last().pose();
        vc.vertex(m, x0 / 16f, y0 / 16f, zz).color(r, g, bl, 255).endVertex();
        vc.vertex(m, x0 / 16f, y1 / 16f, zz).color(r, g, bl, 255).endVertex();
        vc.vertex(m, x1 / 16f, y1 / 16f, zz).color(r, g, bl, 255).endVertex();
        vc.vertex(m, x1 / 16f, y0 / 16f, zz).color(r, g, bl, 255).endVertex();
        if (st != State.IDLE && b > 0.5f && Fx.near(at, 24)) {
            Fx.glow(pose, buf, (x0 + x1) / 32f, (y0 + y1) / 32f, zz - 0.01f, 0.13f, rgb, 0.45f * b);
        }
    }
}
