package com.modtek.colony;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.modtek.core.ModBlockEntities;
import com.modtek.core.ModEntities;
import com.modtek.core.energy.MachineEnergyStorage;
import com.modtek.core.logistics.ItemDrumBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.items.IItemHandler;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** O Formigueiro: guarda a energia da colonia, conta as formigas e enxerga as bancadas e os baus em volta. */
public class AntNestBlockEntity extends BlockEntity {
    public static final int RANGE = 8, MAX_ANTS = 12, ANT_FE = 4;

    private final int[] ants = new int[AntRole.values().length];
    private final MachineEnergyStorage energy = new MachineEnergyStorage(100_000, 2_000, this::setChanged);
    private LazyOptional<net.minecraftforge.energy.IEnergyStorage> energyCap = LazyOptional.of(() -> energy);
    private final List<BlockPos> benches = new ArrayList<>(), stores = new ArrayList<>();
    /** Bancada -> montadora que esta nela. */
    private final Map<BlockPos, UUID> claims = new HashMap<>();
    private long seen = Long.MIN_VALUE;

    public AntNestBlockEntity(BlockPos pos, BlockState s) { super(ModBlockEntities.ANT_NEST.get(), pos, s); }

    public int count(AntRole r) { return ants[r.ordinal()]; }

    public int total() {
        int n = 0;
        for (int c : ants) n += c;
        return n;
    }

    public void charge(int fe) { energy.receiveEnergy(fe, false); }

    /** Uma formiga trabalhando gasta a energia do formigueiro; sem energia ela para. */
    public boolean feed() {
        if (energy.getEnergyStored() < ANT_FE) return false;
        energy.setStored(energy.getEnergyStored() - ANT_FE);
        return true;
    }

    public boolean addAnt(AntRole role) {
        if (!(level instanceof ServerLevel sl) || total() >= MAX_ANTS) return false;
        AntEntity a = ModEntities.ANT.get().create(sl);
        if (a == null) return false;
        a.moveTo(worldPosition.getX() + .5, worldPosition.getY() + 1, worldPosition.getZ() + .5, sl.random.nextFloat() * 360, 0);
        a.join(worldPosition, role);
        sl.addFreshEntity(a);
        ants[role.ordinal()]++;
        setChanged();
        return true;
    }

    /** Tira uma formiga (a ultima classe primeiro) e devolve o item dela. */
    public ItemStack removeAnt() {
        for (int i = ants.length - 1; i >= 0; i--) {
            if (ants[i] == 0) continue;
            AntRole role = AntRole.values()[i];
            for (AntEntity a : nearby()) {
                if (a.role() != role) continue;
                a.leave();
                break;
            }
            ants[i]--;
            setChanged();
            return new ItemStack(item(role));
        }
        return ItemStack.EMPTY;
    }

    private static net.minecraft.world.item.Item item(AntRole r) {
        return r == AntRole.CARRIER ? com.modtek.core.ModItems.ANT_CARRIER.get() : com.modtek.core.ModItems.ANT_ASSEMBLER.get();
    }

    private List<AntEntity> nearby() {
        return level.getEntitiesOfClass(AntEntity.class, new net.minecraft.world.phys.AABB(worldPosition).inflate(RANGE + 8), a -> worldPosition.equals(a.nest()));
    }

    public void dismiss() {
        if (level == null || level.isClientSide) return;
        nearby().forEach(AntEntity::leave);
        for (AntRole r : AntRole.values()) if (ants[r.ordinal()] > 0) Block.popResource(level, worldPosition, new ItemStack(item(r), ants[r.ordinal()]));
        java.util.Arrays.fill(ants, 0);
    }

    public Component report() {
        return Component.translatable("message.modtek.nest", count(AntRole.CARRIER), count(AntRole.ASSEMBLER), energy.getEnergyStored());
    }

    private void look() {
        if (level.getGameTime() - seen < 40 && seen != Long.MIN_VALUE) return;
        seen = level.getGameTime();
        benches.clear();
        stores.clear();
        for (BlockPos p : BlockPos.betweenClosed(worldPosition.offset(-RANGE, -2, -RANGE), worldPosition.offset(RANGE, 2, RANGE))) {
            if (!level.isLoaded(p)) continue;
            BlockEntity be = level.getBlockEntity(p);
            if (be instanceof AntBenchBlockEntity) benches.add(p.immutable());
            else if (be instanceof ItemDrumBlockEntity || be instanceof BaseContainerBlockEntity && !(be instanceof AbstractFurnaceBlockEntity)) stores.add(p.immutable());
        }
    }

    public List<AntBenchBlockEntity> benches() {
        look();
        List<AntBenchBlockEntity> out = new ArrayList<>();
        for (BlockPos p : benches) if (level.getBlockEntity(p) instanceof AntBenchBlockEntity b) out.add(b);
        return out;
    }

    public List<BlockPos> stores() {
        look();
        return stores;
    }

    @Nullable
    public IItemHandler store(BlockPos p) {
        BlockEntity be = level.getBlockEntity(p);
        return be == null ? null : be.getCapability(ForgeCapabilities.ITEM_HANDLER, Direction.UP).orElse(null);
    }

    public boolean claim(BlockPos bench, UUID ant) {
        UUID who = claims.get(bench);
        if (who != null && !who.equals(ant) && level instanceof ServerLevel sl && sl.getEntity(who) instanceof AntEntity a && a.isAlive() && bench.equals(a.goal())) return false;
        claims.put(bench, ant);
        return true;
    }

    @Override
    protected void saveAdditional(CompoundTag t) {
        super.saveAdditional(t);
        t.putIntArray("Ants", ants);
        t.putInt("Energy", energy.getEnergyStored());
    }

    @Override
    public void load(CompoundTag t) {
        super.load(t);
        int[] a = t.getIntArray("Ants");
        for (int i = 0; i < ants.length; i++) ants[i] = i < a.length ? a[i] : 0;
        energy.setStored(t.getInt("Energy"));
    }

    @Override
    public <T> @NotNull LazyOptional<T> getCapability(@NotNull Capability<T> cap, @Nullable Direction side) {
        return cap == ForgeCapabilities.ENERGY && !remove ? energyCap.cast() : super.getCapability(cap, side);
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        energyCap.invalidate();
    }

    @Override
    public void reviveCaps() {
        super.reviveCaps();
        energyCap = LazyOptional.of(() -> energy);
    }
}
