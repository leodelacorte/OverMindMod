package com.modtek.colony;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;

/** Peso de um item, em kg, pelo nome e pelo tipo. */
public final class Weights {
    private Weights() {}

    public static double of(ItemStack s) {
        String id = BuiltInRegistries.ITEM.getKey(s.getItem()).getPath();
        switch (id) {
            case "drive_motor": return 12;
            case "motor_rotor": return 10;
            case "motor_stator": return 6;
            case "coil_magnet": return 3;
            case "circuit_die": return .3;
            case "control_board": return 2;
            case "speed_upgrade", "efficiency_upgrade", "range_upgrade": return 3;
            case "precision_shaft": return 1.5;
            case "bearing_ring", "redstone", "sugar": return .5;
            default: break;
        }
        if (id.contains("screw") || id.endsWith("_pin") || id.endsWith("_nugget")) return .2;
        if (id.endsWith("_ingot") || id.endsWith("_plate")) return 2;
        if (s.getItem() instanceof net.minecraft.world.item.ItemNameBlockItem) return .2;           // semente, cenoura, barbante
        return s.getItem() instanceof BlockItem b && b.getBlock().defaultBlockState().canOcclude() ? 18 : 1;        // planta e tocha sao leves
    }

    /** Quantas unidades cabem nesta carga. */
    public static int fits(AntSpec ant, ItemStack s) {
        return s.isEmpty() ? 0 : (int) Math.min(64, Math.floor(ant.capacity() / of(s) + 1e-6));
    }
}
