package com.modtek.factory.client;

import java.util.List;

import com.modtek.core.client.Fx;
import com.modtek.factory.FactoryBrainBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;

/** O cristal flutua e gira dentro de dois aneis; cada peca que a fabrica termina da um pulso (tools/fabrica/ia_tek.py). */
public class FactoryBrainRenderer implements BlockEntityRenderer<FactoryBrainBlockEntity> {
    public static final List<String> PARTS = List.of("factory_brain_nucleo", "factory_brain_anel1", "factory_brain_anel2",
            "factory_brain_luz_on", "factory_brain_luz_erro", "factory_brain_nucleo_on", "factory_brain_nucleo_erro",
            "factory_brain_anel1_on", "factory_brain_anel1_erro");
    /** Altura do centro do cristal, em pixels. */
    private static final float MID = 21;

    @Override
    public void render(FactoryBrainBlockEntity be, float pt, PoseStack ps, MultiBufferSource buf, int light, int ov) {
        if (be.getLevel() == null) return;
        BlockState st = be.getBlockState();
        float time = be.getLevel().getGameTime() % 24_000 + pt, a = Mth.lerp(pt, be.anglePrev, be.angle), pulse = Mth.lerp(pt, be.pulsePrev, be.pulse);
        boolean on = be.on();
        float glow = on ? Math.min(1, .8f + .1f * Mth.sin(time * .08f) + .2f * pulse) : time % 20 < 11 ? .8f : .3f;
        Fx.shine(ps, buf, st, "factory_brain_luz", on, ov, glow);

        ps.pushPose();
        if (on) ps.translate(0, Mth.sin(time * .06f) * .03f, 0);
        ps.pushPose();
        Fx.spin(ps, Axis.YP, a, 8, MID, 8);
        float k = 1 + .12f * pulse;
        ps.translate(.5, MID / 16, .5);
        ps.scale(k, k, k);
        ps.translate(-.5, -MID / 16, -.5);
        part(ps, buf, st, "factory_brain_nucleo", on, light, ov, glow);
        ps.popPose();

        ps.pushPose();
        Fx.spin(ps, Axis.YP, -a * .5f, 8, MID, 8);
        part(ps, buf, st, "factory_brain_anel1", on, light, ov, glow);
        ps.popPose();

        ps.pushPose();
        Fx.spin(ps, Axis.YP, a * .3f, 8, MID, 8);
        Fx.spin(ps, Axis.XP, 22 * Mth.sin(a * .02f), 8, MID, 8);
        Fx.part(ps, buf, st, "factory_brain_anel2", light, ov);
        ps.popPose();
        ps.popPose();
        if (on) Fx.glow(ps, buf, .5f, MID / 16, .5f, .6f + .5f * pulse, 0xA86BFF, .16f + .4f * pulse);
    }

    private static void part(PoseStack ps, MultiBufferSource buf, BlockState st, String name, boolean on, int light, int ov, float glow) {
        Fx.part(ps, buf, st, name, light, ov);
        Fx.shine(ps, buf, st, name, on, ov, glow);
    }

    @Override
    public int getViewDistance() { return 96; }
}
