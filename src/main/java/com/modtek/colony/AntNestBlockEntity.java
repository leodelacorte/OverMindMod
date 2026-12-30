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
    public static final int RANGE = 8, BASE_ANTS = 6, MAX_ANTS = 16, ANT_FE = 4;

    private final int[] ants = new int[AntRole.values().length];
    private final MachineEnergyStorage energy = new MachineEnergyStorage(100_000, 2_000, this::setChanged);
    private LazyOptional<net.minecraftforge.energy.IEnergyStorage> energyCap = LazyOptional.of(() -> energy);
    private final List<BlockPos> benches = new ArrayList<>(), stores = new ArrayList<>();
    /** Bancada -> montadora que esta nela. */
    private final Map<BlockPos, UUID> claims = new HashMap<>();
    private long seen = Long.MIN_VALUE;
    /** Motores que a rainha ainda deve, e vagas extras compradas com motor. */
    private int order, extra;
    private String product = "drive_motor";
    /** Trilhas: quanto cada bloco ja foi pisado. Quanto mais usada, mais rapido andam. */
    private final Map<BlockPos, Integer> trail = new HashMap<>();
    private static final int WEAR_MAX = 100, TRAIL_MAX = 256;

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
        if (!(level instanceof ServerLevel sl) || total() >= capacity()) return false;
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

    public int capacity() { return Math.min(MAX_ANTS, BASE_ANTS + extra); }

    /** Um motor vira uma vaga a mais na colonia. */
    public boolean expand() {
        if (capacity() >= MAX_ANTS) return false;
        extra++;
        setChanged();
        return true;
    }

    // ------------------------------------------------------------------ o pedido da rainha
    public int order() { return order; }

    public net.minecraft.world.item.Item product() {
        return net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(com.modtek.ModTek.id(product));
    }

    public void order(int amount) { order(product, amount); }

    public void order(String what, int amount) {
        product = what;
        order = Math.max(0, amount);
        setChanged();
        if (order > 0) manage();
    }

    /** Uma montadora terminou uma peca. */
    public void made(ItemStack s) {
        if (order == 0 || s.isEmpty() || !s.is(product())) return;
        order = Math.max(0, order - s.getCount());
        setChanged();
        if (order == 0) for (AntBenchBlockEntity b : benches()) b.retool(null, this::stash);
    }

    public ItemStack stash(ItemStack s) {
        for (BlockPos p : stores()) {
            IItemHandler h = store(p);
            if (h != null) s = net.minecraftforge.items.ItemHandlerHelper.insertItemStacked(h, s, false);
            if (s.isEmpty()) break;
        }
        return s;
    }

    /** Quanto ha deste item nos baus e nas bancadas. */
    public int stock(net.minecraft.world.item.Item item) {
        int n = 0;
        for (BlockPos p : stores()) {
            IItemHandler h = store(p);
            if (h != null) for (int i = 0; i < h.getSlots(); i++) if (h.getStackInSlot(i).is(item)) n += h.getStackInSlot(i).getCount();
        }
        for (AntBenchBlockEntity b : benches()) for (ItemStack s : new ItemStack[]{b.base(), b.shownPart(), b.output()}) if (s.is(item)) n += s.getCount();
        return n;
    }

    /** O que as carregadoras ainda conseguem levar: o que esta nos baus e nas saidas das bancadas. */
    private int loose(net.minecraft.world.item.Item item) {
        int n = stock(item);
        for (AntBenchBlockEntity b : benches()) for (ItemStack s : new ItemStack[]{b.base(), b.shownPart()}) if (s.is(item)) n -= s.getCount();
        return n;
    }

    /** Duas bancadas paradas na mesma etapa, cada uma com metade: a segunda devolve a dela para juntar na primeira. */
    private void unsplit() {
        java.util.Set<LineRecipes.Step> waiting = new java.util.HashSet<>();
        for (AntBenchBlockEntity b : benches()) {
            if (b.step() == null || b.ready() || !b.output().isEmpty() || b.base().isEmpty() && b.shownPart().isEmpty()) continue;
            if (!waiting.add(b.step())) b.retool(b.step(), this::stash);
        }
    }

    /** Tira um item dos baus. */
    public boolean take(net.minecraft.world.item.Item item) {
        for (BlockPos p : stores()) {
            IItemHandler h = store(p);
            if (h != null) for (int i = 0; i < h.getSlots(); i++) if (h.getStackInSlot(i).is(item) && !h.extractItem(i, 1, false).isEmpty()) return true;
        }
        return false;
    }

    /** Quantas vezes cada etapa ainda precisa acontecer para fechar o pedido. */
    public int[] demand() {
        int[] d = new int[LineRecipes.ALL.size()];
        needs(d);
        return d;
    }

    /** O que o pedido consome, item por item; {@code times} recebe quantas vezes cada etapa roda. */
    public Map<net.minecraft.world.item.Item, Integer> needs(int[] times) {
        Map<net.minecraft.world.item.Item, Integer> need = new java.util.LinkedHashMap<>();
        if (order == 0) return need;
        net.minecraft.world.item.Item target = product();
        need.put(target, order);
        for (int i = LineRecipes.ALL.size() - 1; i >= 0; i--) {
            LineRecipes.Step r = LineRecipes.ALL.get(i);
            int want = need.getOrDefault(r.resultItem(), 0);
            if (want > 0 && r.resultItem() != target) want -= stock(r.resultItem());
            if (want <= 0) continue;
            times[i] = want;
            need.merge(r.baseItem(), want, Integer::sum);
            need.merge(r.partItem(), want * r.count(), Integer::sum);
        }
        return need;
    }

    // ------------------------------------------------------------------ trilhas de luz
    public void tread(BlockPos p) {
        Integer w = trail.get(p);
        if (w == null && trail.size() >= TRAIL_MAX) return;
        trail.put(p.immutable(), Math.min(WEAR_MAX, (w == null ? 0 : w) + 2));
    }

    public int wear(BlockPos p) { return trail.getOrDefault(p, 0); }

    /** Velocidade de andar aqui: de 1,0 (chao novo) a 1,6 (trilha batida). */
    public double pace(BlockPos p) { return 1.0 + .6 * wear(p) / WEAR_MAX; }

    private void glow(ServerLevel sl) {
        if (sl.getGameTime() % 600 == 0) {                                              // o que ninguem usa apaga
            trail.replaceAll((p, w) -> w - 6);
            trail.values().removeIf(w -> w <= 0);
            setChanged();
        }
        if (sl.getGameTime() % 10 != 0) return;
        trail.forEach((p, w) -> {
            if (w >= 10 && sl.random.nextInt(WEAR_MAX) < w)
                sl.sendParticles(new net.minecraft.core.particles.DustParticleOptions(new org.joml.Vector3f(.2f, .9f, 1f), .4f + .6f * w / WEAR_MAX),
                        p.getX() + .5, p.getY() + .08, p.getZ() + .5, 1, .2, 0, .2, 0);
        });
    }

    /** A rainha distribui as etapas pelas bancadas: quem nao tem o que fazer muda de servico. */
    private void manage() {
        if (level == null || level.isClientSide || order == 0) return;
        unsplit();
        int[] d = demand();
        int[] on = new int[d.length];
        List<AntBenchBlockEntity> all = benches();
        for (AntBenchBlockEntity b : all) if (b.step() != null) on[LineRecipes.ALL.indexOf(b.step())]++;
        for (AntBenchBlockEntity b : all) {
            if (!b.output().isEmpty()) continue;
            int now = b.step() == null ? -1 : LineRecipes.ALL.indexOf(b.step());
            if (now >= 0 && d[now] > 0 && runs(b, now)) continue;
            int best = -1;
            boolean bestRuns = false;
            for (int i = d.length - 1; i >= 0; i--) {
                if (d[i] == 0) continue;
                boolean can = runs(null, i);
                if (best < 0 || can && !bestRuns || can == bestRuns && on[i] < on[best]) {
                    best = i;
                    bestRuns = can;
                }
            }
            if (best < 0 || best == now || now >= 0 && d[now] > 0 && !bestRuns) continue;
            if (now >= 0) on[now]--;
            on[best]++;
            b.retool(LineRecipes.ALL.get(best), this::stash);
        }
    }

    /** Ha material para esta etapa (nesta bancada, ou em qualquer lugar)? */
    private boolean runs(@Nullable AntBenchBlockEntity b, int i) {
        LineRecipes.Step r = LineRecipes.ALL.get(i);
        boolean base = b != null && !b.base().isEmpty() || loose(r.baseItem()) > 0;
        return base && (b == null ? 0 : b.shownPart().getCount()) + loose(r.partItem()) >= r.count();
    }

    public void tick() {
        if (order > 0 && level.getGameTime() % 20 == 0) manage();
        if (level instanceof ServerLevel sl) glow(sl);
    }

    public Component report() {
        return Component.translatable("message.modtek.nest", count(AntRole.CARRIER), count(AntRole.ASSEMBLER), total(), capacity(),
                order == 0 ? Component.literal("-") : Component.literal(order + "× ").append(product().getDescription()), energy.getEnergyStored());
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
        t.putInt("Order", order);
        t.putInt("Extra", extra);
        t.putString("Product", product);
        t.putLongArray("Trail", trail.keySet().stream().mapToLong(BlockPos::asLong).toArray());
        t.putIntArray("Wear", trail.keySet().stream().mapToInt(trail::get).toArray());
    }

    @Override
    public void load(CompoundTag t) {
        super.load(t);
        int[] a = t.getIntArray("Ants");
        for (int i = 0; i < ants.length; i++) ants[i] = i < a.length ? a[i] : 0;
        energy.setStored(t.getInt("Energy"));
        order = Math.max(0, t.getInt("Order"));
        extra = Math.max(0, t.getInt("Extra"));
        product = t.contains("Product") ? t.getString("Product") : "drive_motor";
        trail.clear();
        long[] at = t.getLongArray("Trail");
        int[] wear = t.getIntArray("Wear");
        for (int i = 0; i < Math.min(at.length, wear.length); i++) trail.put(BlockPos.of(at[i]), wear[i]);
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
