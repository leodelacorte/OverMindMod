package com.modtek.core.energy;

import java.util.EnumMap;
import java.util.Map;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

import com.modtek.core.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.energy.IEnergyStorage;

/**
 * Cabo de Energia: so serve de porta para a {@link EnergyCableNetwork}. Cada face aceita FE (de um gerador que
 * empurra) e repassa na hora para as maquinas da rede, menos a que mandou. Nao guarda nada (getEnergyStored = 0).
 */
public class EnergyCableBlockEntity extends BlockEntity {
    @Nullable
    private EnergyCableNetwork network;
    private int shapeTimer;
    private final Map<Direction, LazyOptional<IEnergyStorage>> caps = new EnumMap<>(Direction.class);
    private final LazyOptional<IEnergyStorage> nullSideCap = LazyOptional.of(() -> new Port(null));

    public EnergyCableBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.ENERGY_CABLE.get(), pos, state);
        for (Direction d : Direction.values()) caps.put(d, LazyOptional.of(() -> new Port(d)));
    }

    void setNetwork(EnergyCableNetwork net) {
        network = net;
    }

    public void invalidateNetwork() {
        if (network != null) network.invalidate();
        network = null;
    }

    @Nullable
    public EnergyCableNetwork network() {
        if (level == null || level.isClientSide) return null;
        if (network == null || !network.isValid()) network = EnergyCableNetwork.build(level, worldPosition);
        return network;
    }

    public void serverTick(Level level) {
        EnergyCableNetwork net = network();
        if (net != null) net.tick(level);
        // a cada segundo confere os bracos: maquinas que so mostram FE depois de formadas (multiblocos)
        if (++shapeTimer >= 20) {
            shapeTimer = 0;
            BlockState s = getBlockState();
            if (s.getBlock() instanceof EnergyCableBlock b) {
                BlockState n = b.withArms(level, worldPosition, s);
                if (n != s) {
                    level.setBlock(worldPosition, n, Block.UPDATE_CLIENTS);
                    invalidateNetwork();
                }
            }
        }
    }

    /** Porta de uma face: recebe e repassa; quem empurrou (o vizinho dessa face) fica fora da divisao. */
    private final class Port implements IEnergyStorage {
        @Nullable
        private final Direction side;

        Port(@Nullable Direction side) {
            this.side = side;
        }

        @Override
        public int receiveEnergy(int maxReceive, boolean simulate) {
            EnergyCableNetwork net = network();
            if (net == null || level == null) return 0;
            BlockPos from = side == null ? null : EnergyCableNetwork.hostPos(level, worldPosition.relative(side));
            return net.distribute(level, Math.min(maxReceive, net.transfer()), simulate, from);
        }

        @Override
        public int extractEnergy(int maxExtract, boolean simulate) {
            return 0;
        }

        @Override
        public int getEnergyStored() {
            return 0;
        }

        @Override
        public int getMaxEnergyStored() {
            EnergyCableNetwork net = network();
            return net == null ? 0 : net.transfer();
        }

        @Override
        public boolean canExtract() {
            return false;
        }

        @Override
        public boolean canReceive() {
            return true;
        }
    }

    @Nonnull
    @Override
    public <T> LazyOptional<T> getCapability(@Nonnull Capability<T> cap, @Nullable Direction side) {
        if (cap == ForgeCapabilities.ENERGY) return (side == null ? nullSideCap : caps.get(side)).cast();
        return super.getCapability(cap, side);
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        caps.values().forEach(LazyOptional::invalidate);
        nullSideCap.invalidate();
    }

    @Override
    public void setRemoved() {
        invalidateNetwork();
        super.setRemoved();
    }
}
