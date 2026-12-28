package com.modtek.machines.shaping;

import com.google.gson.JsonObject;
import com.modtek.core.ModRecipes;
import net.minecraft.core.NonNullList;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.Level;

/**
 * Receita do Torno CNC ({@code modtek:lathe}) ou da Camara de Corte a Arco ({@code modtek:arc_cutting}):
 * <pre>
 * { "type": "modtek:lathe",
 *   "input": {"tag": "forge:ingots/iron"}, "count": 1,
 *   "profile": "shaft", "tier": 1, "time": 6,
 *   "result": {"item": "modtek:precision_shaft", "count": 1},
 *   "byproduct": {"item": "modtek:metal_shavings"}, "chance": 0.5 }
 * </pre>
 * {@code tier} = nivel minimo da ferramenta (1 aco/grafite, 2 carboneto/tungstenio, 3 diamante).
 */
public class ShapingRecipe implements Recipe<Container> {
    private final ResourceLocation id;
    private final ShapingKind kind;
    private final Ingredient input;
    private final int count, tier, seconds;
    private final String profile;
    private final ItemStack result, byproduct;
    private final float chance;

    public ShapingRecipe(ResourceLocation id, ShapingKind kind, Ingredient input, int count, String profile, int tier,
                         int seconds, ItemStack result, ItemStack byproduct, float chance) {
        this.id = id;
        this.kind = kind;
        this.input = input;
        this.count = count;
        this.profile = profile;
        this.tier = tier;
        this.seconds = seconds;
        this.result = result;
        this.byproduct = byproduct;
        this.chance = chance;
    }

    public boolean matches(ItemStack stack, String selected) {
        return profile.equals(selected) && !stack.isEmpty() && stack.getCount() >= count && input.test(stack);
    }

    public Ingredient input() { return input; }
    public int count() { return count; }
    public String profile() { return profile; }
    public int tier() { return tier; }
    public int ticks() { return seconds * 20; }
    public ItemStack result() { return result; }
    public ItemStack byproduct() { return byproduct; }
    public float chance() { return chance; }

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
    public NonNullList<Ingredient> getIngredients() {
        return NonNullList.of(Ingredient.EMPTY, input);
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
        return switch (kind) {
            case LATHE -> ModRecipes.LATHE_SERIALIZER.get();
            case ARC -> ModRecipes.ARC_SERIALIZER.get();
            case HAMMER -> ModRecipes.HAMMER_SERIALIZER.get();
        };
    }

    @Override
    public RecipeType<?> getType() {
        return kind.type();
    }

    public static class Serializer implements RecipeSerializer<ShapingRecipe> {
        private final ShapingKind kind;

        public Serializer(ShapingKind kind) {
            this.kind = kind;
        }

        @Override
        public ShapingRecipe fromJson(ResourceLocation id, JsonObject json) {
            ItemStack by = json.has("byproduct") ? ShapedRecipe.itemStackFromJson(GsonHelper.getAsJsonObject(json, "byproduct")) : ItemStack.EMPTY;
            return new ShapingRecipe(id, kind, Ingredient.fromJson(json.get("input")), GsonHelper.getAsInt(json, "count", 1),
                    GsonHelper.getAsString(json, "profile"), GsonHelper.getAsInt(json, "tier", 1), GsonHelper.getAsInt(json, "time"),
                    ShapedRecipe.itemStackFromJson(GsonHelper.getAsJsonObject(json, "result")), by,
                    GsonHelper.getAsFloat(json, "chance", 0.5f));
        }

        @Override
        public ShapingRecipe fromNetwork(ResourceLocation id, FriendlyByteBuf buf) {
            return new ShapingRecipe(id, kind, Ingredient.fromNetwork(buf), buf.readVarInt(), buf.readUtf(), buf.readVarInt(),
                    buf.readVarInt(), buf.readItem(), buf.readItem(), buf.readFloat());
        }

        @Override
        public void toNetwork(FriendlyByteBuf buf, ShapingRecipe r) {
            r.input.toNetwork(buf);
            buf.writeVarInt(r.count);
            buf.writeUtf(r.profile);
            buf.writeVarInt(r.tier);
            buf.writeVarInt(r.seconds);
            buf.writeItem(r.result);
            buf.writeItem(r.byproduct);
            buf.writeFloat(r.chance);
        }
    }
}
