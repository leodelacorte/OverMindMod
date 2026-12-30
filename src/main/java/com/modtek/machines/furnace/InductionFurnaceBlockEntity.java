package com.modtek.machines.furnace;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

import com.modtek.core.ModBlockEntities;
import com.modtek.core.ModItems;
import com.modtek.core.ModRecipes;
import com.modtek.core.ModTags;
import com.modtek.core.energy.MachineEnergyStorage;
import com.modtek.machines.PairPart;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.energy.IEnergyStorage;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemStackHandler;
import net.minecraftforge.items.wrapper.RangedWrapper;

/**
 * Forno de Inducao Eletromagnetica. O bloco LEFT e o mestre (inventario, energia, temperatura, receitas);
 * o RIGHT so repassa as capabilities (energia e itens) para o mestre.
 *
 * <p>Fisica simplificada: com receita valida e energia, aquece {@value #HEAT_PER_TICK} C/tick (80 C/s: 930 C em
 * ~12 s, 1400 C em ~17 s, 1650 C em ~20 s) ate a temperatura da receita e a mantem, gastando
 * {@link InductionRecipe#power()} FE/t. Sem energia (ou sem receita) esfria {@value #COOL_PER_TICK} C/tick
 * (10 C/s). A fusao so avanca na temperatura alvo.
 */
public class InductionFurnaceBlockEntity extends BlockEntity implements MenuProvider, com.modtek.core.machine.Explains {
    public static final int SLOT_A = 0, SLOT_B = 1, SLOT_FLUX = 2, SLOT_OUT = 3, SLOT_MOLD = 4, SLOTS = 5;
    public static final float AMBIENT = 20f, MAX_TEMP = 2000f;
    public static final float HEAT_PER_TICK = 4f, COOL_PER_TICK = 0.5f;
    /** Fracao minima da potencia para o cadinho nao esfriar. */
    private static final float MIN_SHARE = 0.1f;
    public static final int CAPACITY = 64_000, MAX_RECEIVE = 1_024;

    /** Status mostrado no painel. */
    public static final int IDLE = 0, HEATING = 1, MELTING = 2, NO_POWER = 3, NO_MOLD = 4, OUTPUT_FULL = 5;

    /** Limites de temperatura dos 4 estados visuais (heat 0..3 do blockstate). */
    public static int heatLevel(float temp) {
        return temp < 300 ? 0 : temp < 800 ? 1 : temp < 1250 ? 2 : 3;
    }

    private final ItemStackHandler items = new ItemStackHandler(SLOTS) {
        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
        }

        @Override
        public boolean isItemValid(int slot, @Nonnull ItemStack stack) {
            return switch (slot) {
                case SLOT_A, SLOT_B -> !isFlux(stack) && !stack.is(ModItems.INGOT_MOLD.get())
                        && !sameItemInOtherCrucibleSlot(slot, stack);
                case SLOT_FLUX -> isFlux(stack);
                case SLOT_MOLD -> stack.is(ModItems.INGOT_MOLD.get());
                default -> false; // saida: so a maquina coloca
            };
        }

        @Override
        public int getSlotLimit(int slot) {
            return slot == SLOT_MOLD ? 1 : 64;
        }
    };
    private final MachineEnergyStorage energy = new MachineEnergyStorage(CAPACITY, MAX_RECEIVE, this::setChanged);

    private final LazyOptional<IEnergyStorage> energyCap = LazyOptional.of(() -> energy);
    private final LazyOptional<IItemHandler> inputCap = LazyOptional.of(() -> new RangedWrapper(items, SLOT_A, SLOT_FLUX + 1));
    private final LazyOptional<IItemHandler> outputCap = LazyOptional.of(() -> new RangedWrapper(items, SLOT_OUT, SLOT_OUT + 1));

    private float temperature = AMBIENT;
    private int progress;
    private float boost = 1f, bonus;
    private int maxProgress;
    private int targetTemp;
    private int status = IDLE;

    @Override
    @Nullable
    public Component whyStopped() {
        return status == HEATING || status == MELTING ? null : Component.translatable("ai.modtek.furnace." + status);
    }

    private final com.modtek.core.machine.ProductionMeter meter = new com.modtek.core.machine.ProductionMeter();

    @Override
    public int perMinute() { return level == null ? -1 : meter.perMinute(level.getGameTime()); }

    @Override
    public boolean starved() { return status == NO_POWER; }

    @Override
    public boolean resting() { return status == IDLE; }
    private int powerPercent;
    @Nullable
    private InductionRecipe cached;
    private float lastSyncedTemp = AMBIENT;
    private int lastSyncedStatus = -1, clientStatus = IDLE;
    private int syncTimer;

    // cliente: ponteiro do termometro suavizado
    private float needle = AMBIENT, prevNeedle = AMBIENT;

    private final ContainerData data = new ContainerData() {
        @Override
        public int get(int i) {
            return switch (i) {
                case 0 -> Math.round(temperature);
                case 1 -> targetTemp;
                case 2 -> progress;
                case 3 -> maxProgress;
                case 4 -> energy.getEnergyStored() & 0xFFFF;
                case 5 -> energy.getEnergyStored() >>> 16;
                case 6 -> powerPercent;
                case 7 -> status;
                default -> 0;
            };
        }

        @Override
        public void set(int i, int value) {
            // so o cliente recebe; o menu do cliente usa SimpleContainerData
        }

        @Override
        public int getCount() {
            return DATA_COUNT;
        }
    };
    public static final int DATA_COUNT = 8;

    public InductionFurnaceBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.INDUCTION_FURNACE.get(), pos, state);
    }

    /** Estado que o cliente recebeu (IDLE, HEATING, MELTING, NO_POWER, NO_MOLD, OUTPUT_FULL). */
    public int clientStatus() {
        return clientStatus;
    }

    public boolean isMaster() {
        return getBlockState().getValue(InductionFurnaceBlock.PART) == PairPart.LEFT;
    }

    /** Block entity mestre (LEFT) deste forno, ou null se a outra metade sumiu. */
    @Nullable
    public InductionFurnaceBlockEntity master() {
        if (isMaster()) {
            return this;
        }
        if (level == null) {
            return null;
        }
        BlockPos other = worldPosition.relative(InductionFurnaceBlock.partnerDirection(getBlockState()));
        return level.getBlockEntity(other) instanceof InductionFurnaceBlockEntity be && be.isMaster() ? be : null;
    }

    public ItemStackHandler items() {
        return items;
    }

    public ContainerData data() {
        return data;
    }

    private static boolean isFlux(ItemStack stack) {
        return stack.is(ModTags.INDUCTION_FLUX);
    }

    private boolean sameItemInOtherCrucibleSlot(int slot, ItemStack stack) {
        ItemStack other = items.getStackInSlot(slot == SLOT_A ? SLOT_B : SLOT_A);
        ItemStack self = items.getStackInSlot(slot);
        return self.isEmpty() && !other.isEmpty() && ItemStack.isSameItemSameTags(other, stack);
    }

    // =============================================================================================
    // Servidor
    // =============================================================================================
    void serverTick(Level level) {
        ItemStack a = items.getStackInSlot(SLOT_A), b = items.getStackInSlot(SLOT_B);
        InductionRecipe recipe = findRecipe(level, a, b);
        int[] use = recipe == null ? null : recipe.consumption(a, b);
        boolean flux = !items.getStackInSlot(SLOT_FLUX).isEmpty();
        float before = temperature;

        if (recipe == null || use == null) {
            status = IDLE;
            progress = 0;
            maxProgress = 0;
            targetTemp = 0;
            powerPercent = 0;
            cool();
        } else if (recipe.needsMold() && items.getStackInSlot(SLOT_MOLD).isEmpty()) {
            status = NO_MOLD;
            targetTemp = recipe.temperature();
            powerPercent = 0;
            cool();
        } else if (!outputFits(recipe.result())) {
            status = OUTPUT_FULL;
            targetTemp = recipe.temperature();
            powerPercent = 0;
            cool();
        } else {
            targetTemp = recipe.temperature();
            maxProgress = recipe.ticks(flux);
            if (level.getGameTime() % 20 == 0) boost = com.modtek.core.machine.NetBoost.of(level, worldPosition);
            // com pouca energia trabalha devagar, na proporcao do que chega; antes uma Peltier so nunca terminava uma liga
            int got = Math.min(recipe.power(), energy.getEnergyStored());
            float share = got / (float) recipe.power();
            powerPercent = Math.round(100f * share);
            boolean enough = share >= MIN_SHARE && energy.consume(got);
            if (enough) {
                if (temperature < targetTemp) {
                    temperature = Math.min(targetTemp, temperature + HEAT_PER_TICK * share);
                } else {
                    temperature = Math.max(targetTemp, temperature - COOL_PER_TICK); // receita mais fria: assenta
                }
            } else {
                cool();
            }
            if (temperature >= targetTemp) {
                status = MELTING;
                bonus += boost * share;                                    // rede do Data-Center acelera a fusao
                progress += (int) bonus;
                bonus -= (int) bonus;
                if (progress >= maxProgress) {
                    finish(recipe, use, flux);
                }
            } else {
                status = enough ? HEATING : NO_POWER;
            }
        }

        if (temperature != before) {
            setChanged();
        }
        updateHeatState(level);
        if (status != lastSyncedStatus || (++syncTimer >= 10 && Math.abs(temperature - lastSyncedTemp) >= 1f)) {
            lastSyncedStatus = status;
            syncTimer = 0;
            lastSyncedTemp = temperature;
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    private void cool() {
        temperature = Math.max(AMBIENT, temperature - COOL_PER_TICK);
        if (temperature < targetTemp || targetTemp == 0) {
            progress = Math.max(0, progress - 1); // o metal volta a solidificar devagar
        }
    }

    @Nullable
    private InductionRecipe findRecipe(Level level, ItemStack a, ItemStack b) {
        if (a.isEmpty() && b.isEmpty()) {
            return null;
        }
        if (cached != null && cached.consumption(a, b) != null) {
            return cached;
        }
        for (InductionRecipe r : level.getRecipeManager().getAllRecipesFor(ModRecipes.INDUCTION_TYPE.get())) {
            if (r.consumption(a, b) != null) {
                cached = r;
                return r;
            }
        }
        return null;
    }

    private boolean outputFits(ItemStack result) {
        ItemStack out = items.getStackInSlot(SLOT_OUT);
        if (out.isEmpty()) {
            return true;
        }
        return ItemStack.isSameItemSameTags(out, result) && out.getCount() + result.getCount() <= out.getMaxStackSize();
    }

    private void finish(InductionRecipe recipe, int[] use, boolean flux) {
        if (level != null) level.playSound(null, worldPosition, com.modtek.core.ModSounds.get("induction_furnace.done"), net.minecraft.sounds.SoundSource.BLOCKS, 0.8f, 1f);
        com.modtek.core.diary.Diary.near(level, worldPosition, "melt");
        if (level != null) meter.add(level.getGameTime(), recipe.result().getCount());
        items.extractItem(SLOT_A, use[0], false);
        items.extractItem(SLOT_B, use[1], false);
        if (flux) {
            items.extractItem(SLOT_FLUX, 1, false);
        }
        ItemStack out = items.getStackInSlot(SLOT_OUT);
        if (out.isEmpty()) {
            items.setStackInSlot(SLOT_OUT, recipe.result().copy());
        } else {
            out.grow(recipe.result().getCount());
            items.setStackInSlot(SLOT_OUT, out);
        }
        progress = 0;
        if (level != null) {
            level.playSound(null, worldPosition, SoundEvents.LAVA_EXTINGUISH, SoundSource.BLOCKS, 0.35f, 1.4f);
        }
    }

    /** Troca o modelo das duas metades quando a faixa de calor muda. */
    private void updateHeatState(Level level) {
        int heat = heatLevel(temperature);
        BlockState state = getBlockState();
        if (state.getValue(InductionFurnaceBlock.HEAT) == heat) {
            return;
        }
        level.setBlock(worldPosition, state.setValue(InductionFurnaceBlock.HEAT, heat), Block.UPDATE_ALL);
        BlockPos other = worldPosition.relative(InductionFurnaceBlock.partnerDirection(state));
        BlockState otherState = level.getBlockState(other);
        if (otherState.getBlock() instanceof InductionFurnaceBlock) {
            level.setBlock(other, otherState.setValue(InductionFurnaceBlock.HEAT, heat), Block.UPDATE_ALL);
        }
    }

    // =============================================================================================
    // Cliente
    // =============================================================================================
    void clientTick() {
        prevNeedle = needle;
        needle += (temperature - needle) * 0.15f;
        if (isMaster()) {
            boolean working = clientStatus == HEATING || clientStatus == MELTING;
            com.modtek.core.client.MachineSounds.tick(this, "induction_furnace", worldPosition, working ? 0.5f + 0.5f * Mth.clamp(temperature / 1500f, 0f, 1f) : 0f, 0.8f, 0.85f, 1.15f);
        }
    }

    /** Temperatura que o ponteiro do termometro mostra neste frame. */
    public float needleTemperature(float partialTick) {
        return Mth.lerp(partialTick, prevNeedle, needle);
    }

    /** So no cliente: os metais que aparecem boiando no cadinho. */
    public java.util.List<ItemStack> melting() { return melting; }

    private final java.util.List<ItemStack> melting = new java.util.ArrayList<>(2);

    public float temperature() {
        return temperature;
    }

    // =============================================================================================
    // Capabilities, menu, NBT e sincronia
    // =============================================================================================
    @Nonnull
    @Override
    public <T> LazyOptional<T> getCapability(@Nonnull Capability<T> cap, @Nullable Direction side) {
        if (!isMaster()) {
            InductionFurnaceBlockEntity m = master();
            return m != null ? m.getCapability(cap, side) : LazyOptional.empty();
        }
        if (cap == ForgeCapabilities.ENERGY) {
            return energyCap.cast();
        }
        if (cap == ForgeCapabilities.ITEM_HANDLER) {
            return side == Direction.DOWN ? outputCap.cast() : inputCap.cast();
        }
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
        return Component.translatable("block.modtek.induction_furnace");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inv, Player player) {
        return new InductionFurnaceMenu(id, inv, this, data);
    }

    /** Joga o conteudo no chao quando o forno e quebrado. */
    public void dropContents(Level level) {
        SimpleContainer c = new SimpleContainer(SLOTS);
        for (int i = 0; i < SLOTS; i++) {
            c.setItem(i, items.getStackInSlot(i));
        }
        net.minecraft.world.Containers.dropContents(level, worldPosition, c);
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        if (!isMaster()) {
            return;
        }
        tag.put("Items", items.serializeNBT());
        tag.putInt("Energy", energy.getEnergyStored());
        tag.putFloat("Temperature", temperature);
        tag.putInt("Progress", progress);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        if (tag.contains("Items")) {
            items.deserializeNBT(tag.getCompound("Items"));
        }
        energy.setStored(tag.getInt("Energy"));
        temperature = tag.contains("Temperature") ? tag.getFloat("Temperature") : AMBIENT;
        progress = tag.getInt("Progress");
    }

    @Override
    public CompoundTag getUpdateTag() {
        CompoundTag tag = super.getUpdateTag();
        tag.putFloat("Temperature", temperature);
        tag.putInt("Status", status);
        net.minecraft.nbt.ListTag show = new net.minecraft.nbt.ListTag();                                      // o que esta derretendo, para aparecer no cadinho
        if (status == HEATING || status == MELTING) for (int i : new int[]{SLOT_A, SLOT_B})
            if (!items.getStackInSlot(i).isEmpty()) show.add(items.getStackInSlot(i).copyWithCount(1).save(new CompoundTag()));
        tag.put("Show", show);
        return tag;
    }

    @Override
    public void handleUpdateTag(CompoundTag tag) {
        temperature = tag.getFloat("Temperature");
        clientStatus = tag.getInt("Status");
        melting.clear();
        for (net.minecraft.nbt.Tag t : tag.getList("Show", net.minecraft.nbt.Tag.TAG_COMPOUND)) melting.add(ItemStack.of((CompoundTag) t));
    }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void onDataPacket(net.minecraft.network.Connection net, ClientboundBlockEntityDataPacket pkt) {
        CompoundTag tag = pkt.getTag();
        if (tag != null) {
            handleUpdateTag(tag);
        }
    }

    @Override
    public AABB getRenderBoundingBox() {
        return new AABB(worldPosition).inflate(1); // o termometro fica no bloco vizinho (RIGHT)
    }
}
