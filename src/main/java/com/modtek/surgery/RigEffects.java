package com.modtek.surgery;

import com.modtek.ModTek;
import com.modtek.core.ModNetwork;
import com.modtek.robotics.AiAndroidEntity;
import com.modtek.surgery.Rig.Module;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.common.ForgeMod;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;

import java.util.UUID;

/** O que o nucleo e os modulos fazem, com o jogador ou com a IA no controle. Sem carga, nada funciona. */
@Mod.EventBusSubscriber(modid = ModTek.MOD_ID)
public final class RigEffects {
    private static final String SHIELD = "ModTekShield", WAIT = "ModTekShieldWait";
    /** Pontos de dano que o escudo segura em cada Mk. */
    private static final int[] SHIELD_MAX = {0, 20, 40, 70, 120};
    /** Espera depois de um golpe e depois de quebrar, em ticks. */
    public static final int HIT_WAIT = 100, BREAK_WAIT = 240;
    /** FE por ponto de escudo refeito, vezes o Mk. */
    public static final int SHIELD_FE = 500;
    private static final int[] SOLAR = {0, 60, 160, 400, 1_000};
    private static final UUID SPEED = UUID.fromString("b9a4c0de-6d0b-4d5f-8a51-3f0a7c1e2d01"), DASH = UUID.fromString("b9a4c0de-6d0b-4d5f-8a51-3f0a7c1e2d03"), STEP = UUID.fromString("b9a4c0de-6d0b-4d5f-8a51-3f0a7c1e2d02");

    private RigEffects() {}

    // ------------------------------------------------------------------ energia de quem for
    private static int energy(LivingEntity e) { return e instanceof AiAndroidEntity b ? b.energy() : e instanceof Player p ? RobotBody.battery(p) : 0; }

    private static void add(LivingEntity e, int fe) {
        if (e instanceof AiAndroidEntity b) b.setEnergy(b.energy() + fe);
        else if (e instanceof Player p && !(fe < 0 && p.getAbilities().instabuild)) RobotBody.setBattery(p, RobotBody.battery(p) + fe);
    }

    private static boolean robot(LivingEntity e) { return e instanceof AiAndroidEntity || e instanceof Player p && PlayerBodyState.isSynthetic(p); }

    /** Paga com a carga do corpo; no criativo e de graca. */
    public static boolean spend(LivingEntity e, int fe) {
        if (e instanceof Player p && p.getAbilities().instabuild) return true;
        if (energy(e) < fe) return false;
        add(e, -fe);
        return true;
    }

    static int stored(LivingEntity e) { return energy(e); }

    /** Mk valendo agora: precisa de carga. */
    public static int active(LivingEntity e, Module m) { return e.level().isClientSide || robot(e) && energy(e) > 0 ? Rig.of(e).active(m) : 0; }

    // ------------------------------------------------------------------ escudo
    public static int shieldMax(LivingEntity e) { return SHIELD_MAX[active(e, Module.SHIELD)] * (marked(e, Docking.Mark.CRYSTAL) ? 5 : 4) / 4; }

    static boolean marked(LivingEntity e, Docking.Mark m) { return robot(e) && Rig.of(e).has(m); }

    public static float shield(LivingEntity e) { return Math.min(shieldMax(e), e.getPersistentData().getFloat(SHIELD)); }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onDamage(LivingDamageEvent e) {
        LivingEntity who = e.getEntity();
        if (who.level().isClientSide || e.getAmount() <= 0 || !robot(who) || e.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        int lv = active(who, Module.SHIELD);
        if (lv == 0) return;
        float have = shield(who), held = Math.min(have, e.getAmount());
        boolean broke = have > 0 && held >= have;
        var data = who.getPersistentData();
        data.putLong(WAIT, Math.max(data.getLong(WAIT), who.level().getGameTime() + (broke ? BREAK_WAIT : HIT_WAIT)));
        if (held <= 0) return;
        data.putFloat(SHIELD, have - held);
        e.setAmount(e.getAmount() - held);
        com.modtek.core.ModSounds.play(who.level(), who.blockPosition(), broke ? "alarm.warn" : "photonic.weave", broke ? .7f : .35f, broke ? .6f : 1.6f);
        if (broke && who.level() instanceof ServerLevel sl) sl.sendParticles(ParticleTypes.END_ROD, who.getX(), who.getY() + 1, who.getZ(), 40, .5, .8, .5, .18);
        send(who);
    }

    // ------------------------------------------------------------------ uma vez por segundo
    public static void second(LivingEntity e) {
        BodyLink.second(e);
        Rig r = Rig.of(e);
        int make = r.power().makes, sun = active(e, Module.SOLAR);
        if (sun > 0 && e.level().isDay() && !e.level().isRaining() && e.level().canSeeSky(e.blockPosition().above())) make += SOLAR[sun];
        if (make > 0) add(e, make);
        if (marked(e, Docking.Mark.ELECTRO) && energy(e) > 0) SkinLayer.refill(e, 1);
        int lv = active(e, Module.SHIELD), max = shieldMax(e);
        float have = shield(e);
        if (lv > 0 && have < max && e.level().getGameTime() >= e.getPersistentData().getLong(WAIT)) {
            boolean free = e instanceof Player p && p.getAbilities().instabuild;
            float more = Math.min(max - have, Math.max(1, max * .08f));
            if (!free) more = Math.min(more, Math.max(0, energy(e) - 2_000) / (float) (SHIELD_FE * lv));      // nunca zera a bateria por causa do escudo
            if (more > 0) {
                e.getPersistentData().putFloat(SHIELD, have + more);
                add(e, -Math.round(more * SHIELD_FE * lv));
            }
        }
        legs(e, active(e, Module.LEGS));
        send(e);
    }

    /** Saiu do corpo: os bonus dele ficam nele. */
    public static void clear(LivingEntity e) {
        legs(e, 0);
        dash(e, 0);
        e.getPersistentData().remove(SHIELD);
        e.getPersistentData().remove(WAIT);
    }

    private static void legs(LivingEntity e, int lv) {
        modifier(e, Attributes.MOVEMENT_SPEED, SPEED, lv * .08, AttributeModifier.Operation.MULTIPLY_BASE);
        modifier(e, ForgeMod.STEP_HEIGHT_ADDITION.get(), STEP, lv >= 2 ? .5 : 0, AttributeModifier.Operation.ADDITION);
    }

    /** Bonus da super corrida, de 0 a 1.6. */
    static void dash(LivingEntity e, double amount) { modifier(e, Attributes.MOVEMENT_SPEED, DASH, amount, AttributeModifier.Operation.MULTIPLY_BASE); }

    static void modifier(LivingEntity e, Attribute what, UUID id, double amount, AttributeModifier.Operation op) {
        var a = e.getAttribute(what);
        if (a == null) return;
        var have = a.getModifier(id);
        if ((have == null ? 0 : have.getAmount()) == amount) return;
        if (have != null) a.removeModifier(id);
        if (amount != 0) a.addTransientModifier(new AttributeModifier(id, "ModTek rig", amount, op));
    }

    // ------------------------------------------------------------------ bracos
    @SubscribeEvent
    public static void onHit(LivingHurtEvent e) {
        if (!(e.getSource().getDirectEntity() instanceof LivingEntity who) || who.level().isClientSide || !robot(who)) return;
        int lv = active(who, Module.SERVO);
        if (lv == 0) return;
        e.setAmount(e.getAmount() * (1 + .15f * lv));
        add(who, -100 * lv);
    }

    /** Roda nos dois lados: a rachadura do bloco tem que bater com o servidor. */
    @SubscribeEvent
    public static void onDig(PlayerEvent.BreakSpeed e) {
        int lv = active(e.getEntity(), Module.SERVO);
        if (lv > 0) e.setNewSpeed(e.getNewSpeed() * (1 + .25f * lv));
    }

    /** Carga e escudo para quem ve este corpo. */
    public static void send(LivingEntity e) {
        int fe = energy(e), cap = Rig.of(e).power().capacity;
        ModNetwork.CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> e), new ModNetwork.BatteryPacket(e.getId(), RobotBody.percent(fe, cap), fe, Math.round(shield(e)), shieldMax(e)));
    }
}
