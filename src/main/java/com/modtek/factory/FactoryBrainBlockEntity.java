package com.modtek.factory;

import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

import com.modtek.core.ModBlockEntities;
import com.modtek.core.energy.MachineEnergyStorage;
import com.modtek.datacenter.DataNetwork;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Cerebro da Fabrica: a IA que aprende. Cada vez que um braco ligado fabrica um item, ela ganha pratica NAQUELE item, e
 * todos os bracos ligados passam a faze-lo mais rapido e gastando menos. So contas locais. Plano: docs/FABRICA_IA.md.
 */
public class FactoryBrainBlockEntity extends BlockEntity {
    public static final int RANGE = 32, BUFFER = 100_000, COST = 40, BASE_SLOTS = 3, MAX_SLOTS = 12, MASTER = 4;
    /** Uma vez feita vale 100 pontos; peca parente (da mesma linha) ganha um quarto disso. */
    public static final int POINT = 100;
    private static final int KIN = 25, IDLE = 1_200;
    /** Quantas vezes feito para cada nivel, quanto de velocidade soma e quanto da energia ainda gasta. */
    private static final int[] TIMES = {0, 20, 100, 500, 2_000};
    private static final float[] SPEED = {0, .15f, .35f, .6f, 1}, ENERGY = {1, .95f, .9f, .8f, .7f};

    /** Os cerebros carregados de cada mundo (so no servidor). */
    private static final Map<Level, Set<FactoryBrainBlockEntity>> LOADED = new WeakHashMap<>();

    private final MachineEnergyStorage energy = new MachineEnergyStorage(BUFFER, 4_000, this::setChanged);
    private final LazyOptional<MachineEnergyStorage> energyCap = LazyOptional.of(() -> energy);
    /** Item -> pontos de pratica. Nunca diminui. */
    private final Map<ResourceLocation, Integer> learned = new HashMap<>();
    /** O que ela esta "pensando" agora (item -> ultima vez que alguem pediu); limitado por {@link #slots}. */
    private final LinkedHashMap<ResourceLocation, Long> active = new LinkedHashMap<>();
    /** Bracos ligados -> ultima vez que falaram com ela. */
    private final Map<BlockPos, Long> arms = new HashMap<>();
    private boolean on, dirty;
    private int slots = BASE_SLOTS, haste = 100, linked;

    public FactoryBrainBlockEntity(BlockPos pos, BlockState s) { super(ModBlockEntities.FACTORY_BRAIN.get(), pos, s); }

    // ------------------------------------------------------------------ regras
    public static int levelOf(int points) {
        int l = 0;
        while (l < MASTER && points >= TIMES[l + 1] * POINT) l++;
        return l;
    }

    /** O que falta para o proximo nivel, de 0 a 1 (mestre = 1). */
    public static float progress(int points) {
        int l = levelOf(points);
        return l == MASTER ? 1 : (points / (float) POINT - TIMES[l]) / (TIMES[l + 1] - TIMES[l]);
    }

    /** Quantas vezes feito para chegar ao nivel {@code level}. */
    public static int times(int level) { return TIMES[level]; }

    /** Velocidade somada ao braco; {@code mind}: -1 sem cerebro, ou o nivel no item. */
    public static float speed(int mind) { return mind < 0 ? 0 : SPEED[Math.min(mind, MASTER)]; }

    public static float energy(int mind) { return mind < 0 ? 1 : ENERGY[Math.min(mind, MASTER)]; }

    public static Component levelName(int level) { return Component.translatable("gui.modtek.brain.level" + level); }

    /** O cerebro ligado mais perto que alcanca {@code pos}, ou null. Dois cerebros nao somam. */
    @Nullable
    public static FactoryBrainBlockEntity near(Level level, BlockPos pos) {
        return LOADED.getOrDefault(level, Set.of()).stream()
                .filter(b -> b.on && !b.isRemoved() && b.worldPosition.distSqr(pos) <= RANGE * RANGE)
                .min(Comparator.<FactoryBrainBlockEntity>comparingDouble(b -> b.worldPosition.distSqr(pos)).thenComparingLong(b -> b.worldPosition.asLong())).orElse(null);
    }

    private static ResourceLocation id(Item i) { return ForgeRegistries.ITEMS.getKey(i); }

    // ------------------------------------------------------------------ bracos
    /** Um braco avisa que esta ligado; {@code making}: o que ele fabrica agora (null = nada). Devolve o nivel que vale para ele. */
    public int think(BlockPos arm, @Nullable Item making) {
        long now = level.getGameTime();
        arms.put(arm.immutable(), now);
        if (making == null) return 0;
        ResourceLocation id = id(making);
        active.values().removeIf(at -> now - at > IDLE);
        if (!active.containsKey(id) && active.size() >= slots) return 0;                // memoria cheia: continua sabendo, mas nao ajuda
        if (active.put(id, now) == null) dirty = true;
        return levelOf(learned.getOrDefault(id, 0));
    }

    /** Alguem fabricou este item uma vez. {@code kin}: as pecas parentes, que aprendem um pouco junto. */
    public void learn(Item item, Collection<Item> kin) {
        if (!(level instanceof ServerLevel sl)) return;
        gain(sl, item, POINT * haste / 100, true);
        for (Item k : new HashSet<>(kin)) if (k != item) gain(sl, k, KIN * haste / 100, false);
        sl.blockEvent(worldPosition, getBlockState().getBlock(), 1, 0);
    }

    private void gain(ServerLevel sl, Item item, int points, boolean tell) {
        if (item == Items.AIR) return;
        int before = learned.getOrDefault(id(item), 0), after = Math.min(TIMES[MASTER] * POINT, before + points);
        if (after == before) return;
        learned.put(id(item), after);
        dirty = true;
        setChanged();
        int l = levelOf(after);
        if (!tell || l == levelOf(before)) return;
        sl.playSound(null, worldPosition, l == MASTER ? SoundEvents.UI_TOAST_CHALLENGE_COMPLETE : SoundEvents.PLAYER_LEVELUP, SoundSource.BLOCKS, .7f, 1.2f);
        sl.sendParticles(ParticleTypes.WITCH, worldPosition.getX() + .5, worldPosition.getY() + 1.4, worldPosition.getZ() + .5, 40, .4, .4, .4, .1);
        Component msg = Component.translatable("message.modtek.brain.up", item.getDescription(), levelName(l), Math.round(SPEED[l] * 100));
        sl.players().stream().filter(p -> p.blockPosition().distSqr(worldPosition) <= RANGE * RANGE).forEach(p -> p.displayClientMessage(msg, true));
    }

    // ------------------------------------------------------------------ mundo
    public void tick() {
        if (level == null) return;
        boolean now = energy.getEnergyStored() >= COST;
        if (now) energy.setStored(energy.getEnergyStored() - COST);
        if (now != on) {
            on = now;
            dirty = true;
        }
        if (level.getGameTime() % 20 != 0) return;
        long t = level.getGameTime();
        arms.values().removeIf(at -> t - at > 60);
        if (active.values().removeIf(at -> t - at > IDLE)) dirty = true;
        DataNetwork.Cluster c = DataNetwork.adjacent(level, worldPosition);             // o data center aumenta a memoria e a pressa de aprender
        int s = BASE_SLOTS + (c == null ? 0 : (int) Math.min(MAX_SLOTS - BASE_SLOTS, c.ramGb() / 32));
        int h = 100 + (c == null ? 0 : (int) Math.min(100, c.vramGb() * 25 / 64));
        if (s != slots || h != haste || linked != arms.size()) dirty = true;
        slots = s;
        haste = h;
        linked = arms.size();
        while (active.size() > slots) active.remove(active.keySet().stream().skip(active.size() - 1).findFirst().orElseThrow());
        if (!dirty && t % 100 != 0) return;
        dirty = false;
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    /** So no cliente: giro dos aneis, com arranque e freada, e o pulso de cada peca pronta. */
    public float angle, anglePrev, pulse, pulsePrev;
    private float pace;

    public void clientTick() {
        pace += ((on ? linked > 0 ? 5 : 2 : 0) - pace) * .05f;
        anglePrev = angle;
        angle += pace;
        if (angle > 36_000) {
            angle -= 36_000;
            anglePrev -= 36_000;
        }
        pulsePrev = pulse;
        pulse *= .88f;
    }

    @Override
    public boolean triggerEvent(int id, int v) {
        if (id != 1) return super.triggerEvent(id, v);
        if (level != null && level.isClientSide) pulse = 1;
        return true;
    }

    public boolean on() { return on; }
    public int slots() { return slots; }
    public int haste() { return haste; }
    public int linked() { return linked; }
    public int points(Item i) { return learned.getOrDefault(id(i), 0); }
    public boolean thinking(ResourceLocation i) { return active.containsKey(i); }
    public int thinking() { return active.size(); }
    public int stored() { return energy.getEnergyStored(); }
    public void charge(int fe) { energy.receiveEnergy(fe, false); }

    /** O que ela sabe, do mais praticado para o menos. */
    public List<Map.Entry<ResourceLocation, Integer>> known() {
        return learned.entrySet().stream().sorted(Map.Entry.<ResourceLocation, Integer>comparingByValue().reversed().thenComparing(Map.Entry.comparingByKey())).toList();
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level != null && !level.isClientSide) LOADED.computeIfAbsent(level, k -> new HashSet<>()).add(this);
    }

    private void forget() { if (level != null) LOADED.getOrDefault(level, new HashSet<>()).remove(this); }

    @Override
    public void setRemoved() {
        forget();
        super.setRemoved();
    }

    @Override
    public void onChunkUnloaded() {
        forget();
        super.onChunkUnloaded();
    }

    // ------------------------------------------------------------------ gravacao
    public CompoundTag knowledge() {
        CompoundTag t = new CompoundTag();
        learned.forEach((k, v) -> t.putInt(k.toString(), v));
        return t;
    }

    @Override
    protected void saveAdditional(CompoundTag t) {
        super.saveAdditional(t);
        t.putInt("Energy", energy.getEnergyStored());
        t.put("Learned", knowledge());
    }

    @Override
    public void load(CompoundTag t) {
        super.load(t);
        energy.setStored(t.getInt("Energy"));
        learned.clear();
        CompoundTag l = t.getCompound("Learned");
        for (String k : l.getAllKeys()) {
            ResourceLocation id = ResourceLocation.tryParse(k);
            if (id != null && l.getInt(k) > 0) learned.put(id, Math.min(TIMES[MASTER] * POINT, l.getInt(k)));
        }
        if (!t.contains("On")) return;                                                  // o resto so viaja para o cliente
        on = t.getBoolean("On");
        slots = t.getInt("Slots");
        haste = t.getInt("Haste");
        linked = t.getInt("Linked");
        active.clear();
        for (String k : t.getCompound("Active").getAllKeys()) active.put(new ResourceLocation(k), 0L);
    }

    @Override
    public CompoundTag getUpdateTag() {
        CompoundTag t = saveWithoutMetadata(), a = new CompoundTag();
        t.putBoolean("On", on);
        t.putInt("Slots", slots);
        t.putInt("Haste", haste);
        t.putInt("Linked", linked);
        active.keySet().forEach(k -> a.putBoolean(k.toString(), true));
        t.put("Active", a);
        return t;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }

    @Override
    public AABB getRenderBoundingBox() { return new AABB(worldPosition).expandTowards(0, 1, 0); }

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
