package com.modtek.sovereign.energy;

import com.modtek.sovereign.item.SovereignArmorItem;
import com.modtek.sovereign.registry.ModItems;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

/**
 * Reserva de metal líquido: o combustível da armadura, guardado no peitoral. Voar, atirar e consertar
 * gastam metal, e a armadura vai se desfazendo conforme a reserva baixa. Só a Forja repõe, com o
 * mesmo metal em que o peitoral foi forjado.
 */
public final class MetalReserve {
    public static final String TAG = "LiquidMetal";
    public static final float MAX = 1000.0F;

    private MetalReserve() {
    }

    /** Peitoral sem registro vem cheio. */
    public static float get(ItemStack chest) {
        if (!chest.hasTag() || !chest.getTag().contains(TAG)) {
            return MAX;
        }
        return Math.max(0.0F, Math.min(MAX, chest.getTag().getFloat(TAG)));
    }

    public static void set(ItemStack chest, float amount) {
        chest.getOrCreateTag().putFloat(TAG, Math.max(0.0F, Math.min(MAX, amount)));
    }

    /** Fração de 0 a 1 de quem veste; 1 para quem não usa o peitoral do Soberano. */
    public static float fraction(LivingEntity wearer) {
        if (wearer instanceof com.modtek.robotics.AiAndroidEntity body) return body.metal();
        ItemStack chest = com.modtek.surgery.BodyArmor.part(wearer, EquipmentSlot.CHEST);
        return chest.is(ModItems.SOVEREIGN_CHESTPLATE.get()) ? get(chest) / MAX : 1.0F;
    }

    /** Consumo da armadura vestida: a média da pureza das peças (1 = ferro). */
    public static float thirst(LivingEntity wearer) {
        float total = 0.0F;
        int pieces = 0;
        for (ItemStack piece : com.modtek.surgery.BodyArmor.parts(wearer)) {
            if (piece.getItem() instanceof SovereignArmorItem) {
                total += ForgedMetal.of(piece).thirst();
                pieces++;
            }
        }
        return pieces == 0 ? 1.0F : total / pieces;
    }

    /** Quanto algo custa para quem veste, já contados o ajuste geral e a pureza. */
    public static float cost(LivingEntity wearer, float base) {
        return base * MetalCosts.SCALE * thirst(wearer);
    }

    /** Gasta se houver o bastante. Vale também no criativo. */
    public static boolean spend(ServerPlayer player, float base) {
        float amount = cost(player, base);
        ItemStack chest = com.modtek.surgery.BodyArmor.part(player, EquipmentSlot.CHEST);
        if (!chest.is(ModItems.SOVEREIGN_CHESTPLATE.get())) {
            return false;
        }
        float have = get(chest);
        if (have < amount) {
            return false;
        }
        set(chest, have - amount);
        return true;
    }

    /** Gasta o que der, sem exigir o total (manobras, impactos e proteções). */
    public static void drain(ServerPlayer player, float base) {
        float amount = cost(player, base);
        ItemStack chest = com.modtek.surgery.BodyArmor.part(player, EquipmentSlot.CHEST);
        if (chest.is(ModItems.SOVEREIGN_CHESTPLATE.get())) {
            set(chest, get(chest) - amount);
        }
    }
}
