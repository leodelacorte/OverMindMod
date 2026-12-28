package com.modtek.machines.accelerator.client;

import java.util.Random;

import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import com.modtek.ModTek;
import com.modtek.core.client.PartialModels;
import com.modtek.core.ModBlocks;
import com.modtek.core.client.MultiblockHologramHelper;
import com.modtek.machines.accelerator.AcceleratorControllerBlock;
import com.modtek.machines.accelerator.AcceleratorControllerBlockEntity;
import com.modtek.machines.arcreactor.client.ArcReactorRenderer;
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
 * Feixe do Acelerador, desenhado pelo terminal (brilho aditivo): um anel continuo ciano com nucleo branco pelo
 * centro dos blocos da camada do meio (passa dentro do vidro, curva dentro dos superimas), com tremor eletrico sutil;
 * 3 pacotes de particulas mais brilhantes correndo pelo anel na velocidade do feixe; e, em colisao, um clarao
 * branco-ciano pulsante com raios curtos dentro da Camara de Colisao.
 */
@OnlyIn(Dist.CLIENT)
public class AcceleratorRenderer implements BlockEntityRenderer<AcceleratorControllerBlockEntity> {
    /** Maquina formada inteira (malha OBJ gerada pelo padrao da Era 2, tools/era2/era2.py). */
    public static final ResourceLocation SHELL = new ResourceLocation(ModTek.MOD_ID, "block/accelerator_shell");
    public static final ResourceLocation SHELL_GLASS = new ResourceLocation(ModTek.MOD_ID, "block/accelerator_shell_glass");

    private static void renderHologramGuide(AcceleratorControllerBlockEntity be, Level level,
                                            PoseStack pose, MultiBufferSource buffers) {
        BlockPos origin = be.getBlockPos();
        Direction back = be.getBlockState().getValue(AcceleratorControllerBlock.FACING).getOpposite();
        BlockPos center = origin.relative(back, 3);
        for (int y = 0; y <= 2; y++) {
            for (int a = -3; a <= 3; a++) {
                for (int d = -3; d <= 3; d++) {
                    if (Math.abs(a) != 3 && Math.abs(d) != 3) continue;
                    BlockPos p = center.relative(back, d).relative(back.getClockWise(), a).above(y);
                    if (p.equals(origin)) continue;
                    BlockState s = level.getBlockState(p);
                    boolean corner = (Math.abs(a) == 3 && Math.abs(d) == 3);
                    Block want;
                    boolean ok;
                    if (corner) {
                        want = ModBlocks.ACCELERATOR_SUPERMAGNET.get();
                        ok = s.is(want);
                    } else if (y == 0) {
                        if (a == -1 && d == -3) want = ModBlocks.ACCELERATOR_ENERGY_IN.get();
                        else if (a == 1 && d == -3) want = ModBlocks.ACCELERATOR_ENERGY_OUT.get();
                        else if (a == -3 && d == 0) want = ModBlocks.ACCELERATOR_COOLANT_PORT.get();
                        else if (a == 3 && d == 0) want = ModBlocks.ACCELERATOR_ITEM_PORT.get();
                        else want = ModBlocks.ACCELERATOR_CASING.get();
                        ok = s.is(ModBlocks.ACCELERATOR_CASING.get())
                                || s.is(ModBlocks.ACCELERATOR_ENERGY_IN.get())
                                || s.is(ModBlocks.ACCELERATOR_ENERGY_OUT.get())
                                || s.is(ModBlocks.ACCELERATOR_COOLANT_PORT.get())
                                || s.is(ModBlocks.ACCELERATOR_ITEM_PORT.get());
                    } else if (y == 1) {
                        want = (a == 0 && d == 3) ? ModBlocks.ACCELERATOR_COLLISION_CHAMBER.get() : ModBlocks.ACCELERATOR_BEAM_GLASS.get();
                        ok = s.is(want);
                    } else {
                        want = ModBlocks.ACCELERATOR_CASING.get();
                        ok = s.is(want);
                    }
                    MultiblockHologramHelper.drawGhostSlot(level, origin, p, want, ok, pose, buffers);
                }
            }
        }
    }

    private static final int SEGMENTS = 96, BUNCHES = 3;
    private static final float Y = 1.5f, HALF = 3f, CORNER = 0.6f;











    public AcceleratorRenderer(BlockEntityRendererProvider.Context ctx) {
    }

    @Override
    public void render(AcceleratorControllerBlockEntity be, float pt, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        inside(be, pt, pose, buffers, light, overlay);
        com.modtek.core.client.ShellRender.glass(be, buffers);
    }

    private void inside(AcceleratorControllerBlockEntity be, float pt, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        com.modtek.core.client.ShellRender.begin(be, pose);                    // origem: para a animacao de desmontar
        Level level = be.getLevel();
        if (level == null) return;
        if (!be.isFormed()) {
            com.modtek.core.client.ShellRender.unformed(be, pose, buffers);
            renderHologramGuide(be, level, pose, buffers);
            return;
        }

        BlockPos c = be.ringCenter().subtract(be.getBlockPos());
        Direction facing = be.getBlockState().getValue(AcceleratorControllerBlock.FACING);
        float yRot = switch (facing) {
            case SOUTH -> 180.0F;
            case WEST -> 90.0F;
            case EAST -> -90.0F;
            default -> 0.0F;
        };
        int worldLight = LevelRenderer.getLightColor(level, be.ringCenter().above(1));

        // ---- 1. UNIFIED 7x3x7 CREATE-STYLE RING ACCELERATOR SHELL
        pose.pushPose();
        pose.translate(c.getX() + 0.5, c.getY(), c.getZ() + 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(yRot));
        com.modtek.core.client.ShellRender.draw(be, pose, buffers, SHELL, worldLight, overlay, be.clientSpeed(), pt, null);
        pose.popPose();

        // ---- 2. PARTICLE BEAM & COLLISION FLASH
        float v = be.clientSpeed();
        if (v < 0.01f && be.flash() < 0.02f) {
            return;
        }
        com.modtek.core.client.Fx.glow(pose, buffers, c.getX() + 0.5f, c.getY() + 1.5f, c.getZ() + 0.5f, 0.6f + 2.4f * be.flash(), 0x9FE8FF, 0.25f * v + 0.7f * be.flash());
        VertexConsumer vc = buffers.getBuffer(RenderType.lightning());
        long tick = be.getLevel().getGameTime();
        pose.pushPose();
        pose.translate(c.getX() + 0.5, c.getY(), c.getZ() + 0.5);
        Matrix4f m = pose.last().pose();

        // ---- anel continuo
        float intensity = Mth.clamp(v * 1.1f, 0f, 1f);
        Random rnd = new Random(tick * 31L);
        Vector3f prev = point(0f);
        for (int i = 1; i <= SEGMENTS; i++) {
            Vector3f next = point(i / (float) SEGMENTS * AcceleratorControllerBlockEntity.PERIMETER);
            Vector3f jitter = new Vector3f(next).add((rnd.nextFloat() - .5f) * 0.04f * v, (rnd.nextFloat() - .5f) * 0.04f * v, (rnd.nextFloat() - .5f) * 0.04f * v);
            ArcReactorRenderer.segment(vc, m, prev, jitter, 0.10f, 53, 214, 240, Math.round(55 * intensity));
            ArcReactorRenderer.segment(vc, m, prev, next, 0.022f + 0.012f * v, 235, 252, 255, Math.round(190 * intensity));
            prev = next;
        }

        // ---- pacotes de particulas correndo
        float phase = be.beamPhase(pt);
        for (int b = 0; b < BUNCHES; b++) {
            float s0 = phase + b * AcceleratorControllerBlockEntity.PERIMETER / BUNCHES;
            int parts = 10;
            Vector3f p0 = point(s0);
            for (int k = 1; k <= parts; k++) {
                float s = s0 - k * 0.12f;                                            // cauda atras do pacote
                Vector3f p1 = point(s);
                float fade = 1f - k / (float) parts;
                ArcReactorRenderer.segment(vc, m, p0, p1, 0.16f * fade + 0.03f, 120, 235, 255, Math.round(110 * intensity * fade));
                ArcReactorRenderer.segment(vc, m, p0, p1, 0.05f * fade + 0.01f, 255, 255, 255, Math.round(230 * intensity * fade));
                p0 = p1;
            }
        }

        // ---- clarao da colisao na camara
        float flash = be.flash();
        if (flash > 0.02f) {
            BlockPos ch = be.chamber().subtract(be.ringCenter());
            Vector3f center = new Vector3f(ch.getX(), Y, ch.getZ());
            float pulse = 0.65f + 0.35f * Mth.sin((tick + pt) * 0.9f);
            Random star = new Random(tick / 2 * 977L);
            for (int k = 0; k < 12; k++) {                                           // raios curtos
                Vector3f dir = new Vector3f(star.nextFloat() - .5f, star.nextFloat() - .5f, star.nextFloat() - .5f).normalize();
                Vector3f end = new Vector3f(dir).mul(0.2f + 0.22f * star.nextFloat()).add(center);
                ArcReactorRenderer.segment(vc, m, center, end, 0.05f, 90, 225, 255, Math.round(120 * flash * pulse));
                ArcReactorRenderer.segment(vc, m, center, end, 0.015f, 255, 255, 255, Math.round(240 * flash * pulse));
            }
            for (int k = 0; k < 3; k++) {                                            // nucleo de luz
                float r = (0.08f + k * 0.08f) * pulse;
                ArcReactorRenderer.segment(vc, m, new Vector3f(center).add(0, -r, 0), new Vector3f(center).add(0, r, 0),
                        r, 220, 250, 255, Math.round(150 * flash / (k + 1)));
            }
        }
        pose.popPose();
    }

    /**
     * Ponto do caminho do feixe a s blocos do inicio (canto -x,-z, sentido horario visto de cima), quadrado de lado 6
     * pelos centros dos blocos do anel com cantos arredondados (raio 0,6) dentro dos superimas.
     */
    static Vector3f point(float s) {
        float per = AcceleratorControllerBlockEntity.PERIMETER;
        s = ((s % per) + per) % per;
        int side = (int) (s / 6f);
        float t = s - side * 6f;                                                     // 0..6 ao longo do lado
        float a = -HALF + t;
        float x, z;
        switch (side) {
            case 0 -> { x = a; z = -HALF; }
            case 1 -> { x = HALF; z = a; }
            case 2 -> { x = -a; z = HALF; }
            default -> { x = -HALF; z = -a; }
        }
        // arredonda os cantos: puxa o ponto para dentro perto das quinas
        float edge = Math.min(t, 6f - t);
        if (edge < CORNER) {
            float k = 1f - edge / CORNER;
            float pull = CORNER * (1f - Mth.sqrt(1f - k * k)) * 0.9f;
            x -= Math.signum(x) * pull;
            z -= Math.signum(z) * pull;
        }
        return new Vector3f(x, Y, z);
    }

    @Override
    public boolean shouldRenderOffScreen(AcceleratorControllerBlockEntity be) {
        return true;
    }
}
