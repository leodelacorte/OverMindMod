package com.modtek.machines.engine;

import com.modtek.core.ModBlockEntities;
import com.modtek.core.ModItems;
import com.modtek.core.energy.EnergyCableNetwork;
import com.modtek.core.machine.UpgradeItem;
import com.modtek.core.machine.UtilityMachine;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.energy.IEnergyStorage;

/**
 * Motor de Combustivel Atomizado (docs/GERADORES_ENERGIA.md, gerador 3). So aceita po atomizado (Martelo
 * Ressonante) e precisa do escapamento livre atras. 140 FE/t; com po purificado, 280 FE/t.
 */
public class AtomizedEngineBlockEntity extends UtilityMachine {
    public static final int CAPACITY = 100_000, FE_PLAIN = 140, FE_PURE = 280, BURN = 200, PUSH = 1_000;

    private int burn, rate;

    public AtomizedEngineBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.ATOMIZED_ENGINE.get(), pos, state, "atomized_engine", 1, CAPACITY, 0);
    }

    private static int output(ItemStack s) {
        return s.is(ModItems.ATOMIZED_FUEL.get()) ? FE_PLAIN : s.is(ModItems.PURE_FUEL.get()) ? FE_PURE : 0;
    }

    @Override protected boolean validItem(int slot, ItemStack s) { return output(s) > 0; }
    @Override protected boolean canExtract(int slot) { return false; }
    @Override public boolean accepts(UpgradeItem.Type t) { return false; }
    @Override public boolean hasInfo() { return true; }
    @Override public int info(int i) { return i == 0 ? (burn > 0 ? rate : 0) : burn / 20; }

    private Direction back() {
        return getBlockState().getValue(AtomizedEngineBlock.FACING).getOpposite();
    }

    @Override
    protected void alwaysTick(ServerLevel level) {                       // entrega o que ja gerou, queimando ou nao
        for (Direction d : Direction.values()) {
            if (energy.getEnergyStored() <= 0) return;
            if (d == back()) continue;
            IEnergyStorage sink = EnergyCableNetwork.findSink(level, worldPosition, d);
            if (sink == null) continue;
            int moved = sink.receiveEnergy(Math.min(PUSH, energy.getEnergyStored()), false);
            if (moved > 0) energy.consume(moved);
        }
    }

    @Override
    protected Status work(ServerLevel level) {
        BlockPos exhaust = worldPosition.relative(back());
        if (!level.getBlockState(exhaust).getCollisionShape(level, exhaust).isEmpty()) return Status.BLOCKED;
        if (energy.getEnergyStored() + FE_PURE > CAPACITY) return Status.FULL;
        if (burn <= 0) {
            ItemStack fuel = items.getStackInSlot(0);
            int fe = output(fuel);
            if (fe == 0) return Status.NO_INPUT;
            rate = fe;
            burn = BURN;
            items.extractItem(0, 1, false);
        }
        burn--;
        energy.setStored(energy.getEnergyStored() + rate);
        if (level.getGameTime() % 5 == 0) {
            level.sendParticles(ParticleTypes.SMOKE, exhaust.getX() + 0.5, exhaust.getY() + 0.4, exhaust.getZ() + 0.5, 2, 0.1, 0.1, 0.1, 0.01);
        }
        return Status.WORKING;
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putInt("Burn", burn);
        tag.putInt("Rate", rate);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        burn = tag.getInt("Burn");
        rate = tag.getInt("Rate");
    }

    @Override
    protected String workEvent() { return "generate"; }
}
