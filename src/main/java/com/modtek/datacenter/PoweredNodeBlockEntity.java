package com.modtek.datacenter;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

import com.modtek.core.energy.MachineEnergyStorage;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.energy.IEnergyStorage;

/**
 * Base dos blocos de infraestrutura que so gastam FE para ficarem ativos (Unidade de Resfriamento, Roteador,
 * Antena). A subclasse diz se quer trabalhar ({@link #wantsWork}) e quanto gasta; ACTIVE
 * acompanha.
 */
public abstract class PoweredNodeBlockEntity extends BlockEntity {
    protected final MachineEnergyStorage energy;
    private final LazyOptional<IEnergyStorage> energyCap;
    protected boolean active;

    protected PoweredNodeBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state, int capacity) {
        super(type, pos, state);
        this.energy = new MachineEnergyStorage(capacity, capacity / 4, this::setChanged);
        this.energyCap = LazyOptional.of(() -> energy);
    }

    /** O desenho passa do bloco: sem isto ele some quando so a parte de cima esta na tela. */
    @Override
    public net.minecraft.world.phys.AABB getRenderBoundingBox() { return new net.minecraft.world.phys.AABB(worldPosition).inflate(0.4).expandTowards(0, 0.7, 0); }

    protected abstract int cost();

    protected abstract boolean wantsWork(Level level);

    public boolean isActive() {
        return active;
    }

    public int energyStored() {
        return energy.getEnergyStored();
    }

    public void serverTick(Level level) {
        active = wantsWork(level) && energy.consume(cost());
        BlockState s = getBlockState();
        if (s.hasProperty(DcMachineBlock.ACTIVE) && s.getValue(DcMachineBlock.ACTIVE) != active) {
            level.setBlock(worldPosition, s.setValue(DcMachineBlock.ACTIVE, active), Block.UPDATE_ALL);
        }
    }

    @Nonnull
    @Override
    public <T> LazyOptional<T> getCapability(@Nonnull Capability<T> cap, @Nullable Direction side) {
        if (cap == ForgeCapabilities.ENERGY) return energyCap.cast();
        return super.getCapability(cap, side);
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        energyCap.invalidate();
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putInt("Energy", energy.getEnergyStored());
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        energy.setStored(tag.getInt("Energy"));
    }
}
