package com.modtek.ai.bench;

import com.modtek.core.ModBlockEntities;
import com.modtek.core.ModFluids;
import com.modtek.core.ModSounds;
import com.modtek.core.energy.MachineEnergyStorage;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.energy.IEnergyStorage;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * O trabalho em cima da Bancada Neural. A mao e do cliente; aqui ficam as regras: quem esta usando, a ordem das etapas, os
 * materiais, a energia e a nota de cada etapa. Parar no meio guarda tudo; desmontar devolve o que foi gasto.
 */
public class NeuralBenchBlockEntity extends BlockEntity {
    /** Pedidos do cliente. */
    public static final int OPEN = 0, CLOSE = 1, START = 2, BEGIN = 3, DONE = 4, SCRAP = 5;
    public static final int CAPACITY = 40_000, BATHS = 8;
    public static final double REACH = 8;

    private final MachineEnergyStorage energy = new MachineEnergyStorage(CAPACITY, 2_000, this::setChanged);
    private LazyOptional<IEnergyStorage> cap = LazyOptional.of(() -> energy);
    @Nullable
    private BenchProject project;
    private int step, acid, last;
    private boolean begun;
    private long since;
    private int[] scores = new int[0];
    private final List<ItemStack> used = new ArrayList<>();
    @Nullable
    private UUID user;
    private int shownFe = -1;

    public NeuralBenchBlockEntity(BlockPos pos, BlockState state) { super(ModBlockEntities.NEURAL_BENCH.get(), pos, state); }

    // ------------------------------------------------------------------ o que o cliente ve
    @Nullable
    public BenchProject project() { return project; }

    /** A etapa de agora, ou null sem nada na mesa. */
    @Nullable
    public BenchStep step() { return project == null || step >= project.steps().length ? null : project.steps()[step]; }

    public int index() { return step; }

    /** Os materiais desta etapa ja sairam da mochila. */
    public boolean begun() { return begun; }

    public int acid() { return acid; }

    public int stored() { return energy.getEnergyStored(); }

    public MachineEnergyStorage energy() { return energy; }

    @Nullable
    public UUID user() { return user; }

    /** Capricho da ultima peca que ficou pronta (1..3), para a tela mostrar. */
    public int lastQuality() { return last; }

    /** Esta etapa ja ficou para tras? */
    public boolean past(BenchStep s) {
        if (project == null) return false;
        for (int i = 0; i < step; i++) if (project.steps()[i] == s) return true;
        return false;
    }

    /** Media das notas ate aqui, 0..100. */
    public int score() {
        int sum = 0;
        for (int i = 0; i < step; i++) sum += scores[i];
        return step == 0 ? 100 : sum / step;
    }

    // ------------------------------------------------------------------ servidor
    public void serverTick() {
        if (level == null || level.getGameTime() % 20 != 0) return;
        if (user != null && !near(level.getPlayerByUUID(user))) {
            user = null;
            sync();
        } else if (user != null && energy.getEnergyStored() != shownFe) sync();
    }

    private boolean near(@Nullable Player p) { return p != null && p.isAlive() && !p.isSpectator() && p.distanceToSqr(Vec3.atCenterOf(worldPosition)) < REACH * REACH; }

    public void handle(ServerPlayer p, int op, int arg) {
        if (level == null || !near(p)) return;
        if (op == OPEN) {
            if (user != null && !user.equals(p.getUUID()) && near(level.getPlayerByUUID(user))) return;       // a bancada so tem uma cadeira
            user = p.getUUID();
        } else if (!p.getUUID().equals(user)) return;
        switch (op) {
            case CLOSE -> user = null;
            case START -> {
                BenchProject want = BenchProject.byId(arg);
                if (project != null || want == null) return;
                project = want;
                step = 0;
                begun = false;
                scores = new int[want.steps().length];
                used.clear();
                if (!begin(p)) project = null;                                                      // sem material nem comeca
            }
            case BEGIN -> begin(p);
            case DONE -> done(p, arg);
            case SCRAP -> {
                refund().forEach(s -> give(p, s));
                project = null;
                begun = false;
                step = 0;
            }
            default -> { }
        }
        sync();
    }

    /** Falta alguma coisa para esta etapa? Vale nos dois lados. */
    public boolean ready(Player p, BenchProject pr, BenchStep s) {
        if (energy.getEnergyStored() < s.fe) return false;
        if (p.getAbilities().instabuild) return true;
        if (s == BenchStep.ACID) return acid > 0 || p.getInventory().countItem(ModFluids.INDUSTRIAL_ACID_BUCKET.get()) > 0;
        for (ItemStack n : pr.needs(s)) if (p.getInventory().countItem(n.getItem()) < n.getCount()) return false;
        return true;
    }

    private boolean begin(ServerPlayer p) {
        BenchStep s = step();
        if (s == null || project == null || begun) return begun;
        if (!ready(p, project, s)) return false;
        boolean free = p.getAbilities().instabuild;
        if (s.fe > 0) energy.consume(s.fe);
        if (s == BenchStep.ACID) {
            if (acid == 0) {
                if (!free) {
                    p.getInventory().clearOrCountMatchingItems(q -> q.is(ModFluids.INDUSTRIAL_ACID_BUCKET.get()), 1, p.inventoryMenu.getCraftSlots());
                    give(p, new ItemStack(Items.BUCKET));
                }
                acid = BATHS;
            }
            acid--;
        }
        if (!free) for (ItemStack n : project.needs(s)) {
            p.getInventory().clearOrCountMatchingItems(q -> q.is(n.getItem()), n.getCount(), p.inventoryMenu.getCraftSlots());
            if (n.is(Items.WATER_BUCKET)) give(p, new ItemStack(Items.BUCKET));
            else used.add(n.copy());
        }
        begun = true;
        since = level.getGameTime();
        return true;
    }

    private void done(ServerPlayer p, int score) {
        BenchStep s = step();
        if (s == null || project == null || !begun || level.getGameTime() - since < s.least) return;
        scores[step++] = Math.max(0, Math.min(100, score));
        begun = false;
        if (step < project.steps().length) {
            begin(p);                                                                                  // com o material na mochila, a proxima ja comeca
            return;
        }
        last = BenchQuality.grade(score());
        give(p, BenchQuality.put(project.result(), last));
        com.modtek.core.diary.Diary.event(p, project.chip == null ? "ai_core" : "ai_chip");
        ModSounds.play(level, worldPosition, "bench.done", .8f, 1f);
        used.clear();
        project = null;
        step = 0;
    }

    /** O que ja foi gasto na peca que esta na mesa. */
    public List<ItemStack> refund() {
        List<ItemStack> out = new ArrayList<>(used);
        used.clear();
        return out;
    }

    private static void give(Player p, ItemStack s) { if (!s.isEmpty() && !p.getInventory().add(s)) p.drop(s, false); }

    private void sync() {
        setChanged();
        shownFe = energy.getEnergyStored();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    // ------------------------------------------------------------------ gravar e mandar
    @Override
    protected void saveAdditional(@Nonnull CompoundTag t) {
        super.saveAdditional(t);
        t.putInt("Energy", energy.getEnergyStored());
        t.putInt("Acid", acid);
        t.putInt("Last", last);
        if (project == null) return;
        t.putString("Project", project.name());
        t.putInt("Step", step);
        t.putBoolean("Begun", begun);
        t.putIntArray("Scores", scores);
        ListTag l = new ListTag();
        used.forEach(s -> l.add(s.save(new CompoundTag())));
        t.put("Used", l);
    }

    @Override
    public void load(@Nonnull CompoundTag t) {
        super.load(t);
        energy.setStored(t.getInt("Energy"));
        acid = Math.max(0, Math.min(BATHS, t.getInt("Acid")));
        last = t.getInt("Last");
        project = null;
        for (BenchProject p : BenchProject.values()) if (p.name().equals(t.getString("Project"))) project = p;
        step = project == null ? 0 : Math.max(0, Math.min(project.steps().length - 1, t.getInt("Step")));
        begun = project != null && t.getBoolean("Begun");
        scores = project == null ? new int[0] : java.util.Arrays.copyOf(t.getIntArray("Scores"), project.steps().length);
        used.clear();
        for (Tag s : t.getList("Used", Tag.TAG_COMPOUND)) used.add(ItemStack.of((CompoundTag) s));
        since = 0;
        user = t.hasUUID("User") ? t.getUUID("User") : null;
    }

    @Override
    public CompoundTag getUpdateTag() {
        CompoundTag t = saveWithoutMetadata();
        t.remove("Used");
        if (user != null) t.putUUID("User", user);
        return t;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }

    @Override
    public AABB getRenderBoundingBox() { return new AABB(worldPosition).inflate(3, 1, 3).expandTowards(0, 2, 0); }

    @Nonnull
    @Override
    public <T> LazyOptional<T> getCapability(@Nonnull Capability<T> c, @Nullable Direction side) { return c == ForgeCapabilities.ENERGY ? cap.cast() : super.getCapability(c, side); }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        cap.invalidate();
    }

    @Override
    public void reviveCaps() {
        super.reviveCaps();
        cap = LazyOptional.of(() -> energy);
    }
}
