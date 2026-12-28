package com.modtek.sovereign.client;

import com.modtek.ModTek;
import com.modtek.sovereign.item.SovereignArmorItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * Pose de voo igual à da Elytra para quem voa com o Set do Soberano.
 * Inclina o corpo nas curvas, gira na esquiva, balança parado e abaixa no pouso. A física fica em
 * {@link SovereignBoostFlight}.
 */
@Mod.EventBusSubscriber(modid = ModTek.MOD_ID, value = Dist.CLIENT)
public final class ElytraFlightPose {
    /** Velocidade na direção da mira (blocos por tick) a partir da qual o corpo deita. */
    private static final double MIN_FORWARD_SPEED = 0.35D;
    private static final float STEP_PER_TICK = 0.12F;
    private static final float PIVOT_HEIGHT = 0.9F;

    private static final Map<Player, State> STATES = new WeakHashMap<>();

    private static final class State {
        float progress;
        float previous;
        boolean applied;
        boolean headTurned;
        float savedXRot;
        float savedXRotO;
    }

    private ElytraFlightPose() {
    }

    /** 0 = em pé, 1 = totalmente deitado na pose de Elytra. */
    public static float progress(Entity entity, float partialTick) {
        State state = entity instanceof Player player ? STATES.get(player) : null;
        return state == null ? 0.0F : Mth.lerp(partialTick, state.previous, state.progress);
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !event.player.level().isClientSide) {
            return;
        }
        Player player = event.player;
        State state = STATES.computeIfAbsent(player, p -> new State());

        // O estado de voo de outros jogadores não é sincronizado: para eles vale estar no ar
        boolean airborne = player.isLocalPlayer() ? player.getAbilities().flying : !player.onGround();
        net.minecraft.world.phys.Vec3 look = player.getLookAngle();
        double forward = look.x * (player.getX() - player.xo) + look.y * (player.getY() - player.yo)
                + look.z * (player.getZ() - player.zo);
        boolean gliding = airborne
                && forward > MIN_FORWARD_SPEED
                && !player.isPassenger()
                && !player.isFallFlying()
                && SovereignArmorItem.canArmorFly(player);

        state.previous = state.progress;
        state.progress = Mth.clamp(state.progress + (gliding ? STEP_PER_TICK : -STEP_PER_TICK), 0.0F, 1.0F);

        // Pernas e braços parados, como na Elytra
        if (state.progress > 0.0F) {
            player.walkAnimation.setSpeed(player.walkAnimation.speed() * (1.0F - state.progress));
        }
    }

    /** Aplica a inclinação do corpo em voo, com a matriz nos pés do jogador; não faz nada se ele está em pé. */
    static void lean(PoseStack pose, Player player, float partial) {
        State state = STATES.get(player);
        if (state == null) {
            return;
        }
        float amount = progress(player, partial);
        FlightVisuals.State visual = FlightVisuals.state(player);
        float bank = visual.bank(partial) + visual.barrel(partial);
        if (amount <= 0.0F && Math.abs(bank) < 0.5F && visual.kneel <= 0 && !visual.flying) {
            return;
        }
        float eased = amount * amount * (3.0F - 2.0F * amount);
        float bodyYaw = Mth.rotLerp(partial, player.yBodyRotO, player.yBodyRot);
        // Durante o desenho do boneco a mira da cabeça fica trocada: vale a verdadeira
        float pitch = Mth.lerp(partial, player.xRotO, player.getXRot());
        float brake = Mth.lerp(partial, visual.previousBrake, visual.brake);
        float lower = visual.kneel > 0 ? -0.42F * Math.min(1.0F, visual.kneel / 6.0F) : 0.0F;
        // Flutuando, o corpo sobe e desce devagar
        float bob = visual.flying ? Mth.sin((player.tickCount + partial) * 0.09F) * 0.06F * (1.0F - eased) : 0.0F;
        pose.translate(0.0F, PIVOT_HEIGHT + lower + bob, 0.0F);
        pose.mulPose(Axis.YP.rotationDegrees(-bodyYaw));
        pose.mulPose(Axis.ZP.rotationDegrees(bank));
        pose.mulPose(Axis.XP.rotationDegrees(eased * (90.0F + pitch) - brake * 20.0F));
        pose.mulPose(Axis.YP.rotationDegrees(bodyYaw));
        pose.translate(0.0F, -PIVOT_HEIGHT, 0.0F);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onRenderPre(RenderPlayerEvent.Pre event) {
        Player player = event.getEntity();
        // Não deita nem posa o boneco desenhado dentro do inventário
        boolean inventory = Minecraft.getInstance().screen instanceof AbstractContainerScreen<?>;
        FlightPlayerModel.posing = !inventory && player instanceof net.minecraft.client.player.AbstractClientPlayer client
                ? client : null;
        State state = STATES.get(player);
        if (state == null) {
            return;
        }
        state.applied = false;
        state.headTurned = false;
        if (inventory) {
            return;
        }
        float partial = event.getPartialTick();
        float amount = progress(player, partial);
        FlightVisuals.State visual = FlightVisuals.state(player);
        float bank = visual.bank(partial) + visual.barrel(partial);
        if (amount <= 0.0F && Math.abs(bank) < 0.5F && visual.kneel <= 0 && !visual.flying) {
            return;
        }
        float eased = amount * amount * (3.0F - 2.0F * amount);
        float pitch = Mth.lerp(partial, player.xRotO, player.getXRot());

        PoseStack pose = event.getPoseStack();
        pose.pushPose();
        lean(pose, player, partial);
        state.applied = true;

        if (amount > 0.0F) {
            // Cabeça erguida a 45 graus, como na Elytra (restaurada logo após o desenho)
            state.savedXRot = player.getXRot();
            state.savedXRotO = player.xRotO;
            float headPitch = Mth.lerp(eased, pitch, -45.0F);
            player.setXRot(headPitch);
            player.xRotO = headPitch;
            state.headTurned = true;
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onRenderPost(RenderPlayerEvent.Post event) {
        FlightPlayerModel.posing = null;
        State state = STATES.get(event.getEntity());
        if (state == null || !state.applied) {
            return;
        }
        if (state.headTurned) {
            event.getEntity().setXRot(state.savedXRot);
            event.getEntity().xRotO = state.savedXRotO;
        }
        event.getPoseStack().popPose();
        state.applied = false;
    }
}
