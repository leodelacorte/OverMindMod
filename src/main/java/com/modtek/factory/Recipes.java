package com.modtek.factory;

import java.util.ArrayList;
import java.util.List;

import com.modtek.core.ModRecipes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;

/** As receitas de bancada (do jogo e do mod) que um braco sabe fabricar. */
public final class Recipes {
    public record Craft(List<Ingredient> needs, ItemStack result) {}

    private Recipes() {}

    public static List<Craft> of(Level level, Item item) {
        List<Recipe<?>> all = new ArrayList<>(level.getRecipeManager().getAllRecipesFor(RecipeType.CRAFTING));
        all.addAll(level.getRecipeManager().getAllRecipesFor(ModRecipes.ASSEMBLY_TYPE.get()));
        List<Craft> out = new ArrayList<>();
        for (Recipe<?> r : all) {
            ItemStack made = r.getResultItem(level.registryAccess());
            if (!made.is(item)) continue;
            List<Ingredient> needs = r.getIngredients().stream().filter(i -> !i.isEmpty()).toList();
            if (!needs.isEmpty()) out.add(new Craft(needs, made.copy()));
        }
        return out;
    }
}
