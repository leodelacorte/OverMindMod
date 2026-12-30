package com.modtek.colony;

import com.modtek.core.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/** Bancada das montadoras: cada uma faz uma etapa, escolhida clicando nela com a peca de encaixe. */
public class AntBenchBlockEntity extends BlockEntity {
    public static final int WORK = 800, BASE_MAX = 4;

    private int job = -1, progress;
    private ItemStack base = ItemStack.EMPTY, part = ItemStack.EMPTY, out = ItemStack.EMPTY;

    public AntBenchBlockEntity(BlockPos pos, BlockState s) { super(ModBlockEntities.ANT_BENCH.get(), pos, s); }

    @Nullable
    public LineRecipes.Step step() { return job < 0 || job >= LineRecipes.ALL.size() ? null : LineRecipes.ALL.get(job); }

    public void setStep(@Nullable LineRecipes.Step r) {
        dropInside();
        job = r == null ? -1 : LineRecipes.ALL.indexOf(r);
        changed();
    }

    /** Quantas unidades deste item a bancada ainda quer receber. */
    public int wants(ItemStack s) {
        LineRecipes.Step r = step();
        if (r == null || s.isEmpty()) return 0;
        if (s.is(r.baseItem())) return Math.max(0, BASE_MAX - base.getCount());
        if (s.is(r.partItem())) return Math.max(0, BASE_MAX * r.count() - part.getCount());
        return 0;
    }

    /** Poe o que couber e devolve a sobra. */
    public ItemStack give(ItemStack s) {
        int n = Math.min(wants(s), s.getCount());
        if (n == 0) return s;
        boolean isBase = s.is(step().baseItem());
        ItemStack slot = isBase ? base : part;
        if (slot.isEmpty()) slot = s.copyWithCount(n);
        else slot.grow(n);
        if (isBase) base = slot;
        else part = slot;
        changed();
        return s.copyWithCount(s.getCount() - n);
    }

    public boolean ready() {
        LineRecipes.Step r = step();
        return r != null && !base.isEmpty() && part.getCount() >= r.count()
                && (out.isEmpty() || out.is(r.resultItem()) && out.getCount() < out.getMaxStackSize());
    }

    /** Um tick de montadora trabalhando. */
    public ItemStack work(int power) {
        if (!ready() || level == null) return ItemStack.EMPTY;
        boolean first = progress == 0;
        progress += power;
        if (progress < WORK) {
            if (first) changed();
            return ItemStack.EMPTY;
        }
        LineRecipes.Step r = step();
        progress = 0;
        base.shrink(1);
        part.shrink(r.count());
        if (out.isEmpty()) out = r.output();
        else out.grow(1);
        level.playSound(null, worldPosition, SoundEvents.ANVIL_USE, SoundSource.BLOCKS, 0.2f, 1.8f);
        changed();
        return r.output();
    }

    public ItemStack base() { return base; }

    /** A rainha troca a etapa: o que estava na mesa volta para os baus (o que nao couber fica no chao). */
    public void retool(@Nullable LineRecipes.Step r, java.util.function.UnaryOperator<ItemStack> store) {
        for (ItemStack s : new ItemStack[]{base, part}) {
            if (s.isEmpty() || level == null) continue;
            ItemStack left = store.apply(s.copy());
            if (!left.isEmpty()) Block.popResource(level, worldPosition, left);
        }
        base = part = ItemStack.EMPTY;
        progress = 0;
        job = r == null ? -1 : LineRecipes.ALL.indexOf(r);
        changed();
    }

    public ItemStack output() { return out; }

    public ItemStack takeOutput(int max) {
        ItemStack got = out.split(max);
        if (!got.isEmpty()) changed();
        return got;
    }

    /** O que aparece em cima da mesa. */
    public ItemStack shown() { return !out.isEmpty() ? out : base; }

    public ItemStack shownPart() { return part; }

    public void dropInside() {
        if (level != null) for (ItemStack s : new ItemStack[]{base, part, out}) if (!s.isEmpty()) Block.popResource(level, worldPosition, s);
        base = part = out = ItemStack.EMPTY;
        progress = 0;
    }

    private void changed() {
        setChanged();
        if (level != null && !level.isClientSide) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 2);
    }

    @Override
    protected void saveAdditional(CompoundTag t) {
        super.saveAdditional(t);
        t.putInt("Job", job);
        t.putInt("Progress", progress);
        t.put("Base", base.save(new CompoundTag()));
        t.put("Part", part.save(new CompoundTag()));
        t.put("Out", out.save(new CompoundTag()));
    }

    @Override
    public void load(CompoundTag t) {
        super.load(t);
        job = t.contains("Job") ? t.getInt("Job") : -1;
        progress = t.getInt("Progress");
        base = ItemStack.of(t.getCompound("Base"));
        part = ItemStack.of(t.getCompound("Part"));
        out = ItemStack.of(t.getCompound("Out"));
    }

    @Override
    public CompoundTag getUpdateTag() { return saveWithoutMetadata(); }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
}
