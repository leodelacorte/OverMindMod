package com.modtek.core.machine;

import com.modtek.core.ModConfig;
import com.modtek.core.energy.MachineEnergyStorage;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Containers;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.energy.IEnergyStorage;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemHandlerHelper;
import net.minecraftforge.items.ItemStackHandler;
import net.minecraftforge.network.NetworkHooks;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Base unica das maquinas utilitarias (broca, serra, ceifadeira, braco, quarry, sintetizador, quimicas, estacao de
 * drone). Cuida de energia, inventario, modulos de melhoria, controle por redstone, lados de entrada/saida, saida
 * automatica, motivo de parada, dono (protecao de terreno), comparador, tela e NBT. A subclasse so escreve
 * {@link #work}. Nada e jogado no chao: o que nao cabe fica preso na maquina e ela para ate haver espaco.
 */
public abstract class UtilityMachine extends BlockEntity implements MenuProvider, Configurable, Explains {
    public enum Status { IDLE, WORKING, NO_POWER, FULL, REDSTONE, NO_TARGET, NO_INPUT, NO_TEMPLATE, MISSING, BLOCKED, PROTECTED, DISABLED, NO_RAM, NO_STRUCTURE }

    /** Lado: 0 = entra e sai, 1 = so entra, 2 = so sai, 3 = fechado. */
    public static final int SIDE_MODES = 4;
    /** 0 ignora, 1 liga com sinal, 2 desliga com sinal. */
    public static final int REDSTONE_MODES = 3;
    public static final int DATA = 19;

    public final String id;
    protected final ItemStackHandler items;
    protected final MachineEnergyStorage energy;
    protected final ItemStackHandler upgrades = new ItemStackHandler(UpgradeItem.Type.values().length) {
        @Override
        public boolean isItemValid(int slot, @Nonnull ItemStack s) {
            return s.getItem() instanceof UpgradeItem u && u.type.ordinal() == slot && accepts(u.type);
        }

        @Override
        public int getSlotLimit(int slot) {
            return 4;
        }

        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
        }
    };
    private final List<ItemStack> overflow = new ArrayList<>();
    private final ProductionMeter meter = new ProductionMeter();
    private boolean produces;
    private final int[] sides = new int[6];
    private Status status = Status.IDLE;
    private int redstone, mode;
    @Nullable
    private UUID owner;
    private float boost = 1f;
    private int lastSignal = -1;

    private LazyOptional<IEnergyStorage> energyCap;
    private final List<LazyOptional<IItemHandler>> itemCaps = new ArrayList<>();

    private final ContainerData data = new ContainerData() {
        @Override
        public int get(int i) {
            return switch (i) {
                case 0 -> energy.getEnergyStored() & 0xFFFF;
                case 1 -> energy.getEnergyStored() >>> 16;
                case 2 -> status.ordinal();
                case 3 -> redstone;
                case 4 -> mode;
                case 5 -> info(0) & 0xFFFF;
                case 6 -> info(0) >>> 16;
                case 7 -> info(1) & 0xFFFF;
                case 8 -> info(1) >>> 16;
                case 9, 10, 11, 12, 13, 14 -> sides[i - 9];
                case 15 -> tank(0);
                case 16 -> tank(1);
                case 17 -> Item.getId(statusItem());
                case 18 -> Math.round(boost * 100);
                default -> 0;
            };
        }

        @Override
        public void set(int i, int v) {
        }

        @Override
        public int getCount() {
            return DATA;
        }
    };

    protected UtilityMachine(BlockEntityType<?> type, BlockPos pos, BlockState state, String id, int slots, int capacity, int maxReceive) {
        super(type, pos, state);
        this.id = id;
        this.energy = new MachineEnergyStorage(capacity, maxReceive, this::setChanged);
        this.items = new ItemStackHandler(slots) {
            @Override
            public boolean isItemValid(int slot, @Nonnull ItemStack s) {
                return validItem(slot, s);
            }

            @Override
            public int getSlotLimit(int slot) {
                return slotLimit(slot);
            }

            @Override
            protected void onContentsChanged(int slot) {
                setChanged();
            }
        };
        createCaps();
    }

    // ------------------------------------------------------------------ o que cada maquina define
    /** Um tick de trabalho (so no servidor, ja com redstone liberado e sem sobras presas). */
    protected abstract Status work(ServerLevel level);

    /** O que o slot aceita (jogador e automacao). */
    protected boolean validItem(int slot, ItemStack s) { return true; }

    /** O que o Diario anota quando ela trabalha. */
    protected String workEvent() { return "automate"; }

    protected int slotLimit(int slot) { return 64; }

    /** Automacao (funil, tubo) pode tirar deste slot? */
    protected boolean canExtract(int slot) { return true; }

    protected boolean canInsert(int slot) { return true; }

    /** Quantos deste item a automacao pode por no slot agora. */
    protected int insertLimit(int slot, ItemStack s) { return s.getCount(); }

    public boolean accepts(UpgradeItem.Type t) { return true; }

    /** Faces para onde a maquina empurra os itens prontos sozinha. */
    protected List<Direction> ejectSides() { return List.of(); }

    /** Quantos itens do slot podem sair pela saida automatica. */
    protected int ejectable(int slot) { return canExtract(slot) ? items.getStackInSlot(slot).getCount() : 0; }

    /** Quantos modos de trabalho existem (botao na tela); 1 = sem botao. */
    public int modes() { return 1; }

    protected void modeChanged() {}

    /** Numeros da linha de informacao (gui.modtek.machine.info.ID com %s e %s). */
    public int info(int i) { return 0; }

    public boolean hasInfo() { return false; }

    public int tanks() { return 0; }

    protected int tank(int i) { return 0; }

    public int tankCapacity() { return 16_000; }

    /** Item citado no status (ex.: material que falta). */
    protected Item statusItem() { return Items.AIR; }

    // ------------------------------------------------------------------ servicos para as subclasses
    public Status status() { return status; }
    public int mode() { return mode; }
    public int slots() { return items.getSlots(); }
    public int capacity() { return energy.getMaxEnergyStored(); }
    public ItemStackHandler items() { return items; }
    public ItemStackHandler upgradeItems() { return upgrades; }
    public MachineEnergyStorage energy() { return energy; }

    @Nullable
    public UUID owner() { return owner; }

    public int upgrade(UpgradeItem.Type t) {
        return upgrades.getStackInSlot(t.ordinal()).getCount();
    }

    /** FE de uma operacao, com eficiencia, velocidade (+25% por modulo) e a configuracao do servidor. */
    protected int cost(int base) {
        double f = Math.pow(1 - ModConfig.EFFICIENCY_PER_UPGRADE.get(), upgrade(UpgradeItem.Type.EFFICIENCY));
        return (int) Math.min(energy.getMaxEnergyStored(), Math.ceil(base * ModConfig.ENERGY_COST.get() * f * (1 + 0.25 * upgrade(UpgradeItem.Type.SPEED))));
    }

    /** Ticks entre operacoes, com modulos de velocidade e o bonus da rede. */
    protected int interval(int base) {
        double f = (1 + ModConfig.SPEED_PER_UPGRADE.get() * upgrade(UpgradeItem.Type.SPEED)) * boost;
        return Math.max(1, (int) Math.round(base / f));
    }

    /** Guarda a colheita; o que nao couber fica preso na maquina e ela para (nunca cai no chao). */
    protected void collect(List<ItemStack> drops) {
        for (ItemStack d : drops) produced(d.getCount());
        store(drops);
    }

    /** Conta itens feitos, para o "por minuto". */
    protected void produced(int count) {
        if (level == null || count <= 0) return;
        meter.add(level.getGameTime(), count);
        produces = true;
    }

    @Override
    public int perMinute() { return produces && level != null ? meter.perMinute(level.getGameTime()) : -1; }

    private void store(List<ItemStack> drops) {
        for (ItemStack d : drops) {
            ItemStack rest = ItemHandlerHelper.insertItemStacked(items, d.copy(), false);
            if (!rest.isEmpty()) overflow.add(rest);
        }
        setChanged();
    }

    /** ModTek nao usa sinal de redstone nas maquinas. */
    public boolean redstoneStopped() {
        return false;
    }

    @Override
    @Nullable
    public net.minecraft.network.chat.Component whyStopped() {
        return status == Status.WORKING ? null : net.minecraft.network.chat.Component.translatable("gui.modtek.machine.status." + status.name().toLowerCase(java.util.Locale.ROOT),
                statusItem().getDescription());
    }

    @Override
    public boolean starved() { return status == Status.NO_POWER; }

    @Override
    public boolean resting() { return mood() == Mood.IDLE; }

    // ------------------------------------------------------------------ o que o cliente ve
    /** Humor da maquina, para luz, som e movimento. */
    public enum Mood { IDLE, WORKING, PROBLEM }

    public Mood mood() {
        return switch (status) {
            case WORKING -> Mood.WORKING;
            case IDLE, NO_TARGET, REDSTONE, DISABLED -> Mood.IDLE;
            default -> Mood.PROBLEM;
        };
    }

    private float speed, angle, prevAngle;
    private int sentVisual = Integer.MIN_VALUE;
    private long sentAt;

    /** 0 parada .. 1 a toda (sobe e desce suave). */
    public float speed() { return speed; }

    /** Angulo da peca que gira, em graus. */
    public float angle(float pt) { return prevAngle + (angle - prevAngle) * pt; }

    /** Graus por tick a toda velocidade. */
    protected float spinRate() { return 24f; }

    /** Muda quando o cliente precisa saber de algo novo (humor, nivel de tanque, item a mostra). */
    protected int visualHash() { return mood().ordinal() + 8 * Math.round(pace() * 4); }

    /** Ritmo de trabalho (modulos de velocidade x bonus da rede/Overclock): o cliente gira as pecas nesse ritmo. */
    private float pace() {
        return (float) ((1 + ModConfig.SPEED_PER_UPGRADE.get() * upgrade(UpgradeItem.Type.SPEED)) * boost);
    }

    private float shownPace = 1f;

    /** Ritmo mostrado no cliente (1 = normal; acima de 1,5 = modulos fortes ou Overclock). */
    public float shownPace() { return shownPace; }

    protected void writeVisual(CompoundTag t) {
        t.putByte("Mood", (byte) status.ordinal());
        t.putFloat("Pace", pace());
        t.putInt("Need", Item.getId(statusItem()));
    }

    private Item needed = Items.AIR;

    /** No cliente: o item que falta, quando a maquina sabe dizer qual. */
    public Item needed() { return needed; }

    protected void readVisual(CompoundTag t) {
        Mood before = status == null ? null : mood();
        status = Status.values()[Math.floorMod(t.getByte("Mood"), Status.values().length)];
        // acende/apaga a luz so no cliente: pedir luz no servidor a partir do tick travou o desligamento (testes)
        if (level != null && level.isClientSide && before != mood()) level.getLightEngine().checkBlock(worldPosition);
        needed = Item.byId(t.getInt("Need"));
        if (t.contains("Pace")) shownPace = net.minecraft.util.Mth.clamp(t.getFloat("Pace"), 0.25f, 3f);
    }

    /** Particulas de trabalho (so cliente, so com a maquina embalada). */
    protected void particles(Level level, net.minecraft.util.RandomSource r) {}

    public void clientTick() {
        speed = net.minecraft.util.Mth.clamp(speed + (mood() == Mood.WORKING ? 0.06f : -0.025f), 0f, 1f);
        prevAngle = angle;
        angle += spinRate() * speed * shownPace;                       // mais rapido com modulos/Overclock
        if (angle > 36000f) {
            angle -= 36000f;
            prevAngle -= 36000f;
        }
        if (speed > 0.5f && level != null) particles(level, level.random);
        float paceTone = net.minecraft.util.Mth.clamp(0.8f + 0.2f * shownPace, 0.85f, 1.4f);   // modulos/Overclock: mais agudo
        com.modtek.core.client.MachineSounds.tick(this, id, worldPosition, speed, 0.55f, 0.7f, 1.05f * paceTone);
        // parada com problema (sem energia, saida cheia...): bipe discreto a cada 4 s, so para quem esta perto
        if (mood() == Mood.PROBLEM && level != null && level.random.nextInt(18) == 0)          // parada com problema: fumaca escura
            level.addParticle(net.minecraft.core.particles.ParticleTypes.SMOKE, worldPosition.getX() + .3 + level.random.nextDouble() * .4,
                    worldPosition.getY() + 1.02, worldPosition.getZ() + .3 + level.random.nextDouble() * .4, 0, .025, 0);
        if (mood() == Mood.PROBLEM && level != null && (level.getGameTime() + worldPosition.asLong()) % 80 == 0)
            com.modtek.core.client.MachineSounds.alarm(level, worldPosition);      // classe so do cliente: chamada isolada
    }

    private void syncVisual(ServerLevel level) {
        int h = 31 * (31 * visualHash() + status.ordinal()) + Item.getId(statusItem());   // o icone em cima dela muda com o motivo
        if (h == sentVisual || level.getGameTime() - sentAt < 5) return;
        sentVisual = h;
        sentAt = level.getGameTime();
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), net.minecraft.world.level.block.Block.UPDATE_CLIENTS);
    }

    @Override
    public CompoundTag getUpdateTag() {
        CompoundTag t = new CompoundTag();
        writeVisual(t);
        return t;
    }

    @Override
    public void handleUpdateTag(CompoundTag tag) {
        readVisual(tag);
    }

    @Override
    public void onDataPacket(net.minecraft.network.Connection net, net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket pkt) {
        if (pkt.getTag() != null) readVisual(pkt.getTag());
    }

    @Override
    public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getUpdatePacket() {
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
    }

    /** As pecas moveis passam do bloco. */
    @Override
    public net.minecraft.world.phys.AABB getRenderBoundingBox() {
        return new net.minecraft.world.phys.AABB(worldPosition).inflate(1.5);
    }

    public final void serverTick(Level lvl) {
        if (!(lvl instanceof ServerLevel level)) return;
        long now = level.getGameTime();
        if ((now + worldPosition.asLong()) % 20 == 0) boost = NetBoost.of(level, worldPosition);
        if (now % 10 == 0) for (Direction d : ejectSides()) eject(level, d);
        alwaysTick(level);
        status = step(level);
        if (status == Status.WORKING && now % 20 == 0) {
            com.modtek.core.diary.Diary.near(level, worldPosition, workEvent());
            for (UpgradeItem.Type t : UpgradeItem.Type.values()) if (upgrade(t) > 0) com.modtek.core.diary.Diary.near(level, worldPosition, "module");
        }
        syncVisual(level);
        int sig = signal();
        if (sig != lastSignal) {
            lastSignal = sig;
            level.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
        }
    }

    /** Roda mesmo parada por redstone ou cheia (animacoes, drone voltando para casa). */
    protected void alwaysTick(ServerLevel level) {}

    private Status step(ServerLevel level) {
        if (redstoneStopped()) return Status.REDSTONE;
        if (!overflow.isEmpty()) {
            List<ItemStack> old = new ArrayList<>(overflow);
            overflow.clear();
            store(old);                                                 // ja foi contado
            if (!overflow.isEmpty()) return Status.FULL;
        }
        return work(level);
    }

    private void eject(ServerLevel level, Direction d) {
        int sm = sides[d.ordinal()];
        if (sm == 1 || sm == 3 || !level.isLoaded(worldPosition.relative(d))) return;
        BlockEntity be = level.getBlockEntity(worldPosition.relative(d));
        if (be == null) return;
        IItemHandler dst = be.getCapability(ForgeCapabilities.ITEM_HANDLER, d.getOpposite()).orElse(null);
        if (dst == null) return;
        for (int s = 0; s < items.getSlots(); s++) {
            int n = Math.min(32, ejectable(s));
            if (n <= 0) continue;
            ItemStack sim = items.extractItem(s, n, true);
            ItemStack rest = ItemHandlerHelper.insertItem(dst, sim, false);
            int moved = sim.getCount() - rest.getCount();
            if (moved > 0) items.extractItem(s, moved, false);
        }
    }

    public int signal() {
        return items.getSlots() > 0 ? ItemHandlerHelper.calcRedstoneFromInventory(items)
                : (int) (15L * energy.getEnergyStored() / Math.max(1, energy.getMaxEnergyStored()));
    }

    /** Solta itens e modulos ao quebrar. */
    public void dropContents() {
        if (level == null || level.isClientSide) return;
        for (ItemStackHandler h : List.of(items, upgrades)) {
            for (int i = 0; i < h.getSlots(); i++) drop(h.getStackInSlot(i));
        }
        overflow.forEach(this::drop);
        overflow.clear();
    }

    protected void drop(ItemStack s) {
        if (!s.isEmpty() && level != null) {
            Containers.dropItemStack(level, worldPosition.getX() + 0.5, worldPosition.getY() + 0.5, worldPosition.getZ() + 0.5, s.copy());
        }
    }

    // ------------------------------------------------------------------ ganchos usados pelos blocos
    public static void placed(Level level, BlockPos pos, @Nullable LivingEntity by) {
        if (!level.isClientSide && by instanceof Player p && level.getBlockEntity(pos) instanceof UtilityMachine m) {
            m.owner = p.getUUID();
            m.setChanged();
        }
    }

    public static int comparator(Level level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof UtilityMachine m ? m.signal() : 0;
    }

    public static void open(Level level, BlockPos pos, Player player) {
        if (player instanceof ServerPlayer sp && level.getBlockEntity(pos) instanceof UtilityMachine m) NetworkHooks.openScreen(sp, m, pos);
    }

    /** Botoes da tela: 0 redstone, 1 modo, 10..15 lados. */
    public boolean press(int button) {
        if (button == 0) {
            redstone = (redstone + 1) % REDSTONE_MODES;
        } else if (button == 1 && modes() > 1) {
            mode = (mode + 1) % modes();
            modeChanged();
        } else if (button >= 10 && button < 16) {
            sides[button - 10] = (sides[button - 10] + 1) % SIDE_MODES;
        } else {
            return false;
        }
        setChanged();
        return true;
    }

    @Override
    public CompoundTag copyConfig() {
        CompoundTag t = new CompoundTag();
        t.putString("Kind", "utility");
        t.putString("Id", id);
        t.putIntArray("Sides", sides);
        t.putInt("Mode", mode);
        return t;
    }

    /** Lados servem em qualquer maquina desta familia; o modo de trabalho, so na mesma maquina. */
    @Override
    public boolean pasteConfig(CompoundTag t) {
        int[] s = t.getIntArray("Sides");
        if (!t.getString("Kind").equals("utility") || s.length != 6) return false;
        for (int i = 0; i < 6; i++) sides[i] = Math.floorMod(s[i], SIDE_MODES);
        if (t.getString("Id").equals(id)) {
            mode = Math.floorMod(t.getInt("Mode"), modes());
            modeChanged();
        }
        setChanged();
        return true;
    }

    @Override
    public Component getDisplayName() {
        return getBlockState().getBlock().getName();
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int windowId, Inventory inv, Player player) {
        return new UtilityMenu(windowId, inv, this, data);
    }

    // ------------------------------------------------------------------ capabilities
    /** Visao do inventario para automacao: respeita o lado (6 = sem lado) e o que cada slot aceita/solta. */
    private final class Access implements IItemHandler {
        private final int side;

        Access(int side) {
            this.side = side;
        }

        @Override
        public int getSlots() {
            return items.getSlots();
        }

        @Nonnull
        @Override
        public ItemStack getStackInSlot(int slot) {
            return items.getStackInSlot(slot);
        }

        @Nonnull
        @Override
        public ItemStack insertItem(int slot, @Nonnull ItemStack s, boolean simulate) {
            if (side < 6 && sides[side] >= 2 || !canInsert(slot)) return s;
            int max = insertLimit(slot, s);
            if (max >= s.getCount()) return items.insertItem(slot, s, simulate);
            if (max <= 0) return s;
            ItemStack rest = items.insertItem(slot, s.copyWithCount(max), simulate);
            return s.copyWithCount(s.getCount() - max + rest.getCount());
        }

        @Nonnull
        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            if (side < 6 && (sides[side] == 1 || sides[side] == 3) || !canExtract(slot)) return ItemStack.EMPTY;
            return items.extractItem(slot, amount, simulate);
        }

        @Override
        public int getSlotLimit(int slot) {
            return items.getSlotLimit(slot);
        }

        @Override
        public boolean isItemValid(int slot, @Nonnull ItemStack s) {
            return canInsert(slot) && items.isItemValid(slot, s);
        }
    }

    private void createCaps() {
        energyCap = LazyOptional.of(() -> energy);
        itemCaps.clear();
        for (int i = 0; i < 7; i++) {
            int side = i;
            itemCaps.add(LazyOptional.of(() -> new Access(side)));
        }
    }

    @Nonnull
    @Override
    public <T> LazyOptional<T> getCapability(@Nonnull Capability<T> cap, @Nullable Direction side) {
        if (cap == ForgeCapabilities.ENERGY) return energyCap.cast();
        if (cap == ForgeCapabilities.ITEM_HANDLER && items.getSlots() > 0) return itemCaps.get(side == null ? 6 : side.ordinal()).cast();
        return super.getCapability(cap, side);
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        energyCap.invalidate();
        itemCaps.forEach(LazyOptional::invalidate);
    }

    @Override
    public void reviveCaps() {
        super.reviveCaps();
        createCaps();
    }

    // ------------------------------------------------------------------ NBT
    @Override
    protected void saveAdditional(@Nonnull CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putInt("Energy", energy.getEnergyStored());
        tag.put("Items", items.serializeNBT());
        tag.put("Upgrades", upgrades.serializeNBT());
        tag.putIntArray("Sides", sides);
        tag.putInt("Redstone", redstone);
        tag.putInt("Mode", mode);
        if (owner != null) tag.putUUID("Owner", owner);
        ListTag over = new ListTag();
        for (ItemStack s : overflow) over.add(s.save(new CompoundTag()));
        tag.put("Overflow", over);
    }

    @Override
    public void load(@Nonnull CompoundTag tag) {
        super.load(tag);
        energy.setStored(tag.getInt("Energy"));
        loadItems(items, tag.getCompound("Items"));
        loadItems(upgrades, tag.getCompound("Upgrades"));
        int[] s = tag.getIntArray("Sides");
        for (int i = 0; i < Math.min(6, s.length); i++) sides[i] = Math.floorMod(s[i], SIDE_MODES);
        redstone = Math.floorMod(tag.getInt("Redstone"), REDSTONE_MODES);
        mode = Math.floorMod(tag.getInt("Mode"), modes());
        owner = tag.hasUUID("Owner") ? tag.getUUID("Owner") : null;
        overflow.clear();
        for (Tag t : tag.getList("Overflow", Tag.TAG_COMPOUND)) overflow.add(ItemStack.of((CompoundTag) t));
    }

    /** Le sem deixar o arquivo mudar a quantidade de slots (versoes antigas tinham outro tamanho). */
    private static void loadItems(ItemStackHandler h, CompoundTag tag) {
        for (int i = 0; i < h.getSlots(); i++) h.setStackInSlot(i, ItemStack.EMPTY);
        for (Tag t : tag.getList("Items", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) t;
            int slot = c.getInt("Slot");
            if (slot >= 0 && slot < h.getSlots()) h.setStackInSlot(slot, ItemStack.of(c));
        }
    }
}
