package com.modtek.machines.furnace;

import java.util.ArrayList;
import java.util.List;

import javax.annotation.Nullable;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.modtek.core.ModRecipes;
import net.minecraft.core.NonNullList;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.Mth;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.level.Level;

/**
 * Receita do Forno de Inducao (data/modtek/recipes/induction/*.json, tipo {@code modtek:induction_melting}):
 * <pre>
 * { "type": "modtek:induction_melting",
 *   "ingredients": [ {"tag": "forge:ingots/copper", "count": 2}, {"tag": "forge:ingots/zinc", "count": 1} ],
 *   "temperature": 930, "time": 12, "mold": true,
 *   "result": {"item": "modtek:brass_ingot", "count": 3} }
 * </pre>
 * 1 ou 2 ingredientes (em qualquer ordem nos 2 slots do cadinho), temperatura alvo em graus C, tempo em segundos
 * na temperatura e se exige Molde de Lingote no slot de molde (metais sim, vidro nao).
 */
public class InductionRecipe implements Recipe<Container> {
    public record Input(Ingredient ingredient, int count) {
        boolean test(ItemStack stack) {
            return !stack.isEmpty() && stack.getCount() >= count && ingredient.test(stack);
        }
    }

    private final ResourceLocation id;
    private final List<Input> inputs;
    private final int temperature;
    private final int seconds;
    private final boolean needsMold;
    private final ItemStack result;

    public InductionRecipe(ResourceLocation id, List<Input> inputs, int temperature, int seconds, boolean needsMold, ItemStack result) {
        this.id = id;
        this.inputs = List.copyOf(inputs);
        this.temperature = temperature;
        this.seconds = seconds;
        this.needsMold = needsMold;
        this.result = result;
    }

    public List<Input> inputs() {
        return inputs;
    }

    public int temperature() {
        return temperature;
    }

    public boolean needsMold() {
        return needsMold;
    }

    public ItemStack result() {
        return result;
    }

    /** Ticks de fusao na temperatura; o fundente (quartzo ou po de vidro) corta 20%. */
    public int ticks(boolean withFlux) {
        int t = seconds * 20;
        return withFlux ? Math.round(t * 0.8f) : t;
    }

    /** FE/t para aquecer e manter: 64 para ligas leves (~930 C) ate 256 para Aco/Titanio (1400 C+). */
    public int power() {
        return Mth.clamp(Math.round(64 + (temperature - 900) * 0.38f), 64, 256);
    }

    /**
     * Quanto consumir de cada slot do cadinho ({@code [slotA, slotB]}), ou null se nao bate.
     * Com 1 ingrediente, o outro slot precisa estar vazio.
     */
    @Nullable
    public int[] consumption(ItemStack a, ItemStack b) {
        if (inputs.size() == 1) {
            Input in = inputs.get(0);
            if (in.test(a) && b.isEmpty()) return new int[]{in.count(), 0};
            if (in.test(b) && a.isEmpty()) return new int[]{0, in.count()};
            return null;
        }
        Input x = inputs.get(0), y = inputs.get(1);
        if (x.test(a) && y.test(b)) return new int[]{x.count(), y.count()};
        if (x.test(b) && y.test(a)) return new int[]{y.count(), x.count()};
        return null;
    }

    @Override
    public boolean matches(Container container, Level level) {
        return consumption(container.getItem(0), container.getItem(1)) != null;
    }

    @Override
    public ItemStack assemble(Container container, RegistryAccess access) {
        return result.copy();
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return true;
    }

    @Override
    public ItemStack getResultItem(RegistryAccess access) {
        return result;
    }

    @Override
    public NonNullList<Ingredient> getIngredients() {
        NonNullList<Ingredient> list = NonNullList.create();
        inputs.forEach(i -> list.add(i.ingredient()));
        return list;
    }

    @Override
    public boolean isSpecial() {
        return true; // fora do livro de receitas
    }

    @Override
    public ResourceLocation getId() {
        return id;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return ModRecipes.INDUCTION_SERIALIZER.get();
    }

    @Override
    public RecipeType<?> getType() {
        return ModRecipes.INDUCTION_TYPE.get();
    }

    public static class Serializer implements RecipeSerializer<InductionRecipe> {
        @Override
        public InductionRecipe fromJson(ResourceLocation id, JsonObject json) {
            JsonArray arr = GsonHelper.getAsJsonArray(json, "ingredients");
            if (arr.isEmpty() || arr.size() > 2) {
                throw new JsonParseException("Forno de Inducao: 1 ou 2 ingredientes em " + id);
            }
            List<Input> inputs = new ArrayList<>();
            for (JsonElement el : arr) {
                JsonObject obj = GsonHelper.convertToJsonObject(el, "ingredient");
                inputs.add(new Input(Ingredient.fromJson(obj), GsonHelper.getAsInt(obj, "count", 1)));
            }
            return new InductionRecipe(id, inputs,
                    GsonHelper.getAsInt(json, "temperature"),
                    GsonHelper.getAsInt(json, "time"),
                    GsonHelper.getAsBoolean(json, "mold", true),
                    ShapedRecipe.itemStackFromJson(GsonHelper.getAsJsonObject(json, "result")));
        }

        @Override
        public InductionRecipe fromNetwork(ResourceLocation id, FriendlyByteBuf buf) {
            int n = buf.readVarInt();
            List<Input> inputs = new ArrayList<>();
            for (int i = 0; i < n; i++) {
                inputs.add(new Input(Ingredient.fromNetwork(buf), buf.readVarInt()));
            }
            return new InductionRecipe(id, inputs, buf.readVarInt(), buf.readVarInt(), buf.readBoolean(), buf.readItem());
        }

        @Override
        public void toNetwork(FriendlyByteBuf buf, InductionRecipe recipe) {
            buf.writeVarInt(recipe.inputs.size());
            for (Input in : recipe.inputs) {
                in.ingredient().toNetwork(buf);
                buf.writeVarInt(in.count());
            }
            buf.writeVarInt(recipe.temperature);
            buf.writeVarInt(recipe.seconds);
            buf.writeBoolean(recipe.needsMold);
            buf.writeItem(recipe.result);
        }
    }
}
