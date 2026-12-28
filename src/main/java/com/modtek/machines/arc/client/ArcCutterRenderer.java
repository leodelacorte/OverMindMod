package com.modtek.machines.arc.client;

import com.modtek.ModTek;
import com.modtek.core.client.PartialModels;
import com.modtek.machines.MachineBlock;
import com.modtek.machines.arc.ArcCutterBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/** Cabeca de corte da Camara de Corte a Arco: anda em X e Z; o eletrodo ambar brilha com a maquina ligada. */
@OnlyIn(Dist.CLIENT)
public class ArcCutterRenderer implements BlockEntityRenderer<ArcCutterBlockEntity> {
    public static final ResourceLocation HEAD = new ResourceLocation(ModTek.MOD_ID, "block/arc_cutter_head");
    public static final ResourceLocation TIP = new ResourceLocation(ModTek.MOD_ID, "block/arc_cutter_tip");

    public ArcCutterRenderer(BlockEntityRendererProvider.Context ctx) {
    }

    @Override
    public void render(ArcCutterBlockEntity be, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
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
        boolean cutting = be.hasInput();
        float[] at = cutting ? point(be.shownProgress(partialTick)) : new float[]{8f, HEAD_Z};
        if (cutting || !be.product().isEmpty()) sheet(be, partialTick, pose, buffers, state, light, overlay, at);
        buffer = buffers.getBuffer(RenderType.cutout());
        pose.translate((at[0] - 8f) / 16f, 0, 0);
        PartialModels.draw(pose, buffer, state, HEAD, light, overlay);
        PartialModels.draw(pose, buffer, state, TIP, be.speed() > 0.3f ? LightTexture.FULL_BRIGHT : light, overlay);
        pose.popPose();
    }

    /** Z do eletrodo no modelo: a cabeca so anda em X; quem anda em Z e a chapa, como numa mesa de corte de verdade. */
    private static final float HEAD_Z = 9.5f;
    /** Desenho do corte na chapa (x, z em pixels): contorno e uma divisao no meio. */
    private static final float[][] PATH = {{5.5f, 7.75f}, {10.5f, 7.75f}, {10.5f, 9.9f}, {5.5f, 9.9f}, {5.5f, 7.75f}, {8f, 7.75f}, {8f, 9.9f}};
    private static final float TOTAL = length();

    private static float length() {
        float l = 0;
        for (int i = 1; i < PATH.length; i++) l += Math.abs(PATH[i][0] - PATH[i - 1][0]) + Math.abs(PATH[i][1] - PATH[i - 1][1]);
        return l;
    }

    /** Ponto do desenho em que o corte esta, para o progresso {@code p}. */
    private static float[] point(float p) {
        float left = p * TOTAL;
        for (int i = 1; i < PATH.length; i++) {
            float l = Math.abs(PATH[i][0] - PATH[i - 1][0]) + Math.abs(PATH[i][1] - PATH[i - 1][1]);
            if (left <= l) return new float[]{PATH[i - 1][0] + (PATH[i][0] - PATH[i - 1][0]) * left / l, PATH[i - 1][1] + (PATH[i][1] - PATH[i - 1][1]) * left / l};
            left -= l;
        }
        return PATH[PATH.length - 1];
    }

    /** Chapa na cor do metal com o risco do corte: em brasa perto do eletrodo, escuro onde ja esfriou. */
    private static void sheet(ArcCutterBlockEntity be, float pt, PoseStack pose, MultiBufferSource buffers, BlockState state, int light, int overlay, float[] at) {
        boolean in = be.hasInput();
        float done = (in ? be.shownProgress(pt) : 1f) * TOTAL;
        pose.pushPose();
        pose.translate(0, 0, (HEAD_Z - at[1]) / 16f);
        com.modtek.core.client.Fx.part(pose, buffers, state, "arc_cutter_chapa", light, overlay, com.modtek.core.client.Fx.tint(in ? be.shown() : be.product()), 1f, RenderType.cutout());
        VertexConsumer vc = buffers.getBuffer(RenderType.debugQuads());
        var m = pose.last().pose();
        float run = 0, w = 0.16f / 16f, y = 8.05f / 16f;
        for (int i = 1; i < PATH.length && run < done; i++) {
            float dx = PATH[i][0] - PATH[i - 1][0], dz = PATH[i][1] - PATH[i - 1][1], l = Math.abs(dx) + Math.abs(dz);
            for (float s = 0; s < l && run + s < done; s += 0.5f) {                  // pedacos de meio pixel, cada um com a sua temperatura
                float e = Math.min(Math.min(s + 0.5f, l), done - run);
                float heat = in && be.speed() > 0.1f ? Math.max(0f, 1f - (done - run - s) / 3.5f) : 0f;
                float x0 = (PATH[i - 1][0] + dx * s / l) / 16f, z0 = (PATH[i - 1][1] + dz * s / l) / 16f;
                float x1 = (PATH[i - 1][0] + dx * e / l) / 16f, z1 = (PATH[i - 1][1] + dz * e / l) / 16f;
                float r = 0.10f + 0.90f * heat, g = 0.10f + 0.62f * heat * heat, b = 0.12f + 0.25f * heat * heat * heat;
                vc.vertex(m, Math.min(x0, x1) - w, y, Math.min(z0, z1) - w).color(r, g, b, 1f).endVertex();
                vc.vertex(m, Math.min(x0, x1) - w, y, Math.max(z0, z1) + w).color(r, g, b, 1f).endVertex();
                vc.vertex(m, Math.max(x0, x1) + w, y, Math.max(z0, z1) + w).color(r, g, b, 1f).endVertex();
                vc.vertex(m, Math.max(x0, x1) + w, y, Math.min(z0, z1) - w).color(r, g, b, 1f).endVertex();
            }
            run += l;
        }
        pose.popPose();
    }
}
