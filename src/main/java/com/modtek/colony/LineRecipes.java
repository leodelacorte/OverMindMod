package com.modtek.colony;

import java.util.List;

import com.modtek.ModTek;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.Nullable;

/** As etapas de montagem da colonia: a peca base recebe {@code count} de {@code part} e vira {@code result}. */
public final class LineRecipes {
    public record Step(String base, String part, int count, String result) {
        public Item baseItem() { return item(base); }
        public Item partItem() { return item(part); }
        public Item resultItem() { return item(result); }
        public ItemStack output() { return new ItemStack(resultItem()); }
    }

    /** Motor de Acionamento: chapa, bobinas, eixo, rolamentos. */
    public static final List<Step> ALL = List.of(
            new Step("steel_plate", "coil_magnet", 2, "motor_stator"),
            new Step("motor_stator", "precision_shaft", 1, "motor_rotor"),
            new Step("motor_rotor", "bearing_ring", 2, "drive_motor"));

    private LineRecipes() {}

    private static Item item(String id) { return ForgeRegistries.ITEMS.getValue(ModTek.id(id)); }

    /** A etapa que usa esta peca de encaixe. */
    @Nullable
    public static Step byPart(ItemStack part) {
        for (Step r : ALL) if (part.is(r.partItem())) return r;
        return null;
    }
}
