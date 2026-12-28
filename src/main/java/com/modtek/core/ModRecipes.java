package com.modtek.core;

import com.modtek.ModTek;
import com.modtek.machines.furnace.InductionRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** Tipos e serializadores de receita das maquinas do ModTek. */
public final class ModRecipes {
    private ModRecipes() {}

    private static final DeferredRegister<RecipeType<?>> TYPES =
            DeferredRegister.create(ForgeRegistries.RECIPE_TYPES, ModTek.MOD_ID);
    private static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS =
            DeferredRegister.create(ForgeRegistries.RECIPE_SERIALIZERS, ModTek.MOD_ID);

    public static final RegistryObject<RecipeType<InductionRecipe>> INDUCTION_TYPE = TYPES.register("induction_melting",
            () -> RecipeType.simple(ModTek.id("induction_melting")));
    public static final RegistryObject<RecipeSerializer<InductionRecipe>> INDUCTION_SERIALIZER =
            SERIALIZERS.register("induction_melting", InductionRecipe.Serializer::new);

    public static final RegistryObject<RecipeType<com.modtek.machines.shaping.ShapingRecipe>> LATHE_TYPE = TYPES.register("lathe",
            () -> RecipeType.simple(ModTek.id("lathe")));
    public static final RegistryObject<RecipeSerializer<com.modtek.machines.shaping.ShapingRecipe>> LATHE_SERIALIZER =
            SERIALIZERS.register("lathe", () -> new com.modtek.machines.shaping.ShapingRecipe.Serializer(com.modtek.machines.shaping.ShapingKind.LATHE));
    public static final RegistryObject<RecipeType<com.modtek.machines.shaping.ShapingRecipe>> ARC_TYPE = TYPES.register("arc_cutting",
            () -> RecipeType.simple(ModTek.id("arc_cutting")));
    public static final RegistryObject<RecipeSerializer<com.modtek.machines.shaping.ShapingRecipe>> ARC_SERIALIZER =
            SERIALIZERS.register("arc_cutting", () -> new com.modtek.machines.shaping.ShapingRecipe.Serializer(com.modtek.machines.shaping.ShapingKind.ARC));

    public static final RegistryObject<RecipeType<com.modtek.machines.shaping.ShapingRecipe>> HAMMER_TYPE = TYPES.register("resonant_crushing",
            () -> RecipeType.simple(ModTek.id("resonant_crushing")));
    public static final RegistryObject<RecipeSerializer<com.modtek.machines.shaping.ShapingRecipe>> HAMMER_SERIALIZER =
            SERIALIZERS.register("resonant_crushing", () -> new com.modtek.machines.shaping.ShapingRecipe.Serializer(com.modtek.machines.shaping.ShapingKind.HAMMER));
    public static final RegistryObject<RecipeType<com.modtek.machines.workbench.AssemblyRecipe>> ASSEMBLY_TYPE = TYPES.register("assembly",
            () -> RecipeType.simple(ModTek.id("assembly")));
    public static final RegistryObject<RecipeSerializer<com.modtek.machines.workbench.AssemblyRecipe>> ASSEMBLY_SERIALIZER =
            SERIALIZERS.register("assembly", com.modtek.machines.workbench.AssemblyRecipe.Serializer::new);

    public static final RegistryObject<RecipeType<com.modtek.chemistry.LeachingRecipe>> LEACHING_TYPE = TYPES.register("leaching",
            () -> RecipeType.simple(ModTek.id("leaching")));
    public static final RegistryObject<RecipeSerializer<com.modtek.chemistry.LeachingRecipe>> LEACHING_SERIALIZER =
            SERIALIZERS.register("leaching", com.modtek.chemistry.LeachingRecipe.Serializer::new);

    public static void register(IEventBus bus) {
        TYPES.register(bus);
        SERIALIZERS.register(bus);
    }
}
