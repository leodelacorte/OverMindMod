package com.modtek.robotics;

import com.modtek.sovereign.energy.ForgedMetal;
import com.modtek.sovereign.energy.MetalCosts;
import com.modtek.sovereign.energy.MetalReserve;
import com.modtek.sovereign.item.SovereignArmorItem;
import com.modtek.sovereign.item.SovereignDamage;
import com.modtek.surgery.BodyArmor;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import javax.annotation.Nullable;

/** A conta do reparo com metal: o que falta na armadura (ou no corpo robotico) e como cada unidade de metal e gasta. */
public final class MetalRepair {
    /** Unidades de metal por ponto de vida do corpo robotico. */
    public static final float PER_HEALTH = 8;

    private MetalRepair() {}

    /** Metal que esta armadura (ou corpo) pede, ou null se nao ha o que consertar com metal. */
    @Nullable
    public static ForgedMetal wants(Player p) {
        ItemStack chest = BodyArmor.part(p, EquipmentSlot.CHEST);
        if (chest.getItem() instanceof SovereignArmorItem) return ForgedMetal.of(chest).refill();
        for (ItemStack s : BodyArmor.parts(p)) if (s.getItem() instanceof SovereignArmorItem) return ForgedMetal.of(s).refill();
        return null;
    }

    /** Fracao dos buracos ainda abertos (0..1), da pior peca. */
    public static float holes(Player p) {
        long left = 0;
        for (ItemStack s : BodyArmor.parts(p))
            if (s.getItem() instanceof SovereignArmorItem && SovereignDamage.isDamaged(s, p.level())) left = Math.max(left, s.getTag().getLong(SovereignDamage.TAG_DAMAGED_UNTIL) - p.level().getGameTime());
        return Mth.clamp(left / (float) SovereignDamage.REPAIR_TICKS, 0, 1);
    }

    private static float reserveMissing(Player p) {
        ItemStack chest = BodyArmor.part(p, EquipmentSlot.CHEST);
        return chest.is(com.modtek.sovereign.registry.ModItems.SOVEREIGN_CHESTPLATE.get()) ? MetalReserve.MAX - MetalReserve.get(chest) : 0;
    }

    /** Quantas unidades de metal deixam tudo como novo. */
    public static float need(Player p) {
        float n = reserveMissing(p) + holes(p) * MetalReserve.cost(p, MetalCosts.CLOSE_HOLES);
        for (ItemStack s : BodyArmor.parts(p)) if (s.getItem() instanceof SovereignArmorItem && s.isDamaged()) n += s.getDamageValue() * MetalReserve.cost(p, MetalCosts.PER_DURABILITY);
        if (BodyArmor.isBody(p)) n += Math.max(0, p.getMaxHealth() - p.getHealth()) * PER_HEALTH;
        return n;
    }

    /** O mesmo, para um corpo sem jogador dentro. Liga diferente da do tanque so conserta a vida. */
    public static float need(AiAndroidEntity b, ForgedMetal tank) {
        return (b.getMaxHealth() - b.getHealth()) * PER_HEALTH + (b.metalKind().refill() == tank ? (1 - b.metal()) * MetalReserve.MAX : 0);
    }

    /** Gasta ate {@code budget} unidades: vida do corpo, buracos, desgaste e por fim a reserva. Devolve quanto gastou. */
    public static float step(Player p, float budget) {
        float left = budget;
        if (BodyArmor.isBody(p)) {
            float hp = Math.min(p.getMaxHealth() - p.getHealth(), left / PER_HEALTH);
            if (hp > 0) {
                p.setHealth(p.getHealth() + hp);
                left -= hp * PER_HEALTH;
            }
        }
        float holes = holes(p), all = MetalReserve.cost(p, MetalCosts.CLOSE_HOLES);
        if (holes > 0) {
            float part = Math.min(holes, left / all);
            long ticks = Mth.ceil(part * SovereignDamage.REPAIR_TICKS);
            for (ItemStack s : BodyArmor.parts(p))
                if (s.getItem() instanceof SovereignArmorItem && SovereignDamage.isDamaged(s, p.level())) s.getTag().putLong(SovereignDamage.TAG_DAMAGED_UNTIL, Math.max(0, s.getTag().getLong(SovereignDamage.TAG_DAMAGED_UNTIL) - ticks));
            left -= part * all;
        }
        float each = MetalReserve.cost(p, MetalCosts.PER_DURABILITY);
        for (ItemStack s : BodyArmor.parts(p)) {
            if (!(s.getItem() instanceof SovereignArmorItem) || !s.isDamaged()) continue;
            int points = Math.min(s.getDamageValue(), (int) (left / each));
            if (points <= 0) return budget - left;                                        // junta mais metal antes de passar para a reserva
            s.setDamageValue(s.getDamageValue() - points);
            left -= points * each;
        }
        float fill = Math.min(reserveMissing(p), left);
        if (fill > 0) {
            ItemStack chest = BodyArmor.part(p, EquipmentSlot.CHEST);
            MetalReserve.set(chest, MetalReserve.get(chest) + fill);
            left -= fill;
        }
        return budget - Math.max(0, left);
    }
}
