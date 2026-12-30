package com.modtek.factory.client;

import java.util.List;

import com.modtek.core.client.Fx;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.level.block.state.BlockState;

/** Pecas que giram nas maquinas da fabrica (modelos parciais de tools/fabrica/gerar_fabrica.py, onde estao os pivos). */
public final class Moving {
    public static final List<String> PARTS = List.of("quarry_tambor", "quarry_polia", "quarry_broca",
            "quarry_viga", "quarry_poste", "quarry_eixo", "quarry_carro", "quarry_cabeca", "warehouse_roda",
            "warehouse_holo", "animal_pen_aspersor", "mob_grinder_rolo_a", "mob_grinder_rolo_b");

    private Moving() {}

    /** Desenha a peca girada {@code deg} graus em volta do eixo que passa por (x, y, z), em pixels do modelo. */
    static void part(PoseStack pose, MultiBufferSource buf, BlockState state, String name, int light, int overlay,
                     Axis axis, float deg, float x, float y, float z) {
        pose.pushPose();
        Fx.spin(pose, axis, deg, x, y, z);
        Fx.part(pose, buf, state, name, light, overlay);
        pose.popPose();
    }
}
