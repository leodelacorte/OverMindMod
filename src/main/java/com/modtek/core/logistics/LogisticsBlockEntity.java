package com.modtek.core.logistics;

import java.util.ArrayList;
import java.util.List;

import com.modtek.core.ModBlockEntities;
import com.modtek.core.ModRecipes;
import com.modtek.machines.shaping.ShapingKind;
import com.modtek.machines.shaping.ShapingRecipe;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

public class LogisticsBlockEntity extends ConveyorBlockEntity {
    public static final int MARKS = 5, SPAN = 4, STATION_TICKS = 40;
    public static final int MIN_DRONES = 2, MAX_DRONES = 6, BENCH_WORK = 240, BENCH_FE = 40;
    /** Onde a estacao para o item; a peca pronta sai logo adiante, para nao ser pega de novo. */
    private static final float STOP = .5f, AFTER = .51f;

    private final List<ItemStack> marks = new ArrayList<>(MARKS);
    private ItemStack held = ItemStack.EMPTY, done = ItemStack.EMPTY;
    private int next, timer, cut;
    /** Bancada de drones: a peca que ela encaixa, quantas tem e quantos drones trabalham. */
    private ItemStack job = ItemStack.EMPTY;
    private int parts, drones = MIN_DRONES;
    private boolean down, busy;

    public LogisticsBlockEntity(BlockPos pos, BlockState s) { super(ModBlockEntities.LOGISTICS.get(), pos, s); }

    public LogisticsPiece piece() { return ((LogisticsBlock) getBlockState().getBlock()).piece; }

    private boolean station() { return piece() == LogisticsPiece.PRESS || piece() == LogisticsPiece.SAW; }

    public boolean busy() { return busy; }

    // ------------------------------------------------------------------ caminho
    @Nullable
    private LogisticsBlockEntity part(BlockPos at, LogisticsPiece kind) {
        return level != null && level.isLoaded(at) && level.getBlockEntity(at) instanceof LogisticsBlockEntity be && be.piece() == kind ? be : null;
    }

    /** +1 subindo, -1 descendo, 0 na ponta da coluna (sai para a frente). */
    public int climb() {
        if (piece() != LogisticsPiece.LIFT) return 0;
        LogisticsBlockEntity n = part(down ? worldPosition.below() : worldPosition.above(), LogisticsPiece.LIFT);
        return n == null || n.down != down ? 0 : down ? -1 : 1;
    }

    /** Quantos blocos a frente esta a outra ponta da ponte; 0 se esta e a saida. */
    public int span() {
        if (piece() != LogisticsPiece.BRIDGE) return 0;
        for (int k = 2; k <= SPAN + 1; k++) {
            LogisticsBlockEntity n = part(worldPosition.relative(facing(), k), LogisticsPiece.BRIDGE);
            if (n != null && n.facing() == facing()) return k;
        }
        return 0;
    }

    private Direction side(int i) {
        return i == 0 ? facing() : i == 1 ? facing().getCounterClockWise() : facing().getClockWise();
    }

    @Override
    protected List<BlockPos> targets() {
        if (piece() == LogisticsPiece.SPLITTER) return List.of(worldPosition.relative(side(0)), worldPosition.relative(side(1)), worldPosition.relative(side(2)));
        if (piece() == LogisticsPiece.FILTER) return List.of(worldPosition.relative(side(0)), worldPosition.relative(side(2)));
        int c = climb(), k = span();
        if (c != 0) return List.of(worldPosition.above(c));
        return List.of(worldPosition.relative(facing(), Math.max(1, k)));
    }

    @Override
    protected boolean canPull() {
        return piece() != LogisticsPiece.LIFT || part(down ? worldPosition.above() : worldPosition.below(), LogisticsPiece.LIFT) == null;
    }

    /** Saida lateral so para esteira que leva embora, ou para bau e maquina: nunca de volta para quem alimenta. */
    private boolean giveOut(Direction d) {
        BlockPos to = worldPosition.relative(d);
        if (level.getBlockEntity(to) instanceof ConveyorBlockEntity n && n.facing() != d) return false;
        return give(to, d, false);
    }

    @Override
    protected void handOver() {
        switch (piece()) {
            case SPLITTER -> {
                for (int i = 0; i < 3; i++) {
                    int k = (next + i) % 3;
                    if (giveOut(side(k))) {
                        next = (k + 1) % 3;
                        return;
                    }
                }
            }
            case FILTER -> {
                ItemStack s = loads().get(0).stack;
                if (marks.stream().anyMatch(m -> ItemStack.isSameItem(m, s))) giveOut(side(2));
                else giveOut(side(0));
            }
            case LIFT -> {
                int c = climb();
                if (c != 0) give(worldPosition.above(c), c > 0 ? Direction.UP : Direction.DOWN, false);
                else super.handOver();
            }
            case BRIDGE -> {
                int k = span();
                if (k > 0) give(worldPosition.relative(facing(), k), facing(), false);
                else super.handOver();
            }
            default -> super.handOver();
        }
    }

    // ------------------------------------------------------------------ prensa e serra
    @Nullable
    private ShapingRecipe recipe(ItemStack s) {
        if (level == null || s.isEmpty() || !station()) return null;
        boolean press = piece() == LogisticsPiece.PRESS;
        String profile = press ? "crush" : ShapingKind.ARC.profiles[cut % ShapingKind.ARC.profiles.length];
        for (ShapingRecipe r : level.getRecipeManager().getAllRecipesFor(press ? ModRecipes.HAMMER_TYPE.get() : ModRecipes.ARC_TYPE.get())) {
            if (press && !BuiltInRegistries.ITEM.getKey(r.result().getItem()).getPath().endsWith("_plate")) continue;
            if (r.matches(s, profile)) return r;
        }
        return null;
    }

    @Override
    protected float stopFor(Load a) {
        if (piece() == LogisticsPiece.BENCH) {
            boolean wait = a.pos <= STOP && (LineRecipes.find(a.stack, job) != null || !job.isEmpty() && ItemStack.isSameItem(a.stack, job));
            return wait ? STOP : 1f;
        }
        return a.pos <= STOP && recipe(a.stack) != null ? STOP : 1f;
    }

    @Override
    protected void operate() {
        if (piece() == LogisticsPiece.BENCH) {
            bench();
            return;
        }
        if (!station()) return;
        if (held.isEmpty() && done.isEmpty()) {
            for (int i = 0; i < loads().size(); i++) {
                Load a = loads().get(i);
                if (a.pos == STOP && recipe(a.stack) != null) {
                    held = a.stack;
                    loads().remove(i);
                    changed();
                    break;
                }
            }
        }
        ShapingRecipe r = recipe(held);
        ItemStack out = r == null ? ItemStack.EMPTY : r.result();
        boolean fits = r != null && (done.isEmpty() || ItemStack.isSameItemSameTags(done, out) && done.getCount() + out.getCount() <= done.getMaxStackSize());
        int fe = piece() == LogisticsPiece.PRESS ? 60 : 40;
        boolean now = fits && stored() >= fe;
        if (now != busy) {
            busy = now;
            changed();
        }
        if (now) {
            spend(fe);
            if (++timer < STATION_TICKS) return;
            timer = 0;
            held.shrink(r.count());
            if (done.isEmpty()) done = out.copy();
            else done.grow(out.getCount());
            if (!r.byproduct().isEmpty() && level.random.nextFloat() < r.chance()) Block.popResource(level, worldPosition, r.byproduct().copy());
            level.playSound(null, worldPosition, piece() == LogisticsPiece.PRESS ? SoundEvents.ANVIL_LAND : SoundEvents.UI_STONECUTTER_TAKE_RESULT,
                    SoundSource.BLOCKS, 0.3f, 1.3f);
            setChanged();
        } else if (r == null || !fits) {
            if (!done.isEmpty() && roomAt(AFTER)) {                                  // solta a peca pronta
                if (offer(done, AFTER, 0, false).isEmpty()) done = ItemStack.EMPTY;
            } else if (done.isEmpty() && !held.isEmpty() && roomAt(AFTER)) {         // sobra que nao da mais uma peca
                if (offer(held, AFTER, 0, false).isEmpty()) held = ItemStack.EMPTY;
            }
        }
    }

    // ------------------------------------------------------------------ bancada de drones
    private void bench() {
        absorb();
        if ((level.getGameTime() + worldPosition.asLong()) % 8 == 0) fetch();
        if (held.isEmpty() && done.isEmpty()) {
            for (int i = 0; i < loads().size(); i++) {
                Load a = loads().get(i);
                LineRecipes.Step r = a.pos == STOP ? LineRecipes.find(a.stack, job) : null;
                if (r == null || parts < r.count()) continue;
                held = a.stack.split(1);
                if (a.stack.isEmpty()) loads().remove(i);
                changed();
                break;
            }
        }
        LineRecipes.Step r = LineRecipes.find(held, job);
        boolean now = r != null && done.isEmpty() && parts >= r.count() && stored() >= BENCH_FE;
        if (now != busy) {
            busy = now;
            changed();
        }
        if (now) {
            spend(BENCH_FE);
            timer += drones;                                                            // mais drones, mais rapido
            if (level.getGameTime() % 4 == 0 && level instanceof net.minecraft.server.level.ServerLevel sl)
                sl.sendParticles(net.minecraft.core.particles.ParticleTypes.ELECTRIC_SPARK,
                        worldPosition.getX() + .5, worldPosition.getY() + .6, worldPosition.getZ() + .5, 3, .12, .05, .12, .02);
            if (timer < BENCH_WORK) return;
            timer = 0;
            parts -= r.count();
            done = r.output();
            held = ItemStack.EMPTY;
            level.playSound(null, worldPosition, SoundEvents.ANVIL_USE, SoundSource.BLOCKS, 0.2f, 1.8f);
            changed();
        } else if (!done.isEmpty() && roomAt(AFTER)) {
            if (offer(done, AFTER, 0, false).isEmpty()) done = ItemStack.EMPTY;
        }
    }

    /** Pecas de encaixe que chegam pela esteira ficam no estoque da bancada. */
    private void absorb() {
        for (int i = loads().size() - 1; i >= 0; i--) {
            ItemStack s = loads().get(i).stack;
            int took = take(s, s.getCount());
            if (took == 0) continue;
            s.shrink(took);
            if (s.isEmpty()) loads().remove(i);
            changed();
        }
    }

    /** Busca pecas em baus e maquinas dos dois lados. */
    private void fetch() {
        for (Direction d : new Direction[]{facing().getClockWise(), facing().getCounterClockWise()}) {
            BlockPos at = worldPosition.relative(d);
            var be = level.isLoaded(at) ? level.getBlockEntity(at) : null;
            if (be == null || be instanceof ConveyorBlockEntity) continue;
            var h = be.getCapability(net.minecraftforge.common.capabilities.ForgeCapabilities.ITEM_HANDLER, d.getOpposite()).orElse(null);
            if (h == null) continue;
            for (int i = 0; i < h.getSlots(); i++) {
                ItemStack s = h.extractItem(i, PULL, true);
                int fits = room(s, s.getCount());
                if (fits == 0) continue;
                take(s, h.extractItem(i, fits, false).getCount());
                changed();
                return;
            }
        }
    }

    private int room(ItemStack s, int n) {
        if (s.isEmpty() || !LineRecipes.isPart(s) || !job.isEmpty() && !ItemStack.isSameItem(s, job)) return 0;
        return Math.min(n, 64 - parts);
    }

    private int take(ItemStack s, int n) {
        int k = room(s, n);
        if (k > 0) {
            if (job.isEmpty()) job = s.copyWithCount(1);
            parts += k;
        }
        return k;
    }

    public int drones() { return drones; }

    public boolean addDrone() {
        if (drones >= MAX_DRONES) return false;
        drones++;
        changed();
        return true;
    }

    /** Agachado de mao vazia: tira um drone extra; sem extras, esvazia o estoque para trocar de etapa. */
    public ItemStack takeBack() {
        if (drones > MIN_DRONES) {
            drones--;
            changed();
            return new ItemStack(com.modtek.core.ModItems.ASSEMBLY_DRONE.get());
        }
        ItemStack out = job.isEmpty() ? ItemStack.EMPTY : job.copyWithCount(parts);
        job = ItemStack.EMPTY;
        parts = 0;
        changed();
        return out;
    }

    public Component benchState() {
        return job.isEmpty() ? Component.translatable("message.modtek.bench.empty", drones)
                : Component.translatable("message.modtek.bench.state", job.getHoverName(), parts, drones);
    }

    public void dropInside() {
        if (level != null && !job.isEmpty() && parts > 0) Block.popResource(level, worldPosition, job.copyWithCount(parts));
        for (int i = MIN_DRONES; i < drones; i++) Block.popResource(level, worldPosition, new ItemStack(com.modtek.core.ModItems.ASSEMBLY_DRONE.get()));
        parts = 0;
        drones = MIN_DRONES;
        if (!held.isEmpty()) Block.popResource(level, worldPosition, held);
        if (!done.isEmpty()) Block.popResource(level, worldPosition, done);
        held = done = ItemStack.EMPTY;
    }

    // ------------------------------------------------------------------ ajustes na mao
    public Component mark(ItemStack s) {
        if (marks.stream().noneMatch(m -> ItemStack.isSameItem(m, s))) {
            if (marks.size() >= MARKS) marks.remove(0);
            marks.add(s.copyWithCount(1));
            changed();
        }
        return marked();
    }

    public Component clearMarks() {
        marks.clear();
        changed();
        return marked();
    }

    public Component marked() {
        if (marks.isEmpty()) return Component.translatable("message.modtek.filter.empty");
        var names = Component.empty();
        for (int i = 0; i < marks.size(); i++) names.append(i == 0 ? "" : ", ").append(marks.get(i).getHoverName());
        return Component.translatable("message.modtek.filter.list", names);
    }

    public Component nextCut() {
        cut = (cut + 1) % ShapingKind.ARC.profiles.length;
        changed();
        return Component.translatable("message.modtek.saw.cut", Component.translatable("gui.modtek.profile." + ShapingKind.ARC.id + "." + ShapingKind.ARC.profiles[cut]));
    }

    private void setColumn(boolean value) {
        down = value;
        changed();
        for (int dy : new int[]{1, -1}) {
            BlockPos p = worldPosition.above(dy);
            for (LogisticsBlockEntity n = part(p, LogisticsPiece.LIFT); n != null; n = part(p = p.above(dy), LogisticsPiece.LIFT)) {
                n.down = value;
                n.changed();
            }
        }
    }

    public Component toggleLift() {
        setColumn(!down);
        return Component.translatable(down ? "message.modtek.lift.down" : "message.modtek.lift.up");
    }

    /** Um trecho novo segue o sentido da coluna em que entrou. */
    public void joinColumn() {
        LogisticsBlockEntity n = part(worldPosition.below(), LogisticsPiece.LIFT);
        if (n == null) n = part(worldPosition.above(), LogisticsPiece.LIFT);
        if (n != null) setColumn(n.down);
    }

    // ------------------------------------------------------------------ guardar
    @Override
    protected void saveAdditional(CompoundTag t) {
        super.saveAdditional(t);
        t.putInt("Next", next);
        t.putInt("Cut", cut);
        t.put("Job", job.save(new CompoundTag()));
        t.putInt("Parts", parts);
        t.putInt("Drones", drones);
        t.putBoolean("Down", down);
        t.putBoolean("Busy", busy);
        t.put("Held", held.save(new CompoundTag()));
        t.put("Done", done.save(new CompoundTag()));
        ListTag l = new ListTag();
        for (ItemStack m : marks) l.add(m.save(new CompoundTag()));
        t.put("Marks", l);
    }

    @Override
    public void load(CompoundTag t) {
        super.load(t);
        next = Math.floorMod(t.getInt("Next"), 3);
        cut = Math.max(0, t.getInt("Cut"));
        job = ItemStack.of(t.getCompound("Job"));
        parts = Math.max(0, t.getInt("Parts"));
        drones = Math.max(MIN_DRONES, Math.min(MAX_DRONES, t.getInt("Drones")));
        down = t.getBoolean("Down");
        busy = t.getBoolean("Busy");
        held = ItemStack.of(t.getCompound("Held"));
        done = ItemStack.of(t.getCompound("Done"));
        marks.clear();
        for (Tag x : t.getList("Marks", Tag.TAG_COMPOUND)) marks.add(ItemStack.of((CompoundTag) x));
    }

    public ItemStack shownHeld() { return held.isEmpty() ? done : held; }

    @Override
    public AABB getRenderBoundingBox() {
        return new AABB(worldPosition).inflate(SPAN + 1, 1, SPAN + 1);
    }
}
