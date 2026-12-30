package com.modtek.machines.shaping;

import com.modtek.core.energy.MachineEnergyStorage;
import com.modtek.machines.MachineBlock;
import com.modtek.machines.MachineBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.energy.IEnergyStorage;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemStackHandler;
import net.minecraftforge.items.wrapper.RangedWrapper;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

/**
 * Logica comum do Torno CNC e da Camara de Corte a Arco: materia-prima + ferramenta (bit/eletrodo) + perfil
 * escolhido na tela -> peca na saida + subproduto (limalha/sucata) com chance. Energia: no ideal a toda; entre o
 * minimo e o ideal a meia velocidade; abaixo do minimo para. Cada peca gasta 1 de durabilidade da ferramenta.
 * Automacao: funis por cima/lados entram materia-prima e ferramenta; por baixo saem peca e subproduto.
 * O estado RUNNING do bloco (animacao + som) e ligado enquanto trabalha.
 */
public abstract class ShapingMachineBlockEntity extends MachineBlockEntity implements MenuProvider, com.modtek.core.machine.Configurable, com.modtek.core.machine.Explains {
    public static final int IN = 0, TOOL = 1, OUT = 2, SIDE = 3, SLOTS = 4;
    public static final int CAPACITY = 32_000, MAX_RECEIVE = 1_024;
    public static final int IDLE = 0, WORKING = 1, SLOW = 2, NO_POWER = 3, NO_TOOL = 4, WEAK_TOOL = 5, OUTPUT_FULL = 6, NO_RECIPE = 7, PAUSED = 8;
    public static final int DATA_COUNT = 8;
    /** Modo de trabalho (Torno e Corte). Rapido: 2x a velocidade, 3x o FE/t, gasta a ferramenta em dobro e gera mais
     *  refugo. Precisao: metade da velocidade, 25% de chance de render uma peca a mais e sem refugo. */
    public static final int NORMAL = 0, FAST = 1, PRECISE = 2, MODE_BUTTON = 100;
    public static final float PRECISE_BONUS = 0.25f;

    private final ItemStackHandler items = new ItemStackHandler(SLOTS) {
        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
            showIfChanged();
        }

        @Override
        public boolean isItemValid(int slot, @Nonnull ItemStack stack) {
            return switch (slot) {
                case IN -> !(stack.getItem() instanceof ShapingToolItem);
                case TOOL -> stack.getItem() instanceof ShapingToolItem t && t.kind == kind();
                default -> false;
            };
        }

        @Override
        public int getSlotLimit(int slot) {
            return slot == TOOL ? 1 : 64;
        }
    };
    private final MachineEnergyStorage energy = new MachineEnergyStorage(CAPACITY, MAX_RECEIVE, this::setChanged);
    private final LazyOptional<IEnergyStorage> energyCap = LazyOptional.of(() -> energy);
    private final LazyOptional<IItemHandler> inputCap = LazyOptional.of(() -> new RangedWrapper(items, IN, TOOL + 1));
    private final LazyOptional<IItemHandler> outputCap = LazyOptional.of(() -> new RangedWrapper(items, OUT, SIDE + 1));

    private int profile, status = IDLE, mode = NORMAL;

    @Override
    @Nullable
    public Component whyStopped() {
        return status == WORKING ? null : Component.translatable("ai.modtek.shaping." + status);
    }

    private final com.modtek.core.machine.ProductionMeter meter = new com.modtek.core.machine.ProductionMeter();

    @Override
    public int perMinute() { return level == null ? -1 : meter.perMinute(level.getGameTime()); }

    @Override
    public boolean starved() { return status == NO_POWER; }

    @Override
    public boolean resting() { return status == IDLE || status == PAUSED; }
    private float boost = 1f, workRate;
    private float progress;
    private int maxProgress;
    @Nullable
    private ShapingRecipe cached;

    private final ContainerData data = new ContainerData() {
        @Override
        public int get(int i) {
            return switch (i) {
                case 0 -> Math.round(progress);
                case 1 -> maxProgress;
                case 2 -> energy.getEnergyStored() & 0xFFFF;
                case 3 -> energy.getEnergyStored() >>> 16;
                case 4 -> status;
                case 5 -> profile;
                case 6 -> kind().ordinal();
                case 7 -> mode;
                default -> 0;
            };
        }

        @Override
        public void set(int i, int value) {
        }

        @Override
        public int getCount() {
            return DATA_COUNT;
        }
    };

    protected ShapingMachineBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public abstract ShapingKind kind();

    /** O que aparece em cima da mesa: a materia-prima ou, sem ela, a peca pronta. */
    public ItemStack shown() {
        return items.getStackInSlot(IN).isEmpty() ? items.getStackInSlot(OUT) : items.getStackInSlot(IN);
    }

    private net.minecraft.world.item.Item lastShown = net.minecraft.world.item.Items.AIR;

    /** Avisa o cliente so quando o item visivel muda de tipo (nao a cada peca). */
    private void showIfChanged() {
        net.minecraft.world.item.Item now = shown().getItem();
        if (level == null || level.isClientSide || now == lastShown) return;
        lastShown = now;
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    // ---- progresso no cliente: o servidor manda so quando a peca comeca/termina ou o ritmo muda; o resto e conta
    private float shownRate, sentRate;
    private long shownAt = -1;

    /** 0..1 da peca atual, para a barra virar peca aos poucos e o corte avancar. */
    public float shownProgress(float pt) {
        if (maxProgress <= 0 || level == null) return 0f;
        if (shownAt < 0) shownAt = level.getGameTime();
        return Math.max(0f, Math.min(1f, (progress + shownRate * (level.getGameTime() - shownAt + pt)) / maxProgress));
    }

    public boolean hasInput() { return !items.getStackInSlot(IN).isEmpty(); }

    public ItemStack product() { return items.getStackInSlot(OUT); }

    private void syncRate(float rate) {
        if (Math.abs(rate - sentRate) < 0.001f || level == null) return;
        sentRate = rate;
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    @Override
    public CompoundTag getUpdateTag() {
        CompoundTag t = saveWithoutMetadata();
        t.putInt("Max", maxProgress);
        t.putFloat("Rate", sentRate);
        t.putInt("Status", status);
        return t;
    }

    @Override
    public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getUpdatePacket() {
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
    }

    public ItemStackHandler items() {
        return items;
    }

    public void setProfile(int index) {
        int p = Math.floorMod(index, kind().profiles.length);
        if (p != profile) {
            profile = p;
            progress = 0;
            cached = null;
            setChanged();
        }
    }

    public int mode() { return mode; }

    public boolean hasModes() { return kind() != ShapingKind.HAMMER; }      // o Martelo mexe com minerio: sem bonus

    public void setMode(int m) {
        if (!hasModes()) return;
        mode = Math.floorMod(m, 3);
        setChanged();
    }

    @Override
    public CompoundTag copyConfig() {
        CompoundTag t = new CompoundTag();
        t.putString("Kind", "shaping_" + kind().name());
        t.putInt("Profile", profile);
        t.putInt("Mode", mode);
        return t;
    }

    @Override
    public boolean pasteConfig(CompoundTag t) {
        if (!t.getString("Kind").equals("shaping_" + kind().name())) return false;
        setProfile(t.getInt("Profile"));
        setMode(t.getInt("Mode"));
        return true;
    }

    /** Trabalhando a toda (o Corte a Arco so esquenta a Peltier assim). */
    public boolean atFullPower() { return status == WORKING; }

    // =============================================================================================
    // Servidor
    // =============================================================================================
    public int status() { return status; }

    public void serverTick(Level level) {
        int before = status;
        if ((level.getGameTime() + worldPosition.asLong()) % 20 == 0) boost = com.modtek.core.machine.NetBoost.of(level, worldPosition);
        status = work(level);
        if ((level.getGameTime() + worldPosition.asLong()) % 20 == 0) storeScrap(level);
        boolean running = status == WORKING || status == SLOW;
        syncRate(running ? workRate : 0f);
        if (status != before) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        BlockState st = getBlockState();
        if (st.getValue(MachineBlock.RUNNING) != running) {
            level.setBlock(worldPosition, st.setValue(MachineBlock.RUNNING, running), Block.UPDATE_ALL);
        }
    }

    private int work(Level level) {
        ItemStack in = items.getStackInSlot(IN);
        if (in.isEmpty()) {
            progress = 0;
            maxProgress = 0;
            return IDLE;
        }
        ShapingRecipe r = find(level, in);
        if (r == null) {
            progress = 0;
            maxProgress = 0;
            return NO_RECIPE;
        }
        maxProgress = r.ticks();
        ItemStack tool = items.getStackInSlot(TOOL);
        if (!(tool.getItem() instanceof ShapingToolItem t) || t.kind != kind()) return NO_TOOL;
        if (t.tier < r.tier()) return WEAK_TOOL;
        ItemStack most = r.result().copy();
        if (bonusPossible(r)) most.grow(1);                        // Precisao precisa de lugar para a peca extra
        if (!fits(OUT, most) || (mode != PRECISE && !r.byproduct().isEmpty() && !fits(SIDE, r.byproduct()))) return OUTPUT_FULL;
        float rate;
        int st;
        int cost = mode == FAST ? 3 : 1;
        if (energy.consume(kind().idealFe * cost)) {
            rate = 1f;
            st = WORKING;
        } else if (energy.consume(kind().minFe * cost)) {
            rate = .5f;
            st = SLOW;
        } else {
            return NO_POWER;
        }
        workRate = rate * t.speed * boost * (mode == FAST ? 2f : mode == PRECISE ? 0.5f : 1f);
        progress += workRate;
        if (progress >= maxProgress) {
            finish(level, r, tool);
        }
        return st;
    }

    @Nullable
    private ShapingRecipe find(Level level, ItemStack in) {
        String p = kind().profile(profile);
        if (cached != null && cached.matches(in, p)) return cached;
        for (ShapingRecipe r : level.getRecipeManager().getAllRecipesFor(kind().type())) {
            if (r.matches(in, p)) {
                cached = r;
                return r;
            }
        }
        return null;
    }

    private boolean bonusPossible(ShapingRecipe r) {
        return mode == PRECISE && r.result().getCount() < r.result().getMaxStackSize();
    }

    private boolean fits(int slot, ItemStack add) {
        ItemStack cur = items.getStackInSlot(slot);
        return cur.isEmpty() || (ItemStack.isSameItemSameTags(cur, add) && cur.getCount() + add.getCount() <= cur.getMaxStackSize());
    }

    private void put(int slot, ItemStack add) {
        ItemStack cur = items.getStackInSlot(slot);
        if (cur.isEmpty()) items.setStackInSlot(slot, add.copy());
        else {
            cur.grow(add.getCount());
            items.setStackInSlot(slot, cur);
        }
    }

    /** Bau ou barril encostado (lados ou em cima) recebe o subproduto, e a saida de baixo leva so a peca. */
    private void storeScrap(Level level) {
        for (Direction d : Direction.values()) {
            if (d == Direction.DOWN || items.getStackInSlot(SIDE).isEmpty()) continue;
            net.minecraft.world.level.block.entity.BlockEntity be = level.getBlockEntity(worldPosition.relative(d));
            if (!(be instanceof net.minecraft.world.level.block.entity.ChestBlockEntity
                    || be instanceof net.minecraft.world.level.block.entity.BarrelBlockEntity)) continue;
            be.getCapability(ForgeCapabilities.ITEM_HANDLER, d.getOpposite()).ifPresent(h -> items.setStackInSlot(SIDE,
                    net.minecraftforge.items.ItemHandlerHelper.insertItemStacked(h, items.getStackInSlot(SIDE).copy(), false)));
        }
    }

    private void finish(Level level, ShapingRecipe r, ItemStack tool) {
        items.extractItem(IN, r.count(), false);
        com.modtek.core.diary.Diary.near(level, worldPosition, kind() == ShapingKind.LATHE ? "shape" : kind() == ShapingKind.HAMMER ? "hammer" : "cut");
        ItemStack made = r.result().copy();
        if (bonusPossible(r) && level.random.nextFloat() < PRECISE_BONUS) made.grow(1);
        put(OUT, made);
        meter.add(level.getGameTime(), made.getCount());
        float scrap = mode == PRECISE ? 0f : mode == FAST ? Math.min(1f, r.chance() * 2f) : r.chance();
        if (!r.byproduct().isEmpty() && level.random.nextFloat() < scrap) put(SIDE, r.byproduct());
        storeScrap(level);                                         // na hora, antes que a esteira puxe junto com a peca
        ItemStack t = tool.copy();
        if (t.hurt(mode == FAST ? 2 : 1, level.random, null)) {
            items.setStackInSlot(TOOL, ItemStack.EMPTY);
            level.playSound(null, worldPosition, SoundEvents.ITEM_BREAK, SoundSource.BLOCKS, 0.8f, 1f);
        } else {
            items.setStackInSlot(TOOL, t);
        }
        progress = 0;
        sentRate = -1f;                                            // peca nova: manda o progresso zerado
        net.minecraft.sounds.SoundEvent done = com.modtek.core.ModSounds.get("shaping.done");
        if (done != null) level.playSound(null, worldPosition, done, SoundSource.BLOCKS, 0.45f, 0.95f + level.random.nextFloat() * 0.1f);
    }

    // =============================================================================================
    // Capabilities, menu e NBT
    // =============================================================================================
    @Nonnull
    @Override
    public <T> LazyOptional<T> getCapability(@Nonnull Capability<T> cap, @Nullable Direction side) {
        if (cap == ForgeCapabilities.ENERGY) return energyCap.cast();
        if (cap == ForgeCapabilities.ITEM_HANDLER) return side == Direction.DOWN ? outputCap.cast() : inputCap.cast();
        return super.getCapability(cap, side);
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        energyCap.invalidate();
        inputCap.invalidate();
        outputCap.invalidate();
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.modtek." + kind().id);
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inv, Player player) {
        return new ShapingMenu(id, inv, this, data);
    }

    /** Sinal do comparador: quanto ha de materia-prima e pecas. */
    public int signal() {
        return net.minecraftforge.items.ItemHandlerHelper.calcRedstoneFromInventory(items);
    }

    public void dropContents(Level level) {
        SimpleContainer c = new SimpleContainer(SLOTS);
        for (int i = 0; i < SLOTS; i++) c.setItem(i, items.getStackInSlot(i));
        net.minecraft.world.Containers.dropContents(level, worldPosition, c);
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.put("Items", items.serializeNBT());
        tag.putInt("Energy", energy.getEnergyStored());
        tag.putFloat("Progress", progress);
        tag.putInt("Profile", profile);
        tag.putInt("Mode", mode);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        if (tag.contains("Items")) items.deserializeNBT(tag.getCompound("Items"));
        energy.setStored(tag.getInt("Energy"));
        progress = tag.getFloat("Progress");
        profile = tag.getInt("Profile");
        mode = tag.getInt("Mode");
        if (tag.contains("Rate")) {                                // so vem no pacote para o cliente
            maxProgress = tag.getInt("Max");
            shownRate = tag.getFloat("Rate");
            status = tag.getInt("Status");
            shownAt = level == null ? -1 : level.getGameTime();
        }
    }
}
