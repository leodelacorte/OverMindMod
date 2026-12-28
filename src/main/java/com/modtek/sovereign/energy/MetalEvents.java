package com.modtek.sovereign.energy;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.modtek.ModTek;
import com.modtek.sovereign.item.SovereignArmorItem;
import com.modtek.sovereign.item.SovereignDamage;
import com.modtek.sovereign.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Consumo do metal líquido no voo e na regeneração, avisos e o comando de teste. A reposição é feita na Forja. */
@Mod.EventBusSubscriber(modid = ModTek.MOD_ID)
public final class MetalEvents {
    private static final int PERIOD = 10;
    private static final double TURBO_SPEED = 1.35D;
    private static final int[] WARNINGS = {50, 30, 15, 0};

    private static final Map<UUID, Vec3> LAST_POSITION = new HashMap<>();
    private static final Map<UUID, Float> LAST_SEEN = new HashMap<>();

    private MetalEvents() {
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)
                || player.tickCount % PERIOD != 0) {
            return;
        }
        ItemStack chest = com.modtek.surgery.BodyArmor.part(player, EquipmentSlot.CHEST);
        Vec3 previous = LAST_POSITION.put(player.getUUID(), player.position());
        if (!chest.is(ModItems.SOVEREIGN_CHESTPLATE.get())) {
            LAST_SEEN.remove(player.getUUID());
            return;
        }
        if (!player.isSpectator()) {
            boolean hidden = chest.hasTag() && chest.getTag().getBoolean(SovereignArmorItem.TAG_HIDDEN);
            if (player.getAbilities().flying && !hidden && SovereignArmorItem.hasFullSet(player)) {
                double speed = previous == null ? 0.0D : previous.distanceTo(player.position()) / PERIOD;
                MetalReserve.drain(player, speed > TURBO_SPEED && speed < 8.0D ? MetalCosts.TURBO : MetalCosts.FLIGHT);
            }
            regenerate(player);
        }
        warn(player, MetalReserve.get(chest));
    }

    /** A armadura se refaz com o próprio metal: sem reserva, os estragos ficam. */
    private static void regenerate(ServerPlayer player) {
        // Buracos de colisão só se fecham pagando; sem metal, o reparo fica parado onde está
        boolean holes = false;
        for (ItemStack piece : com.modtek.surgery.BodyArmor.parts(player)) {
            holes |= piece.getItem() instanceof SovereignArmorItem && SovereignDamage.isDamaged(piece, player.level());
        }
        if (holes && !MetalReserve.spend(player, MetalCosts.CLOSE_HOLES * PERIOD / SovereignDamage.REPAIR_TICKS)) {
            for (ItemStack piece : com.modtek.surgery.BodyArmor.parts(player)) {
                if (piece.getItem() instanceof SovereignArmorItem && SovereignDamage.isDamaged(piece, player.level())) {
                    piece.getOrCreateTag().putLong(SovereignDamage.TAG_DAMAGED_UNTIL,
                            piece.getTag().getLong(SovereignDamage.TAG_DAMAGED_UNTIL) + PERIOD);
                }
            }
        }
        // Desgaste dos golpes: cada peça recupera um pouco por vez
        ItemStack chest = com.modtek.surgery.BodyArmor.part(player, EquipmentSlot.CHEST);
        for (ItemStack piece : com.modtek.surgery.BodyArmor.parts(player)) {
            if (!(piece.getItem() instanceof SovereignArmorItem) || !piece.isDamaged()) {
                continue;
            }
            int points = Math.min(Math.min(MetalCosts.DURABILITY_STEP, piece.getDamageValue()),
                    (int) (MetalReserve.get(chest) / MetalReserve.cost(player, MetalCosts.PER_DURABILITY)));
            if (points > 0) {
                MetalReserve.drain(player, points * MetalCosts.PER_DURABILITY);
                piece.setDamageValue(piece.getDamageValue() - points);
            }
        }
    }

    private static void warn(ServerPlayer player, float reserve) {
        float percent = reserve / MetalReserve.MAX * 100.0F;
        Float before = LAST_SEEN.put(player.getUUID(), percent);
        if (before == null) {
            return;
        }
        for (int i = WARNINGS.length - 1; i >= 0; i--) {
            int level = WARNINGS[i];
            if (before > level && percent <= level) {
                String who = com.modtek.surgery.BodyArmor.isBody(player) ? "body" : "armor";
                player.displayClientMessage(Component.translatable("message.modtek.metal." + who + (level == 0 ? ".empty" : ".low"), level)
                        .withStyle(level <= 15 ? ChatFormatting.RED : ChatFormatting.GOLD), true);
                player.level().playSound(null, player.blockPosition(), com.modtek.sovereign.registry.ModSounds.LIQUID_HISS.get(),
                        SoundSource.PLAYERS, 0.6F, level <= 15 ? 0.7F : 1.1F);
                return;
            }
        }
    }

    /** /technocosmos metal 0-100: ajusta a reserva para testar (precisa de permissão de operador). */
    @SubscribeEvent
    public static void onCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("modtek")
                .requires(source -> source.hasPermission(2))
                .then(Commands.literal("metal")
                        .then(Commands.argument("porcento", IntegerArgumentType.integer(0, 100)).executes(context -> {
                            ServerPlayer player = context.getSource().getPlayerOrException();
                            ItemStack chest = com.modtek.surgery.BodyArmor.part(player, EquipmentSlot.CHEST);
                            if (!chest.is(ModItems.SOVEREIGN_CHESTPLATE.get())) {
                                context.getSource().sendFailure(Component.translatable("text.modtek.metal_events.1"));
                                return 0;
                            }
                            int percent = IntegerArgumentType.getInteger(context, "porcento");
                            MetalReserve.set(chest, MetalReserve.MAX * percent / 100.0F);
                            context.getSource().sendSuccess(() -> Component.translatable("text.modtek.metal_events.2", percent), false);
                            return percent;
                        }))));
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        LAST_POSITION.remove(event.getEntity().getUUID());
        LAST_SEEN.remove(event.getEntity().getUUID());
    }
}
