package com.modtek.machines.supercritical.client;

import org.joml.Matrix3f;
import org.joml.Matrix4f;

import com.modtek.ModTek;
import com.modtek.core.ModBlocks;
import com.modtek.core.client.MultiblockHologramHelper;
import com.modtek.core.client.PartialModels;
import com.modtek.machines.supercritical.SupercriticalControllerBlock;
import com.modtek.machines.supercritical.SupercriticalControllerBlockEntity;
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
 * Create-style Unified 3x5x3 Supercritical Gas Chamber Renderer:
 * - Unformed: renders an automatic 3D hologram guide showing every missing/wrong block.
 * - Formed: hides the 45 individual grid cubes and renders ONE unified 3x5x3 industrial machine
 *   (ceramic+copper base with external brass manifold pipes & front terminal, seamless panoramic
 *   glass chamber with 4 brass-bracketed corner pillars, overhead shaft + spinning rotor,
 *   sculpted roof with dual finned radiators, copper coil, relief valves & pressure gauge,
 *   and glowing amber hourglass supercritical vortex).
 */
@OnlyIn(Dist.CLIENT)
public class SupercriticalRenderer implements BlockEntityRenderer<SupercriticalControllerBlockEntity> {
    /** Maquina formada inteira (malha OBJ gerada pelo padrao da Era 2, tools/era2/era2.py). */
    public static final ResourceLocation SHELL = new ResourceLocation(ModTek.MOD_ID, "block/supercritical_shell");
    public static final ResourceLocation SHELL_GLASS = new ResourceLocation(ModTek.MOD_ID, "block/supercritical_shell_glass");

    public static final ResourceLocation ROTOR = new ResourceLocation(ModTek.MOD_ID, "block/supercritical_rotor_core");


    private static final int STRANDS = 3, SEGMENTS = 36;

    public SupercriticalRenderer(BlockEntityRendererProvider.Context ctx) {
    }

    @Override
    public void render(SupercriticalControllerBlockEntity be, float pt, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        inside(be, pt, pose, buffers, light, overlay);
        com.modtek.core.client.ShellRender.glass(be, buffers);
    }

    private void inside(SupercriticalControllerBlockEntity be, float pt, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        com.modtek.core.client.ShellRender.begin(be, pose);                    // origem: para a animacao de desmontar
        Level level = be.getLevel();
        if (level == null) return;
        if (!be.isFormed()) {
            com.modtek.core.client.ShellRender.unformed(be, pose, buffers);
            renderHologramGuide(be, level, pose, buffers);
            return;
        }

        BlockPos center = be.baseCenter();
        BlockPos relBase = center.subtract(be.getBlockPos());
        BlockPos rotorPos = be.rotorPos();
        BlockPos relRotor = rotorPos.subtract(be.getBlockPos());
        float glow = be.vortexGlow();

        Direction facing = be.getBlockState().getValue(SupercriticalControllerBlock.FACING);
        float yRot = switch (facing) {
            case SOUTH -> 180.0F;
            case WEST -> 90.0F;
            case EAST -> -90.0F;
            default -> 0.0F; // NORTH (-Z is front)
        };

        int worldLight = LevelRenderer.getLightColor(level, center.above(2));
        if (glow > 0.05f) {
            int sky = LightTexture.sky(worldLight);
            int blk = Math.max(LightTexture.block(worldLight), Math.round(15 * glow));
            worldLight = LightTexture.pack(blk, sky);
        }

        // ---- 1. UNIFIED 3x5x3 MACHINE SHELL (Create-style single sculpted structure)
        pose.pushPose();
        pose.translate(relBase.getX() + 0.5, relBase.getY(), relBase.getZ() + 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(yRot));
        com.modtek.core.client.ShellRender.draw(be, pose, buffers, SHELL, worldLight, overlay, Math.max(be.clientRotor(), be.vortexGlow()), pt, new float[]{0, 73, 0});
        pose.popPose();

        // ---- 2. SPINNING MAGNETIC ROTOR IN CENTER
        BlockState rotorState = ModBlocks.SUPERCRITICAL_ROTOR_CORE.get().defaultBlockState();
        pose.pushPose();
        pose.translate(relRotor.getX() + 0.5, relRotor.getY(), relRotor.getZ() + 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(be.rotorAngle(pt)));
        pose.translate(-0.5, 0, -0.5);
        PartialModels.draw(pose, buffers.getBuffer(RenderType.cutout()), rotorState, ROTOR, worldLight, overlay);
        pose.popPose();

        // ---- 3. AMBER HOURGLASS SUPERCRITICAL VORTEX
        float visualGlow = Math.max(glow, be.clientRotor() > 0.05f ? 0.25f : 0.0f);
        if (visualGlow > 0.02f) {
            pose.pushPose();
            pose.translate(relRotor.getX() + 0.5, relRotor.getY() - 1.0, relRotor.getZ() + 0.5);
            vortex(pose, buffers.getBuffer(RenderType.lightning()), be.vortexAngle(pt), visualGlow, be.clientRotor());
            pose.popPose();
            com.modtek.core.client.Fx.glow(pose, buffers, relRotor.getX() + 0.5f, relRotor.getY() + 0.5f, relRotor.getZ() + 0.5f, 1.5f * visualGlow, 0xFFB040, 0.5f * visualGlow);
        }
    }













    private static void renderHologramGuide(SupercriticalControllerBlockEntity be, Level level,
                                            PoseStack pose, MultiBufferSource buffers) {
        BlockPos origin = be.getBlockPos();
        Direction back = be.getBlockState().getValue(SupercriticalControllerBlock.FACING).getOpposite();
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
                        if (a == -1 && b == 0) want = ModBlocks.SUPERCRITICAL_FLUID_PORT.get();
                        else if (a == 1 && b == 0) want = ModBlocks.SUPERCRITICAL_ENERGY_PORT.get();
                        else want = ModBlocks.SUPERCRITICAL_COMPRESSOR_BASE.get();
                        ok = s.is(ModBlocks.SUPERCRITICAL_COMPRESSOR_BASE.get())
                                || s.is(ModBlocks.SUPERCRITICAL_FLUID_PORT.get())
                                || s.is(ModBlocks.SUPERCRITICAL_ENERGY_PORT.get());
                    } else if (y == 4) {
                        want = ModBlocks.SUPERCRITICAL_RADIATOR.get();
                        ok = s.is(want);
                    } else if (!isCenter) {
                        want = ModBlocks.SUPERCRITICAL_REINFORCED_GLASS.get();
                        ok = s.is(want);
                    } else if (y == 2) {
                        want = ModBlocks.SUPERCRITICAL_ROTOR_CORE.get();
                        ok = s.is(want);
                    } else {
                        want = null;
                        ok = s.isAir();
                    }
                    MultiblockHologramHelper.drawGhostSlot(level, origin, p, want, ok, pose, buffers);
                }
            }
        }
    }

    private static void vortex(PoseStack pose, VertexConsumer vc, float angle, float glow, float rotor) {
        Matrix4f m = pose.last().pose();
        float base = angle * Mth.DEG_TO_RAD;
        for (int s = 0; s < STRANDS; s++) {
            float phase = base + s * Mth.TWO_PI / STRANDS;
            for (int i = 0; i < SEGMENTS; i++) {
                float t0 = i / (float) SEGMENTS, t1 = (i + 1) / (float) SEGMENTS;
                float[] a = helix(t0, phase), b = helix(t1, phase);
                float half = 0.035f + 0.03f * Mth.sin(t0 * Mth.PI);
                float alpha0 = glow * 0.65f * Mth.sin(t0 * Mth.PI), alpha1 = glow * 0.65f * Mth.sin(t1 * Mth.PI);
                int r = 255, g = 175 + Math.round(50 * rotor), bl = 65;
                quad(vc, m, a, b, half, r, g, bl, alpha0, alpha1);
            }
        }
        funnel(vc, m, 1f, glow * 0.16f, 255, 170, 70);
        funnel(vc, m, 0.45f, glow * 0.42f, 255, 226, 160);
    }

    /** Ampulheta lisa de luz: 12 lados, estreita no meio, apagando nas pontas. */
    private static void funnel(VertexConsumer vc, Matrix4f m, float k, float al, int r, int g, int b) {
        int rows = 14, sides = 12;
        for (int i = 0; i < rows; i++) {
            float t0 = i / (float) rows, t1 = (i + 1) / (float) rows;
            float r0 = waist(t0) * k, r1 = waist(t1) * k;
            int a0 = Mth.clamp(Math.round(al * 255 * Mth.sin(t0 * Mth.PI)), 0, 255), a1 = Mth.clamp(Math.round(al * 255 * Mth.sin(t1 * Mth.PI)), 0, 255);
            for (int s = 0; s < sides; s++) {
                float u = Mth.TWO_PI * s / sides, v = Mth.TWO_PI * (s + 1) / sides;
                vc.vertex(m, Mth.cos(u) * r0, t0 * 2.95f, Mth.sin(u) * r0).color(r, g, b, a0).endVertex();
                vc.vertex(m, Mth.cos(v) * r0, t0 * 2.95f, Mth.sin(v) * r0).color(r, g, b, a0).endVertex();
                vc.vertex(m, Mth.cos(v) * r1, t1 * 2.95f, Mth.sin(v) * r1).color(r, g, b, a1).endVertex();
                vc.vertex(m, Mth.cos(u) * r1, t1 * 2.95f, Mth.sin(u) * r1).color(r, g, b, a1).endVertex();
            }
        }
    }

    private static float waist(float t) {
        float d = Math.abs(t - 0.5f) * 2f;
        return 0.14f + 0.5f * d * d;
    }

    private static float[] helix(float t, float phase) {
        float radius = 0.18f + 0.55f * Math.abs(t - 0.5f) * 2f;
        float a = phase + t * Mth.TWO_PI * 2.2f;
        return new float[]{Mth.cos(a) * radius, t * 2.95f, Mth.sin(a) * radius};
    }

    private static void quad(VertexConsumer vc, Matrix4f m, float[] a, float[] b, float half, int r, int g, int bl, float al0, float al1) {
        int a0 = Mth.clamp(Math.round(al0 * 255), 0, 255);
        int a1 = Mth.clamp(Math.round(al1 * 255), 0, 255);
        if (a0 == 0 && a1 == 0) return;
        float dx = b[0] - a[0], dz = b[2] - a[2], len = Mth.sqrt(dx * dx + dz * dz);
        float px = len > 1e-4f ? -dz / len * half : half, pz = len > 1e-4f ? dx / len * half : 0f;
        vc.vertex(m, a[0] - px, a[1], a[2] - pz).color(r, g, bl, a0).endVertex();
        vc.vertex(m, a[0] + px, a[1], a[2] + pz).color(r, g, bl, a0).endVertex();
        vc.vertex(m, b[0] + px, b[1], b[2] + pz).color(r, g, bl, a1).endVertex();
        vc.vertex(m, b[0] - px, b[1], b[2] - pz).color(r, g, bl, a1).endVertex();
        vc.vertex(m, b[0] - px, b[1], b[2] - pz).color(r, g, bl, a1).endVertex();
        vc.vertex(m, b[0] + px, b[1], b[2] + pz).color(r, g, bl, a1).endVertex();
        vc.vertex(m, a[0] + px, a[1], a[2] + pz).color(r, g, bl, a0).endVertex();
        vc.vertex(m, a[0] - px, a[1], a[2] - pz).color(r, g, bl, a0).endVertex();
    }

    @Override
    public boolean shouldRenderOffScreen(SupercriticalControllerBlockEntity be) {
        return true;
    }
}
