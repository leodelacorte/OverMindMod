package com.modtek.simulation;

import com.modtek.ai.AiTerminalBlockEntity;
import com.modtek.automation.MechanicalArmBlockEntity;
import com.modtek.core.AdvancementHelper;
import com.modtek.core.ModParticles;
import com.modtek.core.ModSounds;
import com.modtek.datacenter.DataNetwork;
import com.modtek.robotics.DroneDockBlockEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemHandlerHelper;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Construcao automatica (Fase 6): a IA ergue no mundo a simulacao que o Projetor Holografico esta mostrando.
 * Trabalham todas as Estacoes de Drone livres da rede e os Bracos Mecanicos ociosos encostados nela (alcance 6).
 * O hardware manda: IA v3+ online, RAM por trabalhador, CPU acelera os drones. Cada bloco custa o item e FE (ModConfig).
 * Ordem: solidos de baixo para cima, depois detalhes, fluidos por ultimo. Nunca quebra o que ja existe no terreno.
 */
public final class AutoBuilder {
    public enum Status { OFF, BUILDING, PAUSED, DONE, NO_NETWORK, NO_AI, NO_WORKERS, NO_RAM, NO_ENERGY, MISSING, BLOCKED, WAITING }

    public static final int MIN_AI = 3;

    /** Uma peca da obra: posicoes (principal primeiro) e estados ja girados. */
    private record Task(List<BlockPos> pos, List<BlockState> states, ItemStack cost, int pass) {}

    private final HoloProjectorBlockEntity be;
    private Status status = Status.OFF;
    /** Detalhe do status: id de traducao do item que falta, ou "x y z" do bloco no caminho. */
    private String hint = "";
    private boolean free;
    private int placed, total;
    @Nullable private UUID owner;
    private BitSet done = new BitSet();

    // montado na hora (nao salva)
    @Nullable private Simulation planOf;
    private List<Task> plan = List.of();
    private List<DroneDockBlockEntity> docks = List.of();
    private List<MechanicalArmBlockEntity> arms = List.of();
    private Status gate = Status.WAITING;
    private int dockInterval = 4;
    private long nextRefresh, lastSync;

    AutoBuilder(HoloProjectorBlockEntity be) {
        this.be = be;
    }

    public Status status() { return status; }
    public String hint() { return hint; }
    public int placed() { return placed; }
    public int total() { return total; }

    /** Tem obra aberta (construindo, esperando algo ou pausada). */
    public boolean active() { return status != Status.OFF && status != Status.DONE; }

    public void start(ServerPlayer player) {
        start(player.getUUID(), player.getAbilities().instabuild);
    }

    /** {@code creative}: sem custo de item/FE e sem exigir IA/RAM (so a rede e um construtor). */
    public void start(UUID who, boolean creative) {
        if (SimulationManager.byId(be.simId()).isEmpty()) return;
        owner = who;
        free = creative;
        done = new BitSet();
        planOf = null;
        nextRefresh = 0;
        placed = 0;
        set(Status.BUILDING, "");
    }

    public void pause() {
        if (active()) {
            release();
            set(Status.PAUSED, "");
        }
    }

    public void resume() {
        if (status == Status.PAUSED) {
            nextRefresh = 0;
            set(Status.BUILDING, "");
        }
    }

    public void cancel() {
        release();
        done = new BitSet();
        planOf = null;
        placed = total = 0;
        set(Status.OFF, "");
    }

    private void release() {
        docks.forEach(DroneDockBlockEntity::endAssist);
        docks = List.of();
        arms = List.of();
    }

    private void set(Status s, String h) {
        if (s == status && h.equals(hint)) return;
        status = s;
        hint = h;
        be.sync();
    }

    // ------------------------------------------------------------------ laco da obra
    void tick(ServerLevel level) {
        if (!active() || status == Status.PAUSED) return;
        long now = level.getGameTime();
        Simulation sim = SimulationManager.byId(be.simId()).orElse(null);
        if (sim == null) {
            cancel();
            return;
        }
        if (sim != planOf) {
            boolean changed = planOf != null;             // /reload trocou a simulacao: os indices mudam
            plan = plan(sim);
            planOf = sim;
            total = plan.size();
            if (changed) done = new BitSet();
        }
        if (now >= nextRefresh) {
            nextRefresh = now + 20;
            refresh(level);
        }
        if (gate != Status.BUILDING) {
            set(gate, "");
            return;
        }
        List<DroneDockBlockEntity> freeDocks = new ArrayList<>();
        if (now % dockInterval == 0) for (DroneDockBlockEntity d : docks) if (!d.isRemoved() && !d.hasJob()) freeDocks.add(d);
        List<MechanicalArmBlockEntity> freeArms = new ArrayList<>();
        for (MechanicalArmBlockEntity a : arms) if (!a.isRemoved() && a.readyToBuild(now)) freeArms.add(a);
        if (freeDocks.isEmpty() && (freeArms.isEmpty() || now % 4 != 0)) return;
        boolean powered = true;
        if (!free) {
            freeDocks.removeIf(d -> !d.hasBuildEnergy());
            freeArms.removeIf(a -> !a.hasBuildEnergy());
            powered = !freeDocks.isEmpty() || !freeArms.isEmpty();
        }
        work(level, now, freeDocks, freeArms, powered);
    }

    private void work(ServerLevel level, long now, List<DroneDockBlockEntity> freeDocks, List<MechanicalArmBlockEntity> freeArms, boolean powered) {
        List<IItemHandler> stock = free ? List.of() : stock(level);
        Set<Item> missing = new HashSet<>();
        String missingName = "", blocked = "", waiting = "";
        boolean holdFluids = false, outOfReach = false;
        int built = 0;
        for (int i = done.nextClearBit(0); i < plan.size(); i = done.nextClearBit(i + 1)) {
            if (powered && freeDocks.isEmpty() && freeArms.isEmpty()) break;
            Task t = plan.get(i);
            if (t.pass == 2 && holdFluids) break;                      // agua/lava so depois que as paredes existem
            if (!loaded(level, t)) {
                holdFluids = true;
                continue;
            }
            if (matches(level, t)) {
                done.set(i);
                continue;
            }
            BlockPos p = t.pos.get(0);
            BlockState want = t.states.get(0);
            BlockPos obstacle = obstacle(level, t);
            if (obstacle != null) {
                if (blocked.isEmpty()) blocked = spot(obstacle);
                holdFluids = true;
                continue;
            }
            if (!want.canSurvive(level, p)) {                          // ex.: cana antes da agua; tenta de novo depois
                if (waiting.isEmpty()) waiting = spot(p);
                continue;
            }
            if (want.getBlock() instanceof FallingBlock && FallingBlock.isFree(level.getBlockState(p.below()))
                    || !level.isUnobstructed(want, p, CollisionContext.empty())) {
                if (waiting.isEmpty()) waiting = spot(p);
                holdFluids = true;
                continue;
            }
            if (!powered) break;
            Item item = t.cost.getItem();
            if (!free && (missing.contains(item) || count(stock, item) < t.cost.getCount())) {
                if (missing.isEmpty()) missingName = t.cost.getDescriptionId();
                missing.add(item);
                holdFluids = true;
                continue;
            }
            // braco so alcanca 6 blocos: tem preferencia no que esta perto dele; o resto fica para os drones
            MechanicalArmBlockEntity arm = null;
            for (MechanicalArmBlockEntity a : freeArms) {
                if (p.distSqr(a.getBlockPos()) <= a.range() * a.range()) {
                    arm = a;
                    break;
                }
            }
            if (arm == null && freeDocks.isEmpty()) {
                outOfReach = true;
                holdFluids = true;
                continue;
            }
            if (!com.modtek.core.machine.Protection.canPlace(level, p, owner)) {
                if (blocked.isEmpty()) blocked = spot(p);
                holdFluids = true;
                continue;
            }
            if (!free) take(level, stock, t.cost);
            if (arm != null) {
                arm.buildAt(p, t.cost, now, free);
                freeArms.remove(arm);
            } else {
                freeDocks.remove(0).assist(p, t.cost, free);
            }
            place(level, t);
            done.set(i);
            built++;
        }
        placed = done.cardinality();
        if (placed >= plan.size()) {
            finish(level);
            return;
        }
        if (built > 0) {
            be.setChanged();
            if (status != Status.BUILDING) set(Status.BUILDING, "");
            else if (now - lastSync >= 10) {
                lastSync = now;
                be.sync();
            }
        } else if (!powered) {
            set(Status.NO_ENERGY, "");
        } else if (!missing.isEmpty()) {
            set(Status.MISSING, missingName);
        } else if (!blocked.isEmpty()) {
            set(Status.BLOCKED, blocked);
        } else if (outOfReach && docks.isEmpty()) {
            set(Status.NO_WORKERS, "");
        } else if (!outOfReach) {
            set(Status.WAITING, waiting);
        }
    }

    private static String spot(BlockPos p) {
        return p.getX() + " " + p.getY() + " " + p.getZ();
    }

    /** A cada 1 s: confere rede/IA/RAM e lista os trabalhadores. */
    private void refresh(ServerLevel level) {
        DataNetwork.Cluster c = DataNetwork.adjacent(level, be.getBlockPos());
        if (c == null) {
            release();
            gate = Status.NO_NETWORK;
            return;
        }
        int ai = 0;
        for (AiTerminalBlockEntity t : c.terminals()) if (t.isOnline()) ai = Math.max(ai, t.effectiveVersion().ordinal());
        if (!free && ai < MIN_AI) {
            release();
            gate = Status.NO_AI;
            return;
        }
        int slots = free ? Integer.MAX_VALUE : (int) Math.min(64, c.ramGb() / com.modtek.core.ModConfig.BUILD_RAM.get());
        dockInterval = free || c.cpuScore() >= 80 ? 2 : c.cpuScore() >= 40 ? 3 : 4;
        List<DroneDockBlockEntity> newDocks = new ArrayList<>();
        int found = 0;
        for (DroneDockBlockEntity d : c.docks()) {
            if (d.hasJob()) continue;
            found++;
            if (newDocks.size() < slots && d.reserve(be.getBlockPos(), level.getGameTime())) newDocks.add(d);
        }
        Set<MechanicalArmBlockEntity> near = new LinkedHashSet<>();
        for (BlockPos n : DataNetwork.nodes(level, nodeBeside(level))) {
            for (Direction dir : Direction.values()) {
                BlockPos q = n.relative(dir);
                if (level.isLoaded(q) && level.getBlockEntity(q) instanceof MechanicalArmBlockEntity a && a.idle()) near.add(a);
            }
        }
        found += near.size();
        List<MechanicalArmBlockEntity> newArms = new ArrayList<>();
        for (MechanicalArmBlockEntity a : near) if (newDocks.size() + newArms.size() < slots) newArms.add(a);
        for (DroneDockBlockEntity d : docks) if (!newDocks.contains(d)) d.endAssist();
        docks = newDocks;
        arms = newArms;
        gate = !docks.isEmpty() || !arms.isEmpty() ? Status.BUILDING : found > 0 && slots == 0 ? Status.NO_RAM : Status.NO_WORKERS;
    }

    private BlockPos nodeBeside(ServerLevel level) {
        for (Direction d : Direction.values()) {
            BlockPos n = be.getBlockPos().relative(d);
            if (level.isLoaded(n) && DataNetwork.isNode(level, n)) return n;
        }
        return be.getBlockPos();
    }

    // ------------------------------------------------------------------ plano
    private List<Task> plan(Simulation sim) {
        Rotation rot = Rotation.values()[be.rotation()];               // 0..3 = 0/90/180/270 horario, igual a worldOf
        Map<BlockPos, BlockState> at = new HashMap<>();
        for (Simulation.Block b : sim.blocks()) at.put(b.pos(), sim.state(b));
        List<Task> out = new ArrayList<>();
        for (Simulation.Block b : sim.blocks()) {
            BlockState s = sim.state(b);
            List<BlockPos> partners = BuildParts.partners(s);
            ItemStack cost = BuildParts.cost(s);
            if (partners == null || cost.isEmpty()) continue;          // parte secundaria, ou nao existe como item
            List<BlockPos> pos = new ArrayList<>(List.of(be.worldOf(b.pos())));
            List<BlockState> states = new ArrayList<>(List.of(BuildParts.rotate(s, rot)));
            for (BlockPos off : partners) {
                BlockPos q = b.pos().offset(off);
                BlockState o = at.get(q);
                if (o == null || !o.is(s.getBlock())) break;
                pos.add(be.worldOf(q));
                states.add(BuildParts.rotate(o, rot));
            }
            if (pos.size() != partners.size() + 1) continue;           // peca incompleta no arquivo
            out.add(new Task(pos, states, cost, pass(s)));
        }
        out.sort(Comparator.comparingInt(Task::pass));                 // estavel: mantem de baixo para cima
        return out;
    }

    @SuppressWarnings("deprecation")
    private static int pass(BlockState s) {
        return s.getBlock() instanceof LiquidBlock ? 2 : s.isSolid() ? 0 : 1;
    }

    private static boolean loaded(ServerLevel level, Task t) {
        for (BlockPos p : t.pos) if (!level.isLoaded(p) || level.isOutsideBuildHeight(p)) return false;
        return true;
    }

    private static boolean same(BlockState cur, BlockState want) {
        return cur.is(want.getBlock()) && (!(want.getBlock() instanceof LiquidBlock) || cur.getFluidState().isSource());
    }

    private static boolean matches(ServerLevel level, Task t) {
        for (int i = 0; i < t.pos.size(); i++) if (!same(level.getBlockState(t.pos.get(i)), t.states.get(i))) return false;
        return true;
    }

    /** Primeiro bloco do terreno/jogador que esta no lugar da peca (a obra nunca destroi: avisa e espera). */
    @Nullable
    private static BlockPos obstacle(ServerLevel level, Task t) {
        for (BlockPos p : t.pos) if (!level.getBlockState(p).canBeReplaced()) return p;
        return null;
    }

    private void place(ServerLevel level, Task t) {
        if (t.pos.size() == 1) {
            BlockPos p = t.pos.get(0);
            BlockState s = Block.updateFromNeighbourShapes(t.states.get(0), level, p);   // liga vidros, cercas, redstone
            level.setBlock(p, s.isAir() ? t.states.get(0) : s, Block.UPDATE_ALL);
        } else {                                                       // todas as partes antes de avisar os vizinhos
            for (int i = 0; i < t.pos.size(); i++) level.setBlock(t.pos.get(i), t.states.get(i), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            for (int i = 0; i < t.pos.size(); i++) level.blockUpdated(t.pos.get(i), t.states.get(i).getBlock());
        }
        BlockPos p = t.pos.get(0);
        double x = p.getX() + 0.5, y = p.getY() + 0.5, z = p.getZ() + 0.5;
        level.sendParticles(ModParticles.HOLO_HEX.get(), x, y, z, 1, 0, 0, 0, 0);
        level.sendParticles(ModParticles.HOLO_SHARD.get(), x, y, z, 5, 0.45, 0.45, 0.45, 0.03);
        ModSounds.play(level, p, "build.place", 0.12f, 0.9f + level.random.nextFloat() * 0.3f);
        level.playSound(null, p, t.states.get(0).getSoundType(level, p, null).getPlaceSound(), SoundSource.BLOCKS, 0.35f, 1.15f);
    }

    private void finish(ServerLevel level) {
        Simulation sim = planOf;
        release();
        set(Status.DONE, "");
        if (sim == null) return;
        BlockPos a = be.worldOf(BlockPos.ZERO), b = be.worldOf(new BlockPos(sim.size().getX() - 1, sim.size().getY() - 1, sim.size().getZ() - 1));
        double x0 = Math.min(a.getX(), b.getX()), x1 = Math.max(a.getX(), b.getX()) + 1, z0 = Math.min(a.getZ(), b.getZ()), z1 = Math.max(a.getZ(), b.getZ()) + 1;
        int steps = 10;
        for (int i = 0; i <= steps; i++) {                             // moldura de hexagonos no pe e no topo da obra
            double x = x0 + (x1 - x0) * i / steps, z = z0 + (z1 - z0) * i / steps;
            for (double y : new double[]{a.getY() + 0.5, b.getY() + 1.0}) {
                level.sendParticles(ModParticles.HOLO_HEX.get(), x, y, z0, 1, 0, 0, 0, 0);
                level.sendParticles(ModParticles.HOLO_HEX.get(), x, y, z1, 1, 0, 0, 0, 0);
                level.sendParticles(ModParticles.HOLO_HEX.get(), x0, y, z, 1, 0, 0, 0, 0);
                level.sendParticles(ModParticles.HOLO_HEX.get(), x1, y, z, 1, 0, 0, 0, 0);
            }
        }
        SoundEvent s = ModSounds.get("photonic.weave");
        if (s != null) level.playSound(null, be.getBlockPos(), s, SoundSource.BLOCKS, 1f, 1.2f);
        ServerPlayer p = owner == null ? null : level.getServer().getPlayerList().getPlayer(owner);
        if (p != null) {
            p.sendSystemMessage(Component.translatable("message.modtek.build.done", sim.name(), total).withStyle(ChatFormatting.GREEN));
            AdvancementHelper.award(p, "construcao_autonoma");
        }
    }

    // ------------------------------------------------------------------ materiais
    /** Estoque da obra: estacoes de drone (e baus encostados nelas) + inventarios encostados no projetor. */
    private List<IItemHandler> stock(ServerLevel level) {
        Set<BlockPos> seen = new HashSet<>();
        List<IItemHandler> out = new ArrayList<>();
        for (DroneDockBlockEntity d : docks) {
            if (d.isRemoved()) continue;
            if (seen.add(d.getBlockPos())) d.getCapability(ForgeCapabilities.ITEM_HANDLER, null).ifPresent(out::add);
            around(level, d.getBlockPos(), seen, out);
        }
        around(level, be.getBlockPos(), seen, out);
        return out;
    }

    private static void around(ServerLevel level, BlockPos center, Set<BlockPos> seen, List<IItemHandler> out) {
        for (Direction dir : Direction.values()) {
            BlockPos p = center.relative(dir);
            if (!level.isLoaded(p) || !seen.add(p)) continue;
            BlockEntity e = level.getBlockEntity(p);
            if (e != null) e.getCapability(ForgeCapabilities.ITEM_HANDLER, dir.getOpposite()).ifPresent(out::add);
        }
    }

    /** Item com NBT (renomeado, shulker cheia...) nao conta como material. */
    private static boolean usable(ItemStack s, Item item) {
        return s.is(item) && !s.hasTag();
    }

    private static int count(List<IItemHandler> stock, Item item) {
        int n = 0;
        for (IItemHandler h : stock) {
            for (int i = 0; i < h.getSlots(); i++) {
                if (usable(h.getStackInSlot(i), item)) n += h.extractItem(i, 64, true).getCount();
                if (n >= 2) return n;                                  // nenhuma peca custa mais que 2
            }
        }
        return n;
    }

    private void take(ServerLevel level, List<IItemHandler> stock, ItemStack cost) {
        int left = cost.getCount();
        for (IItemHandler h : stock) {
            for (int i = 0; i < h.getSlots() && left > 0; i++) {
                if (!usable(h.getStackInSlot(i), cost.getItem())) continue;
                left -= h.extractItem(i, left, false).getCount();
            }
            if (left <= 0) {
                if (cost.is(Items.WATER_BUCKET) || cost.is(Items.LAVA_BUCKET)) {   // devolve o balde vazio
                    ItemStack rest = ItemHandlerHelper.insertItemStacked(h, new ItemStack(Items.BUCKET), false);
                    if (!rest.isEmpty()) Block.popResource(level, be.getBlockPos().above(), rest);
                }
                return;
            }
        }
    }

    // ------------------------------------------------------------------ NBT
    CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putString("Status", status.name());
        t.putString("Hint", hint);
        t.putBoolean("Free", free);
        t.putInt("Placed", placed);
        t.putInt("Total", total);
        t.putLongArray("Done", done.toLongArray());
        if (owner != null) t.putUUID("Owner", owner);
        return t;
    }

    void load(CompoundTag t) {
        status = Status.OFF;
        for (Status s : Status.values()) if (s.name().equals(t.getString("Status"))) status = s;
        hint = t.getString("Hint");
        free = t.getBoolean("Free");
        placed = t.getInt("Placed");
        total = t.getInt("Total");
        done = BitSet.valueOf(t.getLongArray("Done"));
        owner = t.hasUUID("Owner") ? t.getUUID("Owner") : null;
    }
}
