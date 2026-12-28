package com.modtek.machines.arcreactor.client;

import java.util.Random;

import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import com.modtek.ModTek;
import com.modtek.core.client.PartialModels;
import com.modtek.core.ModBlocks;
import com.modtek.core.client.MultiblockHologramHelper;
import com.modtek.machines.arcreactor.ArcGas;
import com.modtek.machines.arcreactor.ArcReactorControllerBlock;
import com.modtek.machines.arcreactor.ArcReactorControllerBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/**
 * Raios do Reator de Arco, desenhados pelo terminal (brilho aditivo, sem textura): 2 a 3 raios em zigue-zague entre
 * a ponta do eletrodo de baixo (y + 1,75) e a do eletrodo de cima (y + 3,25), redesenhados a cada 2 ticks (1 em Alta
 * Tensao), com ramos finos que dancam ate o vidro (globo de plasma) e um nucleo de brilho suave. Cor pelo gas
 * (argonio violeta, neonio ambar, xenonio branco-ciano); mais grossos e agitados em Alta Tensao.
 */
@OnlyIn(Dist.CLIENT)
public class ArcReactorRenderer implements BlockEntityRenderer<ArcReactorControllerBlockEntity> {
    /** Maquina formada inteira (malha OBJ gerada pelo padrao da Era 2, tools/era2/era2.py). */
    public static final ResourceLocation SHELL = new ResourceLocation(ModTek.MOD_ID, "block/arc_reactor_shell");
    public static final ResourceLocation SHELL_GLASS = new ResourceLocation(ModTek.MOD_ID, "block/arc_reactor_shell_glass");

    public ArcReactorRenderer(BlockEntityRendererProvider.Context ctx) {
    }

    private static final float LOW = 1.75f, HIGH = 3.25f;


    @Override
    public void render(ArcReactorControllerBlockEntity be, float pt, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        inside(be, pt, pose, buffers, light, overlay);
        com.modtek.core.client.ShellRender.glass(be, buffers);
    }

    private void inside(ArcReactorControllerBlockEntity be, float pt, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        com.modtek.core.client.ShellRender.begin(be, pose);                    // origem: para a animacao de desmontar
        Level level = be.getLevel();
        if (level == null) return;
        if (!be.isFormed()) {
            com.modtek.core.client.ShellRender.unformed(be, pose, buffers);
            renderHologramGuide(be, level, pose, buffers);
            return;
        }

        BlockPos rel = be.baseCenter().subtract(be.getBlockPos());
        Direction facing = be.getBlockState().getValue(ArcReactorControllerBlock.FACING);
        float yRot = switch (facing) {
            case SOUTH -> 180.0F;
            case WEST -> 90.0F;
            case EAST -> -90.0F;
            default -> 0.0F;
        };
        int worldLight = LevelRenderer.getLightColor(level, be.baseCenter().above(2));

        // ---- 1. UNIFIED 3x5x3 CREATE-STYLE ARC REACTOR SHELL
        pose.pushPose();
        pose.translate(rel.getX() + 0.5, rel.getY(), rel.getZ() + 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(yRot));
        com.modtek.core.client.ShellRender.draw(be, pose, buffers, SHELL, worldLight, overlay, be.arcStrength(), pt, new float[]{0, 73, 0});
        pose.popPose();

        // ---- 2. PLASMA LIGHTNING ARCS BETWEEN ELECTRODES
        float arc = be.arcStrength();
        if (arc < 0.03f || be.gas() == ArcGas.NONE) {
            return;
        }
        boolean oc = be.overclock();
        int rgb = be.gas().color;
        int r = (rgb >> 16) & 0xFF, g = (rgb >> 8) & 0xFF, b = rgb & 0xFF;
        long time = be.getLevel().getGameTime();
        com.modtek.core.client.Fx.glow(pose, buffers, rel.getX() + 0.5f, rel.getY() + 2.5f, rel.getZ() + 0.5f, 1.6f * arc, rgb, 0.55f * arc * (0.85f + 0.15f * (float) Math.sin(time * 0.9)));
        VertexConsumer vc = buffers.getBuffer(RenderType.lightning());

        pose.pushPose();
        pose.translate(rel.getX() + 0.5, rel.getY(), rel.getZ() + 0.5);
        Matrix4f m = pose.last().pose();

        // clarao do arco lavando o vidro por dentro (lista nova, area 4): 4 paredes, tremendo junto com o arco
        float flick = 0.55f + 0.45f * (float) Math.abs(Math.sin(time * 1.7 + Math.sin(time * 0.37) * 3));
        float wash = 0.07f * arc * flick * (oc ? 1.4f : 1f), sr = 1.40f;
        for (int k = -3; k < 3; k++) {                                        // casca de luz por dentro da esfera
            float a0 = k * Mth.PI / 9f, a1 = (k + 1) * Mth.PI / 9f, r0 = sr * Mth.cos(a0), r1 = sr * Mth.cos(a1), y0 = 2.5f + sr * Mth.sin(a0), y1 = 2.5f + sr * Mth.sin(a1);
            for (int n = 0; n < 12; n++) {
                float t0 = n * Mth.TWO_PI / 12, t1 = (n + 1) * Mth.TWO_PI / 12;
                com.modtek.core.client.Fx.quad(vc, m, r0 * Mth.cos(t0), y0, r0 * Mth.sin(t0), r0 * Mth.cos(t1), y0, r0 * Mth.sin(t1),
                        r1 * Mth.cos(t1), y1, r1 * Mth.sin(t1), r1 * Mth.cos(t0), y1, r1 * Mth.sin(t0), rgb, wash);
            }
        }

        // nucleo de brilho suave em volta do arco
        for (int k = 0; k < 3; k++) {
            float rr = 0.12f + k * 0.1f;
            column(vc, m, rr, LOW + 0.1f, HIGH - 0.1f, r, g, b, Math.round((oc ? 34 : 24) * arc / (k + 1)));
        }

        Random rnd = new Random(time / (oc ? 1 : 2) * 7919L + be.getBlockPos().asLong());
        int bolts = oc ? 3 : 2;
        float amp = oc ? 0.2f : 0.13f, width = (oc ? 0.035f : 0.025f) * (0.5f + 0.5f * arc);
        int steps = 12;
        for (int s = 0; s < bolts; s++) {
            Vector3f prev = new Vector3f(0, LOW, 0);
            for (int i = 1; i <= steps; i++) {
                float t = i / (float) steps;
                float taper = Mth.sin(t * Mth.PI);
                Vector3f next = i == steps ? new Vector3f(0, HIGH, 0)
                        : new Vector3f((rnd.nextFloat() - .5f) * 2 * amp * taper, Mth.lerp(t, LOW, HIGH), (rnd.nextFloat() - .5f) * 2 * amp * taper);
                segment(vc, m, prev, next, width * 3f, r, g, b, Math.round(70 * arc));     // halo colorido
                segment(vc, m, prev, next, width, 255, 255, 255, Math.round(230 * arc));    // nucleo branco
                if (rnd.nextFloat() < (oc ? 0.35f : 0.2f)) branch(vc, m, rnd, next, width, r, g, b, arc);
                prev = next;
            }
        }
        pose.popPose();
    }

    /** Ramo fino do ponto do raio ate perto do vidro (raio 1,3 do centro). */
    private static void branch(VertexConsumer vc, Matrix4f m, Random rnd, Vector3f from, float width, int r, int g, int b, float arc) {
        float ang = rnd.nextFloat() * Mth.TWO_PI;
        Vector3f end = new Vector3f(Mth.cos(ang) * 1.25f, from.y + (rnd.nextFloat() - .5f) * 0.7f, Mth.sin(ang) * 1.25f);
        Vector3f prev = new Vector3f(from);
        for (int i = 1; i <= 3; i++) {
            float t = i / 3f;
            Vector3f next = new Vector3f(Mth.lerp(t, from.x, end.x) + (i < 3 ? (rnd.nextFloat() - .5f) * 0.08f : 0),
                    Mth.lerp(t, from.y, end.y) + (i < 3 ? (rnd.nextFloat() - .5f) * 0.08f : 0),
                    Mth.lerp(t, from.z, end.z) + (i < 3 ? (rnd.nextFloat() - .5f) * 0.08f : 0));
            int a = Math.round(150 * arc * (1f - t * 0.6f));
            segment(vc, m, prev, next, width * 0.6f, Math.min(255, r + 40), Math.min(255, g + 40), Math.min(255, b + 40), a);
            prev = next;
        }
    }

    /** Fita em cruz (2 quads perpendiculares, dos dois lados) de a ate b. */
    public static void segment(VertexConsumer vc, Matrix4f m, Vector3f a, Vector3f b, float w, int r, int g, int bl, int al) {
        Vector3f d = new Vector3f(b).sub(a);
        if (d.lengthSquared() < 1e-6f) return;
        d.normalize();
        Vector3f p1 = Math.abs(d.y) > 0.9f ? new Vector3f(1, 0, 0) : new Vector3f(0, 1, 0);
        p1.cross(d).normalize().mul(w);
        Vector3f p2 = new Vector3f(d).cross(p1).normalize().mul(w);
        quad(vc, m, a, b, p1, r, g, bl, al);
        quad(vc, m, a, b, p2, r, g, bl, al);
    }

    private static void quad(VertexConsumer vc, Matrix4f m, Vector3f a, Vector3f b, Vector3f p, int r, int g, int bl, int al) {
        al = Mth.clamp(al, 0, 255);
        float[][] v = {{a.x - p.x, a.y - p.y, a.z - p.z}, {b.x - p.x, b.y - p.y, b.z - p.z},
                {b.x + p.x, b.y + p.y, b.z + p.z}, {a.x + p.x, a.y + p.y, a.z + p.z}};
        for (int i = 0; i < 4; i++) vc.vertex(m, v[i][0], v[i][1], v[i][2]).color(r, g, bl, al).endVertex();
        for (int i = 3; i >= 0; i--) vc.vertex(m, v[i][0], v[i][1], v[i][2]).color(r, g, bl, al).endVertex();
    }

    private static void column(VertexConsumer vc, Matrix4f m, float rr, float y0, float y1, int r, int g, int b, int al) {
        al = Mth.clamp(al, 0, 255);
        float[][] c = {{-rr, -rr}, {rr, -rr}, {rr, rr}, {-rr, rr}};
        for (int i = 0; i < 4; i++) {
            float[] p = c[i], q = c[(i + 1) % 4];
            float[][] v = {{p[0], y0, p[1]}, {q[0], y0, q[1]}, {q[0], y1, q[1]}, {p[0], y1, p[1]}};
            for (int k = 0; k < 4; k++) vc.vertex(m, v[k][0], v[k][1], v[k][2]).color(r, g, b, al).endVertex();
            for (int k = 3; k >= 0; k--) vc.vertex(m, v[k][0], v[k][1], v[k][2]).color(r, g, b, al).endVertex();
        }
    }













    private static void renderHologramGuide(ArcReactorControllerBlockEntity be, Level level,
                                            PoseStack pose, MultiBufferSource buffers) {
        BlockPos origin = be.getBlockPos();
        Direction back = be.getBlockState().getValue(ArcReactorControllerBlock.FACING).getOpposite();
        BlockPos center = origin.relative(back);

        for (int y = 0; y <= 4; y++) {
            for (int a = -1; a <= 1; a++) {
                for (int b = -1; b <= 1; b++) {
                    BlockPos p = center.relative(back, b).relative(back.getClockWise(), a).above(y);
                    if (p.equals(origin)) continue;
                    BlockState s = level.getBlockState(p);
                    boolean isCenter = (a == 0 && b == 0);
                    Block want;
                    boolean ok;
                    if (y == 0) {
                        if (a == -1 && b == 0) want = ModBlocks.ARC_REACTOR_GAS_PORT.get();
                        else if (a == 1 && b == 0) want = ModBlocks.ARC_REACTOR_ENERGY_PORT.get();
                        else if (a == 0 && b == 1) want = ModBlocks.ARC_REACTOR_COOLANT_PORT.get();
                        else want = ModBlocks.ARC_REACTOR_BASE.get();
                        ok = s.is(ModBlocks.ARC_REACTOR_BASE.get())
                                || s.is(ModBlocks.ARC_REACTOR_GAS_PORT.get())
                                || s.is(ModBlocks.ARC_REACTOR_COOLANT_PORT.get())
                                || s.is(ModBlocks.ARC_REACTOR_ENERGY_PORT.get());
                    } else if (y == 4) {
                        want = ModBlocks.ARC_REACTOR_COOLING_CAP.get();
                        ok = s.is(want);
                    } else if (!isCenter) {
                        want = ModBlocks.ARC_REACTOR_GLASS.get();
                        ok = s.is(want);
                    } else if (y == 2) {
                        want = null;
                        ok = s.isAir();
                    } else {
                        want = ModBlocks.ARC_REACTOR_ELECTRODE.get();
                        ok = s.is(want);
                    }
                    MultiblockHologramHelper.drawGhostSlot(level, origin, p, want, ok, pose, buffers);
                }
            }
        }
    }

    @Override
    public boolean shouldRenderOffScreen(ArcReactorControllerBlockEntity be) {
        return true;
    }
}
