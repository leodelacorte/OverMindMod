package com.modtek.sovereign.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.modtek.sovereign.client.ElytraFlightPose;
import com.modtek.sovereign.client.FlightVisuals;
import com.modtek.sovereign.client.LiquidAssembly;
import com.modtek.sovereign.registry.ModItems;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import org.joml.Matrix4f;

/**
 * Jatos das botas e das mãos. São desenhados presos aos membros do modelo, então acompanham
 * exatamente a posição deles em qualquer pose. Os das mãos ligam flutuando e freando.
 */
public class SovereignThrusterLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    private static final int SIDES = 10;
    /** Sola da bota, em pixels abaixo da articulação do quadril. */
    private static final float SOLE = 12.1F;
    /** Palma da mão, em pixels abaixo da articulação do ombro. */
    private static final float HAND = 10.4F;

    public SovereignThrusterLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
        super(parent);
    }

    @Override
    public void render(PoseStack poseStack, MultiBufferSource buffers, int packedLight,
                       AbstractClientPlayer player, float limbSwing, float limbSwingAmount,
                       float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
        boolean airborne = player.isLocalPlayer() ? player.getAbilities().flying : !player.onGround();
        if (!airborne || player.isInvisible()
                || com.modtek.sovereign.client.MetalFlow.coverage(player, partialTick) < 0.3F
                || !com.modtek.surgery.BodyArmor.part(player, EquipmentSlot.FEET).is(ModItems.SOVEREIGN_BOOTS.get())
                || LiquidAssembly.progress(player, EquipmentSlot.FEET, partialTick) < 1.0F) {
            return;
        }
        int color = com.modtek.sovereign.energy.ForgedMetal.of(
                com.modtek.surgery.BodyArmor.part(player, EquipmentSlot.CHEST)).glow();
        float r = ((color >> 16) & 0xFF) / 255.0F;
        float g = ((color >> 8) & 0xFF) / 255.0F;
        float b = (color & 0xFF) / 255.0F;

        double dx = player.getX() - player.xo;
        double dy = player.getY() - player.yo;
        double dz = player.getZ() - player.zo;
        float speed = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
        float length = 4.5F + Math.min(17.0F, speed * 8.0F);

        VertexConsumer vc = buffers.getBuffer(RenderType.lightning());
        // No Mecha os membros sobem e são mais compridos: a sola e a palma ficam mais longe da articulação
        float mecha = com.modtek.sovereign.client.MechaClient.ease(com.modtek.sovereign.client.MechaClient.progress(player, partialTick));
        float sole = Mth.lerp(mecha, SOLE, 14.7F), big = 1.0F + 0.3F * mecha;
        ModelPart[] legs = {getParentModel().rightLeg, getParentModel().leftLeg};
        for (int i = 0; i < legs.length; i++) {
            float flicker = 1.0F + 0.09F * Mth.sin(ageInTicks * 2.3F + i * 2.0F) + 0.05F * Mth.sin(ageInTicks * 5.1F + i);
            poseStack.pushPose();
            if (mecha > 0.0F) {
                float[] lift = com.modtek.sovereign.client.armor.MechaRig.lift(i == 0 ? "armorRightLeg" : "armorLeftLeg");
                poseStack.translate(lift[0] * mecha / 16.0F, -lift[1] * mecha / 16.0F, 0.0F);
            }
            legs[i].translateAndRotate(poseStack);
            // O pé do Mecha é mais largo que o eixo da perna: a chama sai do meio dele
            poseStack.translate((i == 0 ? -0.6F : 0.6F) * mecha / 16.0F, 0.0F, 0.3F * mecha / 16.0F);
            Matrix4f pose = poseStack.last().pose();
            cone(vc, pose, sole, 1.75F * big, length * flicker, r, g, b, 0.45F);
            cone(vc, pose, sole, 1.15F * big, length * 0.72F * flicker, r * 0.4F + 0.6F, g * 0.4F + 0.6F, b * 0.4F + 0.6F, 0.7F);
            cone(vc, pose, sole, 0.6F * big, length * 0.4F * flicker, 1.0F, 1.0F, 1.0F, 0.95F);
            poseStack.popPose();
        }
        if (mecha > 0.0F) {
            // Os propulsores das costas soltam a mesma chama dos das botas, pelos bocais
            poseStack.pushPose();
            poseStack.translate(0.0F, -com.modtek.sovereign.client.armor.MechaRig.RAISE * mecha / 16.0F, 0.0F);
            getParentModel().body.translateAndRotate(poseStack);
            for (int i = 0; i < 2; i++) {
                float flicker = 1.0F + 0.09F * Mth.sin(ageInTicks * 2.3F + i * 2.0F + 1.0F) + 0.05F * Mth.sin(ageInTicks * 5.1F + i);
                poseStack.pushPose();
                poseStack.translate((i == 0 ? -2.4F : 2.4F) * mecha / 16.0F, 0.0F, 5.4F * mecha / 16.0F);
                Matrix4f pose = poseStack.last().pose();
                // O bocal fica a 12,7 pixels abaixo da base do pescoço, no tronco já encurtado
                float nozzle = 12.7F;
                float back = length * 0.85F * flicker * mecha;
                cone(vc, pose, nozzle, 1.9F, back, r, g, b, 0.45F);
                cone(vc, pose, nozzle, 1.2F, back * 0.72F, r * 0.4F + 0.6F, g * 0.4F + 0.6F, b * 0.4F + 0.6F, 0.7F);
                cone(vc, pose, nozzle, 0.65F, back * 0.4F, 1.0F, 1.0F, 1.0F, 0.95F);
                poseStack.popPose();
            }
            poseStack.popPose();
        }

        if (mecha == 0.0F && com.modtek.surgery.BodyArmor.isBody(player)) {
            // O corpo robotico abre as costas: duas chamas curtas saem dali
            poseStack.pushPose();
            getParentModel().body.translateAndRotate(poseStack);
            for (int i = 0; i < 2; i++) {
                poseStack.pushPose();
                poseStack.translate((i == 0 ? -1.5F : 1.5F) / 16.0F, 0.0F, 2.2F / 16.0F);
                poseStack.mulPose(com.mojang.math.Axis.XP.rotationDegrees(14.0F));
                Matrix4f pose = poseStack.last().pose();
                float reach = length * 0.6F * (1.0F + 0.1F * Mth.sin(ageInTicks * 2.6F + i * 2.0F));
                cone(vc, pose, 7.5F, 1.0F, reach, r, g, b, 0.45F);
                cone(vc, pose, 7.5F, 0.55F, reach * 0.6F, 1.0F, 1.0F, 1.0F, 0.85F);
                poseStack.popPose();
            }
            poseStack.popPose();
        }

        FlightVisuals.State flight = FlightVisuals.state(player);
        float brake = Mth.lerp(partialTick, flight.previousBrake, flight.brake);
        float turbo = Mth.lerp(partialTick, flight.previousTurbo, flight.turbo);
        float hands = Math.max(1.0F - ElytraFlightPose.progress(player, partialTick), brake) * (1.0F - turbo);
        if (!flight.flying || hands < 0.2F || LiquidAssembly.progress(player, EquipmentSlot.CHEST, partialTick) < 1.0F) {
            return;
        }
        ModelPart[] arms = {getParentModel().rightArm, getParentModel().leftArm};
        boolean armed = com.modtek.sovereign.artillery.ArmWeapon.equipped(player) != com.modtek.sovereign.artillery.ArmWeapon.NONE;
        for (int i = armed ? 1 : 0; i < arms.length; i++) {
            float flicker = 1.0F + 0.12F * Mth.sin(ageInTicks * 2.7F + i * 3.0F);
            float reach = (3.0F + brake * 6.0F) * hands * flicker * big;
            poseStack.pushPose();
            if (mecha > 0.0F) {
                float[] lift = com.modtek.sovereign.client.armor.MechaRig.lift(i == 0 ? "armorRightArm" : "armorLeftArm");
                poseStack.translate(lift[0] * mecha / 16.0F, -lift[1] * mecha / 16.0F, 0.0F);
            }
            arms[i].translateAndRotate(poseStack);
            // O centro da mão fica um pixel para fora da articulação do ombro (dois no Mecha, com a mão maior)
            poseStack.translate((i == 0 ? -1.0F : 1.0F) * Mth.lerp(mecha, 1.0F, 2.0F) / 16.0F, 0.0F, 0.0F);
            Matrix4f pose = poseStack.last().pose();
            float palm = Mth.lerp(mecha, HAND, 17.6F);
            cone(vc, pose, palm, 1.2F * big, reach, r, g, b, 0.45F * hands);
            cone(vc, pose, palm, 0.65F * big, reach * 0.6F, 1.0F, 1.0F, 1.0F, 0.8F * hands);
            poseStack.popPose();
        }
    }

    /** Chama cônica: larga e opaca na sola, sumindo na ponta. Valores em pixels do modelo. */
    private static void cone(VertexConsumer vc, Matrix4f pose, float start, float radius, float length,
                             float r, float g, float b, float alpha) {
        float middle = start + length * 0.35F;
        for (int i = 0; i < SIDES; i++) {
            float a0 = i * Mth.TWO_PI / SIDES;
            float a1 = (i + 1) * Mth.TWO_PI / SIDES;
            segment(vc, pose, a0, a1, start, radius, alpha, middle, radius * 0.85F, alpha * 0.7F, r, g, b);
            segment(vc, pose, a0, a1, middle, radius * 0.85F, alpha * 0.7F, start + length, 0.05F, 0.0F, r, g, b);
        }
    }

    private static void segment(VertexConsumer vc, Matrix4f pose, float a0, float a1,
                                float y0, float radius0, float alpha0, float y1, float radius1, float alpha1,
                                float r, float g, float b) {
        float[][] corners = {
                {Mth.cos(a0) * radius0, y0, Mth.sin(a0) * radius0, alpha0},
                {Mth.cos(a1) * radius0, y0, Mth.sin(a1) * radius0, alpha0},
                {Mth.cos(a1) * radius1, y1, Mth.sin(a1) * radius1, alpha1},
                {Mth.cos(a0) * radius1, y1, Mth.sin(a0) * radius1, alpha1}};
        // Os dois sentidos de enrolamento, para a chama aparecer de qualquer ângulo
        for (int i = 0; i < 4; i++) {
            put(vc, pose, corners[i], r, g, b);
        }
        for (int i = 3; i >= 0; i--) {
            put(vc, pose, corners[i], r, g, b);
        }
    }

    private static void put(VertexConsumer vc, Matrix4f pose, float[] p, float r, float g, float b) {
        vc.vertex(pose, p[0] / 16.0F, p[1] / 16.0F, p[2] / 16.0F).color(r, g, b, p[3] * 0.6F).endVertex();
    }
}
