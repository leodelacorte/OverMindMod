package com.modtek.surgery.client;

import com.modtek.ModTek;
import com.modtek.robotics.client.AndroidModel;
import com.modtek.surgery.PlayerBodyState;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RenderArmEvent;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Eventos cliente do Corpo Cibernetico:
 * - Oculta as camadas externas da skin humana do Steve quando o jogador esta sintetico.
 * - Substitui a mao/braco em 1a pessoa pelo braco robotico com as cores customizadas.
 * - Limpa o cache ao desconectar do servidor.
 */
@Mod.EventBusSubscriber(modid = ModTek.MOD_ID, value = Dist.CLIENT)
public final class CyberBodyClientEvents {
    private CyberBodyClientEvents() {}

    @SubscribeEvent
    public static void onRenderPlayerPre(RenderPlayerEvent.Pre event) {
        if (!(event.getEntity() instanceof AbstractClientPlayer p)) return;
        if (!PlayerBodyClientCache.isSynthetic(p.getUUID())) return;
        PlayerModel<AbstractClientPlayer> m = event.getRenderer().getModel();
        m.setAllVisible(false);                                        // o corpo robotico entra no lugar do humano
    }

    @SubscribeEvent
    public static void onRenderArm(RenderArmEvent event) {
        AbstractClientPlayer p = event.getPlayer();
        PlayerBodyClientCache.CachedBody cb = PlayerBodyClientCache.get(p.getUUID());
        if (cb == null || !cb.synthetic()) return;
        event.setCanceled(true);
        PlayerBodyState.Skin skin = cb.skin();
        boolean right = event.getArm() == HumanoidArm.RIGHT;
        PoseStack ps = event.getPoseStack();
        MultiBufferSource buf = event.getMultiBufferSource();
        int light = event.getPackedLight();
        var tex = com.modtek.robotics.client.BodySkins.get(skin.tex());
        if (tex != null) {
            var m = com.modtek.robotics.client.BodyDraw.model(com.modtek.robotics.BodySkin.slim(skin.tex()));
            var arm = right ? m.rightArm : m.leftArm;
            var sleeve = right ? m.rightSleeve : m.leftSleeve;
            arm.resetPose();
            arm.zRot = right ? .1f : -.1f;
            sleeve.copyFrom(arm);
            arm.visible = sleeve.visible = true;
            com.modtek.robotics.client.RobotSkin.arm(ps, buf, arm, sleeve, skin.tex(), skin.bot(), RobotLook.of(p, p.tickCount + Minecraft.getInstance().getFrameTime()), light);
            com.modtek.robotics.client.RigParts.on(ps, buf, arm, "arm", !right, com.modtek.surgery.Rig.of(p), light);
            FormFx.plate(ps, buf, arm, !right, p, light);
            return;
        }
        ps.pushPose();
        ps.translate(right ? -5f / 16f : 5f / 16f, 2f / 16f, 0f);      // encaixe do braco no modelo de jogador, como o jogo faz
        ps.mulPose(com.mojang.math.Axis.ZP.rotation(right ? 0.1f : -0.1f));
        AndroidModel.Look look = com.modtek.robotics.client.RobotSkin.bare(new AndroidModel.Look(skin.body(), skin.trim(), skin.primary(), skin.accent(), skin.style()), RobotLook.of(p, p.tickCount));
        AndroidModel.bone(ps, buf, "arm", !right, look, light);
        com.modtek.robotics.client.RigParts.bone(ps, buf, "arm", !right, com.modtek.surgery.Rig.of(p), light);
        ps.popPose();
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        if (Minecraft.getInstance().player != null) {
            PlayerBodyClientCache.clear();
            com.modtek.surgery.BodyArmor.forget();
            com.modtek.robotics.client.BodySkins.clear();
            RobotBodyClient.OTHERS.clear();
            RigHud.reset();
        }
    }
}
