package com.modtek.sovereign.event;

import com.modtek.ModTek;
import com.modtek.sovereign.energy.MetalCosts;
import com.modtek.sovereign.energy.MetalPerks;
import com.modtek.sovereign.energy.MetalReserve;
import com.modtek.sovereign.item.SovereignArmorItem;
import com.modtek.sovereign.network.MetalHeartsPacket;
import com.modtek.sovereign.network.ModNetworking;
import com.modtek.sovereign.registry.ModItems;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Com menos de seis corações, o peitoral gasta metal e completa a vida que falta, até a barra ficar cheia, com
 * corações de metal por vinte segundos. Não passa do máximo de vida: só ocupa os espaços vazios. Cada golpe
 * gasta primeiro o metal; o que sobrar some quando o tempo acaba.
 */
@Mod.EventBusSubscriber(modid = ModTek.MOD_ID)
public final class MetalHeartsServer {
    /** Vida abaixo da qual a armadura entra em ação: seis corações. */
    public static final float TRIGGER = 12.0F;

    private static final class Pool {
        float hp;
        long until;
    }

    private static final Map<UUID, Pool> POOLS = new HashMap<>();
    private static final String NEXT = "tc_metal_hearts_ready";

    private MetalHeartsServer() {
    }

    /** O metal que ainda vale: nunca mais do que falta para a vida máxima. */
    private static float effective(ServerPlayer player, Pool pool) {
        return Math.max(0.0F, Math.min(pool.hp, player.getMaxHealth() - player.getHealth()));
    }

    private static void sync(ServerPlayer player, Pool pool) {
        long left = pool == null ? 0 : Math.max(0L, pool.until - player.level().getGameTime());
        ModNetworking.sendToPlayer(player, new MetalHeartsPacket(pool == null ? 0.0F : pool.hp, (int) left));
    }

    @SubscribeEvent
    public static void onTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player) || player.tickCount % 5 != 0) {
            return;
        }
        long now = player.level().getGameTime();
        Pool active = POOLS.get(player.getUUID());
        if (active != null) {
            if (now >= active.until || active.hp <= 0.0F || !player.isAlive()) {
                POOLS.remove(player.getUUID());
                sync(player, null);
            }
            return;
        }
        // Só abaixo de seis corações de vida de verdade
        if (!player.isAlive() || player.getHealth() >= TRIGGER || player.getHealth() >= player.getMaxHealth()) {
            return;
        }
        ItemStack chest = com.modtek.surgery.BodyArmor.part(player, EquipmentSlot.CHEST);
        if (!chest.is(ModItems.SOVEREIGN_CHESTPLATE.get())
                || chest.hasTag() && chest.getTag().getBoolean(SovereignArmorItem.TAG_HIDDEN)) {
            return;
        }
        if (now < player.getPersistentData().getLong(NEXT) || !MetalReserve.spend(player, MetalCosts.METAL_HEARTS)) {
            return;
        }
        int duration = MetalPerks.heartsDuration(chest);
        player.getPersistentData().putLong(NEXT, now + duration + MetalPerks.heartsCooldown(chest));
        Pool pool = new Pool();
        // Completa exatamente o que falta para a barra cheia
        pool.hp = player.getMaxHealth() - player.getHealth();
        pool.until = now + duration;
        POOLS.put(player.getUUID(), pool);
        if (MetalPerks.heartsFireproof(chest)) {
            player.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, duration, 0, true, false, false));
        }
        sync(player, pool);
        player.level().playSound(null, player.blockPosition(), com.modtek.sovereign.registry.ModSounds.IMPACT_METAL.get(), SoundSource.PLAYERS, 1.0F, 0.8F);
        player.level().playSound(null, player.blockPosition(), com.modtek.sovereign.registry.ModSounds.ENERGY_PULSE.get(), SoundSource.PLAYERS, 1.0F, 1.3F);
        com.modtek.sovereign.network.ModNetworking.sendToTracking(player, new com.modtek.sovereign.network.ModNetworking.FxPacket(
                com.modtek.sovereign.network.ModNetworking.FxPacket.MOTES, player.getX(), player.getY() + 1.3D, player.getZ(), 0.35D, 0.5D, 0.35D, 0xE8F6FF, 24));
    }

    /** Depois da armadura e antes do núcleo de emergência: o metal absorve o golpe primeiro. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onDamage(LivingDamageEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        Pool pool = POOLS.get(player.getUUID());
        if (pool == null) {
            return;
        }
        float take = Math.min(effective(player, pool), event.getAmount());
        if (take <= 0.0F) {
            return;
        }
        pool.hp -= take;
        event.setAmount(event.getAmount() - take);
        sync(player, pool);
        player.level().playSound(null, player.blockPosition(), com.modtek.sovereign.registry.ModSounds.IMPACT_METAL.get(), SoundSource.PLAYERS, 0.35F, 1.7F);
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        POOLS.remove(event.getEntity().getUUID());
    }
}
