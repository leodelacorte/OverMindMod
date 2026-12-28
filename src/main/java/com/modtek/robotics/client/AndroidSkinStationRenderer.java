package com.modtek.robotics.client;

import com.modtek.core.client.Fx;
import com.modtek.robotics.AndroidSkinStationBlock;
import com.modtek.robotics.AndroidSkinStationBlockEntity;
import com.modtek.core.link.client.Tube;
import com.modtek.sovereign.energy.ForgedMetal;
import com.modtek.surgery.BodyBedBlock;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.ArrayList;
import java.util.List;

/** Dois bracos de pintura que giram em volta do corpo, a luz do disco e os cabos no chao ate a maca e a camara. */
@OnlyIn(Dist.CLIENT)
public class AndroidSkinStationRenderer implements BlockEntityRenderer<AndroidSkinStationBlockEntity> {
    private static final int ICE = 0xA8DEF0;
    private static final int[] PAINT = {0xC44238, 0xE2A430, 0x48A86A, 0x427ACC};

    public AndroidSkinStationRenderer(BlockEntityRendererProvider.Context c) {}

    @Override
    public boolean shouldRenderOffScreen(AndroidSkinStationBlockEntity be) { return true; }

    @Override
    public void render(AndroidSkinStationBlockEntity be, float pt, PoseStack ps, MultiBufferSource buf, int unused, int ov) {
        if (be.getLevel() == null) return;
        BlockState st = be.getBlockState();
        float t = be.getLevel().getGameTime() + pt, k = be.paintProgress(pt), fix = be.repairProgress(pt);
        int light = net.minecraft.client.renderer.LevelRenderer.getLightColor(be.getLevel(), be.getBlockPos().above());

        ps.pushPose();
        Fx.face(ps, st.getValue(AndroidSkinStationBlock.FACING));
        boolean near = Fx.near(be.getBlockPos(), 28);
        if (near) {
            Fx.ring(ps, buf, .5f, 6.1f / 16, .5f, 8.6f / 16, 1.1f / 16, ICE, .45f + .15f * Mth.sin(t * .07f));
            Fx.glow(ps, buf, .5f, 42f / 16, .5f, .8f, ICE, .3f);
        }
        boolean rig = be.rigging();
        tank(be, t, pt, rig ? 0 : fix, near, ps, buf, light, ov);
        float turn = k > 0 ? 540 * k * k * (3 - 2 * k) : 900 * fix * fix * (3 - 2 * fix), work = Mth.clamp(Math.min(fix * 10 - 1, (1 - fix) * 10), 0, 1);
        for (int side = 0; side < 2; side++) {
            ps.pushPose();
            Fx.spin(ps, Axis.YP, side * 180 + turn + Mth.sin(t * .02f) * 6, 8, 0, 8);
            ps.translate(0, k > 0 ? Mth.sin(k * Mth.TWO_PI * 2 + side * Mth.PI) * .35f : Mth.lerp(work, Mth.sin(t * .03f + side * 2) * .05f, Mth.sin(t * .11f + side * Mth.PI) * .45f), 0);
            Fx.part(ps, buf, st, "android_skin_station_braco", light, ov);
            if (k > 0 && near) {                                                                  // jato de tinta ate o corpo
                int c = PAINT[(int) (k * 8 + side) % 4];
                for (int i = 0; i < 4; i++) {
                    float f = (t * .25f + i * .25f) % 1;
                    Fx.glow(ps, buf, (-2.6f + 5 * f) / 16, 24f / 16, .5f, .07f + .1f * f, c, .8f * (1 - f));
                }
            }
            if (work > 0 && near) {                                                                 // solda: luz tremida onde o braco encosta no corpo
                float f = .6f + .4f * Mth.sin(t * 2.9f + side * 2) * Mth.sin(t * 1.7f);
                Fx.glow(ps, buf, 3.2f / 16, 24f / 16, .5f, .26f * f * work, rig ? 0x8FD8FF : be.metal().glow(), .9f * work);
                Fx.glow(ps, buf, 3.2f / 16, 24f / 16, .5f, .1f * work, 0xFFFFFF, work);
            }
            ps.popPose();
        }
        if (work > 0 && !rig) ribbons(be, t, fix, work, ps, buf, light);
        ps.popPose();

        link(be, be.table(), t, 0x4CE0B0, ps, buf, light, ov);
        link(be, be.cryo(), t, ICE, ps, buf, light, ov);
    }

    /** O metal do tanque: sobe e desce suave, com a superficie balancando; no reparo ele borbulha e corre pelo cano. */
    private static void tank(AndroidSkinStationBlockEntity be, float t, float pt, float fix, boolean near, PoseStack ps, MultiBufferSource buf, int light, int ov) {
        float full = be.shownUnits(pt) / AndroidSkinStationBlockEntity.METAL_MAX, x = -.5f, z = -7.5f / 16, y0 = 7.05f / 16;
        ForgedMetal m = be.metal();
        if (full > .004f) {
            float y1 = y0 + 13.8f / 16 * full;
            Tube.smooth(buf.getBuffer(Tube.TYPE), ps.last(), List.of(new Vec3(x, y0, z), new Vec3(x, y1, z)), 2.75f / 16, 12, Fx.mix(m.ramp()[1], m.ramp()[0], .15f), p -> light);
            Tube.smooth(buf.getBuffer(Tube.TYPE), ps.last(), List.of(new Vec3(x, y1, z), new Vec3(x, y1 + .012, z)), (2.3f + .3f * Mth.sin(t * .13f)) / 16, 12, Fx.mix(m.ramp()[1], m.ramp()[2], .7f), p -> light);
            if (near) {
                Fx.glow(ps, buf, x, y1, z, .3f, m.glow(), .3f + (fix > 0 ? .4f : 0));
                if (fix > 0) for (int i = 0; i < 3; i++) {                                             // bolhas e metal subindo pelo cano
                    float f = (t * .04f + i / 3f) % 1;
                    Fx.glow(ps, buf, x + Mth.sin(i * 2.4f) * .09f, y0 + (y1 - y0) * f, z + Mth.cos(i * 2.4f) * .09f, .07f, 0xFFFFFF, .7f * (1 - f));
                    Fx.glow(ps, buf, x - .22f * f, 25.6f / 16 + .1f * Mth.sin(f * Mth.PI), z + .7f * f, .12f, m.glow(), .9f * Mth.sin(f * Mth.PI));
                }
            }
        }
        Fx.part(ps, buf, be.getBlockState(), "android_skin_station_vidro", light, ov, 0xFFFFFF, 1f, net.minecraft.client.renderer.RenderType.translucent());
    }

    /** Duas fitas de metal liquido subindo em espiral pelo corpo. */
    private static void ribbons(AndroidSkinStationBlockEntity be, float t, float fix, float work, PoseStack ps, MultiBufferSource buf, int light) {
        for (int side = 0; side < 2; side++) {
            float go = (fix * 2.6f + side * .5f) % 1, fade = Mth.clamp(Math.min(go, 1 - go) * 6, 0, 1) * work;
            if (fade < .05f) continue;
            List<Vec3> p = new ArrayList<>();
            for (int i = 0; i <= 26; i++) {
                double a = t * .22 + side * Math.PI + i * .17, r = .43 + .03 * Math.sin(i * .9 + t * .3);
                p.add(new Vec3(.5 + Math.cos(a) * r, .45 + go * 1.7 + i * .011, .5 + Math.sin(a) * r));
            }
            Tube.smooth(buf.getBuffer(Tube.TYPE), ps.last(), p, .034f * fade, 6, Fx.mix(be.metal().ramp()[1], be.metal().ramp()[2], .4f), q -> net.minecraft.client.renderer.LightTexture.FULL_BRIGHT);
            Vec3 head = p.get(26);
            Fx.glow(ps, buf, (float) head.x, (float) head.y, (float) head.z, .16f, be.metal().glow(), .9f * fade);
        }
    }

    /** Cabo em L no chao, da borda da cabine ate a borda da outra estacao, com pulsos de luz. */
    private static void link(AndroidSkinStationBlockEntity be, BlockEntity to, float t, int rgb, PoseStack ps, MultiBufferSource buf, int light, int ov) {
        if (to == null || !(to.getBlockState().getBlock() instanceof BodyBedBlock)) return;
        AABB bed = BodyBedBlock.area(to.getBlockState(), to.getBlockPos()).move(-be.getBlockPos().getX(), 0, -be.getBlockPos().getZ());
        float cx = (float) bed.getCenter().x, cz = (float) bed.getCenter().z;
        float x0 = Mth.clamp(cx, -.8f, 1.8f), z0 = Mth.clamp(cz, -.8f, 1.8f);                      // por baixo da borda da cabine
        float x1 = Mth.clamp(x0, (float) bed.minX + .3f, (float) bed.maxX - .3f), z1 = Mth.clamp(z0, (float) bed.minZ + .3f, (float) bed.maxZ - .3f);
        BlockState st = be.getBlockState();
        run(ps, buf, st, x0, z0, x1, z0, light, ov);
        run(ps, buf, st, x1, z0, x1, z1, light, ov);
        float a = Math.abs(x1 - x0), b = Math.abs(z1 - z0), all = a + b;
        if (all < .1f || !Fx.near(be.getBlockPos(), 28)) return;
        for (int i = 0; i < 3; i++) {
            float d = (t * .03f + i * all / 3) % all;
            float x = d < a ? x0 + Math.signum(x1 - x0) * d : x1, z = d < a ? z0 : z0 + Math.signum(z1 - z0) * (d - a);
            Fx.glow(ps, buf, x, 2.1f / 16, z, .16f, rgb, .9f);
        }
    }

    private static void run(PoseStack ps, MultiBufferSource buf, BlockState st, float x0, float z0, float x1, float z1, int light, int ov) {
        float len = Math.abs(x1 - x0) + Math.abs(z1 - z0);
        if (len < .02f) return;
        ps.pushPose();
        ps.translate(x0, .005f, z0);
        ps.mulPose(Axis.YP.rotationDegrees(x1 > x0 ? 90 : x1 < x0 ? -90 : z1 > z0 ? 0 : 180));
        for (float d = 0; d < len; d += 1) {
            float part = Math.min(1, len - d);
            ps.pushPose();
            ps.translate(-.5f, 0, d);
            ps.scale(1, 1, part);
            Fx.part(ps, buf, st, "android_skin_station_cabo", light, ov);
            ps.popPose();
        }
        ps.popPose();
    }
}
