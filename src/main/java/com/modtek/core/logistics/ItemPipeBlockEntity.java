package com.modtek.core.logistics;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;

import com.modtek.core.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.items.IItemHandler;

/** Move ate 4 itens a cada 10 ticks das pontas EXTRACT para qualquer inventario conectado na rede de tubos. */
public class ItemPipeBlockEntity extends BlockEntity {
    private static final int MAX_SCAN = 256;
    private final ItemStack[] filters = new ItemStack[6];
    private int timer;
    /** Face de extracao no modo "dividir": alterna o destino em vez de encher sempre o mais perto. */
    private final boolean[] split = new boolean[6];
    private final int[] turn = new int[6];

    public ItemPipeBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.ITEM_PIPE.get(), pos, state);
        java.util.Arrays.fill(filters, ItemStack.EMPTY);
    }

    public void setFilter(Direction d, ItemStack sample) {
        ItemStack copy = sample.copy();
        copy.setCount(1);
        filters[d.get3DDataValue()] = copy;
        setChanged();
    }

    public boolean toggleSplit(Direction d) {
        boolean now = !split[d.get3DDataValue()];
        split[d.get3DDataValue()] = now;
        setChanged();
        return now;
    }

    public void clearFilter(Direction d) {
        split[d.get3DDataValue()] = false;
        filters[d.get3DDataValue()] = ItemStack.EMPTY;
        setChanged();
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        CompoundTag ft = new CompoundTag();
        for (int i = 0; i < 6; i++) {
            if (!filters[i].isEmpty()) ft.put("F" + i, filters[i].save(new CompoundTag()));
        }
        tag.put("Filters", ft);
        byte mask = 0;
        for (int i = 0; i < 6; i++) if (split[i]) mask |= (byte) (1 << i);
        tag.putByte("Split", mask);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        java.util.Arrays.fill(filters, ItemStack.EMPTY);
        for (int i = 0; i < 6; i++) split[i] = (tag.getByte("Split") & (1 << i)) != 0;
        if (tag.contains("Filters")) {
            CompoundTag ft = tag.getCompound("Filters");
            for (int i = 0; i < 6; i++) {
                if (ft.contains("F" + i)) filters[i] = ItemStack.of(ft.getCompound("F" + i));
            }
        }
    }

    public void serverTick(Level level, BlockPos pos, BlockState state) {
        if (++timer < 10) return;
        timer = 0;

        for (Direction outDir : Direction.values()) {
            if (state.getValue(ItemPipeBlock.ARMS.get(outDir)) != PipeMode.EXTRACT) continue;
            BlockEntity srcBe = level.getBlockEntity(pos.relative(outDir));
            if (srcBe == null) continue;
            IItemHandler src = srcBe.getCapability(ForgeCapabilities.ITEM_HANDLER, outDir.getOpposite()).orElse(null);
            if (src == null) continue;
            tryExtract(level, pos, pos.relative(outDir), outDir, src);
        }
    }

    private void tryExtract(Level level, BlockPos start, BlockPos srcPos, Direction outDir, IItemHandler src) {
        ItemStack filter = filters[outDir.get3DDataValue()];
        for (int slot = 0; slot < src.getSlots(); slot++) {
            ItemStack sim = src.extractItem(slot, 4, true);
            if (sim.isEmpty()) continue;
            if (!filter.isEmpty() && !ItemStack.isSameItem(sim, filter)) continue;
            int moved = pushIntoNetwork(level, start, srcPos, sim, outDir.get3DDataValue());
            if (moved > 0) {
                src.extractItem(slot, moved, false);
                return;
            }
        }
    }

    private record Target(BlockPos pipe, BlockPos pos, IItemHandler handler) {}

    private int pushIntoNetwork(Level level, BlockPos start, BlockPos srcPos, ItemStack stack, int face) {
        Set<BlockPos> seen = new HashSet<>(), found = new HashSet<>();
        java.util.Map<BlockPos, BlockPos> from = new java.util.HashMap<>();
        java.util.List<Target> targets = new java.util.ArrayList<>();          // na ordem de distancia
        ArrayDeque<BlockPos> q = new ArrayDeque<>();
        seen.add(start);
        q.add(start);
        while (!q.isEmpty() && seen.size() < MAX_SCAN) {
            BlockPos p = q.poll();
            BlockState ps = level.getBlockState(p);
            if (!(ps.getBlock() instanceof ItemPipeBlock)) continue;
            for (Direction d : Direction.values()) {
                PipeMode mode = ps.getValue(ItemPipeBlock.ARMS.get(d));
                if (!mode.connects()) continue;
                BlockPos n = p.relative(d);
                if (n.equals(srcPos) || !level.isLoaded(n)) continue;
                BlockState ns = level.getBlockState(n);
                if (ns.getBlock() instanceof ItemPipeBlock) {
                    if (seen.add(n)) {
                        from.put(n, p);
                        q.add(n);
                    }
                } else if (mode == PipeMode.NORMAL) {
                    BlockEntity dstBe = level.getBlockEntity(n);
                    if (dstBe == null) continue;
                    IItemHandler dst = dstBe.getCapability(ForgeCapabilities.ITEM_HANDLER, d.getOpposite()).orElse(null);
                    if (dst != null && found.add(n)) targets.add(new Target(p, n, dst));
                }
            }
        }
        int count = targets.size();
        for (int i = 0; i < count; i++) {
            int index = split[face] ? Math.floorMod(turn[face] + i, count) : i;
            Target target = targets.get(index);
            ItemStack rem = stack.copy();
            for (int s = 0; s < target.handler().getSlots() && !rem.isEmpty(); s++) {
                rem = target.handler().insertItem(s, rem, false);
            }
            int moved = stack.getCount() - rem.getCount();
            if (moved > 0) {
                if (split[face]) turn[face] = index + 1;
                show(level, stack, srcPos, target.pipe(), target.pos(), from);
                return moved;
            }
        }
        return 0;
    }

    /** Conta aos jogadores por perto o caminho que o item fez, para ele aparecer andando no tubo. */
    private static void show(Level level, ItemStack stack, BlockPos src, BlockPos last, BlockPos dst, java.util.Map<BlockPos, BlockPos> from) {
        java.util.List<BlockPos> path = new java.util.ArrayList<>();
        path.add(dst);
        for (BlockPos p = last; p != null && path.size() < 64; p = from.get(p)) path.add(p);
        path.add(src);
        java.util.Collections.reverse(path);
        com.modtek.core.diary.Diary.near(level, src, "pipe");
        com.modtek.core.ModNetwork.near(level, src, 32, new com.modtek.core.ModNetwork.PipeFlowPacket(stack.copyWithCount(1), path));
    }
}
