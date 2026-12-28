package com.modtek.powers.photonic.client;

import com.modtek.ModTek;
import com.modtek.core.client.Fx;
import com.modtek.core.client.PartialModels;
import com.modtek.powers.photonic.PhotonPrismBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/** Cristal do Prisma Giratorio: gira em Y, refrata feixe vertical, aneis espectrais e particulas em orbita. */
@OnlyIn(Dist.CLIENT)
public class PhotonPrismRenderer implements BlockEntityRenderer<PhotonPrismBlockEntity> {
    public static final ResourceLocation CRYSTAL = new ResourceLocation(ModTek.MOD_ID, "block/photon_prism_crystal");
    private static final int[] SPECTRUM = {0x48E8FF, 0xFF72C6, 0xFFE36E};

    public PhotonPrismRenderer(BlockEntityRendererProvider.Context ctx) {
    }

    @Override
    public void render(PhotonPrismBlockEntity be, float pt, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        float a = be.angle(pt);
        float bob = 0.025f * Mth.sin((float) Math.toRadians(a * 2.0));
        int hue = java.awt.Color.HSBtoRGB((a % 360f) / 360f, 0.55f, 1f) & 0xFFFFFF;
        int hue2 = java.awt.Color.HSBtoRGB(((a + 140f) % 360f) / 360f, 0.55f, 1f) & 0xFFFFFF;

        // Feixe vertical de refracao atravessando o cristal
        float pulse = 0.22f + 0.10f * Mth.sin((float) Math.toRadians(a * 3.0));
        Fx.beam(pose, buffers, 0.5f, 0.12f, 1.02f, 0.5f, 0.055f, hue, pulse);

        // Cristal giratorio central
        pose.pushPose();
        pose.translate(0.5, bob, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(a));
        pose.translate(-0.5, 0, -0.5);
        PartialModels.draw(pose, buffers.getBuffer(RenderType.cutout()), be.getBlockState(), CRYSTAL, LightTexture.FULL_BRIGHT, overlay);
        pose.popPose();

        // 3 aneis espectrais inclinados contra-rotativos (efeito dispersao de prisma)
        for (int i = 0; i < 3; i++) {
            pose.pushPose();
            pose.translate(0.5, 0.54 + bob, 0.5);
            pose.mulPose(Axis.YP.rotationDegrees(a * (i % 2 == 0 ? 1.1f : -0.85f) + i * 60f));
            pose.mulPose(Axis.XP.rotationDegrees(22f + i * 18f));
            pose.mulPose(Axis.ZP.rotationDegrees(i == 1 ? -16f : 12f));
            Fx.ring(pose, buffers, 0f, 0f, 0f, 0.30f + i * 0.055f, 0.018f, SPECTRUM[i], 0.34f);
            pose.popPose();
        }

        // Duas faiscas cromáticas em orbita oposta
        for (int k = 0; k < 2; k++) {
            float rad = (float) Math.toRadians(a * 1.8f + k * 180f);
            float ox = 0.5f + Mth.cos(rad) * 0.34f;
            float oz = 0.5f + Mth.sin(rad) * 0.34f;
            float oy = 0.55f + bob + Mth.sin(rad * 2.0f) * 0.11f;
            Fx.glow(pose, buffers, ox, oy, oz, 0.14f, k == 0 ? hue : hue2, 0.55f);
        }

        Fx.glow(pose, buffers, 0.5f, 0.55f + bob, 0.5f, 0.45f, hue, 0.42f);
    }
}
