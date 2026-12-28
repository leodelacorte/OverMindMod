package com.modtek.robotics.client;

import com.modtek.ModTek;
import com.modtek.core.client.Fx;
import com.modtek.robotics.AiDroneEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/** Drone Construtor: casco de ceramica com 4 helices em aro; inclina ao voar, carrega o bloco e dispara o feixe. */
@OnlyIn(Dist.CLIENT)
public class AiDroneRenderer extends EntityRenderer<AiDroneEntity> {
    private static final ResourceLocation TEX = ModTek.id("textures/block/ai_drone.png");
    /** Distancia do centro ate cada helice, em pixels (gerador: braco de 6.6 a 45 graus). */
    private static final float ARM = 6.6f * 0.7071f;

    public AiDroneRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        this.shadowRadius = 0.35f;
    }

    @Override
    public ResourceLocation getTextureLocation(AiDroneEntity entity) {
        return TEX;
    }

    @Override
    public void render(AiDroneEntity e, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int light) {
        BlockState st = Blocks.IRON_BLOCK.defaultBlockState();
        int ov = OverlayTexture.NO_OVERLAY;
        float time = e.tickCount + pt, rotor = Mth.lerp(pt, e.prevRotorAngle, e.rotorAngle);
        ps.pushPose();
        ps.translate(0, 0.18 + Math.sin(time * 0.14f) * 0.035, 0);
        ps.mulPose(Axis.YP.rotationDegrees(180f - Mth.rotLerp(pt, e.prevHeading, e.heading)));
        ps.mulPose(Axis.XP.rotationDegrees(-Mth.lerp(pt, e.prevTilt, e.tilt)));       // nariz desce para ir em frente
        ps.mulPose(Axis.ZP.rotationDegrees(Mth.sin(time * 0.09f) * 2.2f));            // balanca de leve no ar
        ps.translate(-0.5, -0.25, -0.5);
        Fx.part(ps, buf, st, "ai_drone", light, ov);
        Fx.part(ps, buf, st, "ai_drone_casco", light, ov);
        for (int k = 0; k < 4; k++) {
            float sx = k < 2 ? 1 : -1, sz = k % 2 == 0 ? 1 : -1;
            ps.pushPose();
            ps.translate(sx * ARM / 16f, 0, sz * ARM / 16f);
            Fx.spin(ps, Axis.YP, sx * sz > 0 ? rotor : -rotor, 8, 0, 8);
            Fx.part(ps, buf, st, "ai_drone_helice", light, ov);
            ps.popPose();
        }
        ItemStack carry = e.carried();
        if (!carry.isEmpty()) {
            ps.translate(0.5, 0.02, 0.5);
            ps.scale(0.5f, 0.5f, 0.5f);
            Minecraft.getInstance().getItemRenderer().renderStatic(carry, ItemDisplayContext.FIXED, light, ov, ps, buf, e.level(), 0);
        }
        ps.popPose();

        BlockPos tp = e.targetPos();
        if (!e.laserOn() || tp == null) return;
        // feixe ate o bloco da obra: fita virada para a camera, com miolo claro
        Vec3 from = new Vec3(0, 0.1, 0);
        Vec3 to = Vec3.atCenterOf(tp).subtract(Mth.lerp(pt, e.xo, e.getX()), Mth.lerp(pt, e.yo, e.getY()), Mth.lerp(pt, e.zo, e.getZ()));
        Vec3 eye = entityRenderDispatcher.camera.getPosition().subtract(e.position());
        Vec3 side = to.subtract(from).cross(eye.subtract(from)).normalize();
        float pulse = 0.75f + 0.25f * Mth.sin(time * 0.8f);
        var vc = buf.getBuffer(RenderType.lightning());
        var m = ps.last().pose();
        for (int k = 0; k < 2; k++) {
            Vec3 s = side.scale(k == 0 ? 0.07 : 0.022);
            Fx.quad(vc, m, (float) (from.x - s.x), (float) (from.y - s.y), (float) (from.z - s.z), (float) (from.x + s.x), (float) (from.y + s.y), (float) (from.z + s.z),
                    (float) (to.x + s.x), (float) (to.y + s.y), (float) (to.z + s.z), (float) (to.x - s.x), (float) (to.y - s.y), (float) (to.z - s.z),
                    k == 0 ? 0x35D6F0 : 0xC8FAFF, (k == 0 ? 0.35f : 0.9f) * pulse);
        }
    }
}
