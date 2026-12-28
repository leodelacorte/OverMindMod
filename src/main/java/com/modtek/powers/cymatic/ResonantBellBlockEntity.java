package com.modtek.powers.cymatic;

import com.modtek.core.ModBlockEntities;
import com.modtek.core.energy.MachineEnergyStorage;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.energy.IEnergyStorage;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemHandlerHelper;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

/**
 * A cada 2 s (gasta {@value #FE} FE por toque): toca a frequencia afinada num raio de 4 blocos; so as plantas
 * MADURAS daquela frequencia ressoam e se soltam (as verdes ficam). Replanta na hora e poe a colheita no inventario
 * logo abaixo do sino (ou deixa cair).
 */
public class ResonantBellBlockEntity extends BlockEntity {
    public static final int FE = 400, R = 4;
    private final MachineEnergyStorage energy = new MachineEnergyStorage(20_000, 1_000, this::setChanged);
    private final LazyOptional<IEnergyStorage> energyCap = LazyOptional.of(() -> energy);
    private int freq, harvested;

    public ResonantBellBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.RESONANT_BELL.get(), pos, state);
    }

    public int freq() { return freq; }
    public int harvested() { return harvested; }

    public void setFreq(int hz) {
        freq = hz;
        setChanged();
    }

    void serverTick(Level level) {
        if (freq == 0 || level.getGameTime() % 40 != 0 || !energy.consume(FE)) return;
        BlockEntity below = level.getBlockEntity(worldPosition.below());
        IItemHandler out = below == null ? null : below.getCapability(ForgeCapabilities.ITEM_HANDLER, Direction.UP).orElse(null);
        boolean rang = false;
        for (BlockPos p : BlockPos.betweenClosed(worldPosition.offset(-R, -1, -R), worldPosition.offset(R, 1, R))) {
            BlockState st = level.getBlockState(p);
            if (!(st.getBlock() instanceof CropBlock crop) || !crop.isMaxAge(st) || Resonance.of(st.getBlock()) != freq) continue;
            for (ItemStack drop : Block.getDrops(st, (ServerLevel) level, p, null)) {
                ItemStack rest = out == null ? drop : ItemHandlerHelper.insertItemStacked(out, drop, false);
                if (!rest.isEmpty()) Block.popResource(level, p, rest);
            }
            level.setBlock(p, crop.getStateForAge(0), Block.UPDATE_ALL);
            harvested++;
            rang = true;
        }
        if (rang) {
            if (level instanceof net.minecraft.server.level.ServerLevel sl) sl.sendParticles(com.modtek.core.ModParticles.SOUND_RING.get(), worldPosition.getX() + .5, worldPosition.getY() + .45, worldPosition.getZ() + .5, 2, .05, .05, .05, 0);
            com.modtek.core.ModSounds.play(level, worldPosition, "resonant_bell.ring", 0.7f, 0.5f + freq / 1000f);   // sino proprio (3 badaladas)
            setChanged();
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

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putInt("Hz", freq);
        tag.putInt("Harvested", harvested);
        tag.putInt("Energy", energy.getEnergyStored());
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        freq = tag.getInt("Hz");
        harvested = tag.getInt("Harvested");
        energy.setStored(tag.getInt("Energy"));
    }
}
