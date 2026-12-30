package com.modtek.automation.client;

import com.modtek.automation.MegaMachineBlockEntity;
import com.modtek.core.client.Fx;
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
        BlockState state = be.getBlockState();
        float turn = be.angle(pt), speed = be.speed();
        float yaw = in.getAxis() == Direction.Axis.Z ? 0 : 90;                                  // x do modelo: de lado a lado
        ItemStack item = be.shownInput();
        float itemY = 1.05f;

        part("mega_mesa", x, 0, z, yaw, state, pose, buf, lit, overlay);                        // tampa o vao da base
        switch (be.kind()) {
            case PRESS -> {
                float beat = (float) Math.abs(Math.sin(turn * 0.05f)) * speed;                  // desce e sobe
                part("mega_press_ponte", x, 2, z, yaw, state, pose, buf, lit, overlay);
                part("mega_press_cabeca", x, 1.6f - 0.52f * beat, z, yaw, state, pose, buf, lit, overlay);
            }
            case CRUSHER -> {
                Direction r = in.getClockWise();
                for (int side = -1; side <= 1; side += 2) {
                    pose.pushPose();
                    pose.translate(x + r.getStepX() * 0.3f * side, 1.2f, z + r.getStepZ() * 0.3f * side);
                    pose.mulPose(Axis.YP.rotationDegrees(yaw));                                 // o rolo aponta para o fundo
                    pose.mulPose(Axis.ZP.rotationDegrees(turn * side % 360f));
                    pose.translate(-0.5f, -0.5f, -0.5f);
                    Fx.part(pose, buf, state, "mega_rolo", lit, overlay);
                    pose.popPose();
                }
                itemY = 1.75f - 0.6f * (turn % 90f) / 90f * speed;                              // cai entre os rolos
            }
            case FURNACE -> {
                part("mega_cadinho", x, 1, z, yaw, state, pose, buf, lit, overlay);
                part("mega_metal", x, 1 + 0.02f * (float) Math.sin(turn * 0.04f), z, yaw, state, pose, buf,
                        speed > 0.1f ? 0xF000F0 : lit, overlay);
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

    /** Peca modelada com o centro em x e z e a base em y. */
    private static void part(String name, float x, float y, float z, float yaw, BlockState state, PoseStack pose,
            MultiBufferSource buf, int light, int overlay) {
        pose.pushPose();
        pose.translate(x, y, z);
        pose.mulPose(Axis.YP.rotationDegrees(yaw));
        pose.translate(-0.5f, 0, -0.5f);
        Fx.part(pose, buf, state, name, light, overlay);
        pose.popPose();
    }

    @Override
    public boolean shouldRenderOffScreen(MegaMachineBlockEntity be) {
        return true;
    }
}
