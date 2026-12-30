package com.modtek.colony;

import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemHandlerHelper;
import org.jetbrains.annotations.Nullable;

/** Robo-formiga. A Carregadora leva itens; a Montadora trabalha nas bancadas. Quem manda e o Formigueiro. */
public class AntEntity extends PathfinderMob {
    /** Cor dos olhos: o que ela esta fazendo. */
    public static final int BUSY = 0, IDLE = 1, NO_POWER = 2;

    private static final EntityDataAccessor<Integer> STATE = SynchedEntityData.defineId(AntEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> SPEC = SynchedEntityData.defineId(AntEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<ItemStack> CARRY = SynchedEntityData.defineId(AntEntity.class, EntityDataSerializers.ITEM_STACK);

    @Nullable private BlockPos nest, goal;
    /** Carregadora: de onde tira e para onde leva. */
    @Nullable private BlockPos from, to;
    @Nullable private Item want;
    private int travel, rest;
    @Nullable private BlockPos stepped;

    public AntEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        setPersistenceRequired();
        setInvulnerable(true);
        setMaxUpStep(1f);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 10).add(Attributes.MOVEMENT_SPEED, .3).add(Attributes.FOLLOW_RANGE, 32);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(SPEC, AntSpec.basic(AntRole.CARRIER).code());
        entityData.define(STATE, IDLE);
        entityData.define(CARRY, ItemStack.EMPTY);
    }

    public AntSpec spec() { return AntSpec.of(entityData.get(SPEC)); }
    public AntRole role() { return spec().role(); }
    public int state() { return entityData.get(STATE); }
    public ItemStack carried() { return entityData.get(CARRY); }
    @Nullable public BlockPos nest() { return nest; }
    @Nullable public BlockPos goal() { return goal; }
    private void carry(ItemStack s) { entityData.set(CARRY, s); }

    public void join(BlockPos nest, AntSpec spec) {
        this.nest = nest.immutable();
        entityData.set(SPEC, spec.code());
        refreshDimensions();
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (SPEC.equals(key)) refreshDimensions();
    }

    @Override
    public net.minecraft.world.entity.EntityDimensions getDimensions(net.minecraft.world.entity.Pose pose) {
        return super.getDimensions(pose).scale(spec().size().scale);
    }

    /** Sai da colonia; o que carregava fica no chao. */
    public void leave() {
        if (!carried().isEmpty()) spawnAtLocation(carried());
        carry(ItemStack.EMPTY);
        discard();
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (!(level() instanceof ServerLevel sl) || nest == null || !sl.isLoaded(nest)) return;
        if (!(sl.getBlockEntity(nest) instanceof AntNestBlockEntity home)) {
            leave();
            return;
        }
        BlockPos here = blockPosition();
        if (!here.equals(stepped)) {                                                    // abre a trilha por onde passa
            stepped = here;
            home.tread(here);
        }
        getNavigation().setSpeedModifier(home.pace(here) * spec().speed());
        if (rest > 0) {
            rest--;
            return;
        }
        if (role() == AntRole.ASSEMBLER) assemble(sl, home);
        else haul(sl, home);
    }

    private boolean near(BlockPos p) { return distanceToSqr(p.getX() + .5, p.getY() + .2, p.getZ() + .5) <= 3.2; }

    /** Anda ate o bloco; se ficar presa por muito tempo, aparece ao lado dele. */
    private boolean walk(BlockPos p) {
        goal = p;
        if (near(p)) {
            getNavigation().stop();
            travel = 0;
            return true;
        }
        if (travel % 20 == 0) getNavigation().moveTo(p.getX() + .5, p.getY(), p.getZ() + .5, 1.0);
        if (++travel > 120) {
            teleportTo(p.getX() + .5, p.getY() + 1, p.getZ() + .5);
            travel = 0;
        }
        return false;
    }

    private boolean feed(AntNestBlockEntity home) {
        boolean ok = home.feed(spec().fe());
        entityData.set(STATE, ok ? BUSY : NO_POWER);
        return ok;
    }

    private void idle(int ticks) {
        entityData.set(STATE, IDLE);
        goal = null;
        from = to = null;
        rest = ticks;
    }

    // ------------------------------------------------------------------ montadora
    private void assemble(ServerLevel sl, AntNestBlockEntity home) {
        AntBenchBlockEntity bench = goal != null && sl.getBlockEntity(goal) instanceof AntBenchBlockEntity b && b.ready() ? b : null;
        if (bench == null) for (AntBenchBlockEntity b : home.benches()) {
            if (b.ready() && home.claim(b.getBlockPos(), getUUID())) {
                bench = b;
                break;
            }
        }
        if (bench == null) {
            entityData.set(STATE, IDLE);
            goal = null;
            if (!near(home.getBlockPos())) walk(home.getBlockPos());
            else rest = 10;
            return;
        }
        if (!feed(home)) return;
        if (walk(bench.getBlockPos())) {
            getLookControl().setLookAt(goal.getX() + .5, goal.getY() + 1, goal.getZ() + .5);
            home.made(bench.work(spec().craftPower()));
            if (tickCount % 5 == 0) sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, goal.getX() + .5, goal.getY() + 1, goal.getZ() + .5, 3, .15, .05, .15, .02);
        }
    }

    // ------------------------------------------------------------------ carregadora
    private void haul(ServerLevel sl, AntNestBlockEntity home) {
        if (from == null && carried().isEmpty() && !plan(sl, home)) {
            entityData.set(STATE, IDLE);
            if (!near(home.getBlockPos())) walk(home.getBlockPos());
            else rest = 10;
            return;
        }
        if (!feed(home)) return;
        if (carried().isEmpty()) {
            if (walk(from)) grab(sl, home);
        } else {
            if (to == null) to = storeFor(home, carried());
            if (to == null) rest = 40;
            else if (walk(to)) deliver(sl, home);
        }
    }

    /** A proxima viagem: primeiro abastece as bancadas, depois guarda o que ficou pronto. */
    private boolean plan(ServerLevel sl, AntNestBlockEntity home) {
        List<AntBenchBlockEntity> benches = home.benches();
        benches.sort(java.util.Comparator.comparingInt((AntBenchBlockEntity b) -> b.base().isEmpty() && b.shownPart().isEmpty() ? 1 : 0));
        for (AntBenchBlockEntity b : benches) {
            LineRecipes.Step r = b.step();
            if (r == null) continue;
            for (Item item : new Item[]{r.baseItem(), r.partItem()}) {
                if (b.wants(new ItemStack(item)) == 0 || Weights.fits(spec(), new ItemStack(item)) == 0) continue;       // pesado demais para ela
                BlockPos src = null;
                for (AntBenchBlockEntity o : benches) if (o != b && o.output().is(item)) src = o.getBlockPos();
                if (src == null) for (BlockPos p : home.stores()) if (holds(home.store(p), item)) {
                    src = p;
                    break;
                }
                if (src == null) continue;
                from = src;
                to = b.getBlockPos();
                want = item;
                return true;
            }
        }
        for (AntBenchBlockEntity b : benches) {
            if (b.output().isEmpty() || Weights.fits(spec(), b.output()) == 0) continue;
            BlockPos dst = storeFor(home, b.output());
            if (dst == null) continue;
            from = b.getBlockPos();
            to = dst;
            want = b.output().getItem();
            return true;
        }
        return false;
    }

    private static boolean holds(@Nullable IItemHandler h, Item item) {
        if (h != null) for (int i = 0; i < h.getSlots(); i++) if (h.getStackInSlot(i).is(item) && !h.extractItem(i, 1, true).isEmpty()) return true;
        return false;
    }

    /** O bau que ja tem este item; senao, o primeiro com espaco. */
    @Nullable
    private BlockPos storeFor(AntNestBlockEntity home, ItemStack s) {
        BlockPos any = null;
        for (BlockPos p : home.stores()) {
            IItemHandler h = home.store(p);
            if (h == null || ItemHandlerHelper.insertItemStacked(h, s.copy(), true).getCount() == s.getCount()) continue;
            if (holds(h, s.getItem())) return p;
            if (any == null) any = p;
        }
        return any;
    }

    private void grab(ServerLevel sl, AntNestBlockEntity home) {
        ItemStack got = ItemStack.EMPTY;
        if (sl.getBlockEntity(from) instanceof AntBenchBlockEntity b) {
            if (want != null && b.output().is(want)) got = b.takeOutput(Weights.fits(spec(), b.output()));
        } else {
            IItemHandler h = home.store(from);
            int can = want == null ? 0 : Weights.fits(spec(), new ItemStack(want));
            int max = to != null && sl.getBlockEntity(to) instanceof AntBenchBlockEntity b && want != null ? Math.min(can, b.wants(new ItemStack(want))) : can;
            if (h != null) for (int i = 0; i < h.getSlots() && got.isEmpty(); i++) if (h.getStackInSlot(i).is(want)) got = h.extractItem(i, max, false);
        }
        if (got.isEmpty()) idle(10);
        else carry(got);
    }

    private void deliver(ServerLevel sl, AntNestBlockEntity home) {
        ItemStack s = carried().copy();
        ItemStack left = s;
        if (sl.getBlockEntity(to) instanceof AntBenchBlockEntity b) left = b.give(s);
        else {
            IItemHandler h = home.store(to);
            if (h != null) left = ItemHandlerHelper.insertItemStacked(h, s, false);
        }
        carry(left.isEmpty() ? ItemStack.EMPTY : left.copy());
        idle(left.getCount() == s.getCount() ? 20 : 2);
    }

    @Override
    public boolean removeWhenFarAway(double d) { return false; }

    @Override
    public boolean isPushable() { return false; }

    @Override
    protected void doPush(net.minecraft.world.entity.Entity e) {}

    @Override
    protected void dropCustomDeathLoot(DamageSource source, int looting, boolean player) {
        super.dropCustomDeathLoot(source, looting, player);
        if (!carried().isEmpty()) Block.popResource(level(), blockPosition(), carried());
    }

    @Override
    public void addAdditionalSaveData(CompoundTag t) {
        super.addAdditionalSaveData(t);
        t.putInt("Spec", spec().code());
        if (nest != null) t.put("Nest", NbtUtils.writeBlockPos(nest));
        t.put("Carry", carried().save(new CompoundTag()));
    }

    @Override
    public void readAdditionalSaveData(CompoundTag t) {
        super.readAdditionalSaveData(t);
        entityData.set(SPEC, t.contains("Spec") ? t.getInt("Spec") : AntSpec.basic(AntRole.values()[Math.floorMod(t.getInt("Role"), AntRole.values().length)]).code());
        nest = t.contains("Nest") ? NbtUtils.readBlockPos(t.getCompound("Nest")) : null;
        carry(ItemStack.of(t.getCompound("Carry")));
    }
}
