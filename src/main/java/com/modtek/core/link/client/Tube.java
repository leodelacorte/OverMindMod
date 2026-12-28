package com.modtek.core.link.client;

import com.modtek.ModTek;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.List;
import java.util.function.ToIntFunction;

/** Tubo de lados retos ao longo de um caminho: cabos, mangueiras e a coluna de metal liquido. */
@OnlyIn(Dist.CLIENT)
public final class Tube {
    private static final ResourceLocation TEX = ModTek.id("textures/entity/cabo_link.png");
    public static final RenderType TYPE = RenderType.entitySolid(TEX);

    private Tube() {}

    /** Liso, sem os aneis de borracha: metal liquido. */
    public static void smooth(VertexConsumer vc, PoseStack.Pose pose, List<Vec3> pts, float r, int sides, int rgb, ToIntFunction<Vec3> light) { draw(vc, pose, pts, 1, r, sides, rgb, light, 0); }

    public static void draw(VertexConsumer vc, PoseStack.Pose pose, List<Vec3> pts, float grow, float r, int sides, int rgb, ToIntFunction<Vec3> light) { draw(vc, pose, pts, grow, r, sides, rgb, light, 1); }

    /** Desenha ate a fracao {@code grow} do caminho (0..1), com tampa nas duas pontas. */
    private static void draw(VertexConsumer vc, PoseStack.Pose pose, List<Vec3> pts, float grow, float r, int sides, int rgb, ToIntFunction<Vec3> light, float rings) {
        int n = pts.size();
        float end = (n - 1) * Mth.clamp(grow, 0, 1);
        if (n < 2 || end < .01f) return;
        Vec3 right = null;
        Vec3[] ring0 = null, nor0 = null;
        float v0 = .17f;
        int l0 = 0;
        int last = Mth.ceil(end);
        for (int i = 0; i <= last; i++) {
            Vec3 p = i > end ? pts.get(i - 1).lerp(pts.get(i), end - (i - 1)) : pts.get(i);
            Vec3 t = pts.get(Math.min(n - 1, i + 1)).subtract(pts.get(Math.max(0, i - 1))).normalize();
            if (right == null) right = Math.abs(t.y) > .9 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0).cross(t);
            right = right.subtract(t.scale(right.dot(t))).normalize();                    // o mesmo lado o caminho todo: o tubo nao torce
            Vec3 up = t.cross(right);
            Vec3[] ring = new Vec3[sides + 1], nor = new Vec3[sides + 1];
            for (int k = 0; k <= sides; k++) {
                double a = (k + .5) * Math.PI * 2 / sides;
                nor[k] = right.scale(Math.cos(a)).add(up.scale(Math.sin(a)));
                ring[k] = p.add(nor[k].scale(r));
            }
            int l = light.applyAsInt(p);
            float v = ring0 == null ? .17f : v0 + rings * (float) p.distanceTo(center(ring0, sides));
            if (ring0 == null) cap(vc, pose, ring, t.scale(-1), sides, rgb, l);
            else for (int k = 0; k < sides; k++) {
                Vec3 f = nor[k].add(nor[k + 1]).normalize();
                put(vc, pose, ring0[k], f, k / (float) sides, v0, rgb, l0);
                put(vc, pose, ring0[k + 1], f, (k + 1f) / sides, v0, rgb, l0);
                put(vc, pose, ring[k + 1], f, (k + 1f) / sides, v, rgb, l);
                put(vc, pose, ring[k], f, k / (float) sides, v, rgb, l);
            }
            if (i == last) cap(vc, pose, ring, t, sides, rgb, l);
            ring0 = ring;
            v0 = v;
            l0 = l;
        }
    }

    private static Vec3 center(Vec3[] ring, int sides) {
        Vec3 c = Vec3.ZERO;
        for (int i = 0; i < sides; i++) c = c.add(ring[i]);
        return c.scale(1.0 / sides);
    }

    /** Tampa: uma fatia por par de lados, vista dos dois lados. */
    private static void cap(VertexConsumer vc, PoseStack.Pose pose, Vec3[] ring, Vec3 n, int sides, int rgb, int l) {
        Vec3 c = center(ring, sides);
        for (int k = 0; k < sides; k++) for (int flip = 0; flip < 2; flip++) {
            Vec3 a = ring[flip == 0 ? k : k + 1], b = ring[flip == 0 ? k + 1 : k];
            put(vc, pose, c, n, .5f, .2f, rgb, l);
            put(vc, pose, c, n, .5f, .2f, rgb, l);
            put(vc, pose, a, n, .5f, .2f, rgb, l);
            put(vc, pose, b, n, .5f, .2f, rgb, l);
        }
    }

    private static void put(VertexConsumer vc, PoseStack.Pose pose, Vec3 p, Vec3 n, float u, float v, int rgb, int light) {
        vc.vertex(pose.pose(), (float) p.x, (float) p.y, (float) p.z).color(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, 255).uv(u, v)
                .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(pose.normal(), (float) n.x, (float) n.y, (float) n.z).endVertex();
    }
}
