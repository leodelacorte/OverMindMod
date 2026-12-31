package com.modtek.simulation.client;

import com.modtek.core.client.Fx;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/**
 * Pecas moveis das maquinas utilitarias na janela de simulacao (sem BlockEntity): os mesmos modelos parciais e eixos
 * do MachineRenderers, girando pelo relogio da simulacao. {@code work} = segundos desde o fim da montagem
 * (0 = montando: pecas paradas e luz apagada).
 */
@OnlyIn(Dist.CLIENT)
final class SmallParts {
    private SmallParts() {}

    private static final int FULL = LightTexture.FULL_BRIGHT, OV = OverlayTexture.NO_OVERLAY;

    static void draw(BlockState st, PoseStack ps, MultiBufferSource buf, float work) {
        String id = BuiltInRegistries.BLOCK.getKey(st.getBlock()).getPath();
        if (!isSmall(id)) return;
        float on = Mth.clamp(work / 1.2f, 0f, 1f), ticks = work * 20f;
        float angle = 24f * Math.max(0f, ticks - 12f) * on;                     // acelera e segue a toda
        ps.pushPose();
        if (st.hasProperty(BlockStateProperties.FACING)) Fx.face(ps, st.getValue(BlockStateProperties.FACING));
        else if (st.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) Fx.face(ps, st.getValue(BlockStateProperties.HORIZONTAL_FACING));
        if (com.modtek.core.machine.client.MachineRenderers.TEK.contains(id)) {
            if (on > 0.05f) Fx.shine(ps, buf, st, id + "_luz", true, OV, 0.8f + 0.2f * Mth.sin(ticks * 0.09f));
        } else if (on > 0.05f) Fx.part(ps, buf, st, id + "_luz", FULL, OV, 0x6CF08C, 0.78f + 0.22f * Mth.sin(ticks * 0.09f), RenderType.cutout());
        else Fx.part(ps, buf, st, id + "_luz", FULL, OV, 0x5A6470, 1f, RenderType.cutout());
        switch (id) {
            case "mechanical_drill" -> {
                ps.translate(0, 0, -on * (0.5f + 0.5f * Mth.sin(ticks * 0.45f)) * 1.5f / 16f);
                Fx.spin(ps, Axis.ZP, angle, 8, 8, 0);
                part(ps, buf, st, "mechanical_drill_ponta");
            }
            case "mechanical_saw" -> {
                Fx.spin(ps, Axis.XP, -angle, 8, 8, 1.5f);
                part(ps, buf, st, "mechanical_saw_lamina");
            }
            case "mechanical_harvester" -> {
                Fx.spin(ps, Axis.XP, -angle, 8, 5.5f, -2);
                part(ps, buf, st, "mechanical_harvester_rolo");
            }
            case "mechanical_arm" -> arm(st, ps, buf, ticks * on);
            case "laser_quarry" -> {
                part(ps, buf, st, "laser_quarry_fixo");
                ps.pushPose();
                Fx.spin(ps, Axis.YP, -angle * 0.5f, 8, 0, 8);
                part(ps, buf, st, "laser_quarry_aro");
                ps.popPose();
                ps.pushPose();
                Fx.spin(ps, Axis.YP, angle, 8, 0, 8);
                Fx.part(ps, buf, st, "laser_quarry_lente", FULL, OV, 0xFFFFFF, 0.45f + 0.55f * on, RenderType.cutout());
                ps.popPose();
                if (on > 0.05f) Fx.beam(ps, buf, 0.5f, -0.02f, 5f / 16f, 0.5f, 0.12f, 0x58E4FF, 0.75f * on);
            }
            case "matter_synthesizer" -> {
                part(ps, buf, st, "matter_synthesizer_fixo");
                ps.pushPose();
                ps.translate(0, Mth.sin(ticks * 0.11f) * 2f * on / 16f, 0);
                part(ps, buf, st, "matter_synthesizer_aro");
                ps.popPose();
                if (on > 0.05f) Fx.beam(ps, buf, 0.5f, 4.6f / 16f, 11.3f / 16f, 0.5f, 0.11f, 0x58E4FF, 0.35f * on);
            }
            case "acid_recycler", "cryo_plant" -> {
                part(ps, buf, st, id + "_fixo");
                int[] col = id.equals("cryo_plant") ? new int[]{0x9FE8FF, 0xD8F6FF} : new int[]{0x8FE07A, 0xD9E26A};
                for (int i = 0; i < 2; i++) {
                    float lv = 0.55f + 0.25f * on * Mth.sin(ticks * 0.03f + i * 2f);    // um enche enquanto o outro esvazia
                    ps.pushPose();
                    Fx.fill(ps, lv, 4);
                    Fx.part(ps, buf, st, id + (i == 0 ? "_liq_a" : "_liq_b"), FULL, OV, col[i], 0.9f, RenderType.cutout());
                    ps.popPose();
                }
                if (id.equals("cryo_plant")) {
                    ps.pushPose();
                    Fx.spin(ps, Axis.YP, angle, 8, 0, 9.5f);
                    part(ps, buf, st, "cryo_plant_helice");
                    ps.popPose();
                }
                Fx.part(ps, buf, st, id + "_vidro", FULL, OV, 0xFFFFFF, 1f, RenderType.translucent());
            }
            case "leaching_vat" -> {
                part(ps, buf, st, "leaching_vat_ponte");
                ps.pushPose();
                Fx.spin(ps, Axis.YP, angle, 8, 0, 8);
                part(ps, buf, st, "leaching_vat_pa");
                ps.popPose();
                ps.pushPose();
                Fx.fill(ps, 0.7f, 3);
                Fx.part(ps, buf, st, "leaching_vat_acido", FULL, OV, 0x9CE05A, 0.85f, RenderType.cutout());
                ps.popPose();
                Fx.part(ps, buf, st, "leaching_vat_vidro", FULL, OV, 0xFFFFFF, 1f, RenderType.translucent());
            }
            default -> {
            }
        }
        ps.popPose();
    }

    static boolean isSmall(String id) {
        return switch (id) {
            case "mechanical_drill", "mechanical_saw", "mechanical_harvester", "mechanical_arm", "laser_quarry",
                    "matter_synthesizer", "acid_recycler", "cryo_plant", "leaching_vat" -> true;
            default -> false;
        };
    }

    private static void part(PoseStack ps, MultiBufferSource buf, BlockState st, String name) {
        Fx.part(ps, buf, st, name, FULL, OV);
    }

    /** Braco indo de um bau ao outro: gira a torre e estica/encolhe (mesmas juntas do MachineRenderers.arm). */
    private static void arm(BlockState st, PoseStack ps, MultiBufferSource buf, float t) {
        float yaw = 45f + 45f * Mth.sin(t * 0.04f), reach = 0.55f + 0.3f * Mth.sin(t * 0.08f);
        part(ps, buf, st, "mechanical_arm_anel");
        Fx.spin(ps, Axis.YP, -yaw, 8, 0, 8);
        part(ps, buf, st, "mechanical_arm_torre");
        Fx.spin(ps, Axis.XP, -24f + reach * 60f, 8, 7, 8);
        part(ps, buf, st, "mechanical_arm_baixo");
        Fx.spin(ps, Axis.XP, 112f - reach * 70f, 8, 17, 8);
        part(ps, buf, st, "mechanical_arm_cima");
        float close = 0.5f + 0.5f * Mth.sin(t * 0.08f);
        ps.pushPose();
        ps.translate((0.25f - close) / 16f, 0, 0);
        part(ps, buf, st, "mechanical_arm_dedo");
        ps.popPose();
        ps.translate((close - 0.25f) / 16f, 0, 0);
        part(ps, buf, st, "mechanical_arm_dedo2");
    }
}
