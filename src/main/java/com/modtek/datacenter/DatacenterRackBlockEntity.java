package com.modtek.datacenter;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

import com.modtek.core.ModBlockEntities;
import com.modtek.core.energy.MachineEnergyStorage;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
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
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.energy.IEnergyStorage;
import net.minecraftforge.items.ItemStackHandler;

/**
 * Rack de Servidor: comeca vazio. Slots filtrados: 1 Placa-Mae, 2 CPUs, 4 RAMs, 2 GPUs, 2 Discos. Liga com no
 * minimo Placa-Mae + CPU + RAM + Disco e FE suficiente (soma do consumo das pecas; x2 treinando). As pecas aquecem
 * o rack; Unidades de Resfriamento encostadas tiram calor. Passou de 95 C: OVERHEATED (desarma ate 60 C).
 * Racks encostados dividem a energia entre si (pilha com 1 cabo so).
 */
public class DatacenterRackBlockEntity extends BlockEntity implements MenuProvider {
    public static final int SLOT_MB = 0, SLOT_CPU = 1, SLOT_RAM = 3, SLOT_GPU = 7, SLOT_DRIVE = 9, SLOTS = 11;
    public static final int CAPACITY = 60_000, MAX_IN = 6_000;
    public static final float THROTTLE = 80f, TRIP = 95f, REARM = 60f, AMBIENT = 25f;
    public static final int DATA_COUNT = 12;

    /** Tipo aceito em cada slot. */
    public static HardwarePart.Type slotType(int slot) {
        if (slot == SLOT_MB) return HardwarePart.Type.MOTHERBOARD;
        if (slot < SLOT_RAM) return HardwarePart.Type.CPU;
        if (slot < SLOT_GPU) return HardwarePart.Type.RAM;
        if (slot < SLOT_DRIVE) return HardwarePart.Type.GPU;
        return HardwarePart.Type.DRIVE;
    }

    private final ItemStackHandler items = new ItemStackHandler(SLOTS) {
        @Override
        public boolean isItemValid(int slot, @Nonnull ItemStack stack) {
            return HardwarePart.is(stack, slotType(slot));
        }

        @Override
        public int getSlotLimit(int slot) {
            return 1;
        }

        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
            sync();
        }
    };
    private final MachineEnergyStorage energy = new MachineEnergyStorage(CAPACITY, MAX_IN, this::setChanged);
    private final LazyOptional<IEnergyStorage> energyCap = LazyOptional.of(() -> energy);

    private float temperature = AMBIENT;
    private boolean running, overheated;
    private int draw, trainingTicks, coolers;

    private final ContainerData data = new ContainerData() {
        @Override
        public int get(int i) {
            return switch (i) {
                case 0 -> energy.getEnergyStored() & 0xFFFF;
                case 1 -> energy.getEnergyStored() >>> 16;
                case 2 -> Math.round(temperature * 10);
                case 3 -> draw;
                case 4 -> (running ? 1 : 0) | (overheated ? 2 : 0) | (isTraining() ? 4 : 0) | (hasMinimum() ? 8 : 0);
                case 5 -> coolers;
                case 6 -> (int) total(HardwarePart.Type.RAM);
                case 7 -> (int) total(HardwarePart.Type.GPU);
                case 8 -> (int) (total(HardwarePart.Type.DRIVE) & 0xFFFF);
                case 9 -> (int) (total(HardwarePart.Type.DRIVE) >>> 16);
                case 10 -> (int) total(HardwarePart.Type.CPU);
                case 11 -> rawDraw();
                default -> 0;
            };
        }

        @Override
        public void set(int i, int v) {
        }

        @Override
        public int getCount() {
            return DATA_COUNT;
        }
    };

    public DatacenterRackBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.DATACENTER_RACK.get(), pos, state);
    }

    public ItemStackHandler items() {
        return items;
    }

    /** Soma da capacidade de um tipo (GB ou pontos de CPU). */
    public long total(HardwarePart.Type type) {
        long sum = 0;
        for (int i = 0; i < SLOTS; i++) {
            HardwarePart p = HardwarePart.of(items.getStackInSlot(i));
            if (p != null && p.type == type) sum += p.capacity;
        }
        return sum;
    }

    private boolean has(HardwarePart.Type type) {
        for (int i = 0; i < SLOTS; i++) {
            if (HardwarePart.is(items.getStackInSlot(i), type)) return true;
        }
        return false;
    }

    public boolean hasMinimum() {
        return has(HardwarePart.Type.MOTHERBOARD) && has(HardwarePart.Type.CPU) && has(HardwarePart.Type.RAM) && has(HardwarePart.Type.DRIVE);
    }

    public boolean isEmpty() {
        for (int i = 0; i < SLOTS; i++) if (!items.getStackInSlot(i).isEmpty()) return false;
        return true;
    }

    private int rawDraw() {
        int fe = 0;
        for (int i = 0; i < SLOTS; i++) {
            HardwarePart p = HardwarePart.of(items.getStackInSlot(i));
            if (p != null) fe += p.fe;
        }
        return fe;
    }

    private float heat() {
        float h = 0;
        for (int i = 0; i < SLOTS; i++) {
            HardwarePart p = HardwarePart.of(items.getStackInSlot(i));
            if (p != null) h += p.heat;
        }
        return h;
    }

    public boolean isRunning() { return running; }
    public boolean isOverheated() { return overheated; }
    public boolean isThrottling() { return running && temperature >= THROTTLE; }
    /** Multiplicador de desempenho por temperatura: 1.0 abaixo de 80 C, cai ate 0.5 perto de 95 C. */
    public float perfMultiplier() {
        if (!running) return 0f;
        if (temperature < THROTTLE) return 1f;
        return Math.max(0.5f, 1f - ((temperature - THROTTLE) / (TRIP - THROTTLE)) * 0.5f);
    }
    /** Unidades de Resfriamento ativas encostadas neste rack (Fase 4: requisito das cirurgias). */
    public int coolers() {
        return coolers;
    }

    public float temperature() { return temperature; }
    public int draw() { return running ? draw : 0; }
    public boolean isTraining() { return trainingTicks > 0; }

    /** Overclock da rede: esquenta e consome o dobro enquanto o Terminal renovar (a cada 1 s). */
    private int overclockTicks;

    private int chipTicks;
    private float chipHeat = 1f;

    /** Bonus de calor do Chip de Personalidade da IA da rede (o Terminal renova a cada 1 s). */
    public void markChip(float mult) {
        chipTicks = 30;
        chipHeat = mult;
    }

    /** Calor que este rack solta por tick quando ligado, ja com treino, overclock e chip. */
    public float heatPerTick() {
        return heat() * (isTraining() ? 2 : 1) * (overclockTicks > 0 ? 2 : 1) * (chipTicks > 0 ? chipHeat : 1f) * 0.02f;
    }

    public void markOverclock() { overclockTicks = 30; }

    /** O Terminal de IA marca o rack enquanto treina (consumo e calor em dobro). */
    public void markTraining() {
        trainingTicks = 60;
    }

    // =============================================================================================
    public void serverTick(Level level) {
        boolean wasRunning = running, wasHot = overheated;
        if (trainingTicks > 0) trainingTicks--;
        shareEnergy(level);

        coolers = 0;
        for (Direction d : Direction.values()) {
            if (level.getBlockEntity(worldPosition.relative(d)) instanceof RackCoolerBlockEntity c && c.isCooling()) coolers++;
        }
        if (overheated && temperature < REARM) overheated = false;
        if (overclockTicks > 0) overclockTicks--;
        if (chipTicks > 0) chipTicks--;
        int mult = (isTraining() ? 2 : 1) * (overclockTicks > 0 ? 2 : 1);
        draw = rawDraw() * mult;
        running = !overheated && hasMinimum() && energy.consume(draw);
        if (running && level.getGameTime() % 20 == 0) com.modtek.core.diary.Diary.near(level, worldPosition, "rack");
        float heatIn = running ? heatPerTick() : 0f;
        temperature += heatIn - 0.004f * (temperature - AMBIENT) - coolers * 0.012f * Math.max(0f, temperature - AMBIENT);
        temperature = Math.max(AMBIENT - 5f, temperature);
        if (running && temperature >= THROTTLE && temperature < TRIP && level.getGameTime() % 20 == 0
                && level instanceof ServerLevel sl) {
            sl.sendParticles(ParticleTypes.CLOUD, worldPosition.getX() + .5, worldPosition.getY() + 1.02, worldPosition.getZ() + .5, 1, .2, .05, .2, 0.01);
        }
        if (running && temperature >= TRIP) {
            overheated = true;
            running = false;
            level.playSound(null, worldPosition, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.8f, 1.4f);
            if (level instanceof ServerLevel sl) {
                sl.sendParticles(ParticleTypes.SMOKE, worldPosition.getX() + .5, worldPosition.getY() + 1.05, worldPosition.getZ() + .5, 12, .3, .1, .3, 0.02);
            }
        }
        BlockState s = getBlockState();
        boolean populated = !isEmpty();
        if (s.getValue(DatacenterRackBlock.POWERED) != running || s.getValue(DatacenterRackBlock.POPULATED) != populated) {
            level.setBlock(worldPosition, s.setValue(DatacenterRackBlock.POWERED, running).setValue(DatacenterRackBlock.POPULATED, populated), Block.UPDATE_ALL);
        }
        if (wasRunning != running || wasHot != overheated) sync();
        setChanged();
    }

    /** Racks encostados equalizam a energia (metade da diferenca, ate 2000 FE/t). */
    private void shareEnergy(Level level) {
        for (Direction d : Direction.values()) {
            if (level.getBlockEntity(worldPosition.relative(d)) instanceof DatacenterRackBlockEntity other) {
                int diff = energy.getEnergyStored() - other.energy.getEnergyStored();
                if (diff > 2) {
                    int mv = Math.min(2_000, diff / 2);
                    energy.setStored(energy.getEnergyStored() - mv);
                    other.energy.setStored(other.energy.getEnergyStored() + mv);
                }
            }
        }
    }

    private void sync() {
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    // =============================================================================================
    @Override
    public Component getDisplayName() {
        return Component.translatable("block.modtek.datacenter_rack");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inv, Player player) {
        return new DatacenterRackMenu(id, inv, this, data);
    }

    @Nonnull
    @Override
    public <T> LazyOptional<T> getCapability(@Nonnull Capability<T> cap, @Nullable Direction side) {
        if (cap == ForgeCapabilities.ENERGY) return energyCap.cast();
        return super.getCapability(cap, side);
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        energyCap.invalidate();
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
        tag.putFloat("Temp", temperature);
        tag.putBoolean("Overheated", overheated);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        if (tag.contains("Items")) items.deserializeNBT(tag.getCompound("Items"));
        energy.setStored(tag.getInt("Energy"));
        temperature = tag.contains("Temp") ? tag.getFloat("Temp") : AMBIENT;
        overheated = tag.getBoolean("Overheated");
    }

    @Override
    public CompoundTag getUpdateTag() {
        CompoundTag tag = super.getUpdateTag();
        tag.put("Items", items.serializeNBT());
        tag.putBoolean("Running", running);
        tag.putBoolean("Overheated", overheated);
        return tag;
    }

    @Override
    public void handleUpdateTag(CompoundTag tag) {
        if (tag.contains("Items")) items.deserializeNBT(tag.getCompound("Items"));
        running = tag.getBoolean("Running");
        overheated = tag.getBoolean("Overheated");
    }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void onDataPacket(net.minecraft.network.Connection net, ClientboundBlockEntityDataPacket pkt) {
        if (pkt.getTag() != null) handleUpdateTag(pkt.getTag());
    }

    /** Cliente: LED (pulsa ligado, pisca vermelho superaquecido). */
    public boolean clientRunning() { return running; }
    public boolean clientOverheated() { return overheated; }

    static int clamp(int v) {
        return Mth.clamp(v, 0, Short.MAX_VALUE);
    }
}
