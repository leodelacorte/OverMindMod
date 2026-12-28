package com.modtek.automation;

import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;

import com.modtek.core.ModBlockEntities;
import com.modtek.core.ModConfig;
import com.modtek.core.ModSounds;
import com.modtek.core.machine.UpgradeItem;
import com.modtek.core.machine.UtilityMachine;
import com.modtek.datacenter.DataNetwork;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.items.IItemHandler;

/**
 * Braço Mecânico Robótico:
 * - Configurado com a Chave Inglesa (origens em azul, destinos em âmbar, raio 6 blocos).
 * - Consome 40 FE/t em movimento e transfere até 16 itens por ciclo.
 * - Sincroniza o ItemStack segurado e os ângulos alvo com o cliente para animação 3D suave.
 */
public class MechanicalArmBlockEntity extends UtilityMachine {
    public static final int MAX_RANGE = 6;
    public static final int MAX_LINKS = 4;
    public static final int CAPACITY = 64_000;
    public static final int FE_PER_TICK = 40;
    public static final int PHASE_TICKS = 14;

    // 0=IDLE, 1=TO_SRC, 2=TO_DST, 3=RETURNING
    private int phase = 0;
    private int timer = 0;
    private int srcIdx = 0;
    private int dstIdx = 0;
    private final List<BlockPos> sources = new ArrayList<>();
    private final List<BlockPos> destinations = new ArrayList<>();
    private ItemStack held = ItemStack.EMPTY;
    /** Fase 2: rotina gravada no Disco de Rotina (quando ha disco, substitui origens/destinos da chave). */
    private ItemStack disc = ItemStack.EMPTY;
    private List<RoutineDiscItem.Step> routine = new ArrayList<>();
    private int stepIdx, idleWait;
    /** Fase 6: bloco mostrado na garra enquanto o braco constroi para o Projetor (so visual, nunca dropa). */
    private ItemStack buildShown = ItemStack.EMPTY;
    private long buildUntil;
    private float targetYaw = 0f;
    private float targetReach = 0.25f;

    // Client-side interpolation
    public float animYaw = 0f, prevAnimYaw = 0f;
    public float animReach = 0.25f, prevAnimReach = 0.25f;
    private float yawVel, reachVel;


    public MechanicalArmBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.MECHANICAL_ARM.get(), pos, state, "mechanical_arm", 0, CAPACITY, 4_000);
    }

    public ItemStack held() { return held.isEmpty() ? buildShown : held; }
    public int phase() { return phase; }
    public float targetYaw() { return targetYaw; }
    public float targetReach() { return targetReach; }
    public List<BlockPos> sources() { return sources; }
    public List<BlockPos> destinations() { return destinations; }

    public int toggleLink(BlockPos target, boolean isDestination) {
        if (target.equals(worldPosition) || target.distSqr(worldPosition) > range() * range()) return -1;
        List<BlockPos> list = isDestination ? destinations : sources;
        if (list.remove(target)) {
            sync();
            return 0; // removed
        }
        if (list.size() >= MAX_LINKS) return -2; // full
        (isDestination ? sources : destinations).remove(target);
        list.add(target.immutable());
        sync();
        return 1; // added
    }

    public boolean hasDisc() {
        return !disc.isEmpty();
    }

    /** Ensina a rotina do disco (o disco fica dentro do braco). Devolve false se o disco estiver vazio/gravando. */
    public boolean insertDisc(ItemStack stack) {
        if (!disc.isEmpty() || RoutineDiscItem.recording(stack) || RoutineDiscItem.steps(stack).isEmpty()) return false;
        disc = stack.copyWithCount(1);
        routine = RoutineDiscItem.steps(disc);
        stepIdx = 0;
        phase = 0;
        sync();
        return true;
    }

    public ItemStack ejectDisc() {
        ItemStack d = disc;
        disc = ItemStack.EMPTY;
        routine = new ArrayList<>();
        stepIdx = 0;
        phase = 0;
        targetReach = 0.25f;
        sync();
        return d;
    }

    public void dropHeld() {
        dropContents();                                        // modulos de melhoria
        if (level != null && !level.isClientSide && !disc.isEmpty()) {
            Containers.dropItemStack(level, worldPosition.getX() + 0.5, worldPosition.getY() + 1.0, worldPosition.getZ() + 0.5, ejectDisc());
        }
        if (level != null && !level.isClientSide && !held.isEmpty()) {
            Containers.dropItemStack(level, worldPosition.getX() + 0.5, worldPosition.getY() + 1.0, worldPosition.getZ() + 0.5, held);
            held = ItemStack.EMPTY;
        }
    }

    /** Sem rotina, sem origem/destino e de garra vazia: pode ajudar na obra. */
    public boolean idle() {
        return routine.isEmpty() && sources.isEmpty() && destinations.isEmpty() && held.isEmpty();
    }

    public boolean readyToBuild(long now) {
        return idle() && !redstoneStopped() && now >= buildUntil - phaseTicks();
    }

    public boolean hasBuildEnergy() {
        return energy.getEnergyStored() >= cost(ModConfig.BUILD_FE.get());
    }

    /** Gira ate o bloco da obra; ocupa o braco por {@link #PHASE_TICKS} e recolhe se nao vier outro em seguida. */
    public void buildAt(BlockPos target, ItemStack shown, long now, boolean free) {
        if (!free) energy.consume(cost(ModConfig.BUILD_FE.get()));
        buildShown = shown.copyWithCount(1);
        buildUntil = now + phaseTicks() * 2L;
        aimAt(target);
        sync();
    }

    /** Alcance em blocos: 6, +2 por Modulo de Alcance. */
    public int range() {
        return MAX_RANGE + 2 * upgrade(UpgradeItem.Type.RANGE);
    }

    private int phaseTicks() {
        return interval(PHASE_TICKS);
    }

    @Override
    public boolean hasInfo() {
        return true;
    }

    @Override
    public int info(int i) {
        return i == 0 ? range() : routine.size();
    }

    @Override
    public int signal() {
        return held.isEmpty() ? 0 : 15;
    }

    /** Fase 3, item 2: braco com Disco ligado a rede ocupa uma vaga de RAM; fora da rede ele roda sozinho, sem bonus. */
    private boolean ramOk = true;

    @Override
    protected Status work(ServerLevel level) {
        if (!routine.isEmpty() && level.getGameTime() % 20 == 0) {
            ramOk = true;
            for (Direction d : Direction.values()) {
                BlockPos n = worldPosition.relative(d);
                if (!level.isLoaded(n) || !DataNetwork.isNode(level, n)) continue;
                ramOk = DataNetwork.claim(level, n, "routine", worldPosition, (int) (DataNetwork.scan(level, n).ramGb() / ModConfig.ARM_ROUTINE_RAM.get()));
                break;
            }
        }
        if (!routine.isEmpty() && !ramOk) return Status.NO_RAM;
        boolean job = !routine.isEmpty() || !sources.isEmpty() && !destinations.isEmpty();
        if (job && energy.getEnergyStored() < cost(FE_PER_TICK)) return Status.NO_POWER;
        tickArm(level);
        if (!buildShown.isEmpty() || phase != 0) return Status.WORKING;
        return job ? Status.NO_TARGET : Status.IDLE;
    }

    private void tickArm(Level level) {
        if (!buildShown.isEmpty() && (level.getGameTime() >= buildUntil || !idle())) {
            buildShown = ItemStack.EMPTY;
            targetReach = 0.25f;
            sync();
        }
        if (!routine.isEmpty()) {
            runRoutine(level);
            return;
        }
        if (sources.isEmpty() || destinations.isEmpty()) {
            if (phase != 0 && held.isEmpty()) {
                phase = 0;
                targetReach = 0.25f;
                sync();
            }
            return;
        }
        if (energy.getEnergyStored() < cost(FE_PER_TICK)) return;
        energy.consume(cost(FE_PER_TICK));

        if (phase == 0) {
            // Look for a source with extractable items
            for (int i = 0; i < sources.size(); i++) {
                int idx = (srcIdx + i) % sources.size();
                BlockPos sp = sources.get(idx);
                if (!level.isLoaded(sp)) continue;
                IItemHandler src = getHandler(level, sp);
                if (src != null && hasExtractable(src)) {
                    srcIdx = idx;
                    phase = 1;
                    timer = phaseTicks();
                    aimAt(sp);
                    sync();
                    return;
                }
            }
            return;
        }

        if (--timer > 0) return;

        if (phase == 1) {
            // Grab up to 16 items from source
            BlockPos sp = sources.get(srcIdx % sources.size());
            IItemHandler src = level.isLoaded(sp) ? getHandler(level, sp) : null;
            if (src != null && held.isEmpty()) {
                for (int s = 0; s < src.getSlots(); s++) {
                    ItemStack sim = src.extractItem(s, 16, true);
                    if (!sim.isEmpty()) {
                        held = src.extractItem(s, 16, false);
                        ModSounds.play(level, worldPosition, "mechanical_arm.grab", 0.35f, 1f);
                        break;
                    }
                }
            }
            if (!held.isEmpty()) {
                BlockPos dp = destinations.get(dstIdx % destinations.size());
                phase = 2;
                timer = phaseTicks();
                aimAt(dp);
            } else {
                phase = 0;
                targetReach = 0.25f;
            }
            sync();
        } else if (phase == 2) {
            // Deposit into destination
            BlockPos dp = destinations.get(dstIdx % destinations.size());
            IItemHandler dst = level.isLoaded(dp) ? getHandler(level, dp) : null;
            if (dst != null && !held.isEmpty()) {
                for (int s = 0; s < dst.getSlots() && !held.isEmpty(); s++) {
                    held = dst.insertItem(s, held, false);
                }
                ModSounds.play(level, worldPosition, "mechanical_arm.drop", 0.35f, 1f);
            }
            dstIdx = (dstIdx + 1) % destinations.size();
            srcIdx = (srcIdx + 1) % sources.size();
            phase = held.isEmpty() ? 3 : 2;
            timer = phaseTicks();
            if (held.isEmpty()) targetReach = 0.25f;
            sync();
        } else {
            phase = 0;
            targetReach = 0.25f;
            sync();
        }
    }

    private float grip, prevGrip;

    /** Fechamento da garra em pixels: 0 aberta .. 1 segurando. */
    public float grip(float pt) {
        return prevGrip + (grip - prevGrip) * pt;
    }

    @Override
    protected void writeVisual(CompoundTag t) {
        super.writeVisual(t);
        t.merge(saveWithoutMetadata());
    }

    @Override
    protected void readVisual(CompoundTag t) {
        load(t);
        super.readVisual(t);
    }

    @Override
    public void clientTick() {
        super.clientTick();
        prevGrip = grip;
        grip += ((held().isEmpty() ? 0f : 1f) - grip) * 0.3f;
        prevAnimYaw = animYaw;
        prevAnimReach = animReach;
        float diff = targetYaw - animYaw;
        while (diff > 180f) diff -= 360f;
        while (diff < -180f) diff += 360f;
        // mola amortecida: arranca devagar, acelera, freia e assenta (sem "teleporte" no inicio do movimento)
        yawVel = (yawVel + diff * 0.07f) * 0.7f;
        reachVel = (reachVel + (targetReach - animReach) * 0.08f) * 0.68f;
        animYaw += yawVel;
        animReach += reachVel;
    }

    private void aimAt(BlockPos target) {
        double dx = target.getX() - worldPosition.getX();
        double dz = target.getZ() - worldPosition.getZ();
        targetYaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
        targetReach = (float) Math.min(1.0, Math.hypot(dx, dz) / 4.0);
    }

    /**
     * Rotina: vai a cada passo em ordem (gira, espera {@link #PHASE_TICKS}) e pega/poe ate a quantidade gravada do
     * item. Passo fora do alcance e pulado; se nao conseguiu nada, espera 1 s e tenta de novo (nao trava em loop).
     */
    private void runRoutine(Level level) {
        if (energy.getEnergyStored() < cost(FE_PER_TICK)) return;
        energy.consume(cost(FE_PER_TICK));
        if (idleWait > 0) {
            idleWait--;
            return;
        }
        RoutineDiscItem.Step st = routine.get(stepIdx % routine.size());
        if (st.pos().distSqr(worldPosition) > range() * range() || !level.isLoaded(st.pos())) {
            stepIdx = (stepIdx + 1) % routine.size();
            return;
        }
        if (phase == 0) {
            phase = st.take() ? 1 : 2;
            timer = phaseTicks();
            aimAt(st.pos());
            sync();
            return;
        }
        if (--timer > 0) return;
        boolean moved = false;
        if (st.take()) {
            IItemHandler h = handler(level, st.pos(), true);
            int want = st.count() - (ItemStack.isSameItem(held, new ItemStack(st.item())) ? held.getCount() : 0);
            if (h != null && want > 0 && (held.isEmpty() || held.is(st.item()))) {
                for (int s = 0; s < h.getSlots() && want > 0; s++) {
                    if (!h.getStackInSlot(s).is(st.item())) continue;
                    ItemStack got = h.extractItem(s, Math.min(want, 64), false);
                    if (got.isEmpty()) continue;
                    if (held.isEmpty()) held = got;
                    else held.grow(got.getCount());
                    want -= got.getCount();
                    moved = true;
                }
            }
            if (moved) ModSounds.play(level, worldPosition, "mechanical_arm.grab", 0.35f, 1f);
        } else {
            IItemHandler h = handler(level, st.pos(), false);
            if (h != null && held.is(st.item())) {
                ItemStack give = held.split(Math.min(st.count(), held.getCount()));
                int before = give.getCount();
                for (int s = 0; s < h.getSlots() && !give.isEmpty(); s++) give = h.insertItem(s, give, false);
                moved = give.getCount() < before;
                if (!give.isEmpty()) {
                    if (held.isEmpty()) held = give;
                    else held.grow(give.getCount());
                }
                ModSounds.play(level, worldPosition, "mechanical_arm.drop", 0.35f, 1f);
            }
        }
        if (!moved && st.take()) idleWait = 20;                         // nada para pegar ainda: tenta de novo depois
        else stepIdx = (stepIdx + 1) % routine.size();
        phase = 0;
        targetReach = held.isEmpty() ? 0.25f : targetReach;
        sync();
    }

    /** Inventario no bloco: para pegar tenta a face de baixo (saidas das maquinas) e depois sem face. */
    private static IItemHandler handler(Level level, BlockPos pos, boolean take) {
        BlockEntity be = level.getBlockEntity(pos);
        if (be == null) return null;
        Direction first = take ? Direction.DOWN : Direction.UP;
        IItemHandler h = be.getCapability(ForgeCapabilities.ITEM_HANDLER, first).orElse(null);
        return h != null ? h : be.getCapability(ForgeCapabilities.ITEM_HANDLER, null).orElse(null);
    }

    private static IItemHandler getHandler(Level level, BlockPos pos) {
        BlockEntity be = level.getBlockEntity(pos);
        if (be == null) return null;
        return be.getCapability(ForgeCapabilities.ITEM_HANDLER, null).orElse(null);
    }

    private static boolean hasExtractable(IItemHandler h) {
        for (int i = 0; i < h.getSlots(); i++) {
            if (!h.extractItem(i, 1, true).isEmpty()) return true;
        }
        return false;
    }

    private void sync() {
        setChanged();
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    protected void saveAdditional(@Nonnull CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putInt("Phase", phase);
        tag.putInt("Timer", timer);
        tag.putInt("SrcIdx", srcIdx);
        tag.putInt("DstIdx", dstIdx);
        tag.putFloat("Yaw", targetYaw);
        tag.putFloat("Reach", targetReach);
        tag.put("Held", held.save(new CompoundTag()));
        tag.put("Shown", buildShown.save(new CompoundTag()));
        tag.put("Disc", disc.save(new CompoundTag()));
        tag.put("Routine", RoutineDiscItem.saveSteps(routine));
        tag.putInt("Step", stepIdx);
        ListTag sl = new ListTag();
        for (BlockPos p : sources) sl.add(NbtUtils.writeBlockPos(p));
        tag.put("Sources", sl);
        ListTag dl = new ListTag();
        for (BlockPos p : destinations) dl.add(NbtUtils.writeBlockPos(p));
        tag.put("Dests", dl);
    }

    @Override
    public void load(@Nonnull CompoundTag tag) {
        super.load(tag);
        phase = tag.getInt("Phase");
        timer = tag.getInt("Timer");
        srcIdx = tag.getInt("SrcIdx");
        dstIdx = tag.getInt("DstIdx");
        targetYaw = tag.getFloat("Yaw");
        targetReach = tag.contains("Reach") ? tag.getFloat("Reach") : 0.25f;
        held = tag.contains("Held") ? ItemStack.of(tag.getCompound("Held")) : ItemStack.EMPTY;
        buildShown = tag.contains("Shown") ? ItemStack.of(tag.getCompound("Shown")) : ItemStack.EMPTY;
        disc = tag.contains("Disc") ? ItemStack.of(tag.getCompound("Disc")) : ItemStack.EMPTY;
        routine = RoutineDiscItem.loadSteps(tag.getList("Routine", Tag.TAG_COMPOUND));
        stepIdx = tag.getInt("Step");
        sources.clear();
        for (Tag t : tag.getList("Sources", Tag.TAG_COMPOUND)) sources.add(NbtUtils.readBlockPos((CompoundTag) t));
        destinations.clear();
        for (Tag t : tag.getList("Dests", Tag.TAG_COMPOUND)) destinations.add(NbtUtils.readBlockPos((CompoundTag) t));
    }



}
