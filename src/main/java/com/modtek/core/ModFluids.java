package com.modtek.core;

import com.modtek.ModTek;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.Fluid;
import net.minecraftforge.client.extensions.common.IClientFluidTypeExtensions;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fluids.FluidType;
import net.minecraftforge.fluids.ForgeFlowingFluid;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.function.Consumer;

/**
 * 3 Fluidos industriais nativos do ModTek:
 * - industrial_acid (acido limpo para Usina Eletroquimica)
 * - spent_acid (acido gasto reciclado no Reciclador Quimico)
 * - cryo_coolant (refrigerante criogenico 4 K para Acelerador e Camara Supercritica)
 */
public final class ModFluids {
    private ModFluids() {}

    public static final DeferredRegister<FluidType> FLUID_TYPES = DeferredRegister.create(ForgeRegistries.Keys.FLUID_TYPES, ModTek.MOD_ID);
    public static final DeferredRegister<Fluid> FLUIDS = DeferredRegister.create(ForgeRegistries.FLUIDS, ModTek.MOD_ID);
    public static final DeferredRegister<Item> BUCKETS = DeferredRegister.create(ForgeRegistries.ITEMS, ModTek.MOD_ID);

    private static final ResourceLocation WATER_STILL = ModTek.id("block/fluid_pipe");
    private static final ResourceLocation WATER_FLOW = ModTek.id("block/fluid_pipe");

    private static RegistryObject<FluidType> makeType(String name, int tempK, int tint) {
        return FLUID_TYPES.register(name, () -> new FluidType(FluidType.Properties.create()
                .temperature(tempK).density(1200).viscosity(1200).lightLevel(name.equals("cryo_coolant") ? 6 : 2)) {
            @Override
            public void initializeClient(Consumer<IClientFluidTypeExtensions> consumer) {
                consumer.accept(new IClientFluidTypeExtensions() {
                    @Override public ResourceLocation getStillTexture() { return WATER_STILL; }
                    @Override public ResourceLocation getFlowingTexture() { return WATER_FLOW; }
                    @Override public int getTintColor() { return tint; }
                });
            }
        });
    }

    public static final RegistryObject<FluidType> INDUSTRIAL_ACID_TYPE = makeType("industrial_acid", 310, 0xFF7BE842);
    public static final RegistryObject<FluidType> SPENT_ACID_TYPE = makeType("spent_acid", 330, 0xFF6B6A3A);
    public static final RegistryObject<FluidType> CRYO_COOLANT_TYPE = makeType("cryo_coolant", 4, 0xFF42E2FF);

    public static final RegistryObject<FlowingFluid> INDUSTRIAL_ACID = FLUIDS.register("industrial_acid",
            () -> new ForgeFlowingFluid.Source(ModFluids.ACID_PROPS));
    public static final RegistryObject<FlowingFluid> INDUSTRIAL_ACID_FLOWING = FLUIDS.register("industrial_acid_flowing",
            () -> new ForgeFlowingFluid.Flowing(ModFluids.ACID_PROPS));
    public static final RegistryObject<Item> INDUSTRIAL_ACID_BUCKET = BUCKETS.register("industrial_acid_bucket",
            () -> new BucketItem(INDUSTRIAL_ACID, new Item.Properties().craftRemainder(Items.BUCKET).stacksTo(1)));
    public static final ForgeFlowingFluid.Properties ACID_PROPS = new ForgeFlowingFluid.Properties(
            INDUSTRIAL_ACID_TYPE, INDUSTRIAL_ACID, INDUSTRIAL_ACID_FLOWING).bucket(INDUSTRIAL_ACID_BUCKET);

    public static final RegistryObject<FlowingFluid> SPENT_ACID = FLUIDS.register("spent_acid",
            () -> new ForgeFlowingFluid.Source(ModFluids.SPENT_PROPS));
    public static final RegistryObject<FlowingFluid> SPENT_ACID_FLOWING = FLUIDS.register("spent_acid_flowing",
            () -> new ForgeFlowingFluid.Flowing(ModFluids.SPENT_PROPS));
    public static final RegistryObject<Item> SPENT_ACID_BUCKET = BUCKETS.register("spent_acid_bucket",
            () -> new BucketItem(SPENT_ACID, new Item.Properties().craftRemainder(Items.BUCKET).stacksTo(1)));
    public static final ForgeFlowingFluid.Properties SPENT_PROPS = new ForgeFlowingFluid.Properties(
            SPENT_ACID_TYPE, SPENT_ACID, SPENT_ACID_FLOWING).bucket(SPENT_ACID_BUCKET);

    public static final RegistryObject<FlowingFluid> CRYO_COOLANT = FLUIDS.register("cryo_coolant",
            () -> new ForgeFlowingFluid.Source(ModFluids.CRYO_PROPS));
    public static final RegistryObject<FlowingFluid> CRYO_COOLANT_FLOWING = FLUIDS.register("cryo_coolant_flowing",
            () -> new ForgeFlowingFluid.Flowing(ModFluids.CRYO_PROPS));
    public static final RegistryObject<Item> CRYO_COOLANT_BUCKET = BUCKETS.register("cryo_coolant_bucket",
            () -> new BucketItem(CRYO_COOLANT, new Item.Properties().craftRemainder(Items.BUCKET).stacksTo(1)));
    public static final ForgeFlowingFluid.Properties CRYO_PROPS = new ForgeFlowingFluid.Properties(
            CRYO_COOLANT_TYPE, CRYO_COOLANT, CRYO_COOLANT_FLOWING).bucket(CRYO_COOLANT_BUCKET);

    public static void register(IEventBus bus) {
        FLUID_TYPES.register(bus);
        FLUIDS.register(bus);
        BUCKETS.register(bus);
    }
}
