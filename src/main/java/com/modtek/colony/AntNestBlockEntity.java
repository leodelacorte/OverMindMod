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
    public static final int RANGE = 8, BASE_ANTS = 6, MAX_ANTS = 16;

    /** As formigas da colonia, cada uma pelo codigo do {@link AntSpec}. */
    private final List<Integer> roster = new ArrayList<>();
    private final MachineEnergyStorage energy = new MachineEnergyStorage(100_000, 2_000, this::setChanged);
    private LazyOptional<net.minecraftforge.energy.IEnergyStorage> energyCap = LazyOptional.of(() -> energy);
    private final List<BlockPos> benches = new ArrayList<>(), stores = new ArrayList<>();
    /** Bancada -> montadora que esta nela. */
    private final Map<BlockPos, UUID> claims = new HashMap<>();
    private long seen = Long.MIN_VALUE;
    /** Motores que a rainha ainda deve, e vagas extras compradas com motor. */
    private int order, extra;
    private String product = "drive_motor";
    /** Ovos da rainha: {codigo da formiga, ticks para chocar}. */
    private final List<int[]> eggs = new ArrayList<>();
    public static final int HATCH = 300;
    public final Scents scents = new Scents();
    /** Trilhas: quanto cada bloco ja foi pisado. Quanto mais usada, mais rapido andam. */
    private final Map<BlockPos, Integer> trail = new HashMap<>();
    private static final int WEAR_MAX = 100, TRAIL_MAX = 256;

    public AntNestBlockEntity(BlockPos pos, BlockState s) { super(ModBlockEntities.ANT_NEST.get(), pos, s); }

    public int count(AntRole r) { return (int) roster.stream().filter(c -> AntSpec.of(c).role() == r).count(); }

    public int total() { return roster.size(); }

    public int eggs() { return eggs.size(); }

    /** Ticks que faltam para o ovo {@code i} chocar. */
    public int eggTime(int i) { return eggs.get(i)[1]; }

    public boolean room() { return roster.size() + eggs.size() < capacity(); }

    /** O maximo que um grupo de carregadoras levanta junto, em kg. */
    public double strongest() {
        return roster.stream().map(AntSpec::of).filter(a -> a.role() == AntRole.CARRIER).map(AntSpec::capacity)
                .sorted(java.util.Comparator.reverseOrder()).limit(AntEntity.TEAM_MAX).mapToDouble(Double::doubleValue).sum();
    }

    public void charge(int fe) { energy.receiveEnergy(fe, false); }

    /** Uma formiga trabalhando gasta a energia do formigueiro; sem energia ela para. */
    public boolean feed(int fe) {
        if (energy.getEnergyStored() < fe) return false;
        energy.setStored(energy.getEnergyStored() - fe);
        return true;
    }

    public boolean addAnt(AntRole role) { return addAnt(AntSpec.basic(role)); }

    public boolean addAnt(AntSpec spec) {
        return room() && spawn(spec, 0);
    }

    private boolean spawn(AntSpec spec, int young) {
        if (!(level instanceof ServerLevel sl)) return false;
        AntEntity a = ModEntities.ANT.get().create(sl);
        if (a == null) return false;
        a.moveTo(worldPosition.getX() + .5, worldPosition.getY() + 1, worldPosition.getZ() + .5, sl.random.nextFloat() * 360, 0);
        a.join(worldPosition, spec);
        a.young(young);
        sl.addFreshEntity(a);
        roster.add(spec.code());
        setChanged();
        return true;
    }

    /** A rainha poe um ovo; a formiga nasce pequena quando ele chocar. */
    public boolean lay(AntSpec spec) {
        if (!room()) return false;
        eggs.add(new int[]{spec.code(), HATCH});
        sync();
        return true;
    }

    /** Os ovos so chocam com o formigueiro com energia. */
    private void incubate() {
        for (int i = 0; i < eggs.size(); i++) {
            int[] e = eggs.get(i);
            if (e[1] > 0 && feed(1) && --e[1] % 40 == 0) sync();
            if (e[1] > 0 || !spawn(AntSpec.of(e[0]), AntEntity.GROW)) continue;
            eggs.remove(i--);
            level.playSound(null, worldPosition, net.minecraft.sounds.SoundEvents.TURTLE_EGG_HATCH, net.minecraft.sounds.SoundSource.BLOCKS, .7f, 1.3f);
            sync();
        }
    }

    private void sync() {
        setChanged();
        if (level != null && !level.isClientSide) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 2);
    }

    @Override
    public CompoundTag getUpdateTag() {
        CompoundTag t = new CompoundTag();
        writeEggs(t);
        return t;
    }

    @Override
    public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getUpdatePacket() {
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
    }

    private void writeEggs(CompoundTag t) {
        t.putIntArray("Eggs", eggs.stream().flatMapToInt(java.util.Arrays::stream).toArray());
    }

    @Override
    public net.minecraft.world.phys.AABB getRenderBoundingBox() {
        return new net.minecraft.world.phys.AABB(worldPosition).inflate(1, 1, 1);
    }

    /** Tira a ultima formiga que entrou e devolve o item dela. */
    public ItemStack removeAnt() {
        if (roster.isEmpty()) return ItemStack.EMPTY;
        int code = roster.remove(roster.size() - 1);
        for (AntEntity a : nearby()) {
            if (a.spec().code() != code) continue;
            a.leave();
            break;
        }
        setChanged();
        return AntItem.stack(AntSpec.of(code), 1);
    }

    List<AntEntity> nearby() {
        return level.getEntitiesOfClass(AntEntity.class, new net.minecraft.world.phys.AABB(worldPosition).inflate(RANGE + 8), a -> worldPosition.equals(a.nest()));
    }

    public void dismiss() {
        if (level == null || level.isClientSide) return;
        nearby().forEach(AntEntity::leave);
        for (int code : roster) Block.popResource(level, worldPosition, AntItem.stack(AntSpec.of(code), 1));
        for (int[] e : eggs) Block.popResource(level, worldPosition, AntItem.stack(AntSpec.of(e[0]), 1));        // o motor nao se perde
        roster.clear();
        eggs.clear();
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
        incubate();
        if (order > 0 && level.getGameTime() % 20 == 0) manage();
        if (level instanceof ServerLevel sl) {
            glow(sl);
            scents.tick(sl);
        }
    }

    public Component report() {
        return Component.translatable("message.modtek.nest", count(AntRole.CARRIER), count(AntRole.ASSEMBLER), count(AntRole.SOLDIER), total(), capacity(),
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
        t.putIntArray("Roster", roster.stream().mapToInt(Integer::intValue).toArray());
        t.putInt("Energy", energy.getEnergyStored());
        t.putInt("Order", order);
        t.putInt("Extra", extra);
        t.putString("Product", product);
        writeEggs(t);
        t.putLongArray("Trail", trail.keySet().stream().mapToLong(BlockPos::asLong).toArray());
        t.putIntArray("Wear", trail.keySet().stream().mapToInt(trail::get).toArray());
    }

    @Override
    public void load(CompoundTag t) {
        super.load(t);
        if (!t.contains("Energy")) {                                                  // pacote do cliente: so os ovos
            readEggs(t);
            return;
        }
        roster.clear();
        for (int c : t.getIntArray("Roster")) roster.add(c);
        int[] old = t.getIntArray("Ants");                                          // colonias de antes da Forja: ferro, medias
        for (int i = 0; i < Math.min(old.length, AntRole.values().length); i++)
            for (int k = 0; k < old[i]; k++) roster.add(AntSpec.basic(AntRole.values()[i]).code());
        energy.setStored(t.getInt("Energy"));
        order = Math.max(0, t.getInt("Order"));
        extra = Math.max(0, t.getInt("Extra"));
        product = t.contains("Product") ? t.getString("Product") : "drive_motor";
        readEggs(t);
        trail.clear();
        long[] at = t.getLongArray("Trail");
        int[] wear = t.getIntArray("Wear");
        for (int i = 0; i < Math.min(at.length, wear.length); i++) trail.put(BlockPos.of(at[i]), wear[i]);
    }

    private void readEggs(CompoundTag t) {
        eggs.clear();
        int[] e = t.getIntArray("Eggs");
        for (int i = 0; i + 1 < e.length; i += 2) eggs.add(new int[]{e[i], e[i + 1]});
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
