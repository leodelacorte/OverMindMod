package com.modtek.machines.piezo.client;

import java.util.List;

import org.joml.Matrix4f;

import com.modtek.core.client.Fx;
import com.modtek.core.client.PartialModels;
import com.modtek.core.client.StatusLed;
import com.modtek.machines.piezo.PiezoGeneratorBlock;
import com.modtek.machines.piezo.PiezoGeneratorBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/**
 * Pecas animadas do Gerador de Vibracao: a placa de impacto (modelo parcial "plate") afunda alguns pixels no pulso e
 * volta com efeito de mola; o cristal da um flash de gelo (brilho aditivo em camadas, so com cristal encaixado).
 */
@OnlyIn(Dist.CLIENT)
public class PiezoGeneratorRenderer implements BlockEntityRenderer<PiezoGeneratorBlockEntity> {
    public static final List<String> PARTS = List.of("piezo_generator_plate", "piezo_generator_luz_on", "piezo_generator_luz_erro",
            "piezo_generator_crystal_on", "piezo_generator_crystal_erro", "piezo_generator_plate_on", "piezo_generator_plate_erro");

    public PiezoGeneratorRenderer(BlockEntityRendererProvider.Context ctx) {
    }

    @Override
    public void render(PiezoGeneratorBlockEntity be, float pt, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        com.modtek.core.client.Fx.connectors(be, pose, buffers, light, overlay);   // flange onde ha cabo/tubo encostado
        BlockState state = be.getBlockState();
        if (!(state.getBlock() instanceof PiezoGeneratorBlock)) {
            return;
        }
        pose.pushPose();
        PartialModels.faceLikeBlockstate(pose, state.getValue(PiezoGeneratorBlock.FACING));
        float clock = be.getLevel().getGameTime() + pt;
        boolean hasCrystal = state.getValue(PiezoGeneratorBlock.HAS_CRYSTAL);                // o inventario nao viaja para o cliente; o blockstate sim
        StatusLed.State st = StatusLed.State.of(hasCrystal, false);
        StatusLed.shine(pose, buffers, state, st, clock, overlay, "piezo_generator_luz");
        if (hasCrystal) StatusLed.shine(pose, buffers, state, st, clock, overlay, "piezo_generator_crystal");
        pose.translate(0, be.plateOffset(pt) / 16f, 0);
        Fx.part(pose, buffers, state, "piezo_generator_plate", light, overlay);
        StatusLed.shine(pose, buffers, state, st, clock, overlay, "piezo_generator_plate");
        pose.popPose();

        float flash = be.flash();
        if (hasCrystal) {
            // Brilho suave em repouso para o cristal parecer carregado mesmo entre impactos
            float time = be.getLevel() == null ? 0f : be.getLevel().getGameTime() + pt;
            float idle = 0.14f + 0.06f * Mth.sin(time * 0.12f);
            com.modtek.core.client.Fx.glow(pose, buffers, 0.5f, 0.48f, 0.5f, 0.24f, 0x45D4FF, idle);
        }
        if (flash > 0.02f && hasCrystal) {
            VertexConsumer vc = buffers.getBuffer(RenderType.lightning());
            Matrix4f m = pose.last().pose();
            for (int k = 0; k < 3; k++) {
                float r = 0.1f + k * 0.07f;
                glowBox(vc, m, 0.5f, 0.47f, 0.5f, r, r * 1.5f, Math.round(140 * flash / (k + 1)));
            }
            // Onda de vibracao no chao + arco vertical na hora do pulso
            float ringR = 0.18f + (1f - flash) * 0.58f;
            com.modtek.core.client.Fx.ring(pose, buffers, 0.5f, 0.72f, 0.5f, ringR, 0.035f, 0x45D4FF, 0.58f * flash);
            com.modtek.core.client.Fx.beam(pose, buffers, 0.5f, 0.35f, 0.88f, 0.5f, 0.045f * flash, 0xE9FCFF, 0.45f * flash);
            com.modtek.core.client.Fx.glow(pose, buffers, 0.5f, 0.50f, 0.5f, 0.42f * flash, 0x8FE8FF, 0.52f * flash);
        }
    }

    /** Caixa de brilho (faces dos dois lados) centrada em (cx, cy, cz). */
    private static void glowBox(VertexConsumer vc, Matrix4f m, float cx, float cy, float cz, float rx, float ry, int al) {
        al = Mth.clamp(al, 0, 255);
        float x0 = cx - rx, x1 = cx + rx, y0 = cy - ry, y1 = cy + ry, z0 = cz - rx, z1 = cz + rx;
        float[][][] faces = {
                {{x0, y0, z0}, {x1, y0, z0}, {x1, y1, z0}, {x0, y1, z0}},
                {{x0, y0, z1}, {x1, y0, z1}, {x1, y1, z1}, {x0, y1, z1}},
                {{x0, y0, z0}, {x0, y0, z1}, {x0, y1, z1}, {x0, y1, z0}},
                {{x1, y0, z0}, {x1, y0, z1}, {x1, y1, z1}, {x1, y1, z0}},
                {{x0, y1, z0}, {x1, y1, z0}, {x1, y1, z1}, {x0, y1, z1}}};
        for (float[][] f : faces) {
            for (int i = 0; i < 4; i++) vc.vertex(m, f[i][0], f[i][1], f[i][2]).color(110, 220, 255, al).endVertex();
            for (int i = 3; i >= 0; i--) vc.vertex(m, f[i][0], f[i][1], f[i][2]).color(110, 220, 255, al).endVertex();
        }
    }
}
