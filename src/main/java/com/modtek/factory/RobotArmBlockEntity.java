package com.modtek.factory;

import com.modtek.core.ModBlockEntities;
import com.modtek.core.energy.MachineEnergyStorage;
import com.modtek.core.logistics.ConveyorBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemHandlerHelper;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Braco robotico: a esteira fica na frente, o bau atras. Com uma etapa marcada ele busca a peca no bau e monta no que
 * passa; com um filtro, leva aquele item do bau para a esteira; sem nada, tira da esteira e guarda no bau.
 */
public class RobotArmBlockEntity extends BlockEntity {
    public static final int FE = 20, BUFFER = 8_000;

    public enum Tool { GRIPPER, WELDER, PRESS, WRENCH }

    /** O que o ciclo em andamento esta fazendo, e quanto ele dura (ticks). */
    public enum Job {
        NONE(0), WORK(60), FEED(36), UNLOAD(36);

        public final int ticks;

        Job(int ticks) { this.ticks = ticks; }
    }

    private final MachineEnergyStorage energy = new MachineEnergyStorage(BUFFER, 400, this::setChanged);
    private final LazyOptional<MachineEnergyStorage> energyCap = LazyOptional.of(() -> energy);
    private int step = -1;
    private ItemStack filter = ItemStack.EMPTY, parts = ItemStack.EMPTY, held = ItemStack.EMPTY;
    private Job job = Job.NONE;
    private int time;
    /** 0 parado, 1 trabalhando, 2 esperando peca ou lugar, 3 sem energia. */
    private int state;

    public RobotArmBlockEntity(BlockPos pos, BlockState s) { super(ModBlockEntities.ROBOT_ARM.get(), pos, s); }

    public Job job() { return job; }
    public int time() { return time; }
    public int state() { return state; }
    public ItemStack held() { return held; }
    public ItemStack parts() { return parts; }

    @Nullable
    public LineRecipes.Step step() { return step < 0 || step >= LineRecipes.ALL.size() ? null : LineRecipes.ALL.get(step); }

    public Tool tool() {
        LineRecipes.Step r = step();
        if (r == null) return Tool.GRIPPER;
        return switch (r.result()) {
            case "motor_rotor" -> Tool.PRESS;
            case "drive_motor", "speed_upgrade", "efficiency_upgrade", "range_upgrade" -> Tool.WRENCH;
            default -> Tool.WELDER;
        };
    }

    public void setStep(@Nullable LineRecipes.Step r) {
        drop();
        step = r == null ? -1 : LineRecipes.ALL.indexOf(r);
        filter = ItemStack.EMPTY;
        reset();
    }

    public void setFilter(ItemStack s) {
        drop();
        step = -1;
        filter = s.isEmpty() ? ItemStack.EMPTY : s.copyWithCount(1);
        reset();
    }

    public void drop() {
        if (level == null) return;
        for (ItemStack s : new ItemStack[]{parts, held}) if (!s.isEmpty()) Block.popResource(level, worldPosition, s);
        parts = held = ItemStack.EMPTY;
    }

    private void reset() {
        job = Job.NONE;
        time = 0;
        state = 0;
        sync();
    }

    public Component report() {
        LineRecipes.Step r = step();
        Component what = r != null ? Component.translatable("message.modtek.arm.work", r.partItem().getDescription(), r.count(), r.baseItem().getDescription(), r.resultItem().getDescription())
                : !filter.isEmpty() ? Component.translatable("message.modtek.arm.feed", filter.getHoverName())
                : Component.translatable("message.modtek.arm.unload");
        return Component.translatable("message.modtek.arm", what, Component.translatable("message.modtek.arm.state" + state), energy.getEnergyStored());
    }

    public void charge(int fe) { energy.receiveEnergy(fe, false); }

    private Direction facing() { return getBlockState().getValue(BlockStateProperties.HORIZONTAL_FACING); }

    @Nullable
    private ConveyorBlockEntity belt() {
        BlockPos at = worldPosition.relative(facing());
        return level.isLoaded(at) && level.getBlockEntity(at) instanceof ConveyorBlockEntity c ? c : null;
    }

    @Nullable
    private IItemHandler chest() {
        BlockPos at = worldPosition.relative(facing().getOpposite());
        if (!level.isLoaded(at)) return null;
        BlockEntity be = level.getBlockEntity(at);
        return be == null ? null : be.getCapability(ForgeCapabilities.ITEM_HANDLER, facing()).orElse(null);
    }

    /** So no cliente: quanto a garra esta fechada (0..1), para fechar aos poucos. */
    public float grip, gripPrev;

    public void clientTick() {
        gripPrev = grip;
        grip += ((held.isEmpty() ? 0 : 1) - grip) * .4f;
        if (job != Job.NONE && state == 1 && time < job.ticks) time++;
    }

    public void tick() {
        if (!(level instanceof ServerLevel sl)) return;
        ConveyorBlockEntity belt = belt();
        if (belt != null && energy.getEnergyStored() < BUFFER / 2) energy.setStored(energy.getEnergyStored() + belt.drain(100));
        LineRecipes.Step r = step();
        // a peca que este braco trabalha espera na frente dele, mesmo com o braco ocupado
        if (belt != null && r != null) for (ConveyorBlockEntity.Load a : belt.loads())
            if (a.stack.is(r.baseItem()) && a.pos >= .2f && a.pos <= .55f) {
                belt.hold(a, 100);
                break;
            }
        if (job == Job.NONE) {
            if (level.getGameTime() % 4 != 0) return;
            start(belt, r);
            return;
        }
        if (energy.getEnergyStored() < FE) {
            state(3);
            return;
        }
        energy.setStored(energy.getEnergyStored() - FE);
        state(1);
        time++;
        if (job == Job.WORK) work(sl, belt, r);
        else if (job == Job.FEED) feed(belt);
        else unload(belt);
        setChanged();
    }

    private void start(@Nullable ConveyorBlockEntity belt, @Nullable LineRecipes.Step r) {
        IItemHandler chest = chest();
        if (belt == null || chest == null) {
            state(2);
            return;
        }
        boolean go = false;
        if (r != null) {
            ConveyorBlockEntity.Load base = base(belt, r);
            if (base == null) state(0);
            else if (parts.getCount() + count(chest, r.partItem()) < r.count()) state(2);
            else {
                go = true;
                job = Job.WORK;
            }
        } else if (!filter.isEmpty()) {
            if (!belt.loads().isEmpty()) state(0);
            else if (count(chest, filter.getItem()) == 0) state(2);
            else {
                go = true;
                job = Job.FEED;
            }
        } else if (belt.loads().stream().anyMatch(a -> a.pos >= .25f && ItemHandlerHelper.insertItemStacked(chest, a.stack.copy(), true).getCount() < a.stack.getCount())) {
            go = true;
            job = Job.UNLOAD;
        } else state(0);
        if (go) {
            time = 0;
            state = energy.getEnergyStored() < FE ? 3 : 1;
            sync();
        }
    }

    @Nullable
    private static ConveyorBlockEntity.Load base(ConveyorBlockEntity belt, LineRecipes.Step r) {
        for (ConveyorBlockEntity.Load a : belt.loads()) if (a.stack.is(r.baseItem()) && a.pos >= .2f && a.pos <= .55f) return a;
        return null;
    }

    /** 0-10 vai ao bau, pega; 10-20 vira para a esteira; 20-50 trabalha; 50-60 recolhe. */
    private void work(ServerLevel sl, @Nullable ConveyorBlockEntity belt, @Nullable LineRecipes.Step r) {
        if (r == null) {
            reset();
            return;
        }
        if (time == 10) {
            IItemHandler chest = chest();
            if (chest != null) pull(chest, r.partItem(), r.count() - parts.getCount());
            if (parts.getCount() < r.count()) {
                reset();
                return;
            }
            held = parts.copy();
            sync();
        }
        if (time == 24) {
            held = ItemStack.EMPTY;
            sync();
        }
        if (time > 24 && time < 48) effects(sl);
        if (time == 48) {
            ConveyorBlockEntity.Load a = belt == null ? null : base(belt, r);
            if (a != null) {
                if (a.stack.getCount() == 1) {
                    belt.swap(a, r.output());
                    parts.shrink(r.count());
                } else if (belt.offer(r.output(), .5f + ConveyorBlockEntity.GAP + .01f, 0, false).isEmpty()) {
                    belt.take(a, 1);
                    parts.shrink(r.count());
                } else time--;                                                          // sem lugar na frente: espera
                if (time == 48) sound(SoundEvents.EXPERIENCE_ORB_PICKUP, .25f, .6f);
            }
        }
        if (time >= job.ticks) reset();
    }

    private void effects(ServerLevel sl) {
        BlockPos b = worldPosition.relative(facing());
        double x = b.getX() + .5, y = b.getY() + .62, z = b.getZ() + .5;
        switch (tool()) {
            case WELDER -> {
                sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, x, y, z, 4, .08, .02, .08, .25);
                if (time % 4 == 0) sl.sendParticles(ParticleTypes.SMALL_FLAME, x, y, z, 2, .1, .01, .1, .02);
                if (time % 6 == 0) sound(SoundEvents.FIRE_EXTINGUISH, .12f, 2f);
            }
            case PRESS -> {
                if (time % 8 == 0) {
                    sound(SoundEvents.ANVIL_LAND, .18f, 1.5f);
                    sl.sendParticles(ParticleTypes.CRIT, x, y, z, 10, .2, .02, .2, .2);
                }
            }
            default -> {
                if (time % 6 == 0) sound(SoundEvents.TRIPWIRE_CLICK_ON, .4f, 1.6f);
                if (time % 4 == 0) sl.sendParticles(ParticleTypes.WAX_OFF, x, y, z, 2, .2, .05, .2, .5);
            }
        }
    }

    private void feed(@Nullable ConveyorBlockEntity belt) {
        if (time == 10) {
            IItemHandler chest = chest();
            if (chest != null) for (int i = 0; i < chest.getSlots() && held.isEmpty(); i++)
                if (chest.getStackInSlot(i).is(filter.getItem())) held = chest.extractItem(i, 1, false);
            if (held.isEmpty()) {
                reset();
                return;
            }
            sync();
        }
        if (time >= 26 && !held.isEmpty()) {
            if (belt != null && belt.offer(held, .5f, 0, false).isEmpty()) {
                held = ItemStack.EMPTY;
                sync();
            } else time = 26;
        }
        if (time >= job.ticks) reset();
    }

    private void unload(@Nullable ConveyorBlockEntity belt) {
        if (time == 10 && held.isEmpty()) {
            if (belt != null) for (ConveyorBlockEntity.Load a : belt.loads())
                if (a.pos >= .25f) {
                    held = belt.take(a, a.stack.getCount());
                    break;
                }
            if (held.isEmpty()) {
                reset();
                return;
            }
            sync();
        }
        if (time >= 26 && !held.isEmpty()) {
            IItemHandler chest = chest();
            if (chest != null) held = ItemHandlerHelper.insertItemStacked(chest, held, false);
            sync();
            if (!held.isEmpty()) time = 26;                                             // bau cheio: espera com a peca na garra
        }
        if (time >= job.ticks) reset();
    }

    private static int count(IItemHandler h, Item item) {
        int n = 0;
        for (int i = 0; i < h.getSlots(); i++) if (h.getStackInSlot(i).is(item)) n += h.getStackInSlot(i).getCount();
        return n;
    }

    private void pull(IItemHandler h, Item item, int want) {
        for (int i = 0; i < h.getSlots() && want > 0; i++) {
            if (!h.getStackInSlot(i).is(item)) continue;
            ItemStack got = h.extractItem(i, want, false);
            if (got.isEmpty()) continue;
            want -= got.getCount();
            if (parts.isEmpty()) parts = got;
            else parts.grow(got.getCount());
        }
    }

    private void sound(SoundEvent s, float volume, float pitch) { level.playSound(null, worldPosition, s, SoundSource.BLOCKS, volume, pitch); }

    private void state(int s) {
        if (state == s) return;
        state = s;
        sync();
    }

    private void sync() {
        setChanged();
        if (level != null && !level.isClientSide) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    @Override
    protected void saveAdditional(CompoundTag t) {
        super.saveAdditional(t);
        t.putInt("Energy", energy.getEnergyStored());
        t.putInt("Step", step);
        t.put("Filter", filter.save(new CompoundTag()));
        t.put("Parts", parts.save(new CompoundTag()));
        t.put("Held", held.save(new CompoundTag()));
        t.putInt("Job", job.ordinal());
        t.putInt("Time", time);
        t.putInt("State", state);
    }

    @Override
    public void load(CompoundTag t) {
        super.load(t);
        energy.setStored(t.getInt("Energy"));
        step = t.contains("Step") ? t.getInt("Step") : -1;
        filter = ItemStack.of(t.getCompound("Filter"));
        parts = ItemStack.of(t.getCompound("Parts"));
        held = ItemStack.of(t.getCompound("Held"));
        job = Job.values()[Math.floorMod(t.getInt("Job"), Job.values().length)];
        time = t.getInt("Time");
        state = t.getInt("State");
    }

    @Override
    public CompoundTag getUpdateTag() { return saveWithoutMetadata(); }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }

    @Override
    public AABB getRenderBoundingBox() { return new AABB(worldPosition).inflate(2, 2, 2); }

    @Override
    public @NotNull <T> LazyOptional<T> getCapability(@NotNull Capability<T> cap, @Nullable Direction side) {
        return cap == ForgeCapabilities.ENERGY ? energyCap.cast() : super.getCapability(cap, side);
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        energyCap.invalidate();
    }
}
