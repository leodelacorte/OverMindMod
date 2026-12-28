package com.modtek.machines.wind.client;

import com.modtek.ModTek;
import com.modtek.core.client.PartialModels;
import com.modtek.machines.wind.WindTurbineBlock;
import com.modtek.machines.wind.WindTurbineBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.util.Mth;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/**
 * Pecas animadas da Turbina Eolica (modelos parciais de tools/turbina/gerar_turbina.py), desenhadas pelo mestre
 * BOTTOM: rotor (bloco MIDDLE, y + 1) e anemometro (bloco TOP, y + 2) giram em Y em torno do mastro; ponteiros dos
 * 2 relogios giram em Z (-120 a +120 graus); a alavanca de freio gira em X.
 */
@OnlyIn(Dist.CLIENT)
public class WindTurbineRenderer implements BlockEntityRenderer<WindTurbineBlockEntity> {
    public static final ResourceLocation ROTOR = id("middle_rotor"), ANEMO = id("top_anemo");
    public static final ResourceLocation NEEDLE_WIND = id("bottom_needle_wind"), NEEDLE_LOAD = id("bottom_needle_load");
    public static final ResourceLocation LEVER = id("bottom_lever");
    /** Pecas curvas fixas (malhas OBJ): mancal octogonal (BOTTOM) e cubo do topo (TOP). */
    public static final ResourceLocation BEARING = id("bottom_mancal"), HUB = id("top_cubo");

    // pivos em coordenadas locais (x = 16 - bx), iguais a DIALS/LEVER do gerador
    private static final float[][] DIALS = {{(16 - 4.25f) / 16f, 10.75f / 16f}, {(16 - 6.75f) / 16f, 10.75f / 16f}};
    private static final float LEVER_Y = 8f / 16f, LEVER_Z = 0.25f / 16f;

    private static ResourceLocation id(String part) {
        return new ResourceLocation(ModTek.MOD_ID, "block/wind_turbine_" + part);
    }

    public WindTurbineRenderer(BlockEntityRendererProvider.Context ctx) {
    }

    @Override
    public void render(WindTurbineBlockEntity be, float pt, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        com.modtek.core.client.Fx.connectors(be, pose, buffers, light, overlay);   // flange onde ha cabo/tubo encostado
        BlockState state = be.getBlockState();
        if (!(state.getBlock() instanceof WindTurbineBlock)) {
            return;
        }
        VertexConsumer buffer = buffers.getBuffer(RenderType.cutout());
        pose.pushPose();
        PartialModels.faceLikeBlockstate(pose, state.getValue(WindTurbineBlock.FACING));

        PartialModels.draw(pose, buffer, state, BEARING, light, overlay);
        // balanco no vento (lista nova, area 3): rotor, cubo e anemometro inclinam de leve sobre o mancal, com rajadas
        float t = be.getLevel().getGameTime() + pt, w = be.windNow();
        float sway = w * (1.2f + 0.8f * Mth.sin(t * 0.013f)) ;
        pose.pushPose();
        pose.translate(0.5, 1, 0.5);
        pose.mulPose(Axis.XP.rotationDegrees(sway * Mth.sin(t * 0.07f)));
        pose.mulPose(Axis.ZP.rotationDegrees(sway * 0.6f * Mth.sin(t * 0.053f + 1.3f)));
        pose.translate(-0.5, -1, -0.5);
        pose.pushPose();
        pose.translate(0, 2, 0);
        PartialModels.draw(pose, buffer, state, HUB, light, overlay);
        pose.popPose();
        if (be.vibrating()) {                                  // sobregiro: o rotor treme no mancal
            pose.pushPose();
            pose.translate((Math.random() - 0.5) * 0.03, 0, (Math.random() - 0.5) * 0.03);
            spinY(pose, buffer, state, ROTOR, 1, be.rotorAngle(pt), light, overlay);
            pose.popPose();
        } else {
            spinY(pose, buffer, state, ROTOR, 1, be.rotorAngle(pt), light, overlay);
        }
        spinY(pose, buffer, state, ANEMO, 2, be.anemoAngle(pt), light, overlay);
        pose.popPose();                                                         // fim do balanco

        float[] dials = {be.windDial(pt), be.loadDial(pt)};
        ResourceLocation[] needles = {NEEDLE_WIND, NEEDLE_LOAD};
        for (int i = 0; i < 2; i++) {
            pose.pushPose();
            pose.translate(DIALS[i][0], DIALS[i][1], 0);
            pose.mulPose(Axis.ZP.rotationDegrees(-120f + 240f * dials[i])); // positivo = horario para quem olha
            pose.translate(-DIALS[i][0], -DIALS[i][1], 0);
            PartialModels.draw(pose, buffer, state, needles[i], light, overlay);
            pose.popPose();
        }

        pose.pushPose();
        pose.translate(0, LEVER_Y, LEVER_Z);
        pose.mulPose(Axis.XP.rotationDegrees(-60f * be.lever(pt))); // puxada: o punho vem para frente e desce
        pose.translate(0, -LEVER_Y, -LEVER_Z);
        PartialModels.draw(pose, buffer, state, LEVER, light, overlay);
        pose.popPose();
        com.modtek.core.client.StatusLed.draw(pose, buffers, be.getBlockPos(), be.rotorSpeedNow() > 1f ? com.modtek.core.client.StatusLed.State.WORKING : com.modtek.core.client.StatusLed.State.IDLE,
                be.getLevel().getGameTime() + pt, 1f);   // por ultimo: troca o tipo de desenho

        pose.popPose();
    }

    private static void spinY(PoseStack pose, VertexConsumer buffer, BlockState state, ResourceLocation model, int up,
                              float angle, int light, int overlay) {
        pose.pushPose();
        pose.translate(0.5, up, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(angle));
        pose.translate(-0.5, 0, -0.5);
        PartialModels.draw(pose, buffer, state, model, light, overlay);
        pose.popPose();
    }
}
