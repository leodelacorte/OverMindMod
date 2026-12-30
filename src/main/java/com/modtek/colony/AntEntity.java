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
    public static final int BUSY = 0, IDLE = 1, NO_POWER = 2, ALERT = 3, CHARGING = 4;
    /** FE que o formigueiro passa por tick a cada formiga ligada nele. */
    public static final int PLUG = 100;
    /** Ate onde do Formigueiro um soldado persegue. */
    public static final int GUARD = 12;
    /** Quantas formigas no maximo seguram o mesmo item. */
    public static final int TEAM_MAX = 4;
    /** Ticks de filhote: nasce pequena e so trabalha depois de crescer. */
    public static final int GROW = 300;

    private static final EntityDataAccessor<Integer> STATE = SynchedEntityData.defineId(AntEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> GREET = SynchedEntityData.defineId(AntEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> AGE = SynchedEntityData.defineId(AntEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> TEAM = SynchedEntityData.defineId(AntEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> SPEC = SynchedEntityData.defineId(AntEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<ItemStack> CARRY = SynchedEntityData.defineId(AntEntity.class, EntityDataSerializers.ITEM_STACK);

    @Nullable private BlockPos nest, goal;
    /** Carregadora: de onde tira e para onde leva. */
    @Nullable private BlockPos from, to;
    @Nullable private Item want;
    private int travel, rest;
    @Nullable private BlockPos stepped;
    /** Carga em grupo: quem chefia guarda as ajudantes; a ajudante guarda quem chefia. Nao vai para o disco. */
    private final java.util.List<AntEntity> helpers = new java.util.ArrayList<>();
    @Nullable private AntEntity leader;
    private int place;
    /** Soldado: o monstro que ele caca e a espera entre golpes. */
    @Nullable private net.minecraft.world.entity.monster.Monster prey;
    private int bite;
    /** Bateria (nasce com um quarto), se esta na tomada, e o cumprimento em andamento com a irma. */
    private int battery = -1, greet, greetRest = 100;
    private boolean charging;
    @Nullable private AntEntity friend;
    /** Item caido que ela achou, o caminho que esta fazendo com a carga, e o ponto do ultimo teste de empacamento. */
    @Nullable private net.minecraft.world.entity.item.ItemEntity find;
    private final java.util.List<BlockPos> track = new java.util.ArrayList<>();
    private net.minecraft.world.phys.Vec3 last = net.minecraft.world.phys.Vec3.ZERO;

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
        entityData.define(TEAM, 1);
        entityData.define(AGE, 0);
        entityData.define(GREET, false);
        entityData.define(CARRY, ItemStack.EMPTY);
    }

    public AntSpec spec() { return AntSpec.of(entityData.get(SPEC)); }
    public AntRole role() { return spec().role(); }
    public int state() { return entityData.get(STATE); }
    /** Formigas carregando junto com esta (ela inclusa). */
    public int team() { return entityData.get(TEAM); }
    public boolean greeting() { return entityData.get(GREET); }

    /** Dois minutos de trabalho sem parar. */
    public int capacity() { return spec().fe() * 2400; }
    public int battery() { return battery < 0 ? capacity() / 4 : battery; }
    public void battery(int fe) { battery = Math.max(0, Math.min(capacity(), fe)); }
    /** Ticks que ainda faltam para crescer. */
    public int young() { return entityData.get(AGE); }
    public void young(int ticks) {
        entityData.set(AGE, Math.max(0, ticks));
        refreshDimensions();
    }
    /** Tamanho de agora: o filhote comeca com menos da metade. */
    public float size() { return spec().size().scale * (1f - .55f * young() / GROW); }

    private boolean free() { return isAlive() && young() == 0 && role() == AntRole.CARRIER && leader == null && helpers.isEmpty() && from == null && find == null && carried().isEmpty(); }

    /** O que o grupo aguenta junto, em kg. */
    private double lift() {
        double kg = spec().capacity();
        for (AntEntity a : helpers) kg += a.spec().capacity();
        return kg;
    }

    /** Quantas unidades o grupo leva. */
    private int can(ItemStack s) { return s.isEmpty() ? 0 : (int) Math.min(64, Math.floor(lift() / Weights.of(s) + 1e-6)); }

    /** Sozinha da conta, ou chama irmas paradas ate o grupo aguentar uma unidade. */
    private boolean gather(AntNestBlockEntity home, ItemStack s) {
        if (can(s) > 0) return true;
        double kg = lift();
        java.util.List<AntEntity> idle = home.nearby();
        idle.removeIf(a -> a == this || !a.free());
        idle.sort(java.util.Comparator.comparingDouble((AntEntity a) -> -a.spec().capacity()));
        java.util.List<AntEntity> join = new java.util.ArrayList<>();
        for (AntEntity a : idle) {
            if (kg >= Weights.of(s) || join.size() + 1 >= TEAM_MAX) break;
            join.add(a);
            kg += a.spec().capacity();
        }
        if (kg + 1e-6 < Weights.of(s)) return false;
        for (AntEntity a : join) {
            a.leader = this;
            a.place = helpers.size() + 1;
            a.goal = null;
            a.rest = 0;
            helpers.add(a);
        }
        entityData.set(TEAM, helpers.size() + 1);
        return true;
    }

    private void disband() {
        for (AntEntity a : helpers) a.leader = null;
        helpers.clear();
        entityData.set(TEAM, 1);
    }

    /** Todas ja encostaram na chefe? */
    private boolean together() { return helpers.stream().allMatch(a -> !a.isAlive() || a.distanceToSqr(this) <= 6); }

    /** Ajudante: fica no seu canto em volta da chefe. */
    private void follow(AntNestBlockEntity home) {
        if (!leader.isAlive() || !leader.helpers.contains(this)) {
            leader = null;
            return;
        }
        if (!feed(home)) return;
        double x = leader.getX() + (place == 1 ? .55 : place == 2 ? -.55 : 0), z = leader.getZ() + (place == 3 ? .55 : 0);
        if (distanceToSqr(x, leader.getY(), z) > .12) {
            if (tickCount % 4 == 0) getNavigation().moveTo(x, leader.getY(), z, 1.0);
            if (distanceToSqr(leader) > 36 && ++travel > 60) {
                teleportTo(x, leader.getY(), z);
                travel = 0;
            }
        } else {
            getNavigation().stop();
            getLookControl().setLookAt(leader.getX(), leader.getY() + .3, leader.getZ());
            travel = 0;
        }
    }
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
        if (SPEC.equals(key) || AGE.equals(key) && young() % 20 == 0) refreshDimensions();
    }

    @Override
    public net.minecraft.world.entity.EntityDimensions getDimensions(net.minecraft.world.entity.Pose pose) {
        return super.getDimensions(pose).scale(size());
    }

    /** Sai da colonia; o que carregava fica no chao. */
    public void leave() {
        if (!carried().isEmpty()) spawnAtLocation(carried());
        carry(ItemStack.EMPTY);
        disband();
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
            if (!carried().isEmpty() && track.size() < Scents.LENGTH) track.add(here);
        }
        double speed = spec().speed();
        for (AntEntity a : helpers) speed = Math.min(speed, a.spec().speed());           // o grupo anda no passo da mais lenta
        getNavigation().setSpeedModifier(home.pace(here) * (leader != null ? spec().speed() * 1.25 : speed));
        if (young() > 0) {                                                              // filhote: passeia perto do ninho
            entityData.set(AGE, young() - 1);
            entityData.set(STATE, IDLE);
            if (tickCount % 40 == 1) getNavigation().moveTo(nest.getX() + .5 + random.nextInt(5) - 2, nest.getY(), nest.getZ() + .5 + random.nextInt(5) - 2, .7);
            return;
        }
        updateSwingTime();
        if (meet()) return;
        if (recharge(sl, home)) return;
        if (rest > 0) {
            rest--;
            return;
        }
        if (leader != null) follow(home);
        else if (role() == AntRole.ASSEMBLER) assemble(sl, home);
        else if (role() == AntRole.SOLDIER) guard(sl, home);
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
        if (travel % 10 == 0) {
            BlockPos next = home() == null ? null : home().scents.step(blockPosition(), p);         // ha rastro? vai por ele
            BlockPos to = next == null ? p : next;
            getNavigation().moveTo(to.getX() + .5, to.getY(), to.getZ() + .5, 1.0);
        }
        if (tickCount % 20 == 0) {                                                      // andando, nao esta presa
            if (position().distanceToSqr(last) > 1) travel = 1;
            last = position();
        }
        if (queued(p)) getNavigation().setSpeedModifier(.45);                           // em fila: nao passa por cima da da frente
        if (++travel > 120) {
            teleportTo(p.getX() + .5, p.getY() + 1, p.getZ() + .5);
            travel = 0;
        }
        return false;
    }

    /** Trabalhar gasta a propria bateria. Com carga na mao ela termina a viagem mesmo na reserva. */
    private boolean feed(AntNestBlockEntity home) {
        boolean ok = battery() >= spec().fe() || !carried().isEmpty();
        if (ok) battery(battery() - spec().fe());
        entityData.set(STATE, ok ? BUSY : NO_POWER);
        return ok;
    }

    /** Bateria baixa: larga o que ia fazer (nunca o que ja esta na mao), volta ao ninho e fica na tomada ate encher. */
    private boolean recharge(ServerLevel sl, AntNestBlockEntity home) {
        if (!charging) {
            if (!carried().isEmpty()) return false;
            boolean low = battery() < (prey != null ? spec().fe() : capacity() / 5);
            if (!low) return false;
            charging = true;
            if (leader != null) {
                leader.helpers.remove(this);
                leader.entityData.set(TEAM, leader.helpers.size() + 1);
                leader = null;
            }
            disband();
            goal = null;
            from = to = null;
            find = null;
            prey = null;
        }
        if (!walk(nest)) {
            entityData.set(STATE, CHARGING);
            return true;
        }
        int fe = Math.min(PLUG, capacity() - battery());
        if (home.feed(fe)) {
            battery(battery() + fe);
            entityData.set(STATE, CHARGING);
            if (tickCount % 8 == 0) sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, getX(), getY() + .4, getZ(), 2, .15, .1, .15, .01);
        } else entityData.set(STATE, NO_POWER);
        if (battery() >= capacity()) charging = false;
        return true;
    }

    /** Duas irmas que se cruzam param e tocam as antenas. */
    private boolean meet() {
        if (greet > 0) {
            if (--greet == 0 || friend == null || !friend.isAlive()) {
                greet = 0;
                entityData.set(GREET, false);
                return false;
            }
            getNavigation().stop();
            getLookControl().setLookAt(friend.getX(), friend.getY() + .3, friend.getZ());
            setYRot(net.minecraft.util.Mth.approachDegrees(getYRot(), (float) (net.minecraft.util.Mth.atan2(friend.getZ() - getZ(), friend.getX() - getX()) * 57.2958) - 90, 20));
            yBodyRot = getYRot();
            return true;
        }
        if (greetRest > 0) {
            greetRest--;
            return false;
        }
        if (tickCount % 5 != 0 || !sociable()) return false;
        var near = level().getEntitiesOfClass(AntEntity.class, getBoundingBox().inflate(.6, .2, .6), a -> a != this && a.greetRest == 0 && a.sociable());
        if (near.isEmpty()) return false;
        greet(near.get(0));
        near.get(0).greet(this);
        return true;
    }

    private boolean sociable() {
        return greet == 0 && young() == 0 && prey == null && leader == null && helpers.isEmpty() && !charging
                && (!getNavigation().isDone() || state() == IDLE);
    }

    private void greet(AntEntity other) {
        friend = other;
        greet = 24;
        greetRest = 600;
        entityData.set(GREET, true);
        getNavigation().stop();
    }

    @Nullable
    private AntNestBlockEntity home() { return nest != null && level().getBlockEntity(nest) instanceof AntNestBlockEntity n ? n : null; }

    /** Ha uma irma logo a frente, indo para o mesmo lugar? */
    private boolean queued(BlockPos p) {
        double mine = distanceToSqr(p.getX() + .5, p.getY(), p.getZ() + .5);
        return !level().getEntitiesOfClass(AntEntity.class, getBoundingBox().inflate(.45),
                a -> a != this && a.leader == null && a.helpers.isEmpty() && p.equals(a.goal) && a.distanceToSqr(p.getX() + .5, p.getY(), p.getZ() + .5) < mine - .1).isEmpty();
    }

    /** Sem servico: procura o que caiu no chao por perto, comecando por onde ja ha rastro. */
    private boolean forage(ServerLevel sl, AntNestBlockEntity home) {
        if (home.stores().isEmpty() || tickCount % 10 != 0 && find == null) return false;
        var busy = home.nearby().stream().filter(a -> a != this).map(a -> a.find).filter(java.util.Objects::nonNull).toList();
        var all = sl.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                new net.minecraft.world.phys.AABB(nest).inflate(AntNestBlockEntity.RANGE, 2, AntNestBlockEntity.RANGE),
                e -> e.isAlive() && e.getAge() > 100 && !e.hasPickUpDelay() && !busy.contains(e) && can(e.getItem()) > 0 && storeFor(home, e.getItem()) != null);
        find = all.stream().min(java.util.Comparator.comparingDouble((net.minecraft.world.entity.item.ItemEntity e) ->
                distanceToSqr(e) - (home.scents.marks(e.blockPosition()) ? 1000 : 0))).orElse(null);
        return find != null;
    }

    private void pickUp(AntNestBlockEntity home) {
        if (!find.isAlive()) {
            find = null;
            return;
        }
        if (!walk(find.blockPosition())) return;
        ItemStack on = find.getItem().copy();
        ItemStack got = on.split(can(on));
        if (on.isEmpty()) find.discard();
        else find.setItem(on);
        track.clear();
        track.add(find.blockPosition());
        find = null;
        carry(got);
        to = storeFor(home, got);
    }

    /** Dano de uma mordida: pesada e de material forte bate mais. */
    public float damage() { return (float) (2 + spec().weight() * .6 * spec().material().strength / 5); }

    /** Monstro com nome, guardado, ou que so briga se provocado fica em paz. */
    private boolean hostile(net.minecraft.world.entity.monster.Monster m) {
        return m.isAlive() && !m.hasCustomName() && !(m instanceof net.minecraft.world.entity.NeutralMob)
                && m.blockPosition().closerThan(nest, GUARD);
    }

    /** Soldado: cacar quem chega perto; sem ninguem, rondar o ninho. */
    private void guard(ServerLevel sl, AntNestBlockEntity home) {
        if (bite > 0) bite--;
        if ((prey == null || !hostile(prey)) && tickCount % 10 == 0)
            prey = sl.getEntitiesOfClass(net.minecraft.world.entity.monster.Monster.class, new net.minecraft.world.phys.AABB(nest).inflate(GUARD, 4, GUARD), this::hostile)
                    .stream().min(java.util.Comparator.comparingDouble(this::distanceToSqr)).orElse(null);
        if (prey != null && hostile(prey)) {
            if (!home.feed(spec().fe())) {
                entityData.set(STATE, NO_POWER);
                return;
            }
            entityData.set(STATE, ALERT);
            getNavigation().setSpeedModifier(spec().speed() * 1.4);
            getLookControl().setLookAt(prey);
            if (tickCount % 5 == 0) getNavigation().moveTo(prey, spec().speed() * 1.4);
            double reach = prey.getBbWidth() / 2 + getBbWidth() / 2 + .7;
            if (bite == 0 && distanceToSqr(prey) <= reach * reach) {
                // sem autor: o monstro nao revida numa formiga que nao morre, e o creeper nao incha perto da base
                prey.hurt(sl.damageSources().generic(), damage());
                swing(net.minecraft.world.InteractionHand.MAIN_HAND);
                playSound(net.minecraft.sounds.SoundEvents.SPIDER_HURT, .4f, 1.7f);
                sl.sendParticles(net.minecraft.core.particles.ParticleTypes.CRIT, prey.getX(), prey.getY() + prey.getBbHeight() / 2, prey.getZ(), 6, .2, .2, .2, .1);
                bite = 15;
            }
            return;
        }
        prey = null;
        entityData.set(STATE, IDLE);
        if (tickCount % 60 == 1) {                                                      // ronda em volta do ninho
            double a = random.nextDouble() * Math.PI * 2;
            getNavigation().moveTo(nest.getX() + .5 + Math.cos(a) * 4, nest.getY(), nest.getZ() + .5 + Math.sin(a) * 4, .8);
        }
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
        helpers.removeIf(a -> !a.isAlive());
        if (from == null && carried().isEmpty() && !helpers.isEmpty()) disband();
        if (find != null && carried().isEmpty()) {
            if (feed(home)) pickUp(home);
            return;
        }
        if (from == null && carried().isEmpty() && !plan(sl, home) && !forage(sl, home)) {
            entityData.set(STATE, IDLE);
            if (!near(home.getBlockPos())) walk(home.getBlockPos());
            else rest = 10;
            return;
        }
        if (find != null) return;                                                       // achou algo no chao: vai no proximo tick
        if (!feed(home)) return;
        if (carried().isEmpty()) {
            if (walk(from) && together()) grab(sl, home);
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
                if (b.wants(new ItemStack(item)) == 0) continue;
                BlockPos src = null;
                for (AntBenchBlockEntity o : benches) if (o != b && o.output().is(item)) src = o.getBlockPos();
                if (src == null) for (BlockPos p : home.stores()) if (holds(home.store(p), item)) {
                    src = p;
                    break;
                }
                if (src == null || !gather(home, new ItemStack(item))) continue;           // pesado demais ate em grupo
                from = src;
                to = b.getBlockPos();
                want = item;
                return true;
            }
        }
        for (AntBenchBlockEntity b : benches) {
            if (b.output().isEmpty()) continue;
            BlockPos dst = storeFor(home, b.output());
            if (dst == null || !gather(home, b.output())) continue;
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
            if (want != null && b.output().is(want)) got = b.takeOutput(can(b.output()));
        } else {
            IItemHandler h = home.store(from);
            int can = want == null ? 0 : can(new ItemStack(want));
            int max = to != null && sl.getBlockEntity(to) instanceof AntBenchBlockEntity b && want != null ? Math.min(can, b.wants(new ItemStack(want))) : can;
            if (h != null) for (int i = 0; i < h.getSlots() && got.isEmpty(); i++) if (h.getStackInSlot(i).is(want)) got = h.extractItem(i, max, false);
        }
        track.clear();
        if (!got.isEmpty()) track.add(from);
        if (got.isEmpty()) {
            idle(10);
            disband();
        }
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
        if (left.getCount() < s.getCount()) {                                           // chegou: o caminho vira rastro
            track.add(to);
            home.scents.lay(track);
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
        t.putInt("Grow", young());
        t.putInt("Battery", battery());
        if (nest != null) t.put("Nest", NbtUtils.writeBlockPos(nest));
        t.put("Carry", carried().save(new CompoundTag()));
    }

    @Override
    public void readAdditionalSaveData(CompoundTag t) {
        super.readAdditionalSaveData(t);
        entityData.set(SPEC, t.contains("Spec") ? t.getInt("Spec") : AntSpec.basic(AntRole.values()[Math.floorMod(t.getInt("Role"), AntRole.values().length)]).code());
        nest = t.contains("Nest") ? NbtUtils.readBlockPos(t.getCompound("Nest")) : null;
        carry(ItemStack.of(t.getCompound("Carry")));
        entityData.set(AGE, t.getInt("Grow"));
        battery = t.contains("Battery") ? t.getInt("Battery") : -1;
    }
}
