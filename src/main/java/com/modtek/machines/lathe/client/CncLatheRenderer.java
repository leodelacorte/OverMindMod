package com.modtek.machines.lathe.client;

import com.modtek.ModTek;
import com.modtek.core.client.PartialModels;
import com.modtek.machines.MachineBlock;
import com.modtek.machines.lathe.CncLatheBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/**
 * Pecas moveis do torno (modelos parciais de tools/torno/gerar_torno.py): o fuso (mandris + barra) gira em
 * torno do eixo X e o carro-ferramenta desliza no eixo X; a ponta ambar brilha com a maquina girando.
 */
@OnlyIn(Dist.CLIENT)
public class CncLatheRenderer implements BlockEntityRenderer<CncLatheBlockEntity> {
    public static final ResourceLocation SPINDLE = new ResourceLocation(ModTek.MOD_ID, "block/cnc_lathe_spindle");
    public static final ResourceLocation CARRIAGE = new ResourceLocation(ModTek.MOD_ID, "block/cnc_lathe_carriage");
    public static final ResourceLocation TIP = new ResourceLocation(ModTek.MOD_ID, "block/cnc_lathe_tip");

    /** Eixo do fuso no modelo (igual a AXIS_Y/AXIS_Z do gerador). */
    private static final float AXIS_Y = 10f / 16f, AXIS_Z = 8f / 16f;

    public CncLatheRenderer(BlockEntityRendererProvider.Context ctx) {
    }

    @Override
    public void render(CncLatheBlockEntity be, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        com.modtek.core.client.Fx.connectors(be, pose, buffers, light, overlay);   // flange onde ha cabo/tubo encostado
        BlockState state = be.getBlockState();
        if (!(state.getBlock() instanceof MachineBlock)) {
            return;
        }
        VertexConsumer buffer = buffers.getBuffer(RenderType.cutout());
        pose.pushPose();
        PartialModels.faceLikeBlockstate(pose, state.getValue(MachineBlock.FACING));
        com.modtek.core.client.StatusLed.draw(pose, buffers, be.getBlockPos(), be.speed() > 0.3f ? com.modtek.core.client.StatusLed.State.WORKING : be.hasInput() ? com.modtek.core.client.StatusLed.State.PROBLEM : com.modtek.core.client.StatusLed.State.IDLE,
                be.getLevel() == null ? 0 : be.getLevel().getGameTime() + partialTick, 0f);   // luz de estado padrao

        com.modtek.machines.shaping.client.ShownItem.draw(be, pose, buffers, 5.2f, 7.1f, 3.1f, 0.2f, light, overlay);
        buffer = buffers.getBuffer(RenderType.cutout());
        pose.pushPose();
        pose.translate(0, AXIS_Y, AXIS_Z);
        pose.mulPose(Axis.XP.rotationDegrees(be.spindleAngle(partialTick)));
        pose.translate(0, -AXIS_Y, -AXIS_Z);
        PartialModels.draw(pose, buffer, state, SPINDLE, light, overlay);
        workpiece(be, partialTick, pose, buffers, state, light, overlay);
        buffer = buffers.getBuffer(RenderType.cutout());
        pose.popPose();

        pose.pushPose();
        // a ferramenta acompanha o ponto que esta sendo usinado
        float off = be.hasInput() ? (-2f + 4f * be.shownProgress(partialTick)) * 0.85f + be.carriageOffset(partialTick) * 0.12f : be.carriageOffset(partialTick) * 0.2f;
        pose.translate(off / 16f, 0, 0);
        PartialModels.draw(pose, buffer, state, CARRIAGE, light, overlay);
        PartialModels.draw(pose, buffer, state, TIP, be.speed() > 0.05f ? LightTexture.FULL_BRIGHT : light, overlay);
        pose.popPose();

        pose.popPose();
    }

    /** Barra bruta de um lado e peca pronta do outro; a divisa anda com o progresso, na cor do metal. */
    private static void workpiece(CncLatheBlockEntity be, float pt, PoseStack pose, MultiBufferSource buffers, BlockState state, int light, int overlay) {
        boolean in = be.hasInput();
        if (!in && be.product().isEmpty()) return;
        float p = in ? be.shownProgress(pt) : 1f;
        int rgb = com.modtek.core.client.Fx.tint(in ? be.shown() : be.product());
        piece(pose, buffers, state, "cnc_lathe_peca", 6f, p, rgb, light, overlay);
        piece(pose, buffers, state, "cnc_lathe_barra", 10f, 1f - p, rgb, light, overlay);
    }

    private static void piece(PoseStack pose, MultiBufferSource buffers, BlockState state, String name, float from, float k, int rgb, int light, int overlay) {
        if (k < 0.02f) return;
        pose.pushPose();
        pose.translate(from / 16f, 0, 0);
        pose.scale(k, 1f, 1f);
        pose.translate(-from / 16f, 0, 0);
        com.modtek.core.client.Fx.part(pose, buffers, state, name, light, overlay, rgb, 1f, RenderType.cutout());
        pose.popPose();
    }
}
