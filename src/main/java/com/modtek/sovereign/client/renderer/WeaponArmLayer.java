package com.modtek.sovereign.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.modtek.sovereign.client.WeaponClient;
import com.modtek.sovereign.client.fx.WeaponShapes;
import com.modtek.sovereign.energy.ForgedMetal;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.world.entity.EquipmentSlot;


/** Arma de metal líquido no braço direito (e nas costas ou ombros), vista em terceira pessoa. */
public class WeaponArmLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    public WeaponArmLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
        super(parent);
    }

    @Override
    public void render(PoseStack poseStack, MultiBufferSource buffers, int packedLight,
                       AbstractClientPlayer player, float limbSwing, float limbSwingAmount,
                       float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
        WeaponClient.State state = WeaponClient.state(player);
        float progress = state.progress(partialTick);
        if (player.isInvisible() || state.shown() == 0 || progress <= 0.0F) {
            return;
        }
        ForgedMetal metal = ForgedMetal.of(com.modtek.surgery.BodyArmor.part(player, EquipmentSlot.CHEST));
        ForgedMetal detail = ForgedMetal.detail(com.modtek.surgery.BodyArmor.part(player, EquipmentSlot.CHEST));

        // No Mecha o braço sobe, se afasta e é mais comprido: a arma sai da mão dele, não da mão comum
        float mecha = com.modtek.sovereign.client.MechaClient.ease(com.modtek.sovereign.client.MechaClient.progress(player, partialTick));
        poseStack.pushPose();
        arm(poseStack, "armorRightArm", getParentModel().rightArm, -1.0F, mecha);
        WeaponRender.draw(poseStack, buffers, packedLight, state.shown(), WeaponShapes.ARM, state.spin(partialTick),
                state.charge(), progress, ageInTicks, metal, detail);
        poseStack.popPose();

        // As garras vêm aos pares
        if (state.shown() == com.modtek.sovereign.artillery.ArmWeapon.CLAWS.ordinal()) {
            poseStack.pushPose();
            arm(poseStack, "armorLeftArm", getParentModel().leftArm, 1.0F, mecha);
            WeaponRender.draw(poseStack, buffers, packedLight, state.shown(), WeaponShapes.LEFT, state.spin(partialTick),
                    state.charge(), progress, ageInTicks, metal, detail);
            poseStack.popPose();
        }

        poseStack.pushPose();
        if (mecha > 0.0F) {
            poseStack.translate(0.0F, -com.modtek.sovereign.client.armor.MechaRig.RAISE * mecha / 16.0F, 0.0F);
        }
        getParentModel().body.translateAndRotate(poseStack);
        WeaponRender.draw(poseStack, buffers, packedLight, state.shown(), WeaponShapes.BODY, state.spin(partialTick),
                state.charge(), progress, ageInTicks, metal, detail);
        poseStack.popPose();
    }

    /** Leva a pilha até o braço: sobe e se afasta antes de girar e, no Mecha, avança até a palma maior. */
    private static void arm(PoseStack pose, String name, net.minecraft.client.model.geom.ModelPart part, float side, float mecha) {
        if (mecha > 0.0F) {
            float[] lift = com.modtek.sovereign.client.armor.MechaRig.lift(name);
            pose.translate(lift[0] * mecha / 16.0F, -lift[1] * mecha / 16.0F, 0.0F);
        }
        part.translateAndRotate(pose);
        if (mecha > 0.0F) {
            // A palma do Mecha fica 7,2 pixels mais longe do ombro e um pixel mais para fora
            pose.translate(side * mecha / 16.0F, 7.2F * mecha / 16.0F, 0.0F);
        }
    }
}
