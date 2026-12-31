package com.modtek.machines.wind.client;

import java.util.List;

import com.modtek.core.client.Fx;
import com.modtek.core.client.PartialModels;
import com.modtek.core.client.StatusLed;
import com.modtek.machines.wind.WindTurbineBlock;
import com.modtek.machines.wind.WindTurbineBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/**
 * Turbina Eolica (turbina() de tools/fabrica/lote3_tek.py), desenhada pelo mestre BOTTOM: o rotor (bloco do meio) e o
 * anemometro (bloco de cima) giram em volta do mastro. Vermelha = sobregiro, o rotor treme no mancal.
 */
@OnlyIn(Dist.CLIENT)
public class WindTurbineRenderer implements BlockEntityRenderer<WindTurbineBlockEntity> {
    public static final List<String> PARTS = List.of("wind_turbine_middle_rotor", "wind_turbine_top_anemo", "wind_turbine_luz_on",
            "wind_turbine_luz_erro", "wind_turbine_middle_rotor_on", "wind_turbine_middle_rotor_erro");

    public WindTurbineRenderer(BlockEntityRendererProvider.Context ctx) {}

    @Override
    public void render(WindTurbineBlockEntity be, float pt, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        Fx.connectors(be, pose, buffers, light, overlay);   // flange onde ha cabo/tubo encostado
        BlockState state = be.getBlockState();
        if (!(state.getBlock() instanceof WindTurbineBlock)) return;
        float time = be.getLevel().getGameTime() + pt;
        StatusLed.State st = be.vibrating() ? StatusLed.State.PROBLEM : StatusLed.State.of(be.rotorSpeedNow() > 1f, false);
        pose.pushPose();
        PartialModels.faceLikeBlockstate(pose, state.getValue(WindTurbineBlock.FACING));
        StatusLed.shine(pose, buffers, state, st, time, overlay, "wind_turbine_luz");

        pose.pushPose();
        pose.translate(0, 1, 0);
        float sway = be.windNow() * (.5f + .3f * Mth.sin(time * .013f));                 // as rajadas inclinam o rotor de leve
        Fx.spin(pose, Axis.XP, sway * Mth.sin(time * .07f), 8, 14, 8);
        Fx.spin(pose, Axis.ZP, sway * .6f * Mth.sin(time * .053f + 1.3f), 8, 14, 8);
        if (be.vibrating()) pose.translate((Math.random() - .5) * .03, 0, (Math.random() - .5) * .03);
        Fx.spin(pose, Axis.YP, be.rotorAngle(pt), 8, 0, 8);
        Fx.part(pose, buffers, state, "wind_turbine_middle_rotor", light, overlay);
        StatusLed.shine(pose, buffers, state, st, time, overlay, "wind_turbine_middle_rotor");
        pose.popPose();

        pose.translate(0, 2, 0);
        Fx.spin(pose, Axis.YP, be.anemoAngle(pt), 8, 0, 8);
        Fx.part(pose, buffers, state, "wind_turbine_top_anemo", light, overlay);
        pose.popPose();
    }
}
