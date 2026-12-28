package com.modtek.surgery.client;

import com.modtek.ModTek;
import com.modtek.core.client.MultiblockHologramHelper;
import com.modtek.core.client.ShellRender;
import com.modtek.surgery.SurgicalChamberBlock;
import com.modtek.surgery.SurgicalChamberBlockEntity;
import com.modtek.surgery.SurgicalStructure;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/**
 * Camara Cirurgica: sem formar = holograma de montagem; formada = carcaca (tools/cirurgia/gerar_camara_cirurgica.py)
 * com luzes que acendem na cirurgia e os 2 Bracos de Precisao girando do recolhido ate a cabeca do paciente,
 * com micro-tremor de precisao durante a operacao.
 */
@OnlyIn(Dist.CLIENT)
public class SurgicalChamberRenderer implements BlockEntityRenderer<SurgicalChamberBlockEntity> {
    public static final ResourceLocation SHELL = new ResourceLocation(ModTek.MOD_ID, "block/surgical_chamber_shell");
    public static final ResourceLocation ARM_L = ShellRender.part(SHELL, "_arm_l"), ARM_R = ShellRender.part(SHELL, "_arm_r");
    private static final float PIVOT_X = 19 / 16f, PIVOT_Y = 44 / 16f, REST = 55f;

    public SurgicalChamberRenderer(BlockEntityRendererProvider.Context ctx) {
    }

    @Override
    public void render(SurgicalChamberBlockEntity be, float pt, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        inside(be, pt, pose, buffers, light, overlay);
        com.modtek.core.client.ShellRender.glass(be, buffers);
    }

    private void inside(SurgicalChamberBlockEntity be, float pt, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        com.modtek.core.client.ShellRender.begin(be, pose);                    // origem: para a animacao de desmontar
        if (be.getLevel() == null) return;
        Direction facing = be.getBlockState().getValue(SurgicalChamberBlock.FACING);
        if (!be.isFormed()) {
            ShellRender.unformed(be, pose, buffers);
            BlockPos origin = be.getBlockPos();
            SurgicalStructure.forEach(origin, facing, (p, want) ->
                    MultiblockHologramHelper.drawGhostSlot(be.getLevel(), origin, p, want,
                            SurgicalStructure.matches(be.getLevel().getBlockState(p), want), pose, buffers));
            return;
        }
        BlockPos rel = be.patientCell().below().subtract(be.getBlockPos());
        float yRot = switch (facing) {
            case SOUTH -> 180f;
            case WEST -> 90f;
            case EAST -> -90f;
            default -> 0f;
        };
        int inner = LevelRenderer.getLightColor(be.getLevel(), be.patientCell());
        pose.pushPose();
        pose.translate(rel.getX() + 0.5, rel.getY(), rel.getZ() + 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(yRot));
        float active = be.clientStage() == SurgicalChamberBlockEntity.IDLE ? 0.15f : 1f;
        ShellRender.draw(be, pose, buffers, SHELL, inner, overlay, active, pt, null);
        float flash = be.installFlash(pt);                                    // chip instalado: clarao ciano no paciente
        if (flash > 0.01f) com.modtek.core.client.Fx.glow(pose, buffers, 0, 2f, 0, 1.3f + 0.6f * (1f - flash), 0x9FF4FF, 0.9f * flash);
        float out = be.armOut(pt);
        float time = be.getLevel().getGameTime() + pt;
        float jitter = be.clientStage() == SurgicalChamberBlockEntity.OPERATE && !be.clientPaused() ? Mth.sin(time * 0.9f) * 2.5f : 0f;
        arm(pose, buffers, be, ARM_L, 1, -REST * (1 - out) + jitter, inner, overlay);
        arm(pose, buffers, be, ARM_R, -1, REST * (1 - out) - jitter, inner, overlay);
        pose.popPose();
    }

    private static void arm(PoseStack pose, MultiBufferSource buffers, SurgicalChamberBlockEntity be, ResourceLocation id,
                            int sgn, float deg, int light, int overlay) {
        pose.pushPose();
        pose.translate(sgn * PIVOT_X, PIVOT_Y, 0);
        pose.mulPose(Axis.ZP.rotationDegrees(deg));
        pose.translate(-sgn * PIVOT_X, -PIVOT_Y, 0);
        ShellRender.model(pose, buffers.getBuffer(RenderType.cutout()), be.getBlockState(), id, light, overlay, 1f, RenderType.cutout());
        pose.popPose();
    }

    @Override
    public boolean shouldRenderOffScreen(SurgicalChamberBlockEntity be) {
        return true;
    }
}
