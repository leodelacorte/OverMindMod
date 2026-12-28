package com.modtek.robotics;

import com.modtek.core.ModBlocks;
import com.modtek.core.machine.Protection;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.Tags;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

/**
 * "Minere diamantes": o corpo desce em escada ate a camada do minerio, abre tuneis e cava o que o sensor achar, sem
 * adivinhar nada de longe. Mata os monstros que consegue; de lava, chefes e pouca vida ele foge. Cada passo fica na
 * trilha, e por ela o corpo volta ao ponto de partida. So cava terreno natural: construcao fica em paz.
 */
public final class MineJob {
    public enum Ore {
        DIAMOND(-52, 8, 1, Level.OVERWORLD, s -> s.is(BlockTags.DIAMOND_ORES), () -> Items.DIAMOND),
        IRON(15, 32, 1, Level.OVERWORLD, s -> s.is(BlockTags.IRON_ORES), () -> Items.RAW_IRON),
        GOLD(-16, 16, 1, Level.OVERWORLD, s -> s.is(BlockTags.GOLD_ORES), () -> Items.RAW_GOLD),
        COAL(45, 32, 1, Level.OVERWORLD, s -> s.is(BlockTags.COAL_ORES), () -> Items.COAL),
        COPPER(48, 32, 1, Level.OVERWORLD, s -> s.is(BlockTags.COPPER_ORES), () -> Items.RAW_COPPER),
        REDSTONE(-52, 32, 1, Level.OVERWORLD, s -> s.is(BlockTags.REDSTONE_ORES), () -> Items.REDSTONE),
        LAPIS(0, 32, 1, Level.OVERWORLD, s -> s.is(BlockTags.LAPIS_ORES), () -> Items.LAPIS_LAZULI),
        TIN(40, 32, 1, Level.OVERWORLD, s -> s.is(ModBlocks.TIN_ORE.get()), () -> ModBlocks.TIN_ORE.get().asItem()),
        ZINC(40, 32, 1, Level.OVERWORLD, s -> s.is(ModBlocks.ZINC_ORE.get()), () -> ModBlocks.ZINC_ORE.get().asItem()),
        TITANIUM(-35, 16, 1, Level.OVERWORLD, s -> s.is(ModBlocks.DEEPSLATE_TITANIUM_ORE.get()), () -> ModBlocks.DEEPSLATE_TITANIUM_ORE.get().asItem()),
        QUARTZ(40, 32, 1, Level.NETHER, s -> s.is(Blocks.NETHER_QUARTZ_ORE), () -> Items.QUARTZ),
        DEBRIS(15, 4, 3, Level.NETHER, s -> s.is(Blocks.ANCIENT_DEBRIS), () -> Items.ANCIENT_DEBRIS);

        /** Camada onde vale procurar, quantidade padrao do pedido e versao minima da IA. */
        public final int layer, amount, version;
        public final net.minecraft.resources.ResourceKey<Level> dimension;
        private final Predicate<BlockState> block;
        private final java.util.function.Supplier<Item> icon;

        Ore(int layer, int amount, int version, net.minecraft.resources.ResourceKey<Level> dimension, Predicate<BlockState> block, java.util.function.Supplier<Item> icon) {
            this.layer = layer;
            this.amount = amount;
            this.version = version;
            this.dimension = dimension;
            this.block = block;
            this.icon = icon;
        }

        public boolean is(BlockState s) { return block.test(s); }

        public ItemStack icon() { return new ItemStack(icon.get()); }

        public Component label() { return Component.translatable("ai.modtek.job.ore." + name().toLowerCase(java.util.Locale.ROOT)); }
    }

    public enum Phase { SEARCH, FLEE, RETURN, DONE }

    /** O que da para fazer com uma casa do caminho. */
    private enum Path { FREE, DIGGING, DANGER, BLOCKED }

    private static final int TUNNEL = 48, MAX_TICKS = 20 * 60 * 25, MAX_TRAIL = 1_500;

    public final Ore ore;
    public final int wanted;
    private int got, ticks, targetY;
    private Phase phase = Phase.SEARCH;
    private String end = "";
    private Direction dir;
    private int leg, legIndex, fails, filler = 16, fleeSteps, stuck, scanIn, warnIn, fightTicks;
    private final List<BlockPos> trail = new ArrayList<>();
    private final Set<BlockPos> skip = new HashSet<>();
    private final Set<Integer> ignoredMobs = new HashSet<>();
    @Nullable
    private BlockPos target, next, digging;
    private float progress;

    public MineJob(Ore ore, int wanted, BlockPos start, Direction dir, int minBuild) {
        this.ore = ore;
        this.wanted = Math.max(1, Math.min(256, wanted));
        this.dir = dir.getAxis().isHorizontal() ? dir : Direction.NORTH;
        this.targetY = Math.min(start.getY(), Math.max(minBuild + 10, ore.layer));
        trail.add(start.immutable());
    }

    public int got() { return got; }
    public Phase phase() { return phase; }
    public boolean done() { return phase == Phase.DONE; }
    /** Motivo do fim: got, full, energy, time, hurt, danger, blocked, stopped. */
    public String end() { return end; }
    public int layer() { return targetY; }

    /** Camada de trabalho trocada (testes e mundos de altura diferente). */
    public void layer(int y) { targetY = y; }

    /** Para de procurar e volta para casa. */
    public void finish(String why) {
        if (phase == Phase.RETURN || phase == Phase.DONE) return;
        end = why;
        phase = Phase.RETURN;
        next = target = digging = null;
    }

    // ------------------------------------------------------------------ um tick
    /** Chamado todo tick enquanto o corpo tem energia. */
    public void tick(AiAndroidEntity bot, ServerLevel level) {
        if (phase == Phase.DONE) return;
        ticks++;
        if (warnIn > 0) warnIn--;
        LivingEntity foe = ticks % 5 == 0 || fightTicks > 0 ? threat(bot, level) : null;
        if (phase != Phase.RETURN) {
            if (bot.getHealth() < bot.getMaxHealth() * .3f) flee(bot, "hurt", null);
            else if (foe != null && unbeatable(foe)) flee(bot, "danger", foe.getName());
            else if (ticks > MAX_TICKS || trail.size() > MAX_TRAIL) finish("time");
            else if (bot.energy() < 6_000 + trail.size() * 12) finish("energy");
            else if (full(bot)) finish("full");
        }
        if (phase == Phase.SEARCH && ticks % 5 == 0 && lavaNear(bot, level)) {
            say(bot, "lava", null);
            escape(6);
        }
        if (foe != null && phase != Phase.FLEE && !unbeatable(foe) && bot.getHealth() >= bot.getMaxHealth() * .3f && fight(bot, foe)) return;
        fightTicks = 0;
        switch (phase) {
            case SEARCH -> search(bot, level);
            case FLEE -> {
                if (fleeSteps <= 0 || trail.size() < 2) {
                    phase = end.isEmpty() ? Phase.SEARCH : Phase.RETURN;
                    turn();
                } else if (back(bot, level)) fleeSteps--;
            }
            case RETURN -> {
                if (trail.size() < 2) phase = Phase.DONE;
                else back(bot, level);
            }
            default -> { }
        }
    }

    // ------------------------------------------------------------------ perigo
    /** Foge e desiste do trabalho. */
    private void flee(AiAndroidEntity bot, String why, @Nullable Component who) {
        say(bot, why, who);
        finish(why);
    }

    /** Recua alguns passos e tenta outro rumo. */
    private void escape(int steps) {
        phase = Phase.FLEE;
        fleeSteps = steps;
        if (target != null) skip.add(target);
        next = target = digging = null;
        fails++;
        if (fails > 12) finish("blocked");
    }

    private void say(AiAndroidEntity bot, String what, @Nullable Component arg) {
        if (warnIn > 0) return;
        warnIn = 100;
        bot.tellOwner(arg == null ? Component.translatable("ai.modtek.job." + what) : Component.translatable("ai.modtek.job." + what, arg));
    }

    private static boolean unbeatable(LivingEntity e) { return e.getMaxHealth() > 100; }

    private boolean lavaNear(AiAndroidEntity bot, ServerLevel level) {
        BlockPos c = bot.blockPosition();
        for (BlockPos p : BlockPos.betweenClosed(c.offset(-1, -1, -1), c.offset(1, 2, 1))) if (level.getFluidState(p).is(FluidTags.LAVA)) return true;
        return false;
    }

    /** O monstro mais perto que o corpo ve. Quem nao esta bravo (Enderman, Piglin) fica em paz. */
    @Nullable
    private LivingEntity threat(AiAndroidEntity bot, ServerLevel level) {
        LivingEntity best = null;
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(bot.blockPosition()).inflate(8, 4, 8), x -> x instanceof Enemy && x.isAlive())) {
            if (ignoredMobs.contains(e.getId()) || e instanceof NeutralMob && ((Mob) e).getTarget() != bot || !bot.hasLineOfSight(e)) continue;
            if (e instanceof net.minecraft.world.entity.FlyingMob || Math.abs(e.getY() - bot.getY()) > 3) continue;              // Ghast, ou em outro andar
            if (e instanceof Mob m && m.getTarget() == null) m.setTarget(bot);                       // ele tambem viu o corpo
            if (best == null || e.distanceToSqr(bot) < best.distanceToSqr(bot)) best = e;
        }
        return best;
    }

    private boolean fight(AiAndroidEntity bot, LivingEntity foe) {
        if (++fightTicks > 400) {                                                                // nao alcanca: segue o trabalho
            ignoredMobs.add(foe.getId());
            fightTicks = 0;
            bot.getNavigation().stop();
            return false;
        }
        say(bot, "fight", foe.getName());
        next = null;
        stuck = 0;
        bot.getLookControl().setLookAt(foe, 60f, 60f);
        boolean boom = foe instanceof Creeper c && c.getSwellDir() > 0 && c.getHealth() > bot.strike();
        double d = bot.distanceToSqr(foe);
        if (boom && d < 5 * 5) {                                                                 // vai explodir: abre distancia
            Vec3 away = bot.position().subtract(foe.position()).multiply(1, 0, 1).normalize().scale(.28);
            bot.getNavigation().stop();
            if (safe(bot, away.scale(4))) bot.setDeltaMovement(away.x, bot.getDeltaMovement().y, away.z);
        } else if (d > 2.7 * 2.7) {
            if (ticks % 10 == 0 && !bot.getNavigation().moveTo(foe, 1.3)) fightTicks += 40;
        } else bot.attack(foe);
        return true;
    }

    /** Ha chao firme, sem lava, a esta distancia? */
    private static boolean safe(AiAndroidEntity bot, Vec3 step) {
        BlockPos p = BlockPos.containing(bot.position().add(step)).below();
        return !bot.level().getBlockState(p).getCollisionShape(bot.level(), p).isEmpty() && bot.level().getFluidState(p.above()).isEmpty();
    }

    // ------------------------------------------------------------------ procurar
    private boolean full(AiAndroidEntity bot) {
        for (int i = 0; i < bot.backpack().getContainerSize(); i++) if (bot.backpack().getItem(i).isEmpty()) return false;
        return true;
    }

    private void search(AiAndroidEntity bot, ServerLevel level) {
        if (next != null) {
            if (walk(bot, next)) {
                trail.add(next);
                next = null;
                fails = Math.max(0, fails - (trail.size() % 4 == 0 ? 1 : 0));
            } else if (stuck > 60) {
                next = null;
                stuck = 0;
                turn();
            }
            return;
        }
        BlockPos at = trail.get(trail.size() - 1);
        if (bot.distanceToSqr(Vec3.atBottomCenterOf(at)) > 1.2 && !rejoin(bot, at)) {                // saiu do rumo (briga, queda): volta para a trilha
            if (stuck > 60) reset(bot, at);
            return;
        }
        if (--scanIn <= 0) {
            scanIn = 15;
            target = nearest(bot, level, at);
        }
        if (target != null) {
            if (!ore.is(level.getBlockState(target))) {
                target = null;
                scanIn = 0;
                return;
            }
            if (Vec3.atCenterOf(target).distanceTo(Vec3.atBottomCenterOf(at).add(0, 1, 0)) <= 2.6) {
                Path p = dig(bot, level, target);
                if (p == Path.DANGER) say(bot, "lava", null);
                if (p == Path.DANGER || p == Path.BLOCKED) skip.add(target);
                if (p != Path.DIGGING) {
                    target = null;
                    scanIn = 0;
                }
                return;
            }
        }
        BlockPos to = target != null ? toward(at, target) : at.getY() > targetY && fails % 2 == 0 ? at.relative(dir).below() : at.relative(dir);
        boolean outside = target == null && at.getY() <= targetY && level.canSeeSky(to) && !level.canSeeSky(at);   // o tunel saiu a ceu aberto: volta para dentro
        switch (outside ? Path.BLOCKED : open(bot, level, at, to)) {
            case FREE -> {
                next = to;
                stuck = 0;
                if (target == null && at.getY() <= targetY && ++leg >= (legIndex % 2 == 0 ? TUNNEL : 2 * sensor(bot) + 1)) {
                    dir = legIndex % 4 < 2 ? dir.getClockWise() : dir.getCounterClockWise();       // vai e volta em faixas
                    legIndex++;
                    leg = 0;
                }
            }
            case DANGER -> {
                say(bot, "lava", null);
                escape(4);
            }
            case BLOCKED -> {
                if (target != null) {
                    skip.add(target);
                    target = null;
                } else if (++fails > 12) finish("blocked");
                else if (fails % 4 == 0 && trail.size() > 2) escape(5);
                else turn();
            }
            default -> { }
        }
    }

    /** De longe, vai pelo caminho seguro; de perto, em linha reta. */
    private boolean rejoin(AiAndroidEntity bot, BlockPos at) {
        if (bot.distanceToSqr(Vec3.atBottomCenterOf(at)) < 2.5) return walk(bot, at);
        stuck++;
        if (stuck % 10 == 1) bot.getNavigation().moveTo(at.getX() + .5, at.getY(), at.getZ() + .5, 1.2);
        return false;
    }

    private void turn() {
        dir = dir.getClockWise();
        leg = 0;
    }

    /** Alcance do sensor: a versao da IA enxerga mais longe na pedra. */
    private static int sensor(AiAndroidEntity bot) { return 2 + bot.aiVersion(); }

    @Nullable
    private BlockPos nearest(AiAndroidEntity bot, ServerLevel level, BlockPos at) {
        int r = sensor(bot);
        BlockPos best = null;
        for (BlockPos p : BlockPos.betweenClosed(at.offset(-r, -r, -r), at.offset(r, r + 1, r)))
            if (ore.is(level.getBlockState(p)) && !skip.contains(p) && (best == null || p.distSqr(at) < best.distSqr(at))) best = p.immutable();
        return best;
    }

    /** Proximo passo rumo ao minerio: anda para ele subindo ou descendo um degrau por vez. */
    private BlockPos toward(BlockPos at, BlockPos to) {
        int dx = to.getX() - at.getX(), dy = to.getY() - at.getY(), dz = to.getZ() - at.getZ();
        Direction d = Math.abs(dx) >= Math.abs(dz) && dx != 0 ? dx > 0 ? Direction.EAST : Direction.WEST : dz != 0 ? dz > 0 ? Direction.SOUTH : Direction.NORTH : dir;
        BlockPos p = at.relative(d);
        return dy < 0 ? p.below() : dy > 2 ? p.above() : p;
    }

    // ------------------------------------------------------------------ cavar
    /** Abre espaco para o corpo passar de {@code at} para {@code to} (vizinha, ate 1 degrau) e garante o chao. */
    private Path open(AiAndroidEntity bot, ServerLevel level, BlockPos at, BlockPos to) {
        int step = to.getY() - at.getY();
        List<BlockPos> cells = new ArrayList<>(List.of(to.above(), to));
        if (step < 0) cells.add(0, to.above(2));
        if (step > 0) cells.add(0, at.above(2));
        for (BlockPos c : cells) {
            BlockState s = level.getBlockState(c);
            if (level.getFluidState(c).is(FluidTags.LAVA)) return Path.DANGER;
            if (s.getCollisionShape(level, c).isEmpty()) {
                if (lavaBeside(level, c)) return Path.DANGER;
                continue;
            }
            return dig(bot, level, c);
        }
        BlockPos floor = to.below();
        if (level.getFluidState(floor).is(FluidTags.LAVA) || lavaBeside(level, floor)) return Path.DANGER;
        if (level.getBlockState(floor).getCollisionShape(level, floor).isEmpty()) {                // caverna: faz ponte com a pedra que tirou
            if (filler <= 0 || !level.getBlockState(floor).canBeReplaced() || !Protection.canPlace(level, floor, bot.ownerUuid())) return Path.BLOCKED;
            level.setBlockAndUpdate(floor, Blocks.COBBLESTONE.defaultBlockState());
            filler--;
            return Path.DIGGING;
        }
        return Path.FREE;
    }

    private static boolean lavaBeside(ServerLevel level, BlockPos p) {
        for (Direction d : Direction.values()) if (level.getFluidState(p.relative(d)).is(FluidTags.LAVA)) return true;
        return false;
    }

    /** Terreno que a natureza fez. Tabua, pedregulho, vidro, maquina ou bau: construcao de alguem. */
    static boolean natural(BlockState s) {
        return !s.hasBlockEntity() && (s.is(BlockTags.BASE_STONE_OVERWORLD) || s.is(BlockTags.BASE_STONE_NETHER) || s.is(BlockTags.DIRT) || s.is(BlockTags.SAND)
                || s.is(BlockTags.TERRACOTTA) || s.is(BlockTags.LEAVES) || s.is(BlockTags.ICE) || s.is(BlockTags.SNOW) || s.is(BlockTags.NYLIUM) || s.is(Tags.Blocks.ORES)
                || s.is(Tags.Blocks.GRAVEL) || s.is(Tags.Blocks.SANDSTONE) || s.is(ModBlocks.TIN_ORE.get()) || s.is(ModBlocks.ZINC_ORE.get()) || s.is(ModBlocks.DEEPSLATE_TITANIUM_ORE.get())
                || s.is(Blocks.CLAY) || s.is(Blocks.CALCITE) || s.is(Blocks.SMOOTH_BASALT) || s.is(Blocks.DRIPSTONE_BLOCK) || s.is(Blocks.POINTED_DRIPSTONE)
                || s.is(Blocks.MAGMA_BLOCK) || s.is(Blocks.SOUL_SAND) || s.is(Blocks.SOUL_SOIL) || s.is(Blocks.INFESTED_STONE) || s.is(Blocks.INFESTED_DEEPSLATE));
    }

    private static ItemStack tool(AiAndroidEntity bot) { return new ItemStack(bot.aiVersion() >= 3 ? Items.DIAMOND_PICKAXE : Items.IRON_PICKAXE); }

    private Path dig(AiAndroidEntity bot, ServerLevel level, BlockPos p) {
        BlockState s = level.getBlockState(p);
        if (s.getDestroySpeed(level, p) < 0 || !natural(s)) return Path.BLOCKED;
        if (lavaBeside(level, p)) return Path.DANGER;
        ItemStack tool = tool(bot);
        if (ore.is(s) && s.requiresCorrectToolForDrops() && !tool.isCorrectToolForDrops(s)) return Path.BLOCKED;
        if (!p.equals(digging)) {
            digging = p.immutable();
            progress = 0;
        }
        bot.getNavigation().stop();
        Vec3 c = Vec3.atCenterOf(p);
        bot.getLookControl().setLookAt(c.x, c.y, c.z, 60f, 60f);
        progress += (4 + 2 * bot.aiVersion()) * bot.workSpeed() * (ore.is(s) ? com.modtek.surgery.BodyMind.oreSpeed(bot, ore) : 1) / (30f * Math.max(.1f, s.getDestroySpeed(level, p)));
        if (ticks % 5 == 0) {
            bot.swing(InteractionHand.MAIN_HAND);
            level.playSound(null, p, s.getSoundType().getHitSound(), net.minecraft.sounds.SoundSource.NEUTRAL, .35f, .8f);
        }
        if (progress < 1) {
            level.destroyBlockProgress(bot.getId(), p, (int) (progress * 10));
            return Path.DIGGING;
        }
        level.destroyBlockProgress(bot.getId(), p, -1);
        digging = null;
        if (!Protection.canBreak(level, p, s, bot.ownerUuid())) return Path.BLOCKED;
        boolean found = ore.is(s), ores = found || s.is(Tags.Blocks.ORES);
        List<ItemStack> drops = ores ? Block.getDrops(s, level, p, null, bot, tool) : List.of();
        level.destroyBlock(p, false, bot);
        bot.spend(found ? 60 : 12);
        if (!ores && (s.is(BlockTags.BASE_STONE_OVERWORLD) || s.is(BlockTags.BASE_STONE_NETHER)) && filler < 64) filler++;
        for (ItemStack d : drops) {
            if (found) got += d.getCount();
            ItemStack rest = bot.addToBackpack(d);
            if (!rest.isEmpty()) bot.spawnAtLocation(rest);
        }
        if (found) {
            bot.learn(3);
            com.modtek.surgery.BodyMind.mined(bot, ore);
            if (got >= wanted) finish("got");
        }
        return phase == Phase.RETURN ? Path.FREE : Path.DIGGING;
    }

    // ------------------------------------------------------------------ andar
    /** Um passo em linha reta ate o centro da casa. Verdadeiro ao chegar. */
    private boolean walk(AiAndroidEntity bot, BlockPos to) {
        Vec3 c = Vec3.atBottomCenterOf(to);
        double dx = c.x - bot.getX(), dz = c.z - bot.getZ(), d = Math.sqrt(dx * dx + dz * dz);
        bot.getNavigation().stop();
        if (d < .22 && Math.abs(bot.getY() - c.y) < .6) {
            bot.setDeltaMovement(0, bot.getDeltaMovement().y, 0);
            stuck = 0;
            return true;
        }
        stuck++;
        double v = Math.min(d, .19 * bot.personality().moveSpeedMultiplier());
        if (d > 1e-3) {
            bot.setDeltaMovement(dx / d * v, bot.getDeltaMovement().y, dz / d * v);
            bot.setYRot((float) Math.toDegrees(Math.atan2(-dx, dz)));
            bot.yBodyRot = bot.getYRot();
            if (digging == null) bot.setYHeadRot(bot.getYRot());
        }
        if (to.getY() > bot.getY() + .5 && bot.onGround() && bot.horizontalCollision) bot.getJumpControl().jump();
        return false;
    }

    /** Travado (cascalho, buraco, explosao): aparece na casa certa da propria trilha. */
    private void reset(AiAndroidEntity bot, BlockPos to) {
        bot.teleportTo(to.getX() + .5, to.getY(), to.getZ() + .5);
        bot.setDeltaMovement(Vec3.ZERO);
        stuck = 0;
    }

    /** Volta uma casa pela trilha. Verdadeiro ao chegar nela. */
    private boolean back(AiAndroidEntity bot, ServerLevel level) {
        BlockPos to = trail.get(trail.size() - 2);
        if (walk(bot, to)) {
            trail.remove(trail.size() - 1);
            return true;
        }
        if (stuck > 30) for (BlockPos p : new BlockPos[]{to.above(), to}) if (!level.getBlockState(p).getCollisionShape(level, p).isEmpty() && natural(level.getBlockState(p))) {
            dig(bot, level, p);                                                                 // cascalho caiu no caminho
            if (stuck < 200) return false;
        }
        if (stuck > 60) reset(bot, to);
        return false;
    }

    // ------------------------------------------------------------------ salvar
    public CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putString("Ore", ore.name());
        t.putInt("Wanted", wanted);
        t.putInt("Got", got);
        t.putInt("Ticks", ticks);
        t.putInt("Layer", targetY);
        t.putString("Phase", phase.name());
        t.putString("End", end);
        t.putInt("Dir", dir.get2DDataValue());
        t.putInt("Leg", leg);
        t.putInt("LegIndex", legIndex);
        t.putInt("Filler", filler);
        t.putLongArray("Trail", trail.stream().mapToLong(BlockPos::asLong).toArray());
        return t;
    }

    @Nullable
    public static MineJob load(CompoundTag t, int minBuild) {
        long[] path = t.getLongArray("Trail");
        if (path.length == 0) return null;
        try {
            MineJob j = new MineJob(Ore.valueOf(t.getString("Ore")), t.getInt("Wanted"), BlockPos.of(path[0]), Direction.from2DDataValue(t.getInt("Dir")), minBuild);
            for (int i = 1; i < path.length; i++) j.trail.add(BlockPos.of(path[i]));
            j.got = t.getInt("Got");
            j.ticks = t.getInt("Ticks");
            j.targetY = t.getInt("Layer");
            j.phase = Phase.valueOf(t.getString("Phase"));
            if (j.phase == Phase.FLEE) j.phase = Phase.SEARCH;
            j.end = t.getString("End");
            j.leg = t.getInt("Leg");
            j.legIndex = t.getInt("LegIndex");
            j.filler = t.getInt("Filler");
            return j;
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
