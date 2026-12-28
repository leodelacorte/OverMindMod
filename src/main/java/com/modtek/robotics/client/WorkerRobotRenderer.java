package com.modtek.robotics.client;

import com.modtek.ModTek;
import com.modtek.core.client.Fx;
import com.modtek.robotics.WorkerRobotEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.List;

/** Robo Trabalhador: anda balancando, carrega o item nos bracos, pisca, e abaixa a cabeca de olhos fechados quando a IA cai. */
@OnlyIn(Dist.CLIENT)
public class WorkerRobotRenderer extends EntityRenderer<WorkerRobotEntity> {
    public static final List<String> PARTS = List.of("worker_robot_corpo", "worker_robot_cabeca", "worker_robot_perna", "worker_robot_braco",
            "worker_robot_olhos", "worker_robot_olhos_fechados", "worker_robot_luz");
    private static final ResourceLocation TEX = ModTek.id("textures/block/worker_robot.png");
    private static final float SCALE = .92f;

    public WorkerRobotRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        shadowRadius = .36f;
    }

    @Override
    public ResourceLocation getTextureLocation(WorkerRobotEntity e) { return TEX; }

    @Override
    public void render(WorkerRobotEntity e, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int light) {
        BlockState st = Blocks.IRON_BLOCK.defaultBlockState();
        int ov = LivingEntityRenderer.getOverlayCoords(e, 0), glow = LightTexture.FULL_BRIGHT;
        float time = e.tickCount + pt, limb = Math.min(1, e.walkAnimation.speed(pt)), walk = e.walkAnimation.position(pt) * 1.1f;
        float swing = Mth.sin(walk) * 38 * limb, body = Mth.rotLerp(pt, e.yBodyRotO, e.yBodyRot);
        boolean asleep = e.asleep(), carry = !e.carried().isEmpty();
        boolean blink = asleep || (e.tickCount + e.getId() * 13) % 90 < 4;
        int eyes = e.status() == WorkerRobotEntity.Status.LOST || e.status() == WorkerRobotEntity.Status.FULL ? 0xFFB020 : e.eyes();

        ps.pushPose();
        ps.mulPose(Axis.YP.rotationDegrees(180 - body));
        if (e.deathTime > 0) ps.mulPose(Axis.ZP.rotationDegrees(Math.min(90, (e.deathTime + pt) * 6)));
        ps.scale(SCALE, SCALE, SCALE);
        ps.translate(-.5, 0, -.5);
        for (int k = 0; k < 2; k++) {
            ps.pushPose();
            ps.translate(k * 5 / 16f, 0, 0);
            Fx.spin(ps, Axis.XP, k == 0 ? swing : -swing, 0, 4, 8);
            Fx.part(ps, buf, st, "worker_robot_perna", light, ov);
            ps.popPose();
        }
        ps.translate(0, asleep ? -.03 : Math.abs(Mth.cos(walk)) * .05 * limb + Mth.sin(time * .1f) * .006, 0);
        Fx.spin(ps, Axis.ZP, Mth.sin(walk) * 3 * limb, 8, 4, 8);
        Fx.part(ps, buf, st, "worker_robot_corpo", light, ov);
        Fx.part(ps, buf, st, "worker_robot_luz", glow, ov, asleep ? 0x4A5564 : eyes, asleep ? 1 : .8f + .2f * Mth.sin(time * .15f), RenderType.cutout());
        for (int k = 0; k < 2; k++) {
            ps.pushPose();
            ps.translate(k * 11.8f / 16f, 0, 0);
            Fx.spin(ps, Axis.XP, carry ? 78 + Mth.sin(walk) * 2 * limb : k == 0 ? -swing * .7f : swing * .7f, 0, 10, 8);
            Fx.part(ps, buf, st, "worker_robot_braco", light, ov);
            ps.popPose();
        }
        ps.pushPose();
        float look = Mth.clamp(Mth.wrapDegrees(Mth.rotLerp(pt, e.yHeadRotO, e.yHeadRot) - body), -50, 50);
        Fx.spin(ps, Axis.YP, -look, 8, 0, 8);
        Fx.spin(ps, Axis.XP, asleep ? -16 : Mth.sin(time * .07f) * 1.5f, 0, 11.5f, 8);
        Fx.part(ps, buf, st, "worker_robot_cabeca", light, ov);
        Fx.part(ps, buf, st, blink ? "worker_robot_olhos_fechados" : "worker_robot_olhos", glow, ov, asleep ? 0x4A5564 : eyes, 1f, RenderType.cutout());
        ps.popPose();
        if (carry) {
            ps.translate(.5, 10.4 / 16, 1.6 / 16);
            ps.scale(.62f, .62f, .62f);
            Minecraft.getInstance().getItemRenderer().renderStatic(e.carried(), ItemDisplayContext.FIXED, light, ov, ps, buf, e.level(), e.getId());
        }
        ps.popPose();
        super.render(e, yaw, pt, ps, buf, light);
    }

    /** Olhando para ele: o nome e, embaixo, o que esta fazendo. */
    @Override
    protected boolean shouldShowName(WorkerRobotEntity e) {
        return entityRenderDispatcher.crosshairPickEntity == e && Minecraft.renderNames();
    }

    @Override
    protected void renderNameTag(WorkerRobotEntity e, Component name, PoseStack ps, MultiBufferSource buf, int light) {
        super.renderNameTag(e, e.statusLine(), ps, buf, light);
        ps.pushPose();
        ps.translate(0, .26, 0);
        super.renderNameTag(e, name, ps, buf, light);
        ps.popPose();
    }
}
