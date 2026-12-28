package com.modtek.surgery;

import com.modtek.ModTek;
import com.modtek.core.ModNetwork;
import com.modtek.sovereign.artillery.ArtilleryServer;
import com.modtek.sovereign.energy.MetalReserve;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.ForgeMod;
import net.minecraftforge.event.entity.EntityEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingFallEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * As duas formas do corpo robotico. Mecha: um minuto de gigante de metal. Singularidade: meio minuto de buraco negro, que deixa o
 * corpo sem carga e sem metal. O servidor decide tudo; o cliente so desenha.
 */
@Mod.EventBusSubscriber(modid = ModTek.MOD_ID)
public final class BodyForms {
    public enum Form {
        MECHA(3, 1, 600_000, 350, 1_200, 6_000), SINGULARITY(4, 3, 300_000_000, 900, 600, 24_000);

        /** Versao da IA, nucleo, carga e metal que pede; quanto dura; e a espera depois. */
        public final int version, core, fe, metal, ticks, wait;

        Form(int version, int core, int fe, int metal, int ticks, int wait) {
            this.version = version;
            this.core = core;
            this.fe = fe;
            this.metal = metal;
            this.ticks = ticks;
            this.wait = wait;
        }

        public String id() { return name().toLowerCase(java.util.Locale.ROOT); }
    }

    /** O gigante tem quase o dobro do tamanho: 3 blocos e meio. */
    public static final float SCALE = 1.9f;
    public static final double PULL = 18, HORIZON = 3.2;
    static final String WAIT = "ModTekFormWait";
    private static final String LAST = "ModTekFormLast";
    private static final UUID MOD = UUID.fromString("b9a4c0de-6d0b-4d5f-8a51-3f0a7c1e2d11");

    /** {@code age}: ticks desde o comeco. */
    private static final class Run {
        final Form form;
        int age;

        Run(Form form) { this.form = form; }
    }

    private static final Map<UUID, Run> RUNS = new ConcurrentHashMap<>();
    /** So no cliente: {forma, comeco no relogio do mundo, duracao}. */
    public static final Map<UUID, long[]> SEEN = new ConcurrentHashMap<>();

    private BodyForms() {}

    /** Forma de agora, ou null. */
    @javax.annotation.Nullable
    public static Form of(Entity e) {
        if (!(e instanceof Player p)) return null;
        if (p.level().isClientSide) {
            long[] s = SEEN.get(p.getUUID());
            return s == null ? null : Form.values()[(int) s[0]];
        }
        Run r = RUNS.get(p.getUUID());
        return r == null ? null : r.form;
    }

    public static int left(Player p) {
        Run r = RUNS.get(p.getUUID());
        return r == null ? 0 : r.form.ticks - r.age;
    }

    /** Ticks ate poder usar de novo. */
    public static int waiting(Player p, Form f) {
        long left = p.getPersistentData().getCompound(WAIT).getLong(f.id()) - p.level().getGameTime();
        return left <= 0 || left > f.wait + f.ticks ? 0 : (int) left;
    }

    /** Por que nao pode agora (final de ai.modtek.form.*), ou null. */
    @javax.annotation.Nullable
    public static String check(ServerPlayer p, Form f) {
        if (!PlayerBodyState.isSynthetic(p) || !p.isAlive() || p.isSpectator() || SurgeryScene.busy(p) || BodyPilot.active(p)) return "busy";
        if (RUNS.containsKey(p.getUUID())) return "already";
        if (BodyMind.version(p) < f.version) return "version";
        if (Rig.of(p).core() < f.core) return "core";
        if (f == Form.SINGULARITY && !Rig.of(p).has(Docking.Mark.COLLIDER)) return "mark";
        if (waiting(p, f) > 0) return "wait";
        if (!p.getAbilities().instabuild && RobotBody.battery(p) < f.fe) return "energy";
        if (MetalReserve.get(SkinLayer.chest(p)) < f.metal) return "metal";
        return f == Form.MECHA && !room(p) ? "room" : null;
    }

    private static boolean room(Player p) {
        AABB box = EntityDimensions.scalable(.6f * SCALE, 1.8f * SCALE).makeBoundingBox(p.position()).deflate(.05);
        return p.level().noCollision(p, box);
    }

    /** Aciona a forma, ou desfaz a que esta ligada. Devolve o que dizer. */
    public static Component use(ServerPlayer p, @javax.annotation.Nullable Form f) {
        Form now = of(p);
        if (now != null) {
            end(p, true);
            return Component.translatable("ai.modtek.form." + now.id() + ".end");
        }
        if (f == null) f = p.getPersistentData().getInt(LAST) == 1 ? Form.SINGULARITY : Form.MECHA;
        String no = check(p, f);
        if (no != null) return switch (no) {
            case "version" -> Component.translatable("ai.modtek.form.version", f.version);
            case "core" -> Component.translatable("ai.modtek.form.core", Component.translatable("gui.modtek.rig.core." + f.core));
            case "wait" -> Component.translatable("ai.modtek.form.wait", waiting(p, f) / 1200, waiting(p, f) / 20 % 60);
            case "energy" -> Component.translatable("ai.modtek.form.energy", f.fe / 1000, RobotBody.battery(p) / 1000);
            case "metal" -> Component.translatable("ai.modtek.form.metal", f.metal / 10, Math.round(MetalReserve.get(SkinLayer.chest(p)) / 10));
            default -> Component.translatable("ai.modtek.form." + no);
        };
        start(p, f);
        return Component.translatable("ai.modtek.form." + f.id() + ".start");
    }

    private static void start(ServerPlayer p, Form f) {
        RigEffects.spend(p, f.fe);
        ItemStack chest = SkinLayer.chest(p);
        MetalReserve.set(chest, MetalReserve.get(chest) - f.metal);
        p.getPersistentData().putInt(LAST, f.ordinal());
        Run r = new Run(f);
        RUNS.put(p.getUUID(), r);
        com.modtek.core.diary.Diary.event(p, "body_form");
        if (f == Form.MECHA) {
            mods(p, 1);
            p.heal(40);
            com.modtek.core.ModSounds.play(p.level(), p.blockPosition(), "mechanical_arm.grab", 1.2f, .5f);
        } else {
            p.getAbilities().mayfly = p.getAbilities().flying = true;
            p.onUpdateAbilities();
            com.modtek.core.ModSounds.play(p.level(), p.blockPosition(), "alarm.warn", 1, .5f);
        }
        p.refreshDimensions();
        send(p, null);
    }

    private static void mods(ServerPlayer p, int on) {
        RigEffects.modifier(p, Attributes.MAX_HEALTH, MOD, on * 40, Operation.ADDITION);
        RigEffects.modifier(p, Attributes.ATTACK_DAMAGE, MOD, on * 14, Operation.ADDITION);
        RigEffects.modifier(p, Attributes.ARMOR, MOD, on * 12, Operation.ADDITION);
        RigEffects.modifier(p, Attributes.KNOCKBACK_RESISTANCE, MOD, on, Operation.ADDITION);
        RigEffects.modifier(p, Attributes.MOVEMENT_SPEED, MOD, on * .2, Operation.MULTIPLY_BASE);
        RigEffects.modifier(p, ForgeMod.ENTITY_REACH.get(), MOD, on * 2.5, Operation.ADDITION);
        RigEffects.modifier(p, ForgeMod.BLOCK_REACH.get(), MOD, on * 2, Operation.ADDITION);
        RigEffects.modifier(p, ForgeMod.STEP_HEIGHT_ADDITION.get(), MOD, on, Operation.ADDITION);
        if (p.getHealth() > p.getMaxHealth()) p.setHealth(p.getMaxHealth());
    }

    /** {@code finale}: a Singularidade implode; falso quando o corpo morreu, saiu ou foi trocado. */
    public static void end(ServerPlayer p, boolean finale) {
        Run r = RUNS.remove(p.getUUID());
        if (r == null) return;
        CompoundTag w = p.getPersistentData().getCompound(WAIT);
        w.putLong(r.form.id(), p.level().getGameTime() + r.form.wait);
        p.getPersistentData().put(WAIT, w);
        if (r.form == Form.MECHA) mods(p, 0);
        else {
            if (finale) implode(p);
            if (!p.getAbilities().instabuild) RobotBody.setBattery(p, 0);
            MetalReserve.set(SkinLayer.chest(p), 0);
            if (!p.isCreative() && !p.isSpectator()) {
                p.getAbilities().mayfly = p.getAbilities().flying = false;
                p.onUpdateAbilities();
            }
        }
        p.refreshDimensions();
        send(p, null);
        RigEffects.send(p);
    }

    /** Uma vez por tick, com o jogador no corpo. */
    public static void tick(ServerPlayer p) {
        Run r = RUNS.get(p.getUUID());
        if (r == null) return;
        if (++r.age >= r.form.ticks) {
            boolean mecha = r.form == Form.MECHA;
            end(p, true);
            BodyMind.say(p, BodyMind.INFO, Component.translatable("ai.modtek.form." + (mecha ? "mecha" : "singularity") + ".end"));
            return;
        }
        if (r.form == Form.SINGULARITY) {
            if (!p.getAbilities().mayfly) {
                p.getAbilities().mayfly = true;
                p.onUpdateAbilities();
            }
            p.fallDistance = 0;
            pull(p, r.age);
        }
    }

    /** Tudo por perto cai para ele em espiral; quem encosta no horizonte e triturado. */
    private static void pull(ServerPlayer p, int age) {
        Vec3 c = p.position().add(0, 1, 0);
        for (Entity x : p.level().getEntities(p, p.getBoundingBox().inflate(PULL), x -> x.isAlive() && (x instanceof ItemEntity || x instanceof LivingEntity t && ArtilleryServer.canHit(p, t)))) {
            Vec3 d = c.subtract(x.position().add(0, x.getBbHeight() / 2, 0));
            double n = d.length();
            if (n > PULL) continue;
            if (n > 1.5) {
                Vec3 in = d.scale(1 / n), around = new Vec3(-in.z, 0, in.x);
                double k = .12 + .5 * (1 - n / PULL);
                x.setDeltaMovement(x.getDeltaMovement().scale(.6).add(in.scale(k)).add(around.scale(k * .55)));
                x.hurtMarked = true;
                x.fallDistance = 0;
            }
            if (age % 10 != 0 || !(x instanceof LivingEntity t)) continue;
            t.invulnerableTime = 0;
            t.hurt(p.damageSources().playerAttack(p), n < HORIZON ? 24 : 6);
        }
    }

    private static void implode(ServerPlayer p) {
        for (LivingEntity t : p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(PULL), x -> ArtilleryServer.canHit(p, x) && x.distanceTo(p) <= PULL)) {
            t.invulnerableTime = 0;
            t.hurt(p.damageSources().playerAttack(p), (float) (150 * (1 - t.distanceTo(p) / PULL * .6)));
            Vec3 d = t.position().subtract(p.position());
            d = d.lengthSqr() < .01 ? new Vec3(0, 1, 0) : d.normalize();
            t.setDeltaMovement(d.x * 2.2, .9, d.z * 2.2);
            t.hurtMarked = true;
        }
        RigPowers.fx(p, RigPowers.FX_BLAST, p.position().add(0, 1, 0));
    }

    // ------------------------------------------------------------------ mecha
    /** Cai como um meteoro: quem esta em volta sente, os blocos nao. */
    @SubscribeEvent
    public static void onFall(LivingFallEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || of(p) == null) return;
        e.setCanceled(true);
        if (of(p) != Form.MECHA || e.getDistance() < 3) return;
        slam(p, e.getDistance());
    }

    static void slam(ServerPlayer p, float height) {
        double r = 4 + Math.min(4, height * .2);
        for (LivingEntity t : p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(r, 1.5, r), x -> ArtilleryServer.canHit(p, x) && x.distanceTo(p) <= r)) {
            t.hurt(p.damageSources().playerAttack(p), Math.min(40, 10 + height));
            t.push(0, .7, 0);
            t.hurtMarked = true;
        }
        ModNetwork.CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> p), new ModNetwork.RigFxPacket(RigPowers.FX_SLAM, p.getId(), p.position().add(0, .1, 0), Rig.of(p).power().color));
    }

    private static boolean sweeping;

    /** O soco do gigante pega quem esta do lado do alvo. */
    @SubscribeEvent
    public static void onHit(LivingHurtEvent e) {
        if (sweeping || !(e.getSource().getDirectEntity() instanceof ServerPlayer p) || of(p) != Form.MECHA) return;
        sweeping = true;
        try {
            for (LivingEntity t : p.level().getEntitiesOfClass(LivingEntity.class, e.getEntity().getBoundingBox().inflate(2.2), x -> x != e.getEntity() && ArtilleryServer.canHit(p, x))) t.hurt(p.damageSources().playerAttack(p), e.getAmount() * .5f);
        } finally {
            sweeping = false;
        }
    }

    // ------------------------------------------------------------------ singularidade
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onAttack(LivingAttackEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && of(p) == Form.SINGULARITY && !e.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) e.setCanceled(true);
    }

    // ------------------------------------------------------------------ tamanho, dos dois lados
    @SubscribeEvent
    public static void onSize(EntityEvent.Size e) {
        if (of(e.getEntity()) != Form.MECHA) return;
        e.setNewSize(e.getNewSize().scale(SCALE));
        e.setNewEyeHeight(e.getNewEyeHeight() * SCALE);
    }

    // ------------------------------------------------------------------ quem ve
    private static void send(ServerPlayer p, @javax.annotation.Nullable ServerPlayer to) {
        Run r = RUNS.get(p.getUUID());
        var pkt = new ModNetwork.BodyFormPacket(p.getUUID(), r == null ? -1 : r.form.ordinal(), r == null ? 0 : r.age, r == null ? 0 : r.form.ticks);
        if (to != null) ModNetwork.sendTo(to, pkt);
        else ModNetwork.CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> p), pkt);
    }

    @SubscribeEvent
    public static void onTrack(PlayerEvent.StartTracking e) {
        if (e.getTarget() instanceof ServerPlayer p && RUNS.containsKey(p.getUUID()) && e.getEntity() instanceof ServerPlayer v) send(p, v);
    }

    /** Sair do servidor no meio encerra: a espera ja vale, e a forma nao fica presa no corpo. */
    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) end(p, false);
    }

    @SubscribeEvent
    public static void onDimension(PlayerEvent.PlayerChangedDimensionEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && RUNS.containsKey(p.getUUID())) send(p, null);
    }

    /** Quanto a armadura do gigante ja se montou, de 0 a 1. */
    public static float grow(float age, float left) { return Mth.clamp(Math.min(age / 24f, left / 12f), 0, 1); }
}
