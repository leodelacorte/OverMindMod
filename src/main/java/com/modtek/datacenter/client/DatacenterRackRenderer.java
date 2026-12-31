package com.modtek.datacenter.client;

import com.modtek.core.client.PartialModels;
import com.modtek.datacenter.DatacenterRackBlock;
import com.modtek.datacenter.DatacenterRackBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/**
 * Por tras da porta de vidro do Rack: as pecas instaladas como modulos nas baias (placa-mae e CPUs em cima, 4 RAMs
 * em pe, 2 GPUs e 2 discos embaixo), cada uma com o visual do seu tier; baia vazia fica oca. Barra de luz em cima da porta
 * e ventoinhas do teto girando ligado; vermelho piscando em OVERHEATED.
 */
@OnlyIn(Dist.CLIENT)
public class DatacenterRackRenderer implements BlockEntityRenderer<DatacenterRackBlockEntity> {
    /** (x, y, escala, rotacao no plano) de cada baia, em coordenadas do bloco com a frente para o norte. */
    private static final float[][] BAYS = {
            {.30f, .72f, .17f, 0}, {.54f, .72f, .14f, 0}, {.72f, .72f, .14f, 0},
            {.27f, .57f, .16f, 90}, {.41f, .57f, .16f, 90}, {.55f, .57f, .16f, 90}, {.69f, .57f, .16f, 90},
            {.34f, .42f, .19f, 0}, {.66f, .42f, .19f, 0},
            {.34f, .27f, .16f, 0}, {.66f, .27f, .16f, 0}};

    public DatacenterRackRenderer(BlockEntityRendererProvider.Context ctx) {
    }

    @Override
    public void render(DatacenterRackBlockEntity be, float pt, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        com.modtek.core.client.Fx.connectors(be, pose, buffers, light, overlay);   // flange onde ha cabo/tubo encostado
        BlockState state = be.getBlockState();
        if (!(state.getBlock() instanceof DatacenterRackBlock) || be.getLevel() == null) return;
        pose.pushPose();
        PartialModels.faceLikeBlockstate(pose, state.getValue(DatacenterRackBlock.FACING));
        boolean on = be.clientRunning(), hot = be.clientOverheated();
        com.modtek.core.client.MovingRenderers.hum(be, "datacenter_rack.loop", on ? 1f : 0f, 0.28f);
        int inner = on ? LightTexture.pack(Math.max(LightTexture.block(light), 9), LightTexture.sky(light)) : light;
        for (int i = 0; i < DatacenterRackBlockEntity.SLOTS; i++) {
            float[] b = BAYS[i];
            HardwareRender.part(pose, buffers, be.getLevel(), be.items().getStackInSlot(i), 1f - b[0], b[1], 0.45f, b[2], 0, b[3], inner);
        }
        long t = be.getLevel().getGameTime();
        float fan = com.modtek.core.client.Fx.ramp(be, on || hot, 22f, t + pt);
        for (int k = 0; k < 2; k++) {                                                // as duas ventoinhas do teto
            pose.pushPose();
            pose.translate(k == 0 ? -3.7f / 16f : 3.7f / 16f, 0, 0);
            com.modtek.core.client.Fx.spin(pose, com.mojang.math.Axis.YP, k == 0 ? fan : -fan, 8, 0, 8);
            com.modtek.core.client.Fx.part(pose, buffers, state, "datacenter_rack_helice", light, overlay);
            pose.popPose();
        }
        if (on || hot) {
            int color = hot ? 0xFF3A2A : 0x35D6F0;
            float time = t + pt;
            float pulse = hot ? (t / 5 % 2 == 0 ? 1f : 0.15f) : 0.55f + 0.45f * Mth.sin(time * 0.15f);
            if (hot) com.modtek.core.client.Fx.panel(pose, buffers, 2.8f, 12.6f, 13.2f, 13f, 0.5f, color, pulse);          // a barra de luz fica vermelha
            // Barra de varredura de barramento de dados atras da porta de vidro
            float sweep = 3.4f + 8.6f * (0.5f + 0.5f * Mth.sin(time * (hot ? 0.28f : 0.09f)));
            com.modtek.core.client.Fx.panel(pose, buffers, 3.2f, sweep, 12.8f, sweep + 0.45f, 0.45f, color, hot ? 0.26f : 0.12f);
            // Luz interna suave atras das GPUs e exaustao termica inferior
            com.modtek.core.client.Fx.glow(pose, buffers, 0.5f, 0.48f, 0.42f, 0.36f, color, hot ? 0.24f * pulse : 0.12f);
            com.modtek.core.client.Fx.panel(pose, buffers, 2.9f, 2.6f, 13.1f, 3.2f, 0.25f, hot ? 0xFF5A2A : 0x20B8E8, hot ? 0.38f * pulse : 0.14f);
        }
        com.modtek.core.client.Fx.part(pose, buffers, state, "datacenter_rack_vidro", light, overlay, 0xFFFFFF, 1f, RenderType.translucent());
        pose.popPose();
    }
}
