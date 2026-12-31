package com.modtek.factory.client;

import com.modtek.core.client.Fx;
import com.modtek.factory.QuarryBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/** O portico da pedreira: quatro postes, trilhos, a ponte que anda, o carrinho e a broca descendo ate o bloco. */
public class QuarryRenderer implements BlockEntityRenderer<QuarryBlockEntity> {
    /** Altura de baixo das vigas e da cabeca da broca, em pixels, e quanto ela aumenta para encher o buraco de 9x9. */
    private static final double TOP = 48, HEAD = 29;
    private static final float BIG = 1.25f;
    private static final java.util.Set<String> LIT = java.util.Set.of("quarry_luz", "quarry_viga", "quarry_capitel", "quarry_carro", "quarry_cabeca");
    /** Do quadro que esta sendo desenhado (o desenho e todo numa thread so). */
    private String lamp;
    private float glow;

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
        lamp = on ? "on" : be.stuck() ? "erro" : null;                                    // apagada = parada
        glow = .78f + .22f * Mth.sin(time * .25f);
        // a broca: desce acelerando, bate no fundo, volta depressa e respira (ciclo de 40 ticks)
        be.engage = Mth.clamp(be.engage + (on ? 1 : -1) * Minecraft.getInstance().getDeltaFrameTime() * .05f, 0, 1);
        float phase = time % 40;
        float stroke = phase < 24 ? (float) Math.pow(phase / 24, 3) : phase < 28 ? 1 : phase < 36 ? 1 - Mth.sin((phase - 28) / 8 * Mth.HALF_PI) : 0;
        float lift = (1 - stroke) * 6 * be.engage;
        float turn = Fx.ramp(be, on, 24, be.getLevel().getGameTime() + partial);           // acelera ao ligar e freia ao parar
        pose.pushPose();
        Fx.face(pose, f);
        shine(pose, buf, state, "quarry_luz", overlay);
        Moving.item(pose, buf, be.getLevel(), be.shown(), 8, 18.5, 8, .35f, ((be.getLevel().getGameTime() % 360) + partial) * 2, light, overlay);
        pose.popPose();
        for (double x : new double[]{x0, x1}) for (double z : new double[]{z0, z1}) {
            for (double h = 0; h < TOP; h += 16)
                piece(pose, buf, state, "quarry_poste", light, overlay, x - 8, h, z - 8, 1, Math.min(16, TOP - h) / 16, 1);
            piece(pose, buf, state, "quarry_pe", light, overlay, x - 8, 0, z - 8, 1, 1, 1);
            piece(pose, buf, state, "quarry_capitel", light, overlay, x - 8, TOP, z - 8, 1, 1, 1);
        }
        beamX(pose, buf, state, light, overlay, x0, x1, TOP, z0);
        beamX(pose, buf, state, light, overlay, x0, x1, TOP, z1);
        beamZ(pose, buf, state, light, overlay, z0, z1, TOP, x0);
        beamZ(pose, buf, state, light, overlay, z0, z1, TOP, x1);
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
        if (on && phase >= 24 && phase < 28) strike(be, t);
        double x = be.headX, z = be.headZ, y = Math.min(be.headY + lift, TOP - HEAD * BIG);
        beamX(pose, buf, state, light, overlay, x0, x1, TOP + .4, z);                       // a ponte
        piece(pose, buf, state, "quarry_carro", light, overlay, x - 8, TOP + 9.9, z - 8, 1, 1, 1);
        for (double h = y + HEAD * BIG - 1; h < TOP + 1; h += 16)
            piece(pose, buf, state, "quarry_eixo", light, overlay, x - 8, h, z - 8, 1, Math.min(16, TOP + 1 - h) / 16, 1);
        pose.pushPose();
        pose.translate(x / 16, y / 16, z / 16);
        pose.mulPose(Axis.YP.rotationDegrees(turn));
        pose.scale(BIG, BIG, BIG);
        pose.translate(-.5, 0, -.5);
        Fx.part(pose, buf, state, "quarry_cabeca", light, overlay);
        shine(pose, buf, state, "quarry_cabeca", overlay);
        pose.popPose();
    }

    /** Uma chuva de faiscas por batida, onde a ponta encosta. */
    private static void strike(QuarryBlockEntity be, BlockPos p) {
        long cycle = be.getLevel().getGameTime() / 40;
        if (be.strike == cycle) return;
        be.strike = cycle;
        var r = be.getLevel().random;
        for (int i = 0; i < 10; i++)
            be.getLevel().addParticle(net.minecraft.core.particles.ParticleTypes.ELECTRIC_SPARK,
                    p.getX() + .5 + (r.nextFloat() - .5) * .6, p.getY() + 1.1, p.getZ() + .5 + (r.nextFloat() - .5) * .6,
                    (r.nextFloat() - .5) * .6, .15 + r.nextFloat() * .25, (r.nextFloat() - .5) * .6);
    }

    /** Uma peca do portico, com o canto do modelo em (x, h, z) pixels a partir do bloco. */
    private void piece(PoseStack pose, MultiBufferSource buf, BlockState state, String name, int light, int overlay,
                              double x, double h, double z, double sx, double sy, double sz) {
        pose.pushPose();
        pose.translate(x / 16, h / 16, z / 16);
        pose.scale((float) sx, (float) sy, (float) sz);
        Fx.part(pose, buf, state, name, light, overlay);
        shine(pose, buf, state, name, overlay);
        pose.popPose();
    }

    /** As luzes da peca, com brilho cheio: gelo trabalhando, vermelho com problema, nada quando parada. */
    private void shine(PoseStack pose, MultiBufferSource buf, BlockState state, String name, int overlay) {
        if (lamp != null && LIT.contains(name))
            Fx.part(pose, buf, state, name + "_" + lamp, Fx.FULL, overlay, 0xFFFFFF, glow, RenderType.cutout());
    }

    private void beamX(PoseStack pose, MultiBufferSource buf, BlockState state, int light, int overlay, double a, double b, double h, double z) {
        for (double s = a; s < b; s += 16)
            piece(pose, buf, state, "quarry_viga", light, overlay, s, h, z - 8, Math.min(16, b - s) / 16, 1, 1);
    }

    private void beamZ(PoseStack pose, MultiBufferSource buf, BlockState state, int light, int overlay, double a, double b, double h, double x) {
        for (double s = a; s < b; s += 16) {
            pose.pushPose();
            pose.translate((x + 8) / 16, h / 16, s / 16);
            pose.mulPose(Axis.YP.rotationDegrees(-90));                                      // o comprimento (X) vira Z
            pose.scale((float) (Math.min(16, b - s) / 16), 1, 1);
            Fx.part(pose, buf, state, "quarry_viga", light, overlay);
            shine(pose, buf, state, "quarry_viga", overlay);
            pose.popPose();
        }
    }

    @Override
    public boolean shouldRenderOffScreen(QuarryBlockEntity be) { return true; }

    @Override
    public int getViewDistance() { return 96; }
}
