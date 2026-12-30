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
        protected void onContentsChanged(int slot) {
            setChanged();
            refresh();
        }
    };
    private final LazyOptional<ItemStackHandler> cap = LazyOptional.of(() -> items);

    /** Quantas pilhas aparecem nas prateleiras. */
    public static final int SHOWN = 8;
    private final java.util.List<net.minecraft.world.item.ItemStack> shown = new java.util.ArrayList<>();

    public java.util.List<net.minecraft.world.item.ItemStack> shown() { return shown; }

    private java.util.List<net.minecraft.world.item.ItemStack> first() {
        java.util.List<net.minecraft.world.item.ItemStack> out = new java.util.ArrayList<>();
        for (int i = 0; i < SLOTS && out.size() < SHOWN; i++)
            if (!items.getStackInSlot(i).isEmpty()) out.add(items.getStackInSlot(i).copyWithCount(1));
        return out;
    }

    /** So avisa o jogo quando muda o que se ve. */
    private void refresh() {
        if (level == null || level.isClientSide) return;
        var now = first();
        boolean same = now.size() == shown.size();
        for (int i = 0; same && i < now.size(); i++) same = net.minecraft.world.item.ItemStack.isSameItemSameTags(now.get(i), shown.get(i));
        if (same) return;
        shown.clear();
        shown.addAll(now);
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 2);
    }

    @Override
    public CompoundTag getUpdateTag() {
        var list = new net.minecraft.nbt.ListTag();
        for (var s : first()) list.add(s.save(new CompoundTag()));
        CompoundTag t = new CompoundTag();
        t.put("Shown", list);
        return t;
    }

    @Override
    public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getUpdatePacket() {
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
    }

    public ShelfBlockEntity(BlockPos pos, BlockState s) { super(ModBlockEntities.SHELF.get(), pos, s); }

    @Override
    protected void saveAdditional(CompoundTag t) {
        super.saveAdditional(t);
        t.put("Items", items.serializeNBT());
    }

    @Override
    public void load(CompoundTag t) {
        super.load(t);
        if (t.contains("Items")) items.deserializeNBT(t.getCompound("Items"));
        shown.clear();
        if (t.contains("Shown"))
            for (var s : t.getList("Shown", 10)) shown.add(net.minecraft.world.item.ItemStack.of((CompoundTag) s));
        else shown.addAll(first());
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
