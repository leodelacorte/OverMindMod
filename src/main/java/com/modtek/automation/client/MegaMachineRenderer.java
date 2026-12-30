package com.modtek.automation.client;

import com.modtek.automation.MegaMachineBlockEntity;
import com.modtek.core.ModBlocks;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/** No meio aberto: o martelo da Prensa, os rolos do Triturador ou o metal quente do Alto-forno, e o item. */
@OnlyIn(Dist.CLIENT)
public final class MegaMachineRenderer implements BlockEntityRenderer<MegaMachineBlockEntity> {
    @Override
    public void render(MegaMachineBlockEntity be, float pt, PoseStack pose, MultiBufferSource buf, int light, int overlay) {
        if (be.getLevel() == null || !be.formed()) return;
        Direction in = be.inward();
        float x = 0.5f + in.getStepX(), z = 0.5f + in.getStepZ();                              // meio da estrutura
        BlockPos over = be.getBlockPos().relative(in).above();
        int lit = LevelRenderer.getLightColor(be.getLevel(), over);
        BlockState metal = ModBlocks.INDUSTRIAL_CASING.get().defaultBlockState();
        float turn = be.angle(pt), speed = be.speed();
        ItemStack item = be.shownInput();
        float itemY = 1.05f;

        switch (be.kind()) {
            case PRESS -> {
                float beat = (float) Math.abs(Math.sin(turn * 0.05f)) * speed;                 // desce e sobe
                float y = 1.9f - 0.65f * beat;
                box(metal, x, y, z, 0.9f, 0.45f, 0.9f, 0, pose, buf, lit, overlay);
                box(metal, x, y + 0.45f, z, 0.25f, 0.8f, 0.25f, 0, pose, buf, lit, overlay);
            }
            case CRUSHER -> {
                for (int side = -1; side <= 1; side += 2) {
                    Direction r = in.getClockWise();
                    box(metal, x + r.getStepX() * 0.28f * side, 1.0f, z + r.getStepZ() * 0.28f * side, 0.45f, 0.45f, 0.45f,
                            turn * side, pose, buf, lit, overlay);
                }
                itemY = 1.7f - 0.6f * (turn % 90f) / 90f * speed;                              // cai entre os rolos
            }
            case FURNACE -> {
                box(Blocks.MAGMA_BLOCK.defaultBlockState(), x, 1.0f, z, 1.5f, 0.12f + 0.08f * speed, 1.5f, 0,
                        pose, buf, speed > 0.1f ? 0xF000F0 : lit, overlay);
                itemY = 1.3f;
            }
        }
        if (item.isEmpty()) return;
        pose.pushPose();
        pose.translate(x, itemY, z);
        pose.mulPose(Axis.XP.rotationDegrees(90));
        pose.scale(0.6f, 0.6f, 0.6f);
        Minecraft.getInstance().getItemRenderer().renderStatic(item, ItemDisplayContext.FIXED, lit, overlay, pose, buf, be.getLevel(), 0);
        pose.popPose();
    }

    /** Bloco esticado com centro em x e z e base em y; roll gira em torno do proprio eixo deitado. */
    @SuppressWarnings("deprecation")
    private static void box(BlockState state, float x, float y, float z, float sx, float sy, float sz, float roll, PoseStack pose,
            MultiBufferSource buf, int light, int overlay) {
        pose.pushPose();
        pose.translate(x, y + sy / 2f, z);
        if (roll != 0) pose.mulPose(Axis.XP.rotationDegrees(roll % 360f));
        pose.scale(sx, sy, sz);
        pose.translate(-0.5f, -0.5f, -0.5f);
        Minecraft.getInstance().getBlockRenderer().renderSingleBlock(state, pose, buf, light, overlay);
        pose.popPose();
    }

    @Override
    public boolean shouldRenderOffScreen(MegaMachineBlockEntity be) {
        return true;
    }
}
