package com.modtek.automation.client;

import com.modtek.automation.FarmStationBlockEntity;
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
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/** O portico: dois pes, a viga de um lado ao outro e as cabecas penduradas girando. */
@OnlyIn(Dist.CLIENT)
public final class FarmStationRenderer implements BlockEntityRenderer<FarmStationBlockEntity> {
    @Override
    public void render(FarmStationBlockEntity be, float pt, PoseStack pose, MultiBufferSource buf, int light, int overlay) {
        if (be.getLevel() == null || be.shownLength() == 0) return;
        Direction f = be.forward(), r = f.getClockWise();
        float along = 1 + be.carriage(pt);
        int width = be.shownWidth();
        float x = 0.5f + f.getStepX() * along, z = 0.5f + f.getStepZ() * along;
        BlockPos over = be.getBlockPos().above().relative(f, Math.round(along));
        int lit = LevelRenderer.getLightColor(be.getLevel(), over);
        BlockState metal = ModBlocks.FARM_RAIL.get().defaultBlockState(), motor = ModBlocks.FARM_STATION.get().defaultBlockState();

        float mx = x + r.getStepX() * width / 2f, mz = z + r.getStepZ() * width / 2f;            // meio da viga
        boolean alongX = r.getStepX() != 0;
        box(metal, mx, 1.5f, mz, alongX ? width + 1 : 0.25f, 0.25f, alongX ? 0.25f : width + 1, pose, buf, lit, overlay);
        box(metal, x, 0.1f, z, 0.2f, 1.4f, 0.2f, pose, buf, lit, overlay);
        box(metal, x + r.getStepX() * width, 0.1f, z + r.getStepZ() * width, 0.2f, 1.4f, 0.2f, pose, buf, lit, overlay);
        box(motor, x, 1.45f, z, 0.5f, 0.45f, 0.5f, pose, buf, lit, overlay);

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

    /** Bloco esticado: centro em x e z, base em y. */
    @SuppressWarnings("deprecation")
    private static void box(BlockState state, float x, float y, float z, float sx, float sy, float sz, PoseStack pose,
            MultiBufferSource buf, int light, int overlay) {
        pose.pushPose();
        pose.translate(x - sx / 2f, y, z - sz / 2f);
        boolean flat = state.is(ModBlocks.FARM_RAIL.get());
        pose.scale(sx, flat ? sy * 8f : sy, sz);                              // o trilho tem 2 px de altura
        Minecraft.getInstance().getBlockRenderer().renderSingleBlock(state, pose, buf, light, overlay);
        pose.popPose();
    }

    @Override
    public boolean shouldRenderOffScreen(FarmStationBlockEntity be) {
        return true;
    }
}
