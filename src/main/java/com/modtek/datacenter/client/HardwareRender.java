package com.modtek.datacenter.client;

import org.joml.Matrix4f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/** Ajudantes dos renderizadores de hardware: peca instalada (o proprio icone do tier, em placa fina) e LEDs. */
@OnlyIn(Dist.CLIENT)
final class HardwareRender {
    private HardwareRender() {}

    /** Desenha o item centrado em (x, y, z) do bloco, no plano X-Y, com escala s; rotY gira em volta de Y; rotZ no plano. */
    static void part(PoseStack pose, MultiBufferSource buffers, Level level, ItemStack stack, float x, float y, float z,
                     float s, float rotY, float rotZ, int light) {
        if (stack.isEmpty()) return;
        pose.pushPose();
        pose.translate(x, y, z);
        if (rotY != 0) pose.mulPose(Axis.YP.rotationDegrees(rotY));
        if (rotZ != 0) pose.mulPose(Axis.ZP.rotationDegrees(rotZ));
        pose.scale(s, s, s);
        Minecraft.getInstance().getItemRenderer().renderStatic(stack, ItemDisplayContext.NONE, light, OverlayTexture.NO_OVERLAY,
                pose, buffers, level, 0);
        pose.popPose();
    }

    /** Caixa de brilho aditivo (LED), faces dos dois lados. */
    static void glow(VertexConsumer vc, Matrix4f m, float x0, float y0, float z0, float x1, float y1, float z1, int rgb, int alpha) {
        int r = (rgb >> 16) & 0xFF, g = (rgb >> 8) & 0xFF, b = rgb & 0xFF, a = Mth.clamp(alpha, 0, 255);
        float[][][] faces = {
                {{x0, y0, z0}, {x1, y0, z0}, {x1, y1, z0}, {x0, y1, z0}},
                {{x0, y0, z1}, {x1, y0, z1}, {x1, y1, z1}, {x0, y1, z1}},
                {{x0, y0, z0}, {x0, y0, z1}, {x0, y1, z1}, {x0, y1, z0}},
                {{x1, y0, z0}, {x1, y0, z1}, {x1, y1, z1}, {x1, y1, z0}},
                {{x0, y1, z0}, {x1, y1, z0}, {x1, y1, z1}, {x0, y1, z1}},
                {{x0, y0, z0}, {x1, y0, z0}, {x1, y0, z1}, {x0, y0, z1}}};
        for (float[][] f : faces) {
            for (int i = 0; i < 4; i++) vc.vertex(m, f[i][0], f[i][1], f[i][2]).color(r, g, b, a).endVertex();
            for (int i = 3; i >= 0; i--) vc.vertex(m, f[i][0], f[i][1], f[i][2]).color(r, g, b, a).endVertex();
        }
    }
}
