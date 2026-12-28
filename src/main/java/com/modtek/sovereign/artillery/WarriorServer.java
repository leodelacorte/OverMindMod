package com.modtek.sovereign.artillery;

import com.modtek.sovereign.item.Mecha;
import com.modtek.ModTek;
import com.modtek.sovereign.energy.MetalCosts;
import com.modtek.sovereign.energy.MetalReserve;
import com.modtek.sovereign.network.ArtilleryFxPacket;
import com.modtek.sovereign.network.ModNetworking;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * As quatro armas da Injeção do Guerreiro: a lâmina corta em arco, a marreta racha o chão e joga para o
 * alto, o chicote agarra de longe e puxa, as garras rasgam depressa (e escalam, do lado do cliente).
 */
@Mod.EventBusSubscriber(modid = ModTek.MOD_ID)
public final class WarriorServer {
    private static final int BLADE_REST = 9;
    private static final int CLAW_REST = 4;
    private static final int HAMMER_WINDUP = 10;
    private static final int HAMMER_REST = 40;
    private static final int WHIP_REST = 22;
    private static final double WHIP_RANGE = 14.0D;

    private static final class State {
        ArmWeapon weapon = ArmWeapon.NONE;
        int rest;
        int windup;
        float sentMeter = -1.0F;
    }

    private static final Map<UUID, State> STATES = new HashMap<>();

    private WarriorServer() {
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)) {
            return;
        }
        ArmWeapon weapon = player.isAlive() && !player.isSpectator() ? ArmWeapon.equipped(player) : ArmWeapon.NONE;
        if (!weapon.melee()) {
            STATES.remove(player.getUUID());
            return;
        }
        State s = STATES.computeIfAbsent(player.getUUID(), id -> new State());
        if (s.weapon != weapon) {
            // Trocar de arma não pula a recarga, só cancela o golpe armado
            s.weapon = weapon;
            s.windup = 0;
            s.sentMeter = -1.0F;
        }
        if (s.rest > 0) {
            s.rest--;
        }
        if (s.windup > 0) {
            if (--s.windup == 0) {
                slam(player);
            }
        } else if (s.rest == 0 && ArtilleryServer.firing(player)) {
            attack(player, s, weapon);
        }
        float meter = weapon == ArmWeapon.HAMMER ? s.rest / (float) HAMMER_REST
                : weapon == ArmWeapon.WHIP ? s.rest / (float) WHIP_REST : 0.0F;
        if (Math.abs(meter - s.sentMeter) > 0.02F || (meter == 0.0F && s.sentMeter != 0.0F)) {
            ModNetworking.sendToPlayer(player, new ArtilleryFxPacket(ArtilleryFxPacket.METER, player.getId(), meter,
                    new double[]{meter > 0.0F ? 1 : 0}));
            s.sentMeter = meter;
        }
    }

    private static void attack(ServerPlayer player, State s, ArmWeapon weapon) {
        switch (weapon) {
            case BLADE -> {
                if (feed(player, MetalCosts.BLADE)) {
                    s.rest = BLADE_REST;
                    swing(player, weapon);
                    sweep(player, weapon, 3.9D, 0.35D, 9.0F, 0.5D);
                    sound(player, com.modtek.sovereign.registry.ModSounds.BLADE_SWISH.get(), 1.0F, 0.8F);
                }
            }
            case CLAWS -> {
                if (feed(player, MetalCosts.CLAW)) {
                    s.rest = CLAW_REST;
                    swing(player, weapon);
                    sweep(player, weapon, 3.1D, 0.55D, 4.0F, 0.15D);
                    sound(player, com.modtek.sovereign.registry.ModSounds.BLADE_SWISH.get(), 0.6F, 1.6F);
                }
            }
            case HAMMER -> {
                if (feed(player, MetalCosts.HAMMER)) {
                    s.rest = HAMMER_REST;
                    s.windup = HAMMER_WINDUP;
                    swing(player, weapon);
                    sound(player, com.modtek.sovereign.registry.ModSounds.BLADE_SWISH.get(), 0.8F, 0.6F);
                }
            }
            case WHIP -> {
                if (feed(player, MetalCosts.WHIP)) {
                    s.rest = WHIP_REST;
                    swing(player, weapon);
                    lash(player);
                }
            }
            default -> {
            }
        }
    }

    private static boolean feed(ServerPlayer player, float amount) {
        if (MetalReserve.spend(player, amount)) {
            return true;
        }
        if (player.tickCount % 20 == 0) {
            player.displayClientMessage(Component.translatable("text.modtek.warrior_server.1"), true);
        }
        return false;
    }

    private static void swing(ServerPlayer player, ArmWeapon weapon) {
        ModNetworking.sendToTrackingAndSelf(player,
                new ArtilleryFxPacket(ArtilleryFxPacket.SWING, player.getId(), weapon.ordinal(), new double[0]));
    }

    /** Fere tudo num leque à frente (com efeito elemental do metal líquido imbuído!). */
    private static void sweep(ServerPlayer player, ArmWeapon weapon, double reach, double cone, float damage, double push) {
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle();
        for (LivingEntity target : around(player, player.position(), reach)) {
            Vec3 to = target.getBoundingBox().getCenter().subtract(eye);
            if (to.length() <= reach + target.getBbWidth() && (to.length() < 1.2D || to.normalize().dot(look) > cone)
                    && player.hasLineOfSight(target)) {
                ArtilleryServer.damage(player, target, player.damageSources().playerAttack(player), damage, false);
                target.knockback(push, player.getX() - target.getX(), player.getZ() - target.getZ());
                PlanetaryImbue.onHit(player, target, target.getBoundingBox().getCenter(), weapon, false);
            }
        }
    }

    /** A marreta acerta o chão logo à frente: quem estiver perto é ferido e jogado para cima. */
    private static void slam(ServerPlayer player) {
        Vec3 look = player.getLookAngle();
        Vec3 flat = new Vec3(look.x, 0.0D, look.z);
        flat = flat.lengthSqr() < 1.0E-4D ? Vec3.ZERO : flat.normalize().scale(2.2D);
        Vec3 top = player.position().add(flat.scale(Mecha.widen(player))).add(0.0D, 1.2D * Mecha.heighten(player), 0.0D);
        HitResult ground = player.level().clip(new ClipContext(top, top.add(0.0D, -5.0D, 0.0D), ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, player));
        Vec3 at = ground.getType() == HitResult.Type.MISS ? top.add(0.0D, -1.2D, 0.0D) : ground.getLocation();
        for (LivingEntity target : around(player, at, 4.5D)) {
            ArtilleryServer.damage(player, target, player.damageSources().playerAttack(player), 13.0F, false);
            target.setDeltaMovement(target.getDeltaMovement().x, 0.75D, target.getDeltaMovement().z);
            target.hurtMarked = true;
        }
        PlanetaryImbue.onImpact(player, null, at, ArmWeapon.HAMMER, true);
        ModNetworking.sendToTrackingAndSelf(player,
                new ArtilleryFxPacket(ArtilleryFxPacket.SLAM, player.getId(), 4.5F, new double[]{at.x, at.y, at.z}));
        player.level().playSound(null, at.x, at.y, at.z, com.modtek.sovereign.registry.ModSounds.IMPACT_HEAVY.get(), SoundSource.PLAYERS, 1.0F, 0.6F);
        player.level().playSound(null, at.x, at.y, at.z, com.modtek.sovereign.registry.ModSounds.IMPACT_HEAVY.get(), SoundSource.PLAYERS, 0.6F, 1.3F);
    }

    /** O chicote vai até o primeiro bicho na mira e o puxa para perto. */
    private static void lash(ServerPlayer player) {
        Vec3 eye = player.getEyePosition();
        Vec3 far = eye.add(player.getLookAngle().scale(WHIP_RANGE));
        HitResult wall = player.level().clip(new ClipContext(eye, far, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        Vec3 reach = wall.getType() == HitResult.Type.MISS ? far : wall.getLocation();
        LivingEntity hit = player.serverLevel().getEntitiesOfClass(LivingEntity.class, new AABB(eye, reach).inflate(1.5D),
                        e -> ArtilleryServer.canHit(player, e) && e.getBoundingBox().inflate(0.55D).clip(eye, reach).isPresent())
                .stream().min(Comparator.comparingDouble(e -> e.distanceToSqr(eye))).orElse(null);
        Vec3 end = reach;
        if (hit != null) {
            end = hit.getBoundingBox().getCenter();
            ArtilleryServer.damage(player, hit, player.damageSources().playerAttack(player), 6.0F, false);
            Vec3 pull = player.position().add(0.0D, 0.4D, 0.0D).subtract(hit.position());
            double distance = pull.length();
            hit.setDeltaMovement(pull.normalize().scale(Math.min(1.8D, 0.35D + distance * 0.13D)).add(0.0D, 0.3D, 0.0D));
            hit.hurtMarked = true;
            hit.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 30, 2, false, false));
            PlanetaryImbue.onHit(player, hit, end, ArmWeapon.WHIP, false);
        }
        ModNetworking.sendToTrackingAndSelf(player, new ArtilleryFxPacket(ArtilleryFxPacket.LASH, player.getId(),
                hit != null ? 1.0F : 0.0F, new double[]{end.x, end.y, end.z}));
        sound(player, com.modtek.sovereign.registry.ModSounds.CHAIN_RATTLE.get(), 1.4F, 0.7F);
        sound(player, com.modtek.sovereign.registry.ModSounds.WHIP_CRACK.get(), 0.7F, 0.6F);
    }

    private static List<LivingEntity> around(ServerPlayer player, Vec3 center, double radius) {
        return player.serverLevel().getEntitiesOfClass(LivingEntity.class, new AABB(center, center).inflate(radius),
                e -> ArtilleryServer.canHit(player, e) && e.position().distanceTo(center) <= radius + e.getBbWidth());
    }

    private static void sound(ServerPlayer player, SoundEvent sound, float volume, float pitch) {
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), sound, SoundSource.PLAYERS, volume, pitch);
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        STATES.remove(event.getEntity().getUUID());
    }
}
