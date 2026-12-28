package com.modtek.datacenter;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

import com.modtek.ai.AiVersion;
import com.modtek.ai.ModNetworkSavedData;
import com.modtek.core.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.energy.IEnergyStorage;

/**
 * Nucleo de Rede Infinito (criativo, sem receita): fonte de FE infinita (empurra para os 6 vizinhos e qualquer um pode
 * puxar quanto quiser) e Internet propria (IA v4.0) num raio de {@link #RANGE} blocos, sem precisar de Terminal,
 * Roteador nem Antena. Tambem conta como no da rede de Fibra Optica.
 */
public class InfiniteNetworkCoreBlockEntity extends PoweredNodeBlockEntity {
    public static final int RANGE = 128, PUSH = 1_000_000;
    public static final String NETWORK_NAME = "Internet Infinita";

    /** Energia sem fim: nunca enche, nunca esvazia. */
    private static final IEnergyStorage INFINITE = new IEnergyStorage() {
        @Override
        public int receiveEnergy(int maxReceive, boolean simulate) {
            return 0;
        }

        @Override
        public int extractEnergy(int maxExtract, boolean simulate) {
            return maxExtract;
        }

        @Override
        public int getEnergyStored() {
            return Integer.MAX_VALUE;
        }

        @Override
        public int getMaxEnergyStored() {
            return Integer.MAX_VALUE;
        }

        @Override
        public boolean canExtract() {
            return true;
        }

        @Override
        public boolean canReceive() {
            return false;
        }
    };
    private final LazyOptional<IEnergyStorage> infiniteCap = LazyOptional.of(() -> INFINITE);

    public InfiniteNetworkCoreBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.INFINITE_NETWORK_CORE.get(), pos, state, 1);
    }

    @Override
    protected int cost() {
        return 0;
    }

    @Override
    protected boolean wantsWork(Level level) {
        return true;
    }

    @Override
    public void serverTick(Level level) {
        active = true;
        BlockState s = getBlockState();
        if (s.hasProperty(DcMachineBlock.ACTIVE) && !s.getValue(DcMachineBlock.ACTIVE)) {
            level.setBlock(worldPosition, s.setValue(DcMachineBlock.ACTIVE, true), Block.UPDATE_ALL);
        }
        for (Direction d : Direction.values()) {
            BlockEntity be = level.getBlockEntity(worldPosition.relative(d));
            if (be == null || be instanceof InfiniteNetworkCoreBlockEntity) continue;
            be.getCapability(ForgeCapabilities.ENERGY, d.getOpposite()).ifPresent(e -> {
                if (e.canReceive()) e.receiveEnergy(PUSH, false);
            });
        }
        if (level instanceof ServerLevel sl && level.getGameTime() % 20 == 0) {
            ModNetworkSavedData.get(sl.getServer()).markInfiniteCore(sl, worldPosition, true);
        }
    }

    @Override
    public void setRemoved() {
        if (level instanceof ServerLevel sl) ModNetworkSavedData.get(sl.getServer()).markInfiniteCore(sl, worldPosition, false);
        super.setRemoved();
    }

    public static int version() {
        return AiVersion.V4.ordinal();
    }

    @Nonnull
    @Override
    public <T> LazyOptional<T> getCapability(@Nonnull Capability<T> cap, @Nullable Direction side) {
        if (cap == ForgeCapabilities.ENERGY) return infiniteCap.cast();
        return super.getCapability(cap, side);
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        infiniteCap.invalidate();
    }
}
