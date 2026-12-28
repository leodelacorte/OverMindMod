package com.modtek.sovereign.event;

import com.modtek.ModTek;
import com.modtek.sovereign.energy.MetalCosts;
import com.modtek.sovereign.energy.MetalReserve;
import com.modtek.sovereign.item.SovereignArmorItem;
import com.modtek.sovereign.item.SovereignDamage;
import com.modtek.sovereign.registry.ModItems;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** A sobrecarga (onda de metal que empurra e fere) e o reparo em campo (o metal escorre e fecha as avarias). */
@Mod.EventBusSubscriber(modid = ModTek.MOD_ID)
public final class PerkActions {
    private static final int OVERLOAD_COOLDOWN = 400;
    private static final double OVERLOAD_RADIUS = 5.5D;
    private static final int REPAIR_TICKS = 70;
    private static final String OVERLOAD_READY = "tc_overload_ready";
    private static final Map<UUID, Integer> REPAIRING = new HashMap<>();

    private PerkActions() {
    }

    private static boolean wearing(ServerPlayer player) {
        ItemStack chest = com.modtek.surgery.BodyArmor.part(player, EquipmentSlot.CHEST);
        return chest.is(ModItems.SOVEREIGN_CHESTPLATE.get()) && !(chest.hasTag() && chest.getTag().getBoolean(SovereignArmorItem.TAG_HIDDEN));
    }

    private static void tell(ServerPlayer player, Component text) {
        player.displayClientMessage(text, true);
    }

    public static void overload(ServerPlayer player) {
        if (!wearing(player)) {
            return;
        }
        long now = player.level().getGameTime();
        long ready = player.getPersistentData().getLong(OVERLOAD_READY);
        if (now < ready) {
            tell(player, Component.translatable("message.modtek.perk.cooling", (ready - now) / 20 + 1));
            return;
        }
        if (!MetalReserve.spend(player, MetalCosts.OVERLOAD)) {
            tell(player, Component.translatable("message.modtek.perk.no_metal"));
            return;
        }
        player.getPersistentData().putLong(OVERLOAD_READY, now + OVERLOAD_COOLDOWN);
        ServerLevel level = player.serverLevel();
        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(OVERLOAD_RADIUS),
                e -> com.modtek.sovereign.artillery.ArtilleryServer.canHit(player, e) && e.distanceToSqr(player) <= OVERLOAD_RADIUS * OVERLOAD_RADIUS)) {
            Vec3 away = target.position().subtract(player.position()).multiply(1.0D, 0.0D, 1.0D);
            away = away.lengthSqr() < 1.0E-4D ? new Vec3(0.0D, 0.0D, 1.0D) : away.normalize();
            target.hurt(player.damageSources().playerAttack(player), 8.0F);
            target.setDeltaMovement(away.x * 1.7D, 0.55D, away.z * 1.7D);
            target.hurtMarked = true;
        }
        // Três anéis de metal saindo do peito
        com.modtek.sovereign.network.ModNetworking.sendToTracking(player, new com.modtek.sovereign.network.ModNetworking.FxPacket(
                com.modtek.sovereign.network.ModNetworking.FxPacket.SHOCK, player.getX(), player.getY(), player.getZ(), 0, 0, 0, 0xBFE6FF, 0));
        level.playSound(null, player.blockPosition(), com.modtek.sovereign.registry.ModSounds.IMPACT_HEAVY.get(), SoundSource.PLAYERS, 0.8F, 1.5F);
        level.playSound(null, player.blockPosition(), com.modtek.sovereign.registry.ModSounds.ENERGY_PULSE.get(), SoundSource.PLAYERS, 1.2F, 0.5F);
    }

    public static void startRepair(ServerPlayer player) {
        if (!wearing(player) || REPAIRING.containsKey(player.getUUID())) {
            return;
        }
        boolean needs = false;
        for (ItemStack piece : com.modtek.surgery.BodyArmor.parts(player)) {
            needs |= piece.getItem() instanceof SovereignArmorItem && (piece.isDamaged() || SovereignDamage.isDamaged(piece, player.level()));
        }
        if (!needs) {
            tell(player, Component.translatable(com.modtek.surgery.BodyArmor.isBody(player) ? "message.modtek.perk.body_fine" : "message.modtek.perk.armor_fine"));
            return;
        }
        if (MetalReserve.fraction(player) < 0.1F) {
            tell(player, Component.translatable("message.modtek.perk.no_metal_repair"));
            return;
        }
        REPAIRING.put(player.getUUID(), REPAIR_TICKS);
        player.level().playSound(null, player.blockPosition(), com.modtek.sovereign.registry.ModSounds.LIQUID_POUR.get(), SoundSource.PLAYERS, 0.5F, 1.5F);
    }

    @SubscribeEvent
    public static void onTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)) {
            return;
        }
        Integer left = REPAIRING.get(player.getUUID());
        if (left == null) {
            return;
        }
        if (left <= 0 || !wearing(player) || !player.isAlive()) {
            REPAIRING.remove(player.getUUID());
            return;
        }
        REPAIRING.put(player.getUUID(), left - 1);
        ServerLevel level = player.serverLevel();
        // O metal escorre em espiral do peito até os pés, passando por todo o corpo
        double t = (REPAIR_TICKS - left) / (double) REPAIR_TICKS;
        for (int s = 0; s < 2; s++) {
            double a = t * 17.0D + s * Math.PI;
            double y = player.getY() + 1.8D - 1.7D * ((t * 3.0D) % 1.0D);
            com.modtek.sovereign.network.ModNetworking.sendToTracking(player, new com.modtek.sovereign.network.ModNetworking.FxPacket(
                    com.modtek.sovereign.network.ModNetworking.FxPacket.MOTES, player.getX() + Math.cos(a) * 0.45D, y, player.getZ() + Math.sin(a) * 0.45D,
                    0.02D, 0.02D, 0.02D, 0xE8F6FF, 1));
        }
        ItemStack chest = com.modtek.surgery.BodyArmor.part(player, EquipmentSlot.CHEST);
        for (ItemStack piece : com.modtek.surgery.BodyArmor.parts(player)) {
            if (!(piece.getItem() instanceof SovereignArmorItem)) {
                continue;
            }
            if (SovereignDamage.isDamaged(piece, level) && left % 10 == 0 && MetalReserve.spend(player, MetalCosts.CLOSE_HOLES / 7.0F)) {
                // Fecha a avaria aos poucos: cada pulso adianta o relógio de reparo
                piece.getOrCreateTag().putLong(SovereignDamage.TAG_DAMAGED_UNTIL,
                        Math.max(0L, piece.getTag().getLong(SovereignDamage.TAG_DAMAGED_UNTIL) - SovereignDamage.REPAIR_TICKS / 7));
            }
            if (piece.isDamaged()) {
                int points = Math.min(Math.min(6, piece.getDamageValue()),
                        (int) (MetalReserve.get(chest) / MetalReserve.cost(player, MetalCosts.PER_DURABILITY)));
                if (points > 0) {
                    MetalReserve.drain(player, points * MetalCosts.PER_DURABILITY);
                    piece.setDamageValue(piece.getDamageValue() - points);
                }
            }
        }
        if (left % 14 == 0) {
            level.playSound(null, player.blockPosition(), com.modtek.sovereign.registry.ModSounds.LIQUID_POUR.get(), SoundSource.PLAYERS, 0.4F, 1.4F);
        }
    }
}
