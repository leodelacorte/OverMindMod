package com.modtek.chemistry;

import com.google.gson.JsonObject;
import com.modtek.core.ModRecipes;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.level.Level;

/**
 * Receita da Lixiviadora ({@code modtek:leaching}): 1 item + acido industrial = resultado + o mesmo tanto de acido gasto.
 * <pre>{ "type": "modtek:leaching", "input": {"item": "minecraft:raw_iron"}, "acid": 200,
 *   "result": {"item": "modtek:iron_concentrate", "count": 2} }</pre>
 */
public record LeachingRecipe(ResourceLocation id, Ingredient input, int acid, ItemStack result) implements Recipe<Container> {
    @Override
    public boolean matches(Container c, Level level) {
        return input.test(c.getItem(0));
    }

    @Override
    public ItemStack assemble(Container c, RegistryAccess access) {
        return result.copy();
    }

    @Override
    public boolean canCraftInDimensions(int w, int h) {
        return true;
    }

    @Override
    public ItemStack getResultItem(RegistryAccess access) {
        return result;
    }

    @Override
    public boolean isSpecial() {
        return true;
    }

    @Override
    public ResourceLocation getId() {
        return id;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return ModRecipes.LEACHING_SERIALIZER.get();
    }

    @Override
    public RecipeType<?> getType() {
        return ModRecipes.LEACHING_TYPE.get();
    }

    public static class Serializer implements RecipeSerializer<LeachingRecipe> {
        @Override
        public LeachingRecipe fromJson(ResourceLocation id, JsonObject json) {
            return new LeachingRecipe(id, Ingredient.fromJson(json.get("input")), GsonHelper.getAsInt(json, "acid", 200),
                    ShapedRecipe.itemStackFromJson(GsonHelper.getAsJsonObject(json, "result")));
        }

        @Override
        public LeachingRecipe fromNetwork(ResourceLocation id, FriendlyByteBuf b) {
            return new LeachingRecipe(id, Ingredient.fromNetwork(b), b.readVarInt(), b.readItem());
        }

        @Override
        public void toNetwork(FriendlyByteBuf b, LeachingRecipe r) {
            r.input.toNetwork(b);
            b.writeVarInt(r.acid);
            b.writeItem(r.result);
        }
    }
}
