package com.modtek.core.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import javax.annotation.Nullable;

/**
 * Renders an automatic 3D hologram blueprint around an unformed multiblock controller:
 * - Missing blocks: translucent ghost of the exact block (outlined only on the layer being built)
 * - Wrong / blocking blocks: bright red wireframe box
 * Automatically disappears per-block as you build, and completely vanishes once formed!
 */
@OnlyIn(Dist.CLIENT)
public final class MultiblockHologramHelper {
    private static BlockPos lastOrigin = BlockPos.ZERO;
    private static int lastUp, layer;

    private MultiblockHologramHelper() {}

    /** Mesmo desenho do bloco, com a transparencia trocada. */
    private record Ghost(VertexConsumer to, float alpha) implements VertexConsumer {
        @Override public VertexConsumer vertex(double x, double y, double z) { to.vertex(x, y, z); return this; }
        @Override public VertexConsumer color(int r, int g, int b, int a) { to.color((int) (r * 0.8f), (int) (g * 0.95f), Math.min(255, b + 18), (int) (a * alpha)); return this; }
        @Override public VertexConsumer uv(float u, float v) { to.uv(u, v); return this; }
        @Override public VertexConsumer overlayCoords(int u, int v) { to.overlayCoords(u, v); return this; }
        @Override public VertexConsumer uv2(int u, int v) { to.uv2(u, v); return this; }
        @Override public VertexConsumer normal(float x, float y, float z) { to.normal(x, y, z); return this; }
        @Override public void endVertex() { to.endVertex(); }
        @Override public void defaultColor(int r, int g, int b, int a) { to.defaultColor(r, g, b, a); }
        @Override public void unsetDefaultColor() { to.unsetDefaultColor(); }
    }

    public static void drawGhostSlot(Level level, BlockPos origin, BlockPos targetPos,
                                     @Nullable Block expectedBlock, boolean satisfied,
                                     PoseStack pose, MultiBufferSource buffers) {
        int up = targetPos.getY() - origin.getY();
        if (!origin.equals(lastOrigin) || up < lastUp) layer = Integer.MAX_VALUE;   // comecou outra volta de desenho
        lastOrigin = origin;
        lastUp = up;
        if (satisfied || Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().distanceToSqr(targetPos.getCenter()) > 32 * 32) return;
        if (expectedBlock != null) layer = Math.min(layer, up);                     // camada mais baixa ainda incompleta

        BlockState current = level.getBlockState(targetPos);
        int rx = targetPos.getX() - origin.getX();
        int ry = targetPos.getY() - origin.getY();
        int rz = targetPos.getZ() - origin.getZ();

        VertexConsumer lines = buffers.getBuffer(RenderType.lines());

        if (expectedBlock == null) {
            // Must be AIR, but something is blocking it -> RED box
            if (!current.isAir()) {
                LevelRenderer.renderLineBox(pose, lines,
                        rx + 0.04, ry + 0.04, rz + 0.04,
                        rx + 0.96, ry + 0.96, rz + 0.96,
                        1.0F, 0.20F, 0.20F, 0.95F);
            }
            return;
        }

        boolean wrongBlock = !current.isAir();
        if (wrongBlock) {
            // Wrong block placed here -> RED wireframe
            LevelRenderer.renderLineBox(pose, lines,
                    rx + 0.02, ry + 0.02, rz + 0.02,
                    rx + 0.98, ry + 0.98, rz + 0.98,
                    1.0F, 0.22F, 0.22F, 0.95F);
        } else {
            // Falta: fantasma translucido do bloco. So a camada que esta sendo montada tem contorno; as de cima ficam bem fracas.
            boolean now = ry <= layer;
            if (now) LevelRenderer.renderLineBox(pose, lines, rx + 0.06, ry + 0.06, rz + 0.06, rx + 0.94, ry + 0.94, rz + 0.94, 0.45F, 0.88F, 1.0F, 0.45F);

            BlockRenderDispatcher brd = Minecraft.getInstance().getBlockRenderer();
            float size = now ? 0.86F : 0.7F, gap = (1F - size) / 2F, alpha = now ? 0.62F : 0.2F;
            MultiBufferSource ghost = type -> new Ghost(buffers.getBuffer(net.minecraft.client.renderer.Sheets.translucentCullBlockSheet()), alpha);
            pose.pushPose();
            pose.translate(rx + gap, ry + gap, rz + gap);
            pose.scale(size, size, size);
            brd.renderSingleBlock(expectedBlock.defaultBlockState(), pose, ghost, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
            pose.popPose();
        }
    }
}
