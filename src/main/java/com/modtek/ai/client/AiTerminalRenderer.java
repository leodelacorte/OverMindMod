package com.modtek.ai.client;

import com.modtek.ai.AiTerminalBlock;
import com.modtek.ai.AiTerminalBlockEntity;
import com.modtek.core.client.Fx;
import com.modtek.core.client.MovingRenderers;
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
 * A mente da IA dentro da capsula do Terminal: vazia sem Nucleo, cristal apagado com o Nucleo instalado, aceso e roxo
 * ONLINE, pulsando rapido em TRAINING. Desenho em tools/fabrica/rede_tek.py.
 */
@OnlyIn(Dist.CLIENT)
public class AiTerminalRenderer implements BlockEntityRenderer<AiTerminalBlockEntity> {
    public AiTerminalRenderer(BlockEntityRendererProvider.Context ctx) {
    }

    @Override
    public void render(AiTerminalBlockEntity be, float pt, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        BlockState state = be.getBlockState();
        if (!(state.getBlock() instanceof AiTerminalBlock) || be.getLevel() == null) return;
        Fx.connectors(be, pose, buffers, light, overlay);   // flange onde ha cabo/tubo encostado
        boolean online = state.getValue(AiTerminalBlock.ONLINE);
        MovingRenderers.hum(be, "ai_terminal.loop", online ? 1f : 0f, 0.22f);
        pose.pushPose();
        Fx.face(pose, state.getValue(AiTerminalBlock.FACING));
        if (be.hasMind()) {
            float time = be.getLevel().getGameTime() + pt;
            float pulse = 0.5f + 0.5f * Mth.sin(time * (state.getValue(AiTerminalBlock.TRAINING) ? 0.5f : 0.1f));
            Fx.part(pose, buffers, state, "ai_terminal_cristal", online ? Fx.FULL : light, overlay, 0xFFFFFF, online ? 0.8f + 0.2f * pulse : 0.7f, RenderType.cutout());
            if (online) Fx.glow(pose, buffers, 0.5f, 15f / 16f, 9.4f / 16f, 0.55f, 0xB87AFF, 0.25f + 0.2f * pulse);
        }
        Fx.part(pose, buffers, state, "ai_terminal_vidro", light, overlay, 0xFFFFFF, 1f, RenderType.translucent());
        pose.popPose();
    }
}
