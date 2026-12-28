package com.modtek.datacenter;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

import com.modtek.core.ModBlockEntities;
import com.modtek.core.energy.MachineEnergyStorage;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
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
 * Gabinete de PC (Padrao ou Panoramico): comeca vazio. Baias: Placa-Mae, CPU, Cooler de CPU, 2 RAMs, GPU
 * (opcional), Disco e Fonte ATX. Liga com tudo menos a GPU e FE (50 a 250 FE/t conforme as pecas). Recebe FE por
 * cabo direto ou pela Mesa Modular embaixo (a mesa conduz: puxa de fontes encostadas em qualquer mesa da fileira).
 */
public class PcCaseBlockEntity extends BlockEntity implements MenuProvider {
    public static final int SLOT_MB = 0, SLOT_CPU = 1, SLOT_COOLER = 2, SLOT_RAM = 3, SLOT_GPU = 5, SLOT_DRIVE = 6, SLOT_PSU = 7, SLOTS = 8;
    public static final int CAPACITY = 20_000;
    public static final int DATA_COUNT = 6;

    public static HardwarePart.Type slotType(int slot) {
        return switch (slot) {
            case SLOT_MB -> HardwarePart.Type.MOTHERBOARD;
            case SLOT_CPU -> HardwarePart.Type.CPU;
            case SLOT_COOLER -> HardwarePart.Type.CPU_COOLER;
            case 3, 4 -> HardwarePart.Type.RAM;
            case SLOT_GPU -> HardwarePart.Type.GPU;
            case SLOT_DRIVE -> HardwarePart.Type.DRIVE;
            default -> HardwarePart.Type.PSU;
        };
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
    private final MachineEnergyStorage energy = new MachineEnergyStorage(CAPACITY, 2_000, this::setChanged);
    private final LazyOptional<IEnergyStorage> energyCap = LazyOptional.of(() -> energy);
    private boolean powered;
    private int draw, sourceTimer;
    private String note = "";
    private final List<BlockPos> deskSources = new ArrayList<>();

    private final ContainerData data = new ContainerData() {
        @Override
        public int get(int i) {
            return switch (i) {
                case 0 -> energy.getEnergyStored() & 0xFFFF;
                case 1 -> energy.getEnergyStored() >>> 16;
                case 2 -> draw();
                case 3 -> (powered ? 1 : 0) | (hasMinimum() ? 2 : 0);
                case 4 -> deskSources.size();
                case 5 -> missingMask();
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

    public PcCaseBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.PC_CASE.get(), pos, state);
    }

    public ItemStackHandler items() {
        return items;
    }

    public boolean isPowered() {
        return powered;
    }

    public boolean hasGpu() {
        return part(SLOT_GPU) != null;
    }

    public int cpuScore() {
        HardwarePart p = part(SLOT_CPU);
        return p == null ? 0 : p.capacity;
    }

    public long ramGb() {
        long s = 0;
        for (int i = SLOT_RAM; i <= SLOT_RAM + 1; i++) {
            HardwarePart p = part(i);
            if (p != null) s += p.capacity;
        }
        return s;
    }

    public long driveGb() {
        HardwarePart p = part(SLOT_DRIVE);
        return p == null ? 0 : p.capacity;
    }

    public int noteMaxLen() {
        long d = driveGb();
        if (d >= 5_000) return 240;
        if (d >= 1_000) return 160;
        return 80;
    }

    public String note() {
        return note;
    }

    public void setNote(String raw) {
        String s = raw == null ? "" : raw;
        int max = noteMaxLen();
        note = s.length() > max ? s.substring(0, max) : s;
        setChanged();
    }

    @Nullable
    public HardwarePart part(int slot) {
        return HardwarePart.of(items.getStackInSlot(slot));
    }

    /** Bits das pecas obrigatorias que faltam (0 placa, 1 cpu, 2 cooler, 3 ram, 4 disco, 5 fonte). */
    public int missingMask() {
        int m = 0;
        if (part(SLOT_MB) == null) m |= 1;
        if (part(SLOT_CPU) == null) m |= 2;
        if (part(SLOT_COOLER) == null) m |= 4;
        if (part(SLOT_RAM) == null && part(SLOT_RAM + 1) == null) m |= 8;
        if (part(SLOT_DRIVE) == null) m |= 16;
        if (part(SLOT_PSU) == null) m |= 32;
        return m;
    }

    public boolean hasMinimum() {
        return missingMask() == 0;
    }

    public int draw() {
        int fe = 0;
        for (int i = 0; i < SLOTS; i++) {
            HardwarePart p = part(i);
            if (p != null) fe += p.fe;
        }
        return Mth.clamp(30 + fe / 2, 50, 250);
    }

    public boolean isEmpty() {
        for (int i = 0; i < SLOTS; i++) if (!items.getStackInSlot(i).isEmpty()) return false;
        return true;
    }

    public void serverTick(Level level) {
        pullFromDesk(level);
        boolean was = powered;
        draw = draw();
        powered = hasMinimum() && energy.consume(draw);
        if (powered && level.getGameTime() % 20 == 0) com.modtek.core.diary.Diary.near(level, worldPosition, "pc");
        BlockState s = getBlockState();
        boolean populated = !isEmpty();
        if (s.getValue(PcCaseBlock.POWERED) != powered || s.getValue(PcCaseBlock.POPULATED) != populated) {
            level.setBlock(worldPosition, s.setValue(PcCaseBlock.POWERED, powered).setValue(PcCaseBlock.POPULATED, populated), Block.UPDATE_ALL);
        }
        if (was != powered) sync();
    }

    /** A mesa conduz FE: procura fontes de energia encostadas nas mesas ligadas (a do gabinete e as vizinhas). */
    private void pullFromDesk(Level level) {
        if (--sourceTimer <= 0) {
            sourceTimer = 40;
            deskSources.clear();
            Set<BlockPos> seen = new HashSet<>();
            ArrayDeque<BlockPos> queue = new ArrayDeque<>();
            for (Direction d : Direction.values()) {
                BlockPos n = worldPosition.relative(d);
                if (level.getBlockState(n).getBlock() instanceof ModularDeskBlock) queue.add(n);
            }
            while (!queue.isEmpty() && seen.size() < 32) {
                BlockPos p = queue.poll();
                if (!seen.add(p)) continue;
                for (Direction d : Direction.values()) {
                    BlockPos n = p.relative(d);
                    if (n.equals(worldPosition)) continue;
                    if (level.getBlockState(n).getBlock() instanceof ModularDeskBlock) {
                        queue.add(n);
                    } else {
                        BlockEntity be = level.getBlockEntity(n);
                        if (be != null && !(be instanceof PcCaseBlockEntity)
                                && be.getCapability(ForgeCapabilities.ENERGY, d.getOpposite()).map(IEnergyStorage::canExtract).orElse(false)) {
                            deskSources.add(n.immutable());
                        }
                    }
                }
            }
        }
        int want = energy.getMaxEnergyStored() - energy.getEnergyStored();
        for (BlockPos src : deskSources) {
            if (want <= 0) break;
            BlockEntity be = level.getBlockEntity(src);
            if (be == null) continue;
            for (Direction d : Direction.values()) {
                IEnergyStorage es = be.getCapability(ForgeCapabilities.ENERGY, d).orElse(null);
                if (es == null || !es.canExtract()) continue;
                int got = es.extractEnergy(Math.min(want, 1_000), false);
                energy.setStored(energy.getEnergyStored() + got);
                want -= got;
                break;
            }
        }
    }

    private void sync() {
        if (level != null && !level.isClientSide) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    @Override
    public Component getDisplayName() {
        return getBlockState().getBlock().getName();
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inv, Player player) {
        return new PcCaseMenu(id, inv, this, data);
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
        tag.putString("Note", note);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        if (tag.contains("Items")) items.deserializeNBT(tag.getCompound("Items"));
        energy.setStored(tag.getInt("Energy"));
        note = tag.getString("Note");
    }

    @Override
    public CompoundTag getUpdateTag() {
        CompoundTag tag = super.getUpdateTag();
        tag.put("Items", items.serializeNBT());
        tag.putBoolean("Powered", powered);
        return tag;
    }

    @Override
    public void handleUpdateTag(CompoundTag tag) {
        if (tag.contains("Items")) items.deserializeNBT(tag.getCompound("Items"));
        powered = tag.getBoolean("Powered");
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
}
