package com.modtek.sovereign.client.fx;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
/** Stub minimo para DroneShape. */
public final class DroneShape {
    public static final float SIZE = 1.0f;
    public interface Sink { void quad(float[] p, int color); }
    private DroneShape() {}
    public static void render(PoseStack ps, MultiBufferSource buf, float age, int light) {}
    public static void build(float a, float b, int[] s, int[] t, int p, float f1, float f2, Sink out) {}
}
