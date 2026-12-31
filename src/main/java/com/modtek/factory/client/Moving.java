package com.modtek.factory.client;

import java.util.List;

import com.modtek.core.client.Fx;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.level.block.state.BlockState;

/** Pecas que giram nas maquinas da fabrica (modelos parciais de tools/fabrica/pedreira_tek.py e lote1_tek.py, onde estao os pivos). */
public final class Moving {
    public static final List<String> PARTS = List.of("quarry_luz_on", "quarry_luz_erro", "quarry_carro_on", "quarry_carro_erro", "quarry_viga_on", "quarry_viga_erro",
            "quarry_capitel_on", "quarry_capitel_erro", "quarry_cabeca_on", "quarry_cabeca_erro",
            "quarry_viga", "quarry_poste", "quarry_pe", "quarry_capitel", "quarry_eixo", "quarry_carro", "quarry_cabeca", "warehouse_luz_on",
            "warehouse_holo_on", "animal_pen_luz_on", "animal_pen_luz_erro", "animal_pen_aspersor", "animal_pen_aspersor_on", "animal_pen_aspersor_erro",
            "mob_grinder_luz_on", "mob_grinder_luz_erro", "mob_grinder_rolo_a", "mob_grinder_rolo_b");

    private Moving() {}

    /** Um item de verdade, centrado em (x, y, z) pixels do modelo, com o tamanho {@code k} (1 = um bloco). */
    static void item(PoseStack pose, MultiBufferSource buf, net.minecraft.world.level.Level level, net.minecraft.world.item.ItemStack stack,
                     double x, double y, double z, float k, float yaw, int light, int overlay) {
        if (stack.isEmpty()) return;
        pose.pushPose();
        pose.translate(x / 16, y / 16, z / 16);
        pose.mulPose(Axis.YP.rotationDegrees(yaw));
        pose.scale(k, k, k);
        net.minecraft.client.Minecraft.getInstance().getItemRenderer().renderStatic(stack,
                net.minecraft.world.item.ItemDisplayContext.FIXED, light, overlay, pose, buf, level, 0);
        pose.popPose();
    }

    /** Desenha a peca girada {@code deg} graus em volta do eixo que passa por (x, y, z), em pixels do modelo. */
    static void part(PoseStack pose, MultiBufferSource buf, BlockState state, String name, int light, int overlay,
                     Axis axis, float deg, float x, float y, float z) {
        pose.pushPose();
        Fx.spin(pose, axis, deg, x, y, z);
        Fx.part(pose, buf, state, name, light, overlay);
        pose.popPose();
    }
}
