package com.modtek.machines.electrochem.client;

import org.joml.Matrix3f;
import org.joml.Matrix4f;

import com.modtek.ModTek;
import com.modtek.core.client.PartialModels;
import com.modtek.core.ModBlocks;
import com.modtek.core.client.MultiblockHologramHelper;
import com.modtek.machines.electrochem.ElectrochemControllerBlock;
import com.modtek.machines.electrochem.ElectrochemControllerBlockEntity;
import com.modtek.machines.electrochem.ElectrochemMetal;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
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
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/**
 * Desenhado pelo terminal com a usina formada, dentro do interior 3x2x1:
 * <ul>
 * <li>banho de acido (textura de agua tingida): altura = volume; cor ciano/esmeralda limpo -> amarelo turvo gasto;</li>
 * <li>6 placas (Anodo/Catodo alternados) penduradas do Suporte de Eletrodos, com garra de latao; encolhem de baixo
 * para cima conforme se gastam;</li>
 * <li>bolhas brilhantes subindo pelo banho enquanto gera (o dobro em Sobrecarga).</li>
 * </ul>
 */
@OnlyIn(Dist.CLIENT)
public class ElectrochemRenderer implements BlockEntityRenderer<ElectrochemControllerBlockEntity> {
    /** Maquina formada inteira (malha OBJ gerada pelo padrao da Era 2, tools/era2/era2.py). */
    public static final ResourceLocation SHELL = new ResourceLocation(ModTek.MOD_ID, "block/electrochem_shell");
    public static final ResourceLocation SHELL_GLASS = new ResourceLocation(ModTek.MOD_ID, "block/electrochem_shell_glass");
    private static final ResourceLocation WATER = new ResourceLocation(ModTek.MOD_ID, "block/mb_solution");
    private static final ResourceLocation PLATE = new ResourceLocation(ModTek.MOD_ID, "block/ec_plate");
    private static final ResourceLocation CLAMP = new ResourceLocation(ModTek.MOD_ID, "block/mb_brass");
    /** Os tres tanques da malha (tools/era2/usinas.py): distancia entre eles, raio do liquido, fundo e tampa. */
    private static final int TANKS = 3;
    private static final float TANK_GAP = 1.625f, TANK_R = 0.82f, TANK_FLOOR = 1.27f, TANK_TOP = 2.74f;

    public ElectrochemRenderer(BlockEntityRendererProvider.Context ctx) {
    }



    private static void renderHologramGuide(ElectrochemControllerBlockEntity be, Level level,
                                            PoseStack pose, MultiBufferSource buffers) {
        BlockPos origin = be.getBlockPos();
        Direction back = be.getBlockState().getValue(ElectrochemControllerBlock.FACING).getOpposite();
        BlockPos center = origin.relative(back);

        for (int y = 0; y <= 3; y++) {
            for (int a = -2; a <= 2; a++) {
                for (int b = -1; b <= 1; b++) {
                    BlockPos p = center.relative(back, b).relative(back.getClockWise(), a).above(y);
                    if (p.equals(origin)) continue;
                    BlockState s = level.getBlockState(p);
                    boolean interior = (b == 0 && Math.abs(a) <= 1);
                    Block want;
                    boolean ok;
                    if (y == 0) {
                        if (a == -1 && b == -1) want = ModBlocks.ELECTROCHEM_FLUID_IN.get();
                        else if (a == 1 && b == -1) want = ModBlocks.ELECTROCHEM_FLUID_OUT.get();
                        else if (a == 0 && b == 1) want = ModBlocks.ELECTROCHEM_ENERGY_PORT.get();
                        else want = ModBlocks.ELECTROCHEM_TANK_BASE.get();
                        ok = s.is(ModBlocks.ELECTROCHEM_TANK_BASE.get())
                                || s.is(ModBlocks.ELECTROCHEM_FLUID_IN.get())
                                || s.is(ModBlocks.ELECTROCHEM_FLUID_OUT.get())
                                || s.is(ModBlocks.ELECTROCHEM_ENERGY_PORT.get());
                    } else if (y == 3) {
                        if (interior) {
                            want = ModBlocks.ELECTROCHEM_ELECTRODE_RACK.get();
                            ok = s.is(want);
                        } else {
                            want = (a == 0 && b == -1) ? ModBlocks.ELECTROCHEM_PLATE_FEEDER.get() : ModBlocks.ELECTROCHEM_EXHAUST.get();
                            ok = s.is(ModBlocks.ELECTROCHEM_EXHAUST.get()) || s.is(ModBlocks.ELECTROCHEM_PLATE_FEEDER.get());
                        }
                    } else if (interior) {
                        want = null;
                        ok = s.isAir();
                    } else {
                        want = ModBlocks.ELECTROCHEM_GLASS.get();
                        ok = s.is(want);
                    }
                    MultiblockHologramHelper.drawGhostSlot(level, origin, p, want, ok, pose, buffers);
                }
            }
        }
    }

    public static TextureAtlasSprite sprite(ResourceLocation id) {
        return Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(id);
    }

    @Override
    public void render(ElectrochemControllerBlockEntity be, float pt, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        inside(be, pt, pose, buffers, light, overlay);
        com.modtek.core.client.ShellRender.glass(be, buffers);
    }

    private void inside(ElectrochemControllerBlockEntity be, float pt, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        com.modtek.core.client.ShellRender.begin(be, pose);                    // origem: para a animacao de desmontar
        Level world = be.getLevel();
        if (world == null) return;
        if (!be.isFormed()) {
            com.modtek.core.client.ShellRender.unformed(be, pose, buffers);
            renderHologramGuide(be, world, pose, buffers);
            return;
        }
        BlockPos origin = be.getBlockPos();
        boolean alongX = be.longAxis() == Direction.Axis.X;
        BlockPos mid = be.cell(0, 0, 1);
        int inner = LevelRenderer.getLightColor(be.getLevel(), mid);

        // ---- 1. UNIFIED 5x4x3 CREATE-STYLE ELECTROCHEM SHELL
        BlockPos relBase = be.baseCenter().subtract(origin);
        Direction facing = be.getBlockState().getValue(ElectrochemControllerBlock.FACING);
        float yRot = switch (facing) {
            case SOUTH -> 180.0F;
            case WEST -> 90.0F;
            case EAST -> -90.0F;
            default -> 0.0F;
        };
        pose.pushPose();
        pose.translate(relBase.getX() + 0.5, relBase.getY(), relBase.getZ() + 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(yRot));
        com.modtek.core.client.ShellRender.draw(be, pose, buffers, SHELL, inner, overlay, be.generating() ? 1f : 0f, pt, null);
        pose.popPose();

        // ---- tres tanques: duas placas penduradas em cada um, bolhas e banho
        VertexConsumer solid = buffers.getBuffer(RenderType.cutout());
        TextureAtlasSprite plate = sprite(PLATE), clamp = sprite(CLAMP);
        float cx = relBase.getX() + 0.5f, cz = relBase.getZ() + 0.5f, base = relBase.getY();
        float topY = base + TANK_TOP, floor = base + TANK_FLOOR, fullH = 1.2f;
        for (int i = 0; i < TANKS * 2; i++) {
            boolean anode = i % 2 == 0;
            ElectrochemMetal m = anode ? be.metalA() : be.metalB();
            if (m == ElectrochemMetal.NONE) continue;
            float life = anode ? be.wearA() : be.wearB();
            float h = fullH * (0.3f + 0.7f * Mth.clamp(life, 0f, 1f));
            float c = (alongX ? cx : cz) + (i / 2 - 1) * TANK_GAP + (anode ? -0.28f : 0.28f), b = alongX ? cz : cx;
            box(solid, pose, alongX, c - 0.05f, c + 0.05f, b - 0.45f, b + 0.45f, topY - 0.12f - h, topY - 0.12f, plate, m.color, 255, inner);
            box(solid, pose, alongX, c - 0.08f, c + 0.08f, b - 0.1f, b + 0.1f, topY - 0.2f, topY, clamp, 0xFFFFFF, 255, inner);
        }

        float level = be.bathLevel();
        if (level <= 0.01f) return;
        float time = be.getLevel().getGameTime() + pt, column = (TANK_TOP - TANK_FLOOR - 0.12f) * level;
        if (be.generating() && level > 0.05f) {
            VertexConsumer add = buffers.getBuffer(RenderType.lightning());
            Matrix4f m = pose.last().pose();
            int count = be.overloadVisual() ? 120 : 60;
            for (int k = 0; k < count; k++) {
                float seed = k * 12.9898f;
                float fx = frac(Mth.sin(seed) * 43758.55f), fz = frac(Mth.sin(seed * 1.7f) * 24634.63f);
                float speed = 0.02f + 0.02f * frac(Mth.sin(seed * 3.1f) * 9631.1f);
                float y = floor + 0.03f + (time * speed + fx * 7f) % Math.max(0.1f, column - 0.05f);
                float r = 0.68f * Mth.sqrt(fx), a = fz * Mth.TWO_PI, t = (k % TANKS - 1) * TANK_GAP;
                float x = cx + (alongX ? t : 0) + r * Mth.cos(a) + 0.03f * Mth.sin(time * 0.2f + k), z = cz + (alongX ? 0 : t) + r * Mth.sin(a);
                bubble(add, m, x, y, z, 0.025f + 0.02f * fz);
            }
        }
        VertexConsumer translucent = buffers.getBuffer(RenderType.translucent());
        int col = ElectrochemScreen.acidColor(be.shownSaturation()) & 0xFFFFFF;
        int glow = be.generating() ? net.minecraft.client.renderer.LightTexture.pack(
                Math.max(net.minecraft.client.renderer.LightTexture.block(inner), 9), net.minecraft.client.renderer.LightTexture.sky(inner)) : inner;
        for (int k = -1; k <= 1; k++) {
            float t = k * TANK_GAP, wobble = 0.02f * Mth.sin(time * 0.15f + k * 2);
            prism(translucent, pose, cx + (alongX ? t : 0), cz + (alongX ? 0 : t), TANK_R, TANK_R, floor, floor + column + wobble, 12, sprite(WATER), col, 175, glow);
        }
    }

    private static float frac(float v) {
        return v - Mth.floor(v);
    }

    /** Placa: a = eixo do comprimento (fina), b = eixo atravessado. */
    private static void box(VertexConsumer vc, PoseStack pose, boolean alongX, float a0, float a1, float b0, float b1,
                            float y0, float y1, TextureAtlasSprite s, int rgb, int alpha, int light) {
        if (alongX) cuboid(vc, pose, a0, y0, b0, a1, y1, b1, s, rgb, alpha, light);
        else cuboid(vc, pose, b0, y0, a0, b1, y1, a1, s, rgb, alpha, light);
    }

    /** Prisma de n lados em pe (liquido em tanque redondo, cristal): raio r0 embaixo e r1 em cima, com tampa. */
    public static void prism(VertexConsumer vc, PoseStack pose, float cx, float cz, float r0, float r1, float y0, float y1, int n,
                             TextureAtlasSprite s, int rgb, int alpha, int light) {
        Matrix4f m = pose.last().pose();
        Matrix3f nm = pose.last().normal();
        int r = (rgb >> 16) & 0xFF, g = (rgb >> 8) & 0xFF, b = rgb & 0xFF;
        float off = Mth.PI / n;
        for (int k = 0; k < n; k++) {
            float t0 = off + k * Mth.TWO_PI / n, t1 = t0 + Mth.TWO_PI / n, tm = (t0 + t1) / 2;
            float c0 = Mth.cos(t0), s0 = Mth.sin(t0), c1 = Mth.cos(t1), s1 = Mth.sin(t1);
            float w = Math.min(1f, 2 * Math.max(r0, r1) * Mth.sin(off));
            face(vc, m, nm, s, r, g, b, alpha, light, Mth.cos(tm), 0, Mth.sin(tm), cx + r1 * c1, y1, cz + r1 * s1, cx + r0 * c1, y0, cz + r0 * s1,
                    cx + r0 * c0, y0, cz + r0 * s0, cx + r1 * c0, y1, cz + r1 * s0, w, y1 - y0);
            if (r1 > 0.02f) face(vc, m, nm, s, r, g, b, alpha, light, 0, 1, 0, cx, y1, cz, cx + r1 * c1, y1, cz + r1 * s1, cx + r1 * c0, y1, cz + r1 * s0, cx, y1, cz, r1, r1);
        }
    }

    public static void cuboid(VertexConsumer vc, PoseStack pose, float x0, float y0, float z0, float x1, float y1, float z1,
                               TextureAtlasSprite s, int rgb, int alpha, int light) {
        Matrix4f m = pose.last().pose();
        Matrix3f n = pose.last().normal();
        int r = (rgb >> 16) & 0xFF, g = (rgb >> 8) & 0xFF, b = rgb & 0xFF;
        // cima, baixo, norte, sul, oeste, leste
        face(vc, m, n, s, r, g, b, alpha, light, 0, 1, 0, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0, x1 - x0, z1 - z0);
        face(vc, m, n, s, r, g, b, alpha, light, 0, -1, 0, x0, y0, z1, x0, y0, z0, x1, y0, z0, x1, y0, z1, x1 - x0, z1 - z0);
        face(vc, m, n, s, r, g, b, alpha, light, 0, 0, -1, x1, y1, z0, x1, y0, z0, x0, y0, z0, x0, y1, z0, x1 - x0, y1 - y0);
        face(vc, m, n, s, r, g, b, alpha, light, 0, 0, 1, x0, y1, z1, x0, y0, z1, x1, y0, z1, x1, y1, z1, x1 - x0, y1 - y0);
        face(vc, m, n, s, r, g, b, alpha, light, -1, 0, 0, x0, y1, z0, x0, y0, z0, x0, y0, z1, x0, y1, z1, z1 - z0, y1 - y0);
        face(vc, m, n, s, r, g, b, alpha, light, 1, 0, 0, x1, y1, z1, x1, y0, z1, x1, y0, z0, x1, y1, z0, z1 - z0, y1 - y0);
    }

    private static void face(VertexConsumer vc, Matrix4f m, Matrix3f n, TextureAtlasSprite s, int r, int g, int b, int a, int light,
                             float nx, float ny, float nz,
                             float ax, float ay, float az, float bx, float by, float bz,
                             float cx, float cy, float cz, float dx, float dy, float dz, float w, float h) {
        float u0 = s.getU0(), v0 = s.getV0();
        float u1 = s.getU(Math.min(16.0, w * 16.0)), v1 = s.getV(Math.min(16.0, h * 16.0));
        vc.vertex(m, ax, ay, az).color(r, g, b, a).uv(u0, v0).uv2(light).normal(n, nx, ny, nz).endVertex();
        vc.vertex(m, bx, by, bz).color(r, g, b, a).uv(u0, v1).uv2(light).normal(n, nx, ny, nz).endVertex();
        vc.vertex(m, cx, cy, cz).color(r, g, b, a).uv(u1, v1).uv2(light).normal(n, nx, ny, nz).endVertex();
        vc.vertex(m, dx, dy, dz).color(r, g, b, a).uv(u1, v0).uv2(light).normal(n, nx, ny, nz).endVertex();
    }

    private static void bubble(VertexConsumer vc, Matrix4f m, float x, float y, float z, float r) {
        int al = 150;
        // duas cruzes (X e Z), dos dois lados
        float[][] quads = {{x - r, y - r, z, x + r, y - r, z, x + r, y + r, z, x - r, y + r, z},
                {x, y - r, z - r, x, y - r, z + r, x, y + r, z + r, x, y + r, z - r}};
        for (float[] q : quads) {
            for (int side = 0; side < 2; side++) {
                for (int v = 0; v < 4; v++) {
                    int i = side == 0 ? v : 3 - v;
                    vc.vertex(m, q[i * 3], q[i * 3 + 1], q[i * 3 + 2]).color(200, 255, 240, al).endVertex();
                }
            }
        }
    }

    @Override
    public boolean shouldRenderOffScreen(ElectrochemControllerBlockEntity be) {
        return true;
    }
}
