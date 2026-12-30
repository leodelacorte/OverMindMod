package com.modtek.factory.client;

import java.util.List;

import com.modtek.core.client.Fx;
import com.modtek.factory.RobotArmBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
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
            "robot_arm_gripper", "robot_arm_finger", "robot_arm_welder", "robot_arm_press", "robot_arm_wrench", "robot_arm_bit");
    /** Alturas e comprimentos em blocos. */
    private static final float SHOULDER = 13 / 16f, UPPER = 18 / 16f, FORE = 16 / 16f, TOOL = 10 / 16f;
    private static final int[] LIGHTS = {0x35D6F0, 0x60FF80, 0xFFC830, 0xFF4040};

    /** Onde o pulso quer estar: giro da base (graus), avanco e altura da PONTA da ferramenta (blocos, a partir do chao do bloco). */
    private record Pose(float yaw, float reach, float tip) {
        Pose to(Pose b, float f) {
            float s = f <= 0 ? 0 : f >= 1 ? 1 : f * f * (3 - 2 * f);
            return new Pose(Mth.lerp(s, yaw, b.yaw), Mth.lerp(s, reach, b.reach), Mth.lerp(s, tip, b.tip));
        }
    }

    private static final Pose REST = new Pose(0, .55f, 1.15f), BELT_UP = new Pose(0, 1, 1.05f), BELT = new Pose(0, 1, .6f),
            CHEST_UP = new Pose(180, 1, 1.35f), CHEST = new Pose(180, 1, .95f);

    /** Pontos-chave (tick, pose) de cada ciclo. */
    private static Pose pose(RobotArmBlockEntity.Job job, float t) {
        Object[] k = switch (job) {
            case WORK -> new Object[]{0, REST, 6, CHEST_UP, 10, CHEST, 14, CHEST_UP, 20, BELT_UP, 24, BELT, 48, BELT, 52, BELT_UP, 60, REST};
            case FEED -> new Object[]{0, REST, 6, CHEST_UP, 10, CHEST, 14, CHEST_UP, 22, BELT_UP, 26, BELT, 29, BELT_UP, 36, REST};
            case UNLOAD -> new Object[]{0, REST, 6, BELT_UP, 10, BELT, 14, BELT_UP, 22, CHEST_UP, 26, CHEST, 29, CHEST_UP, 36, REST};
            default -> new Object[]{0, REST, 1, REST};
        };
        for (int i = 2; i < k.length; i += 2) {
            int a = (int) k[i - 2], b = (int) k[i];
            if (t <= b) return ((Pose) k[i - 1]).to((Pose) k[i + 1], (t - a) / (b - a));
        }
        return REST;
    }

    @Override
    public void render(RobotArmBlockEntity be, float pt, PoseStack ps, MultiBufferSource buf, int light, int ov) {
        if (be.getLevel() == null) return;
        BlockState st = be.getBlockState();
        float time = be.getLevel().getGameTime() + pt, t = be.time() + (be.state() == 1 ? pt : 0);
        Pose p = pose(be.job(), t);
        boolean acting = be.job() == RobotArmBlockEntity.Job.WORK && t > 24 && t < 48 && be.state() == 1;
        float reach = p.reach, tip = p.tip, spin = 0;
        RobotArmBlockEntity.Tool tool = be.tool();
        if (acting) switch (tool) {
            case WELDER -> {                                                            // pontos de solda em circulo
                reach += Mth.sin(time * .9f) * .09f;
                tip += Mth.sin(time * 2.6f) * .015f;
                spin = Mth.sin(time * .9f) * 6;
            }
            case PRESS -> tip += Math.max(0, Mth.sin(t * Mth.TWO_PI / 8)) * .28f;       // bate e volta
            case WRENCH -> tip += Mth.sin(time * 1.2f) * .02f;
            default -> {}
        }
        if (be.job() == RobotArmBlockEntity.Job.NONE) tip += Mth.sin(time * .05f) * .015f;              // respira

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
        ps.pushPose();
        ps.translate(-.5, 0, -.5);
        Fx.part(ps, buf, st, "robot_arm_light", LightTexture.FULL_BRIGHT, ov, LIGHTS[Mth.clamp(be.state(), 0, 3)], 1f, RenderType.cutout());
        ps.popPose();

        // pistao: de tras da base ate o meio do braco
        float py = 8 / 16f, pz = -6 / 16f, my = SHOULDER + ey * .5f, mz = ez * .5f, len = Mth.sqrt((my - py) * (my - py) + (mz - pz) * (mz - pz));
        ps.pushPose();
        ps.translate(0, py, pz);
        ps.mulPose(Axis.XP.rotationDegrees((float) Mth.atan2(mz - pz, my - py) * Mth.RAD_TO_DEG));
        ps.scale(1, len, 1);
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

        switch (tool) {
            case GRIPPER -> {
                part(ps, buf, st, "robot_arm_gripper", light, ov, .5f);
                float open = be.held().isEmpty() ? 2.2f / 16 : .6f / 16;
                for (int side = -1; side <= 1; side += 2) {
                    ps.pushPose();
                    ps.translate(side * (open + 1.5f / 16), 0, 0);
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
        ps.translate(-.5, -pivot, -.5);
        Fx.part(ps, buf, st, name, light, ov);
        ps.popPose();
    }

    @Override
    public boolean shouldRenderOffScreen(RobotArmBlockEntity be) { return false; }

    @Override
    public int getViewDistance() { return 64; }
}
