package com.modtek.ai;

import com.modtek.ModTek;
import com.modtek.core.ModNetwork;
import com.modtek.core.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.Tags;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingChangeTargetEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * O poder de cada chip. A IA junta Foco sozinha enquanto esta online (mais rapido a cada versao) e gasta tudo de uma vez:
 * Analista mostra minerios, Engenheiro conserta, Sentinela ataca, Caotico domina monstros, Companheiro traz voce para casa.
 */
@Mod.EventBusSubscriber(modid = ModTek.MOD_ID)
public final class AiPower {
    public static final int FULL = 1000;
    private static final int MAX_HITS = 64;
    /** Monstro dominado -> tick em que volta ao normal. */
    private static final Map<Mob, Long> HACKED = new HashMap<>();

    private AiPower() {}

    /** Foco por segundo: v1 enche em 100 s, v4 em 40 s, com chip bom. */
    public static int gain(int version, int quality) {
        return version <= 0 ? 0 : (5 + 5 * version) * (quality == 1 ? 8 : quality == 3 ? 12 : 10) / 10;
    }

    private static MutableComponent say(AiPersonality p, String key, Object... args) {
        return p.prefix().append(Component.translatable("ai.modtek.power." + key, args)).withStyle(p.chatColor);
    }

    public static Component describe(AiPersonality p) {
        return say(p, "about", Component.translatable("ai.modtek.power." + p.id), Component.translatable("ai.modtek.power." + p.id + ".tip"));
    }

    /** Faz o poder acontecer. Devolve o que a IA diz; {@code spent} falso = nao tinha em que usar, e o Foco fica guardado. */
    public record Result(boolean spent, Component text) {}

    public static Result fire(ServerLevel level, BlockPos home, AiPersonality chip, int version, ServerPlayer p) {
        int v = Math.max(1, version);
        return switch (chip) {
            case ANALYST -> oracle(level, p, v);
            case ENGINEER -> repair(level, p, v);
            case SENTINEL -> strike(level, p, v);
            case CHAOTIC -> dominate(level, p, v);
            case COMPANION -> rescue(level, home, p, v);
        };
    }

    // ---- Analista: os minerios mais proximos, vistos atraves da pedra por 10 s
    private static Result oracle(ServerLevel level, ServerPlayer p, int v) {
        int r = 12 + 4 * v;
        BlockPos c = p.blockPosition();
        List<BlockPos> hits = new ArrayList<>();
        Map<net.minecraft.world.level.block.Block, Integer> count = new HashMap<>();
        for (BlockPos q : BlockPos.betweenClosed(c.offset(-r, -r, -r), c.offset(r, r, r))) {
            if (level.isOutsideBuildHeight(q) || !level.isLoaded(q)) continue;
            BlockState s = level.getBlockState(q);
            if (s.isAir() || !s.is(Tags.Blocks.ORES)) continue;
            hits.add(q.immutable());
            count.merge(s.getBlock(), 1, Integer::sum);
        }
        if (hits.isEmpty()) return new Result(false, say(AiPersonality.ANALYST, "analyst.none", r));
        hits.sort(Comparator.comparingDouble(q -> q.distSqr(c)));
        ModNetwork.sendTo(p, new ModNetwork.ResonanceScanPacket(List.copyOf(hits.subList(0, Math.min(MAX_HITS, hits.size())))));
        MutableComponent list = Component.empty();
        List<Map.Entry<net.minecraft.world.level.block.Block, Integer>> top = count.entrySet().stream().sorted((a, b) -> b.getValue() - a.getValue()).limit(3).toList();
        for (int i = 0; i < top.size(); i++) list.append(i == 0 ? "" : ", ").append(top.get(i).getValue() + "x ").append(top.get(i).getKey().getName());
        ring(level, p.position(), 3, AiPersonality.ANALYST);
        return new Result(true, say(AiPersonality.ANALYST, "analyst.done", hits.size(), list));
    }

    // ---- Engenheiro: conserta tudo o que voce carrega e os golens de ferro por perto
    private static Result repair(ServerLevel level, ServerPlayer p, int v) {
        int fixed = 0;
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
            ItemStack s = p.getInventory().getItem(i);
            if (!s.isDamageableItem() || !s.isDamaged()) continue;
            s.setDamageValue(Math.max(0, s.getDamageValue() - Math.max(1, s.getMaxDamage() * v / 4)));
            fixed++;
        }
        for (IronGolem g : level.getEntitiesOfClass(IronGolem.class, p.getBoundingBox().inflate(16), g -> g.getHealth() < g.getMaxHealth())) {
            g.heal(25f * v);
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, g.getX(), g.getY() + 1.4, g.getZ(), 20, .5, .8, .5, .1);
            fixed++;
        }
        if (fixed == 0) return new Result(false, say(AiPersonality.ENGINEER, "engineer.none"));
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, p.getX(), p.getY() + 1, p.getZ(), 40, .5, .8, .5, .15);
        ring(level, p.position(), 2, AiPersonality.ENGINEER);
        return new Result(true, say(AiPersonality.ENGINEER, "engineer.done", fixed, 25 * v));
    }

    /** Monstros comuns em volta, do mais perto para o mais longe. Chefe e bicho com nome ficam de fora. */
    private static List<Mob> monsters(ServerLevel level, LivingEntity from, double r) {
        List<Mob> l = level.getEntitiesOfClass(Mob.class, new AABB(from.position(), from.position()).inflate(r),
                m -> m instanceof Enemy && m.isAlive() && !m.hasCustomName() && m.canChangeDimensions() && !(m instanceof Warden) && m.distanceToSqr(from) <= r * r);
        l.sort(Comparator.comparingDouble(m -> m.distanceToSqr(from)));
        return l;
    }

    // ---- Sentinela: um raio de luz em cada monstro (nao quebra bloco nem poe fogo)
    private static Result strike(ServerLevel level, ServerPlayer p, int v) {
        List<Mob> all = monsters(level, p, 10 + 3 * v);
        if (all.isEmpty()) return new Result(false, say(AiPersonality.SENTINEL, "sentinel.none"));
        int n = Math.min(all.size(), 4 + 4 * v), dead = 0;
        for (Mob m : all.subList(0, n)) {
            beam(level, m.position(), AiPersonality.SENTINEL);
            m.hurt(level.damageSources().indirectMagic(p, p), 8f + 4f * v);
            if (!m.isAlive()) dead++;
        }
        ModSounds.play(level, p.blockPosition(), "resonant_bell.ring", 1f, 1.6f);
        ring(level, p.position(), 5, AiPersonality.SENTINEL);
        return new Result(true, say(AiPersonality.SENTINEL, "sentinel.done", n, dead));
    }

    // ---- Caotico: os monstros mais proximos passam para o seu lado e atacam os outros
    private static Result dominate(ServerLevel level, ServerPlayer p, int v) {
        List<Mob> all = monsters(level, p, 10 + 2 * v).stream().filter(m -> !hacked(m)).toList();
        if (all.isEmpty()) return new Result(false, say(AiPersonality.CHAOTIC, "chaotic.none"));
        int n = Math.min(all.size(), 3 + 2 * v), ticks = (10 + 5 * v) * 20;
        for (Mob m : all.subList(0, n)) {
            HACKED.put(m, level.getGameTime() + ticks);
            m.addEffect(new MobEffectInstance(MobEffects.GLOWING, ticks, 0, false, false));
            beam(level, m.position(), AiPersonality.CHAOTIC);
        }
        all.subList(0, n).forEach(AiPower::retarget);
        ModSounds.play(level, p.blockPosition(), "photonic.weave", 1f, .7f);
        return new Result(true, say(AiPersonality.CHAOTIC, "chaotic.done", n, ticks / 20));
    }

    public static boolean hacked(LivingEntity m) {
        return m instanceof Mob && HACKED.containsKey(m);
    }

    private static void retarget(Mob m) {
        if (m.getTarget() != null && m.getTarget().isAlive() && fair(m.getTarget())) return;
        Mob foe = foe(m);
        m.setLastHurtByMob(null);
        m.setTarget(foe);
    }

    /** So outro monstro serve de alvo: jogador, aldeao, golem e bicho ficam em paz. */
    private static boolean fair(LivingEntity e) { return e instanceof Enemy && !hacked(e); }

    @Nullable
    private static Mob foe(Mob m) {
        return m.level() instanceof ServerLevel sl ? monsters(sl, m, 20).stream().filter(x -> x != m && !hacked(x)).findFirst().orElse(null) : null;
    }

    /** Dominado so mira em monstro que nao foi dominado. */
    @SubscribeEvent
    public static void onTarget(LivingChangeTargetEvent e) {
        if (HACKED.isEmpty() || !hacked(e.getEntity()) || e.getNewTarget() == null) return;
        if (!fair(e.getNewTarget())) e.setNewTarget(foe((Mob) e.getEntity()));
    }

    @SubscribeEvent
    public static void onTick(TickEvent.LevelTickEvent e) {
        if (e.phase != TickEvent.Phase.END || HACKED.isEmpty() || !(e.level instanceof ServerLevel sl) || sl.getGameTime() % 10 != 0) return;
        for (Mob m : List.copyOf(HACKED.keySet())) {
            if (m.level() != sl) continue;
            if (!m.isAlive() || m.isRemoved() || sl.getGameTime() >= HACKED.get(m)) {
                HACKED.remove(m);
                m.setTarget(null);
                continue;
            }
            retarget(m);
            sl.sendParticles(dust(AiPersonality.CHAOTIC, 1f), m.getX(), m.getEyeY() + .5, m.getZ(), 3, .2, .1, .2, 0);
        }
    }

    @SubscribeEvent
    public static void onStop(ServerStoppedEvent e) {
        HACKED.clear();
    }

    // ---- Companheiro: cura e, se voce estiver longe, traz para o lado do Terminal
    private static Result rescue(ServerLevel level, BlockPos home, ServerPlayer p, int v) {
        boolean far = p.level() != level || p.distanceToSqr(home.getCenter()) > 12 * 12;
        if (far) {
            BlockPos to = landing(level, home);
            if (p.level() != level || to == null) return new Result(false, say(AiPersonality.COMPANION, p.level() != level ? "companion.world" : "companion.blocked"));
            if (p.isPassenger()) p.stopRiding();
            level.sendParticles(ParticleTypes.PORTAL, p.getX(), p.getY() + 1, p.getZ(), 60, .4, .8, .4, .4);
            p.teleportTo(level, to.getX() + .5, to.getY(), to.getZ() + .5, p.getYRot(), p.getXRot());
            p.resetFallDistance();
        } else if (p.getHealth() >= p.getMaxHealth()) return new Result(false, say(AiPersonality.COMPANION, "companion.none"));
        p.clearFire();
        p.heal(4f + 4f * v);
        p.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100, 1));
        p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 100, 1));
        level.sendParticles(ParticleTypes.HEART, p.getX(), p.getY() + 1.6, p.getZ(), 8, .5, .4, .5, 0);
        ModSounds.play(level, p.blockPosition(), "photonic.weave", .8f, 1.4f);
        ring(level, p.position(), 2, AiPersonality.COMPANION);
        return new Result(true, say(AiPersonality.COMPANION, far ? "companion.done" : "companion.heal"));
    }

    /** Um lugar firme e livre a ate 4 blocos do Terminal. */
    @Nullable
    static BlockPos landing(ServerLevel level, BlockPos home) {
        for (BlockPos q : BlockPos.withinManhattan(home, 4, 2, 4)) {
            if (q.equals(home)) continue;
            BlockPos down = q.below();
            if (level.getBlockState(down).isFaceSturdy(level, down, net.minecraft.core.Direction.UP) && free(level, q) && free(level, q.above())) return q.immutable();
        }
        return null;
    }

    private static boolean free(ServerLevel level, BlockPos q) {
        return level.getBlockState(q).getCollisionShape(level, q).isEmpty() && level.getFluidState(q).isEmpty() && !level.getBlockState(q).is(net.minecraft.world.level.block.Blocks.FIRE);
    }

    // ---- efeitos
    private static DustParticleOptions dust(AiPersonality p, float size) {
        return new DustParticleOptions(Vec3.fromRGB24(p.color & 0xFFFFFF).toVector3f(), size);
    }

    private static void beam(ServerLevel level, Vec3 at, AiPersonality p) {
        for (int i = 0; i < 32; i++) level.sendParticles(dust(p, 2.6f), at.x, at.y + i * .3, at.z, 2, .03, .08, .03, 0);
        for (int i = 0; i < 8; i++) level.sendParticles(ParticleTypes.END_ROD, at.x, at.y + i * 1.2, at.z, 1, .02, .3, .02, 0);
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y + .6, at.z, 14, .3, .4, .3, .2);
    }

    private static void ring(ServerLevel level, Vec3 at, double r, AiPersonality p) {
        for (int i = 0; i < 40; i++) level.sendParticles(dust(p, 1.4f), at.x + Math.cos(i * Math.PI / 20) * r, at.y + .15, at.z + Math.sin(i * Math.PI / 20) * r, 1, 0, 0, 0, 0);
    }
}
