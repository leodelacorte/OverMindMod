package com.modtek.core.logistics;

import java.util.List;

import com.modtek.ModTek;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.Nullable;

/** As etapas da montagem em linha: a peca que vem na esteira recebe {@code count} de {@code part} e vira {@code result}. */
public final class LineRecipes {
    public record Step(String base, String part, int count, String result) {
        public Item baseItem() { return item(base); }
        public Item partItem() { return item(part); }
        public ItemStack output() { return new ItemStack(item(result)); }
    }

    /** Grupo Motor: chapa, bobinas, eixo, rolamentos. */
    public static final List<Step> ALL = List.of(
            new Step("steel_plate", "coil_magnet", 2, "motor_stator"),
            new Step("motor_stator", "precision_shaft", 1, "motor_rotor"),
            new Step("motor_rotor", "bearing_ring", 2, "drive_motor"));

    private LineRecipes() {}

    private static Item item(String id) { return ForgeRegistries.ITEMS.getValue(ModTek.id(id)); }

    public static boolean isPart(ItemStack s) { return ALL.stream().anyMatch(r -> s.is(r.partItem())); }

    /** A etapa que esta peca faz numa bancada abastecida com {@code part}. */
    @Nullable
    public static Step find(ItemStack base, ItemStack part) {
        if (base.isEmpty() || part.isEmpty()) return null;
        for (Step r : ALL) if (base.is(r.baseItem()) && part.is(r.partItem())) return r;
        return null;
    }
}
