package com.modtek.sovereign.client;

import com.modtek.ModTek;
import com.modtek.sovereign.client.fx.FlightPoseMath;
import com.modtek.sovereign.item.Mecha;
import com.modtek.sovereign.item.SovereignArmorItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.WeakHashMap;

/** Estado visual do voo de cada jogador: inclinação, poses, giro de esquiva, pouso e rastros. */
@Mod.EventBusSubscriber(modid = ModTek.MOD_ID, value = Dist.CLIENT)
public final class FlightVisuals {
    private static final int KNEEL_TICKS = 22;
    private static final int ROLL_TICKS = 12;
    private static final int TRAIL_LENGTH = 16;
    private static final int SPLASH_TICKS = 18;

    /** Ponto de espuma ou poeira deixado por um voo rasante. */
    public static final class Splash {
        public final Vec3 at;
        public final boolean water;
        public int age;

        Splash(Vec3 at, boolean water) {
            this.at = at;
            this.water = water;
        }
    }

    public static final class State {
        public boolean flying;
        public float bank;
        public float previousBank;
        public float turbo;
        public float previousTurbo;
        public float brake;
        public float previousBrake;
        public int kneel;
        public int roll;
        public int rollSide;
        public double speed;
        /** Pontos emissores dos rastros: botas e mãos, do mais antigo ao mais novo. */
        public final Deque<Vec3[]> trail = new ArrayDeque<>();
        /** O último ponto do rastro foi gravado neste tick. */
        public boolean sampling;
        public final Deque<Splash> splashes = new ArrayDeque<>();

        public float bank(float partialTick) {
            return Mth.lerp(partialTick, previousBank, bank);
        }

        /** Graus de giro da esquiva neste quadro. */
        public float barrel(float partialTick) {
            if (roll <= 0) {
                return 0.0F;
            }
            float done = Mth.clamp((ROLL_TICKS - roll + partialTick) / ROLL_TICKS, 0.0F, 1.0F);
            return done * done * (3.0F - 2.0F * done) * 360.0F * rollSide;
        }
    }

    private static final Map<Player, State> STATES = new WeakHashMap<>();

    private FlightVisuals() {
    }

    public static State state(Player player) {
        return STATES.computeIfAbsent(player, p -> new State());
    }

    public static Map<Player, State> all() {
        return STATES;
    }

    static void kneel(Player player) {
        state(player).kneel = KNEEL_TICKS;
    }

    static void barrelRoll(Player player, int side) {
        State state = state(player);
        state.roll = ROLL_TICKS;
        state.rollSide = side;
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (event.phase != TickEvent.Phase.END || mc.isPaused()) {
            return;
        }
        if (mc.level == null) {
            STATES.clear();
            return;
        }
        for (Player player : mc.level.players()) {
            update(player, state(player));
        }
    }

    private static void update(Player player, State s) {
        Vec3 motion = new Vec3(player.getX() - player.xo, player.getY() - player.yo, player.getZ() - player.zo);
        double speed = motion.length();
        if (speed > 8.0D) {
            speed = 0.0D; // teletransporte
            s.trail.clear();
        }
        s.speed = speed;
        boolean airborne = player.isLocalPlayer() ? player.getAbilities().flying : !player.onGround();
        s.flying = airborne && !player.isPassenger() && !player.isFallFlying()
                && SovereignArmorItem.canArmorFly(player);

        double yaw = player.getYRot() * Mth.DEG_TO_RAD;
        Vec3 right = new Vec3(-Math.cos(yaw), 0.0D, -Math.sin(yaw));
        float bank = 0.0F;
        if (s.flying && speed > 0.15D) {
            float turning = Mth.wrapDegrees(player.getYRot() - player.yRotO);
            float side = (float) (motion.dot(right) / Math.max(0.4D, speed));
            bank = Mth.clamp(turning * 3.4F * (float) Math.min(1.0D, speed) + side * 22.0F, -40.0F, 40.0F);
        }
        s.previousBank = s.bank;
        s.bank += (bank - s.bank) * 0.18F;
        s.previousTurbo = s.turbo;
        s.turbo = approach(s.turbo, s.flying && speed >= 1.35D ? 1.0F : 0.0F, 0.12F);
        boolean brake = player.isLocalPlayer() && s.flying && SovereignBoostFlight.braking();
        s.previousBrake = s.brake;
        s.brake = approach(s.brake, brake ? 1.0F : 0.0F, 0.2F);
        if (s.kneel > 0) {
            s.kneel--;
        }
        if (s.roll > 0) {
            s.roll--;
        }

        boolean sampling = s.flying && speed > 0.9D && !player.isInvisible();
        if (sampling && !s.sampling) {
            s.trail.clear(); // sobras antigas não se ligam ao rastro novo
        }
        s.sampling = sampling;
        if (sampling) {
            Vec3 way = motion.normalize();
            Vec3 across = way.cross(Math.abs(way.y) > 0.95D ? new Vec3(1.0D, 0.0D, 0.0D) : new Vec3(0.0D, 1.0D, 0.0D))
                    .normalize();
            // No Mecha o corpo é mais largo e mais alto: os emissores (botas e mãos) acompanham as medidas dele
            double m = MechaClient.ease(MechaClient.progress(player, 1.0F));
            double wide = 1.0D + (Mecha.SCALE - 1.0D) * m, tall = 1.0D + (Mecha.SCALE_Y - 1.0D) * m;
            Vec3 center = player.position().add(0.0D, 0.9D * tall, 0.0D);
            Vec3 feet = center.subtract(way.scale(0.95D * tall));
            Vec3 hands = center.subtract(way.scale(0.35D * tall));
            s.trail.addLast(new Vec3[]{feet.add(across.scale(0.17D * wide * (1.0D + 0.1D * m))), feet.subtract(across.scale(0.17D * wide * (1.0D + 0.1D * m))),
                    hands.add(across.scale(0.55D * wide * (1.0D + 0.15D * m))),
                    hands.subtract(across.scale(0.55D * wide * (1.0D + 0.15D * m)))});
        } else if (!s.trail.isEmpty()) {
            s.trail.removeFirst();
        }
        while (s.trail.size() > TRAIL_LENGTH) {
            s.trail.removeFirst();
        }

        s.splashes.forEach(splash -> splash.age++);
        while (!s.splashes.isEmpty() && s.splashes.peekFirst().age >= SPLASH_TICKS) {
            s.splashes.removeFirst();
        }
        if (s.flying && speed > 0.55D) {
            skim(player, s);
        }
    }

    /** Voando baixo, marca onde levantar espuma (água) ou poeira (chão). */
    private static void skim(Player player, State s) {
        // Posição do tick anterior: o boneco desenhado ainda não chegou à atual
        Vec3 from = new Vec3(player.xo, player.yo + 0.5D, player.zo);
        BlockHitResult hit = player.level().clip(new ClipContext(from, from.add(0.0D, -4.0D, 0.0D),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, player));
        if (hit.getType() != HitResult.Type.BLOCK) {
            return;
        }
        BlockState below = player.level().getBlockState(hit.getBlockPos());
        s.splashes.addLast(new Splash(hit.getLocation(), !below.getFluidState().isEmpty()));
    }

    private static float approach(float value, float target, float step) {
        return value < target ? Math.min(target, value + step) : Math.max(target, value - step);
    }

    /** Aplica a pose de voo ou de pouso sobre o que o jogo calculou para o modelo. */
    static void pose(PlayerModel<AbstractClientPlayer> model, AbstractClientPlayer player, float ageInTicks) {
        State s = STATES.get(player);
        if (s == null || (!s.flying && s.kneel <= 0)) {
            return;
        }
        float partial = Mth.clamp(ageInTicks - player.tickCount, 0.0F, 1.0F);
        float[][] pose;
        float amount;
        if (s.kneel > 0) {
            pose = FlightPoseMath.kneel();
            amount = Math.min(1.0F, s.kneel / 6.0F);
            model.head.xRot += 0.35F * amount;
        } else {
            pose = FlightPoseMath.flying(ElytraFlightPose.progress(player, partial),
                    Mth.lerp(partial, s.previousTurbo, s.turbo), Mth.lerp(partial, s.previousBrake, s.brake),
                    ageInTicks);
            amount = 1.0F;
        }
        boolean mainRight = player.getMainArm() == net.minecraft.world.entity.HumanoidArm.RIGHT;
        boolean usingMain = player.isUsingItem() && player.getUsedItemHand() == InteractionHand.MAIN_HAND;
        boolean usingOff = player.isUsingItem() && player.getUsedItemHand() == InteractionHand.OFF_HAND;
        boolean swinging = model.attackTime > 0.0F;
        // Um braço ocupado (golpe, arco, escudo) continua com a animação do jogo
        boolean freeRight = mainRight ? !usingMain && !swinging : !usingOff;
        boolean freeLeft = mainRight ? !usingOff : !usingMain && !swinging;
        if (freeRight) {
            apply(model.rightArm, pose[FlightPoseMath.RIGHT_ARM], amount);
            if (s.kneel <= 0) {
                model.rightArm.y -= FlightPoseMath.FIST_REACH * Mth.lerp(partial, s.previousTurbo, s.turbo);
            }
        }
        if (freeLeft) {
            apply(model.leftArm, pose[FlightPoseMath.LEFT_ARM], amount);
        }
        apply(model.rightLeg, pose[FlightPoseMath.RIGHT_LEG], amount);
        apply(model.leftLeg, pose[FlightPoseMath.LEFT_LEG], amount);
        model.rightSleeve.copyFrom(model.rightArm);
        model.leftSleeve.copyFrom(model.leftArm);
        model.rightPants.copyFrom(model.rightLeg);
        model.leftPants.copyFrom(model.leftLeg);
        model.hat.copyFrom(model.head);
    }

    private static void apply(ModelPart part, float[] angles, float amount) {
        part.xRot = Mth.lerp(amount, part.xRot, angles[0]);
        part.yRot = Mth.lerp(amount, part.yRot, 0.0F);
        part.zRot = Mth.lerp(amount, part.zRot, angles[1]);
    }
}
