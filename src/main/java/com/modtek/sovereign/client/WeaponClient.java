package com.modtek.sovereign.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.modtek.ModTek;
import com.modtek.sovereign.artillery.ArmWeapon;
import com.modtek.sovereign.client.fx.WeaponShapes;
import com.modtek.sovereign.energy.ForgedMetal;
import com.modtek.sovereign.client.renderer.WeaponRender;
import com.modtek.sovereign.client.screen.WeaponWheelScreen;
import com.modtek.sovereign.network.ModNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Map;
import java.util.WeakHashMap;

/** Lado do cliente das armas: transformação do braço, gatilho, roda de escolha, mira e primeira pessoa. */
@Mod.EventBusSubscriber(modid = ModTek.MOD_ID, value = Dist.CLIENT)
public final class WeaponClient {
    private static final float FORM_STEP = 1.0F / 14.0F;
    private static final float MELT_STEP = 0.2F;
    /** Ticks segurando V para abrir a roda. */
    private static final int WHEEL_HOLD = 4;

    public static final class State {
        private int shown;
        private float progress;
        private float previous;
        private float spin;
        private float previousSpin;
        private float spinSpeed;
        float charge;
        /** Ticks em que o feixe ainda vale sem novo aviso. */
        int beam;
        int firing;
        /** Golpe do Guerreiro em andamento: ticks que faltam, duração e lado da vez. */
        int swing;
        int swingLength = 1;
        int side = 1;

        void strike(int ticks) {
            swing = swingLength = ticks;
            side = -side;
        }

        int strikeSide() {
            return side;
        }

        /** 0 no começo do golpe, 1 no fim; -1 sem golpe. */
        public float strikeProgress(float partialTick) {
            return swing <= 0 ? -1.0F : Mth.clamp(1.0F - (swing - partialTick) / swingLength, 0.0F, 1.0F);
        }

        public int shown() {
            return shown;
        }

        public float progress(float partialTick) {
            return Mth.lerp(partialTick, previous, progress);
        }

        public float spin(float partialTick) {
            return Mth.lerp(partialTick, previousSpin, spin);
        }

        public float charge() {
            return charge;
        }
    }

    private static final Map<Player, State> STATES = new WeakHashMap<>();
    /** Barra da arma do próprio jogador, enviada pelo servidor. */
    static float meter;
    static boolean meterBlocked;
    private static boolean wheelPressed;
    private static int wheelHeld;
    private static boolean triggerSent;
    private static int ticks;

    private WeaponClient() {
    }

    /** A arma do próprio jogador está recarregando. */
    public static boolean blocked() {
        return meterBlocked;
    }

    public static State state(Player player) {
        return STATES.computeIfAbsent(player, p -> new State());
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (event.phase != TickEvent.Phase.END || mc.isPaused()) {
            return;
        }
        if (mc.level == null || mc.player == null) {
            STATES.clear();
            triggerSent = false;
            wheelPressed = false;
            return;
        }
        ticks++;
        for (Player player : mc.level.players()) {
            update(player, state(player));
        }
        wheelKey(mc);
        trigger(mc);
        climb(mc);
    }

    /** Com as garras, encostado numa parede e andando para ela, o jogador escala; agachado, fica pendurado. */
    private static void climb(Minecraft mc) {
        LocalPlayer player = mc.player;
        if (ArmWeapon.equipped(player) != ArmWeapon.CLAWS || player.getAbilities().flying || !player.horizontalCollision) {
            return;
        }
        boolean up = mc.options.keyUp.isDown() || mc.options.keyJump.isDown();
        if (!up && !player.isShiftKeyDown()) {
            return;
        }
        net.minecraft.world.phys.Vec3 motion = player.getDeltaMovement();
        player.setDeltaMovement(motion.x, up ? 0.22D : 0.0D, motion.z);
        player.fallDistance = 0.0F;
    }

    private static void update(Player player, State s) {
        int wanted = ArmWeapon.equipped(player).ordinal();
        s.previous = s.progress;
        if (s.shown != wanted) {
            // A arma antiga derrete antes de a nova se formar
            s.progress = Math.max(0.0F, s.progress - MELT_STEP);
            if (s.progress <= 0.0F) {
                s.shown = wanted;
                if (wanted != 0) {
                    CosmicSoundSynthesizer.play(CosmicSoundSynthesizer.SND_VOID_SLASH,
                            player.getX(), player.getY() + 1.0D, player.getZ(), 0.5F);
                }
            }
        } else if (wanted != 0) {
            s.progress = Math.min(1.0F, s.progress + FORM_STEP);
        }
        s.previousSpin = s.spin;
        if (s.firing > 0) {
            s.firing--;
            s.spinSpeed = Math.min(1.1F, s.spinSpeed + 0.25F);
        } else {
            s.spinSpeed *= 0.9F;
        }
        s.spin += s.spinSpeed;
        if (s.swing > 0) {
            s.swing--;
        }
        if (s.beam > 0) {
            s.beam--;
        }
        if (wanted == 0) {
            s.charge = 0.0F;
            s.beam = 0;
        } else if (s.progress > 0.45F && !player.isInvisible()) {
            spawnElementalWeaponAura(player, s);
        }
    }

    /** Efeitos elementais saindo diretamente do Metal Líquido da arma no braço (raiozinhos em Zárkio, gelo em Súlen, lava em Bárkon, etc.)! */
    private static void spawnElementalWeaponAura(Player player, State s) {
        ForgedMetal metal = ForgedMetal.of(com.modtek.surgery.BodyArmor.part(player, EquipmentSlot.CHEST));
        if (metal.ordinal() < ForgedMetal.ZARKIO.ordinal() || metal.detailOnly()) {
            return;
        }
        int freq = s.firing > 0 ? 1 : 3;
        if (ticks % freq != 0) {
            return;
        }
        var level = player.level();
        var r = level.random;
        double yaw = Math.toRadians(player.yBodyRot);
        double rx = -Math.cos(yaw), rz = -Math.sin(yaw);
        double fx = -Math.sin(yaw), fz = Math.cos(yaw);
        double hx = player.getX() + rx * 0.42 + fx * 0.45;
        double hy = player.getY() + 1.05 + (r.nextDouble() - 0.5) * 0.3;
        double hz = player.getZ() + rz * 0.42 + fz * 0.45;
        int rgb = metal.glow();

        switch (metal) {
            case ZARKIO -> { // Raiozinhos elétricos saindo do Metal Líquido no braço!
                double x2 = hx + (r.nextDouble() - 0.5) * 0.65;
                double y2 = hy + (r.nextDouble() - 0.5) * 0.55;
                double z2 = hz + (r.nextDouble() - 0.5) * 0.65;
                FxParticles.beam(hx, hy, hz, x2, y2, z2, rgb, 0.032F, 4, false);
                FxParticles.spark(hx, hy, hz, (r.nextDouble() - 0.5) * 0.08, 0.03 + r.nextDouble() * 0.05, (r.nextDouble() - 0.5) * 0.08, 0xC8FAFF, 0.035F, 8);
                level.addParticle(net.minecraft.core.particles.ParticleTypes.ELECTRIC_SPARK, hx, hy, hz, 0, 0.02, 0);
            }
            case SULEN -> { // Névoa criogênica + flocos escorrendo do Metal Líquido!
                FxParticles.mote(hx, hy, hz, (r.nextDouble() - 0.5) * 0.03, -0.025, (r.nextDouble() - 0.5) * 0.03, rgb, 0.045F, 14);
                level.addParticle(net.minecraft.core.particles.ParticleTypes.SNOWFLAKE, hx, hy, hz, (r.nextDouble() - 0.5) * 0.03, -0.02, (r.nextDouble() - 0.5) * 0.03);
            }
            case BARKON -> { // Brasas e gotas de lava incandescentes pingando da arma!
                FxParticles.spark(hx, hy, hz, (r.nextDouble() - 0.5) * 0.06, 0.04 + r.nextDouble() * 0.04, (r.nextDouble() - 0.5) * 0.06, rgb, 0.045F, 10);
                level.addParticle(r.nextInt(3) == 0 ? net.minecraft.core.particles.ParticleTypes.LAVA : net.minecraft.core.particles.ParticleTypes.FLAME,
                        hx, hy, hz, 0, 0.015, 0);
            }
            case TARNIO -> { // Esporos e gotículas verdes bioluminescentes subindo da arma!
                FxParticles.mote(hx, hy, hz, (r.nextDouble() - 0.5) * 0.03, 0.025, (r.nextDouble() - 0.5) * 0.03, rgb, 0.045F, 16);
                level.addParticle(net.minecraft.core.particles.ParticleTypes.SPORE_BLOSSOM_AIR, hx, hy, hz, 0, 0.01, 0);
            }
            case KIRAL -> { // Centelhas prismáticas cintilando ao redor da arma!
                FxParticles.mote(hx, hy, hz, (r.nextDouble() - 0.5) * 0.04, 0.02, (r.nextDouble() - 0.5) * 0.04, rgb, 0.04F, 14);
                level.addParticle(net.minecraft.core.particles.ParticleTypes.END_ROD, hx, hy, hz, (r.nextDouble() - 0.5) * 0.02, 0.015, (r.nextDouble() - 0.5) * 0.02);
            }
            default -> {}
        }
    }

    /** Toque no V monta ou guarda a última arma; segurar abre a roda. */
    private static void wheelKey(Minecraft mc) {
        while (ModKeybinds.WEAPON_WHEEL.consumeClick()) {
            if (!wheelPressed && mc.screen == null) {
                wheelPressed = true;
                wheelHeld = 0;
            }
        }
        if (!wheelPressed) {
            return;
        }
        if (mc.screen != null) {
            wheelPressed = false;
            return;
        }
        // Arma do braco e roda de armas no [V]
        boolean skills = false;
        if (ModKeybinds.WEAPON_WHEEL.isDown()) {
            if (++wheelHeld >= WHEEL_HOLD && ArmWeapon.isInjected(com.modtek.surgery.BodyArmor.part(mc.player, EquipmentSlot.CHEST))) {
                wheelPressed = false;
                mc.setScreen(new WeaponWheelScreen(ModKeybinds.WEAPON_WHEEL.getKey(), ArmWeapon.arsenal(
                        ArmWeapon.injection(com.modtek.surgery.BodyArmor.part(mc.player, EquipmentSlot.CHEST)))));
            }
        } else {
            wheelPressed = false;
            ModNetworking.sendToServer(new ModNetworking.WeaponSelectPacket(-1));
        }
    }

    private static void trigger(Minecraft mc) {
        boolean down = mc.screen == null && ArmWeapon.equipped(mc.player) != ArmWeapon.NONE
                && mc.options.keyAttack.isDown();
        if (down != triggerSent || (down && ticks % 10 == 0)) {
            ModNetworking.sendToServer(new ModNetworking.WeaponTriggerPacket(down));
            triggerSent = down;
        }
    }

    /** Com a arma montada o botão esquerdo dispara em vez de socar ou quebrar blocos. */
    @SubscribeEvent
    public static void onAttack(InputEvent.InteractionKeyMappingTriggered event) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (event.isAttack() && player != null && ArmWeapon.equipped(player) != ArmWeapon.NONE) {
            event.setSwingHand(false);
            event.setCanceled(true);
        }
    }

    /** Pose de mira: o braço da arma aponta para onde a cabeça olha. */
    static void pose(PlayerModel<AbstractClientPlayer> model, AbstractClientPlayer player, float partialTick) {
        State s = STATES.get(player);
        if (s == null || s.shown == 0) {
            return;
        }
        float amount = Math.min(1.0F, s.progress(partialTick) * 1.5F);
        ArmWeapon weapon = ArmWeapon.byIndex(s.shown);
        if (weapon.melee()) {
            melee(model, s, weapon, amount, partialTick);
            return;
        }
        float lie = ElytraFlightPose.progress(player, partialTick);
        float aim = Mth.lerp(lie, -Mth.HALF_PI + model.head.xRot, -Mth.PI);
        model.rightArm.xRot = Mth.lerp(amount, model.rightArm.xRot, aim);
        model.rightArm.yRot = Mth.lerp(amount, model.rightArm.yRot, Mth.lerp(lie, model.head.yRot, 0.0F));
        model.rightArm.zRot = Mth.lerp(amount, model.rightArm.zRot, 0.0F);
        model.rightSleeve.copyFrom(model.rightArm);
    }

    /** Postura e golpe das armas do Guerreiro. */
    private static void melee(PlayerModel<AbstractClientPlayer> model, State s, ArmWeapon weapon, float amount, float partialTick) {
        float k = s.strikeProgress(partialTick);
        boolean strikes = k >= 0.0F;
        float x = -0.55F, y = 0.0F;
        switch (weapon) {
            case BLADE -> {
                if (strikes) {
                    // Corte atravessando a frente, alternando o lado
                    x = -1.45F;
                    y = s.side * Mth.lerp(Mth.sin(k * Mth.HALF_PI), -1.25F, 1.05F);
                }
            }
            case HAMMER -> {
                if (strikes) {
                    x = k < 0.7F ? Mth.lerp(k / 0.7F, -0.55F, -3.05F) : Mth.lerp((k - 0.7F) / 0.3F, -3.05F, -0.35F);
                }
            }
            case WHIP -> {
                if (strikes) {
                    x = -Mth.HALF_PI + model.head.xRot;
                    y = model.head.yRot;
                }
            }
            case CLAWS -> {
                float jab = strikes ? Mth.sin(k * Mth.PI) : 0.0F;
                x = -0.75F - (s.side > 0 ? jab * 1.15F : 0.0F);
                y = s.side > 0 ? -jab * 0.45F : 0.0F;
                model.leftArm.xRot = Mth.lerp(amount, model.leftArm.xRot, -0.75F - (s.side < 0 ? jab * 1.15F : 0.0F));
                model.leftArm.yRot = Mth.lerp(amount, model.leftArm.yRot, s.side < 0 ? jab * 0.45F : 0.0F);
                model.leftSleeve.copyFrom(model.leftArm);
            }
            default -> {
            }
        }
        model.rightArm.xRot = Mth.lerp(amount, model.rightArm.xRot, x);
        model.rightArm.yRot = Mth.lerp(amount, model.rightArm.yRot, y);
        model.rightArm.zRot = Mth.lerp(amount, model.rightArm.zRot, 0.0F);
        model.rightSleeve.copyFrom(model.rightArm);
    }

    @SubscribeEvent
    public static void onRenderHand(RenderHandEvent event) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || event.getHand() != InteractionHand.MAIN_HAND) {
            return;
        }
        State s = state(player);
        float partial = event.getPartialTick();
        float progress = s.progress(partial);
        if (s.shown == 0 || progress <= 0.0F) {
            return;
        }
        event.setCanceled(true);
        PoseStack pose = event.getPoseStack();
        float kick = s.firing > 0 || s.beam > 0
                ? Mth.sin((player.tickCount + partial) * 4.1F) * 0.012F : 0.0F;
        pose.pushPose();
        float k = s.strikeProgress(partial);
        if (k >= 0.0F) {
            float arc = Mth.sin(k * Mth.PI);
            switch (ArmWeapon.byIndex(s.shown)) {
                case BLADE -> {
                    pose.mulPose(Axis.YP.rotationDegrees(s.side * Mth.lerp(k, -32.0F, 40.0F) * Math.min(1.0F, arc * 2.0F)));
                    pose.mulPose(Axis.ZP.rotationDegrees(s.side * 22.0F * arc));
                }
                case HAMMER -> pose.mulPose(Axis.XP.rotationDegrees(
                        k < 0.7F ? 48.0F * (k / 0.7F) : Mth.lerp((k - 0.7F) / 0.3F, 48.0F, -28.0F)));
                case WHIP -> pose.translate(-0.06F * arc, 0.05F * arc, -0.22F * arc);
                case CLAWS -> pose.translate(s.side > 0 ? -0.18F * arc : 0.0F, 0.08F * arc, -0.32F * arc);
                default -> {
                }
            }
        }
        pose.translate(0.56F + kick, -0.47F - (1.0F - progress) * 0.25F + kick, -0.85F + Math.abs(kick) * 2.0F);
        pose.mulPose(Axis.YP.rotationDegrees(10.0F));
        pose.mulPose(Axis.XP.rotationDegrees(-83.0F));
        pose.scale(0.62F, 0.62F, 0.62F);
        // O cotovelo fica na origem e o centro do braço no eixo
        pose.translate(1.0F / 16.0F, -6.0F / 16.0F, 0.0F);
        // Meia volta no eixo do braço (sem o espelhamento do modelo a arma sairia de cabeça para baixo), com
        // uma inclinação para mostrar a lateral
        pose.translate(-1.0F / 16.0F, 0.0F, 0.0F);
        pose.mulPose(Axis.YP.rotationDegrees(158.0F));
        pose.translate(1.0F / 16.0F, 0.0F, 0.0F);
        WeaponRender.draw(pose, event.getMultiBufferSource(), event.getPackedLight(), s.shown, WeaponShapes.HAND,
                s.spin(partial), s.charge, progress, player.tickCount + partial,
                ForgedMetal.of(com.modtek.surgery.BodyArmor.part(player, EquipmentSlot.CHEST)),
                ForgedMetal.detail(com.modtek.surgery.BodyArmor.part(player, EquipmentSlot.CHEST)));
        pose.popPose();
    }

    @SubscribeEvent
    public static void onGui(RenderGuiEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.screen != null || mc.options.hideGui || DroneControl.active()) {
            return;
        }
        ArmWeapon weapon = ArmWeapon.equipped(mc.player);
        if (weapon == ArmWeapon.NONE) {
            return;
        }
        GuiGraphics g = event.getGuiGraphics();
        int x = g.guiWidth() / 2, y = g.guiHeight() / 2 + 14;
        boolean heat = weapon == ArmWeapon.MINIGUN;
        boolean charging = weapon == ArmWeapon.CANNON && !meterBlocked;
        if (meter > 0.01F) {
            int color = meterBlocked ? 0xFFFF4B3E : heat ? 0xFFFFA23A : charging ? 0xFF8FE8FF : 0xFFB8C0CC;
            g.fill(x - 31, y, x + 31, y + 5, 0x90000000);
            g.fill(x - 30, y + 1, x - 30 + Math.round(60 * Math.min(1.0F, meter)), y + 4, color);
        }
        String label = meterBlocked ? com.modtek.core.Lang.of(heat ? "message.modtek.arm.hot" : "message.modtek.arm.reload", weapon.displayName()) : weapon.displayName().getString();
        g.drawCenteredString(mc.font, label, x, y + 8, meterBlocked ? 0xFFFF8A80 : 0xFFE2E8F0);
    }
}
