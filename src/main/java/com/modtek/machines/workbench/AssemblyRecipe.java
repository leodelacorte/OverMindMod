package com.modtek.machines.workbench;

import com.google.gson.JsonObject;
import com.modtek.core.ModRecipes;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.ShapedRecipe;

/**
 * Receita de montagem da Bancada de Engenharia ({@code modtek:assembly}): mesmo formato de uma receita com
 * forma da mesa de trabalho ("pattern" + "key" + "result"), mas so a Bancada monta (as maquinas que pedem pecas
 * do Torno e do Corte a Arco).
 */
public class AssemblyRecipe extends ShapedRecipe {
    public AssemblyRecipe(ShapedRecipe base) {
        super(base.getId(), base.getGroup(), base.category(), base.getWidth(), base.getHeight(), base.getIngredients(),
                base.getResultItem(null), base.showNotification());
    }

    @Override
    public RecipeType<?> getType() {
        return ModRecipes.ASSEMBLY_TYPE.get();
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return ModRecipes.ASSEMBLY_SERIALIZER.get();
    }

    @Override
    public boolean isSpecial() {
        return true;
    }

    public static class Serializer implements RecipeSerializer<AssemblyRecipe> {
        @Override
        public AssemblyRecipe fromJson(ResourceLocation id, JsonObject json) {
            return new AssemblyRecipe(RecipeSerializer.SHAPED_RECIPE.fromJson(id, json));
        }

        @Override
        public AssemblyRecipe fromNetwork(ResourceLocation id, FriendlyByteBuf buf) {
            return new AssemblyRecipe(RecipeSerializer.SHAPED_RECIPE.fromNetwork(id, buf));
        }

        @Override
        public void toNetwork(FriendlyByteBuf buf, AssemblyRecipe r) {
            RecipeSerializer.SHAPED_RECIPE.toNetwork(buf, r);
        }
    }
}
