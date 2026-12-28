package com.modtek.core.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/**
 * World-proportional UV box renderer for Create-style unified multiblock machines.
 * Eliminates texture stretching completely by computing UV coordinates directly from
 * each face's real physical width/height/depth (1.0 block = 1.0 texture repeat),
 * while keeping exact 0..1 UVs for dedicated screens and gauge dials.
 */
@OnlyIn(Dist.CLIENT)
public final class UnifiedMultiblockRender {
    private UnifiedMultiblockRender() {}

    /** Renders an opaque box with crisp world-proportional UVs (zero stretching on beams/pillars/pipes). */
    public static void tiledBox(PoseStack pose, MultiBufferSource buffers, ResourceLocation tex,
                                float x0, float y0, float z0, float x1, float y1, float z1,
                                int light, int overlay) {
        emitBox(pose, buffers.getBuffer(RenderType.entitySolid(tex)),
                x0, y0, z0, x1, y1, z1, 1f, 1f, 1f, 1f, light, overlay, true);
    }

    /** Renders an opaque box with exact 0..1 UVs (for dedicated console screens and analog gauge dials). */
    public static void fittedBox(PoseStack pose, MultiBufferSource buffers, ResourceLocation tex,
                                 float x0, float y0, float z0, float x1, float y1, float z1,
                                 int light, int overlay) {
        emitBox(pose, buffers.getBuffer(RenderType.entitySolid(tex)),
                x0, y0, z0, x1, y1, z1, 1f, 1f, 1f, 1f, light, overlay, false);
    }

    /** Renders a seamless borderless panoramic glass pane (0..1 UV, zero repeated borders). */
    public static void glassBox(PoseStack pose, VertexConsumer vc,
                                float x0, float y0, float z0, float x1, float y1, float z1,
                                float r, float g, float b, float a, int light, int overlay) {
        emitBox(pose, vc, x0, y0, z0, x1, y1, z1, r, g, b, a, light, overlay, false);
    }

    private static void emitBox(PoseStack pose, VertexConsumer vc,
                                float x0, float y0, float z0, float x1, float y1, float z1,
                                float r, float g, float b, float a, int light, int overlay, boolean tiled) {
        Matrix4f m = pose.last().pose();
        Matrix3f n = pose.last().normal();

        float dx = tiled ? Math.max(0.0625f, Math.abs(x1 - x0)) : 1.0f;
        float dy = tiled ? Math.max(0.0625f, Math.abs(y1 - y0)) : 1.0f;
        float dz = tiled ? Math.max(0.0625f, Math.abs(z1 - z0)) : 1.0f;

        // North (-Z): width = dx, height = dy
        vc.vertex(m, x0, y0, z0).color(r, g, b, a).uv(0, dy).overlayCoords(overlay).uv2(light).normal(n, 0, 0, -1).endVertex();
        vc.vertex(m, x0, y1, z0).color(r, g, b, a).uv(0, 0).overlayCoords(overlay).uv2(light).normal(n, 0, 0, -1).endVertex();
        vc.vertex(m, x1, y1, z0).color(r, g, b, a).uv(dx, 0).overlayCoords(overlay).uv2(light).normal(n, 0, 0, -1).endVertex();
        vc.vertex(m, x1, y0, z0).color(r, g, b, a).uv(dx, dy).overlayCoords(overlay).uv2(light).normal(n, 0, 0, -1).endVertex();

        // South (+Z): width = dx, height = dy
        vc.vertex(m, x1, y0, z1).color(r, g, b, a).uv(0, dy).overlayCoords(overlay).uv2(light).normal(n, 0, 0, 1).endVertex();
        vc.vertex(m, x1, y1, z1).color(r, g, b, a).uv(0, 0).overlayCoords(overlay).uv2(light).normal(n, 0, 0, 1).endVertex();
        vc.vertex(m, x0, y1, z1).color(r, g, b, a).uv(dx, 0).overlayCoords(overlay).uv2(light).normal(n, 0, 0, 1).endVertex();
        vc.vertex(m, x0, y0, z1).color(r, g, b, a).uv(dx, dy).overlayCoords(overlay).uv2(light).normal(n, 0, 0, 1).endVertex();

        // West (-X): width = dz, height = dy
        vc.vertex(m, x0, y0, z1).color(r, g, b, a).uv(0, dy).overlayCoords(overlay).uv2(light).normal(n, -1, 0, 0).endVertex();
        vc.vertex(m, x0, y1, z1).color(r, g, b, a).uv(0, 0).overlayCoords(overlay).uv2(light).normal(n, -1, 0, 0).endVertex();
        vc.vertex(m, x0, y1, z0).color(r, g, b, a).uv(dz, 0).overlayCoords(overlay).uv2(light).normal(n, -1, 0, 0).endVertex();
        vc.vertex(m, x0, y0, z0).color(r, g, b, a).uv(dz, dy).overlayCoords(overlay).uv2(light).normal(n, -1, 0, 0).endVertex();

        // East (+X): width = dz, height = dy
        vc.vertex(m, x1, y0, z0).color(r, g, b, a).uv(0, dy).overlayCoords(overlay).uv2(light).normal(n, 1, 0, 0).endVertex();
        vc.vertex(m, x1, y1, z0).color(r, g, b, a).uv(0, 0).overlayCoords(overlay).uv2(light).normal(n, 1, 0, 0).endVertex();
        vc.vertex(m, x1, y1, z1).color(r, g, b, a).uv(dz, 0).overlayCoords(overlay).uv2(light).normal(n, 1, 0, 0).endVertex();
        vc.vertex(m, x1, y0, z1).color(r, g, b, a).uv(dz, dy).overlayCoords(overlay).uv2(light).normal(n, 1, 0, 0).endVertex();

        // Up (+Y): width = dx, depth = dz
        vc.vertex(m, x0, y1, z0).color(r, g, b, a).uv(0, 0).overlayCoords(overlay).uv2(light).normal(n, 0, 1, 0).endVertex();
        vc.vertex(m, x0, y1, z1).color(r, g, b, a).uv(0, dz).overlayCoords(overlay).uv2(light).normal(n, 0, 1, 0).endVertex();
        vc.vertex(m, x1, y1, z1).color(r, g, b, a).uv(dx, dz).overlayCoords(overlay).uv2(light).normal(n, 0, 1, 0).endVertex();
        vc.vertex(m, x1, y1, z0).color(r, g, b, a).uv(dx, 0).overlayCoords(overlay).uv2(light).normal(n, 0, 1, 0).endVertex();

        // Down (-Y): width = dx, depth = dz
        vc.vertex(m, x0, y0, z1).color(r, g, b, a).uv(0, 0).overlayCoords(overlay).uv2(light).normal(n, 0, -1, 0).endVertex();
        vc.vertex(m, x0, y0, z0).color(r, g, b, a).uv(0, dz).overlayCoords(overlay).uv2(light).normal(n, 0, -1, 0).endVertex();
        vc.vertex(m, x1, y0, z0).color(r, g, b, a).uv(dx, dz).overlayCoords(overlay).uv2(light).normal(n, 0, -1, 0).endVertex();
        vc.vertex(m, x1, y0, z1).color(r, g, b, a).uv(dx, 0).overlayCoords(overlay).uv2(light).normal(n, 0, -1, 0).endVertex();
    }
}
