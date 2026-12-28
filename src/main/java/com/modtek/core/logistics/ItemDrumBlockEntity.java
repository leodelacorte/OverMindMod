package com.modtek.core.logistics;

import com.modtek.core.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.items.IItemHandler;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

/** Tambor: um tipo de item so, em grande quantidade (64 ou 512 pilhas). O conteudo vai junto ao quebrar. */
public class ItemDrumBlockEntity extends BlockEntity implements IItemHandler {
    private ItemStack type = ItemStack.EMPTY;
    private int count;
    private LazyOptional<IItemHandler> cap = LazyOptional.of(() -> this);

    public ItemDrumBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.ITEM_DRUM.get(), pos, state);
    }

    public int count() { return count; }
    public ItemStack type() { return type; }

    public int capacity() {
        int stacks = ((ItemDrumBlock) getBlockState().getBlock()).stacks;
        return stacks * (type.isEmpty() ? 64 : type.getMaxStackSize());
    }

    private void changed() {
        setChanged();
        if (level == null) return;
        level.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
        if (!level.isClientSide) level.scheduleTick(worldPosition, getBlockState().getBlock(), 5);
    }

    @Override public int getSlots() { return 1; }

    @Nonnull
    @Override
    public ItemStack getStackInSlot(int slot) {
        return count <= 0 ? ItemStack.EMPTY : type.copyWithCount(count);
    }

    @Nonnull
    @Override
    public ItemStack insertItem(int slot, @Nonnull ItemStack stack, boolean simulate) {
        if (stack.isEmpty() || !isItemValid(slot, stack)) return stack;
        if (count > 0 && !ItemStack.isSameItemSameTags(type, stack)) return stack;
        int room = ((ItemDrumBlock) getBlockState().getBlock()).stacks * stack.getMaxStackSize() - count;
        int moved = Math.min(room, stack.getCount());
        if (moved <= 0) return stack;
        if (!simulate) {
            if (count == 0) type = stack.copyWithCount(1);
            count += moved;
            changed();
        }
        return moved == stack.getCount() ? ItemStack.EMPTY : stack.copyWithCount(stack.getCount() - moved);
    }

    @Nonnull
    @Override
    public ItemStack extractItem(int slot, int amount, boolean simulate) {
        int moved = Math.min(amount, Math.min(count, type.getMaxStackSize()));
        if (moved <= 0) return ItemStack.EMPTY;
        ItemStack out = type.copyWithCount(moved);
        if (!simulate) {
            count -= moved;
            if (count == 0) type = ItemStack.EMPTY;
            changed();
        }
        return out;
    }

    @Override public int getSlotLimit(int slot) { return capacity(); }

    @Override
    public boolean isItemValid(int slot, @Nonnull ItemStack stack) {
        return stack.getTagElement("BlockEntityTag") == null;      // nada de tambor/cubo cheio dentro de tambor
    }

    public int signal() {
        return count == 0 ? 0 : 1 + (int) (14L * count / capacity());
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        if (count > 0) {
            tag.put("Type", type.save(new CompoundTag()));
            tag.putInt("Count", count);
        }
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        type = ItemStack.of(tag.getCompound("Type"));
        count = type.isEmpty() ? 0 : tag.getInt("Count");
    }

    /** Sempre com "Count": uma etiqueta vazia nao chegaria ao cliente, e o tambor esvaziado continuaria mostrando o item. */
    @Override
    public CompoundTag getUpdateTag() {
        CompoundTag tag = super.getUpdateTag();
        saveAdditional(tag);
        tag.putInt("Count", count);
        return tag;
    }

    @Nullable
    @Override
    public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getUpdatePacket() {
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
    }

    @Nonnull
    @Override
    public <T> LazyOptional<T> getCapability(@Nonnull Capability<T> c, @Nullable Direction side) {
        return c == ForgeCapabilities.ITEM_HANDLER ? cap.cast() : super.getCapability(c, side);
    }

    @Override public void invalidateCaps() { super.invalidateCaps(); cap.invalidate(); }
    @Override public void reviveCaps() { super.reviveCaps(); cap = LazyOptional.of(() -> this); }
}
