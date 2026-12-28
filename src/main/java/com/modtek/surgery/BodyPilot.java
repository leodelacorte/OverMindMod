package com.modtek.surgery;

import com.modtek.ModTek;
import com.modtek.robotics.AiAndroidEntity;
import com.modtek.robotics.MineJob;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetCameraPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import javax.annotation.Nullable;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * A IA assume o corpo em que o jogador esta: o corpo volta ao mundo dirigido por ela e o jogador assiste pelos olhos dele.
 * Shift devolve o controle na hora. Terminado o trabalho, o controle volta sozinho, com o que ela pegou na mochila.
 */
@Mod.EventBusSubscriber(modid = ModTek.MOD_ID)
public final class BodyPilot {
    private static final String KEY = "ModTekPilot";
    /** Ticks desde que a IA assumiu; a camera so gruda depois que o cliente recebeu o corpo. */
    private static final Map<UUID, Integer> AGE = new ConcurrentHashMap<>();
    private static final int CAMERA_AT = 5;

    private BodyPilot() {}

    public static boolean active(ServerPlayer p) { return p.getPersistentData().contains(KEY); }

    /** O corpo que a IA dirige para este jogador, se estiver carregado. */
    @Nullable
    public static AiAndroidEntity body(ServerPlayer p) {
        return active(p) && p.serverLevel().getEntity(p.getPersistentData().getCompound(KEY).getUUID("Bot")) instanceof AiAndroidEntity b ? b : null;
    }

    /** A IA assume. O jogador precisa estar no corpo robotico. */
    @Nullable
    public static AiAndroidEntity start(ServerPlayer p) {
        if (active(p)) return body(p);
        if (!PlayerBodyState.isSynthetic(p) || !p.isAlive() || p.isSpectator()) return null;
        p.stopRiding();
        BodyForms.end(p, false);
        AiAndroidEntity bot = BodyUnit.build(p, p.level());
        bot.setHealth(Math.max(1f, p.getHealth() / p.getMaxHealth() * bot.getMaxHealth()));
        bot.moveTo(p.getX(), p.getY(), p.getZ(), p.getYRot(), 0);
        bot.setYHeadRot(p.getYRot());
        bot.setPilot(p.getUUID());
        bot.setMode(AiAndroidEntity.MODE_GUARD);
        CompoundTag t = new CompoundTag();
        t.putUUID("Bot", bot.getUUID());
        t.putInt("Mode", p.gameMode.getGameModeForPlayer().getId());
        p.getPersistentData().put(KEY, t);
        AGE.put(p.getUUID(), 0);
        p.closeContainer();
        p.setGameMode(GameType.SPECTATOR);
        p.serverLevel().addFreshEntity(bot);
        return bot;
    }

    /** O jogador reassume o corpo onde ele estiver. */
    public static void stop(ServerPlayer p, @Nullable Component why) {
        if (!active(p)) return;
        AiAndroidEntity bot = body(p);
        CompoundTag t = p.getPersistentData().getCompound(KEY);
        p.getPersistentData().remove(KEY);
        AGE.remove(p.getUUID());
        p.setCamera(p);
        var night = p.getEffect(net.minecraft.world.effect.MobEffects.NIGHT_VISION);
        if (night != null && night.isAmbient()) p.removeEffect(net.minecraft.world.effect.MobEffects.NIGHT_VISION);
        p.setGameMode(GameType.byId(t.getInt("Mode")));
        if (bot != null) {
            float hp = bot.getHealth() / bot.getMaxHealth();
            p.moveTo(bot.getX(), bot.getY(), bot.getZ(), bot.getYRot(), 0);
            p.teleportTo(p.serverLevel(), bot.getX(), bot.getY(), bot.getZ(), bot.getYRot(), 0);
            p.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
            p.fallDistance = 0;
            for (int i = 0; i < bot.backpack().getContainerSize(); i++) {                       // o que pegou vai para a mao de quem assume
                ItemStack s = bot.backpack().getItem(i);
                if (s.isEmpty()) continue;
                p.getInventory().add(s);
                bot.backpack().setItem(i, s.isEmpty() ? ItemStack.EMPTY : s);
            }
            BodyUnit.store(p, bot);
            p.setHealth(Math.max(1f, hp * p.getMaxHealth()));
            bot.discard();
        }
        PlayerBodyState.sync(p);
        if (why != null) p.displayClientMessage(why, false);
    }

    /** O corpo foi destruido com a mente dentro: vale como a morte do jogador nesse corpo. */
    public static boolean onDeath(AiAndroidEntity bot) {
        if (bot.pilot() == null || !(bot.level().getPlayerByUUID(bot.pilot()) instanceof ServerPlayer p) || body(p) != bot) return false;
        stop(p, Component.translatable("ai.modtek.pilot.destroyed").withStyle(ChatFormatting.RED));
        if (!Reserve.wake(p)) p.kill();
        return true;
    }

    /** Este corpo ainda e o que a IA dirige? Um que sobrou de uma queda do servidor nao pode virar copia. */
    public static boolean stale(AiAndroidEntity bot) {
        return bot.pilot() != null && bot.level().getPlayerByUUID(bot.pilot()) instanceof ServerPlayer p
                && !(active(p) && p.getPersistentData().getCompound(KEY).getUUID("Bot").equals(bot.getUUID()));
    }

    @SubscribeEvent
    public static void onTick(TickEvent.PlayerTickEvent e) {
        if (e.phase == TickEvent.Phase.END && e.player instanceof ServerPlayer p && PlayerBodyState.isSynthetic(p) && p.isAlive()) {
            if (active(p)) tick(p);
            else if (p.tickCount % 20 == 0 && !p.isSpectator()) BodyMind.second(p);
        }
    }

    public static void tick(ServerPlayer p) {
        int age = AGE.merge(p.getUUID(), 1, Integer::sum);
        AiAndroidEntity bot = body(p);
        if (bot == null) {                                                                      // ainda carregando (voltou depois de uma queda)
            if (age > 200) stop(p, Component.translatable("ai.modtek.pilot.lost").withStyle(ChatFormatting.GOLD));
            return;
        }
        if (age == CAMERA_AT) p.setCamera(bot);
        if (age == 20 && p.getCamera() == bot) p.connection.send(new ClientboundSetCameraPacket(bot));
        Entity cam = p.getCamera();
        if (age > CAMERA_AT && cam != bot) {
            stop(p, Component.translatable("ai.modtek.pilot.back").withStyle(ChatFormatting.AQUA));
            return;
        }
        if (age % 40 == 0 || age == CAMERA_AT) {                                                // visao noturna para assistir debaixo da terra
            var now = p.getEffect(net.minecraft.world.effect.MobEffects.NIGHT_VISION);
            if (now == null || now.isAmbient()) p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.NIGHT_VISION, 300, 0, true, false, false));
        }
        if (bot.energy() <= 0) {
            stop(p, Component.translatable("ai.modtek.pilot.empty").withStyle(ChatFormatting.GOLD));
            return;
        }
        if (age % 10 == 0) p.displayClientMessage(Component.literal("").append(status(bot)).append("  ").append(Component.translatable("ai.modtek.pilot.hint")).withStyle(bot.personality().chatColor), true);
    }

    private static Component status(AiAndroidEntity bot) {
        MineJob j = bot.job();
        Component what = bot.task() != null ? bot.task().progress() : j == null ? Component.translatable("gui.modtek.android.mode." + bot.mode())
                : Component.translatable(j.phase() == MineJob.Phase.RETURN ? "ai.modtek.pilot.returning" : "ai.modtek.pilot.mining", j.ore.label(), j.got(), j.wanted, bot.blockPosition().getY());
        return Component.translatable("ai.modtek.pilot.status", what, RobotBody.percent(bot.energy(), bot.maxEnergy()), Math.round(bot.getHealth() * 100 / bot.getMaxHealth()));
    }

    // ------------------------------------------------------------------ sair, voltar, cair
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) stop(p, null);
    }

    @SubscribeEvent
    public static void onStopping(ServerStoppingEvent e) {
        for (ServerPlayer p : e.getServer().getPlayerList().getPlayers()) stop(p, null);
    }

    /** Servidor caiu no meio: espera o corpo carregar e devolve o controle. */
    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && active(p)) AGE.put(p.getUUID(), CAMERA_AT);
    }
}
