package com.modtek.robotics;

import com.modtek.ai.PlantScanner;
import com.modtek.ai.builder.AiBlueprintLibrary;
import com.modtek.core.ModConfig;
import com.modtek.core.machine.Protection;
import com.modtek.core.machine.UtilityMachine;
import com.modtek.machines.MonitoredPlant;
import com.modtek.simulation.BuildParts;
import com.modtek.surgery.Rig;
import com.modtek.surgery.RigEffects;
import com.modtek.surgery.RigPowers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Tarefas com fim que a IA faz com o corpo: voltar para casa, limpar a area, colher, fazer a ronda da fabrica e construir.
 * Ele voa ate cada ponto (e anda quando o voo nao passa), larga tudo se ficar machucado ou sem carga, e conta o que fez.
 */
public final class BodyTask {
    public enum Kind {
        HOME, FIGHT, FARM, FACTORY, BUILD;

        public Component label() { return Component.translatable("ai.modtek.task." + name().toLowerCase(java.util.Locale.ROOT)); }
    }

    private static final int MAX_TICKS = 20 * 60 * 15, FARM_RANGE = 16, FIGHT_RANGE = 24, ROUND_RANGE = 48;

    public final Kind kind;
    /** Casa (HOME), centro da area, ou canto da obra. */
    private final BlockPos at;
    /** Planta da obra. */
    private final String plan;
    private final Direction facing;
    private final boolean free;
    private int ticks, index, done, started, mended, idle;
    private String end = "";
    private Component detail = Component.empty();
    private final List<Component> notes = new ArrayList<>();
    private final Set<BlockPos> skip = new HashSet<>();
    @Nullable private List<BlockPos> round;
    @Nullable private BlockPos crop;

    // voo
    private Vec3 aim = Vec3.ZERO;
    private double best;
    private int stuck, turns, climb;
    private boolean walking, lost;

    public BodyTask(Kind kind, BlockPos at, String plan, Direction facing, boolean free) {
        this.kind = kind;
        this.at = at.immutable();
        this.plan = plan;
        this.facing = facing;
        this.free = free;
    }

    public boolean done() { return !end.isEmpty(); }
    public String end() { return end; }
    /** Mortos, colhidos, visitados ou blocos postos. */
    public int count() { return done; }
    public int started() { return started; }
    public int mended() { return mended; }

    public void finish(String why) { if (end.isEmpty()) end = why; }

    /** Andamento, para quem assiste. */
    public Component progress() {
        if (kind == Kind.HOME) return kind.label();
        int total = kind == Kind.BUILD && AiBlueprintLibrary.byId(plan) != null ? AiBlueprintLibrary.byId(plan).blocks().size() : kind == Kind.FACTORY && round != null ? round.size() : 0;
        int now = kind == Kind.BUILD || kind == Kind.FACTORY ? index : done;
        return Component.literal("").append(kind.label()).append(" " + now + (total > 0 ? "/" + total : ""));
    }

    /** O que dizer no fim. */
    public Component report() {
        String k = kind.name().toLowerCase(java.util.Locale.ROOT);
        if (!end.equals("done")) return Component.translatable("ai.modtek.task.end." + end, kind.label(), done, detail);
        var out = switch (kind) {
            case FACTORY -> Component.translatable("ai.modtek.task.done.factory", done, started, mended);
            case BUILD -> Component.translatable("ai.modtek.task.done.build", plan());
            default -> Component.translatable("ai.modtek.task.done." + k, done);
        };
        for (int i = 0; i < Math.min(5, notes.size()); i++) out.append("\n • ").append(notes.get(i));
        return out;
    }

    private Object plan() {
        var bp = AiBlueprintLibrary.byId(plan);
        return bp == null ? plan : bp.displayName();
    }

    // ------------------------------------------------------------------ um tick
    public void tick(AiAndroidEntity bot, ServerLevel level) {
        if (done()) return;
        ticks++;
        if (kind != Kind.HOME && bot.getHealth() < bot.getMaxHealth() * .3f) finish("hurt");
        else if (bot.energy() < 2_500) finish("energy");
        else if (ticks > MAX_TICKS) finish("time");
        if (done()) return;
        switch (kind) {
            case HOME -> home(bot, level);
            case FIGHT -> fight(bot, level);
            case FARM -> farm(bot, level);
            case FACTORY -> factory(bot, level);
            case BUILD -> build(bot, level);
        }
    }

    // ------------------------------------------------------------------ voar
    /** Um passo ate la. Verdadeiro ao chegar. Preso dos dois jeitos (voando e andando): {@code lost}. */
    private boolean go(AiAndroidEntity bot, ServerLevel level, Vec3 to, double near) {
        if (to.distanceToSqr(aim) > .01) {
            aim = to;
            best = 1e9;
            stuck = turns = 0;
            walking = lost = false;
        }
        Vec3 d = to.subtract(bot.position());
        double far = d.length(), flat = Math.sqrt(d.x * d.x + d.z * d.z);
        if (far <= near) {
            bot.setDeltaMovement(bot.getDeltaMovement().scale(.4));
            return true;
        }
        if (far < best - .4) {
            best = far;
            stuck = 0;
        } else if (++stuck > 80) {
            stuck = 0;
            best = 1e9;
            walking = !walking;
            if (++turns >= 4) lost = true;
        }
        if (ticks % 20 == 0) bot.spend(60);
        bot.fallDistance = 0;
        if (walking) {
            bot.setNoGravity(false);
            if (stuck % 20 == 1) bot.getNavigation().moveTo(to.x, to.y, to.z, 1.2);
            return false;
        }
        bot.getNavigation().stop();
        bot.setNoGravity(true);
        double want = to.y, y = bot.getY();
        if (flat > 5 && level.canSeeSky(bot.blockPosition())) for (int i = 0; i <= 12; i += 4)      // por cima do relevo e das casas
            want = Math.max(want, top(level, bot.getX() + d.x / flat * i, bot.getZ() + d.z / flat * i, y) + 2);
        if (bot.horizontalCollision) climb = 12;
        if (climb > 0) {
            climb--;
            want = Math.max(want, y + 3);
        }
        double v = Math.min(flat, flat > 40 ? 1.1 : flat > 12 ? .5 : .28) * (want - y > 3 ? .3 : 1), vy = Mth.clamp((want - y) * .3, -.5, .5);
        bot.setDeltaMovement(flat < .05 ? 0 : d.x / flat * v, vy, flat < .05 ? 0 : d.z / flat * v);
        if (flat > .3) {
            bot.setYRot((float) Math.toDegrees(Math.atan2(-d.x, d.z)));
            bot.yBodyRot = bot.getYRot();
            bot.setYHeadRot(bot.getYRot());
        }
        return false;
    }

    private static double top(ServerLevel level, double x, double z, double y) {
        BlockPos p = BlockPos.containing(x, y, z);
        return level.isLoaded(p) ? level.getHeight(Heightmap.Types.MOTION_BLOCKING, p.getX(), p.getZ()) : y;
    }

    private static Vec3 over(BlockPos p, double up) { return new Vec3(p.getX() + .5, p.getY() + up, p.getZ() + .5); }

    // ------------------------------------------------------------------ casa
    private void home(AiAndroidEntity bot, ServerLevel level) {
        if (go(bot, level, over(at, 0), 1.2)) finish("done");
        else if (lost) finish("near");
    }

    // ------------------------------------------------------------------ luta
    @Nullable private LivingEntity foe;

    private void fight(AiAndroidEntity bot, ServerLevel level) {
        if (foe != null && !foe.isAlive()) {
            if (foe.getLastHurtByMob() == bot || foe.getKillCredit() == bot) done++;
            foe = null;
        }
        if (foe == null || ticks % 20 == 0) foe = target(bot, level);
        if (foe == null) {
            bot.setNoGravity(false);
            if (++idle > 100) finish("done");
            return;
        }
        idle = 0;
        if (foe.getMaxHealth() > 100) {
            detail = foe.getName();
            finish("danger");
            return;
        }
        double d = bot.distanceTo(foe);
        bot.getLookControl().setLookAt(foe, 60f, 60f);
        if (foe instanceof Creeper c && c.getSwellDir() > 0 && c.getHealth() > bot.strike() && d < 6) {     // vai explodir: sobe e se afasta
            Vec3 away = bot.position().subtract(foe.position()).multiply(1, 0, 1).normalize().scale(.4);
            bot.setDeltaMovement(away.x, .3, away.z);
            return;
        }
        int gun = RigEffects.active(bot, Rig.Module.PLASMA);
        if (gun > 0 && d > 4 && ticks % 20 == 0 && bot.hasLineOfSight(foe) && bot.spendMetal(RigPowers.metal(Rig.Module.PLASMA, gun)) && RigEffects.spend(bot, 3_000 * gun)) {
            foe.hurt(bot.damageSources().mobAttack(bot), RigPowers.plasma(gun));
            RigPowers.fx(bot, RigPowers.FX_PLASMA, foe.position().add(0, foe.getBbHeight() * .6, 0));
        }
        if (d > 2.7) {
            if (go(bot, level, foe.position(), 2.2)) return;
            if (lost) {
                skip.add(new BlockPos(foe.getId(), 0, 0));
                foe = null;
            }
        } else {
            bot.setNoGravity(false);
            bot.attack(foe);
        }
    }

    @Nullable
    private LivingEntity target(AiAndroidEntity bot, ServerLevel level) {
        return level.getEntitiesOfClass(LivingEntity.class, new AABB(at).inflate(FIGHT_RANGE, 12, FIGHT_RANGE), x -> x instanceof Enemy && x.isAlive() && !skip.contains(new BlockPos(x.getId(), 0, 0))
                        && !(x instanceof NeutralMob && ((Mob) x).getTarget() == null) && !(x instanceof net.minecraft.world.entity.FlyingMob) && (bot.hasLineOfSight(x) || x.distanceTo(bot) < 8))
                .stream().min(Comparator.comparingDouble(x -> x.distanceToSqr(bot))).orElse(null);
    }

    // ------------------------------------------------------------------ colheita
    private void farm(AiAndroidEntity bot, ServerLevel level) {
        if (crop == null) {
            if (ticks % 5 != 1) return;
            for (BlockPos p : BlockPos.betweenClosed(at.offset(-FARM_RANGE, -4, -FARM_RANGE), at.offset(FARM_RANGE, 4, FARM_RANGE)))
                if (!skip.contains(p) && level.getBlockState(p).getBlock() instanceof CropBlock c && c.isMaxAge(level.getBlockState(p)) && (crop == null || p.distToCenterSqr(bot.position()) < crop.distToCenterSqr(bot.position()))) crop = p.immutable();
            if (crop == null) {
                bot.setNoGravity(false);
                if (bot.pilot() == null) bot.depositToNearbyContainer();
                finish("done");
            }
            return;
        }
        if (lost) {
            skip.add(crop);
            crop = null;
            lost = false;
            return;
        }
        if (!go(bot, level, over(crop, 1.2), 2)) return;
        if (bot.harvest(level, crop)) done++;                                                     // paira por cima: nao pisa na terra arada
        else skip.add(crop);
        crop = null;
    }

    // ------------------------------------------------------------------ ronda
    private void factory(AiAndroidEntity bot, ServerLevel level) {
        if (round == null) {
            round = new ArrayList<>();
            for (PlantScanner.Found f : PlantScanner.scan(level, at, ROUND_RANGE)) round.add(f.pos());
            for (int cx = at.getX() - ROUND_RANGE >> 4; cx <= at.getX() + ROUND_RANGE >> 4; cx++) for (int cz = at.getZ() - ROUND_RANGE >> 4; cz <= at.getZ() + ROUND_RANGE >> 4; cz++) {
                var chunk = level.getChunkSource().getChunkNow(cx, cz);
                if (chunk != null) for (BlockEntity be : chunk.getBlockEntities().values())
                    if (!(be instanceof MonitoredPlant) && !round.contains(be.getBlockPos()) && (be instanceof UtilityMachine || worn(be)) && be.getBlockPos().closerThan(at, ROUND_RANGE)) round.add(be.getBlockPos());
            }
            BlockPos from = bot.blockPosition();                                                  // sempre a mais perto da anterior
            for (int i = 0; i < round.size(); i++) {
                int n = i;
                for (int j = i + 1; j < round.size(); j++) if (round.get(j).distSqr(from) < round.get(n).distSqr(from)) n = j;
                java.util.Collections.swap(round, i, n);
                from = round.get(i);
            }
            if (round.size() > 40) round = new ArrayList<>(round.subList(0, 40));
        }
        if (index >= round.size()) {
            bot.setNoGravity(false);
            finish(round.isEmpty() ? "nothing" : "done");
            return;
        }
        BlockPos p = round.get(index);
        if (!go(bot, level, over(p, 2), 3.2) && !lost) return;
        lost = false;
        if (++idle < 8) {                                                                          // para e olha
            bot.getLookControl().setLookAt(p.getX() + .5, p.getY() + .5, p.getZ() + .5, 60f, 60f);
            return;
        }
        idle = 0;
        index++;
        inspect(bot, level, p);
    }

    private static boolean worn(BlockEntity be) {
        var h = be.getCapability(net.minecraftforge.common.capabilities.ForgeCapabilities.ITEM_HANDLER).orElse(null);
        if (h == null || be instanceof net.minecraft.world.level.block.entity.BaseContainerBlockEntity) return false;
        for (int i = 0; i < h.getSlots(); i++) if (h.getStackInSlot(i).isDamaged()) return true;
        return false;
    }

    private void inspect(AiAndroidEntity bot, ServerLevel level, BlockPos p) {
        BlockEntity be = level.getBlockEntity(p);
        if (be == null) return;
        done++;
        Component name = be.getBlockState().getBlock().getName();
        boolean allowed = Protection.canPlace(level, p, bot.ownerUuid());
        if (allowed && be instanceof MonitoredPlant | be instanceof UtilityMachine) com.modtek.surgery.Docking.help(be, .05f * bot.aiVersion(), 1200);   // por onde ele passa rende mais por um minuto
        if (allowed && RigPowers.mendInside(bot, be, Math.max(1, RigEffects.active(bot, Rig.Module.WELDER)))) {
            mended++;
            RigPowers.fx(bot, RigPowers.FX_WELD, Vec3.atCenterOf(p));
        }
        if (be instanceof MonitoredPlant m) {
            if (allowed && m.plantControllable() && !m.plantRunning()) {
                m.plantSetRunning(true);
                started++;
            }
            String issue = m.plantIssue();
            if (!issue.isEmpty() && !issue.equals("off")) notes.add(Component.literal("").append(name).append(": ").append(Component.translatable("ai.modtek.cause." + issue)));
        } else if (be instanceof UtilityMachine u) switch (u.status()) {
            case NO_POWER, FULL, MISSING, BLOCKED, PROTECTED, NO_RAM, NO_INPUT ->
                    notes.add(Component.literal("").append(name).append(": ").append(Component.translatable("gui.modtek.machine.status." + u.status().name().toLowerCase(java.util.Locale.ROOT))));
            default -> { }
        }
    }

    // ------------------------------------------------------------------ obra
    /** De onde sai o material: quem esta dentro do corpo, ou o dono por perto; e sempre a mochila do corpo. */
    @Nullable
    private static Player supplier(AiAndroidEntity bot) {
        Player p = bot.level().getPlayerByUUID(bot.pilot() != null ? bot.pilot() : bot.ownerUuid() != null ? bot.ownerUuid() : bot.getUUID());
        return p != null && (bot.pilot() != null || p.distanceTo(bot) < 32) ? p : null;
    }

    /** O que falta para a obra inteira, e null se algo que nao e terreno esta no lugar. */
    @Nullable
    public static Map<Item, Integer> missing(ServerLevel level, AiBlueprintLibrary.Blueprint bp, BlockPos at, Direction facing, List<ItemStack> have) {
        Map<Item, Integer> need = new LinkedHashMap<>();
        for (AiBlueprintLibrary.Placement pl : bp.blocks()) {
            BlockPos p = at.offset(AiBlueprintLibrary.rotateOffset(pl.offset(), facing));
            BlockState want = AiBlueprintLibrary.rotateState(pl.state(), facing), cur = level.getBlockState(p);
            if (cur.equals(want) || want.isAir() && cur.isAir()) continue;
            if (!DroneDockBlockEntity.replaceable(level, p, cur)) return null;
            ItemStack cost = BuildParts.cost(want);
            if (!cost.isEmpty() && !want.liquid()) need.merge(cost.getItem(), cost.getCount(), Integer::sum);
        }
        for (ItemStack s : have) if (!s.isEmpty() && !s.hasTag()) need.computeIfPresent(s.getItem(), (i, n) -> n > s.getCount() ? n - s.getCount() : null);
        return need;
    }

    private void build(AiAndroidEntity bot, ServerLevel level) {
        var bp = AiBlueprintLibrary.byId(plan);
        if (bp == null || index >= bp.blocks().size()) {
            bot.setNoGravity(false);
            finish("done");
            return;
        }
        var pl = bp.blocks().get(index);
        BlockPos p = at.offset(AiBlueprintLibrary.rotateOffset(pl.offset(), facing));
        BlockState want = AiBlueprintLibrary.rotateState(pl.state(), facing), cur = level.getBlockState(p);
        if (cur.equals(want) || want.isAir() && cur.isAir()) {
            index++;
            return;
        }
        boolean there = go(bot, level, over(p, 2.5), 5);
        bot.getLookControl().setLookAt(p.getX() + .5, p.getY() + .5, p.getZ() + .5, 60f, 60f);
        if (!there && !lost || ticks % Math.max(1, 5 - bot.aiVersion()) != 0) return;
        if (lost || !DroneDockBlockEntity.replaceable(level, p, cur) || !Protection.canPlace(level, p, bot.ownerUuid())) {
            detail = Component.literal(p.toShortString());
            finish("blocked");
            return;
        }
        ItemStack cost = BuildParts.cost(want);
        if (!free && !cost.isEmpty() && !want.liquid() && !take(bot, cost)) {
            detail = cost.getHoverName();
            finish("missing");
            return;
        }
        level.setBlock(p, want, Block.UPDATE_ALL);
        bot.setEnergy(bot.energy() - ModConfig.BUILD_FE.get() / 5);
        if (done++ % 3 == 0) RigPowers.fx(bot, RigPowers.FX_WELD, Vec3.atCenterOf(p));
        com.modtek.core.ModSounds.play(level, p, "build.place", .3f, 1f);
        index++;
    }

    private static boolean take(AiAndroidEntity bot, ItemStack need) {
        List<ItemStack> from = new ArrayList<>();
        for (int i = 0; i < bot.backpack().getContainerSize(); i++) from.add(bot.backpack().getItem(i));
        Player p = supplier(bot);
        if (p != null) from.addAll(p.getInventory().items);
        int left = need.getCount();
        for (ItemStack s : from) if (s.is(need.getItem()) && !s.hasTag()) left -= s.getCount();
        if (left > 0) return false;
        left = need.getCount();
        for (ItemStack s : from) if (left > 0 && s.is(need.getItem()) && !s.hasTag()) {
            int n = Math.min(left, s.getCount());
            s.shrink(n);
            left -= n;
        }
        return true;
    }

    // ------------------------------------------------------------------ salvar
    public CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putString("Kind", kind.name());
        t.putLong("At", at.asLong());
        t.putString("Plan", plan);
        t.putInt("Facing", facing.get2DDataValue());
        t.putBoolean("Free", free);
        t.putInt("Ticks", ticks);
        t.putInt("Done", done);
        t.putInt("Index", kind == Kind.BUILD ? index : 0);
        return t;
    }

    @Nullable
    public static BodyTask load(CompoundTag t) {
        try {
            BodyTask b = new BodyTask(Kind.valueOf(t.getString("Kind")), BlockPos.of(t.getLong("At")), t.getString("Plan"), Direction.from2DDataValue(t.getInt("Facing")), t.getBoolean("Free"));
            b.ticks = t.getInt("Ticks");
            b.done = t.getInt("Done");
            b.index = t.getInt("Index");
            return b;
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    /** Onde fica a casa deste jogador nesta dimensao: a base marcada pelo Retorno a Base, ou a cama. */
    @Nullable
    public static BlockPos home(ServerPlayer p) {
        CompoundTag h = p.getPersistentData().getCompound(RigPowers.HOME);
        if (h.getString("Dim").equals(p.level().dimension().location().toString())) return BlockPos.containing(h.getDouble("X"), h.getDouble("Y"), h.getDouble("Z"));
        return p.getRespawnPosition() != null && p.getRespawnDimension().equals(p.level().dimension()) ? p.getRespawnPosition().above() : null;
    }
}
