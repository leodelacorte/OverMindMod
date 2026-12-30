package com.modtek.colony.client;

import java.util.List;

import com.modtek.ModTek;
import com.modtek.colony.AntEntity;
import com.modtek.colony.AntRole;
import com.modtek.core.client.Fx;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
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
    public static final List<String> PARTS = List.of("ant_carrier_body", "ant_assembler_body", "ant_soldier_body", "ant_leg_up", "ant_leg_low", "ant_eyes", "ant_antenna", "ant_queen", "ant_egg");
    private static final int[] EYES = {0x5CF2FF, 0xFFD040, 0xFF4040, 0xFF30C0, 0x50FF60};

    public AntRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        shadowRadius = .28f;
    }

    @Override
    public ResourceLocation getTextureLocation(AntEntity e) { return ModTek.id("textures/block/bz_aco.png"); }

    @Override
    public void render(AntEntity e, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int light) {
        BlockState st = Blocks.IRON_BLOCK.defaultBlockState();
        int ov = OverlayTexture.NO_OVERLAY, color = e.spec().material().color;
        float walk = e.walkAnimation.position(pt) * 1.6f, limb = Math.min(1, e.walkAnimation.speed(pt)), time = e.tickCount + pt, size = e.size();
        ps.pushPose();
        ps.scale(size, size, size);
        ps.mulPose(Axis.YP.rotationDegrees(180 - Mth.rotLerp(pt, e.yBodyRotO, e.yBodyRot)));
        ps.translate(-.5, 0, -.5);
        for (int i = 0; i < 6; i++) {
            boolean left = i < 3;
            int row = i % 3;
            float phase = walk + ((row + (left ? 0 : 1)) % 2) * Mth.PI;                 // andar de inseto: tres apoiam, tres avancam
            ps.pushPose();
            ps.translate(.5, 5 / 16f, (5.5 + row * 2.2) / 16f);
            if (!left) ps.mulPose(Axis.YP.rotationDegrees(180));
            ps.mulPose(Axis.YP.rotationDegrees((Mth.sin(phase) * 26 * limb + (row - 1) * 32) * (left ? 1 : -1)));
            float lift = Math.max(0, Mth.cos(phase)) * 22 * limb;
            ps.mulPose(Axis.ZP.rotationDegrees(-lift));
            ps.translate(-.5, -5 / 16f, -.5);
            Fx.part(ps, buf, st, "ant_leg_up", light, ov, color, 1f, RenderType.cutout());
            ps.translate(3.5 / 16f, 7.5 / 16f, .5);                                     // o joelho
            ps.mulPose(Axis.ZP.rotationDegrees(lift * 1.4f));
            ps.translate(-3.5 / 16f, -7.5 / 16f, -.5);
            Fx.part(ps, buf, st, "ant_leg_low", light, ov, color, 1f, RenderType.cutout());
            ps.popPose();
        }
        boolean working = e.state() == AntEntity.BUSY && limb < .1f && e.role() == AntRole.ASSEMBLER;
        ps.translate(0, Math.abs(Mth.sin(walk)) * .025 * limb + (working ? Math.abs(Mth.sin(time * .5f)) * .04 : Mth.sin(time * .08f) * .006), 0);
        ps.pushPose();
        if (working) {                                                                  // abaixa a frente para martelar
            ps.translate(.5, .35, .7);
            ps.mulPose(Axis.XP.rotationDegrees(-6 - 8 * Math.abs(Mth.sin(time * .5f))));
            ps.translate(-.5, -.35, -.7);
        }
        float bite = e.getAttackAnim(pt);
        if (bite > 0) ps.translate(0, 0, -.22 * Mth.sin(bite * Mth.PI));                  // o bote
        Fx.part(ps, buf, st, "ant_" + e.role().name().toLowerCase(java.util.Locale.ROOT) + "_body", light, ov, color, 1f, RenderType.cutout());
        Fx.part(ps, buf, st, "ant_eyes", LightTexture.FULL_BRIGHT, ov, EYES[Mth.clamp(e.state(), 0, 4)], 1f, RenderType.cutout());
        for (int side = 0; side < 2; side++) {
            ps.pushPose();
            ps.translate((side == 0 ? 6.5 : 9.5) / 16f, 9 / 16f, 2.5 / 16f);
            ps.mulPose(Axis.ZP.rotationDegrees((side == 0 ? 1 : -1) * (24 + Mth.sin(time * .13f + side * 2) * 9)));
            ps.mulPose(Axis.XP.rotationDegrees(e.greeting() ? -62 + Mth.sin(time * 1.4f + side * Mth.PI) * 16 : -18 + Mth.sin(time * .17f + side) * 8));      // tocando antenas
            ps.translate(-.5, -9 / 16f, -.5);
            Fx.part(ps, buf, st, "ant_antenna", light, ov, color, 1f, RenderType.cutout());
            ps.popPose();
        }
        ps.popPose();
        if (!e.carried().isEmpty()) {
            int team = e.team();
            ps.translate(.5, (team > 1 ? 15 : 12.5) / 16f, (team > 1 ? 8 : 12) / 16f);
            float big = team > 1 ? .9f / size : .5f;                                    // em grupo o item aparece grande, por cima delas
            ps.scale(big, big, big);
            Minecraft.getInstance().getItemRenderer().renderStatic(e.carried(), ItemDisplayContext.FIXED, light, ov, ps, buf, e.level(), e.getId());
        }
        ps.popPose();
        super.render(e, yaw, pt, ps, buf, light);
    }
}
