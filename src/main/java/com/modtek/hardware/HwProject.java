package com.modtek.hardware;

import static com.modtek.hardware.HwStep.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import com.modtek.ModTek;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.Level;
import net.minecraftforge.registries.ForgeRegistries;

/** Os componentes que a Bancada de Hardware monta. Os materiais sao os da receita comum de cada um. So acrescentar no fim. */
public enum HwProject {
    CPU_TIER1(LITHO, SOLDER, BOOT), CPU_TIER2(LITHO, TRACE, SOLDER, BOOT),
    RAM_16GB(LITHO, SOLDER, BOOT), RAM_32GB(LITHO, SOLDER, BOOT), RAM_64GB(LITHO, SOLDER, BOOT), RAM_128GB(LITHO, SOLDER, BOOT), RAM_256GB(LITHO, SOLDER, BOOT), RAM_512GB(LITHO, SOLDER, BOOT),
    GPU_16GB(LITHO, SOLDER, SCREW), GPU_32GB(LITHO, SOLDER, SCREW), GPU_64GB(LITHO, SOLDER, SCREW), GPU_128GB(LITHO, TRACE, SCREW), GPU_256GB(LITHO, TRACE, SCREW), GPU_512GB(LITHO, TRACE, SCREW, BOOT),
    DRIVE_500GB(TRACE, SCREW, BOOT), DRIVE_1TB(TRACE, SCREW, BOOT), DRIVE_5TB(TRACE, SOLDER, BOOT), DRIVE_10TB(TRACE, SOLDER, BOOT), DRIVE_50TB(LITHO, TRACE, BOOT),
    MOTHERBOARD_ITEM(TRACE, SOLDER, BOOT), PC_CPU_COOLER(SOLDER, SCREW), PC_PSU(TRACE, SOLDER, SCREW);

    public final HwStep[] steps;

    HwProject(HwStep... steps) { this.steps = steps; }

    public String id() { return name().toLowerCase(Locale.ROOT); }

    public Item item() {
        Item i = ForgeRegistries.ITEMS.getValue(ModTek.id(id()));
        return i == null ? Items.AIR : i;
    }

    /** Um ingrediente por casa ocupada da receita comum (vale no cliente e no servidor). Vazio = nao ha receita. */
    public List<Ingredient> needs(Level level) {
        List<Ingredient> out = new ArrayList<>();
        level.getRecipeManager().byKey(ModTek.id("datacenter/" + id())).ifPresent(r -> r.getIngredients().forEach(i -> {
            if (!i.isEmpty()) out.add(i);
        }));
        return out;
    }

    public ItemStack result() { return new ItemStack(item()); }
}
