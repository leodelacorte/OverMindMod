package com.modtek.surgery;

import com.modtek.ModTek;
import com.modtek.ai.AiPersonality;
import com.modtek.ai.AiWords;
import com.modtek.core.ModNetwork;
import com.modtek.robotics.AiAndroidEntity;
import com.modtek.robotics.BodyOrders;
import com.modtek.robotics.BodyTask;
import com.modtek.robotics.MineJob;
import com.modtek.sovereign.artillery.ArtilleryServer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.ProjectileImpactEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * A IA que mora no corpo enquanto o jogador dirige: avisa, sugere, reage antes dele e aprende com o que os dois fazem.
 * Tudo regra local. O que ela aprendeu fica gravado no corpo ("Mind") e vai com ele para onde for.
 */
@Mod.EventBusSubscriber(modid = ModTek.MOD_ID)
public final class BodyMind {
    /** Reflexos, na ordem em que cada versao da IA os destrava. */
    public enum Reflex {
        LAVA(1, 100), DODGE(2, 100), COUNTER(3, 60), LAST_STAND(4, 6_000);

        public final int version, wait;
        Reflex(int version, int wait) {
            this.version = version;
            this.wait = wait;
        }

        public String id() { return name().toLowerCase(java.util.Locale.ROOT); }
    }

    public static final int INFO = 0, WARN = 1, IDEA = 2;
    private static final int[] KILLS = {10, 30, 60, 100, 150}, MINED = {16, 64, 160, 320, 640};
    private static final int TOPIC_GAP = 45, WARN_GAP = 6, IDEA_GAP = 300, ANSWER = 60;
    private static final String REFLEX = "ModTekReflex", KILLED = "Foes", ORES = "Ores";

    /** O que ela lembra so enquanto o jogador esta online. */
    private static final class Now {
        final Map<String, Integer> topics = new HashMap<>();
        int second, lastWarn = -99, lastIdea = 120 - IDEA_GAP, energy = -1, untilAnswer, dodging;
        float drain;
        @Nullable BodyOrders.Order offer;
    }

    private static final Map<UUID, Now> NOW = new ConcurrentHashMap<>();

    /** Uma fala: assunto, o que vai nela, e a tarefa que ela oferece (ou null). */
    public record Line(String topic, @Nullable BodyOrders.Order offer, Object... args) {}

    private BodyMind() {}

    private static Now now(Player p) { return NOW.computeIfAbsent(p.getUUID(), k -> new Now()); }

    /** Memoria do corpo que esta criatura usa: jogador no corpo, ou o proprio corpo. */
    @Nullable
    public static CompoundTag mind(LivingEntity e) {
        if (e instanceof AiAndroidEntity b) return b.mind();
        if (!(e instanceof Player p) || !PlayerBodyState.isSynthetic(p)) return null;
        CompoundTag unit = p.getPersistentData().contains(BodyUnit.KEY) ? p.getPersistentData().getCompound(BodyUnit.KEY) : BodyUnit.of(p);
        if (!unit.contains("Mind")) unit.put("Mind", new CompoundTag());
        return unit.getCompound("Mind");
    }

    public static int version(Player p) { return Math.max(1, p.getPersistentData().getCompound(BodyUnit.KEY).getInt("AiVersion")); }

    // ------------------------------------------------------------------ falar
    /** A IA do corpo fala no visor, na cor do chip. */
    public static void say(ServerPlayer p, int kind, Component text) {
        AiPersonality chip = BodyUnit.chip(p);
        String name = p.getPersistentData().getCompound(BodyUnit.KEY).getString("AiName");
        ModNetwork.sendTo(p, new ModNetwork.BodyVoicePacket(kind, chip.color, (name.isEmpty() ? "AI" : name) + "|" + chip.id, text));
    }

    // ------------------------------------------------------------------ uma vez por segundo, com o jogador dirigindo
    static void second(ServerPlayer p) {
        Now n = now(p);
        n.second++;
        if (n.untilAnswer > 0 && --n.untilAnswer == 0) n.offer = null;
        int fe = RobotBody.battery(p);
        if (BodyForms.of(p) != null) {                                                             // o preco da forma nao e o ritmo de gasto
            n.energy = -1;
            n.drain = 0;
        }
        if (n.energy >= 0) n.drain += (Math.max(0, n.energy - fe) - n.drain) * .15f;               // media dos ultimos segundos
        n.energy = fe;
        CompoundTag mind = mind(p);
        if (mind == null || mind.getBoolean("Quiet")) return;
        if (n.second - n.lastWarn >= WARN_GAP) {
            Line w = warning(p, n.drain);
            if (w != null && n.second - n.topics.getOrDefault(w.topic, -999) >= (w.topic.equals("behind") || w.topic.equals("creeper") || w.topic.equals("lava") ? 15 : TOPIC_GAP * 3)) {
                n.topics.put(w.topic, n.second);
                n.lastWarn = n.second;
                say(p, WARN, Component.translatable("ai.modtek.copilot." + w.topic, w.args));
                com.modtek.core.ModSounds.play(p.level(), p.blockPosition(), "alarm.warn", .35f, 1.5f);
                return;
            }
        }
        if (n.second - n.lastIdea < IDEA_GAP || n.second - n.lastWarn < 20 || p.tickCount - p.getLastHurtByMobTimestamp() < 200 && p.getLastHurtByMobTimestamp() > 0) return;
        n.lastIdea = n.second - IDEA_GAP + 30;                                                    // nada agora: olha de novo em 30 s
        Line i = idea(p, n.topics, n.second);
        if (i != null) offer(p, i);
    }

    /** Mostra a sugestao e espera a resposta por um minuto. */
    public static void offer(ServerPlayer p, Line i) {
        Now n = now(p);
        n.lastIdea = n.second;
        n.topics.put(i.topic, n.second);
        n.offer = i.offer;
        n.untilAnswer = i.offer == null ? 0 : ANSWER;
        say(p, IDEA, Component.translatable("ai.modtek.copilot." + i.topic, i.args));
    }

    /** O que merece aviso agora, do mais urgente para o menos. */
    @Nullable
    public static Line warning(ServerPlayer p, float drain) {
        boolean sentinel = BodyUnit.chip(p) == AiPersonality.SENTINEL;
        double r = sentinel ? 20 : 10;
        for (LivingEntity x : p.level().getEntitiesOfClass(LivingEntity.class, new AABB(p.blockPosition()).inflate(r, 6, r), e -> e instanceof Enemy && e.isAlive() && e instanceof Mob m && m.getTarget() == p)) {
            if (x instanceof Creeper c && c.distanceTo(p) < 6) return new Line("creeper", null, Math.round(x.distanceTo(p)));
            if (p.getLookAngle().dot(x.position().subtract(p.position()).normalize()) < .3) return new Line("behind", null, x.getName(), Math.round(x.distanceTo(p)));
        }
        Vec3 v = p.getDeltaMovement(), way = p.isSprinting() || v.horizontalDistanceSqr() > .01 ? p.getLookAngle().multiply(1, 0, 1).normalize() : Vec3.ZERO;
        if (way != Vec3.ZERO && !p.getAbilities().flying && RigEffects.active(p, Rig.Module.SUIT) == 0) for (int i = 2; i <= 6; i++) for (int d = 0; d <= 3; d++)
            if (p.level().getFluidState(BlockPos.containing(p.position().add(way.scale(i))).below(d)).is(FluidTags.LAVA)) return new Line("lava", null, i);
        int cap = RobotBody.capacity(p), fe = RobotBody.battery(p);
        if (drain > 0 && fe > 0 && fe / drain < 90 && fe > cap / 100 * 3) return new Line("battery_time", null, Math.round(fe / drain));
        if (p.getHealth() < p.getMaxHealth() * .35f) return new Line("health", null, Math.round(p.getHealth() * 100 / p.getMaxHealth()));
        ItemStack held = p.getMainHandItem();
        if (held.isDamageableItem() && held.getMaxDamage() - held.getDamageValue() < Math.max(8, held.getMaxDamage() / 25)) return new Line("tool", null, held.getHoverName());
        return p.getInventory().getFreeSlot() < 0 ? new Line("full", null) : null;
    }

    /** Uma boa ideia para agora, com a tarefa pronta para aceitar. */
    @Nullable
    public static Line idea(ServerPlayer p, Map<String, Integer> said, int second) {
        BlockPos home = BodyTask.home(p);
        if (fresh(said, "go_home", second) && home != null && !home.closerThan(p.blockPosition(), 48) && RobotBody.battery(p) > 10_000 && (RobotBody.battery(p) < RobotBody.capacity(p) * .35f || p.getInventory().getFreeSlot() < 0))
            return new Line("go_home", order(BodyTask.Kind.HOME, ""), Math.round(Math.sqrt(home.distSqr(p.blockPosition()))));
        AABB near = new AABB(p.blockPosition()).inflate(24, 8, 24);
        int foes = p.level().getEntitiesOfClass(LivingEntity.class, near, x -> x instanceof Enemy && x.isAlive() && x.getMaxHealth() <= 100).size();
        if (foes >= 4 && fresh(said, "clear", second)) return new Line("clear", order(BodyTask.Kind.FIGHT, ""), foes);
        if (fresh(said, "harvest", second)) {
            int ripe = 0;
            for (BlockPos q : BlockPos.betweenClosed(p.blockPosition().offset(-12, -3, -12), p.blockPosition().offset(12, 3, 12)))
                if (p.level().getBlockState(q).getBlock() instanceof CropBlock c && c.isMaxAge(p.level().getBlockState(q))) ripe++;
            if (ripe >= 8) return new Line("harvest", order(BodyTask.Kind.FARM, ""), ripe);
        }
        if (fresh(said, "round", second)) {
            long off = com.modtek.ai.PlantScanner.scan(p.serverLevel(), p.blockPosition(), 32).stream().filter(f -> f.plant().plantControllable() && !f.plant().plantRunning()).count();
            if (off > 0) return new Line("round", order(BodyTask.Kind.FACTORY, ""), off);
        }
        MineJob.Ore fav = favorite(mind(p));                                                      // o que os dois mais buscam juntos
        if (fav != null && fresh(said, "mine", second) && RobotBody.battery(p) >= 30_000 && fav.dimension.equals(p.level().dimension()) && fav.version <= version(p) && p.onGround()
                && p.getInventory().countItem(fav.icon().getItem()) < fav.amount)
            return new Line("mine", new BodyOrders.Order(fav, fav.amount, -1), fav.label(), fav.amount);
        Rig rig = Rig.of(p);
        if (rig.cpu() - rig.used() >= 4 && fresh(said, "spare", second)) return new Line("spare", null, rig.cpu() - rig.used());
        return null;
    }

    private static boolean fresh(Map<String, Integer> said, String topic, int second) { return second - said.getOrDefault(topic, -9999) >= 1200; }

    private static BodyOrders.Order order(BodyTask.Kind k, String plan) { return new BodyOrders.Order(null, 0, -3, k, plan); }

    @Nullable
    public static Component offerText(ServerPlayer p) {
        BodyOrders.Order o = now(p).offer;
        return o == null ? null : o.ore() != null ? Component.translatable("gui.modtek.android.mine_tip", o.amount(), o.ore().label()) : o.task().label();
    }

    /** O jogador aceitou a sugestao. */
    public static boolean accept(ServerPlayer p) {
        Now n = now(p);
        BodyOrders.Order o = n.offer;
        n.offer = null;
        n.untilAnswer = 0;
        if (o == null) {
            say(p, INFO, Component.translatable("ai.modtek.copilot.no_offer"));
            return false;
        }
        return BodyOrders.give(p, o, null, t -> say(p, INFO, t));
    }

    // ------------------------------------------------------------------ conversa
    /** O jogador escreveu para a IA do corpo. */
    public static void talk(ServerPlayer p, String raw) {
        String t = AiWords.normalize(raw);
        if (now(p).offer != null && AiWords.yes(raw)) {
            accept(p);
            return;
        }
        Component power = power(p, t);
        if (power != null) {
            say(p, INFO, power);
            return;
        }
        if (BodyOrders.hear(p, raw, x -> say(p, INFO, x), true)) return;
        CompoundTag mind = mind(p);
        if (mind == null) return;
        if (AiWords.hasAny(t, "quieto", "quieta", "silencio", "nao fala", "quiet")) {
            quiet(p, true);
            return;
        }
        if (AiWords.hasAny(t, "pode falar", "fala comigo", "talk")) {
            quiet(p, false);
            return;
        }
        if (AiWords.hasAny(t, "aprendeu", "sabe", "learned", "know")) {
            MineJob.Ore fav = favorite(mind);
            String foe = top(mind.getCompound(KILLED));
            say(p, INFO, foe.isEmpty() && fav == null ? Component.translatable("ai.modtek.copilot.know_nothing")
                    : Component.translatable("ai.modtek.copilot.know", foe.isEmpty() ? "-" : foeName(foe), foe.isEmpty() ? 0 : mind.getCompound(KILLED).getInt(foe), fav == null ? "-" : fav.label(), fav == null ? 0 : mind.getCompound(ORES).getInt(fav.name())));
            return;
        }
        if (AiWords.hasAny(t, "ideia", "sugere", "sugestao", "o que eu faco", "o que faco", "idea", "suggest", "what now")) {
            Line i = idea(p, new HashMap<>(), 0);
            if (i == null) say(p, INFO, Component.translatable("ai.modtek.copilot.no_idea"));
            else offer(p, i);
            return;
        }
        if (AiWords.hasAny(t, "bateria", "carga", "energia", "status", "vida", "battery", "power", "health")) {
            float d = now(p).drain;
            int fe = RobotBody.battery(p), pct = RobotBody.percent(fe, RobotBody.capacity(p)), hp = Math.round(p.getHealth() * 100 / p.getMaxHealth());
            say(p, INFO, d < 1 ? Component.translatable("ai.modtek.copilot.status", pct, hp) : Component.translatable("ai.modtek.copilot.status_time", pct, hp, Math.max(1, Math.round(fe / d / 60))));
            return;
        }
        if (!AiWords.hasAny(t, "ajuda", "help") && com.modtek.surgery.ImplantEvents.askBase(p, raw, x -> say(p, INFO, x))) return;   // o resto e com a IA da base
        say(p, INFO, Component.translatable("ai.modtek.copilot.help"));
    }

    /** Formas, enxame, reserva e skin, pela voz. */
    @Nullable
    private static Component power(ServerPlayer p, String t) {
        if (AiWords.negated(t) || AiWords.hasAny(t, "como ", "o que e", "how ", "what is")) return null;
        if (AiWords.hasAny(t, "singularidade", "singularity", "buraco negro", "black hole")) return BodyForms.use(p, BodyForms.Form.SINGULARITY);
        if (AiWords.hasAny(t, "mecha", "gigante", "giant")) return BodyForms.use(p, BodyForms.Form.MECHA);
        if (AiWords.hasAny(t, "enxame", "swarm")) return AiWords.hasAny(t, "ataca", "ataque", "attack") ? Swarm.attack(p) : AiWords.hasAny(t, "dispensa", "desfaz", "para ", "solta", "dismiss", "stop") ? Swarm.dismiss(p) : Swarm.call(p);
        if (AiWords.hasAny(t, "corpo reserva", "reserve body", "spare body")) return Reserve.toggle(p);
        if (t.matches(".*\\b(?:recolhe|recolher|tira|tirar|forma|formar|volta|poe|mostra|esconde|hide|show|form|drop)\\b.*\\b(?:skin|pele)\\b.*")) return Component.translatable("ai.modtek.body." + SkinLayer.toggle(p));
        return null;
    }

    public static void quiet(ServerPlayer p, boolean q) {
        CompoundTag m = mind(p);
        if (m == null) return;
        m.putBoolean("Quiet", q);
        say(p, INFO, Component.translatable(q ? "ai.modtek.quiet" : "ai.modtek.talk"));
    }

    // ------------------------------------------------------------------ aprender
    private static int level(int count, int[] steps) {
        int l = 0;
        while (l < steps.length && count >= steps[l]) l++;
        return l;
    }

    public static int foeLevel(int kills) { return level(kills, KILLS); }

    public static int oreLevel(int mined) { return level(mined, MINED); }

    private static String top(CompoundTag t) {
        String best = "";
        for (String k : t.getAllKeys()) if (best.isEmpty() || t.getInt(k) > t.getInt(best)) best = k;
        return best;
    }

    public static Component foeName(String id) {
        var key = net.minecraft.resources.ResourceLocation.tryParse(id);
        return key == null ? Component.literal(id) : BuiltInRegistries.ENTITY_TYPE.get(key).getDescription();
    }

    /** O minerio que este corpo mais buscou, se ja da para chamar de costume. */
    @Nullable
    public static MineJob.Ore favorite(@Nullable CompoundTag mind) {
        if (mind == null) return null;
        String k = top(mind.getCompound(ORES));
        if (k.isEmpty() || mind.getCompound(ORES).getInt(k) < MINED[0]) return null;
        try {
            return MineJob.Ore.valueOf(k);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private static int learn(CompoundTag mind, String group, String what) {
        CompoundTag g = mind.getCompound(group);
        int n = g.getInt(what) + 1;
        g.putInt(what, n);
        mind.put(group, g);
        return n;
    }

    /** Mais um deste minerio tirado por este corpo. */
    public static void mined(LivingEntity who, MineJob.Ore ore) {
        CompoundTag m = mind(who);
        if (m == null) return;
        int n = learn(m, ORES, ore.name());
        if (oreLevel(n) > oreLevel(n - 1)) grew(who, Component.translatable("ai.modtek.copilot.learn_ore", ore.label(), oreLevel(n), 5 * oreLevel(n)));
    }

    public static float oreSpeed(AiAndroidEntity bot, MineJob.Ore ore) { return 1 + .05f * oreLevel(bot.mind().getCompound(ORES).getInt(ore.name())); }

    private static void grew(LivingEntity who, Component text) {
        if (who instanceof ServerPlayer p) say(p, INFO, text);
        else if (who instanceof AiAndroidEntity b) b.tellOwner(text);
    }

    @SubscribeEvent
    public static void onKill(LivingDeathEvent e) {
        if (!(e.getSource().getEntity() instanceof LivingEntity who) || who.level().isClientSide || !(e.getEntity() instanceof Enemy)) return;
        CompoundTag m = mind(who);
        if (m == null) return;
        int n = learn(m, KILLED, BuiltInRegistries.ENTITY_TYPE.getKey(e.getEntity().getType()).toString());
        if (foeLevel(n) > foeLevel(n - 1)) grew(who, Component.translatable("ai.modtek.copilot.learn_foe", e.getEntity().getType().getDescription(), foeLevel(n), 3 * foeLevel(n)));
        if (who instanceof ServerPlayer p) experience(p, 5);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onBreak(BlockEvent.BreakEvent e) {
        if (!(e.getPlayer() instanceof ServerPlayer p) || !PlayerBodyState.isSynthetic(p) || p.getAbilities().instabuild) return;
        for (MineJob.Ore o : MineJob.Ore.values()) if (o.is(e.getState())) {
            mined(p, o);
            experience(p, 1);
            return;
        }
    }

    /** O corpo tambem ganha experiencia com o jogador dentro. */
    private static void experience(ServerPlayer p, int n) {
        CompoundTag u = p.getPersistentData().getCompound(BodyUnit.KEY);
        int before = AiAndroidEntity.levelOf(u.getInt("Xp"));
        u.putInt("Xp", Math.min(AiAndroidEntity.xpFor(AiAndroidEntity.MAX_LEVEL), u.getInt("Xp") + n));
        int now = AiAndroidEntity.levelOf(u.getInt("Xp"));
        if (now > before) say(p, INFO, Component.translatable("ai.modtek.copilot.level", now));
    }

    // ------------------------------------------------------------------ reflexos
    /** Quantos ticks faltam para este reflexo; -1 = a IA ainda nao sabe, ou eles estao desligados. */
    public static int waiting(ServerPlayer p, Reflex r) {
        CompoundTag m = mind(p);
        if (m == null || version(p) < r.version || m.getBoolean("NoReflex")) return -1;
        long left = p.getPersistentData().getCompound(REFLEX).getLong(r.id()) - p.level().getGameTime();
        return left <= 0 || left > r.wait ? 0 : (int) left;
    }

    private static boolean react(ServerPlayer p, Reflex r) {
        if (p.isSpectator() || !p.isAlive() || BodyPilot.active(p) || waiting(p, r) != 0) return false;
        int cost = r == Reflex.LAST_STAND ? RobotBody.capacity(p) / 5 : 1_500;
        if (!RigEffects.spend(p, cost)) return false;
        CompoundTag t = p.getPersistentData().getCompound(REFLEX);
        t.putLong(r.id(), p.level().getGameTime() + r.wait);
        p.getPersistentData().put(REFLEX, t);
        say(p, INFO, Component.translatable("ai.modtek.reflex." + r.id() + ".done"));
        return true;
    }

    /** Todo tick: v1 tira o corpo da lava. */
    static void tick(ServerPlayer p) {
        Now n = now(p);
        if (n.dodging > 0) n.dodging--;
        if (!p.isInLava() || RigEffects.active(p, Rig.Module.SUIT) > 0 || !react(p, Reflex.LAVA)) return;
        CompoundTag g = p.getPersistentData().getCompound(RigPowers.GROUND);
        Vec3 back = g.isEmpty() ? Vec3.ZERO : new Vec3(g.getDouble("X"), 0, g.getDouble("Z")).subtract(p.getX(), 0, p.getZ());
        back = back.length() > 16 || back.length() < .5 ? Vec3.ZERO : back.normalize().scale(Math.min(.9, back.length() * .16));
        p.setDeltaMovement(back.x, 1.1, back.z);
        p.hurtMarked = true;
        p.clearFire();
        p.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 60, 0, true, false));
    }

    /** v2: sai da frente de flechas e afins. */
    @SubscribeEvent
    public static void onShot(ProjectileImpactEvent e) {
        if (!(e.getRayTraceResult() instanceof EntityHitResult h) || !(h.getEntity() instanceof ServerPlayer p) || !PlayerBodyState.isSynthetic(p) || e.getProjectile().getOwner() == p) return;
        Now n = now(p);
        if (n.dodging == 0) {
            if (!react(p, Reflex.DODGE)) return;
            n.dodging = 8;
            Vec3 v = e.getProjectile().getDeltaMovement().multiply(1, 0, 1).normalize();
            double side = p.getRandom().nextBoolean() ? .7 : -.7;
            p.setDeltaMovement(-v.z * side, .2, v.x * side);
            p.hurtMarked = true;
            com.modtek.core.ModSounds.play(p.level(), p.blockPosition(), "mechanical_arm.grab", .5f, 1.8f);
        }
        e.setCanceled(true);
    }

    private static boolean striking;

    /** Conhece o inimigo: +3% de dano por nivel. v3: devolve o golpe de quem bate de perto. */
    @SubscribeEvent
    public static void onHurt(LivingHurtEvent e) {
        if (e.getEntity().level().isClientSide) return;
        if (e.getSource().getEntity() instanceof LivingEntity who) {
            CompoundTag m = mind(who);
            if (m != null && m.contains(KILLED)) {
                int lv = foeLevel(m.getCompound(KILLED).getInt(BuiltInRegistries.ENTITY_TYPE.getKey(e.getEntity().getType()).toString()));
                if (lv > 0) e.setAmount(e.getAmount() * (1 + .03f * lv));
            }
        }
        if (striking || !(e.getEntity() instanceof ServerPlayer p) || !PlayerBodyState.isSynthetic(p) || !(e.getSource().getDirectEntity() instanceof LivingEntity foe) || foe.distanceTo(p) > 4.5 || !ArtilleryServer.canHit(p, foe)
                || !react(p, Reflex.COUNTER)) return;
        striking = true;
        try {
            foe.hurt(p.damageSources().playerAttack(p), 6 + 2 * RigEffects.active(p, Rig.Module.SERVO));
            foe.knockback(1.1, p.getX() - foe.getX(), p.getZ() - foe.getZ());
            p.swing(net.minecraft.world.InteractionHand.MAIN_HAND, true);
        } finally {
            striking = false;
        }
    }

    /** v4: o golpe que mataria deixa o corpo com 1 coracao e 4 segundos de folga. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDamage(LivingDamageEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !PlayerBodyState.isSynthetic(p) || e.getAmount() < p.getHealth() || e.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY) || !react(p, Reflex.LAST_STAND)) return;
        e.setAmount(Math.max(0, p.getHealth() - 2));
        p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 80, 4, true, true));
        if (e.getSource().getEntity() != null) {
            Vec3 d = p.position().subtract(e.getSource().getEntity().position()).multiply(1, 0, 1);
            if (d.lengthSqr() > 1e-3) {
                d = d.normalize();
                p.setDeltaMovement(d.x * 1.3, .5, d.z * 1.3);
                p.hurtMarked = true;
            }
        }
        RigPowers.fx(p, RigPowers.FX_BLINK, p.position().add(0, 1, 0));
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent e) { NOW.remove(e.getEntity().getUUID()); }

    // ------------------------------------------------------------------ painel
    /** Tudo que o painel do corpo mostra. */
    public static CompoundTag view(ServerPlayer p) {
        CompoundTag t = new CompoundTag(), u = BodyUnit.of(p), m = mind(p);
        t.putString("Name", u.getString("AiName"));
        t.putInt("Version", version(p));
        t.putString("Chip", BodyUnit.chip(p).id);
        t.putInt("Xp", u.getInt("Xp"));
        t.putInt("Fe", RobotBody.battery(p));
        t.putInt("Cap", RobotBody.capacity(p));
        t.putBoolean("Home", BodyTask.home(p) != null);
        t.put("Mind", m.copy());
        int[] wait = new int[Reflex.values().length];
        for (Reflex r : Reflex.values()) wait[r.ordinal()] = waiting(p, r);
        t.putIntArray("Reflex", wait);
        t.putInt("Metal", Math.round(com.modtek.sovereign.energy.MetalReserve.fraction(p) * 1000));
        t.putBoolean("SkinOff", SkinLayer.off(p));
        int[] forms = new int[BodyForms.Form.values().length];
        for (BodyForms.Form f : BodyForms.Form.values()) forms[f.ordinal()] = BodyForms.of(p) == f ? -BodyForms.left(p) : BodyForms.waiting(p, f);
        t.putIntArray("Forms", forms);
        t.putInt("Core", Rig.of(p).core());
        var swarm = Swarm.of(p);
        t.putInt("Swarm", swarm.size());
        t.putInt("Free", Swarm.free(p).size());
        if (!Reserve.data(p).isEmpty()) {
            t.put("Reserve", Reserve.data(p).copy());
            t.putInt("ReserveDist", Reserve.distance(p));
        }
        Component offer = offerText(p);
        if (offer != null) t.putString("Offer", Component.Serializer.toJson(offer));
        return t;
    }
}
