package com.modtek.surgery.client;

import com.modtek.robotics.client.BodyDraw;
import com.modtek.surgery.HumanBodyEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/** O corpo sem a mente: os joelhos cedem, ele tomba de costas e fica deitado. */
@OnlyIn(Dist.CLIENT)
public class HumanBodyRenderer extends EntityRenderer<HumanBodyEntity> {
    public HumanBodyRenderer(EntityRendererProvider.Context c) {
        super(c);
        shadowRadius = .5f;
    }

    @Override
    public ResourceLocation getTextureLocation(HumanBodyEntity e) { return DefaultPlayerSkin.getDefaultSkin(e.owner()); }

    @Override
    public void render(HumanBodyEntity e, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int light) {
        float t = e.falling() ? Mth.clamp((e.tickCount + pt - 3) / 11f, 0, 1) : 1;
        float bounce = t < 1 || !e.falling() ? 0 : Mth.sin(Mth.clamp((e.tickCount + pt - 14) / 6f, 0, 1) * Mth.PI) * 5;
        float down = t * t * 90 - bounce;
        ps.pushPose();
        ps.mulPose(Axis.YP.rotationDegrees(180f - e.getYRot()));
        ps.translate(0, 2.2f / 16 * down / 90, -.9f * t * t);                                    // apoiado nas costas, com o meio do corpo no meio da caixa
        ps.scale(.9375f, .9375f, .9375f);
        ps.mulPose(Axis.XP.rotationDegrees(down));
        BodyDraw.owner(ps, buf, e.owner(), new BodyDraw.Pose(0, 4 + 14 * t, 14 * t, 0, 0, false, false), light);
        ps.popPose();
        super.render(e, yaw, pt, ps, buf, light);
    }
}
