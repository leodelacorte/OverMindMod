package com.modtek.datacenter;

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
 * UPS / Nobreak de Data Center (10 MFE):
 * - Conecta-se a rede de dados (DataLinkBlock) e alimenta Racks adjacentes/da rede se a energia principal cair.
 * - Protege o progresso de treino da IA contra corrupcao por blackout!
 */
public class DatacenterUpsBlockEntity extends BlockEntity {
    public static final int CAPACITY = 10_000_000;
    public static final int TRANSFER = 200_000;

    private final EnergyStorage energy = new EnergyStorage(CAPACITY, TRANSFER, TRANSFER) {
        @Override public int receiveEnergy(int maxReceive, boolean simulate) {
            int r = super.receiveEnergy(maxReceive, simulate);
            if (r > 0 && !simulate) setChanged();
            return r;
        }
        @Override public int extractEnergy(int maxExtract, boolean simulate) {
            int e = super.extractEnergy(maxExtract, simulate);
            if (e > 0 && !simulate) setChanged();
            return e;
        }
    };
    private LazyOptional<IEnergyStorage> energyCap = LazyOptional.of(() -> energy);

    public DatacenterUpsBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.DATACENTER_UPS.get(), pos, state);
    }

    public int energy() { return energy.getEnergyStored(); }
    public int pct() { return Math.round(energy.getEnergyStored() * 100f / CAPACITY); }
    public boolean hasBackupPower() { return energy.getEnergyStored() >= 1_000; }

    public void serverTick(Level level) {
        syncLevel(level, energy.getEnergyStored() * 32 / CAPACITY);

        if (energy.getEnergyStored() <= 0) return;
        int budget = Math.min(TRANSFER, energy.getEnergyStored());
        // 1. Alimenta racks encostados diretamente nas 6 faces
        for (Direction d : Direction.values()) {
            if (budget <= 0) break;
            BlockEntity be = level.getBlockEntity(worldPosition.relative(d));
            if (!(be instanceof DatacenterRackBlockEntity)) continue;
            IEnergyStorage dst = be.getCapability(ForgeCapabilities.ENERGY, d.getOpposite()).orElse(null);
            if (dst == null || !dst.canReceive()) continue;
            int sent = dst.receiveEnergy(budget, false);
            if (sent > 0) {
                energy.extractEnergy(sent, false);
                budget -= sent;
            }
        }
        // 2. Backup pela rede de dados: socorre qualquer rack do mesmo cluster que esteja abaixo de 50% de carga
        if (budget > 0 && level.getGameTime() % 4 == 0) {
            DataNetwork.Cluster cluster = DataNetwork.adjacent(level, worldPosition);
            if (cluster != null) {
                for (DatacenterRackBlockEntity rack : cluster.racks()) {
                    if (budget <= 0) break;
                    IEnergyStorage dst = rack.getCapability(ForgeCapabilities.ENERGY, null).orElse(null);
                    if (dst == null || !dst.canReceive()) continue;
                    if (dst.getEnergyStored() >= dst.getMaxEnergyStored() / 2) continue;
                    int sent = dst.receiveEnergy(budget, false);
                    if (sent > 0) {
                        energy.extractEnergy(sent, false);
                        budget -= sent;
                    }
                }
            }
        }
    }

    @Override protected void saveAdditional(@Nonnull CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putInt("Energy", energy.getEnergyStored());
    }
    @Override public void load(@Nonnull CompoundTag tag) {
        super.load(tag);
        if (tag.contains("Energy")) { energy.extractEnergy(CAPACITY, false); energy.receiveEnergy(tag.getInt("Energy"), false); }
    }
    @Nonnull @Override public <T> LazyOptional<T> getCapability(@Nonnull Capability<T> cap, @Nullable Direction side) {
        if (cap == ForgeCapabilities.ENERGY) return energyCap.cast();
        return super.getCapability(cap, side);
    }
    @Override public void invalidateCaps() { super.invalidateCaps(); energyCap.invalidate(); }
    @Override public void reviveCaps() { super.reviveCaps(); energyCap = LazyOptional.of(() -> energy); }

    /** O desenho passa do bloco: sem isto ele some quando so a parte de cima esta na tela. */
    @Override
    public net.minecraft.world.phys.AABB getRenderBoundingBox() { return new net.minecraft.world.phys.AABB(worldPosition).inflate(0.4).expandTowards(0, 0.7, 0); }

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
