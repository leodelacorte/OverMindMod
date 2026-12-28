package com.modtek.core.logistics;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

import com.modtek.core.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.fluids.capability.templates.FluidTank;

/**
 * Tanque Industrial de Fluidos (64.000 mB = 64 baldes).
 * Aceita qualquer fluido por balde ou Tubo de Fluido e drena automaticamente para baixo por gravidade.
 */
public class FluidTankBlockEntity extends BlockEntity {
    public static final int CAPACITY = 64_000;

    private final FluidTank tank = new FluidTank(CAPACITY) {
        @Override
        protected void onContentsChanged() {
            setChanged();
        }
    };
    private LazyOptional<IFluidHandler> fluidCap = LazyOptional.of(() -> tank);
    private int tick;

    public FluidTankBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.FLUID_TANK.get(), pos, state);
    }

    public FluidTank tank() { return tank; }

    public void serverTick(Level level) {
        syncLevel(level, tank.getFluidAmount() * 32 / CAPACITY + (tank.isEmpty() ? 0 : 33 * (1 + (tank.getFluid().getFluid().hashCode() & 0xFFFF))));

        if (++tick < 10 || tank.isEmpty()) return;
        tick = 0;
        BlockEntity below = level.getBlockEntity(worldPosition.below());
        if (below == null) return;
        below.getCapability(ForgeCapabilities.FLUID_HANDLER, Direction.UP).ifPresent(dest -> {
            FluidStack sim = tank.drain(1_000, IFluidHandler.FluidAction.SIMULATE);
            if (!sim.isEmpty()) {
                int filled = dest.fill(sim, IFluidHandler.FluidAction.EXECUTE);
                if (filled > 0) tank.drain(filled, IFluidHandler.FluidAction.EXECUTE);
            }
        });
    }

    @Override
    protected void saveAdditional(@Nonnull CompoundTag tag) {
        super.saveAdditional(tag);
        tag.put("Tank", tank.writeToNBT(new CompoundTag()));
    }

    @Override
    public void load(@Nonnull CompoundTag tag) {
        super.load(tag);
        if (tag.contains("Tank")) tank.readFromNBT(tag.getCompound("Tank"));
    }

    @Nonnull
    @Override
    public <T> LazyOptional<T> getCapability(@Nonnull Capability<T> cap, @Nullable Direction side) {
        if (cap == ForgeCapabilities.FLUID_HANDLER) return fluidCap.cast();
        return super.getCapability(cap, side);
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        fluidCap.invalidate();
    }

    @Override
    public void reviveCaps() {
        super.reviveCaps();
        fluidCap = LazyOptional.of(() -> tank);
    }

    // ---- o cliente so precisa do nivel (1/32) para desenhar a carga/liquido
    private int shownBucket = -1;

    private void syncLevel(Level level, int bucket) {
        if (bucket != shownBucket && level.getGameTime() % 10 == 0) {
            shownBucket = bucket;
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 2);
        }
    }

    @Override
    public CompoundTag getUpdateTag() {
        return saveWithoutMetadata();
    }

    @Override
    public net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket getUpdatePacket() {
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
    }
}
