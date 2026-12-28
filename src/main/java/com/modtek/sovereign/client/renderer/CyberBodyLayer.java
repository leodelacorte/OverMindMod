package com.modtek.sovereign.client.renderer;

import com.modtek.robotics.client.AndroidModel;
import com.modtek.surgery.PlayerBodyState;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/**
 * Corpo Cibernetico Completo e Personalizavel que substitui a armadura vazia
 * quando a consciencia do jogador foi transferida na Estacao de Cirurgia Avancada.
 * Mantem 100% dos sistemas Sovereign ativos (voo, metal liquido no peito, seringas, armas e capa).
 */
@OnlyIn(Dist.CLIENT)
public class CyberBodyLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    public CyberBodyLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
        super(parent);
    }

    @Override
    public void render(PoseStack ps, MultiBufferSource buf, int light, AbstractClientPlayer player,
                       float limbSwing, float limbSwingAmount, float pt, float ageInTicks, float headYaw, float headPitch) {
        com.modtek.surgery.client.PlayerBodyClientCache.CachedBody cb =
                com.modtek.surgery.client.PlayerBodyClientCache.get(player.getUUID());
        if (cb == null || !cb.synthetic()) return;
        PlayerBodyState.Skin skin = cb.skin();
        float metal = com.modtek.sovereign.energy.MetalReserve.fraction(player);
        boolean lowMetal = metal > 0.0f && metal < 0.20f;
        boolean blinkWarn = lowMetal && (((int) ageInTicks / 6) % 2 == 0);
        int body = skin.body(), trim = skin.trim(), style = skin.style();
        int prim = blinkWarn ? 0xFFFF5A4A : skin.primary();
        int acc = blinkWarn ? 0xFFFFB347 : skin.accent();
        com.modtek.surgery.client.FormFx.plates(ps, buf, getParentModel(), player, light);
        var tex = com.modtek.robotics.client.BodySkins.get(skin.tex());
        if (tex != null) {                                                                     // skin de Minecraft: o corpo de jogador, com a pose de agora
            PlayerModel<AbstractClientPlayer> from = getParentModel(), to = com.modtek.robotics.client.BodyDraw.model(com.modtek.robotics.BodySkin.slim(skin.tex()));
            to.head.copyFrom(from.head);
            to.body.copyFrom(from.body);
            to.rightArm.copyFrom(from.rightArm);
            to.leftArm.copyFrom(from.leftArm);
            to.rightLeg.copyFrom(from.rightLeg);
            to.leftLeg.copyFrom(from.leftLeg);
            com.modtek.robotics.client.BodyDraw.sleeves(to);
            com.modtek.robotics.client.RobotSkin.draw(ps, buf, to, skin.tex(), skin.bot(), com.modtek.surgery.client.RobotLook.of(player, ageInTicks), light,
                    net.minecraft.client.renderer.entity.LivingEntityRenderer.getOverlayCoords(player, 0));
            return;
        }
        AndroidModel.Look look = com.modtek.robotics.client.RobotSkin.bare(new AndroidModel.Look(body, trim, prim, acc, style), com.modtek.surgery.client.RobotLook.of(player, ageInTicks));
        PlayerModel<AbstractClientPlayer> m = getParentModel();
        bone(ps, buf, m.head, "head", false, look, light);
        bone(ps, buf, m.body, "body", false, look, light);
        bone(ps, buf, m.rightArm, "arm", false, look, light);
        bone(ps, buf, m.leftArm, "arm", true, look, light);
        if (style == 1) {
            bone(ps, buf, m.rightArm, "pauldron", false, look, light);
            bone(ps, buf, m.leftArm, "pauldron", true, look, light);
        }
        bone(ps, buf, m.rightLeg, "leg", false, look, light);
        bone(ps, buf, m.leftLeg, "leg", true, look, light);
        com.modtek.robotics.client.RigParts.all(ps, buf, m, com.modtek.surgery.Rig.of(player), true, light);
    }

    private static void bone(PoseStack ps, MultiBufferSource buf, net.minecraft.client.model.geom.ModelPart at, String name, boolean left,
                             AndroidModel.Look look, int light) {
        ps.pushPose();
        at.translateAndRotate(ps);
        AndroidModel.bone(ps, buf, name, left, look, light);
        ps.popPose();
    }
}
