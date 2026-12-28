package com.modtek.core.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/** Ajudantes para desenhar modelos parciais (pecas animadas) dentro de um BlockEntityRenderer. */
@OnlyIn(Dist.CLIENT)
public final class PartialModels {
    private PartialModels() {}

    /** Aplica a mesma rotacao do blockstate (y = 0/90/180/270 para N/E/S/W) em torno do centro do bloco. */
    public static void faceLikeBlockstate(PoseStack pose, Direction facing) {
        pose.translate(0.5, 0.5, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(-((facing.get2DDataValue() + 2) % 4) * 90f));
        pose.translate(-0.5, -0.5, -0.5);
    }

    /** Desenha o modelo parcial registrado em ModelEvent.RegisterAdditional. */
    public static void draw(PoseStack pose, VertexConsumer buffer, BlockState state, ResourceLocation id, int light, int overlay) {
        draw(pose, buffer, state, id, light, overlay, RenderType.cutout());
    }

    /** Idem, escolhendo o tipo de render (ex.: translucent para vidro; o buffer deve ser do mesmo tipo). */
    public static void draw(PoseStack pose, VertexConsumer buffer, BlockState state, ResourceLocation id, int light,
                            int overlay, RenderType type) {
        Minecraft mc = Minecraft.getInstance();
        Fx.mesh(pose.last(), buffer, state, mc.getModelManager().getModel(id), 1f, 1f, 1f, light, overlay, type);
    }
}
