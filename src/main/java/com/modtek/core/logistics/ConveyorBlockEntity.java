package com.modtek.core.logistics;

import com.modtek.core.ModBlockEntities;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.entity.BlastFurnaceBlockEntity;
import net.minecraft.world.level.block.entity.SmokerBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.energy.EnergyStorage;
import net.minecraftforge.energy.IEnergyStorage;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemHandlerHelper;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Ate 4 pilhas por bloco, do mais adiantado para o mais atrasado. O servidor manda a lista so quando algo entra ou sai;
 * entre um aviso e outro o cliente anda sozinho com a mesma conta. A energia passa de uma esteira para a outra.
 */
public class ConveyorBlockEntity extends BlockEntity {
    public static final float SPEED = 1 / 16f, GAP = .25f;
    public static final int CAPACITY = 1_000, COST = 1, PULL = 16;

    /** Uma pilha na lona: pos 0..1 ao longo da esteira, side -0,5..0,5 para o lado (some enquanto anda). */
    public static final class Load {
        public ItemStack stack;
        public float pos, prev, side, prevSide;
        /** Ticks em que um braco robotico mantem a pilha parada no meio do bloco. */
        public int hold;

        Load(ItemStack stack, float pos, float side) {
            this.stack = stack;
            this.pos = prev = pos;
            this.side = prevSide = side;
        }
    }

    private final List<Load> loads = new ArrayList<>(4);
    private final EnergyStorage energy = new EnergyStorage(CAPACITY, 200, 200) {
        @Override
        public int receiveEnergy(int max, boolean sim) {
            int got = super.receiveEnergy(Math.max(0, max), sim);                      // pedido negativo nao tira energia
            if (got > 0 && !sim) setChanged();
            return got;
        }

        @Override
        public boolean canExtract() { return false; }

        @Override
        public int extractEnergy(int max, boolean sim) { return 0; }
    };
    private final LazyOptional<IEnergyStorage> energyCap = LazyOptional.of(() -> energy);
    private final LazyOptional<IItemHandler> itemCap = LazyOptional.of(Hands::new);

    public ConveyorBlockEntity(BlockPos pos, BlockState s) { super(ModBlockEntities.CONVEYOR.get(), pos, s); }

    protected ConveyorBlockEntity(net.minecraft.world.level.block.entity.BlockEntityType<?> type, BlockPos pos, BlockState s) { super(type, pos, s); }

    // ------------------------------------------------------------------ o que as pecas de logistica mudam
    /** Para onde a carga e a energia seguem. */
    protected List<BlockPos> targets() { return List.of(worldPosition.relative(facing())); }

    /** Ate onde esta pilha pode andar aqui. */
    protected float stopFor(Load a) { return 1f; }

    /** Trabalho proprio da peca, depois de a lona andar. */
    protected void operate() {}

    protected boolean canPull() { return true; }

    public List<Load> loads() { return loads; }

    /** Segura (ou solta, com 0) uma pilha; o aviso vai para o cliente. */
    public void hold(Load a, int ticks) {
        boolean send = ticks == 0 || a.hold < 20;
        if (!send) return;
        a.hold = ticks;
        changed();
    }

    /** Tira (parte de) uma pilha da lona. */
    public ItemStack take(Load a, int max) {
        if (!loads.contains(a)) return ItemStack.EMPTY;
        ItemStack out = a.stack.split(max);
        if (a.stack.isEmpty()) loads.remove(a);
        changed();
        return out;
    }

    /** A pilha vira outra coisa no mesmo lugar (um braco terminou de trabalhar nela). */
    public void swap(Load a, ItemStack s) {
        a.stack = s;
        a.hold = 0;
        changed();
    }

    /** Um braco encostado puxa energia da linha: um cabo so move tudo. */
    public int drain(int max) {
        int n = Math.min(max, energy.getEnergyStored());
        if (n > 0) spend(n);
        return n;
    }

    public int stored() { return energy.getEnergyStored(); }

    public void charge(int fe) { energy.receiveEnergy(fe, false); }

    protected Direction facing() { return getBlockState().getValue(ConveyorBlock.FACING); }

    // ------------------------------------------------------------------ andar
    void tick() {
        if (level == null) return;
        boolean on = level.isClientSide ? getBlockState().getValue(ConveyorBlock.RUNNING) : energy.getEnergyStored() > 0;
        if (!level.isClientSide) {
            for (BlockPos p : targets()) shareEnergy(p);
            if (getBlockState().getValue(ConveyorBlock.RUNNING) != on) level.setBlock(worldPosition, getBlockState().setValue(ConveyorBlock.RUNNING, on), Block.UPDATE_CLIENTS);
        }
        float limit = 1f;
        for (Load a : loads) {
            a.prev = a.pos;
            a.prevSide = a.side;
            float stop = a.hold > 0 ? .5f : stopFor(a);
            if (a.hold > 0) a.hold--;
            if (on) {
                a.pos = Math.max(a.pos, Math.min(Math.min(limit, stop), a.pos + SPEED));
                a.side = Math.abs(a.side) < .07f ? 0 : a.side - Math.signum(a.side) * .06f;
            }
            limit = a.pos - GAP;
        }
        if (level.isClientSide || !on) return;
        operate();
        if (!loads.isEmpty()) {
            spend(COST);
            if (loads.get(0).pos >= 1f) handOver();
        }
        if (canPull() && (level.getGameTime() + worldPosition.asLong()) % 8 == 0) pull();
    }

    protected void spend(int fe) {
        energy.deserializeNBT(net.minecraft.nbt.IntTag.valueOf(Math.max(0, energy.getEnergyStored() - fe)));
        setChanged();
    }

    /** Iguala a carga com a esteira da frente: um cabo em qualquer ponto move a linha toda. */
    private void shareEnergy(BlockPos to) {
        if (!level.isLoaded(to) || !(level.getBlockEntity(to) instanceof ConveyorBlockEntity n)) return;
        int d = (energy.getEnergyStored() - n.energy.getEnergyStored()) / 2;
        if (d > 0) {
            spend(n.energy.receiveEnergy(d, false));
        } else if (d < 0) {
            int k = Math.min(-d, 200);
            energy.receiveEnergy(k, false);
            n.spend(k);
        }
    }

    /** A pilha da ponta passa para a proxima esteira, para a maquina ou o bau, ou cai no chao se a frente esta livre. */
    protected void handOver() {
        give(worldPosition.relative(facing()), facing(), true);
    }

    /** Manda a pilha da ponta para {@code to}, andando na direcao {@code dir}. true se algo saiu daqui. */
    protected boolean give(BlockPos to, Direction dir, boolean mayDrop) {
        if (loads.isEmpty() || !level.isLoaded(to)) return false;
        Load a = loads.get(0);
        ItemStack left;
        if (level.getBlockEntity(to) instanceof ConveyorBlockEntity n) {
            if (dir.getAxis().isVertical()) left = n.offer(a.stack, n instanceof LogisticsBlockEntity l && l.climb() != 0 ? 0 : .5f, 0, false);
            else {
                if (n.facing() == dir.getOpposite()) return false;
                boolean straight = n.facing() == dir;
                float side = straight ? 0 : n.facing().getClockWise() == dir ? -.5f : .5f;       // entra pelo lado e desliza para o meio
                left = n.offer(a.stack, straight ? 0 : .5f, side, false);
            }
        } else {
            IItemHandler h = handler(to, entry(to, a.stack, dir));
            if (h != null) left = ItemHandlerHelper.insertItemStacked(h, a.stack.copy(), false);
            else if (mayDrop && level.getBlockState(to).getCollisionShape(level, to).isEmpty()) {
                ItemEntity e = new ItemEntity(level, worldPosition.getX() + .5 + dir.getStepX() * .7, worldPosition.getY() + .55, worldPosition.getZ() + .5 + dir.getStepZ() * .7, a.stack.copy());
                e.setDeltaMovement(dir.getStepX() * .08, .05, dir.getStepZ() * .08);
                e.setDefaultPickUpDelay();
                level.addFreshEntity(e);
                left = ItemStack.EMPTY;
            } else return false;
        }
        if (left.getCount() == a.stack.getCount()) return false;
        if (left.isEmpty()) loads.remove(0);
        else a.stack = left;
        changed();
        return true;
    }

    /** Face por onde o item entra. Na fornalha do jogo a lateral so aceita combustivel: o que assa entra por cima. */
    private Direction entry(BlockPos to, ItemStack s, Direction dir) { return entry(level, to, s, dir); }

    public static Direction entry(net.minecraft.world.level.Level level, BlockPos to, ItemStack s, Direction dir) {
        if (level.getBlockEntity(to) instanceof AbstractFurnaceBlockEntity f) {
            var type = f instanceof BlastFurnaceBlockEntity ? RecipeType.BLASTING
                    : f instanceof SmokerBlockEntity ? RecipeType.SMOKING : RecipeType.SMELTING;
            if (level.getRecipeManager().getRecipeFor(type, new SimpleContainer(s), level).isPresent()) return Direction.UP;
        }
        return dir.getOpposite();
    }

    /** Puxa do que esta atras pela face de baixo, que e a saida em toda maquina do mod e nas fornalhas. */
    private void pull() {
        if (!roomAt(0)) return;
        BlockPos from = worldPosition.relative(facing().getOpposite());
        if (!level.isLoaded(from) || level.getBlockEntity(from) instanceof ConveyorBlockEntity || level.getBlockEntity(from) instanceof ItemPipeBlockEntity) return;
        IItemHandler h = handler(from, Direction.DOWN);
        if (h == null) return;
        for (int i = 0; i < h.getSlots(); i++) {
            ItemStack got = h.extractItem(i, PULL, false);
            if (got.isEmpty()) continue;
            loads.add(new Load(got, 0, 0));
            changed();
            return;
        }
    }

    @Nullable
    private IItemHandler handler(BlockPos at, Direction side) {
        BlockEntity be = level.getBlockEntity(at);
        return be == null ? null : be.getCapability(ForgeCapabilities.ITEM_HANDLER, side).orElse(null);
    }

    // ------------------------------------------------------------------ entrar e sair
    protected boolean roomAt(float pos) {
        if (loads.size() >= 4) return false;
        for (Load a : loads) if (Math.abs(a.pos - pos) < GAP) return false;
        return true;
    }

    /** Poe a pilha na lona, se couber. Devolve o que sobrou (tudo ou nada). */
    public ItemStack offer(ItemStack s, float pos, float side, boolean simulate) {
        if (s.isEmpty() || !roomAt(pos)) return s;
        if (simulate) return ItemStack.EMPTY;
        int k = 0;
        while (k < loads.size() && loads.get(k).pos > pos) k++;
        loads.add(k, new Load(s.copy(), pos, side));
        changed();
        return ItemStack.EMPTY;
    }

    ItemStack takeLast() {
        if (loads.isEmpty()) return ItemStack.EMPTY;
        ItemStack s = loads.remove(0).stack;
        changed();
        return s;
    }

    void dropAll() {
        for (Load a : loads) Block.popResource(level, worldPosition, a.stack);
        loads.clear();
    }

    protected void changed() {
        setChanged();
        if (level != null && !level.isClientSide) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    /** Tubos, bracos e funis: entram no comeco da lona e podem tirar o que passa. */
    private final class Hands implements IItemHandler {
        @Override
        public int getSlots() { return 5; }

        @Override
        public @NotNull ItemStack getStackInSlot(int i) { return i < loads.size() ? loads.get(i).stack : ItemStack.EMPTY; }

        @Override
        public @NotNull ItemStack insertItem(int slot, @NotNull ItemStack s, boolean simulate) { return slot == 4 ? offer(s, 0, 0, simulate) : s; }

        @Override
        public @NotNull ItemStack extractItem(int slot, int amount, boolean simulate) {
            if (slot >= loads.size() || amount <= 0) return ItemStack.EMPTY;
            Load a = loads.get(slot);
            int n = Math.min(amount, a.stack.getCount());
            if (simulate) return a.stack.copyWithCount(n);
            ItemStack out = a.stack.split(n);
            if (a.stack.isEmpty()) loads.remove(slot);
            changed();
            return out;
        }

        @Override
        public int getSlotLimit(int slot) { return 64; }

        @Override
        public boolean isItemValid(int slot, @NotNull ItemStack s) { return slot == 4; }
    }

    @Override
    public @NotNull <T> LazyOptional<T> getCapability(@NotNull Capability<T> cap, @Nullable Direction side) {
        if (cap == ForgeCapabilities.ENERGY) return energyCap.cast();
        if (cap == ForgeCapabilities.ITEM_HANDLER) return itemCap.cast();
        return super.getCapability(cap, side);
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        energyCap.invalidate();
        itemCap.invalidate();
    }

    // ------------------------------------------------------------------ guardar e avisar
    @Override
    protected void saveAdditional(CompoundTag t) {
        super.saveAdditional(t);
        t.putInt("Energy", energy.getEnergyStored());
        ListTag l = new ListTag();
        for (Load a : loads) {
            CompoundTag c = a.stack.save(new CompoundTag());
            c.putFloat("Pos", a.pos);
            c.putFloat("Side", a.side);
            c.putInt("Hold", a.hold);
            l.add(c);
        }
        t.put("Loads", l);
    }

    @Override
    public void load(CompoundTag t) {
        super.load(t);
        energy.deserializeNBT(net.minecraft.nbt.IntTag.valueOf(t.getInt("Energy")));
        loads.clear();
        for (Tag x : t.getList("Loads", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) x;
            ItemStack s = ItemStack.of(c);
            if (s.isEmpty() || loads.size() >= 4) continue;
            Load a = new Load(s, c.getFloat("Pos"), c.getFloat("Side"));
            a.hold = c.getInt("Hold");
            loads.add(a);
        }
    }

    @Override
    public CompoundTag getUpdateTag() { return saveWithoutMetadata(); }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
}
