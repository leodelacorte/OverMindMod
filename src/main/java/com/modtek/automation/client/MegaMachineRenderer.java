package com.modtek.automation.client;

import com.modtek.automation.MegaMachineBlockEntity;
import com.modtek.core.client.Fx;
import com.modtek.core.machine.client.MachineRenderers;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/**
 * Com a estrutura fechada, desenha a maquina inteira: a base, o corpo e o topo de cada uma e a peca que trabalha (o martelo da
 * Prensa, os tambores do Triturador), mais o item. Modelos de tools/fabrica/mega_tek.py: a origem e o bloco do meio, a frente e o norte.
 */
@OnlyIn(Dist.CLIENT)
public final class MegaMachineRenderer implements BlockEntityRenderer<MegaMachineBlockEntity> {
    @Override
    public void render(MegaMachineBlockEntity be, float pt, PoseStack pose, MultiBufferSource buf, int light, int overlay) {
        if (be.getLevel() == null) return;
        BlockState state = be.getBlockState();
        float time = be.getLevel().getGameTime() % 24000 + pt;
        String id = be.id;
        pose.pushPose();
        Fx.face(pose, be.inward().getOpposite());
        MachineRenderers.shine(be, pose, buf, state, time, overlay, id + "_luz");
        if (!be.formed()) {
            pose.popPose();
            return;
        }
        pose.translate(0, 0, 1);                                                                 // o bloco do meio
        int lit = LevelRenderer.getLightColor(be.getLevel(), be.getBlockPos().relative(be.inward()).above());
        float turn = be.angle(pt), speed = be.speed();
        ItemStack item = be.shownInput();
        float itemY = 1.4f;

        part(be, id + "_base", 0, 0, 0, state, pose, buf, lit, overlay, time);
        part(be, id + "_corpo", 0, 31, 0, state, pose, buf, lit, overlay, time);
        switch (be.kind()) {
            case PRESS -> {
                part(be, id + "_topo", 0, 64, 0, state, pose, buf, lit, overlay, time);
                float beat = (float) Math.pow(Math.abs(Math.sin(turn * 0.05f)), 3) * speed;      // demora em cima e bate depressa
                part(be, "mega_martelo", 0, 33 - 10.6f * beat, 0, state, pose, buf, lit, overlay, time);
            }
            case CRUSHER -> {
                for (int side = -1; side <= 1; side += 2) {
                    pose.pushPose();
                    pose.translate(side * 10 / 16f, 20 / 16f, 0);
                    Fx.spin(pose, Axis.ZP, -turn * side * .25f % 360f + (side > 0 ? 22.5f : 0), 8, 8, 8);   // engrenados: meio dente de diferenca
                    part(be, "mega_tambor", 0, 0, 0, state, pose, buf, lit, overlay, time);
                    pose.popPose();
                }
                itemY = 3.4f - 1.4f * (turn % 360f) / 360f * speed;                              // cai do funil para o meio dos tambores
            }
            case FURNACE -> {
                part(be, id + "_topo", 0, 64, 0, state, pose, buf, lit, overlay, time);
                itemY = 4.45f + .05f * Mth.sin(time * .08f);                                     // boiando na boca da chamine
            }
        }
        if (!item.isEmpty()) {
            pose.translate(.5f, itemY, .5f);
            pose.mulPose(Axis.XP.rotationDegrees(90));
            pose.scale(.6f, .6f, .6f);
            Minecraft.getInstance().getItemRenderer().renderStatic(item, ItemDisplayContext.FIXED, lit, overlay, pose, buf, be.getLevel(), 0);
        }
        pose.popPose();
    }

    /** Uma peca com o canto em (x, y, z), em pixels a partir do bloco do meio, e a luz de estado dela. */
    private static void part(MegaMachineBlockEntity be, String name, float x, float y, float z, BlockState state, PoseStack pose,
            MultiBufferSource buf, int light, int overlay, float time) {
        pose.pushPose();
        pose.translate(x / 16, y / 16, z / 16);
        Fx.part(pose, buf, state, name, light, overlay);
        MachineRenderers.shine(be, pose, buf, state, time, overlay, name);
        pose.popPose();
    }

    @Override
    public boolean shouldRenderOffScreen(MegaMachineBlockEntity be) {
        return true;
    }

    @Override
    public int getViewDistance() {
        return 96;
    }
}
