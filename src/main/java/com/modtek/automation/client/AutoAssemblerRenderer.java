package com.modtek.automation.client;

import com.modtek.automation.AutoAssemblerBlock;
import com.modtek.automation.AutoAssemblerBlockEntity;
import com.modtek.core.client.Fx;
import com.modtek.core.machine.UtilityMachine;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/** Ingredientes nas casas em cima, a peca girando no meio e a janela acesa (gelo trabalhando, vermelha com problema). */
@OnlyIn(Dist.CLIENT)
public final class AutoAssemblerRenderer implements BlockEntityRenderer<AutoAssemblerBlockEntity> {
    @Override
    public void render(AutoAssemblerBlockEntity be, float pt, PoseStack pose, MultiBufferSource buf, int light, int overlay) {
        if (be.getLevel() == null) return;
        float time = be.getLevel().getGameTime() + pt;
        for (int i = 0; i < 9; i++) {                                 // casas da textura do topo, deitadas
            pose.pushPose();
            pose.translate((10.5f + (i % 3) * 6) / 32f, 1.01f, (10.5f + (i / 3) * 6) / 32f);
            pose.mulPose(Axis.XP.rotationDegrees(90));
            item(be.shownCell(i), 0.15f, pose, buf, light, overlay, be);
            pose.popPose();
        }
        pose.pushPose();
        pose.translate(0.5f, 1.35f + 0.03f * (float) Math.sin(time * 0.1f), 0.5f);
        pose.mulPose(Axis.YP.rotationDegrees(be.angle(pt) % 360f));
        item(be.shownProduct(), 0.4f, pose, buf, light, overlay, be);
        pose.popPose();

        boolean lit = be.mood() != UtilityMachine.Mood.IDLE, ok = be.mood() == UtilityMachine.Mood.WORKING;
        float glow = ok ? .85f + .15f * (float) Math.sin(time * .09f) : time % 20 < 11 ? 1f : .35f;
        float work = be.speed();                                       // dois bracos que montam enquanto ela trabalha
        for (int side = 0; side < 2; side++) {
            float sway = (float) Math.sin(time * 0.25f + side * 3.1f) * work;
            pose.pushPose();
            pose.translate(side == 0 ? 0.18f : 0.82f, 0.03f * Math.max(0, sway), side == 0 ? 0.82f : 0.18f);
            pose.mulPose(Axis.YP.rotationDegrees(45 + 180 * side + 14 * sway));
            pose.translate(-0.5f, 0, -0.5f);
            Fx.part(pose, buf, be.getBlockState(), "montadora_braco", light, overlay);
            if (lit) Fx.shine(pose, buf, be.getBlockState(), "montadora_braco", ok, overlay, glow);
            pose.popPose();
        }

        if (!lit) return;
        pose.pushPose();
        Fx.face(pose, be.getBlockState().getValue(AutoAssemblerBlock.FACING));
        Fx.shine(pose, buf, be.getBlockState(), "auto_assembler_luz", ok, overlay, glow);
        pose.popPose();
    }

    private static void item(ItemStack s, float size, PoseStack pose, MultiBufferSource buf, int light, int overlay, AutoAssemblerBlockEntity be) {
        if (s.isEmpty()) return;
        pose.scale(size, size, size);
        Minecraft.getInstance().getItemRenderer().renderStatic(s, ItemDisplayContext.FIXED, light, overlay, pose, buf, be.getLevel(), 0);
    }
}
