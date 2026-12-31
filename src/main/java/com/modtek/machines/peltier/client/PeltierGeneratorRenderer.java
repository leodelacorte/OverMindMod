package com.modtek.machines.peltier.client;

import java.util.List;

import com.modtek.core.client.Fx;
import com.modtek.core.client.PartialModels;
import com.modtek.core.client.StatusLed;
import com.modtek.machines.peltier.PeltierGeneratorBlock;
import com.modtek.machines.peltier.PeltierGeneratorBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/** Celula Peltier (peltier() de tools/fabrica/lote3_tek.py): a ventoinha de tras gira com a saida de FE e a placa do meio acende. */
@OnlyIn(Dist.CLIENT)
public class PeltierGeneratorRenderer implements BlockEntityRenderer<PeltierGeneratorBlockEntity> {
    public static final List<String> PARTS = List.of("peltier_generator_fan", "peltier_generator_luz_on", "peltier_generator_luz_erro",
            "peltier_generator_fan_on", "peltier_generator_fan_erro");

    public PeltierGeneratorRenderer(BlockEntityRendererProvider.Context ctx) {}

    @Override
    public void render(PeltierGeneratorBlockEntity be, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        Fx.connectors(be, pose, buffers, light, overlay);   // flange onde ha cabo/tubo encostado
        BlockState state = be.getBlockState();
        if (!(state.getBlock() instanceof PeltierGeneratorBlock)) return;
        float time = be.getLevel().getGameTime() + partialTick;
        StatusLed.State st = StatusLed.State.of(be.shownOutput() > .05f, false);
        pose.pushPose();
        PartialModels.faceLikeBlockstate(pose, state.getValue(PeltierGeneratorBlock.FACING));
        StatusLed.shine(pose, buffers, state, st, time, overlay, "peltier_generator_luz");
        Fx.spin(pose, Axis.ZP, be.fanAngle(partialTick), 8, 8, 0);
        Fx.part(pose, buffers, state, "peltier_generator_fan", light, overlay);
        StatusLed.shine(pose, buffers, state, st, time, overlay, "peltier_generator_fan");
        pose.popPose();
    }
}
