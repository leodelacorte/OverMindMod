package com.modtek.ai.client;

import org.joml.Matrix4f;
import org.joml.Vector3f;

import com.modtek.ai.AiTerminalBlock;
import com.modtek.ai.AiTerminalBlockEntity;
import com.modtek.machines.arcreactor.client.ArcReactorRenderer;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/**
 * Holograma da IA (ONLINE): rede neural ciano translucida flutuando e girando sobre o emissor do console - 3 camadas
 * de nos (4, 6, 4) ligadas por sinapses, com um cone de luz saindo do emissor. TRAINING: gira e pulsa mais rapido.
 */
@OnlyIn(Dist.CLIENT)
public class AiTerminalRenderer implements BlockEntityRenderer<AiTerminalBlockEntity> {
    private static final int[] LAYERS = {4, 6, 4};

    public AiTerminalRenderer(BlockEntityRendererProvider.Context ctx) {
    }

    @Override
    public void render(AiTerminalBlockEntity be, float pt, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        com.modtek.core.client.Fx.connectors(be, pose, buffers, light, overlay);   // flange onde ha cabo/tubo encostado
        com.modtek.core.client.MovingRenderers.hum(be, "ai_terminal.loop", be.getBlockState().getBlock() instanceof AiTerminalBlock && be.getBlockState().getValue(AiTerminalBlock.ONLINE) ? 1f : 0f, 0.22f);
        BlockState state = be.getBlockState();
        if (!(state.getBlock() instanceof AiTerminalBlock) || !state.getValue(AiTerminalBlock.ONLINE) || be.getLevel() == null) return;
        boolean training = state.getValue(AiTerminalBlock.TRAINING);
        float time = be.getLevel().getGameTime() + pt;
        float pulse = 0.65f + 0.35f * Mth.sin(time * (training ? 0.5f : 0.15f));
        VertexConsumer vc = buffers.getBuffer(RenderType.lightning());
        pose.pushPose();
        pose.translate(0.5, 1.0, 0.5);
        Matrix4f base = pose.last().pose();
        // cone de luz do emissor
        for (int k = 0; k < 3; k++) {
            float r = 0.08f + k * 0.07f;
            ArcReactorRenderer.segment(vc, base, new Vector3f(0, 0.02f, 0), new Vector3f(0, 0.3f + k * 0.05f, 0), r, 53, 214, 240, Math.round(30 * pulse));
        }
        pose.translate(0, 0.55 + 0.03 * Mth.sin(time * 0.08f), 0);
        pose.mulPose(Axis.YP.rotationDegrees(be.holoAngle(pt)));
        Matrix4f m = pose.last().pose();
        Vector3f[][] nodes = new Vector3f[LAYERS.length][];
        for (int l = 0; l < LAYERS.length; l++) {
            nodes[l] = new Vector3f[LAYERS[l]];
            float x = (l - 1) * 0.22f;
            for (int i = 0; i < LAYERS[l]; i++) {
                float a = i * Mth.TWO_PI / LAYERS[l];
                float rr = l == 1 ? 0.2f : 0.14f;
                nodes[l][i] = new Vector3f(x, Mth.sin(a) * rr, Mth.cos(a) * rr);
            }
        }
        for (int l = 0; l + 1 < LAYERS.length; l++) {
            for (Vector3f a : nodes[l]) {
                for (Vector3f b : nodes[l + 1]) {
                    ArcReactorRenderer.segment(vc, m, a, b, 0.006f, 120, 230, 250, Math.round(70 * pulse));
                }
            }
        }
        int k = 0;
        for (Vector3f[] layer : nodes) {
            for (Vector3f n : layer) {
                float fire = training && ((int) (time / 3) + k) % 5 == 0 ? 1.6f : 1f;
                float s = 0.025f * fire;
                ArcReactorRenderer.segment(vc, m, new Vector3f(n).add(0, -s, 0), new Vector3f(n).add(0, s, 0), s, 200, 250, 255, Math.round(200 * pulse));
                k++;
            }
        }
        pose.popPose();
    }

    @Override
    public boolean shouldRenderOffScreen(AiTerminalBlockEntity be) {
        return true;
    }
}
