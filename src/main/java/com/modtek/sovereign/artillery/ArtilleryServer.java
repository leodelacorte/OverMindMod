package com.modtek.sovereign.artillery;

import com.modtek.sovereign.item.Mecha;
import com.modtek.ModTek;
import com.modtek.sovereign.energy.MetalCosts;
import com.modtek.sovereign.energy.MetalReserve;
import com.modtek.sovereign.network.ArtilleryFxPacket;
import com.modtek.sovereign.network.ModNetworking;
import com.modtek.sovereign.registry.ModSounds;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Funcionamento das quatro armas de artilharia. Todas rendem perto do mesmo dano por segundo, cada uma
 * de um jeito: a minigun é contínua e esquenta, o canhão carrega e atravessa, as lanças acertam forte e
 * prendem, os mísseis perseguem. Nenhuma quebra blocos.
 */
@Mod.EventBusSubscriber(modid = ModTek.MOD_ID)
public final class ArtilleryServer {
    // Minigun
    private static final int SPIN_UP = 8;
    private static final float SHOT_DAMAGE = 2.5F;
    private static final float HEAT_PER_SHOT = 0.02F;
    private static final int OVERHEAT_TICKS = 60;
    // Canhão
    private static final int CHARGE_TICKS = 20;
    private static final int BEAM_TICKS = 30;
    private static final float BEAM_DAMAGE = 14.0F;
    private static final int CANNON_REST = 80;
    // Lanças e mísseis
    private static final int LANCE_REST = 70;
    private static final float LANCE_DAMAGE = 16.0F;
    private static final int MISSILE_REST = 100;
    private static final float MISSILE_DAMAGE = 9.0F;
    /** Sem aviso do cliente por este tempo, o gatilho é considerado solto. */
    private static final int TRIGGER_TIMEOUT = 25;

    private static int shotNumber;

    private static final class Shot {
        final ArmWeapon kind;
        Vec3 position;
        Vec3 velocity;
        int age;
        int targetId = -1;
        /** Número próprio, para o cliente desenhar o rastro de cada um. */
        final int id = shotNumber++;

        Shot(ArmWeapon kind, Vec3 position, Vec3 velocity) {
            this.kind = kind;
            this.position = position;
            this.velocity = velocity;
        }
    }

    private static final class State {
        ArmWeapon weapon = ArmWeapon.NONE;
        boolean trigger;
        long triggerSeen;
        int spin;
        float heat;
        int overheated;
        int charge;
        int beam;
        /** Recarga restante de cada arma, indexada pela arma. */
        final int[] rest = new int[ArmWeapon.values().length];
        /** Lanças ou mísseis que ainda vão sair na salva atual. */
        int volley;
        /** Quem estava na mira quando a salva de mísseis começou. */
        int lock = -1;
        final List<Shot> shots = new ArrayList<>();
        boolean sentShots;
        float sentMeter = -1.0F;
        int sentFlag = -1;
        boolean sentBeam;
        float sentCharge;
    }

    private static final Map<UUID, State> STATES = new HashMap<>();

    private ArtilleryServer() {
    }

    /** Pedido do cliente: 1 a 4 monta uma arma, 0 desmonta, -1 alterna com a última. */
    public static void select(ServerPlayer player, int request) {
        ItemStack chest = com.modtek.surgery.BodyArmor.part(player, EquipmentSlot.CHEST);
        if (!ArmWeapon.isInjected(chest)) {
            player.displayClientMessage(Component.translatable("text.modtek.artillery_server.1"), true);
            return;
        }
        String kind = ArmWeapon.injection(chest);
        int current = chest.getOrCreateTag().getInt(ArmWeapon.TAG_WEAPON);
        int next = request;
        if (request < 0) {
            ArmWeapon last = ArmWeapon.byIndex(chest.getTag().getInt(ArmWeapon.TAG_LAST));
            next = current != 0 ? 0 : (last.belongsTo(kind) ? last : ArmWeapon.arsenal(kind)[0]).ordinal();
        }
        if (next != 0 && !ArmWeapon.byIndex(next).belongsTo(kind)) {
            return;
        }
        if (next == current) {
            return;
        }
        if (next != 0 && !MetalReserve.spend(player, MetalCosts.FORM_WEAPON)) {
            player.displayClientMessage(Component.translatable("text.modtek.artillery_server.2"), true);
            return;
        }
        chest.getTag().putInt(ArmWeapon.TAG_WEAPON, next);
        if (next != 0) {
            chest.getTag().putInt(ArmWeapon.TAG_LAST, next);
        }
        String elem = PlanetaryImbue.elementLabel(PlanetaryImbue.alloy(player));
        player.displayClientMessage(next == 0 ? Component.translatable("message.modtek.arm.normal")
                : elem.isEmpty() ? Component.translatable("message.modtek.arm.weapon", ArmWeapon.byIndex(next).displayName()) : Component.translatable("message.modtek.arm.weapon_element", elem, ArmWeapon.byIndex(next).displayName()), true);
        sound(player, com.modtek.sovereign.registry.ModSounds.SERVO_CLOSE.get(), 0.8F, next == 0 ? 0.7F : 1.4F);
    }

    /** O gatilho está apertado (usado também pelas armas do Guerreiro). */
    static boolean firing(ServerPlayer player) {
        State state = STATES.get(player.getUUID());
        return state != null && state.trigger;
    }

    public static void trigger(ServerPlayer player, boolean down) {
        State state = STATES.computeIfAbsent(player.getUUID(), id -> new State());
        state.trigger = down;
        state.triggerSeen = player.level().getGameTime();
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)) {
            return;
        }
        ArmWeapon weapon = player.isAlive() && !player.isSpectator() ? ArmWeapon.equipped(player) : ArmWeapon.NONE;
        State state = STATES.get(player.getUUID());
        if (state == null) {
            if (weapon == ArmWeapon.NONE) {
                return;
            }
            state = new State();
            STATES.put(player.getUUID(), state);
        }
        if (state.weapon != weapon) {
            state.weapon = weapon;
            state.spin = 0;
            state.charge = 0;
            if (state.beam > 0) {
                // Trocar no meio do feixe não pula a recarga
                state.rest[ArmWeapon.CANNON.ordinal()] = CANNON_REST;
            }
            state.beam = 0;
            state.volley = 0;
            state.sentMeter = -1.0F;
        }
        if (player.level().getGameTime() - state.triggerSeen > TRIGGER_TIMEOUT) {
            state.trigger = false;
        }
        for (int i = 0; i < state.rest.length; i++) {
            state.rest[i] = Math.max(0, state.rest[i] - 1);
        }
        boolean firing = state.trigger && weapon != ArmWeapon.NONE;
        if (PlanetaryWeaponsServer.isPlanetary(weapon)) {
            PlanetaryWeaponsServer.tick(player, weapon, firing);
            minigun(player, state, false);
            cannon(player, state, false);
        } else {
            PlanetaryWeaponsServer.tick(player, ArmWeapon.NONE, false);
            minigun(player, state, firing && weapon == ArmWeapon.MINIGUN);
            cannon(player, state, firing && weapon == ArmWeapon.CANNON);
            if (weapon == ArmWeapon.LANCES) {
                lances(player, state, firing);
            } else if (weapon == ArmWeapon.MISSILES) {
                missiles(player, state, firing);
            }
        }
        flyShots(player, state);
        report(player, state);
    }

    /** As munições são o próprio metal da armadura. */
    private static boolean feed(ServerPlayer player, float amount) {
        if (MetalReserve.spend(player, amount)) {
            return true;
        }
        if (player.tickCount % 20 == 0) {
            player.displayClientMessage(Component.translatable("text.modtek.artillery_server.3"), true);
        }
        return false;
    }

    // ===================== Minigun =====================

    private static void minigun(ServerPlayer player, State s, boolean firing) {
        if (s.overheated > 0) {
            s.overheated--;
            s.heat = s.overheated / (float) OVERHEAT_TICKS;
            s.spin = 0;
            return;
        }
        if (!firing) {
            s.spin = 0;
            s.heat = Math.max(0.0F, s.heat - 0.015F);
            return;
        }
        s.spin++;
        if (s.spin < SPIN_UP || s.spin % 2 != 0 || !feed(player, MetalCosts.BULLET)) {
            return;
        }
        Vec3 eye = player.getEyePosition();
        Vec3 way = player.getLookAngle().add(player.getRandom().nextGaussian() * 0.018D,
                player.getRandom().nextGaussian() * 0.018D, player.getRandom().nextGaussian() * 0.018D).normalize();
        Vec3 end = clip(player, eye, eye.add(way.scale(48.0D)));
        LivingEntity hit = firstHit(player, eye, end, 0.25D);
        if (hit != null) {
            end = hit.getBoundingBox().inflate(0.25D).clip(eye, end).orElse(end);
            damage(player, hit, player.damageSources().indirectMagic(player, player), SHOT_DAMAGE, false);
            PlanetaryImbue.onHit(player, hit, end, ArmWeapon.MINIGUN, false);
        }
        fx(player, ArtilleryFxPacket.SHOT, hit != null ? 1.0F : 0.0F, end.x, end.y, end.z);
        s.heat += HEAT_PER_SHOT;
        if (s.heat >= 1.0F) {
            s.heat = 1.0F;
            s.overheated = OVERHEAT_TICKS;
            sound(player, com.modtek.sovereign.registry.ModSounds.LIQUID_HISS.get(), 1.0F, 0.9F);
        }
    }

    // ===================== Canhão de feixe =====================

    private static void cannon(ServerPlayer player, State s, boolean firing) {
        if (s.beam > 0) {
            if (s.beam % 5 == 0) {
                Vec3 eye = player.getEyePosition();
                Vec3 end = clip(player, eye, eye.add(player.getLookAngle().scale(40.0D)));
                for (LivingEntity target : along(player, eye, end, 0.9D)) {
                    damage(player, target, player.damageSources().indirectMagic(player, player), BEAM_DAMAGE, true);
                    PlanetaryImbue.onHit(player, target, center(target), ArmWeapon.CANNON, s.beam == BEAM_TICKS);
                }
            }
            if (--s.beam == 0) {
                s.rest[ArmWeapon.CANNON.ordinal()] = CANNON_REST;
            }
            return;
        }
        if (!firing || s.rest[ArmWeapon.CANNON.ordinal()] > 0) {
            s.charge = 0; // soltar antes da hora perde a carga
            return;
        }
        if (s.charge == 0) {
            sound(player, ModSounds.ENTROPY_BEAM.get(), 0.6F, 0.5F);
        }
        if (++s.charge >= CHARGE_TICKS) {
            s.charge = 0;
            if (!feed(player, MetalCosts.BEAM)) {
                s.rest[ArmWeapon.CANNON.ordinal()] = 20;
                return;
            }
            s.beam = BEAM_TICKS;
            sound(player, ModSounds.ENTROPY_BEAM.get(), 1.3F, 0.8F);
        }
    }

    // ===================== Lanças =====================

    private static void lances(ServerPlayer player, State s, boolean firing) {
        int index = ArmWeapon.LANCES.ordinal();
        if (s.volley == 0 && firing && s.rest[index] == 0 && feed(player, MetalCosts.LANCE_VOLLEY)) {
            s.volley = 12; // uma lança a cada 3 ticks, quatro no total
            s.rest[index] = LANCE_REST;
        }
        if (s.volley > 0 && s.volley-- % 3 == 0) {
            int number = s.volley / 3;
            Vec3 look = player.getLookAngle();
            Vec3 right = right(player);
            // Nascem atrás dos ombros e convergem para a mira
            Vec3 from = player.getEyePosition().add(right.scale((number % 2 == 0 ? 0.9D : -0.9D) * Mecha.widen(player)))
                    .add(0.0D, (0.25D + number / 2 * 0.35D) * Mecha.heighten(player), 0.0D).subtract(look.scale(0.5D));
            Vec3 aim = clip(player, player.getEyePosition(), player.getEyePosition().add(look.scale(48.0D)));
            LivingEntity near = firstHit(player, player.getEyePosition(), aim, 0.35D);
            if (near != null) {
                aim = center(near); // convergem no inimigo, nao na parede atras dele
            }
            if (clip(player, player.getEyePosition(), from).distanceToSqr(from) > 0.01D) {
                from = player.getEyePosition(); // encostado em parede
            }
            s.shots.add(new Shot(ArmWeapon.LANCES, from, aim.subtract(from).normalize().scale(2.6D)));
            sound(player, ModSounds.VOID_DASH.get(), 0.6F, 1.5F);
        }
    }

    // ===================== Mísseis =====================

    private static void missiles(ServerPlayer player, State s, boolean firing) {
        int index = ArmWeapon.MISSILES.ordinal();
        if (s.volley == 0 && firing && s.rest[index] == 0 && feed(player, MetalCosts.MISSILE_VOLLEY)) {
            s.volley = 16; // um míssil a cada 2 ticks, oito no total
            s.rest[index] = MISSILE_REST;
            LivingEntity aimed = aimed(player);
            s.lock = aimed == null ? -1 : aimed.getId();
        }
        if (s.volley > 0 && s.volley-- % 2 == 0) {
            int number = s.volley / 2;
            Vec3 right = right(player);
            double side = number % 2 == 0 ? 1.0D : -1.0D;
            Vec3 from = player.getEyePosition().add(right.scale(side * 0.55D * Mecha.widen(player))).add(0.0D, 0.15D * Mecha.heighten(player), 0.0D);
            // Saem abrindo um leque curto e logo viram para o alvo
            Vec3 start = player.getLookAngle().scale(0.6D).add(right.scale(side * (0.16D + number % 4 * 0.05D)))
                    .add(0.0D, 0.24D + number % 3 * 0.08D, 0.0D);
            Shot shot = new Shot(ArmWeapon.MISSILES, from, start);
            shot.targetId = pick(player, s, number);
            s.shots.add(shot);
            sound(player, ModSounds.VOID_DASH.get(), 0.45F, 1.9F);
        }
    }

    /** O alvo de um míssil: quem está na mira leva a salva inteira; sem mira certa, a maioria vai no mais central. */
    private static int pick(ServerPlayer player, State s, int number) {
        if (player.serverLevel().getEntity(s.lock) instanceof LivingEntity locked && locked.isAlive()) {
            return locked.getId();
        }
        java.util.List<LivingEntity> marked = com.modtek.sovereign.event.TargetMarking.marked(player);
        if (!marked.isEmpty()) {
            // A salva se reparte entre os alvos marcados
            return marked.get(number % marked.size()).getId();
        }
        LivingEntity aimed = aimed(player);
        if (aimed != null) {
            return aimed.getId();
        }
        List<LivingEntity> targets = targets(player);
        if (targets.isEmpty()) {
            return -1;
        }
        int other = number < 5 ? 0 : number - 4;
        return targets.get(other < targets.size() ? other : 0).getId();
    }

    /** Quem está bem debaixo da mira, qualquer bicho; com a mira assistida do ARGOS há mais folga. */
    public static LivingEntity aimed(ServerPlayer player) {
        double slack = com.modtek.sovereign.argos.Argos.runs(player, com.modtek.sovereign.argos.Argos.Protocol.AIM) ? 1.8D : 0.7D;
        Vec3 eye = player.getEyePosition();
        Vec3 end = clip(player, eye, eye.add(player.getLookAngle().scale(56.0D)));
        LivingEntity front = firstHit(player, eye, end, 0.1D);
        if (front != null) {
            return front; // bem na mira: o mais perto ganha
        }
        return along(player, eye, end, slack).stream().filter(player::hasLineOfSight)
                .max(Comparator.comparingDouble(e -> center(e).subtract(eye).normalize().dot(player.getLookAngle())))
                .orElse(null);
    }

    /** Monstros à frente, os mais próximos da mira primeiro. */
    private static List<LivingEntity> targets(ServerPlayer player) {
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle();
        return player.serverLevel().getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(48.0D),
                        e -> canHit(player, e) && hostile(player, e)
                                && center(e).subtract(eye).normalize().dot(look) > 0.75D && player.hasLineOfSight(e))
                .stream().sorted(Comparator.comparingDouble(e -> -center(e).subtract(eye).normalize().dot(look)))
                .toList();
    }

    private static boolean hostile(ServerPlayer player, LivingEntity entity) {
        return entity instanceof Enemy || entity instanceof net.minecraft.world.entity.Mob mob && mob.getTarget() == player;
    }

    // ===================== Projéteis em voo =====================

    private static void flyShots(ServerPlayer player, State s) {
        ServerLevel level = player.serverLevel();
        for (Iterator<Shot> it = s.shots.iterator(); it.hasNext(); ) {
            Shot shot = it.next();
            shot.age++;
            boolean missile = shot.kind == ArmWeapon.MISSILES;
            if (missile) {
                steer(player, level, shot);
            }
            Vec3 next = shot.position.add(shot.velocity);
            Vec3 end = clip(player, shot.position, next);
            LivingEntity hit = firstHit(player, shot.position, end, 0.35D);
            // Espoleta de proximidade: passar raspando no próprio alvo já detona
            if (hit == null && missile && level.getEntity(shot.targetId) instanceof LivingEntity target
                    && canHit(player, target)) {
                AABB near = target.getBoundingBox().inflate(0.9D);
                if (near.contains(shot.position) || near.clip(shot.position, end).isPresent()) {
                    hit = target;
                }
            }
            boolean wall = end.distanceToSqr(next) > 1.0E-4D;
            if (hit == null && !wall && shot.age < (missile ? 90 : 30)) {
                shot.position = next;
                continue;
            }
            it.remove();
            Vec3 at = hit != null ? hit.getBoundingBox().inflate(0.35D).clip(shot.position, end).orElse(center(hit)) : end;
            if (missile) {
                for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(2.4D),
                        e -> canHit(player, e))) {
                    damage(player, target, player.damageSources().indirectMagic(player, player), MISSILE_DAMAGE, true);
                }
                PlanetaryImbue.onImpact(player, hit, at, ArmWeapon.MISSILES, false);
                fx(player, ArtilleryFxPacket.BLAST, 2.4F, at.x, at.y, at.z);
                level.playSound(null, at.x, at.y, at.z, ModSounds.SEISMIC_SLAM.get(), SoundSource.PLAYERS, 0.5F, 1.6F);
            } else {
                if (hit != null) {
                    damage(player, hit, player.damageSources().indirectMagic(player, player), LANCE_DAMAGE, true);
                    hit.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 6, false, false));
                }
                PlanetaryImbue.onImpact(player, hit, at, ArmWeapon.LANCES, false);
                fx(player, ArtilleryFxPacket.BLAST, 0.8F, at.x, at.y, at.z);
                level.playSound(null, at.x, at.y, at.z, com.modtek.sovereign.registry.ModSounds.IMPACT_HEAVY.get(), SoundSource.PLAYERS, 0.9F, 0.8F);
            }
        }
    }

    /**
     * O míssil guiado: vira para o alvo prevendo para onde ele anda, freia nas curvas fechadas, sobe para
     * passar por cima do que estiver na frente e, se o alvo morrer, procura outro.
     */
    private static void steer(ServerPlayer player, ServerLevel level, Shot shot) {
        if (shot.age < 3) {
            return;
        }
        LivingEntity target = level.getEntity(shot.targetId) instanceof LivingEntity living && canHit(player, living)
                ? living : null;
        if (target == null && shot.targetId >= 0) {
            target = level.getEntitiesOfClass(LivingEntity.class, new AABB(shot.position, shot.position).inflate(14.0D),
                            e -> canHit(player, e) && hostile(player, e)).stream()
                    .min(Comparator.comparingDouble(e -> e.distanceToSqr(shot.position))).orElse(null);
            shot.targetId = target == null ? -1 : target.getId();
        }
        double speed = Math.min(1.5D, 0.65D + shot.age * 0.06D);
        Vec3 goal;
        if (target != null) {
            Vec3 at = center(target);
            Vec3 motion = new Vec3(target.getX() - target.xo, (target.getY() - target.yo) * 0.4D, target.getZ() - target.zo);
            goal = at.add(motion.scale(Math.min(8.0D, at.distanceTo(shot.position) / speed)));
        } else {
            Vec3 eye = player.getEyePosition();
            goal = clip(player, eye, eye.add(player.getLookAngle().scale(56.0D)));
        }
        double distance = goal.distanceTo(shot.position);
        double agility = distance < 6.0D ? 1.0D : Math.min(0.85D, 0.22D + (shot.age - 3) * 0.06D);
        Vec3 wanted = goal.subtract(shot.position).normalize();
        Vec3 heading = shot.velocity.normalize().scale(1.0D - agility).add(wanted.scale(agility)).normalize();
        if (distance > 5.0D && shot.age < 30) {
            Vec3 probe = shot.position.add(heading.scale(2.5D));
            if (clip(player, shot.position, probe).distanceToSqr(probe) > 0.01D) {
                heading = heading.add(0.0D, 0.9D, 0.0D).normalize();
            }
        }
        // Em curva fechada anda devagar, para não passar do alvo e ficar orbitando
        speed *= 0.45D + 0.55D * Math.max(0.0D, heading.dot(wanted));
        shot.velocity = heading.scale(Math.min(speed, Math.max(0.35D, distance)));
    }

    // ===================== Avisos ao cliente =====================

    private static void report(ServerPlayer player, State s) {
        if (!PlanetaryWeaponsServer.hasActiveProjectiles(player) && (!s.shots.isEmpty() || s.sentShots)) {
            double[] data = new double[s.shots.size() * 8];
            for (int i = 0; i < s.shots.size(); i++) {
                Shot shot = s.shots.get(i);
                double[] values = {shot.kind.ordinal(), shot.position.x, shot.position.y, shot.position.z,
                        shot.velocity.x, shot.velocity.y, shot.velocity.z, shot.id};
                System.arraycopy(values, 0, data, i * 8, 8);
            }
            fx(player, ArtilleryFxPacket.PROJECTILES, 0.0F, data);
            s.sentShots = !s.shots.isEmpty();
        }
        float charge = s.charge / (float) CHARGE_TICKS;
        if (!PlanetaryWeaponsServer.isPlanetary(s.weapon)) {
            boolean beam = s.beam > 0;
            if (beam != s.sentBeam || (beam && s.beam % 10 == 0)) {
                fx(player, ArtilleryFxPacket.BEAM, beam ? 1.0F : 0.0F);
                s.sentBeam = beam;
            }
            if (charge != s.sentCharge) {
                fx(player, ArtilleryFxPacket.CHARGE, charge);
                s.sentCharge = charge;
            }
        }
        if (s.weapon.melee() || PlanetaryWeaponsServer.isPlanetary(s.weapon)) {
            return; // a barra do Guerreiro e das armas planetárias é enviada por seus próprios controladores
        }
        // Barra da mira, só para o próprio jogador: calor, carga ou recarga
        float meter;
        int flag = 0;
        switch (s.weapon) {
            case MINIGUN -> {
                meter = s.heat;
                flag = s.overheated > 0 ? 1 : 0;
            }
            case CANNON -> {
                int rest = s.rest[ArmWeapon.CANNON.ordinal()];
                meter = rest > 0 ? rest / (float) CANNON_REST : charge;
                flag = rest > 0 ? 1 : 0;
            }
            case LANCES -> {
                meter = s.rest[ArmWeapon.LANCES.ordinal()] / (float) LANCE_REST;
                flag = meter > 0.0F ? 1 : 0;
            }
            case MISSILES -> {
                meter = s.rest[ArmWeapon.MISSILES.ordinal()] / (float) MISSILE_REST;
                flag = meter > 0.0F ? 1 : 0;
            }
            default -> meter = 0.0F;
        }
        if (Math.abs(meter - s.sentMeter) > 0.015F || flag != s.sentFlag || (meter == 0.0F && s.sentMeter != 0.0F)) {
            ModNetworking.sendToPlayer(player,
                    new ArtilleryFxPacket(ArtilleryFxPacket.METER, player.getId(), meter, new double[]{flag}));
            s.sentMeter = meter;
            s.sentFlag = flag;
        }
    }

    private static void fx(ServerPlayer player, int kind, float value, double... data) {
        ModNetworking.sendToTrackingAndSelf(player, new ArtilleryFxPacket(kind, player.getId(), value, data));
    }

    private static void sound(ServerPlayer player, SoundEvent sound, float volume, float pitch) {
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), sound, SoundSource.PLAYERS,
                volume, pitch);
    }

    // ===================== Alvos e dano =====================

    public static boolean canHit(ServerPlayer owner, LivingEntity target) {
        if (target == owner || !target.isAlive() || target.isSpectator() || target instanceof ArmorStand) {
            return false;
        }
        if (target instanceof OwnableEntity pet && owner.getUUID().equals(pet.getOwnerUUID())) {
            return false;
        }
        if (target instanceof com.modtek.robotics.AiAndroidEntity body && owner.getUUID().equals(body.ownerUuid())) return false;   // os seus outros corpos
        return !(target instanceof Player other) || (!other.isCreative() && owner.canHarmPlayer(other));
    }

    /** Fere ignorando a invulnerabilidade do golpe anterior; a minigun não empurra. */
    static void damage(ServerPlayer owner, LivingEntity target, DamageSource source, float amount,
                               boolean knockback) {
        Vec3 motion = target.getDeltaMovement();
        target.invulnerableTime = 0;
        target.hurt(source, amount);
        if (!knockback) {
            target.setDeltaMovement(motion);
        }
    }

    private static Vec3 center(LivingEntity entity) {
        return entity.position().add(0.0D, entity.getBbHeight() * 0.5D, 0.0D);
    }

    private static Vec3 right(ServerPlayer player) {
        double yaw = Math.toRadians(player.getYRot());
        return new Vec3(-Math.cos(yaw), 0.0D, -Math.sin(yaw));
    }

    private static Vec3 clip(ServerPlayer player, Vec3 from, Vec3 to) {
        HitResult hit = player.level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, player));
        return hit.getType() == HitResult.Type.MISS ? to : hit.getLocation();
    }

    private static List<LivingEntity> along(ServerPlayer player, Vec3 from, Vec3 to, double width) {
        return player.serverLevel().getEntitiesOfClass(LivingEntity.class, new AABB(from, to).inflate(width + 1.0D),
                e -> canHit(player, e) && (e.getBoundingBox().inflate(width).clip(from, to).isPresent()
                        || e.getBoundingBox().inflate(width).contains(from)));
    }

    private static LivingEntity firstHit(ServerPlayer player, Vec3 from, Vec3 to, double width) {
        return along(player, from, to, width).stream()
                .min(Comparator.comparingDouble(e -> e.distanceToSqr(from))).orElse(null);
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        STATES.remove(event.getEntity().getUUID());
        PlanetaryWeaponsServer.clear(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void onDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        STATES.remove(event.getEntity().getUUID());
        PlanetaryWeaponsServer.clear(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void onStopping(ServerStoppingEvent event) {
        STATES.clear();
        PlanetaryWeaponsServer.clearAll();
    }
}
