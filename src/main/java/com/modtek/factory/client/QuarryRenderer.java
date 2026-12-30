package com.modtek.factory.client;

import com.modtek.core.client.Fx;
import com.modtek.factory.QuarryBlockEntity;
import com.modtek.hardware.client.HwPaint;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/** O portico da pedreira: quatro postes, trilhos, a ponte que anda, o carrinho e a broca descendo ate o bloco. */
public class QuarryRenderer implements BlockEntityRenderer<QuarryBlockEntity> {
    @Override
    public void render(QuarryBlockEntity be, float partial, PoseStack pose, MultiBufferSource buf, int light, int overlay) {
        BlockPos o = be.getBlockPos();
        var f = be.getBlockState().getValue(BlockStateProperties.HORIZONTAL_FACING);
        int n = be.size();
        BlockPos a = o.relative(f).relative(f.getClockWise(), -n / 2), b = o.relative(f, n).relative(f.getClockWise(), n / 2);
        double x0 = (Math.min(a.getX(), b.getX()) - o.getX()) * 16, x1 = (Math.max(a.getX(), b.getX()) - o.getX() + 1) * 16;
        double z0 = (Math.min(a.getZ(), b.getZ()) - o.getZ()) * 16, z1 = (Math.max(a.getZ(), b.getZ()) - o.getZ() + 1) * 16;
        var state = be.getBlockState();
        float time = (be.getLevel().getGameTime() % 24000) + partial;
        boolean on = be.working();
        // o carro do motor: desce acelerando, bate no fundo, volta depressa e respira (ciclo de 40 ticks)
        be.engage = Mth.clamp(be.engage + (on ? 1 : -1) * Minecraft.getInstance().getDeltaFrameTime() * .05f, 0, 1);
        float phase = time % 40;
        float stroke = phase < 24 ? (float) Math.pow(phase / 24, 3) : phase < 28 ? 1 : phase < 36 ? 1 - Mth.sin((phase - 28) / 8 * Mth.HALF_PI) : 0;
        float down = stroke * 4 * be.engage;
        float turn = Fx.ramp(be, on, 24, be.getLevel().getGameTime() + partial);           // acelera ao ligar e freia ao parar
        if (on && phase >= 24 && phase < 28) strike(be, down);
        pose.pushPose();
        Fx.face(pose, f);
        if (on || be.stuck())                                                             // apagada = parada
            Fx.part(pose, buf, state, on ? "quarry_luz_on" : "quarry_luz_erro", Fx.FULL, overlay);
        pose.pushPose();
        pose.translate(0, -down / 16, 0);
        Fx.part(pose, buf, state, "quarry_motor", light, overlay);
        if (on || be.stuck()) Fx.part(pose, buf, state, on ? "quarry_anel_on" : "quarry_anel_erro", Fx.FULL, overlay, 0xFFFFFF,
                .78f + .22f * Mth.sin(time * .25f), net.minecraft.client.renderer.RenderType.cutout());
        Moving.part(pose, buf, state, "quarry_broca", light, overlay, Axis.YP, turn, 8, 16, 8);
        pose.popPose();
        Moving.item(pose, buf, be.getLevel(), be.shown(), 13.75, 12, 2.75, .35f, ((be.getLevel().getGameTime() % 360) + partial) * 2, light, overlay);
        pose.popPose();
        HwPaint g = new HwPaint(pose, buf, light);
        double top = 36;                                                                  // a viga vai de top a top + 6, acima do motor
        for (double x : new double[]{x0, x1}) for (double z : new double[]{z0, z1}) {
            for (double h = 0; h < top; h += 16)
                piece(pose, buf, state, "quarry_poste", light, overlay, x - 8, h, z - 8, 1, Math.min(16, top - h) / 16, 1);
            g.light(x, top + 6, -z, 2, 2, 2, be.working() ? 0xFFB030 : be.finished() ? 0x35D6F0 : 0xFF4040);
        }
        beamX(pose, buf, state, light, overlay, x0, x1, top, z0);
        beamX(pose, buf, state, light, overlay, x0, x1, top, z1);
        beamZ(pose, buf, state, light, overlay, z0, z1, top, x0);
        beamZ(pose, buf, state, light, overlay, z0, z1, top, x1);
        BlockPos t = be.target();
        double tx = (t.getX() - o.getX()) * 16 + 8, ty = (t.getY() - o.getY()) * 16 + 16, tz = (t.getZ() - o.getZ()) * 16 + 8;
        if (Double.isNaN(be.headX)) {
            be.headX = tx;
            be.headY = ty;
            be.headZ = tz;
        }
        double k = Math.min(1, Minecraft.getInstance().getDeltaFrameTime() * .35);
        be.headX = Mth.lerp(k, be.headX, tx);
        be.headY = Mth.lerp(k, be.headY, ty);
        be.headZ = Mth.lerp(k, be.headZ, tz);
        double x = be.headX, z = be.headZ, y = Math.min(be.headY, top - 16);
        beamX(pose, buf, state, light, overlay, x0, x1, top + 1, z);                        // a ponte
        piece(pose, buf, state, "quarry_carro", light, overlay, x - 8, top + 7, z - 8, 1, 1, 1);
        for (double h = y + 12; h < top + 1; h += 16)
            piece(pose, buf, state, "quarry_eixo", light, overlay, x - 8, h, z - 8, 1, Math.min(16, top + 1 - h) / 16, 1);
        float spin = be.working() ? ((be.getLevel().getGameTime() % 24000) + partial) * 40 : 0;
        pose.pushPose();
        pose.translate(x / 16, y / 16, z / 16);
        pose.mulPose(Axis.YP.rotationDegrees(spin));
        pose.translate(-.5, 0, -.5);
        Fx.part(pose, buf, state, "quarry_cabeca", light, overlay);
        pose.popPose();
    }

    /** Uma faisca por batida, na boca do poco. */
    private static void strike(QuarryBlockEntity be, float down) {
        long cycle = be.getLevel().getGameTime() / 40;
        if (be.strike == cycle) return;
        be.strike = cycle;
        var r = be.getLevel().random;
        BlockPos p = be.getBlockPos();
        for (int i = 0; i < 8; i++)
            be.getLevel().addParticle(net.minecraft.core.particles.ParticleTypes.ELECTRIC_SPARK,
                    p.getX() + .5 + (r.nextFloat() - .5) * .4, p.getY() + .68, p.getZ() + .5 + (r.nextFloat() - .5) * .4,
                    (r.nextFloat() - .5) * .5, .15 + r.nextFloat() * .2, (r.nextFloat() - .5) * .5);
    }

    /** Uma peca do portico, com o canto do modelo em (x, h, z) pixels a partir do bloco. */
    private static void piece(PoseStack pose, MultiBufferSource buf, BlockState state, String name, int light, int overlay,
                              double x, double h, double z, double sx, double sy, double sz) {
        pose.pushPose();
        pose.translate(x / 16, h / 16, z / 16);
        pose.scale((float) sx, (float) sy, (float) sz);
        Fx.part(pose, buf, state, name, light, overlay);
        pose.popPose();
    }

    private static void beamX(PoseStack pose, MultiBufferSource buf, BlockState state, int light, int overlay, double a, double b, double h, double z) {
        for (double s = a; s < b; s += 16)
            piece(pose, buf, state, "quarry_viga", light, overlay, s, h, z - 8, Math.min(16, b - s) / 16, 1, 1);
    }

    private static void beamZ(PoseStack pose, MultiBufferSource buf, BlockState state, int light, int overlay, double a, double b, double h, double x) {
        for (double s = a; s < b; s += 16) {
            pose.pushPose();
            pose.translate((x + 8) / 16, h / 16, s / 16);
            pose.mulPose(Axis.YP.rotationDegrees(-90));                                      // o comprimento (X) vira Z
            pose.scale((float) (Math.min(16, b - s) / 16), 1, 1);
            Fx.part(pose, buf, state, "quarry_viga", light, overlay);
            pose.popPose();
        }
    }

    @Override
    public boolean shouldRenderOffScreen(QuarryBlockEntity be) { return true; }

    @Override
    public int getViewDistance() { return 96; }
}
