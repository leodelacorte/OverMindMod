package com.modtek.datacenter.client;

import com.modtek.core.client.PartialModels;
import com.modtek.datacenter.DatacenterRackBlock;
import com.modtek.datacenter.DatacenterRackBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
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
 * em pe, 2 GPUs e 2 discos embaixo), cada uma com o visual do seu tier; baia vazia fica oca. LEDs ciano pulsando
 * ligado; vermelho piscando em OVERHEATED.
 */
@OnlyIn(Dist.CLIENT)
public class DatacenterRackRenderer implements BlockEntityRenderer<DatacenterRackBlockEntity> {
    /** (x, y, escala, rotacao no plano) de cada baia, em coordenadas do bloco com a frente para o norte. */
    private static final float[][] BAYS = {
            {.32f, .84f, .24f, 0}, {.56f, .84f, .17f, 0}, {.72f, .84f, .17f, 0},
            {.27f, .64f, .22f, 90}, {.41f, .64f, .22f, 90}, {.55f, .64f, .22f, 90}, {.69f, .64f, .22f, 90},
            {.34f, .45f, .28f, 0}, {.66f, .45f, .28f, 0},
            {.34f, .28f, .22f, 0}, {.66f, .28f, .22f, 0}};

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
        if (on || hot) {
            VertexConsumer vc = buffers.getBuffer(RenderType.lightning());
            int color = hot ? 0xFF3A2A : 0x35D6F0;
            float time = t + pt;
            float pulse = hot ? (t / 5 % 2 == 0 ? 1f : 0.15f) : 0.55f + 0.45f * Mth.sin(time * 0.15f);
            for (int k = 0; k < 4; k++) {
                float y0 = 0.22f + k * 0.0625f;
                float blink = !hot && ((t / 3 + k * 7) % 11 == 0) ? 0.3f : 1f;
                // brilho extra por cima dos LEDs da coluna do modelo (x local 0.5..1.5, z 0..0.5)
                HardwareRender.glow(vc, pose.last().pose(), 0.03f, y0, -0.005f, 0.095f, y0 + 0.035f, 0.035f, color, Math.round(200 * pulse * blink));
                HardwareRender.glow(vc, pose.last().pose(), 0.03f, y0 + 0.4375f, -0.005f, 0.095f, y0 + 0.4725f, 0.035f, color, Math.round(200 * pulse * blink));
            }
            // Barra de varredura de barramento de dados atras da porta de vidro
            float sweep = 3.0f + 9.5f * (0.5f + 0.5f * Mth.sin(time * (hot ? 0.28f : 0.09f)));
            com.modtek.core.client.Fx.panel(pose, buffers, 3.2f, sweep, 12.8f, sweep + 0.45f, 0.08f, color, hot ? 0.26f : 0.12f);
            // Luz interna suave atras das GPUs e exaustao termica inferior
            com.modtek.core.client.Fx.glow(pose, buffers, 0.5f, 0.48f, 0.42f, 0.36f, color, hot ? 0.24f * pulse : 0.12f);
            com.modtek.core.client.Fx.panel(pose, buffers, 3.5f, 1.5f, 12.5f, 2.1f, 0.04f, hot ? 0xFF5A2A : 0x20B8E8, hot ? 0.38f * pulse : 0.14f);
        }
        pose.popPose();
    }
}
