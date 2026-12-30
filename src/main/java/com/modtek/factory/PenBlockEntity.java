package com.modtek.factory;

import java.util.ArrayList;
import java.util.List;

import com.modtek.core.ModBlockEntities;
import com.modtek.core.energy.MachineEnergyStorage;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.Chicken;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.animal.Rabbit;
import net.minecraft.world.entity.animal.Sheep;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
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
 * Curral Automatico (cuida de vaca, ovelha, porco, galinha e coelho) e Moedor de Monstros. A area e de 7x7 na frente.
 * O que cai vai para os baus encostados; a racao do curral sai deles.
 */
public class PenBlockEntity extends BlockEntity {
    public static final int SIZE = 7, HERD = 8, FE = 200, CAPACITY = 20_000;
    private final MachineEnergyStorage energy = new MachineEnergyStorage(CAPACITY, 1_000, this::setChanged);
    private final LazyOptional<MachineEnergyStorage> cap = LazyOptional.of(() -> energy);

    public PenBlockEntity(BlockPos pos, BlockState s) { super(ModBlockEntities.PEN.get(), pos, s); }

    private boolean grinder() { return getBlockState().getBlock() instanceof PenBlock p && p.grinder; }

    private boolean powered;

    /** Para as pecas pararem quando falta energia. */
    public boolean powered() { return powered; }

    @Override
    public CompoundTag getUpdateTag() { return saveWithoutMetadata(); }

    @Override
    public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getUpdatePacket() {
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
    }

    private ItemStack shown = ItemStack.EMPTY;

    /** O ultimo item recolhido, visto no cocho ou entre os rolos. */
    public ItemStack shown() { return shown; }

    private void show(ItemStack s) {
        if (s.isEmpty() || ItemStack.isSameItem(s, shown) || level == null) return;
        shown = s.copyWithCount(1);
        setChanged();
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    private void puff(ServerLevel sl, net.minecraft.core.particles.ParticleOptions p, int n, double y) {
        sl.sendParticles(p, worldPosition.getX() + .5, worldPosition.getY() + y, worldPosition.getZ() + .5, n, .2, .1, .2, .02);
    }

    public void charge(int fe) { energy.receiveEnergy(fe, false); }

    public AABB area() {
        Direction f = getBlockState().getValue(BlockStateProperties.HORIZONTAL_FACING), side = f.getClockWise();
        BlockPos a = worldPosition.relative(f).relative(side, -SIZE / 2), b = worldPosition.relative(f, SIZE).relative(side, SIZE / 2);
        return new AABB(a.below(), b.above(2)).expandTowards(1, 1, 1);
    }

    public Component report() {
        if (level == null) return Component.empty();
        int n = grinder() ? level.getEntitiesOfClass(Monster.class, area(), PenBlockEntity::prey).size() : herd().size();
        return Component.translatable(grinder() ? "message.modtek.grinder" : "message.modtek.pen", n, energy.getEnergyStored());
    }

    /** Mostra o contorno da area. */
    public void outline(ServerLevel sl) {
        AABB b = area();
        for (double t = 0; t <= SIZE; t += .5) {
            double[][] p = {{b.minX + t, b.minZ}, {b.minX + t, b.maxZ}, {b.minX, b.minZ + t}, {b.maxX, b.minZ + t}};
            for (double[] q : p) sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, q[0], worldPosition.getY() + .2, q[1], 1, 0, 0, 0, 0);
        }
    }

    private static boolean prey(Monster m) { return m.isAlive() && !m.hasCustomName() && !(m instanceof WitherBoss) && !(m instanceof Warden); }

    private List<Animal> herd() {
        return level.getEntitiesOfClass(Animal.class, area(), a -> a.isAlive() && !a.hasCustomName()
                && (a instanceof Cow || a instanceof Sheep || a instanceof Pig || a instanceof Chicken || a instanceof Rabbit));
    }

    public void tick() {
        if (!(level instanceof ServerLevel sl) || level.getGameTime() % 20 != 0) return;
        collect();
        boolean now = energy.getEnergyStored() >= FE;
        if (now != powered) {
            powered = now;
            setChanged();
            sl.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
        if (!now) return;
        if (grinder()) grind(sl);
        else tend(sl);
    }

    private void grind(ServerLevel sl) {
        List<Monster> in = sl.getEntitiesOfClass(Monster.class, area(), PenBlockEntity::prey);
        if (in.isEmpty()) return;
        energy.consume(FE);
        for (Monster m : in) {
            m.hurt(sl.damageSources().generic(), 7);
            sl.sendParticles(ParticleTypes.CRIT, m.getX(), m.getY() + 1, m.getZ(), 8, .3, .5, .3, .1);
        }
        sl.playSound(null, worldPosition, SoundEvents.TRIDENT_HIT, SoundSource.BLOCKS, .5f, .7f);
        sl.playSound(null, worldPosition, SoundEvents.GRINDSTONE_USE, SoundSource.BLOCKS, .5f, .8f);
        puff(sl, ParticleTypes.SMOKE, 10, 1.1);
        puff(sl, ParticleTypes.ELECTRIC_SPARK, 8, .8);
    }

    /** Tosa, cruza ate {@link #HERD} por especie e abate o que passar disso. */
    private void tend(ServerLevel sl) {
        List<Animal> herd = herd();
        if (herd.isEmpty()) return;
        boolean worked = false;
        for (Animal a : herd)
            if (a instanceof Sheep sheep && sheep.readyForShearing()) {
                for (ItemStack wool : sheep.onSheared(null, new ItemStack(Items.SHEARS), sl, sheep.blockPosition(), 0)) store(wool);
                worked = true;
                break;
            }
        java.util.Map<Class<?>, List<Animal>> kinds = new java.util.HashMap<>();
        for (Animal a : herd) if (!a.isBaby()) kinds.computeIfAbsent(a.getClass(), k -> new ArrayList<>()).add(a);
        for (List<Animal> adults : kinds.values()) {
            if (adults.size() > HERD) {
                LivingEntity extra = adults.get(0);
                extra.hurt(sl.damageSources().generic(), 1000);
                worked = true;
                continue;
            }
            long all = herd.stream().filter(a -> a.getClass() == adults.get(0).getClass()).count();
            List<Animal> ready = adults.stream().filter(a -> a.getAge() == 0 && a.canFallInLove()).limit(2).toList();
            if (all >= HERD || ready.size() < 2 || !eat(ready.get(0), true)) continue;
            for (Animal a : ready) if (eat(a, false)) a.setInLove(null);
            worked = true;
        }
        if (worked) {
            energy.consume(FE);
            puff(sl, ParticleTypes.COMPOSTER, 10, 1.2);
            sl.playSound(null, worldPosition, SoundEvents.COMPOSTER_FILL, SoundSource.BLOCKS, .6f, 1f);
        }
    }

    /** Ha (ou tira) uma porcao da comida deste bicho nos baus. {@code two}: confere se ha para o casal. */
    private boolean eat(Animal a, boolean two) {
        int need = two ? 2 : 1;
        for (IItemHandler h : chests())
            for (int i = 0; i < h.getSlots(); i++) {
                ItemStack s = h.getStackInSlot(i);
                if (s.isEmpty() || !a.isFood(s)) continue;
                int got = h.extractItem(i, need, two).getCount();
                need -= got;
                if (need <= 0) return true;
            }
        return false;
    }

    private void collect() {
        for (ItemEntity e : level.getEntitiesOfClass(ItemEntity.class, area(), x -> x.isAlive() && x.getAge() > 10)) {
            ItemStack left = e.getItem().copy();
            show(left);
            for (IItemHandler h : chests()) left = ItemHandlerHelper.insertItemStacked(h, left, false);
            if (left.isEmpty()) e.discard();
            else e.setItem(left);
        }
    }

    private void store(ItemStack s) {
        show(s);
        for (IItemHandler h : chests()) s = ItemHandlerHelper.insertItemStacked(h, s, false);
        if (!s.isEmpty()) Block.popResource(level, worldPosition.above(), s);
    }

    private List<IItemHandler> chests() {
        List<IItemHandler> out = new ArrayList<>();
        for (Direction d : Direction.values()) {
            BlockPos p = worldPosition.relative(d);
            BlockEntity be = level.isLoaded(p) ? level.getBlockEntity(p) : null;
            if (be != null && !(be instanceof PenBlockEntity)) be.getCapability(ForgeCapabilities.ITEM_HANDLER, d.getOpposite()).ifPresent(out::add);
        }
        return out;
    }

    @Override
    protected void saveAdditional(CompoundTag t) {
        super.saveAdditional(t);
        t.putInt("Energy", energy.getEnergyStored());
        t.putBoolean("Powered", powered);
        t.put("Shown", shown.save(new CompoundTag()));
    }

    @Override
    public void load(CompoundTag t) {
        super.load(t);
        energy.setStored(t.getInt("Energy"));
        powered = t.getBoolean("Powered");
        shown = ItemStack.of(t.getCompound("Shown"));
    }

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
