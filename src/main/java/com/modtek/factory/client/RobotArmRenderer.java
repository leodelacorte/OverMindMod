package com.modtek.factory.client;

import java.util.List;

import com.modtek.core.client.Fx;
import com.modtek.core.logistics.ConveyorBlockEntity;
import com.modtek.factory.RobotArmBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/**
 * O braco animado: a base gira, ombro e cotovelo sao calculados para a ferramenta chegar ao ponto (cinematica inversa),
 * o pulso fica sempre em pe e o pistao acompanha.
 */
public class RobotArmRenderer implements BlockEntityRenderer<RobotArmBlockEntity> {
    public static final List<String> PARTS = List.of("robot_arm_turret", "robot_arm_light", "robot_arm_upper", "robot_arm_fore", "robot_arm_piston",
            "robot_arm_gripper", "robot_arm_finger", "robot_arm_welder", "robot_arm_press", "robot_arm_wrench", "robot_arm_bit",
            "robot_arm_light_on", "robot_arm_turret_on", "robot_arm_upper_on", "robot_arm_fore_on", "robot_arm_finger_on", "robot_arm_welder_on", "robot_arm_press_on", "robot_arm_wrench_on",
            "robot_arm_light_erro", "robot_arm_turret_erro", "robot_arm_upper_erro", "robot_arm_fore_erro", "robot_arm_finger_erro", "robot_arm_welder_erro", "robot_arm_press_erro", "robot_arm_wrench_erro",
            "robot_arm_light_ia", "robot_arm_turret_ia", "robot_arm_upper_ia", "robot_arm_fore_ia", "robot_arm_finger_ia", "robot_arm_welder_ia", "robot_arm_press_ia", "robot_arm_wrench_ia");
    /** As pecas com luz (tools/fabrica/lote2_tek.py): gelo trabalhando, roxa com a IA no comando, vermelha com problema, apagada parada. */
    private static final java.util.Set<String> LIT = java.util.Set.of("robot_arm_light", "robot_arm_turret", "robot_arm_upper", "robot_arm_fore",
            "robot_arm_finger", "robot_arm_welder", "robot_arm_press", "robot_arm_wrench");
    /** Alturas e comprimentos em blocos. */
    private static final float SHOULDER = 13 / 16f, UPPER = 18 / 16f, FORE = 16 / 16f, TOOL = 10 / 16f;
    /** Grossura das pecas moveis. So a secao encolhe: os comprimentos ficam, entao a garra continua alcancando o mesmo ponto. */
    private static final float SLIM = .62f;
    /** Estado e brilho do braco que esta sendo desenhado (o desenho e todo numa thread so). */
    private static int state;
    private static boolean mind;
    private static float glow;

    /** Onde o pulso quer estar: giro da base (graus), avanco e altura da PONTA da ferramenta (blocos, a partir do chao do bloco). */
    private record Pose(float yaw, float reach, float tip) {}

    private static final Pose REST = new Pose(0, .55f, 1.15f);

    private static float smooth(float f) {
        f = Mth.clamp(f, 0, 1);
        return f * f * f * (f * (f * 6 - 15) + 10);                                     // arranca e freia sem tranco
    }

    /**
     * Uma viagem em arco entre os ticks {@code a} e {@code b}: sobe e recolhe no meio do caminho (chega de cima) e, ao
     * chegar, da uma assentada curta como uma peca pesada.
     */
    private static Pose move(Pose from, Pose to, float t, float a, float b) {
        float f = (t - a) / (b - a), s = smooth(f), arc = Mth.sin(Mth.clamp(f, 0, 1) * Mth.PI);
        float turn = Math.abs(to.yaw - from.yaw) / 180;
        float after = t - b, settle = after > 0 && after < 8 ? Mth.sin(after * 1.7f) * (float) Math.exp(-after * .55f) * .07f : 0;
        return new Pose(Mth.lerp(s, from.yaw, to.yaw),
                Mth.lerp(s, from.reach, to.reach) - arc * (.12f + .3f * turn),
                Mth.lerp(smooth(f * f * (3 - 2 * f)), from.tip, to.tip) + arc * (.3f + .2f * turn) - settle);
    }

    private static Pose pose(RobotArmBlockEntity be, float t) {
        // esteira e baixa; bau e maquina sao um bloco inteiro
        var at = be.getBlockPos();
        var f = be.getBlockState().getValue(BlockStateProperties.HORIZONTAL_FACING);
        Pose BELT = new Pose(0, 1, be.getLevel().getBlockEntity(at.relative(f)) instanceof ConveyorBlockEntity ? .6f : 1.12f);
        Pose CHEST = new Pose(180, 1, be.getLevel().getBlockEntity(at.relative(f.getOpposite())) instanceof ConveyorBlockEntity ? .6f : .95f);
        return switch (be.job()) {
            case WORK, CRAFT -> t < 12 ? move(REST, CHEST, t, 0, 10) : t < 48 ? move(CHEST, BELT, t, 12, 23) : move(BELT, REST, t, 48, 60);
            case FEED -> t < 12 ? move(REST, CHEST, t, 0, 10) : t < 29 ? move(CHEST, BELT, t, 12, 25) : move(BELT, REST, t, 29, 36);
            case UNLOAD -> t < 12 ? move(REST, BELT, t, 0, 10) : t < 29 ? move(BELT, CHEST, t, 12, 25) : move(CHEST, REST, t, 29, 36);
            default -> REST;
        };
    }

    @Override
    public void render(RobotArmBlockEntity be, float pt, PoseStack ps, MultiBufferSource buf, int light, int ov) {
        if (be.getLevel() == null) return;
        BlockState st = be.getBlockState();
        float time = be.getLevel().getGameTime() + pt, t = be.time() + (be.state() == 1 ? pt : 0);
        state = be.state();
        mind = be.mind() >= 0;
        glow = state == 1 ? .85f + .15f * Mth.sin(time * .12f) : time % 20 < 11 ? 1 : .4f;
        Pose p = pose(be, t);
        boolean acting = (be.job() == RobotArmBlockEntity.Job.WORK || be.job() == RobotArmBlockEntity.Job.CRAFT) && t > 24 && t < 48 && be.state() == 1;
        float reach = p.reach, tip = p.tip, spin = 0;
        RobotArmBlockEntity.Tool tool = be.tool();
        if (acting) {
            float in = smooth((t - 24) / 3) * smooth((48 - t) / 3);                      // o gesto entra e sai aos poucos
            switch (tool) {
                case WELDER -> {                                                        // tres pontos: solda, ergue, muda
                    float k = (t - 24) / 8, i = Mth.floor(k), f = smooth((k - i - .7f) / .3f), ang = (i + f) * 2.1f;
                    spin = Mth.sin(ang) * 7 * in;
                    reach += (Mth.cos(ang) * .1f + Mth.sin(time * 2.9f) * .006f) * in;
                    tip += (Mth.sin(f * Mth.PI) * .12f + Mth.sin(time * 4.1f) * .006f) * in;
                }
                case PRESS -> {                                                         // ergue devagar, desce com tudo
                    float f = t % 8 / 8;
                    tip += (f < .65f ? smooth(f / .65f) : 1 - (f - .65f) * (f - .65f) / (.35f * .35f)) * .34f * in;
                }
                case WRENCH -> {                                                        // vai rosqueando, com um coice a cada volta
                    tip += (.1f - (t - 24) / 24 * .12f + Math.max(0, Mth.sin(t * 1.05f)) * .05f) * in;
                    spin = Mth.sin(t * 2.1f) * 2.5f * in;
                }
                default -> {}
            }
        }
        if (be.job() == RobotArmBlockEntity.Job.NONE) {                                 // parado: respira e olha em volta
            tip += Mth.sin(time * .05f) * .02f;
            spin = Mth.sin(time * .017f + be.getBlockPos().getX()) * 9;
        }
        // o pulso atrasa um pouco em relacao ao giro da base, e a peca balanca junto
        float sway = Mth.clamp((p.yaw - pose(be, Math.max(0, t - 2)).yaw) * .22f, -16, 16);

        // ombro e cotovelo, no plano (altura, avanco)
        float wy = tip + TOOL, dy = wy - SHOULDER, d = Mth.clamp(Mth.sqrt(dy * dy + reach * reach), .35f, UPPER + FORE - .02f);
        float aim = (float) Mth.atan2(reach, dy);
        float bend = (float) Math.acos(Mth.clamp((UPPER * UPPER + d * d - FORE * FORE) / (2 * UPPER * d), -1, 1));
        float a1 = aim - bend;
        float ey = Mth.cos(a1) * UPPER, ez = Mth.sin(a1) * UPPER;
        float a2 = (float) Mth.atan2(Mth.sin(aim) * d - ez, Mth.cos(aim) * d - ey);
        float deg1 = a1 * Mth.RAD_TO_DEG, deg2 = a2 * Mth.RAD_TO_DEG;

        ps.pushPose();
        ps.translate(.5, 0, .5);
        ps.mulPose(Axis.YP.rotationDegrees(-st.getValue(BlockStateProperties.HORIZONTAL_FACING).toYRot() + p.yaw + spin));
        part(ps, buf, st, "robot_arm_turret", light, ov, 0);
        part(ps, buf, st, "robot_arm_light", light, ov, 0);

        // pistao: de tras da base ate o meio do braco
        float py = 8 / 16f, pz = -6 / 16f, my = SHOULDER + ey * .5f, mz = ez * .5f, len = Mth.sqrt((my - py) * (my - py) + (mz - pz) * (mz - pz));
        ps.pushPose();
        ps.translate(0, py, pz);
        ps.mulPose(Axis.XP.rotationDegrees((float) Mth.atan2(mz - pz, my - py) * Mth.RAD_TO_DEG));
        ps.scale(SLIM, len, SLIM);
        ps.translate(-.5, -.5, -.5);
        Fx.part(ps, buf, st, "robot_arm_piston", light, ov);
        ps.popPose();

        ps.translate(0, SHOULDER, 0);
        ps.mulPose(Axis.XP.rotationDegrees(deg1));
        part(ps, buf, st, "robot_arm_upper", light, ov, .5f);
        ps.translate(0, UPPER, 0);
        ps.mulPose(Axis.XP.rotationDegrees(deg2 - deg1));
        part(ps, buf, st, "robot_arm_fore", light, ov, .5f);
        ps.translate(0, FORE, 0);
        ps.mulPose(Axis.XP.rotationDegrees(-deg2));                                     // pulso em pe
        ps.mulPose(Axis.ZP.rotationDegrees(sway));

        switch (tool) {
            case GRIPPER -> {
                part(ps, buf, st, "robot_arm_gripper", light, ov, .5f);
                float open = Mth.lerp(Mth.lerp(pt, be.gripPrev, be.grip), 2.4f / 16, .6f / 16);
                for (int side = -1; side <= 1; side += 2) {
                    ps.pushPose();
                    ps.translate(side * (open + 1.5f / 16) * SLIM, 0, 0);
                    part(ps, buf, st, "robot_arm_finger", light, ov, .5f);
                    ps.popPose();
                }
            }
            case WELDER -> part(ps, buf, st, "robot_arm_welder", light, ov, .5f);
            case PRESS -> part(ps, buf, st, "robot_arm_press", light, ov, .5f);
            case WRENCH -> {
                part(ps, buf, st, "robot_arm_wrench", light, ov, .5f);
                ps.pushPose();
                if (acting) ps.mulPose(Axis.YP.rotationDegrees(time * 45 % 360));
                part(ps, buf, st, "robot_arm_bit", light, ov, .5f);
                ps.popPose();
            }
        }
        if (!be.held().isEmpty()) {
            ps.translate(0, -TOOL + .02f, 0);
            ps.scale(.55f, .55f, .55f);
            Minecraft.getInstance().getItemRenderer().renderStatic(be.held(), ItemDisplayContext.FIXED, light, ov, ps, buf, be.getLevel(), 0);
        }
        ps.popPose();
    }

    /** As pecas moveis sao modeladas com o eixo no meio do bloco: (8, 8*pivot*2, 8). */
    private static void part(PoseStack ps, MultiBufferSource buf, BlockState st, String name, int light, int ov, float pivot) {
        ps.pushPose();
        ps.scale(SLIM, 1, SLIM);
        ps.translate(-.5, -pivot, -.5);
        Fx.part(ps, buf, st, name, light, ov);
        if (state != 0 && LIT.contains(name)) Fx.shine(ps, buf, st, name + (state != 1 ? "_erro" : mind ? "_ia" : "_on"), ov, glow);
        ps.popPose();
    }

    @Override
    public boolean shouldRenderOffScreen(RobotArmBlockEntity be) { return false; }

    @Override
    public int getViewDistance() { return 64; }
}
