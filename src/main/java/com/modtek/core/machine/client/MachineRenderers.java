package com.modtek.core.machine.client;

import com.modtek.automation.MechanicalArmBlockEntity;
import com.modtek.chemistry.FluidMachine;
import com.modtek.core.ModBlockEntities;
import com.modtek.core.client.Fx;
import com.modtek.core.machine.UtilityMachine;
import com.modtek.endgame.MatterSynthesizerBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.event.EntityRenderersEvent;

import java.util.List;

/**
 * Pecas moveis das maquinas utilitarias (modelos de tools/automacao/gerar_automacao.py). Os eixos de giro sao os
 * anotados no gerador, em pixels do modelo. Toda maquina tem luz de status: verde respirando = trabalhando, ambar
 * piscando = parada com problema, apagada = sem nada para fazer.
 */
@OnlyIn(Dist.CLIENT)
public final class MachineRenderers {
    /** Modelos parciais que o jogo precisa carregar. */
    public static final List<String> PARTS = List.of(
            "mechanical_arm_anel", "mechanical_arm_torre", "mechanical_arm_baixo", "mechanical_arm_cima", "mechanical_arm_dedo", "mechanical_arm_dedo2",
            "mechanical_arm_luz_on", "mechanical_arm_luz_erro", "mechanical_arm_torre_on", "mechanical_arm_torre_erro", "mechanical_arm_baixo_on",
            "mechanical_arm_baixo_erro", "mechanical_arm_cima_on", "mechanical_arm_cima_erro",
            "mechanical_drill_ponta", "mechanical_drill_luz_on", "mechanical_drill_luz_erro", "mechanical_saw_lamina", "mechanical_saw_lamina_on",
            "mechanical_saw_lamina_erro", "mechanical_saw_luz_on", "mechanical_saw_luz_erro", "mechanical_harvester_luz_on", "mechanical_harvester_luz_erro",
            "mechanical_harvester_rolo", "laser_quarry_fixo", "laser_quarry_lente", "laser_quarry_aro", "laser_quarry_luz",
            "matter_synthesizer_fixo", "matter_synthesizer_aro", "matter_synthesizer_luz",
            "acid_recycler_fixo", "acid_recycler_vidro", "acid_recycler_liq_a", "acid_recycler_liq_b", "acid_recycler_luz",
            "cryo_plant_fixo", "cryo_plant_vidro", "cryo_plant_liq_a", "cryo_plant_liq_b", "cryo_plant_luz", "cryo_plant_helice",
            "leaching_vat_vidro", "leaching_vat_acido", "leaching_vat_pa", "leaching_vat_ponte", "leaching_vat_luz",
            "ai_drone", "ai_drone_casco", "ai_drone_helice", "machine_connector", "machine_hatch_ceramica",
            "atomized_engine_volante", "atomized_engine_pistao_a", "atomized_engine_pistao_b",
            "atomized_engine_luz_on", "atomized_engine_luz_erro", "atomized_engine_volante_on", "atomized_engine_volante_erro", "atomized_engine_pistao_a_on", "atomized_engine_pistao_a_erro", "atomized_engine_pistao_b_on", "atomized_engine_pistao_b_erro",
            "transport_pad_aro", "transport_pad_nucleo", "transport_pad_brilho",
            "advanced_surgery_station_arco", "advanced_surgery_station_olho",
            "cryo_chamber_tampa", "cryo_chamber_vidro",
            "android_skin_station_braco", "android_skin_station_cabo", "android_skin_station_vidro");

    private MachineRenderers() {}

    @FunctionalInterface
    private interface Body<T extends UtilityMachine> {
        void draw(T be, Ctx c);
    }

    /** Tudo que uma peca precisa para ser desenhada. */
    private record Ctx(PoseStack pose, MultiBufferSource buf, BlockState state, int light, int overlay, float pt, float time) {
        void part(String name) {
            Fx.part(pose, buf, state, name, light, overlay);
        }

        void lit(String name, int rgb, float b) {
            Fx.part(pose, buf, state, name, Fx.FULL, overlay, rgb, b, RenderType.cutout());
        }

        void glass(String name) {
            Fx.part(pose, buf, state, name, light, overlay, 0xFFFFFF, 1f, RenderType.translucent());
        }
    }

    private static <T extends UtilityMachine> void register(EntityRenderersEvent.RegisterRenderers e, BlockEntityType<T> type, Body<T> body) {
        e.registerBlockEntityRenderer(type, ctx -> new BlockEntityRenderer<>() {
            @Override
            public void render(T be, float pt, PoseStack pose, MultiBufferSource buf, int light, int overlay) {
                if (be.getLevel() == null) return;
                Fx.connectors(be, pose, buf, light, overlay);          // flange onde ha cabo/tubo encostado
                pose.pushPose();
                BlockState st = be.getBlockState();
                if (st.hasProperty(BlockStateProperties.FACING)) Fx.face(pose, st.getValue(BlockStateProperties.FACING));
                else if (st.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) Fx.face(pose, st.getValue(BlockStateProperties.HORIZONTAL_FACING));
                Ctx c = new Ctx(pose, buf, st, light, overlay, pt, be.getLevel().getGameTime() + pt);
                float sp = be.speed(), shake = Math.max(Math.max(0f, be.shownPace() - 1.5f) * sp, 4.4f * sp * (1f - sp));   // peso: treme ao pegar e ao perder embalo
                //            // no limite (Overclock): treme de leve
                if (shake > 0.01f) {
                    float t = c.time;
                    pose.translate(Mth.sin(t * 2.9f) * 0.18f * shake / 16f, Math.abs(Mth.sin(t * 3.7f)) * 0.12f * shake / 16f,
                            Mth.cos(t * 3.3f) * 0.18f * shake / 16f);
                }
                lamp(be, c);
                body.draw(be, c);
                hatch(be, c);
                pose.popPose();
            }

            @Override
            public int getViewDistance() {
                return 64;
            }
        });
    }

    public static void register(EntityRenderersEvent.RegisterRenderers e) {
        e.registerBlockEntityRenderer(ModBlockEntities.AUTO_ASSEMBLER.get(), ctx -> new com.modtek.automation.client.AutoAssemblerRenderer());
        e.registerBlockEntityRenderer(ModBlockEntities.FARM_STATION.get(), ctx -> new com.modtek.automation.client.FarmStationRenderer());
        e.registerBlockEntityRenderer(ModBlockEntities.MEGA_MACHINE.get(), ctx -> new com.modtek.automation.client.MegaMachineRenderer());
        register(e, ModBlockEntities.MECHANICAL_ARM.get(), MachineRenderers::arm);
        register(e, ModBlockEntities.MECHANICAL_DRILL.get(), MachineRenderers::drill);
        register(e, ModBlockEntities.MECHANICAL_SAW.get(), MachineRenderers::saw);
        register(e, ModBlockEntities.MECHANICAL_HARVESTER.get(), MachineRenderers::harvester);
        register(e, ModBlockEntities.LASER_QUARRY.get(), MachineRenderers::quarry);
        register(e, ModBlockEntities.MATTER_SYNTHESIZER.get(), MachineRenderers::synthesizer);
        register(e, ModBlockEntities.ACID_RECYCLER.get(), MachineRenderers::tubes);
        register(e, ModBlockEntities.CRYO_PLANT.get(), MachineRenderers::tubes);
        register(e, ModBlockEntities.LEACHING_VAT.get(), MachineRenderers::vat);
        register(e, ModBlockEntities.ATOMIZED_ENGINE.get(), MachineRenderers::engine);
        register(e, ModBlockEntities.TRANSPORT_PAD.get(), MachineRenderers::pad);
    }

    /** Centro da luz de status de cada maquina, em pixels do modelo (lampada() de gerar_automacao.py). */
    private static final java.util.Map<String, float[]> LAMP_AT = java.util.Map.of(
            "laser_quarry", new float[]{8, 1.8f, .1f}, "matter_synthesizer", new float[]{8, 1.8f, .1f},
            "acid_recycler", new float[]{8, 14.3f, .1f}, "cryo_plant", new float[]{8, 14.3f, .1f}, "leaching_vat", new float[]{8, 2, .1f});

    /** As que ja estao no estilo tek (tools/fabrica/lote1_tek.py a lote3_tek.py): a luz faz parte do desenho. */
    public static final java.util.Set<String> TEK = java.util.Set.of("mechanical_saw", "mechanical_drill", "mechanical_harvester", "mechanical_arm",
            "atomized_engine");

    /** Gelo respirando = trabalhando, vermelha piscando = problema, nada = parada. */
    private static void shine(UtilityMachine be, Ctx c, String name) {
        if (be.mood() == UtilityMachine.Mood.IDLE) return;
        boolean ok = be.mood() == UtilityMachine.Mood.WORKING;
        Fx.shine(c.pose, c.buf, c.state, name, ok, c.overlay, ok ? 0.9f + 0.1f * Mth.sin(c.time * 0.09f) : c.time % 20 < 11 ? 1f : 0.35f);
    }

    /** Verde respirando, ambar piscando (1 s) ou apagada; acesa ganha um halo de luz (bloom falso). */
    private static void lamp(UtilityMachine be, Ctx c) {
        if (be.id.equals("transport_pad")) return;                    // o nucleo dela ja e a luz de status
        if (TEK.contains(be.id)) {
            shine(be, c, be.id + "_luz");
            return;
        }
        float[] at = LAMP_AT.get(be.id);
        switch (be.mood()) {
            case WORKING -> {
                float b = 0.78f + 0.22f * Mth.sin(c.time * 0.09f);
                c.lit(be.id + "_luz", 0x6CF08C, b);
                if (at != null && Fx.near(be.getBlockPos(), 24)) Fx.glow(c.pose, c.buf, at[0] / 16f, at[1] / 16f, at[2] / 16f - 0.03f, 0.16f, 0x6CF08C, 0.45f * b);
            }
            case PROBLEM -> {
                boolean on = c.time % 20 < 11;
                int rgb = be.status() == UtilityMachine.Status.NO_POWER ? 0xFF4A3A : 0xFFA830;      // vermelha: sem energia
                c.lit(be.id + "_luz", rgb, on ? 1f : 0.3f);
                if (at != null && on && Fx.near(be.getBlockPos(), 24)) Fx.glow(c.pose, c.buf, at[0] / 16f, at[1] / 16f, at[2] / 16f - 0.03f, 0.18f, rgb, 0.55f);
            }
            default -> Fx.part(c.pose, c.buf, c.state, be.id + "_luz", c.light, c.overlay, 0x5A6470, 1f, RenderType.cutout());
        }
    }

    // ------------------------------------------------------------------ Era 1
    private static void arm(MechanicalArmBlockEntity be, Ctx c) {
        float yaw = Mth.rotLerp(c.pt, be.prevAnimYaw, be.animYaw), reach = Mth.lerp(c.pt, be.prevAnimReach, be.animReach);
        float breathe = Mth.sin(c.time * 0.05f) * 1.2f;                              // quase parado, mas vivo
        ItemStack held = be.held();
        PoseStack ps = c.pose;
        c.part("mechanical_arm_anel");
        Fx.spin(ps, Axis.YP, -yaw, 8, 0, 8);
        c.part("mechanical_arm_torre");
        shine(be, c, "mechanical_arm_torre");
        Fx.spin(ps, Axis.XP, -24f + reach * 60f + breathe, 8, 7, 8);                 // ombro
        c.part("mechanical_arm_baixo");
        shine(be, c, "mechanical_arm_baixo");
        Fx.spin(ps, Axis.XP, 112f - reach * 70f - breathe, 8, 17, 8);                // cotovelo
        c.part("mechanical_arm_cima");
        shine(be, c, "mechanical_arm_cima");
        float close = be.grip(c.pt);
        ps.pushPose();
        ps.translate((0.25f - close) / 16f, 0, 0);
        c.part("mechanical_arm_dedo");
        ps.popPose();
        ps.pushPose();
        ps.translate((close - 0.25f) / 16f, 0, 0);
        c.part("mechanical_arm_dedo2");
        ps.popPose();
        if (held.isEmpty()) return;
        ps.translate(0.5f, 29f / 16f, 0.5f);
        ps.scale(0.42f, 0.42f, 0.42f);
        Minecraft.getInstance().getItemRenderer().renderStatic(held, ItemDisplayContext.FIXED, c.light, c.overlay, ps, c.buf, be.getLevel(), 0);
    }

    private static void drill(UtilityMachine be, Ctx c) {
        float push = be.speed() * (0.5f + 0.5f * Mth.sin(c.time * 0.45f));            // avanca e recua batendo
        c.pose.translate(0, 0, -push * 1.5f / 16f);
        Fx.spin(c.pose, Axis.ZP, be.angle(c.pt), 8, 8, 0);
        c.part("mechanical_drill_ponta");
    }

    private static void saw(UtilityMachine be, Ctx c) {
        Fx.spin(c.pose, Axis.XP, -be.angle(c.pt), 8, 8, 1.5f);
        c.part("mechanical_saw_lamina");
        shine(be, c, "mechanical_saw_lamina");
    }

    private static void harvester(UtilityMachine be, Ctx c) {
        Fx.spin(c.pose, Axis.XP, -be.angle(c.pt), 8, 5.5f, -2);
        c.part("mechanical_harvester_rolo");
    }

    /** Volante girando e os dois pistoes em tempos opostos. */
    private static void engine(UtilityMachine be, Ctx c) {
        PoseStack ps = c.pose;
        float a = be.angle(c.pt), lift = 0.8f * Mth.cos(a * Mth.DEG_TO_RAD);
        ps.pushPose();
        ps.translate(0, (lift - 0.8f) / 16f, 0);
        c.part("atomized_engine_pistao_a");
        shine(be, c, "atomized_engine_pistao_a");
        ps.popPose();
        ps.pushPose();
        ps.translate(0, (0.2f - lift) / 16f, 0);                                     // modelado 1 px abaixo do outro
        c.part("atomized_engine_pistao_b");
        shine(be, c, "atomized_engine_pistao_b");
        ps.popPose();
        ps.pushPose();
        Fx.spin(ps, Axis.ZP, a, 8, 6.5f, 0);
        c.part("atomized_engine_volante");
        shine(be, c, "atomized_engine_volante");
        ps.popPose();
    }

    /** Anel gira devagar quando ligada a outra e acelera na viagem; nucleo: ambar pronta, verde em uso, apagado sem par. */
    private static void pad(com.modtek.core.transport.TransportPadBlockEntity be, Ctx c) {
        PoseStack ps = c.pose;
        boolean on = be.linked();
        float sp = be.speed(), turn = Fx.ramp(be, on, 1.2f, c.time) + be.angle(c.pt) * 0.6f;
        boolean problem = be.mood() == UtilityMachine.Mood.PROBLEM;
        int rgb = problem ? 0xFF5038 : on ? Fx.mix(0xFF9F1C, 0x6CF08C, sp) : 0x5A6470;
        float b = problem ? (c.time % 20 < 11 ? 1f : 0.35f) : on ? 0.85f + 0.15f * Mth.sin(c.time * 0.08f) : 0.8f;
        boolean lit = on || problem;
        Fx.part(ps, c.buf, c.state, "transport_pad_nucleo", lit ? Fx.FULL : c.light, c.overlay, rgb, b, RenderType.cutout());
        ps.pushPose();
        Fx.spin(ps, Axis.YP, turn, 8, 0, 8);
        c.part("transport_pad_aro");
        Fx.part(ps, c.buf, c.state, "transport_pad_brilho", lit ? Fx.FULL : c.light, c.overlay, rgb, b, RenderType.cutout());
        ps.popPose();
        if (lit && Fx.near(be.getBlockPos(), 24)) Fx.glow(ps, c.buf, 0.5f, 4.5f / 16f, 0.5f, 0.3f, rgb, 0.35f * b);
        if (sp > 0.05f) {
            Fx.beam(ps, c.buf, 0.5f, 3.5f / 16f, 2f, 0.5f, 0.2f, rgb, 0.4f * sp);
            float t = c.time % 20 / 20f;
            Fx.ring(ps, c.buf, 0.5f, 0.25f + 1.6f * t, 0.5f, 0.38f, 0.05f, rgb, 0.7f * sp * (1 - t));
        }
    }

    // ------------------------------------------------------------------ Era 3
    private static void quarry(UtilityMachine be, Ctx c) {
        float on = be.speed();
        c.part("laser_quarry_fixo");
        PoseStack ps = c.pose;
        ps.pushPose();
        Fx.spin(ps, Axis.YP, -be.angle(c.pt) * 0.5f, 8, 0, 8);
        c.part("laser_quarry_aro");
        ps.popPose();
        ps.pushPose();
        Fx.spin(ps, Axis.YP, be.angle(c.pt), 8, 0, 8);
        ps.translate(0, Mth.sin(c.time * 0.08f) * 0.4f / 16f, 0);
        c.lit("laser_quarry_lente", 0xFFFFFF, 0.45f + 0.55f * on);
        ps.popPose();
        Fx.glow(ps, c.buf, 0.5f, 4f / 16f, 0.5f, 0.3f + 0.4f * on, 0x58E4FF, 0.15f + 0.5f * on);
        if (on > 0.05f) {
            float p = 0.8f + 0.2f * Mth.sin(c.time * 0.7f);
            Fx.beam(ps, c.buf, 0.5f, -12f, 5f / 16f, 0.5f, 0.14f * p, 0x58E4FF, 0.75f * on * p);
            for (int k = 0; k < 3; k++) {                                            // tres raios finos dos emissores
                double a = Math.toRadians(-be.angle(c.pt) * 0.5f + k * 120);
                Fx.beam(ps, c.buf, 0.5f + (float) Math.cos(a) * 0.28f, 0.2f, 0.4f, 0.5f - (float) Math.sin(a) * 0.28f, 0.03f, 0x9FF2FF, 0.6f * on);
            }
        }
    }

    private static void synthesizer(MatterSynthesizerBlockEntity be, Ctx c) {
        float on = be.speed();
        c.part("matter_synthesizer_fixo");
        PoseStack ps = c.pose;
        ps.pushPose();
        ps.translate(0, Mth.sin(c.time * 0.11f) * 2f * on / 16f, 0);                 // anel varre o item de cima a baixo
        c.part("matter_synthesizer_aro");
        ps.popPose();
        ItemStack mold = be.shownTemplate();
        if (on > 0.05f) Fx.beam(ps, c.buf, 0.5f, 4.6f / 16f, 11.3f / 16f, 0.5f, 0.11f, 0x58E4FF, 0.35f * on);
        if (mold.isEmpty()) return;
        ps.translate(0.5f, (7.9f + Mth.sin(c.time * 0.07f) * 0.3f) / 16f, 0.5f);
        ps.mulPose(Axis.YP.rotationDegrees(c.time * (1.5f + 4f * on)));
        ps.scale(0.36f, 0.36f, 0.36f);
        Minecraft.getInstance().getItemRenderer().renderStatic(mold, ItemDisplayContext.FIXED, Fx.FULL, c.overlay, ps, c.buf, be.getLevel(), 0);
    }

    private static void tubes(FluidMachine be, Ctx c) {
        c.part(be.id + "_fixo");
        for (int i = 0; i < 2; i++) {
            float lv = be.shownLevel(i, c.pt);
            if (lv < 0.01f) continue;
            c.pose.pushPose();
            Fx.fill(c.pose, lv, 4);
            c.lit(be.id + (i == 0 ? "_liq_a" : "_liq_b"), be.shownColor(i), 0.85f + 0.1f * Mth.sin(c.time * 0.06f + i));
            c.pose.popPose();
        }
        if (be.id.equals("cryo_plant")) {
            c.pose.pushPose();
            Fx.spin(c.pose, Axis.YP, be.angle(c.pt), 8, 0, 9.5f);
            c.part("cryo_plant_helice");
            c.pose.popPose();
        }
        c.glass(be.id + "_vidro");
    }

    private static void vat(FluidMachine be, Ctx c) {
        float lv = Math.min(1f, be.shownLevel(0, c.pt) + be.shownLevel(1, c.pt));
        c.part("leaching_vat_ponte");
        c.pose.pushPose();
        Fx.spin(c.pose, Axis.YP, be.angle(c.pt), 8, 0, 8);
        c.part("leaching_vat_pa");
        c.pose.popPose();
        if (lv > 0.01f) {
            c.pose.pushPose();
            Fx.fill(c.pose, lv * (1f + 0.01f * Mth.sin(c.time * 0.2f) * be.speed()), 3);
            c.lit("leaching_vat_acido", be.shownColor(0), 0.8f + 0.08f * Mth.sin(c.time * 0.07f));
            c.pose.popPose();
        }
        c.glass("leaching_vat_vidro");
    }

    // ------------------------------------------------------------------ escotilha de inspecao (abre com a tela aberta)
    /** Onde fica a escotilha (canto da dobradica, em px do modelo, na face leste) e de que familia ela e. */
    private record Hatch(float x, float y, float z, String family) {}

    private static final java.util.Map<String, Hatch> HATCHES = java.util.Map.of(
            "acid_recycler", new Hatch(15.5f, 6, 8.5f, "ceramica"), "cryo_plant", new Hatch(15.5f, 6, 8.5f, "ceramica"));
    private static final java.util.Map<UtilityMachine, float[]> HATCH_ANGLE = new java.util.WeakHashMap<>();

    /** Abre (~100 graus, 0,4 s) enquanto o jogador esta com a tela DESTA maquina aberta; fecha devagar depois. */
    private static void hatch(UtilityMachine be, Ctx c) {
        Hatch h = HATCHES.get(be.id);
        if (h == null) return;
        var pl = Minecraft.getInstance().player;
        boolean open = pl != null && pl.containerMenu instanceof com.modtek.core.machine.UtilityMenu um && um.be == be;
        float[] st = HATCH_ANGLE.computeIfAbsent(be, k -> new float[]{0f, c.time});
        float dt = Mth.clamp(c.time - st[1], 0f, 5f);
        st[1] = c.time;
        st[0] = Mth.clamp(st[0] + (open ? 0.13f : -0.07f) * dt, 0f, 1f);
        float k = st[0] * st[0] * (3 - 2 * st[0]);
        PoseStack ps = c.pose;
        ps.pushPose();
        ps.translate(h.x() / 16f, h.y() / 16f, h.z() / 16f);
        if (k > 0.02f) {                                                        // vao escuro atras da escotilha
            var vc = c.buf.getBuffer(RenderType.debugQuads());
            var m = ps.last().pose();
            float x = 0.02f / 16f, y1 = 5f / 16f, z1 = 6f / 16f;
            int[] in = be.mood() == UtilityMachine.Mood.WORKING ? new int[]{70, 42, 12} : new int[]{16, 18, 21};
            vc.vertex(m, x, 0, 0).color(in[0], in[1], in[2], 255).endVertex();
            vc.vertex(m, x, y1, 0).color(in[0], in[1], in[2], 255).endVertex();
            vc.vertex(m, x, y1, z1).color(in[0], in[1], in[2], 255).endVertex();
            vc.vertex(m, x, 0, z1).color(in[0], in[1], in[2], 255).endVertex();
        }
        Fx.spin(ps, Axis.YP, 100f * k, 0.25f, 0, 0);                            // dobradica na borda da frente
        c.part("machine_hatch_" + h.family());
        ps.popPose();
    }

    /** Direcao da frente, para as particulas. */
    public static Direction front(BlockState s) {
        return s.hasProperty(BlockStateProperties.FACING) ? s.getValue(BlockStateProperties.FACING)
                : s.hasProperty(BlockStateProperties.HORIZONTAL_FACING) ? s.getValue(BlockStateProperties.HORIZONTAL_FACING) : Direction.NORTH;
    }
}
