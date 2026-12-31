package com.modtek.datacenter.client;

import com.modtek.core.client.PartialModels;
import com.modtek.datacenter.DatacenterRackBlock;
import com.modtek.datacenter.DatacenterRackBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/**
 * Por tras da porta de vidro do Rack: uma gaveta por grupo de pecas instaladas (placa-mae e CPUs em cima, depois RAMs, GPUs e
 * discos), com as luzes acesas trabalhando; grupo vazio mostra so a prateleira. Barra de luz em cima da porta e ventoinhas
 * do teto girando ligado; vermelho piscando em OVERHEATED.
 */
@OnlyIn(Dist.CLIENT)
public class DatacenterRackRenderer implements BlockEntityRenderer<DatacenterRackBlockEntity> {
    /** Primeira vaga de cada gaveta, de cima para baixo: placa-mae e CPUs, RAMs, GPUs, discos. */
    private static final int[] DRAWERS = {DatacenterRackBlockEntity.SLOT_MB, DatacenterRackBlockEntity.SLOT_RAM, DatacenterRackBlockEntity.SLOT_GPU,
            DatacenterRackBlockEntity.SLOT_DRIVE, DatacenterRackBlockEntity.SLOTS};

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
        for (int i = 0; i < 4; i++) {
            boolean full = false;
            for (int k = DRAWERS[i]; k < DRAWERS[i + 1]; k++) full |= !be.items().getStackInSlot(k).isEmpty();
            if (!full) continue;
            com.modtek.core.client.Fx.part(pose, buffers, state, "datacenter_rack_gaveta" + (i + 1), light, overlay);
            if (on) com.modtek.core.client.Fx.shine(pose, buffers, state, "datacenter_rack_gaveta" + (i + 1) + "_on", overlay, 1f);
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
