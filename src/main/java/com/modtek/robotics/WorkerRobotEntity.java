package com.modtek.robotics;

import com.modtek.ai.AiTerminalBlockEntity;
import com.modtek.core.ModItems;
import com.modtek.core.ModNetwork;
import com.modtek.core.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.ForgeHooks;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemHandlerHelper;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Robo Trabalhador: um carregador pequeno que so pensa enquanto a IA do Terminal esta online. O jogador ensina com a mao:
 * clica no robo, no bau de onde ele tira e no lugar para onde leva. Se em vez do segundo lugar ele clicar no robo de novo,
 * o robo vira recolhedor (IA v2): tira o que as maquinas aprontaram e guarda naquele bau; com a v3 tambem repoe materia-prima.
 */
public class WorkerRobotEntity extends PathfinderMob {
    /** Distancia do Terminal em que ele escuta a IA, e a area da fabrica que o recolhedor cuida. */
    public static final int SIGNAL = 48, FACTORY = 24;
    /** Maquina nao enche alem disto de um item so, para sobrar lugar para o outro ingrediente. */
    static final int MACHINE_STOCK = 32, MACHINE_LOW = 8;
    private static final double REACH = 1.7;

    public enum Status { NO_MIND, PAUSED, LEARN, GOING, CARRYING, WAITING, FULL, LOST }

    private static final EntityDataAccessor<Integer> STATUS = SynchedEntityData.defineId(WorkerRobotEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> EYES = SynchedEntityData.defineId(WorkerRobotEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<ItemStack> CARRY = SynchedEntityData.defineId(WorkerRobotEntity.class, EntityDataSerializers.ITEM_STACK);

    @Nullable private UUID owner;
    @Nullable private BlockPos term, from, to;
    private boolean paused;

    /** Viagem em curso; null = escolher outra. */
    private record Trip(BlockPos from, BlockPos to, @Nullable Item only) {}

    @Nullable private Trip trip;
    private int version, wait, travel;
    private List<BlockPos> machines = List.of();

    public WorkerRobotEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        setPersistenceRequired();
        setMaxUpStep(1f);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 24).add(Attributes.MOVEMENT_SPEED, .28).add(Attributes.ARMOR, 6)
                .add(Attributes.KNOCKBACK_RESISTANCE, .5).add(Attributes.FOLLOW_RANGE, SIGNAL);
    }

    /** Quantos robos esta versao comanda, e quantos itens cada um leva por viagem. */
    public static int crew(int version) { return 2 * version; }

    public static int load(int version) { return 16 * Mth.clamp(version, 1, 4); }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(STATUS, 0);
        entityData.define(EYES, 0xFF35D6F0);
        entityData.define(CARRY, ItemStack.EMPTY);
    }

    public Status status() { return Status.values()[Mth.clamp(entityData.get(STATUS), 0, Status.values().length - 1)]; }
    public int eyes() { return entityData.get(EYES); }
    public ItemStack carried() { return entityData.get(CARRY); }
    public boolean asleep() { return status() == Status.NO_MIND || status() == Status.PAUSED; }
    public boolean ownedBy(Player p) { return p.getUUID().equals(owner); }
    @Nullable public BlockPos terminal() { return term; }
    public void setPaused(boolean p) {
        paused = p;
        trip = null;
        wait = 0;
        getNavigation().stop();
        status(p ? Status.PAUSED : Status.WAITING);                                          // ja aqui: "robos, venham" anda depois da pausa
    }

    private void status(Status s) { entityData.set(STATUS, s.ordinal()); }
    private void carry(ItemStack s) { entityData.set(CARRY, s); }

    public void bind(@Nullable UUID owner, @Nullable BlockPos term) {
        this.owner = owner;
        this.term = term;
    }

    /** from null = recolhedor: tudo da fabrica vai para {@code to}. */
    public void teach(@Nullable BlockPos from, @Nullable BlockPos to) {
        this.from = from;
        this.to = to;
        trip = null;
        wait = 0;
        paused = false;
    }

    public Component statusLine() {
        ItemStack c = carried();
        return Component.translatable("entity.modtek.worker_robot.status." + status().name().toLowerCase(java.util.Locale.ROOT), c.isEmpty() ? "" : c.getHoverName());
    }

    // ------------------------------------------------------------------ a IA
    @Nullable
    private AiTerminalBlockEntity mind() {
        return term != null && level().isLoaded(term) && term.distSqr(blockPosition()) <= SIGNAL * SIGNAL
                && level().getBlockEntity(term) instanceof AiTerminalBlockEntity t && t.isOnline() ? t : null;
    }

    /** Versao da IA que manda nele agora; 0 = sem sinal. */
    protected int orders(@Nullable AiTerminalBlockEntity t) { return t == null ? 0 : t.effectiveVersion().ordinal(); }

    /** Raio da fabrica em volta do Terminal. */
    protected int factory() { return FACTORY; }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (!(level() instanceof ServerLevel sl)) return;
        if (tickCount % 20 == 1) {
            AiTerminalBlockEntity t = mind();
            version = orders(t);
            if (t != null) entityData.set(EYES, t.personality().color);
        }
        if (version == 0 || paused) {
            if (!asleep()) getNavigation().stop();
            trip = null;
            status(version == 0 ? Status.NO_MIND : Status.PAUSED);
            return;
        }
        if (to == null) { status(Status.LEARN); return; }
        if (wait > 0) { wait--; return; }
        if (trip == null) {
            trip = carried().isEmpty() ? choose(sl) : new Trip(to, to, null);                 // sobrou carga: entrega onde foi mandado
            travel = 0;
            if (trip == null) { rest(Status.WAITING, 40); return; }
        }
        boolean loaded = !carried().isEmpty();
        BlockPos goal = loaded ? trip.to : trip.from;
        status(loaded ? Status.CARRYING : Status.GOING);
        if (near(goal)) {
            getNavigation().stop();
            getLookControl().setLookAt(goal.getX() + .5, goal.getY() + .5, goal.getZ() + .5);
            if (loaded) deliver(sl); else grab(sl);
            travel = 0;
        } else {
            if (travel % 20 == 0) getNavigation().moveTo(goal.getX() + .5, goal.getY(), goal.getZ() + .5, .9 + .15 * version);
            if (++travel > 100 && getNavigation().isDone() || travel > 1200) {
                trip = null;
                rest(Status.LOST, 100);
            }
        }
    }

    private void rest(Status s, int ticks) {
        getNavigation().stop();
        status(s);
        wait = ticks;
    }

    private boolean near(BlockPos p) {
        double dx = getX() - Mth.clamp(getX(), p.getX(), p.getX() + 1), dz = getZ() - Mth.clamp(getZ(), p.getZ(), p.getZ() + 1),
                dy = getY() + .6 - Mth.clamp(getY() + .6, p.getY(), p.getY() + 1);
        return dx * dx + dz * dz <= REACH * REACH && Math.abs(dy) <= 2;
    }

    private void grab(ServerLevel sl) {
        ItemStack got = take(sl, trip.from, trip.to, trip.only, load(version));
        if (got.isEmpty()) {
            trip = null;
            rest(Status.WAITING, from == null ? 10 : 40);
            return;
        }
        carry(got);
        swing(InteractionHand.MAIN_HAND);
        ModSounds.play(sl, blockPosition(), "mechanical_arm.grab", .3f, 1.5f);
        wait = 8;
    }

    private void deliver(ServerLevel sl) {
        ItemStack rest = give(sl, trip.to, carried());
        boolean moved = rest.getCount() < carried().getCount();
        if (moved) {
            carry(rest);
            ModSounds.play(sl, blockPosition(), "mechanical_arm.drop", .3f, 1.5f);
        }
        if (rest.isEmpty()) {
            trip = null;
            wait = 8;
        } else if (from == null && !trip.to.equals(to)) trip = null;                          // recolhedor: a maquina encheu, volta para o bau dele
        else rest(Status.FULL, 40);
    }

    // ------------------------------------------------------------------ o que fazer agora
    @Nullable
    private Trip choose(ServerLevel sl) {
        if (from != null) return take(sl, from, to, null, 1, true).isEmpty() ? null : new Trip(from, to, null);
        if (version < 2) return null;
        machines = scan(sl);
        List<BlockPos> busy = new ArrayList<>();
        for (WorkerRobotEntity w : sl.getEntitiesOfClass(WorkerRobotEntity.class, new AABB(term).inflate(SIGNAL), w -> w != this && w.trip != null)) {
            busy.add(w.trip.from);
            busy.add(w.trip.to);
        }
        for (BlockPos m : machines) if (!busy.contains(m) && !take(sl, m, to, null, 1, true).isEmpty()) return new Trip(m, to, null);
        if (version >= 3) for (BlockPos m : machines) {
            Item need = busy.contains(m) ? null : low(sl, m);
            if (need != null && !take(sl, to, m, need, 1, true).isEmpty()) return new Trip(to, m, need);
        }
        return null;
    }

    /** Maquinas da fabrica que ele atende, da mais perto para a mais longe. Obra, computador, bau e tubo ficam de fora. */
    private List<BlockPos> scan(ServerLevel sl) {
        List<BlockPos> out = new ArrayList<>();
        for (int x = (term.getX() - factory()) >> 4; x <= (term.getX() + factory()) >> 4; x++)
            for (int z = (term.getZ() - factory()) >> 4; z <= (term.getZ() + factory()) >> 4; z++) {
                var c = sl.getChunkSource().getChunkNow(x, z);
                if (c == null) continue;
                for (BlockEntity be : c.getBlockEntities().values())
                    if (serves(be) && !be.getBlockPos().equals(to) && be.getBlockPos().closerThan(term, factory())) out.add(be.getBlockPos());
            }
        out.sort(java.util.Comparator.comparingDouble(p -> p.distSqr(blockPosition())));
        return out;
    }

    private boolean serves(BlockEntity be) {
        if (be instanceof com.modtek.core.machine.UtilityMachine m)
            return (m.owner() == null || m.owner().equals(owner)) && (m instanceof com.modtek.automation.MechanicalDrillBlockEntity || m instanceof com.modtek.automation.MechanicalSawBlockEntity
                    || m instanceof com.modtek.automation.MechanicalHarvesterBlockEntity || m instanceof com.modtek.endgame.LaserQuarryBlockEntity || m instanceof com.modtek.endgame.MatterSynthesizerBlockEntity);
        return be instanceof com.modtek.machines.furnace.InductionFurnaceBlockEntity f ? f.isMaster()
                : be instanceof com.modtek.machines.shaping.ShapingMachineBlockEntity || be instanceof AbstractFurnaceBlockEntity;
    }

    /** Entrada quase vazia que o jogador ja comecou a usar: ele so repoe o que ja estava la, nunca inventa receita. */
    @Nullable
    private static Item low(ServerLevel sl, BlockPos m) {
        BlockEntity be = sl.getBlockEntity(m);
        if (be == null || be instanceof com.modtek.core.machine.UtilityMachine) return null;
        for (Direction d : be instanceof AbstractFurnaceBlockEntity ? new Direction[]{Direction.UP, Direction.NORTH} : new Direction[]{Direction.UP}) {
            IItemHandler h = be.getCapability(ForgeCapabilities.ITEM_HANDLER, d).orElse(null);
            if (h == null) continue;
            for (int i = 0; i < h.getSlots(); i++) {
                ItemStack s = h.getStackInSlot(i);
                if (!s.isEmpty() && s.isStackable() && s.getCount() < MACHINE_LOW) return s.getItem();
            }
        }
        return null;
    }

    // ------------------------------------------------------------------ pegar e entregar
    @Nullable
    public static IItemHandler storage(Level level, BlockPos pos, Direction side) {
        BlockEntity be = level.isLoaded(pos) ? level.getBlockEntity(pos) : null;
        if (be == null || be instanceof AiTerminalBlockEntity || be instanceof com.modtek.datacenter.DatacenterRackBlockEntity || be instanceof com.modtek.datacenter.PcCaseBlockEntity) return null;
        IItemHandler h = be.getCapability(ForgeCapabilities.ITEM_HANDLER, side).orElse(null);
        return h != null ? h : be.getCapability(ForgeCapabilities.ITEM_HANDLER, null).orElse(null);
    }

    /** Por onde este item entra; null = ali ele nao serve. Fornalha comum: combustivel vai para o fogo, o resto so se assar. */
    @Nullable
    private static IItemHandler entry(Level level, BlockPos pos, ItemStack s) {
        if (level.isLoaded(pos) && level.getBlockEntity(pos) instanceof AbstractFurnaceBlockEntity) {
            if (level.getRecipeManager().getRecipeFor(RecipeType.SMELTING, new SimpleContainer(s), level).isPresent()) return storage(level, pos, Direction.UP);
            return ForgeHooks.getBurnTime(s, RecipeType.SMELTING) > 0 ? storage(level, pos, Direction.NORTH) : null;
        }
        return storage(level, pos, Direction.UP);
    }

    /** Quantos deste item cabem no destino. */
    private static int room(Level level, BlockPos pos, ItemStack s) {
        IItemHandler h = entry(level, pos, s);
        if (h == null) return 0;
        int fits = s.getCount() - ItemHandlerHelper.insertItemStacked(h, s, true).getCount();
        if (h.getSlots() >= 5) return fits;                                                  // bau, barril, funil
        int has = 0;
        for (int i = 0; i < h.getSlots(); i++) if (ItemStack.isSameItemSameTags(h.getStackInSlot(i), s)) has += h.getStackInSlot(i).getCount();
        return Math.min(fits, Math.max(0, MACHINE_STOCK - has));
    }

    private static ItemStack take(Level level, BlockPos from, BlockPos to, @Nullable Item only, int max) { return take(level, from, to, only, max, false); }

    /** Tira ate {@code max} do primeiro item que cabe no destino. */
    private static ItemStack take(Level level, BlockPos from, BlockPos to, @Nullable Item only, int max, boolean simulate) {
        IItemHandler h = storage(level, from, Direction.DOWN);
        if (h == null) return ItemStack.EMPTY;
        ItemStack got = ItemStack.EMPTY;
        for (int i = 0; i < h.getSlots() && got.getCount() < max; i++) {
            ItemStack see = h.extractItem(i, max - got.getCount(), true);
            if (see.isEmpty() || only != null && !see.is(only) || !got.isEmpty() && !ItemStack.isSameItemSameTags(got, see)) continue;
            int n = Math.min(see.getCount(), Math.min(see.getMaxStackSize() - got.getCount(), room(level, to, see.copyWithCount(see.getCount() + got.getCount())) - got.getCount()));
            if (n <= 0) continue;
            ItemStack out = h.extractItem(i, n, simulate);
            if (out.isEmpty()) continue;
            if (got.isEmpty()) got = out.copy(); else got.grow(out.getCount());
        }
        return got;
    }

    private static ItemStack give(Level level, BlockPos to, ItemStack s) {
        IItemHandler h = entry(level, to, s);
        return h == null ? s : ItemHandlerHelper.insertItemStacked(h, s.copy(), false);
    }

    // ------------------------------------------------------------------ jogador
    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (!(player instanceof ServerPlayer sp)) return InteractionResult.SUCCESS;
        if (!ownedBy(sp)) {
            sp.displayClientMessage(Component.translatable("message.modtek.worker.not_yours").withStyle(ChatFormatting.RED), true);
            return InteractionResult.CONSUME;
        }
        if (sp.isShiftKeyDown() && sp.getItemInHand(hand).is(ModItems.ENGINEERING_WRENCH.get())) {
            WorkerRobots.forget(sp);
            pack();
            discard();
            return InteractionResult.CONSUME;
        }
        if (sp.isShiftKeyDown()) {
            setPaused(!paused);
            ModSounds.play(level(), blockPosition(), "gui.open", .5f, paused ? .8f : 1.4f);
            WorkerRobots.say(sp, paused ? "paused" : "resumed");
            return InteractionResult.CONSUME;
        }
        WorkerRobots.clicked(sp, this);
        return InteractionResult.CONSUME;
    }

    /** Mostra ao dono os dois pontos da rota, atraves das paredes. */
    void showRoute(ServerPlayer p) {
        List<BlockPos> l = new ArrayList<>();
        if (from != null) l.add(from);
        if (to != null) l.add(to);
        if (!l.isEmpty()) ModNetwork.sendTo(p, new ModNetwork.ResonanceScanPacket(l));
    }

    // ------------------------------------------------------------------ nada se perde
    private void pack() {
        ItemStack s = new ItemStack(ModItems.WORKER_ROBOT.get());
        CompoundTag t = new CompoundTag();
        writeRoute(t);
        if (!t.isEmpty()) s.getOrCreateTag().put("Route", t);
        if (hasCustomName()) s.setHoverName(getCustomName());
        spawnAtLocation(s);
        if (!carried().isEmpty()) spawnAtLocation(carried().copy());
        carry(ItemStack.EMPTY);
        if (level() instanceof ServerLevel sl) sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, getX(), getY() + .6, getZ(), 12, .3, .3, .3, .1);
        ModSounds.play(level(), blockPosition(), "mechanical_arm.grab", .6f, 1f);
    }

    @Override
    protected void dropAllDeathLoot(DamageSource src) { pack(); }

    @Override
    public boolean removeWhenFarAway(double d) { return false; }

    @Override
    protected int decreaseAirSupply(int air) { return air; }

    void writeRoute(CompoundTag t) {
        if (from != null) t.put("From", NbtUtils.writeBlockPos(from));
        if (to != null) t.put("To", NbtUtils.writeBlockPos(to));
    }

    void readRoute(CompoundTag t) {
        from = t.contains("From") ? NbtUtils.readBlockPos(t.getCompound("From")) : null;
        to = t.contains("To") ? NbtUtils.readBlockPos(t.getCompound("To")) : null;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag t) {
        super.addAdditionalSaveData(t);
        writeRoute(t);
        if (owner != null) t.putUUID("Owner", owner);
        if (term != null) t.put("Terminal", NbtUtils.writeBlockPos(term));
        t.putBoolean("Paused", paused);
        if (!carried().isEmpty()) t.put("Carry", carried().save(new CompoundTag()));
    }

    @Override
    public void readAdditionalSaveData(CompoundTag t) {
        super.readAdditionalSaveData(t);
        readRoute(t);
        owner = t.hasUUID("Owner") ? t.getUUID("Owner") : null;
        term = t.contains("Terminal") ? NbtUtils.readBlockPos(t.getCompound("Terminal")) : null;
        paused = t.getBoolean("Paused");
        carry(t.contains("Carry") ? ItemStack.of(t.getCompound("Carry")) : ItemStack.EMPTY);
    }
}
