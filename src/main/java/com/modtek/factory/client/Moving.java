package com.modtek.factory.client;

import java.util.List;

import com.modtek.core.client.Fx;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.level.block.state.BlockState;

/** Pecas que giram nas maquinas da fabrica. As posicoes sao as mesmas de tools/beleza_fases/fabrica_bonita.py. */
public final class Moving {
    public static final List<String> PARTS = List.of("fab_engrenagem", "fab_rolo", "fab_aspersor", "fab_holo", "fab_tambor");

    private Moving() {}

    /** Desenha a peca com o centro em (x, y, z) pixels, virada {@code yaw} e girada {@code deg} no proprio eixo. */
    static void part(PoseStack pose, MultiBufferSource buf, BlockState state, String name, int light, int overlay,
                     float x, float y, float z, float yaw, Axis axis, float deg, float k) {
        pose.pushPose();
        pose.translate(x / 16f, y / 16f, z / 16f);
        pose.mulPose(Axis.YP.rotationDegrees(yaw));
        pose.mulPose(axis.rotationDegrees(deg));
        pose.scale(k, k, k);
        pose.translate(-.5f, -.5f, -.5f);
        Fx.part(pose, buf, state, name, name.equals("fab_holo") ? LightTexture.FULL_BRIGHT : light, overlay);
        pose.popPose();
    }
}
