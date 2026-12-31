package com.modtek.machines.lathe.client;

import java.util.List;

import com.modtek.core.client.Fx;
import com.modtek.core.client.PartialModels;
import com.modtek.core.client.StatusLed;
import com.modtek.machines.MachineBlock;
import com.modtek.machines.lathe.CncLatheBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/**
 * Pecas moveis do torno (modelos parciais de tools/fabrica/lote3_tek.py): o fuso (placa + barra) gira em
 * torno do eixo X e o carro-ferramenta desliza no eixo X; a ponta acende com a maquina girando.
 */
@OnlyIn(Dist.CLIENT)
public class CncLatheRenderer implements BlockEntityRenderer<CncLatheBlockEntity> {
    public static final List<String> PARTS = List.of("cnc_lathe_spindle", "cnc_lathe_barra", "cnc_lathe_peca", "cnc_lathe_carriage", "cnc_lathe_tip",
            "cnc_lathe_luz_on", "cnc_lathe_luz_erro", "cnc_lathe_spindle_on", "cnc_lathe_spindle_erro", "cnc_lathe_tip_on", "cnc_lathe_tip_erro");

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
        float time = be.getLevel() == null ? 0 : be.getLevel().getGameTime() + partialTick;
        StatusLed.State st = StatusLed.State.of(be.speed() > .3f, be.hasInput());
        pose.pushPose();
        PartialModels.faceLikeBlockstate(pose, state.getValue(MachineBlock.FACING));
        StatusLed.shine(pose, buffers, state, st, time, overlay, "cnc_lathe_luz");
        com.modtek.machines.shaping.client.ShownItem.draw(be, pose, buffers, 1.6f, 15.2f, 7f, .2f, light, overlay);   // em cima do cabecote

        pose.pushPose();
        pose.translate(0, AXIS_Y, AXIS_Z);
        pose.mulPose(Axis.XP.rotationDegrees(be.spindleAngle(partialTick)));
        pose.translate(0, -AXIS_Y, -AXIS_Z);
        Fx.part(pose, buffers, state, "cnc_lathe_spindle", light, overlay);
        StatusLed.shine(pose, buffers, state, st, time, overlay, "cnc_lathe_spindle");
        workpiece(be, partialTick, pose, buffers, state, light, overlay);
        pose.popPose();

        pose.pushPose();
        pose.translate(be.toolOffset(partialTick) / 16f, 0, 0);
        Fx.part(pose, buffers, state, "cnc_lathe_carriage", light, overlay);
        Fx.part(pose, buffers, state, "cnc_lathe_tip", light, overlay);
        StatusLed.shine(pose, buffers, state, st, time, overlay, "cnc_lathe_tip");
        pose.popPose();

        pose.popPose();
    }

    /** Barra bruta de um lado e peca pronta do outro; a divisa anda com o progresso, na cor do metal. */
    private static void workpiece(CncLatheBlockEntity be, float pt, PoseStack pose, MultiBufferSource buffers, BlockState state, int light, int overlay) {
        boolean in = be.hasInput();
        if (!in && be.product().isEmpty()) return;
        float p = in ? (8.2f + be.toolOffset(pt) - 5f) / 6.8f : 1f;                       // a barra vai de x 5 a 11,8; a divisa fica na ponta
        int rgb = com.modtek.core.client.Fx.tint(in ? be.shown() : be.product());
        piece(pose, buffers, state, "cnc_lathe_peca", 5f, p, rgb, light, overlay);
        piece(pose, buffers, state, "cnc_lathe_barra", 11.8f, 1f - p, rgb, light, overlay);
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
