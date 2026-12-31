package com.modtek.machines.shaping.client;

import java.util.List;

import com.modtek.core.client.Fx;
import com.modtek.core.client.PartialModels;
import com.modtek.core.client.StatusLed;
import com.modtek.machines.MachineBlock;
import com.modtek.machines.shaping.ResonantHammerBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/** Cabeca do Martelo Ressonante subindo e batendo no cristal. */
@OnlyIn(Dist.CLIENT)
public class ResonantHammerRenderer implements BlockEntityRenderer<ResonantHammerBlockEntity> {
    public static final List<String> PARTS = List.of("resonant_hammer_head", "resonant_hammer_luz_on", "resonant_hammer_luz_erro",
            "resonant_hammer_head_on", "resonant_hammer_head_erro");

    /** Altura da face de cima do cristal da bigorna (1/16). */
    private static final float ANVIL_Y = 10.9f;

    public ResonantHammerRenderer(BlockEntityRendererProvider.Context ctx) {
    }

    /** [altura no quadro anterior, tempo da ultima batida] de cada martelo. */
    private static final java.util.Map<ResonantHammerBlockEntity, float[]> HIT = new java.util.WeakHashMap<>();

    /** A cada batida: dois aneis de onda gelo, coluna de impacto, faiscas radiais e carga na subida. */
    private static void shockwave(ResonantHammerBlockEntity be, float pt, PoseStack pose, MultiBufferSource buffers) {
        if (be.getLevel() == null) return;
        float time = be.getLevel().getGameTime() + pt, lift = be.headLift(pt);
        float y = ANVIL_Y / 16f + 0.01f;

        // Brilho de carga enquanto o martelo sobe preparado para bater
        if (be.speed() > 0.3f && lift > 1.0f) {
            float charge = Math.min(1f, (lift - 1.0f) / 5.0f);
            com.modtek.core.client.Fx.glow(pose, buffers, 0.5f, y + lift / 16f + 0.08f, 0.5f, 0.24f + 0.12f * charge, 0x45D4FF, 0.22f + 0.25f * charge);
        }

        float[] h = HIT.computeIfAbsent(be, k -> new float[]{lift, -100f});
        if (lift < 0.4f && h[0] >= 0.4f) h[1] = time;
        h[0] = lift;
        float age = (time - h[1]) / 12f;
        if (age < 0f || age > 1f) return;

        // Coluna vertical rapida no momento exato do impacto
        if (age < 0.35f) {
            float ba = 1f - (age / 0.35f);
            com.modtek.core.client.Fx.beam(pose, buffers, 0.5f, y, y + 0.65f, 0.5f, 0.055f * ba + 0.015f, 0xE9FCFF, 0.55f * ba);
        }

        com.modtek.core.client.Fx.ring(pose, buffers, 0.5f, y, 0.5f, 0.15f + 0.85f * age, 0.06f, 0x6FDEFF, 0.7f * (1f - age));
        if (age > 0.25f) {
            float a2 = (age - 0.25f) / 0.75f;
            com.modtek.core.client.Fx.ring(pose, buffers, 0.5f, y, 0.5f, 0.1f + 0.6f * a2, 0.04f, 0xBFF2FF, 0.5f * (1f - a2));
        }

        // 4 faiscas ressonantes saindo em cruz sobre a bigorna
        for (int i = 0; i < 4; i++) {
            double ang = Math.toRadians(i * 90.0 + 45.0);
            float dist = 0.08f + 0.42f * age;
            float sx = 0.5f + (float) Math.cos(ang) * dist;
            float sz = 0.5f + (float) Math.sin(ang) * dist;
            float sy = y + 0.06f + 0.12f * (float) Math.sin(age * Math.PI);
            com.modtek.core.client.Fx.glow(pose, buffers, sx, sy, sz, 0.11f * (1f - age) + 0.03f, 0xE9FCFF, 0.65f * (1f - age));
        }

        com.modtek.core.client.Fx.glow(pose, buffers, 0.5f, y + 0.05f, 0.5f, 0.38f, 0x6FDEFF, 0.65f * (1f - age));
    }

    @Override
    public void render(ResonantHammerBlockEntity be, float pt, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        pose.pushPose();
        var state = be.getBlockState();
        float time = be.getLevel() == null ? 0 : be.getLevel().getGameTime() + pt;
        StatusLed.State st = StatusLed.State.of(be.speed() > .3f, be.hasInput());
        PartialModels.faceLikeBlockstate(pose, state.getValue(MachineBlock.FACING));
        StatusLed.shine(pose, buffers, state, st, time, overlay, "resonant_hammer_luz");
        com.modtek.machines.shaping.client.ShownItem.forged(be, pose, buffers, ANVIL_Y, pt, light, overlay);
        shockwave(be, pt, pose, buffers);
        pose.translate(0, be.headLift(pt) / 16f, 0);
        Fx.part(pose, buffers, state, "resonant_hammer_head", light, overlay);
        StatusLed.shine(pose, buffers, state, st, time, overlay, "resonant_hammer_head");
        pose.popPose();
    }
}
