package com.modtek.sovereign.client;

import com.modtek.ModTek;
import com.modtek.sovereign.event.SovereignCrash;
import com.modtek.sovereign.item.SovereignArmorItem;
import com.modtek.sovereign.network.ModNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.Input;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ComputeFovModifierEvent;
import net.minecraftforge.client.event.MovementInputUpdateEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Voo do Soberano: tem peso e impulso próprios, curvas que abrem com a velocidade, freada, turbo
 * (Ctrl + frente), decolagem carregada (Shift + segurar espaço no chão), pouso de impacto e esquiva
 * (dois toques em A ou D). Passar de {@code SOUND_BARRIER} rompe a barreira do som, e bater em algo
 * no turbo causa uma explosão.
 */
@Mod.EventBusSubscriber(modid = ModTek.MOD_ID, value = Dist.CLIENT)
public final class SovereignBoostFlight {
    // Velocidades em blocos por tick (x20 = blocos por segundo)
    private static final double START_SPEED = 0.8D;
    private static final double MAX_SPEED = 3.2D;
    private static final double ACCELERATION = 0.028D;
    /** 2,4 blocos por tick = 48 blocos por segundo; o estouro só rearma abaixo de {@code REARM_SPEED}. */
    private static final double SOUND_BARRIER = 2.4D;
    private static final double REARM_SPEED = 1.8D;
    private static final double CRUISE = 0.8D;
    /** Quanto a velocidade se aproxima da desejada a cada tick. */
    private static final double THRUST = 0.11D;
    private static final double GLIDE = 0.065D;
    private static final double BRAKE = 0.17D;
    /** Descida (blocos por tick) a partir da qual o pouso é de impacto. */
    private static final double LANDING_FALL = 0.75D;
    private static final int CHARGE_FULL = 20;
    private static final int CHARGE_MIN = 8;
    private static final int TAP_WINDOW = 7;

    private static boolean supersonic;
    /** Velocidade do turbo; zero no voo normal. */
    private static double speed;
    /** Ticks em que o turbo fica desligado depois de uma colisão. */
    private static int offline;
    private static Vec3 velocity = Vec3.ZERO;
    private static boolean active;
    private static boolean braking;
    /** Velocidade do jogador no fim do tick anterior: se mudar por fora (golpe, pacote), é adotada. */
    private static Vec3 seen = Vec3.ZERO;
    private static double lastFall;
    private static int charge;
    private static int ticks;
    private static float previousStrafe;
    private static int leftTap = -100;
    private static int rightTap = -100;
    private static int dodgeRest;

    private SovereignBoostFlight() {
    }

    static boolean braking() {
        return braking;
    }

    private static boolean canControl(LocalPlayer player) {
        return player.getAbilities().flying && !player.isPassenger() && SovereignArmorItem.canArmorFly(player);
    }

    /** O Turbo das costas soma 12% por Mk. */
    private static double top() { return MAX_SPEED * (1 + .12 * com.modtek.surgery.Rig.of(Minecraft.getInstance().player).active(com.modtek.surgery.Rig.Module.TURBO)); }

    private static void reset() {
        speed = 0.0D;
        velocity = Vec3.ZERO;
        active = false;
        braking = false;
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (!(event.player instanceof LocalPlayer player)) {
            return;
        }
        if (event.phase == TickEvent.Phase.END) {
            after(player);
            return;
        }
        ticks++;
        if (offline > 0) {
            offline--;
        }
        if (dodgeRest > 0) {
            dodgeRest--;
        }
        // A colisão é verificada antes do estado de voo: bater no chão já encerra o voo criativo
        boolean impact = player.horizontalCollision
                || (player.verticalCollision && Math.abs(player.getLookAngle().y) > 0.2D);
        if (impact && speed >= SovereignCrash.MIN_SPEED && SovereignArmorItem.canArmorFly(player)) {
            ModNetworking.sendToServer(new ModNetworking.CrashPacket((float) speed));
            player.setDeltaMovement(player.getLookAngle().scale(-0.45D).add(0.0D, 0.35D, 0.0D));
            reset();
            offline = 100;
            return;
        }
        if (!canControl(player)) {
            reset();
            return;
        }
        steer(player);
    }

    private static void steer(LocalPlayer player) {
        Vec3 current = player.getDeltaMovement();
        if (!active) {
            velocity = current;
            active = true;
        } else if (current.distanceTo(seen) > 0.08D) {
            velocity = current; // empurrão vindo de fora
            speed = 0.0D;
        }
        if (player.horizontalCollision) {
            velocity = new Vec3(0.0D, velocity.y, 0.0D);
            speed = 0.0D;
        }
        if (player.verticalCollision) {
            velocity = new Vec3(velocity.x, 0.0D, velocity.z);
        }

        Input input = player.input;
        Vec3 look = player.getLookAngle();
        float forward = input.forwardImpulse;
        boolean sprint = Minecraft.getInstance().options.keySprint.isDown() || player.isSprinting();
        boolean boosting = offline == 0 && forward > 0.1F && sprint;
        double yaw = player.getYRot() * Mth.DEG_TO_RAD;
        Vec3 ahead = new Vec3(-Math.sin(yaw), 0.0D, Math.cos(yaw));
        Vec3 right = new Vec3(-ahead.z, 0.0D, ahead.x);
        braking = forward < -0.1F && velocity.dot(ahead) > 0.3D;

        if (boosting) {
            speed = speed <= 0.0D
                    ? Mth.clamp(velocity.length(), START_SPEED, top())
                    : Math.min(top(), speed + ACCELERATION * top() / MAX_SPEED);
        } else if (speed > 0.0D) {
            speed *= braking ? 0.88D : 0.97D;
        }
        if (speed >= START_SPEED) {
            // No turbo a direção persegue a mira: quanto mais rápido, mais aberta a curva
            Vec3 heading = velocity.lengthSqr() < 1.0E-4D ? look : velocity.normalize();
            double turn = Mth.lerp(Math.min(1, (speed - START_SPEED) / (MAX_SPEED - START_SPEED)), 0.22D, 0.075D);
            velocity = rotateToward(heading, look, boosting ? turn : turn * 0.75D).scale(speed);
        } else {
            speed = 0.0D;
            Vec3 target = look.scale(forward > 0.0F ? CRUISE * forward : 0.35D * forward)
                    .add(right.scale(-input.leftImpulse * 0.55D))
                    .add(0.0D, ((input.jumping ? 1 : 0) - (input.shiftKeyDown ? 1 : 0)) * (sprint ? 1.1D : 0.55D), 0.0D);
            boolean pushing = target.lengthSqr() > 1.0E-4D;
            if (braking) {
                velocity = velocity.scale(1.0D - BRAKE);
            } else {
                velocity = velocity.add(target.subtract(velocity).scale(pushing ? THRUST : GLIDE));
            }
            if (!pushing && velocity.lengthSqr() < 4.0E-4D) {
                velocity = Vec3.ZERO;
            }
        }

        if (!supersonic && speed >= SOUND_BARRIER) {
            supersonic = true;
            ModNetworking.sendToServer(new ModNetworking.SonicBoomPacket());
        } else if (supersonic && speed < REARM_SPEED) {
            supersonic = false;
        }
        player.setDeltaMovement(velocity);
    }

    /** Fim do tick: guarda o que o jogo fez com a velocidade e detecta o pouso de impacto. */
    private static void after(LocalPlayer player) {
        seen = player.getDeltaMovement();
        if (player.onGround() && lastFall < -LANDING_FALL && speed < SovereignCrash.MIN_SPEED
                && SovereignArmorItem.canArmorFly(player)) {
            reset();
            player.setDeltaMovement(Vec3.ZERO);
            seen = Vec3.ZERO;
            ModNetworking.sendToServer(new ModNetworking.FlightActionPacket(ModNetworking.FlightActionPacket.LAND));
        }
        lastFall = player.onGround() ? 0.0D : player.getY() - player.yo;
    }

    /** Lê as teclas antes do jogo usá-las: carga da decolagem e esquivas. */
    @SubscribeEvent
    public static void onInput(MovementInputUpdateEvent event) {
        if (!(event.getEntity() instanceof LocalPlayer player)) {
            return;
        }
        Input input = event.getInput();
        float strafe = input.leftImpulse;
        if (canControl(player)) {
            charge = 0;
            if (strafe > 0.1F && previousStrafe <= 0.1F) {
                if (ticks - leftTap <= TAP_WINDOW) {
                    dodge(player, -1);
                }
                leftTap = ticks;
            } else if (strafe < -0.1F && previousStrafe >= -0.1F) {
                if (ticks - rightTap <= TAP_WINDOW) {
                    dodge(player, 1);
                }
                rightTap = ticks;
            }
        } else if (player.onGround() && input.shiftKeyDown && SovereignArmorItem.canArmorFly(player)) {
            if (input.jumping) {
                charge = Math.min(CHARGE_FULL, charge + 1);
                input.jumping = false; // segura o pulo normal enquanto carrega
                int bars = charge * 10 / CHARGE_FULL;
                Minecraft.getInstance().gui.setOverlayMessage(
                        Component.translatable("text.modtek.sovereign_boost_flight.1", "▮".repeat(bars), "▯".repeat(10 - bars)), false);
            } else {
                if (charge >= CHARGE_MIN) {
                    launch(player, charge / (float) CHARGE_FULL);
                }
                charge = 0;
            }
        } else {
            charge = 0;
        }
        previousStrafe = strafe;
    }

    private static void launch(LocalPlayer player, float power) {
        player.getAbilities().flying = true;
        player.onUpdateAbilities();
        velocity = new Vec3(0.0D, (1.1D + 1.4D * power) * (1 + .1 * com.modtek.surgery.Rig.of(player).active(com.modtek.surgery.Rig.Module.LEGS)), 0.0D);
        active = true;
        player.setDeltaMovement(velocity);
        seen = velocity;
        ModNetworking.sendToServer(new ModNetworking.FlightActionPacket(ModNetworking.FlightActionPacket.TAKEOFF));
    }

    private static void dodge(LocalPlayer player, int side) {
        if (dodgeRest > 0) {
            return;
        }
        dodgeRest = 20;
        double yaw = player.getYRot() * Mth.DEG_TO_RAD;
        Vec3 right = new Vec3(-Math.cos(yaw), 0.0D, -Math.sin(yaw));
        if (speed > 0.0D) {
            // No turbo a esquiva desvia a rota sem perder velocidade
            velocity = velocity.normalize().add(right.scale(side * 0.55D)).normalize().scale(speed);
        } else {
            velocity = velocity.add(right.scale(side * 1.5D));
        }
        player.setDeltaMovement(velocity);
        seen = velocity;
        ModNetworking.sendToServer(new ModNetworking.FlightActionPacket(
                side < 0 ? ModNetworking.FlightActionPacket.DODGE_LEFT : ModNetworking.FlightActionPacket.DODGE_RIGHT));
    }

    private static Vec3 rotateToward(Vec3 from, Vec3 to, double max) {
        double angle = Math.acos(Mth.clamp(from.dot(to), -1.0D, 1.0D));
        if (angle <= max || angle < 1.0E-4D) {
            return to;
        }
        double t = max / angle;
        Vec3 mixed = from.scale(Math.sin((1.0D - t) * angle)).add(to.scale(Math.sin(t * angle)));
        // Meia-volta exata não define um lado: força uma curva
        return mixed.lengthSqr() < 1.0E-4D ? from.yRot((float) max) : mixed.normalize();
    }

    /** O campo de visão abre conforme a velocidade sobe. */
    @SubscribeEvent
    public static void onFov(ComputeFovModifierEvent event) {
        if (active && event.getPlayer() == Minecraft.getInstance().player) {
            float amount = (float) Math.min(1.0D, velocity.length() / MAX_SPEED);
            event.setNewFovModifier(event.getNewFovModifier() + 0.30F * amount);
        }
    }
}
