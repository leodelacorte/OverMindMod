package com.modtek.chemistry;

import com.modtek.core.ModBlockEntities;
import com.modtek.core.ModFluids;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler.FluidAction;

/**
 * Planta Criogenica: agua + gelo/neve + 50.000 FE = refrigerante criogenico (4 K).
 * Rendimento por bloco: Neve 250 mB | Gelo 500 mB | Gelo Compactado 1.000 mB | Gelo Azul 2.000 mB (mais rapido).
 */
public class CryoPlantBlockEntity extends FluidMachine {
    public static final int CAPACITY = 5_000_000;
    public static final int FE_PER_BATCH = 50_000;
    private int timer = 0;

    public CryoPlantBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.CRYO_PLANT.get(), pos, state, "cryo_plant", 1, CAPACITY, 500_000, fs -> fs.getFluid().is(FluidTags.WATER));
    }

    @Override
    protected boolean validItem(int slot, ItemStack s) {
        return s.is(Items.BLUE_ICE) || s.is(Items.PACKED_ICE) || s.is(Items.ICE) || s.is(Items.SNOW_BLOCK);
    }

    private static int yieldMb(ItemStack s) {
        if (s.is(Items.BLUE_ICE)) return 2000;
        if (s.is(Items.PACKED_ICE)) return 1000;
        if (s.is(Items.ICE)) return 500;
        return 250; // SNOW_BLOCK
    }

    @Override
    protected Status work(ServerLevel level) {
        ItemStack ice = items.getStackInSlot(0);
        if (ice.isEmpty()) return Status.NO_INPUT;
        int outMb = yieldMb(ice);
        int waterMb = Math.min(1000, outMb);
        if (in.getFluidAmount() < waterMb) return Status.NO_INPUT;
        if (out.getSpace() < outMb) return Status.FULL;
        if (energy.getEnergyStored() < cost(FE_PER_BATCH)) return Status.NO_POWER;
        int ticks = ice.is(Items.BLUE_ICE) ? 16 : 20;
        if (++timer < interval(ticks)) return Status.WORKING;
        timer = 0;
        energy.consume(cost(FE_PER_BATCH));
        in.drain(waterMb, FluidAction.EXECUTE);
        items.extractItem(0, 1, false);
        out.fill(new FluidStack(ModFluids.CRYO_COOLANT.get(), outMb), FluidAction.EXECUTE);
        return Status.WORKING;
    }

    @Override
    protected void particles(net.minecraft.world.level.Level lvl, net.minecraft.util.RandomSource r) {
        puff(lvl, com.modtek.core.ModParticles.FROST.get(), r, 3, 1.1, 1.05, -.01);
    }
}
