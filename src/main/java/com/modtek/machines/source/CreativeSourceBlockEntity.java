package com.modtek.machines.source;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

import com.modtek.core.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.energy.IEnergyStorage;

/** Fonte de FE infinita: empurra para os vizinhos e tambem deixa cabos de outros mods puxarem a vontade. */
public class CreativeSourceBlockEntity extends BlockEntity {
    /** FE oferecido a cada vizinho por tick (bem acima do maior consumo da Era 1, 256 FE/t). */
    public static final int PUSH_PER_TICK = 4096;

    private final IEnergyStorage infinite = new IEnergyStorage() {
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
    private final LazyOptional<IEnergyStorage> energyCap = LazyOptional.of(() -> infinite);

    public CreativeSourceBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.CREATIVE_SOURCE.get(), pos, state);
    }

    void serverTick() {
        if (level == null) {
            return;
        }
        for (Direction dir : Direction.values()) {
            BlockEntity other = level.getBlockEntity(worldPosition.relative(dir));
            if (other != null) {
                other.getCapability(ForgeCapabilities.ENERGY, dir.getOpposite())
                        .ifPresent(e -> e.receiveEnergy(PUSH_PER_TICK, false));
            }
        }
    }

    @Nonnull
    @Override
    public <T> LazyOptional<T> getCapability(@Nonnull Capability<T> cap, @Nullable Direction side) {
        return cap == ForgeCapabilities.ENERGY ? energyCap.cast() : super.getCapability(cap, side);
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        energyCap.invalidate();
    }
}
