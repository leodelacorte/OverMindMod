package com.modtek.automation.client;

import com.modtek.automation.FarmStationBlockEntity;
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

/** O portico: dois pes, a viga de um lado ao outro e as cabecas penduradas girando. */
@OnlyIn(Dist.CLIENT)
public final class FarmStationRenderer implements BlockEntityRenderer<FarmStationBlockEntity> {
    @Override
    public void render(FarmStationBlockEntity be, float pt, PoseStack pose, MultiBufferSource buf, int light, int overlay) {
        if (be.getLevel() == null) return;
        pose.pushPose();
        Fx.face(pose, be.getBlockState().getValue(com.modtek.automation.FarmStationBlock.FACING));
        com.modtek.core.machine.client.MachineRenderers.shine(be, pose, buf, be.getBlockState(), be.getLevel().getGameTime() + pt, overlay, "farm_station_luz");
        Fx.part(pose, buf, be.getBlockState(), "farm_station_vidro", light, overlay, 0xFFFFFF, 1f, net.minecraft.client.renderer.RenderType.translucent());
        pose.popPose();
        if (be.shownLength() == 0) return;
        Direction f = be.forward(), r = f.getClockWise();
        float along = 1 + be.carriage(pt);
        int width = be.shownWidth();
        float x = 0.5f + f.getStepX() * along, z = 0.5f + f.getStepZ() * along;
        BlockPos over = be.getBlockPos().above().relative(f, Math.round(along));
        int lit = LevelRenderer.getLightColor(be.getLevel(), over);
        BlockState state = be.getBlockState();
        float yaw = r == Direction.EAST ? 0 : r == Direction.SOUTH ? -90 : r == Direction.WEST ? 180 : 90;   // +x do modelo vira r

        for (int c = 0; c <= width; c++) {                                                       // a trelica, casa por casa
            part("farm_carro_viga", x + r.getStepX() * c, z + r.getStepZ() * c, yaw, state, pose, buf, lit, overlay);
        }
        part("farm_carro_poste", x, z, yaw, state, pose, buf, lit, overlay);
        part("farm_carro_poste", x + r.getStepX() * width, z + r.getStepZ() * width, yaw, state, pose, buf, lit, overlay);
        pose.pushPose();
        pose.translate(0, 1, 0);                                                                 // modelado um bloco abaixo: o jogo recusa modelo acima de y 32
        part("farm_carro_motor", x, z, yaw, state, pose, buf, lit, overlay);
        pose.popPose();

        float spin = be.angle(pt) % 360f;
        for (int c = 0; c < width; c++) {
            for (int h = 0; h < 2; h++) {
                ItemStack head = be.shownHead(h);
                if (head.isEmpty()) continue;
                float off = h == 0 ? 0.2f : -0.2f;                                              // a primeira vai na frente
                pose.pushPose();
                pose.translate(x + r.getStepX() * (c + 1) + f.getStepX() * off, 1.15f, z + r.getStepZ() * (c + 1) + f.getStepZ() * off);
                pose.mulPose(Axis.YP.rotationDegrees(spin));
                pose.scale(0.5f, 0.5f, 0.5f);
                Minecraft.getInstance().getItemRenderer().renderStatic(head, ItemDisplayContext.FIXED, lit, overlay, pose, buf, be.getLevel(), 0);
                pose.popPose();
            }
        }
    }

    private static void part(String name, float x, float z, float yaw, BlockState state, PoseStack pose, MultiBufferSource buf,
            int light, int overlay) {
        pose.pushPose();
        pose.translate(x, 0, z);
        pose.mulPose(Axis.YP.rotationDegrees(yaw));
        pose.translate(-0.5f, 0, -0.5f);
        Fx.part(pose, buf, state, name, light, overlay);
        pose.popPose();
    }

    @Override
    public boolean shouldRenderOffScreen(FarmStationBlockEntity be) {
        return true;
    }
}
