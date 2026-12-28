package com.modtek.surgery;

import com.modtek.ModTek;
import com.modtek.core.ModNetwork;
import com.modtek.powers.cymatic.Resonance;
import com.modtek.powers.photonic.PrismGauntletItem;
import com.modtek.powers.photonic.SolidLightBlock;
import com.modtek.sovereign.artillery.ArtilleryServer;
import com.modtek.surgery.Rig.Module;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Luz solida, som e eco no corpo robotico: os tres poderes dos implantes, agora feitos de metal liquido e da carga do corpo. */
@Mod.EventBusSubscriber(modid = ModTek.MOD_ID)
public final class BodyWaves {
    /** Golpes que o Eco lembra, por quanto tempo, e de quanto em quanto tempo ele repete um. */
    private static final int BLOWS = 8, MEMORY = 120, STEP = 4;

    private record Blow(int target, float damage, long when) {}

    private static final Map<UUID, ArrayDeque<Blow>> HEARD = new ConcurrentHashMap<>(), PLAYING = new ConcurrentHashMap<>();
    private static boolean repeating;

    private BodyWaves() {}

    // ------------------------------------------------------------------ luz
    /** Ponte a frente; escada olhando para cima; plataforma olhando para baixo; domo agachado. */
    static String light(ServerPlayer p, int lv) {
        int mode = p.isShiftKeyDown() ? 5 : p.getXRot() < -30 ? 4 : p.getXRot() > 55 ? 2 : 0;
        List<BlockPos> shape = PrismGauntletItem.shape(p.level(), p, mode, lv / 4f);
        if (shape.isEmpty()) return "no_room";
        String no = RigPowers.pay(p, shape.size() * 100, RigPowers.metal(Module.LIGHT, lv));
        if (no != null) return no;
        for (BlockPos q : shape) SolidLightBlock.weave(p.level(), q, SolidLightBlock.Kind.SOLID, 100 + 100 * lv, p.getUUID());
        com.modtek.core.ModSounds.play(p.level(), p.blockPosition(), "photonic.weave", .8f, 1);
        return null;
    }

    // ------------------------------------------------------------------ som
    /** Num bloco: mostra atraves da pedra todos os iguais. No ar ou numa criatura: a batida do pe empurra e atordoa. */
    static String wave(ServerPlayer p, int lv) {
        HitResult h = RigPowers.aim(p, 6, false);
        String no = RigPowers.pay(p, 1_500 * lv, RigPowers.metal(Module.WAVE, lv));
        if (no != null) return no;
        if (h.getType() == HitResult.Type.BLOCK && !p.isShiftKeyDown()) {
            BlockState like = p.level().getBlockState(((BlockHitResult) h).getBlockPos());
            List<BlockPos> hits = same(p, like, 8 + 4 * lv);
            ModNetwork.sendTo(p, new ModNetwork.ResonanceScanPacket(hits));
            var ring = com.modtek.core.ModSounds.get("resonant_bell.ring");
            if (ring != null) p.level().playSound(null, p.blockPosition(), ring, SoundSource.PLAYERS, 1, .65f + Resonance.of(like.getBlock()) / 1000f);
            RigPowers.say(p, "wave", hits.size(), like.getBlock().getName());
            return null;
        }
        double r = 4 + 2 * lv;
        for (LivingEntity t : p.level().getEntitiesOfClass(LivingEntity.class, new AABB(p.blockPosition()).inflate(r, 3, r), x -> ArtilleryServer.canHit(p, x) && x.distanceTo(p) <= r)) {
            t.hurt(p.damageSources().playerAttack(p), 3 + 2 * lv);
            t.knockback(1 + .25 * lv, p.getX() - t.getX(), p.getZ() - t.getZ());
            t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40 + 20 * lv, 3));
            t.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 40 + 20 * lv, 1));
        }
        RigPowers.fx(p, RigPowers.FX_SLAM, p.position().add(0, .1, 0));
        return null;
    }

    /** Os blocos iguais a este por perto, do mais perto para o mais longe. */
    public static List<BlockPos> same(ServerPlayer p, BlockState like, int r) {
        List<BlockPos> hits = new ArrayList<>();
        for (BlockPos q : BlockPos.withinManhattan(p.blockPosition(), r, r, r)) {
            if (!p.level().isInWorldBounds(q) || !p.level().getBlockState(q).is(like.getBlock())) continue;
            hits.add(q.immutable());
            if (hits.size() >= 256) break;
        }
        return hits;
    }

    // ------------------------------------------------------------------ eco
    /** Grava o que o corpo acertou. Os golpes repetidos nao entram na gravacao. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onBlow(LivingDamageEvent e) {
        if (repeating || e.getAmount() <= 0 || !(e.getSource().getEntity() instanceof ServerPlayer p) || e.getEntity() == p || !PlayerBodyState.isSynthetic(p) || RigEffects.active(p, Module.ECHO) == 0) return;
        ArrayDeque<Blow> all = HEARD.computeIfAbsent(p.getUUID(), k -> new ArrayDeque<>());
        all.add(new Blow(e.getEntity().getId(), Math.min(40, e.getAmount()), p.level().getGameTime()));
        while (all.size() > BLOWS) all.poll();
    }

    static String echo(ServerPlayer p, int lv) {
        long now = p.level().getGameTime();
        ArrayDeque<Blow> all = HEARD.getOrDefault(p.getUUID(), new ArrayDeque<>());
        all.removeIf(b -> now < b.when || now - b.when > MEMORY);
        if (all.isEmpty()) return "echo_none";
        String no = RigPowers.pay(p, 2_000 * lv, RigPowers.metal(Module.ECHO, lv));
        if (no != null) return no;
        ArrayDeque<Blow> play = new ArrayDeque<>();
        int i = 0;
        for (Blow b : all) play.add(new Blow(b.target, b.damage * (.4f + .1f * lv), now + STEP * ++i));
        PLAYING.put(p.getUUID(), play);
        HEARD.remove(p.getUUID());
        RigPowers.say(p, "echo", play.size());
        return null;
    }

    static void tick(ServerPlayer p) {
        ArrayDeque<Blow> play = PLAYING.get(p.getUUID());
        if (play == null) return;
        while (!play.isEmpty() && play.peek().when <= p.level().getGameTime()) {
            Blow b = play.poll();
            if (!(p.level().getEntity(b.target) instanceof LivingEntity t) || !t.isAlive() || t.distanceTo(p) > 32 || !ArtilleryServer.canHit(p, t)) continue;
            repeating = true;
            try {
                t.invulnerableTime = 0;
                t.hurt(p.damageSources().playerAttack(p), b.damage);
            } finally {
                repeating = false;
            }
            RigPowers.fx(p, RigPowers.FX_ECHO, t.position().add(0, t.getBbHeight() * .6, 0));
        }
        if (play.isEmpty()) PLAYING.remove(p.getUUID());
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent e) {
        HEARD.remove(e.getEntity().getUUID());
        PLAYING.remove(e.getEntity().getUUID());
    }
}
