package com.modtek.robotics.client;

import com.modtek.robotics.BodySkin;
import com.modtek.surgery.PlayerBodyState;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.UUID;

/**
 * Desenho de um corpo inteiro, em um lugar so: o robotico (pintado ou com skin de Minecraft) e o humano. Usado pelo corpo
 * andando, pela maca, pela camara, pelo corpo caido, pelo item e pela tela. A pose entra com os pes na origem, y para cima
 * e a frente em -z.
 */
@OnlyIn(Dist.CLIENT)
public final class BodyDraw {
    /** {@code swing}: balanco de pernas e bracos em graus; {@code arms}: bracos abertos em graus. */
    public record Pose(float swing, float arms, float headYaw, float headPitch, float breathe, boolean pack, boolean pauldrons) {
        public static final Pose STILL = new Pose(0, 0, 0, 0, 0, false, false);
        public static final Pose LYING = new Pose(0, 4, 0, 0, 0, false, false);
    }

    private static PlayerModel<AbstractClientPlayer> wide, thin;

    private BodyDraw() {}

    public static PlayerModel<AbstractClientPlayer> model(boolean slim) {
        if (wide == null) {
            var set = Minecraft.getInstance().getEntityModels();
            wide = new PlayerModel<>(set.bakeLayer(ModelLayers.PLAYER), false);
            thin = new PlayerModel<>(set.bakeLayer(ModelLayers.PLAYER_SLIM), true);
            wide.young = thin.young = false;
        }
        return slim ? thin : wide;
    }

    public static void robot(PoseStack ps, MultiBufferSource buf, PlayerBodyState.Skin s, Pose k, int light) { robot(ps, buf, s, k, RobotSkin.State.CALM, light); }

    public static void robot(PoseStack ps, MultiBufferSource buf, PlayerBodyState.Skin s, Pose k, RobotSkin.State now, int light) {
        if (BodySkins.get(s.tex()) != null) {
            PlayerModel<AbstractClientPlayer> m = posed(BodySkin.slim(s.tex()), k);
            ps.pushPose();
            ps.scale(-1f, -1f, 1f);
            ps.translate(0f, -1.501f, 0f);
            RobotSkin.draw(ps, buf, m, s.tex(), s.bot(), now, light, OverlayTexture.NO_OVERLAY);
            ps.popPose();
            return;
        }
        AndroidModel.Look look = RobotSkin.bare(new AndroidModel.Look(s.body(), s.trim(), s.primary(), s.accent(), s.style()), now);
        ps.pushPose();
        ps.scale(-1f, -1f, 1f);                                        // convencao do modelo de jogador: y para baixo, frente = -z
        ps.translate(0f, -1.501f, 0f);
        joint(ps, buf, "leg", false, -1.9f, 12f, k.swing, 0, look, now.rig(), light);
        joint(ps, buf, "leg", true, 1.9f, 12f, -k.swing, 0, look, now.rig(), light);
        ps.translate(0f, -k.breathe, 0f);
        AndroidModel.bone(ps, buf, "body", false, look, light);
        RigParts.bone(ps, buf, "body", false, now.rig(), true, light);
        if (k.pack) AndroidModel.bone(ps, buf, "pack", false, look, light);
        joint(ps, buf, "arm", false, -5f, 2f, -k.swing * .8f, k.arms, look, now.rig(), light);
        joint(ps, buf, "arm", true, 5f, 2f, k.swing * .8f, -k.arms, look, now.rig(), light);
        if (k.pauldrons || s.style() == 1) {
            joint(ps, buf, "pauldron", false, -5f, 2f, -k.swing * .8f, k.arms, look, now.rig(), light);
            joint(ps, buf, "pauldron", true, 5f, 2f, k.swing * .8f, -k.arms, look, now.rig(), light);
        }
        ps.mulPose(Axis.YP.rotationDegrees(k.headYaw));
        ps.mulPose(Axis.XP.rotationDegrees(k.headPitch));
        AndroidModel.bone(ps, buf, "head", false, look, light);
        RigParts.bone(ps, buf, "head", false, now.rig(), light);
        ps.popPose();
    }

    /** Corpo pela metade, no suporte da oficina: 1 braco, 2 tronco, 3 cabeca, 4 pernas. Angulos em graus. */
    public static void parts(PoseStack ps, MultiBufferSource buf, AndroidModel.Look look, int stage, float right, float left, float yaw, float pitch, int light) {
        var none = com.modtek.surgery.Rig.NONE;
        ps.pushPose();
        ps.scale(-1f, -1f, 1f);
        ps.translate(0f, -1.501f, 0f);
        joint(ps, buf, "arm", false, -5f, 2f, right, 0, look, none, light);
        if (stage >= 2) {
            AndroidModel.bone(ps, buf, "body", false, look, light);
            joint(ps, buf, "arm", true, 5f, 2f, left, -3, look, none, light);
        }
        if (stage >= 4) for (int s = -1; s <= 1; s += 2) joint(ps, buf, "leg", s > 0, s * 1.9f, 12f, 0, 0, look, none, light);
        if (stage >= 3) {
            ps.mulPose(Axis.YP.rotationDegrees(yaw));
            ps.mulPose(Axis.XP.rotationDegrees(pitch));
            AndroidModel.bone(ps, buf, "head", false, look, light);
        }
        ps.popPose();
    }

    /** Membro girando no proprio encaixe (medidas em pixels do modelo de jogador). */
    private static void joint(PoseStack ps, MultiBufferSource buf, String bone, boolean left, float x, float y, float deg, float open, AndroidModel.Look look, com.modtek.surgery.Rig rig, int light) {
        ps.pushPose();
        ps.translate(x / 16f, y / 16f, 0f);
        ps.mulPose(Axis.ZP.rotationDegrees(open));
        ps.mulPose(Axis.XP.rotationDegrees(deg));
        AndroidModel.bone(ps, buf, bone, left, look, light);
        RigParts.bone(ps, buf, bone, left, rig, light);
        ps.popPose();
    }

    private static PlayerModel<AbstractClientPlayer> posed(boolean slim, Pose k) {
        PlayerModel<AbstractClientPlayer> m = model(slim);
        m.setAllVisible(true);
        for (ModelPart p : new ModelPart[]{m.head, m.body, m.rightArm, m.leftArm, m.rightLeg, m.leftLeg}) p.resetPose();
        float r = Mth.DEG_TO_RAD;
        m.head.yRot = k.headYaw * r;
        m.head.xRot = k.headPitch * r;
        m.rightLeg.xRot = k.swing * r;
        m.leftLeg.xRot = -k.swing * r;
        m.rightArm.xRot = -k.swing * .8f * r;
        m.leftArm.xRot = k.swing * .8f * r;
        m.rightArm.zRot = k.arms * r;
        m.leftArm.zRot = -k.arms * r;
        sleeves(m);
        return m;
    }

    public static void human(PoseStack ps, MultiBufferSource buf, ResourceLocation tex, boolean slim, Pose k, int light) {
        PlayerModel<AbstractClientPlayer> m = posed(slim, k);
        ps.pushPose();
        ps.scale(-1f, -1f, 1f);
        ps.translate(0f, -1.501f, 0f);
        m.renderToBuffer(ps, buf.getBuffer(RenderType.entityTranslucent(tex)), light, OverlayTexture.NO_OVERLAY, 1f, 1f, 1f, 1f);
        ps.popPose();
    }

    /** As pecas de fora acompanham as de dentro. */
    public static void sleeves(PlayerModel<?> m) {
        m.hat.copyFrom(m.head);
        m.jacket.copyFrom(m.body);
        m.rightSleeve.copyFrom(m.rightArm);
        m.leftSleeve.copyFrom(m.leftArm);
        m.rightPants.copyFrom(m.rightLeg);
        m.leftPants.copyFrom(m.leftLeg);
    }

    /** Corpo humano deste jogador, com a skin da conta dele (a padrao se ele nao estiver no servidor). */
    public static void owner(PoseStack ps, MultiBufferSource buf, UUID owner, Pose k, int light) {
        var c = Minecraft.getInstance().getConnection();
        var info = c == null ? null : c.getPlayerInfo(owner);
        ResourceLocation tex = info != null ? info.getSkinLocation() : DefaultPlayerSkin.getDefaultSkin(owner);
        String kind = info != null ? info.getModelName() : DefaultPlayerSkin.getSkinModelName(owner);
        human(ps, buf, tex, "slim".equals(kind), k, light);
    }

    /**
     * Deita de costas ao longo de x, com a cabeca para x maior (a cabeceira das mesas), centrado na origem.
     * {@code size} = 1 e o tamanho de um jogador.
     */
    public static void layDown(PoseStack ps, float size) {
        ps.scale(size * .9375f, size * .9375f, size * .9375f);
        ps.mulPose(Axis.YP.rotationDegrees(90));                                               // costas (+z) para +x
        ps.mulPose(Axis.XP.rotationDegrees(90));                                               // tomba de costas: a cabeca vai para tras
        ps.translate(0, -1, 0);
    }
}
