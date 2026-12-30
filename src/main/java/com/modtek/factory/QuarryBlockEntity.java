package com.modtek.factory;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.modtek.ModTek;
import com.modtek.core.ModBlockEntities;
import com.modtek.core.energy.MachineEnergyStorage;
import com.modtek.core.machine.Protection;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.Tags;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemHandlerHelper;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Pedreira: cava uma area de 9x9 na frente, camada por camada, ate o fundo. O que sai vai para os inventarios encostados
 * (bau, esteira, armazem); sem lugar, ela espera. Pode pegar so minerios.
 */
public class QuarryBlockEntity extends BlockEntity {
    public static final int SIZE = 9, FE = 100, CAPACITY = 100_000, TICKS = 4;
    private final MachineEnergyStorage energy = new MachineEnergyStorage(CAPACITY, 4_000, this::setChanged);
    private final LazyOptional<MachineEnergyStorage> cap = LazyOptional.of(() -> energy);
    /** Casa atual: camada (0 = a da pedreira, para baixo) * 81 + posicao. */
    private int cursor = SIZE * SIZE;
    private boolean ores, finished;
    private int state;
    private final List<ItemStack> pending = new ArrayList<>();
    @Nullable
    private UUID owner;
    /** So no cliente: onde a broca esta desenhada. */
    public double headX = Double.NaN, headY, headZ;

    public QuarryBlockEntity(BlockPos pos, BlockState s) { super(ModBlockEntities.QUARRY.get(), pos, s); }

    public void setOwner(UUID id) { owner = id; setChanged(); }
    public void charge(int fe) { energy.receiveEnergy(fe, false); }
    public boolean onlyOres() { return ores; }
    public boolean working() { return state == 1; }
    public boolean finished() { return finished; }
    public int depth() { return cursor / (SIZE * SIZE); }

    public void toggleOres() {
        ores = !ores;
        cursor = SIZE * SIZE;                                                           // volta ao topo para rever
        finished = false;
        sync();
    }

    public Component report() {
        Component mode = Component.translatable(ores ? "message.modtek.quarry.ores" : "message.modtek.quarry.all");
        Component how = Component.translatable("message.modtek.quarry.state" + (finished ? 4 : state));
        return Component.translatable("message.modtek.quarry", mode, how, depth(), energy.getEnergyStored());
    }

    /** A posicao de uma casa da area. */
    public BlockPos cell(int i) {
        Direction f = getBlockState().getValue(BlockStateProperties.HORIZONTAL_FACING), side = f.getClockWise();
        int n = i % (SIZE * SIZE), row = n / SIZE, col = n % SIZE;
        if (row % 2 == 1) col = SIZE - 1 - col;                                          // vai e volta
        return worldPosition.relative(f, 1 + row).relative(side, col - SIZE / 2).below(i / (SIZE * SIZE));
    }

    public BlockPos target() { return cell(cursor); }

    private boolean wanted(ServerLevel sl, BlockPos p, BlockState s) {
        if (s.isAir() || s.liquid() || s.getDestroySpeed(sl, p) < 0 || sl.getBlockEntity(p) != null) return false;
        var key = ForgeRegistries.BLOCKS.getKey(s.getBlock());
        if (key != null && key.getNamespace().equals(ModTek.MOD_ID) && !s.is(Tags.Blocks.ORES)) return false;    // nao desmonta a base
        return !ores || s.is(Tags.Blocks.ORES);
    }

    public void tick() {
        if (!(level instanceof ServerLevel sl) || sl.getGameTime() % TICKS != 0) return;
        if (!pending.isEmpty()) {
            flush();
            if (!pending.isEmpty()) {
                state(2);
                return;
            }
        }
        if (finished || sl.hasNeighborSignal(worldPosition)) {
            state(0);
            return;
        }
        if (energy.getEnergyStored() < FE) {
            state(3);
            return;
        }
        for (int skip = 0; skip < 64; skip++) {                                          // pula o vazio sem perder tempo
            BlockPos p = target();
            if (p.getY() < sl.getMinBuildHeight()) {
                finished = true;
                sync();
                return;
            }
            if (!sl.isLoaded(p)) {
                state(0);
                return;
            }
            BlockState s = sl.getBlockState(p);
            cursor++;
            if (!wanted(sl, p, s) || !Protection.canBreak(sl, p, s, owner)) continue;
            cursor--;
            energy.consume(FE);
            pending.addAll(Block.getDrops(s, sl, p, null));
            sl.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, s), p.getX() + .5, p.getY() + .5, p.getZ() + .5, 8, .3, .3, .3, .05);
            sl.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            sl.playSound(null, worldPosition, SoundEvents.STONE_BREAK, SoundSource.BLOCKS, .35f, .8f);
            state = 1;
            sync();                                                                     // a broca vai ate a casa cavada
            cursor++;
            flush();
            return;
        }
        state(1);
    }

    private void flush() {
        for (Direction d : Direction.values()) {
            BlockPos at = worldPosition.relative(d);
            BlockEntity be = level.isLoaded(at) ? level.getBlockEntity(at) : null;
            IItemHandler h = be == null ? null : be.getCapability(ForgeCapabilities.ITEM_HANDLER, d == Direction.DOWN ? Direction.UP : d.getOpposite()).orElse(null);
            if (h == null) continue;
            for (int i = 0; i < pending.size(); i++) pending.set(i, ItemHandlerHelper.insertItemStacked(h, pending.get(i), false));
            pending.removeIf(ItemStack::isEmpty);
        }
    }

    public List<ItemStack> pending() { return pending; }

    private void state(int s) {
        if (state != s) {
            state = s;
            sync();
        }
    }

    private void sync() {
        setChanged();
        if (level != null && !level.isClientSide) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    @Override
    protected void saveAdditional(CompoundTag t) {
        super.saveAdditional(t);
        t.putInt("Energy", energy.getEnergyStored());
        t.putInt("Cursor", cursor);
        t.putBoolean("Ores", ores);
        t.putBoolean("Finished", finished);
        t.putInt("State", state);
        if (owner != null) t.putUUID("Owner", owner);
        ListTag l = new ListTag();
        pending.forEach(s -> l.add(s.save(new CompoundTag())));
        t.put("Pending", l);
    }

    @Override
    public void load(CompoundTag t) {
        super.load(t);
        energy.setStored(t.getInt("Energy"));
        cursor = Math.max(SIZE * SIZE, t.getInt("Cursor"));
        ores = t.getBoolean("Ores");
        finished = t.getBoolean("Finished");
        state = t.getInt("State");
        owner = t.hasUUID("Owner") ? t.getUUID("Owner") : null;
        pending.clear();
        for (Tag s : t.getList("Pending", Tag.TAG_COMPOUND)) pending.add(ItemStack.of((CompoundTag) s));
    }

    @Override
    public CompoundTag getUpdateTag() { return saveWithoutMetadata(); }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }

    @Override
    public AABB getRenderBoundingBox() { return new AABB(worldPosition).inflate(SIZE + 1, 64, SIZE + 1); }

    @Override
    public @NotNull <T> LazyOptional<T> getCapability(@NotNull Capability<T> c, @Nullable Direction side) {
        return c == ForgeCapabilities.ENERGY ? cap.cast() : super.getCapability(c, side);
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        cap.invalidate();
    }
}
