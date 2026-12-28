package com.modtek.powers.echo.client;

import com.modtek.powers.echo.EchoCoilBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/** O Eco: figura humana translucida violeta seguindo a gravacao, com pernas e bracos balancando ao andar. */
@OnlyIn(Dist.CLIENT)
public class EchoCoilRenderer implements BlockEntityRenderer<EchoCoilBlockEntity> {
    private final PlayerModel<LivingEntity> model;

    public EchoCoilRenderer(BlockEntityRendererProvider.Context ctx) {
        model = new PlayerModel<>(ctx.bakeLayer(ModelLayers.PLAYER), false);
    }

    @Override
    public void render(EchoCoilBlockEntity be, float pt, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        float[] e = be.echoPose(pt);
        com.modtek.core.client.MovingRenderers.hum(be, "echo_coil.loop", e == null ? 0f : 1f, 0.28f);
        if (e == null) return;
        pose.pushPose();
        pose.translate(e[0] - be.getBlockPos().getX(), e[1] - be.getBlockPos().getY(), e[2] - be.getBlockPos().getZ());
        if (be.getLevel() != null) {                                          // ondas saindo dos pes + varredura holografica + helice temporal
            float gt = be.getLevel().getGameTime() + pt;
            float t = gt / 30f;
            for (int k = 0; k < 2; k++) {
                float age = (t + k * 0.5f) % 1f;
                com.modtek.core.client.Fx.ring(pose, buffers, 0, 0.03f, 0, 0.2f + 0.9f * age, 0.05f, 0xB880FF, 0.45f * (1f - age));
            }
            // Anel de varredura de fase subindo e descendo pela silhueta do Eco
            float scanY = 0.2f + 1.5f * (0.5f + 0.5f * Mth.sin(gt * 0.08f));
            com.modtek.core.client.Fx.ring(pose, buffers, 0, scanY, 0, 0.42f, 0.025f, 0xD8B4FF, 0.34f);
            // 4 particulas em dupla-helice orbitando o tronco
            for (int k = 0; k < 4; k++) {
                float phase = gt * 0.14f + k * (Mth.TWO_PI / 4f);
                float ox = Mth.cos(phase) * 0.44f;
                float oz = Mth.sin(phase) * 0.44f;
                float oy = 0.35f + ((gt * 0.04f + k * 0.25f) % 1f) * 1.3f;
                com.modtek.core.client.Fx.glow(pose, buffers, ox, oy, oz, 0.11f, k % 2 == 0 ? 0xC898FF : 0x8CE8FF, 0.48f);
            }
            // Halo de cabeca sincronizado com o scan
            com.modtek.core.client.Fx.glow(pose, buffers, 0, scanY, 0, 0.32f, 0xC49BFF, 0.22f);
            com.modtek.core.client.Fx.glow(pose, buffers, 0, 1.0f, 0, 0.9f, 0x9F70FF, 0.20f);
        }
        pose.mulPose(Axis.YP.rotationDegrees(180f - e[3]));
        pose.scale(-0.9375f, -0.9375f, 0.9375f);
        pose.translate(0, -1.501, 0);
        float swing = Mth.sin(e[4] * 1.2f) * 0.7f;
        model.rightLeg.xRot = swing;
        model.leftLeg.xRot = -swing;
        model.rightArm.xRot = -swing * .8f;
        model.leftArm.xRot = swing * .8f;
        model.renderToBuffer(pose, buffers.getBuffer(RenderType.entityTranslucent(DefaultPlayerSkin.getDefaultSkin())),
                LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0.72f, 0.55f, 1f, 0.45f);
        pose.popPose();
    }

    @Override
    public boolean shouldRenderOffScreen(EchoCoilBlockEntity be) {
        return true;
    }

    @Override
    public int getViewDistance() {
        return 64;
    }
}
