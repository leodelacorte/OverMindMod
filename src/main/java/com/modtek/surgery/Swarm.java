package com.modtek.surgery;

import com.modtek.robotics.AiAndroidEntity;
import com.modtek.sovereign.artillery.ArtilleryServer;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Enxame: ate tres corpos do dono voando em formacao, lutando juntos sob a mesma mente. */
public final class Swarm {
    public static final int MAX = 3, VERSION = 3;
    /** Carga que cada corpo gasta para entrar na rede, e por segundo ligado nela. */
    public static final int LINK_FE = 10_000, SECOND_FE = 60;
    private static final double RANGE = 48, LEASH = 40;

    private record Aim(UUID target, long until) {}

    private static final Map<UUID, Aim> ORDERS = new ConcurrentHashMap<>();

    private Swarm() {}

    public static List<AiAndroidEntity> of(ServerPlayer p) {
        return p.level().getEntitiesOfClass(AiAndroidEntity.class, new AABB(p.blockPosition()).inflate(RANGE * 2), b -> b.isAlive() && b.swarm() > 0 && b.ownerUuid() != null && b.isOwner(p)).stream().sorted(Comparator.comparingInt(AiAndroidEntity::swarm)).toList();
    }

    /** Corpos por perto que podem entrar. */
    public static List<AiAndroidEntity> free(ServerPlayer p) {
        return p.level().getEntitiesOfClass(AiAndroidEntity.class, new AABB(p.blockPosition()).inflate(RANGE), b -> b.isAlive() && b.swarm() == 0 && !b.reserve() && b.pilot() == null && !b.held() && b.ownerUuid() != null && b.isOwner(p) && b.energy() >= LINK_FE * 2)
                .stream().sorted(Comparator.comparingDouble(b -> b.distanceToSqr(p))).toList();
    }

    /** Junta ao enxame os corpos por perto, ate tres. */
    public static Component call(ServerPlayer p) {
        if (!PlayerBodyState.isSynthetic(p) || BodyMind.version(p) < VERSION) return Component.translatable("ai.modtek.swarm.version", VERSION);
        List<AiAndroidEntity> in = of(p);
        int have = in.size();
        for (AiAndroidEntity b : free(p)) {
            if (have >= MAX) break;
            int slot = 1;
            for (AiAndroidEntity x : in) if (x.swarm() == slot) slot++;
            b.setJob(null);
            b.setTask(null);
            b.setEnergy(b.energy() - LINK_FE);
            b.setSwarm(slot);
            in = of(p);
            have++;
            RigPowers.fx(b, RigPowers.FX_BLINK, b.position().add(0, 1, 0));
        }
        return have == 0 ? Component.translatable("ai.modtek.swarm.none") : Component.translatable("ai.modtek.swarm.on", have);
    }

    public static Component dismiss(ServerPlayer p) {
        List<AiAndroidEntity> in = of(p);
        for (AiAndroidEntity b : in) {
            b.setSwarm(0);
            b.setMode(AiAndroidEntity.MODE_GUARD);
        }
        ORDERS.remove(p.getUUID());
        return Component.translatable(in.isEmpty() ? "ai.modtek.swarm.none_on" : "ai.modtek.swarm.off", in.size());
    }

    /** Todos no alvo da mira. */
    public static Component attack(ServerPlayer p) {
        if (of(p).isEmpty()) return Component.translatable("ai.modtek.swarm.none_on");
        Vec3 eye = p.getEyePosition(), end = eye.add(p.getLookAngle().scale(RANGE));
        var h = ProjectileUtil.getEntityHitResult(p.level(), p, eye, end, new AABB(eye, end).inflate(2), x -> x instanceof LivingEntity t && target(p, t), .8f);
        LivingEntity t = h != null ? (LivingEntity) h.getEntity() : null;
        if (t == null) return Component.translatable("ai.modtek.swarm.no_target");
        order(p, t);
        return Component.translatable("ai.modtek.swarm.attack", t.getName());
    }

    static void order(ServerPlayer p, LivingEntity t) { ORDERS.put(p.getUUID(), new Aim(t.getUUID(), p.level().getGameTime() + 1200)); }

    /** O enxame nunca bate em corpo do proprio dono. */
    private static boolean target(ServerPlayer p, LivingEntity t) {
        return t != p && t.isAlive() && !(t instanceof AiAndroidEntity b && b.isOwner(p)) && ArtilleryServer.canHit(p, t);
    }

    @Nullable
    private static LivingEntity foe(ServerPlayer p, AiAndroidEntity b, ServerLevel l) {
        Aim a = ORDERS.get(p.getUUID());
        if (a != null) {
            if (l.getGameTime() < a.until && l.getEntity(a.target) instanceof LivingEntity t && target(p, t) && t.distanceTo(p) < LEASH) return t;
            if (l.getGameTime() >= a.until || !(l.getEntity(a.target) instanceof LivingEntity t) || !t.isAlive()) ORDERS.remove(p.getUUID());
        }
        LivingEntity last = p.getLastHurtMob();
        if (last != null && p.tickCount - p.getLastHurtMobTimestamp() < 200 && target(p, last) && last.distanceTo(p) < 24) return last;
        List<LivingEntity> near = l.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(14, 8, 14), x -> x instanceof Enemy && target(p, x) && (!(x instanceof net.minecraft.world.entity.NeutralMob) || ((Mob) x).getTarget() == p));
        return near.stream().min(Comparator.comparingDouble(x -> x.distanceToSqr(b) + (x instanceof Mob m && m.getTarget() == p ? -200 : 0))).orElse(null);
    }

    /** Lugar na formacao: dos dois lados e atras. */
    /** Aos lados, nunca nas costas: ali fica a camera de terceira pessoa. */
    static Vec3 place(ServerPlayer p, int slot) {
        float yaw = p.getYRot() * Mth.DEG_TO_RAD;
        Vec3 back = new Vec3(Mth.sin(yaw), 0, -Mth.cos(yaw)), side = new Vec3(-back.z, 0, back.x);
        return p.position().add(slot == 3 ? side.scale(4.8).add(back.scale(2.8)) : side.scale(slot == 1 ? 2.6 : -2.6).add(back.scale(1.4)));
    }

    /** Um tick de um corpo do enxame. */
    public static void tick(AiAndroidEntity b, ServerLevel l) {
        if (!(b.ownerUuid() != null && l.getPlayerByUUID(b.ownerUuid()) instanceof ServerPlayer p) || !PlayerBodyState.isSynthetic(p) || !p.isAlive()) {
            b.getNavigation().stop();
            if (b.tickCount % 200 == 0) {                                                          // o dono sumiu: guarda o lugar
                b.setSwarm(0);
                b.setMode(AiAndroidEntity.MODE_GUARD);
            }
            return;
        }
        if (b.tickCount % 20 == 0) {
            b.rechargeNearby();
            b.setEnergy(b.energy() - SECOND_FE);
            if (b.energy() < LINK_FE / 2 || b.getHealth() < b.getMaxHealth() * .2f) {
                b.setSwarm(0);
                b.setMode(AiAndroidEntity.MODE_GUARD);
                b.tellOwner(Component.translatable("ai.modtek.swarm.left", b.aiName()));
                return;
            }
        }
        b.fallDistance = 0;
        LivingEntity foe = foe(p, b, l);
        if (foe != null) {
            b.getLookControl().setLookAt(foe, 60, 60);
            double d = b.distanceTo(foe);
            int gun = RigEffects.active(b, Rig.Module.PLASMA);
            if (gun > 0 && d > 4 && (b.tickCount + b.swarm() * 7) % 20 == 0 && b.hasLineOfSight(foe) && b.spendMetal(RigPowers.metal(Rig.Module.PLASMA, gun)) && RigEffects.spend(b, 3_000 * gun)) {
                foe.hurt(b.damageSources().mobAttack(b), RigPowers.plasma(gun));
                RigPowers.fx(b, RigPowers.FX_PLASMA, foe.position().add(0, foe.getBbHeight() * .6, 0));
            }
            if (d > 2.6 + foe.getBbWidth() / 2) {                                                  // cerca por tres lados
                double a = b.swarm() * Math.PI * 2 / 3 + l.getGameTime() * .02;
                fly(b, foe.position().add(Math.cos(a) * 1.4, .2, Math.sin(a) * 1.4), .75);
            } else {
                b.setDeltaMovement(b.getDeltaMovement().scale(.5));
                b.strikeNow(foe);
            }
            return;
        }
        Vec3 to = place(p, b.swarm());
        double d = to.distanceTo(b.position());
        if (d > LEASH || b.stuckTicks(d > 3) > 60) {
            b.stuckTicks(false);
            b.teleportTo(p.getX(), p.getY(), p.getZ());
            RigPowers.fx(b, RigPowers.FX_BLINK, b.position().add(0, 1, 0));
            return;
        }
        if (d < 1 && p.onGround()) {
            b.setNoGravity(false);
            b.getLookControl().setLookAt(p.getEyePosition().add(p.getLookAngle().scale(12)));
        } else fly(b, to.add(0, p.onGround() ? .3 : 0, 0), 1.3);
    }

    private static void fly(AiAndroidEntity b, Vec3 to, double max) {
        b.getNavigation().stop();
        b.setNoGravity(true);
        Vec3 d = to.subtract(b.position());
        double n = d.length();
        if (n < .15) {
            b.setDeltaMovement(b.getDeltaMovement().scale(.4));
            return;
        }
        Vec3 v = d.scale(Math.min(max, n * .22) / n);
        if (b.horizontalCollision) v = new Vec3(v.x, Math.max(v.y, .35), v.z);
        b.setDeltaMovement(b.getDeltaMovement().scale(.35).add(v.scale(.65)));
        if (Math.hypot(d.x, d.z) > .6) {
            b.setYRot(Mth.rotLerp(.4f, b.getYRot(), (float) Math.toDegrees(Math.atan2(-d.x, d.z))));
            b.yBodyRot = b.getYRot();
        }
    }
}
