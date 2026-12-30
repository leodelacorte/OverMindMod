package com.modtek.factory;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.modtek.core.ModBlockEntities;
import com.modtek.core.logistics.ItemDrumBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemHandlerHelper;
import net.minecraftforge.items.wrapper.InvWrapper;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Armazem Central: junta as estantes ligadas a ele (uma encostada na outra) e os baus, barris e tambores vizinhos num
 * estoque so. Bracos, funis e a pedreira usam como um bau gigante.
 */
public class WarehouseBlockEntity extends BlockEntity {
    public static final int MAX = 128;
    public record Entry(ItemStack item, int count) {}

    private record Member(BlockEntity be, IItemHandler items) {}

    private final List<Member> members = new ArrayList<>();
    private long scanned = Long.MIN_VALUE;

    /** Todas as casas em fila. Uma casa de um bau quebrado fica vazia ate a proxima contagem. */
    private final IItemHandler all = new IItemHandler() {
        @Override
        public int getSlots() {
            scan();
            int n = 0;
            for (Member m : members) n += m.items.getSlots();
            return n;
        }

        @Nullable
        private Member at(int[] slot) {
            for (Member m : members) {
                if (slot[0] < m.items.getSlots()) return m.be.isRemoved() ? null : m;
                slot[0] -= m.items.getSlots();
            }
            return null;
        }

        @Override
        public @NotNull ItemStack getStackInSlot(int slot) {
            int[] s = {slot};
            Member m = at(s);
            return m == null ? ItemStack.EMPTY : m.items.getStackInSlot(s[0]);
        }

        @Override
        public @NotNull ItemStack insertItem(int slot, @NotNull ItemStack stack, boolean sim) {
            int[] s = {slot};
            Member m = at(s);
            return m == null ? stack : m.items.insertItem(s[0], stack, sim);
        }

        @Override
        public @NotNull ItemStack extractItem(int slot, int amount, boolean sim) {
            int[] s = {slot};
            Member m = at(s);
            return m == null ? ItemStack.EMPTY : m.items.extractItem(s[0], amount, sim);
        }

        @Override
        public int getSlotLimit(int slot) {
            int[] s = {slot};
            Member m = at(s);
            return m == null ? 0 : m.items.getSlotLimit(s[0]);
        }

        @Override
        public boolean isItemValid(int slot, @NotNull ItemStack stack) {
            int[] s = {slot};
            Member m = at(s);
            return m != null && m.items.isItemValid(s[0], stack);
        }
    };
    private final LazyOptional<IItemHandler> cap = LazyOptional.of(() -> all);

    public WarehouseBlockEntity(BlockPos pos, BlockState s) { super(ModBlockEntities.WAREHOUSE.get(), pos, s); }

    private final List<ItemStack> top = new ArrayList<>();

    /** Os tres itens que o armazem mais tem, para o visor. */
    public List<ItemStack> top() { return top; }

    public void tick() {
        if (level == null || level.getGameTime() % 40 != 0) return;
        List<ItemStack> now = stock().stream().limit(3).map(Entry::item).toList();
        boolean same = now.size() == top.size();
        for (int i = 0; same && i < now.size(); i++) same = ItemStack.isSameItemSameTags(now.get(i), top.get(i));
        if (same) return;
        top.clear();
        top.addAll(now);
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 2);
    }

    private void effect(float pitch) {
        if (!(level instanceof net.minecraft.server.level.ServerLevel sl)) return;
        sl.sendParticles(net.minecraft.core.particles.ParticleTypes.ENCHANT, worldPosition.getX() + .75, worldPosition.getY() + 1.4,
                worldPosition.getZ() + .25, 14, .15, .15, .15, .4);
        sl.playSound(null, worldPosition, net.minecraft.sounds.SoundEvents.BARREL_OPEN, net.minecraft.sounds.SoundSource.BLOCKS, .5f, pitch);
    }

    @Override
    public net.minecraft.nbt.CompoundTag getUpdateTag() {
        var list = new net.minecraft.nbt.ListTag();
        for (ItemStack s : top) list.add(s.save(new net.minecraft.nbt.CompoundTag()));
        var t = new net.minecraft.nbt.CompoundTag();
        t.put("Top", list);
        return t;
    }

    @Override
    public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getUpdatePacket() {
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void load(net.minecraft.nbt.CompoundTag t) {
        super.load(t);
        if (!t.contains("Top")) return;
        top.clear();
        for (var s : t.getList("Top", 10)) top.add(ItemStack.of((net.minecraft.nbt.CompoundTag) s));
    }

    public IItemHandler items() { return all; }

    public int inventories() {
        scan();
        return members.size();
    }

    /** Refaz a lista uma vez por segundo. */
    private void scan() {
        if (level == null || scanned != Long.MIN_VALUE && level.getGameTime() - scanned < 20 && members.stream().noneMatch(m -> m.be.isRemoved())) return;
        scanned = level.getGameTime();
        members.clear();
        Set<BlockPos> seen = new HashSet<>();
        ArrayDeque<BlockPos> open = new ArrayDeque<>();
        seen.add(worldPosition);
        open.add(worldPosition);
        while (!open.isEmpty() && members.size() < MAX) {
            BlockPos from = open.poll();
            for (Direction d : Direction.values()) {
                BlockPos p = from.relative(d);
                if (members.size() >= MAX || !level.isLoaded(p) || !seen.add(p)) continue;
                BlockEntity be = level.getBlockEntity(p);
                if (be instanceof ShelfBlockEntity shelf) {
                    members.add(new Member(be, shelf.items));
                    open.add(p);
                } else if (be instanceof ChestBlockEntity || be instanceof BarrelBlockEntity) {
                    members.add(new Member(be, new InvWrapper((Container) be)));         // cada metade do bau duplo conta uma vez
                } else if (be != null && be.getBlockState().getBlock() instanceof ItemDrumBlock) {
                    be.getCapability(ForgeCapabilities.ITEM_HANDLER, null).ifPresent(h -> members.add(new Member(be, h)));
                }
            }
        }
    }

    /** O estoque somado por item, o que tem mais primeiro. */
    public List<Entry> stock() {
        List<ItemStack> kinds = new ArrayList<>();
        List<Integer> count = new ArrayList<>();
        int n = all.getSlots();
        for (int i = 0; i < n; i++) {
            ItemStack s = all.getStackInSlot(i);
            if (s.isEmpty()) continue;
            int at = -1;
            for (int k = 0; k < kinds.size() && at < 0; k++) if (ItemStack.isSameItemSameTags(kinds.get(k), s)) at = k;
            if (at < 0) {
                kinds.add(s.copyWithCount(1));
                count.add(s.getCount());
            } else count.set(at, count.get(at) + s.getCount());
        }
        List<Entry> out = new ArrayList<>();
        for (int k = 0; k < kinds.size(); k++) out.add(new Entry(kinds.get(k), count.get(k)));
        out.sort((a, b) -> b.count - a.count);
        return out;
    }

    /** Entrega ao jogador ate {@code amount} (no maximo uma pilha) do item pedido. */
    public int withdraw(Player p, ItemStack want, int amount) {
        int left = Math.min(amount, want.getMaxStackSize()), given = 0, n = all.getSlots();
        for (int i = 0; i < n && left > 0; i++) {
            if (!ItemStack.isSameItemSameTags(all.getStackInSlot(i), want)) continue;
            ItemStack got = all.extractItem(i, left, false);
            left -= got.getCount();
            given += got.getCount();
            if (!got.isEmpty() && !p.getInventory().add(got)) p.drop(got, false);
        }
        if (given > 0) effect(1.3f);
        return given;
    }

    /** Guarda a mochila (a barra de baixo fica com o jogador). */
    public void deposit(Player p) {
        var inv = p.getInventory().items;
        for (int i = 9; i < inv.size(); i++) if (!inv.get(i).isEmpty()) inv.set(i, ItemHandlerHelper.insertItemStacked(all, inv.get(i), false));
        effect(.9f);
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
