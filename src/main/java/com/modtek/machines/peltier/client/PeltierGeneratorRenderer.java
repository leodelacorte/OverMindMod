package com.modtek.machines.peltier.client;

import com.modtek.ModTek;
import com.modtek.core.client.PartialModels;
import com.modtek.machines.peltier.PeltierGeneratorBlock;
import com.modtek.machines.peltier.PeltierGeneratorBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/**
 * Pecas animadas da Celula Peltier 1x1 (modelos parciais de tools/peltier/gerar_peltier.py): a ventoinha do
 * radiador de tras gira em Z (velocidade pela saida de FE) e os ponteiros dos 2 relogios do painel esquerdo giram
 * em X (T quente e T fria, de -120 a +120 graus).
 */
@OnlyIn(Dist.CLIENT)
public class PeltierGeneratorRenderer implements BlockEntityRenderer<PeltierGeneratorBlockEntity> {
    public static final ResourceLocation FAN = id("fan");
    public static final ResourceLocation NEEDLE_HOT = id("needle_hot"), NEEDLE_COLD = id("needle_cold");
    /** Pecas curvas (malhas OBJ): escotilha, serpentinas, aros e capacitores; vidro; nucleo aceso/apagado. */
    public static final ResourceLocation CURVES = id("curvas"), GLASS = id("vidro");
    public static final ResourceLocation CORE_ON = id("nucleo_on"), CORE_OFF = id("nucleo_off");

    // pivos em coordenadas locais (x = 16 - bx), iguais a FAN/DIALS do gerador
    private static final float FAN_X = 8f / 16f, FAN_Y = 8f / 16f;
    private static final float[][] DIAL_PIVOTS = {{11.25f / 16f, 11.25f / 16f}, {7.25f / 16f, 11.25f / 16f}}; // {z, y}

    private static ResourceLocation id(String part) {
        return new ResourceLocation(ModTek.MOD_ID, "block/peltier_generator_" + part);
    }

    public PeltierGeneratorRenderer(BlockEntityRendererProvider.Context ctx) {
    }

    @Override
    public void render(PeltierGeneratorBlockEntity be, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        com.modtek.core.client.Fx.connectors(be, pose, buffers, light, overlay);   // flange onde ha cabo/tubo encostado
        BlockState state = be.getBlockState();
        if (!(state.getBlock() instanceof PeltierGeneratorBlock)) {
            return;
        }
        VertexConsumer buffer = buffers.getBuffer(RenderType.cutout());
        pose.pushPose();
        PartialModels.faceLikeBlockstate(pose, state.getValue(PeltierGeneratorBlock.FACING));

        PartialModels.draw(pose, buffer, state, CURVES, light, overlay);
        PartialModels.draw(pose, buffer, state, state.getValue(PeltierGeneratorBlock.LIT) ? CORE_ON : CORE_OFF, light, overlay);

        pose.pushPose();
        pose.translate(FAN_X, FAN_Y, 0);
        pose.mulPose(Axis.ZP.rotationDegrees(be.fanAngle(partialTick)));
        pose.translate(-FAN_X, -FAN_Y, 0);
        PartialModels.draw(pose, buffer, state, FAN, light, overlay);
        pose.popPose();

        // painel na lateral +x local: para quem olha esse painel, horario = rotacao negativa em X
        float[] dials = {be.hotDial(partialTick), be.coldDial(partialTick)};
        ResourceLocation[] needles = {NEEDLE_HOT, NEEDLE_COLD};
        for (int i = 0; i < 2; i++) {
            pose.pushPose();
            pose.translate(0, DIAL_PIVOTS[i][1], DIAL_PIVOTS[i][0]);
            pose.mulPose(Axis.XP.rotationDegrees(120f - 240f * dials[i]));
            pose.translate(0, -DIAL_PIVOTS[i][1], -DIAL_PIVOTS[i][0]);
            PartialModels.draw(pose, buffer, state, needles[i], light, overlay);
            pose.popPose();
        }
        com.modtek.core.client.StatusLed.draw(pose, buffers, be.getBlockPos(), be.shownOutput() > 0.05f ? com.modtek.core.client.StatusLed.State.WORKING : com.modtek.core.client.StatusLed.State.IDLE,
                be.getLevel().getGameTime() + partialTick, 1f);   // depois das pecas: troca o tipo de desenho
        // vidro por ultimo, no buffer translucido (deixa ver o filamento)
        PartialModels.draw(pose, buffers.getBuffer(RenderType.translucent()), state, GLASS, light, overlay, RenderType.translucent());
        pose.popPose();
    }
}
