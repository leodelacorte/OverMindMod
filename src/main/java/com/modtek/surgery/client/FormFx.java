package com.modtek.surgery.client;

import com.modtek.ModTek;
import com.modtek.core.ModNetwork;
import com.modtek.core.client.Fx;
import com.modtek.robotics.client.RigParts;
import com.modtek.sovereign.client.FxParticles;
import com.modtek.sovereign.energy.ForgedMetal;
import com.modtek.sovereign.registry.ModSounds;
import com.modtek.surgery.BodyArmor;
import com.modtek.surgery.BodyForms;
import com.modtek.surgery.BodyForms.Form;
import com.modtek.surgery.Rig;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** O que se ve das duas formas: o gigante que se monta de metal liquido, e o buraco negro nas costas da Singularidade. */
@Mod.EventBusSubscriber(modid = ModTek.MOD_ID, value = Dist.CLIENT)
public final class FormFx {
    private static final int VIOLET = 0x9A6BFF, HOT = 0xFFC27A;
    private static boolean pushed;

    private FormFx() {}

    public static void receive(ModNetwork.BodyFormPacket p) {
        var level = Minecraft.getInstance().level;
        if (level == null) return;
        long[] had = p.form() < 0 ? BodyForms.SEEN.remove(p.who()) : BodyForms.SEEN.put(p.who(), new long[]{p.form(), level.getGameTime() - p.age(), p.ticks()});
        Player who = level.getPlayerByUUID(p.who());
        if (who == null) return;
        who.refreshDimensions();
        int c = Rig.of(who).power().color;
        Vec3 at = who.position();
        if (p.form() == Form.MECHA.ordinal() && p.age() < 5) {
            for (int i = 0; i < 5; i++) FxParticles.ring(at.x, at.y + .1 + i * .8, at.z, i % 2 == 0 ? c : 0xFFFFFF, 2.6f, 14 + i * 3);
            level.playLocalSound(at.x, at.y, at.z, ModSounds.SEISMIC_SLAM.get(), net.minecraft.sounds.SoundSource.PLAYERS, .8f, .8f, false);
        } else if (p.form() == Form.SINGULARITY.ordinal() && p.age() < 5) {
            for (int i = 0; i < 4; i++) FxParticles.ring(at.x, at.y + 1, at.z, i % 2 == 0 ? VIOLET : HOT, 12 - i * 2.5f, 18 + i * 3);
            level.playLocalSound(at.x, at.y, at.z, ModSounds.ENERGY_CHARGE.get(), net.minecraft.sounds.SoundSource.PLAYERS, 1, .6f, false);
        } else if (p.form() < 0 && had != null) for (int i = 0; i < 24; i++) FxParticles.drip(at.x + (level.random.nextDouble() - .5) * 1.6, at.y + level.random.nextDouble() * 3, at.z + (level.random.nextDouble() - .5) * 1.6, metal(who).ramp()[1], .09f, 20);
    }

    private static ForgedMetal metal(Player p) { return ForgedMetal.of(BodyArmor.part(p, EquipmentSlot.CHEST)); }

    /** Quanto da forma ja apareceu, de 0 a 1; 0 se nao for esta. */
    public static float grow(Player p, Form f) {
        long[] s = BodyForms.SEEN.get(p.getUUID());
        if (s == null || s[0] != f.ordinal()) return 0;
        float age = p.level().getGameTime() - s[1] + Minecraft.getInstance().getFrameTime(), k = BodyForms.grow(age, s[2] - age);
        return k * k * (3 - 2 * k);
    }

    /** As placas do gigante, por cima do corpo com a pose de agora. */
    public static void plates(PoseStack ps, MultiBufferSource buf, PlayerModel<?> m, Player p, int light) {
        float k = grow(p, Form.MECHA);
        if (k > 0) RigParts.mecha(ps, buf, m, metal(p).ramp(), Rig.of(p).power().color, k, light);
    }

    public static void plate(PoseStack ps, MultiBufferSource buf, net.minecraft.client.model.geom.ModelPart arm, boolean left, Player p, int light) {
        float k = grow(p, Form.MECHA);
        if (k <= 0) return;
        ps.pushPose();
        arm.translateAndRotate(ps);
        RigParts.mechaBone(ps, buf, "arm", left, metal(p).ramp(), Rig.of(p).power().color, k, light);
        ps.popPose();
    }

    // ------------------------------------------------------------------ tamanho
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onPre(RenderPlayerEvent.Pre e) {
        if (e.isCanceled()) return;
        float k = grow(e.getEntity(), Form.MECHA);
        if (k <= 0) return;
        float s = Mth.lerp(k, 1, BodyForms.SCALE);
        e.getPoseStack().pushPose();
        e.getPoseStack().scale(s, s, s);
        pushed = true;
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onPost(RenderPlayerEvent.Post e) {
        if (!pushed) return;
        pushed = false;
        e.getPoseStack().popPose();
    }

    // ------------------------------------------------------------------ singularidade
    @SubscribeEvent
    public static void onWorld(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES || BodyForms.SEEN.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        MultiBufferSource.BufferSource buf = mc.renderBuffers().bufferSource();
        PoseStack ps = e.getPoseStack();
        Vec3 cam = e.getCamera().getPosition();
        for (Player p : mc.level.players()) {
            float k = grow(p, Form.SINGULARITY);
            if (k <= 0 || p.isInvisible()) continue;
            boolean eyes = p == mc.player && mc.options.getCameraType().isFirstPerson() && mc.getCameraEntity() == p;
            float t = p.tickCount + e.getPartialTick(), yaw = Mth.rotLerp(e.getPartialTick(), p.yBodyRotO, p.yBodyRot);
            Vec3 at = p.getPosition(e.getPartialTick()).subtract(cam);
            ps.pushPose();
            ps.translate(at.x, at.y + 1.15, at.z);
            if (!eyes) {
                ps.pushPose();
                ps.mulPose(Axis.YP.rotationDegrees(-yaw));
                ps.translate(0, .45, -.75);
                RigParts.ball(ps, buf, .62f * k);                                                  // o horizonte: preto de verdade, atras da cabeca
                ps.mulPose(Axis.XP.rotationDegrees(78));
                ps.mulPose(Axis.YP.rotationDegrees(t * 6));
                RigParts.band(ps, buf, .7f * k, .8f * k, 0xFFF3D6);                               // disco opaco: brilho somado sumia no branco contra o ceu
                RigParts.band(ps, buf, .8f * k, .98f * k, HOT);
                RigParts.band(ps, buf, .98f * k, 1.16f * k, 0xD9567A);
                RigParts.band(ps, buf, 1.16f * k, 1.32f * k, 0x6A3FC0);
                RigParts.band(ps, buf, 1.32f * k, 1.4f * k, 0x2A1650);
                buf.endBatch();
                ps.popPose();
            }
            for (int i = 0; i < 3; i++) {                                                          // o que cai: aneis fechando no corpo
                float q = (t * .02f + i / 3f) % 1f;
                ps.pushPose();
                ps.mulPose(Axis.ZP.rotationDegrees(12 * (i - 1)));
                Fx.ring(ps, buf, 0, eyes ? -.9f : -.3f, 0, ((float) BodyForms.PULL * .55f * (1 - q) + .8f) * k, .12f + .3f * (1 - q), i % 2 == 0 ? VIOLET : HOT, .28f * q * (1 - q) * 4);
                ps.popPose();
            }
            ps.popPose();
        }
        com.mojang.blaze3d.systems.RenderSystem.depthMask(false);
        buf.endBatch();
        com.mojang.blaze3d.systems.RenderSystem.depthMask(true);
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent e) {
        Minecraft mc = Minecraft.getInstance();
        if (e.phase != TickEvent.Phase.END || mc.level == null || mc.isPaused() || BodyForms.SEEN.isEmpty()) return;
        long now = mc.level.getGameTime();
        BodyForms.SEEN.values().removeIf(s -> now > s[1] + s[2] + 40);
        for (Player p : mc.level.players()) {
            Form f = BodyForms.of(p);
            if (f == Form.SINGULARITY) for (int i = 0; i < 5; i++) {
                double a = p.getRandom().nextDouble() * Math.PI * 2, r = 5 + p.getRandom().nextDouble() * 8, y = p.getRandom().nextDouble() * 4 - 1;
                Vec3 in = new Vec3(-Math.cos(a), (1 - y) / r, -Math.sin(a)).scale(r / 16), round = new Vec3(-Math.sin(a), 0, Math.cos(a)).scale(.18);
                FxParticles.mote(p.getX() + Math.cos(a) * r, p.getY() + y, p.getZ() + Math.sin(a) * r, in.x + round.x, in.y, in.z + round.z, i % 2 == 0 ? VIOLET : HOT, .09f, 14);
            }
            if (f == Form.MECHA && p.onGround() && p.getDeltaMovement().horizontalDistanceSqr() > .004 && p.tickCount % 9 == 0) {
                FxParticles.ring(p.getX(), p.getY() + .05, p.getZ(), 0xB8C4D0, 1.6f, 8);
                mc.level.playLocalSound(p.getX(), p.getY(), p.getZ(), ModSounds.IMPACT_METAL.get(), net.minecraft.sounds.SoundSource.PLAYERS, .35f, .6f, false);
            }
        }
    }

    /** Quanto falta, no alto da tela. */
    @SubscribeEvent
    public static void onGui(RenderGuiEvent.Post e) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui || SurgeryScenes.running()) return;
        long[] s = BodyForms.SEEN.get(mc.player.getUUID());
        if (s == null) return;
        Form f = Form.values()[(int) s[0]];
        GuiGraphics g = e.getGuiGraphics();
        float left = Mth.clamp((s[2] - (mc.level.getGameTime() - s[1]) - e.getPartialTick()) / s[2], 0, 1);
        int c = f == Form.MECHA ? Rig.of(mc.player).power().color : VIOLET, w = 150, x = (g.guiWidth() - w) / 2, y = 34;
        if (left < .15f && mc.player.tickCount / 5 % 2 == 0) c = 0xFF5A4A;
        Component name = Component.translatable("gui.modtek.form." + f.id()).append(" " + Math.max(0, Math.round(left * s[2] / 20)) + " s");
        g.drawCenteredString(mc.font, name, x + w / 2, y - 11, 0xFFFFFFFF);
        g.fill(x - 1, y - 1, x + w + 1, y + 5, 0xD0101820);
        g.fill(x, y, x + Math.round(w * left), y + 4, 0xFF000000 | c);
        g.fill(x, y, x + Math.round(w * left), y + 1, 0xFF000000 | Fx.mix(c & 0xFFFFFF, 0xFFFFFF, .5f));
        if (f == Form.SINGULARITY) {
            g.fillGradient(0, 0, g.guiWidth(), g.guiHeight() / 5, 0x70140830, 0x00140830);
            g.fillGradient(0, g.guiHeight() * 4 / 5, g.guiWidth(), g.guiHeight(), 0x00140830, 0x70140830);
        }
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut e) { BodyForms.SEEN.clear(); }
}
