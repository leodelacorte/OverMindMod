package com.modtek.machines.furnace.client;

import java.util.List;

import com.modtek.core.client.Fx;
import com.modtek.core.client.PartialModels;
import com.modtek.core.client.StatusLed;
import com.modtek.machines.furnace.InductionFurnaceBlock;
import com.modtek.machines.furnace.InductionFurnaceBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/**
 * Ponteiro do termometro frontal (0 a 2000 C em 270 graus). Desenhado pelo bloco mestre (LEFT) dentro do bloco
 * RIGHT, que no sistema local (frente para o norte) fica em x - 1.
 */
@OnlyIn(Dist.CLIENT)
public class InductionFurnaceRenderer implements BlockEntityRenderer<InductionFurnaceBlockEntity> {
    public static final List<String> PARTS = List.of("induction_furnace_right_agulha", "induction_furnace_metal", "induction_furnace_molde",
            "induction_furnace_luz_on", "induction_furnace_luz_erro");

    /** Centro do mostrador no modelo do RIGHT: x local 8, y 8.9 (forno() de tools/fabrica/lote3_tek.py). */
    private static final float PIVOT_X = 8f / 16f, PIVOT_Y = 8.9f / 16f;

    public InductionFurnaceRenderer(BlockEntityRendererProvider.Context ctx) {
    }

    @Override
    public void render(InductionFurnaceBlockEntity be, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        com.modtek.core.client.Fx.connectors(be, pose, buffers, light, overlay);   // flange onde ha cabo/tubo encostado
        BlockState state = be.getBlockState();
        if (!(state.getBlock() instanceof InductionFurnaceBlock) || !be.isMaster()) {
            return;
        }
        // 0 C = -135 graus (embaixo a esquerda), 2000 C = +135 graus; ZP positivo gira para a direita de quem olha
        float t = Mth.clamp(be.needleTemperature(partialTick) / InductionFurnaceBlockEntity.MAX_TEMP, 0f, 1f);
        float angle = -135f + 270f * t;

        pose.pushPose();
        PartialModels.faceLikeBlockstate(pose, state.getValue(InductionFurnaceBlock.FACING));
        heat(be.needleTemperature(partialTick) / InductionFurnaceBlockEntity.MAX_TEMP, be.getLevel().getGameTime() + partialTick, pose, buffers,
                com.modtek.core.client.Fx.near(be.getBlockPos(), 24));
        float hot = be.needleTemperature(partialTick) / InductionFurnaceBlockEntity.MAX_TEMP, clock = be.getLevel().getGameTime() + partialTick;
        for (int i = 0; i < be.melting().size(); i++) {                       // os metais boiam, ficam em brasa e afundam
            pose.pushPose();
            float turn = clock * .8f + i * 180f;
            pose.translate(.5f + Mth.cos(turn * Mth.DEG_TO_RAD) * .09f, (16.5f - Mth.clamp(hot * 3f, 0f, 1f) * 1.4f + Mth.sin(clock * .09f + i * 2) * .25f) / 16f, .5f + Mth.sin(turn * Mth.DEG_TO_RAD) * .09f);
            pose.mulPose(Axis.YP.rotationDegrees(turn));
            pose.mulPose(Axis.XP.rotationDegrees(72f));
            pose.scale(.3f, .3f, .3f);
            net.minecraft.client.Minecraft.getInstance().getItemRenderer().renderStatic(be.melting().get(i), net.minecraft.world.item.ItemDisplayContext.FIXED, hot > .3f ? 0xF000F0 : light, overlay, pose, buffers, be.getLevel(), 0);
            pose.popPose();
        }
        int st = be.clientStatus();
        boolean working = st == InductionFurnaceBlockEntity.HEATING || st == InductionFurnaceBlockEntity.MELTING;
        StatusLed.shine(pose, buffers, state, StatusLed.State.of(working, st != InductionFurnaceBlockEntity.IDLE), clock, overlay, "induction_furnace_luz");
        if (!be.melting().isEmpty() && hot > .3f)                                        // o metal derretido clareia com a temperatura
            Fx.part(pose, buffers, state, "induction_furnace_metal", Fx.FULL, overlay, 0xFFFFFF, Mth.clamp(.35f + hot * .75f, 0f, 1f), RenderType.cutout());
        if (st == InductionFurnaceBlockEntity.MELTING)
            Fx.part(pose, buffers, state, "induction_furnace_molde", Fx.FULL, overlay, 0xFFFFFF, .85f + .15f * Mth.sin(clock * .2f), RenderType.cutout());
        pose.translate(-1, 0, 0);
        pose.translate(PIVOT_X, PIVOT_Y, 0);
        pose.mulPose(Axis.ZP.rotationDegrees(angle));
        pose.translate(-PIVOT_X, -PIVOT_Y, 0);
        Fx.part(pose, buffers, state, "induction_furnace_right_agulha", light, overlay);
        pose.popPose();
    }

    /**
     * Cadinho quente (bloco LEFT, centro 8,8, boca em y 15.4): halo laranja que cresce com a temperatura e, acima de
     * ~800 C, "ar tremendo" = fitas quase transparentes ondulando para cima (sem shader).
     */
    private static void heat(float t, float time, PoseStack pose, MultiBufferSource buffers, boolean near) {
        if (t < 0.12f) return;
        float k = Mth.clamp((t - 0.12f) / 0.6f, 0f, 1f);
        int col = com.modtek.core.client.Fx.mix(0xFF5A10, 0xFFD27A, k);
        com.modtek.core.client.Fx.glow(pose, buffers, 0.5f, 15.9f / 16f, 0.5f, 0.35f + 0.35f * k, col, 0.25f + 0.4f * k);
        if (t < 0.4f || !near) return;                                          // ar tremendo: so de perto (FPS)
        float a = Mth.clamp((t - 0.4f) / 0.3f, 0f, 1f) * 0.07f;
        var vc = buffers.getBuffer(RenderType.lightning());
        var m = pose.last().pose();
        for (int s = 0; s < 3; s++) {                                         // 3 fitas cruzadas, cada uma em 8 gomos
            float ang = s * 1.047f + time * 0.01f, cx = Mth.cos(ang) * 0.18f, cz = Mth.sin(ang) * 0.18f;
            for (int g = 0; g < 8; g++) {
                float y0 = 1f + g * 0.14f, y1 = y0 + 0.14f;
                float w0 = 0.03f * Mth.sin(time * 0.35f + y0 * 9f + s), w1 = 0.03f * Mth.sin(time * 0.35f + y1 * 9f + s);
                float fade = 1f - g / 8f;
                com.modtek.core.client.Fx.quad(vc, m, 0.5f - cx + w0, y0, 0.5f - cz, 0.5f + cx + w0, y0, 0.5f + cz,
                        0.5f + cx + w1, y1, 0.5f + cz, 0.5f - cx + w1, y1, 0.5f - cz, 0xFFE0B0, a * fade);
            }
        }
    }
}
