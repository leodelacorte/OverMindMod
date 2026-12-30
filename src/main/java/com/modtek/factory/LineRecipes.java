package com.modtek.factory;

import java.util.List;

import com.modtek.ModTek;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.Nullable;

/** As etapas de montagem da linha de fabrica: a peca base recebe {@code count} de {@code part} e vira {@code result}. */
public final class LineRecipes {
    public record Step(String base, String part, int count, String result) {
        public Item baseItem() { return item(base); }
        public Item partItem() { return item(part); }
        public Item resultItem() { return item(result); }
        public ItemStack output() { return new ItemStack(resultItem()); }
    }

    /** Quem produz vem antes de quem consome: a IA conta a demanda de tras para frente. So acrescentar no fim. */
    public static final List<Step> ALL = List.of(
            new Step("steel_plate", "coil_magnet", 2, "motor_stator"),
            new Step("motor_stator", "precision_shaft", 1, "motor_rotor"),
            new Step("motor_rotor", "bearing_ring", 2, "drive_motor"),
            new Step("brass_plate", "circuit_die", 2, "control_board"),
            new Step("control_board", "minecraft:sugar", 2, "speed_upgrade"),
            new Step("control_board", "minecraft:amethyst_shard", 2, "efficiency_upgrade"),
            new Step("control_board", "minecraft:ender_pearl", 1, "range_upgrade"),
            // pecas avancadas: so saem na linha, e a cirurgia e os androides pedem
            new Step("drive_motor", "control_board", 1, "servo_motor"),
            new Step("control_board", "minecraft:quartz", 2, "sensor_module"),
            new Step("sensor_module", "cpu_tier1", 1, "neural_processor"),
            new Step("titanium_plate", "servo_motor", 2, "robotic_limb"));

    private LineRecipes() {}

    private static Item item(String id) {
        return ForgeRegistries.ITEMS.getValue(id.indexOf(':') < 0 ? ModTek.id(id) : new net.minecraft.resources.ResourceLocation(id));
    }

    /** A proxima etapa, depois de {@code now}, que usa esta peca: clicar de novo passa para a seguinte. */
    @Nullable
    public static Step byPart(ItemStack part, @Nullable Step now) {
        int from = now == null ? 0 : ALL.indexOf(now) + 1;
        for (int i = 0; i < ALL.size(); i++) {
            Step r = ALL.get((from + i) % ALL.size());
            if (part.is(r.partItem())) return r;
        }
        return null;
    }
}
