package com.modtek.colony.client;

import java.util.List;

import com.modtek.ModTek;
import com.modtek.colony.AntEntity;
import com.modtek.colony.AntRole;
import com.modtek.core.client.Fx;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Formiga de seis pernas; a carga vai nas costas. */
public class AntRenderer extends EntityRenderer<AntEntity> {
    public static final List<String> PARTS = List.of("ant_carrier_body", "ant_assembler_body", "ant_leg");

    public AntRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        shadowRadius = .28f;
    }

    @Override
    public ResourceLocation getTextureLocation(AntEntity e) { return ModTek.id("textures/block/bz_aco.png"); }

    @Override
    public void render(AntEntity e, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int light) {
        BlockState st = Blocks.IRON_BLOCK.defaultBlockState();
        int ov = OverlayTexture.NO_OVERLAY;
        float walk = e.walkAnimation.position(pt) * 1.6f, limb = Math.min(1, e.walkAnimation.speed(pt));
        ps.pushPose();
        ps.mulPose(Axis.YP.rotationDegrees(180 - Mth.rotLerp(pt, e.yBodyRotO, e.yBodyRot)));
        ps.translate(-.5, 0, -.5);
        for (int i = 0; i < 6; i++) {
            boolean left = i < 3;
            int row = i % 3;
            ps.pushPose();
            ps.translate(.5, 5 / 16f, (5 + row * 3) / 16f);
            ps.mulPose(Axis.YP.rotationDegrees(Mth.sin(walk + (i % 2) * Mth.PI) * 28 * limb + (row - 1) * (left ? -20 : 20)));
            if (!left) ps.mulPose(Axis.YP.rotationDegrees(180));
            ps.translate(-.5, -5 / 16f, -.5);
            Fx.part(ps, buf, st, "ant_leg", light, ov);
            ps.popPose();
        }
        ps.translate(0, Math.abs(Mth.sin(walk)) * .025 * limb, 0);
        Fx.part(ps, buf, st, e.role() == AntRole.CARRIER ? "ant_carrier_body" : "ant_assembler_body", light, ov);
        if (!e.carried().isEmpty()) {
            ps.translate(.5, 11.5 / 16f, 11 / 16f);
            ps.scale(.5f, .5f, .5f);
            Minecraft.getInstance().getItemRenderer().renderStatic(e.carried(), ItemDisplayContext.FIXED, light, ov, ps, buf, e.level(), e.getId());
        }
        ps.popPose();
        super.render(e, yaw, pt, ps, buf, light);
    }
}
