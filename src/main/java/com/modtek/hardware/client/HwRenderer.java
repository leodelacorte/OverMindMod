package com.modtek.hardware.client;

import com.modtek.hardware.HwBenchBlockEntity;
import com.modtek.hardware.HwProject;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;

/** O que acontece em cima da mesa: o minijogo, a peca sendo montada ao lado, o monitor e a cena final. */
public class HwRenderer implements BlockEntityRenderer<HwBenchBlockEntity> {
    @Override
    public void render(HwBenchBlockEntity be, float partial, PoseStack pose, MultiBufferSource buf, int light, int overlay) {
        float yaw = be.getBlockState().getValue(HorizontalDirectionalBlock.FACING).toYRot();
        pose.pushPose();
        pose.translate(.5, 0, .5);
        pose.mulPose(Axis.YP.rotationDegrees(-yaw));
        HwPaint g = new HwPaint(pose, buf, light);
        boolean mine = HwView.on(be);
        double time = be.getLevel() == null ? 0 : (be.getLevel().getGameTime() + partial) / 20.0;
        HwProject p = be.project();
        monitor(g, be, time);
        if (mine && HwView.hero != null) {                                             // cena final: sobe girando na luz
            HwProject hero = HwView.hero;
            double t = HwView.heroTime, in = 1 - Math.pow(1 - Math.min(1, t / 1.4), 3), h = HwPaint.TOP + 1 + in * 6 + Math.sin(t * 2) * .3;
            g.at(0, HwPaint.TOP, 0, 14, .6, 14, 0x232A3C);
            for (int i = 0; i < 16; i++) {
                double a = i / 16.0 * Math.PI * 2 + t * .8;
                g.light(Math.cos(a) * 9, HwPaint.TOP + .6, Math.sin(a) * 6.4, .8, .5 + in * (1 + Math.sin(t * 6 + i)), .8, 0x35D6F0);
            }
            pose.pushPose();
            pose.translate(0, h / 16, 0);
            pose.mulPose(Axis.XP.rotationDegrees((float) (in * 22)));
            pose.mulPose(Axis.YP.rotationDegrees((float) (t * 75)));
            pose.scale(1.15f, 1.15f, 1.15f);
            HwParts.draw(new HwPaint(pose, buf, HwPaint.BRIGHT), hero, 1, time);
            pose.popPose();
        } else {
            if (mine && HwView.game != null) HwView.game.draw(g);
            else {
                HwGame.mat(g);
                if (p == null) idle(g, time);
            }
            if (p != null) {                                                           // a peca, no suporte ao lado
                double f = p.steps.length == 0 ? 0 : be.index() / (double) p.steps.length;
                if (mine && HwView.game != null && HwView.game.score >= 0) f = (be.index() + 1) / (double) p.steps.length;
                double pop = mine ? 1 + Math.max(0, .35 - HwView.popped) : 1;
                g.at(18, HwPaint.TOP, 0, 9, .8, 9, 0x232A3C);
                g.light(18, HwPaint.TOP + .8, 0, 7, .1, 7, 0x2C8CB0);
                pose.pushPose();
                pose.translate(18 / 16.0, (HwPaint.TOP + 2.4) / 16, 0);
                pose.mulPose(Axis.XP.rotationDegrees(24));
                pose.mulPose(Axis.YP.rotationDegrees((float) (Math.sin(time * .8) * 25)));
                float s = (float) (.55 * pop);
                pose.scale(s, s, s);
                HwParts.draw(new HwPaint(pose, buf, light), p, Math.min(1, f), time);
                pose.popPose();
            }
        }
        pose.popPose();
    }

    /** Sem peca: ferramentas guardadas no tapete. */
    private static void idle(HwPaint g, double time) {
        g.turn(-5, 0, -1, 28, () -> {
            g.at(-5, HwPaint.TOP + .2, -1, 5, 1, 1.1, 0xF08A1C);
            g.at(-1.6, HwPaint.TOP + .5, -1, 2, .5, .5, 0xC8D0DC);
        });
        g.turn(5, 0, -2, -20, () -> {
            g.at(5, HwPaint.TOP + .2, -2, 4.4, .9, 1.2, 0x2850C8);
            g.at(8, HwPaint.TOP + .5, -2, 2, .4, .4, 0xD8DEE8);
        });
        g.at(1, HwPaint.TOP + .2, 1.5, 5, .5, 5, 0x1C6A50);
        g.light(1, HwPaint.TOP + .7, 1.5, 1.4, .3 + Math.max(0, Math.sin(time * 2)) * .1, 1.4, 0x35D6F0);
    }

    /** O painel de tras: uma barra por etapa e um osciloscopio. */
    private static void monitor(HwPaint g, HwBenchBlockEntity be, double time) {
        HwProject p = be.project();
        boolean on = be.stored() > 0;
        for (int i = 0; i < 24; i++) {
            double wave = Math.sin(i * .7 + time * (p == null ? 2 : 6)) * (p == null ? .8 : 1.8);
            g.light(-9 + i * .75, 24 + wave, 5.75, .5, .5, .2, on ? 0x35D6F0 : 0x24303C);
        }
        int n = p == null ? 0 : p.steps.length;
        for (int i = 0; i < n; i++)
            g.light((i - (n - 1) / 2.0) * 4, 19.4, 5.75, 3.2, 1, .2, i < be.index() ? 0x60FF80 : i == be.index() ? Math.sin(time * 8) > 0 ? 0xFFC830 : 0x806010 : 0x303848);
    }

    @Override
    public boolean shouldRenderOffScreen(HwBenchBlockEntity be) { return true; }
}
