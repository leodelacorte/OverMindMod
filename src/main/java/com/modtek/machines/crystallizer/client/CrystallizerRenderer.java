package com.modtek.machines.crystallizer.client;

import org.joml.Matrix3f;
import org.joml.Matrix4f;

import com.modtek.ModTek;
import com.modtek.core.ModBlocks;
import com.modtek.core.client.MultiblockHologramHelper;
import com.modtek.core.client.PartialModels;
import com.modtek.machines.crystallizer.CrystallizerControllerBlock;
import com.modtek.machines.crystallizer.CrystallizerControllerBlockEntity;
import com.modtek.machines.electrochem.client.ElectrochemRenderer;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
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
 * Desenhado pelo terminal com a torre formada, na coluna central de 4 blocos:
 * <ul>
 * <li>solucao translucida azul-clara/perolada (textura de agua tingida), altura pelo volume;</li>
 * <li>pilha de cristais no fundo (camada + pontas inclinadas) que cresce com o acumulo (ate ~1 bloco);</li>
 * <li>nevasca: dezenas de cristais brilhantes (brilho aditivo) nascendo no topo do liquido e caindo devagar,
 * balancando, ate a pilha. O dobro no Pulso Termico.</li>
 * </ul>
 */
@OnlyIn(Dist.CLIENT)
public class CrystallizerRenderer implements BlockEntityRenderer<CrystallizerControllerBlockEntity> {
    private static final ResourceLocation WATER = new ResourceLocation(ModTek.MOD_ID, "block/mb_solution");
    private static final ResourceLocation PILE = new ResourceLocation(ModTek.MOD_ID, "block/cr_pile");
    /** Torre formada inteira (malha OBJ gerada por tools/cristalizacao/gerar_torre_formada.py). */
    public static final ResourceLocation SHELL = new ResourceLocation(ModTek.MOD_ID, "block/crystallizer_shell");
    public static final ResourceLocation SHELL_GLASS = new ResourceLocation(ModTek.MOD_ID, "block/crystallizer_shell_glass");
    private static final float HALF = 1.36f, LIQUID = 1.26f, COLUMN = 3.4f;

    private static void renderHologramGuide(CrystallizerControllerBlockEntity be, Level level,
                                            PoseStack pose, MultiBufferSource buffers) {
        BlockPos origin = be.getBlockPos();
        Direction back = be.getBlockState().getValue(CrystallizerControllerBlock.FACING).getOpposite();
        BlockPos center = origin.relative(back);

        for (int y = 0; y <= 5; y++) {
            for (int a = -1; a <= 1; a++) {
                for (int b = -1; b <= 1; b++) {
                    BlockPos p = center.relative(back, b).relative(back.getClockWise(), a).above(y);
                    if (p.equals(origin)) continue;
                    BlockState s = level.getBlockState(p);
                    boolean isCenter = (a == 0 && b == 0);
                    Block want;
                    boolean ok;
                    if (y == 0) {
                        if (a == -1 && b == 0) want = ModBlocks.CRYSTALLIZER_FLUID_IN.get();
                        else if (a == 1 && b == 0) want = ModBlocks.CRYSTALLIZER_ITEM_OUT.get();
                        else if (a == 0 && b == 1) want = ModBlocks.CRYSTALLIZER_ENERGY_PORT.get();
                        else want = ModBlocks.CRYSTALLIZER_BASE.get();
                        ok = s.is(ModBlocks.CRYSTALLIZER_BASE.get())
                                || s.is(ModBlocks.CRYSTALLIZER_FLUID_IN.get())
                                || s.is(ModBlocks.CRYSTALLIZER_ITEM_OUT.get())
                                || s.is(ModBlocks.CRYSTALLIZER_ENERGY_PORT.get());
                    } else if (y == 5) {
                        want = isCenter ? ModBlocks.CRYSTALLIZER_THERMAL_CORE.get() : ModBlocks.CRYSTALLIZER_TOP_CAP.get();
                        ok = s.is(want);
                    } else if (isCenter) {
                        want = null;
                        ok = s.isAir();
                    } else {
                        want = ModBlocks.CRYSTALLIZER_GLASS.get();
                        ok = s.is(want);
                    }
                    MultiblockHologramHelper.drawGhostSlot(level, origin, p, want, ok, pose, buffers);
                }
            }
        }
    }

    public CrystallizerRenderer(BlockEntityRendererProvider.Context ctx) {
    }

    @Override
    public void render(CrystallizerControllerBlockEntity be, float pt, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        inside(be, pt, pose, buffers, light, overlay);
        com.modtek.core.client.ShellRender.glass(be, buffers);
    }

    private void inside(CrystallizerControllerBlockEntity be, float pt, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        com.modtek.core.client.ShellRender.begin(be, pose);                    // origem: para a animacao de desmontar
        Level world = be.getLevel();
        if (world == null) return;
        if (!be.isFormed()) {
            com.modtek.core.client.ShellRender.unformed(be, pose, buffers);
            renderHologramGuide(be, world, pose, buffers);
            return;
        }
        BlockPos rel = be.baseCenter().subtract(be.getBlockPos());
        int inner = LevelRenderer.getLightColor(be.getLevel(), be.baseCenter().above(1));
        if (be.generatingVisual()) {
            inner = LightTexture.pack(Math.max(LightTexture.block(inner), 10), LightTexture.sky(inner));
        }

        // ---- 1. UNIFIED 3x6x3 CREATE-STYLE CRYSTALLIZER TOWER SHELL
        Direction facing = be.getBlockState().getValue(CrystallizerControllerBlock.FACING);
        float yRot = switch (facing) {
            case SOUTH -> 180.0F;
            case WEST -> 90.0F;
            case EAST -> -90.0F;
            default -> 0.0F;
        };
        pose.pushPose();
        pose.translate(rel.getX() + 0.5, rel.getY(), rel.getZ() + 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(yRot));
        BlockState st = be.getBlockState();
        com.modtek.core.client.ShellRender.draw(be, pose, buffers, SHELL, inner, overlay, be.generatingVisual() ? 1f : 0f, pt, new float[]{0, 89, 0});
        pose.popPose();
        float time = be.getLevel().getGameTime() + pt;
        float pile = be.pileFraction(), level = be.solutionFraction();
        float pileTop = LIQUID;

        pose.pushPose();
        pose.translate(rel.getX() + 0.5, rel.getY(), rel.getZ() + 0.5);

        // ---- o cristal cresce no meio da torre conforme acumula; cristais menores nascem em volta
        if (pile > 0.01f) {
            VertexConsumer solid = buffers.getBuffer(RenderType.cutout());
            TextureAtlasSprite s = ElectrochemRenderer.sprite(PILE);
            int bright = LightTexture.pack(Math.max(LightTexture.block(inner), 11), LightTexture.sky(inner));
            crystal(solid, pose, s, 0.16f + 0.3f * pile, 0.5f + 2.7f * pile, 0xFFFFFF, bright);
            for (int k = 0; k < 9; k++) {
                float a = k * 0.698f, r = 0.42f + 0.32f * ((k * 37) % 10) / 10f, grown = Mth.clamp(pile * 1.6f - k * 0.06f, 0.08f, 1f);
                pose.pushPose();
                pose.translate(Mth.cos(a) * r, 0, Mth.sin(a) * r);
                pose.mulPose(Axis.YP.rotation(-a));
                pose.mulPose(Axis.ZP.rotationDegrees(-10f - (k % 3) * 7f));
                crystal(solid, pose, s, 0.07f + 0.09f * grown, 0.25f + (0.5f + 0.25f * (k % 3)) * grown, k % 2 == 0 ? 0xD8F4FF : 0xB8E4F8, bright);
                pose.popPose();
            }
        }

        // ---- nevasca de cristais
        if (be.generatingVisual() && level > 0.05f) {
            VertexConsumer add = buffers.getBuffer(RenderType.lightning());
            Matrix4f m = pose.last().pose();
            float top = LIQUID + COLUMN * level - 0.08f;
            float span = Math.max(0.1f, top - pileTop);
            int count = be.pulseVisual() ? 220 : 110;
            for (int k = 0; k < count; k++) {
                float seed = k * 12.9898f;
                float fx = frac(Mth.sin(seed) * 43758.55f), fz = frac(Mth.sin(seed * 1.7f) * 24634.63f);
                float speed = (0.008f + 0.01f * frac(Mth.sin(seed * 3.1f) * 9631.1f)) * (be.pulseVisual() ? 1.8f : 1f);
                float fall = (time * speed + fx * 9f) % span;
                float y = top - fall;
                float sway = 0.05f * Mth.sin(time * 0.08f + k);
                float rr = (HALF - 0.12f) * Mth.sqrt(fx), an = fz * Mth.TWO_PI;
                float x = Mth.cos(an) * rr + sway, z = Mth.sin(an) * rr - sway * 0.5f;
                float size = 0.018f + 0.022f * fz;
                int al = Math.round(200 * Math.min(1f, fall / 0.25f));                // nasce aparecendo aos poucos
                flake(add, m, x, y, z, size, time * 0.1f + k, al);
            }
        }

        // ---- solucao (translucida)
        if (level > 0.01f) {
            VertexConsumer translucent = buffers.getBuffer(RenderType.translucent());
            float y0 = pileTop, y1 = Math.max(y0 + 0.02f, LIQUID + COLUMN * level);
            float wobble = 0.01f * Mth.sin(time * 0.12f);
            ElectrochemRenderer.prism(translucent, pose, 0, 0, HALF, HALF, y0, y1 + wobble, 8, ElectrochemRenderer.sprite(WATER), 0xD2EEF8, 120, inner);
        }
        pose.popPose();
    }

    /** Cristal hexagonal em pe: corpo e ponta. */
    private static void crystal(VertexConsumer vc, PoseStack pose, TextureAtlasSprite s, float r, float h, int rgb, int light) {
        float tip = Math.min(h * 0.45f, r * 2.2f);
        ElectrochemRenderer.prism(vc, pose, 0, 0, r * 0.85f, r, 1.0f, 1.0f + h - tip, 6, s, rgb, 255, light);
        ElectrochemRenderer.prism(vc, pose, 0, 0, r, 0.01f, 1.0f + h - tip, 1.0f + h, 6, s, 0xFFFFFF, 255, light);
    }

    private static float frac(float v) {
        return v - Mth.floor(v);
    }

    /** Cristal: dois losangos cruzados girando, dos dois lados. */
    private static void flake(VertexConsumer vc, Matrix4f m, float x, float y, float z, float s, float spin, int al) {
        float c = Mth.cos(spin) * s, sn = Mth.sin(spin) * s;
        float[][] quads = {
                {x, y + s * 1.6f, z, x + c, y, z + sn, x, y - s * 1.6f, z, x - c, y, z - sn},
                {x, y + s * 1.6f, z, x - sn, y, z + c, x, y - s * 1.6f, z, x + sn, y, z - c}};
        for (float[] q : quads) {
            for (int side = 0; side < 2; side++) {
                for (int v = 0; v < 4; v++) {
                    int i = side == 0 ? v : 3 - v;
                    vc.vertex(m, q[i * 3], q[i * 3 + 1], q[i * 3 + 2]).color(215, 245, 255, al).endVertex();
                }
            }
        }
    }

    @Override
    public boolean shouldRenderOffScreen(CrystallizerControllerBlockEntity be) {
        return true;
    }
}
