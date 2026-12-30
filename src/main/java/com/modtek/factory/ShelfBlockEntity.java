package com.modtek.factory;

import com.modtek.core.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.items.ItemStackHandler;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** Estante de armazem: 54 casas. */
public class ShelfBlockEntity extends BlockEntity {
    public static final int SLOTS = 54;
    public final ItemStackHandler items = new ItemStackHandler(SLOTS) {
        @Override
        protected void onContentsChanged(int slot) { setChanged(); }
    };
    private final LazyOptional<ItemStackHandler> cap = LazyOptional.of(() -> items);

    public ShelfBlockEntity(BlockPos pos, BlockState s) { super(ModBlockEntities.SHELF.get(), pos, s); }

    @Override
    protected void saveAdditional(CompoundTag t) {
        super.saveAdditional(t);
        t.put("Items", items.serializeNBT());
    }

    @Override
    public void load(CompoundTag t) {
        super.load(t);
        items.deserializeNBT(t.getCompound("Items"));
    }

    @Override
    public @NotNull <T> LazyOptional<T> getCapability(@NotNull Capability<T> c, @Nullable Direction side) {
        return c == ForgeCapabilities.ITEM_HANDLER ? cap.cast() : super.getCapability(c, side);
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        cap.invalidate();
    }
}
