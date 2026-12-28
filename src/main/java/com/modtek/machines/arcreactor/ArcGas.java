package com.modtek.machines.arcreactor;

import com.modtek.core.ModItems;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * Gas nobre do Reator de Arco: define potencia, calor, tensao do arco e a cor dos raios.
 * Entra por capsula (slot ou funil na Entrada de Gas) ou por fluido de outro mod com o nome do gas.
 */
public enum ArcGas {
    NONE(0, 0f, 0f, 0xFFFFFF),
    /** Argonio: raios azul-violeta claros, calor baixo. */
    ARGON(10_000, 0.6f, 12f, 0xAA8CFF),
    /** Neonio: raios ambar/laranja, calor medio. */
    NEON(18_000, 1.0f, 18f, 0xFFA028),
    /** Xenonio: raios branco-ciano intensos, calor alto. */
    XENON(32_000, 1.6f, 26f, 0xC8F5FF);

    public final int baseOutput;
    /** Graus C por tick que o arco joga no vidro. */
    public final float heat;
    /** Tensao do arco em kV (x1,4 em Alta Tensao). */
    public final float kv;
    public final int color;

    ArcGas(int baseOutput, float heat, float kv, int color) {
        this.baseOutput = baseOutput;
        this.heat = heat;
        this.kv = kv;
        this.color = color;
    }

    public static ArcGas byId(int id) {
        ArcGas[] v = values();
        return id >= 0 && id < v.length ? v[id] : NONE;
    }

    public static ArcGas of(ItemStack stack) {
        if (stack.is(ModItems.ARGON_CANISTER.get())) return ARGON;
        if (stack.is(ModItems.NEON_CANISTER.get())) return NEON;
        if (stack.is(ModItems.NOBLE_GAS_CANISTER.get())) return XENON;
        return NONE;
    }

    public static ArcGas of(Fluid fluid) {
        ResourceLocation id = ForgeRegistries.FLUIDS.getKey(fluid);
        if (id == null) return NONE;
        String p = id.getPath();
        if (p.contains("argon")) return ARGON;
        if (p.contains("neon")) return NEON;
        if (p.contains("xenon")) return XENON;
        return NONE;
    }
}
