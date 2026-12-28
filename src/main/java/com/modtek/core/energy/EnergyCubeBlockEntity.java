package com.modtek.core.energy;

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
import net.minecraftforge.energy.EnergyStorage;
import net.minecraftforge.energy.IEnergyStorage;

/**
 * Cubo de Energia (Bateria T1..T4 estilo Mekanism):
 * - T1: 2 MFE (16.384 FE/t)
 * - T2: 16 MFE (65.536 FE/t)
 * - T3: 128 MFE (524.288 FE/t)
 * - T4: 1 GFE / 1.000 MFE (4.194.304 FE/t)
 * Empurra energia pela face frontal (FACING) para cabos/maquinas e recebe pelas demais faces.
 */
public class EnergyCubeBlockEntity extends BlockEntity {
    public static final int[] CAPACITY = {0, 2_000_000, 16_000_000, 128_000_000, 1_000_000_000};
    public static final int[] TRANSFER = {0, 16_384, 65_536, 524_288, 4_194_304};

    private final int tier;
    private final CubeStorage storage;
    private LazyOptional<IEnergyStorage> inputCap;
    private LazyOptional<IEnergyStorage> outputCap;

    public EnergyCubeBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.ENERGY_CUBE.get(), pos, state);
        this.tier = state.getBlock() instanceof EnergyCubeBlock cb ? cb.tier() : 1;
        this.storage = new CubeStorage(CAPACITY[tier], TRANSFER[tier]);
        this.inputCap = LazyOptional.of(() -> new FaceView(storage, true, false));
        this.outputCap = LazyOptional.of(() -> new FaceView(storage, false, true));
    }

    public int tier() { return tier; }
    public int energy() { return storage.getEnergyStored(); }
    public int capacity() { return storage.getMaxEnergyStored(); }
    public int transfer() { return TRANSFER[tier]; }

    public static String formatFe(int fe) {
        if (fe >= 1_000_000_000) return String.format("%.2f GFE", fe / 1_000_000_000.0);
        if (fe >= 1_000_000) return String.format("%.2f MFE", fe / 1_000_000.0);
        if (fe >= 1_000) return String.format("%.1f kFE", fe / 1_000.0);
        return fe + " FE";
    }

    public void serverTick(Level level) {
        syncLevel(level, (int) ((long) storage.getEnergyStored() * 32 / Math.max(1, storage.getMaxEnergyStored())));

        if (storage.getEnergyStored() <= 0) return;
        Direction outDir = getBlockState().getValue(EnergyCubeBlock.FACING);
        BlockPos targetPos = worldPosition.relative(outDir);
        BlockEntity be = level.getBlockEntity(targetPos);
        if (be == null) return;
        be.getCapability(ForgeCapabilities.ENERGY, outDir.getOpposite()).ifPresent(dest -> {
            if (!dest.canReceive()) return;
            int send = Math.min(TRANSFER[tier], storage.getEnergyStored());
            int accepted = dest.receiveEnergy(send, false);
            if (accepted > 0) {
                storage.consume(accepted);
                setChanged();
            }
        });
    }

    @Override
    protected void saveAdditional(@Nonnull CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putInt("Energy", storage.getEnergyStored());
    }

    @Override
    public void load(@Nonnull CompoundTag tag) {
        super.load(tag);
        storage.setEnergy(tag.getInt("Energy"));
    }

    @Nonnull
    @Override
    public <T> LazyOptional<T> getCapability(@Nonnull Capability<T> cap, @Nullable Direction side) {
        if (cap == ForgeCapabilities.ENERGY) {
            Direction outDir = getBlockState().getValue(EnergyCubeBlock.FACING);
            if (side == outDir) return outputCap.cast();
            return inputCap.cast();
        }
        return super.getCapability(cap, side);
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        inputCap.invalidate();
        outputCap.invalidate();
    }

    @Override
    public void reviveCaps() {
        super.reviveCaps();
        inputCap = LazyOptional.of(() -> new FaceView(storage, true, false));
        outputCap = LazyOptional.of(() -> new FaceView(storage, false, true));
    }

    private final class CubeStorage extends EnergyStorage {
        CubeStorage(int cap, int rate) {
            super(cap, rate, rate);
        }

        @Override
        public int receiveEnergy(int maxReceive, boolean simulate) {
            int r = super.receiveEnergy(maxReceive, simulate);
            if (r > 0 && !simulate) setChanged();
            return r;
        }

        @Override
        public int extractEnergy(int maxExtract, boolean simulate) {
            int e = super.extractEnergy(maxExtract, simulate);
            if (e > 0 && !simulate) setChanged();
            return e;
        }

        void consume(int fe) {
            energy = Math.max(0, energy - fe);
        }

        void setEnergy(int fe) {
            energy = Math.max(0, Math.min(capacity, fe));
        }
    }

    private record FaceView(CubeStorage inner, boolean allowIn, boolean allowOut) implements IEnergyStorage {
        @Override public int receiveEnergy(int maxReceive, boolean simulate) { return allowIn ? inner.receiveEnergy(maxReceive, simulate) : 0; }
        @Override public int extractEnergy(int maxExtract, boolean simulate) { return allowOut ? inner.extractEnergy(maxExtract, simulate) : 0; }
        @Override public int getEnergyStored() { return inner.getEnergyStored(); }
        @Override public int getMaxEnergyStored() { return inner.getMaxEnergyStored(); }
        @Override public boolean canExtract() { return allowOut; }
        @Override public boolean canReceive() { return allowIn; }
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
