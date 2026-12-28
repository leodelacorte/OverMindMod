package com.modtek.surgery;

import com.modtek.ModTek;
import com.modtek.robotics.AiAndroidEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import javax.annotation.Nullable;
import java.util.Comparator;
import java.util.UUID;

/**
 * Corpo reserva: um segundo corpo do mesmo dono, dormindo de pe em qualquer lugar. Quando o corpo em uso seria destruido, a mente
 * pula para ele, com o inventario e a memoria. O corpo antigo fica caido onde estava, desligado, com nucleo e modulos dentro.
 */
@Mod.EventBusSubscriber(modid = ModTek.MOD_ID)
public final class Reserve {
    static final String KEY = "ModTekReserve";
    /** A transmissao gasta isto da carga do corpo reserva. */
    public static final int FE = 50_000;
    private static final TicketType<ChunkPos> TICKET = TicketType.create("modtek_reserve", Comparator.comparingLong(ChunkPos::toLong), 260);

    private Reserve() {}

    public static CompoundTag data(Player p) { return p.getPersistentData().getCompound(KEY); }

    public static boolean ready(Player p) { return data(p).hasUUID("Id") && data(p).getInt("Fe") >= FE; }

    private static void write(Player p, AiAndroidEntity b) {
        CompoundTag t = new CompoundTag();
        t.putUUID("Id", b.getUUID());
        t.putString("Name", b.aiName());
        t.putString("Dim", b.level().dimension().location().toString());
        t.putLong("Pos", b.blockPosition().asLong());
        t.putInt("Fe", b.energy());
        t.putInt("Metal", Math.round(b.metal() * 100));
        p.getPersistentData().put(KEY, t);
    }

    /** Marca o corpo mais perto como reserva, ou libera o que ja e. Devolve o que dizer. */
    public static Component toggle(ServerPlayer p) {
        AiAndroidEntity near = p.level().getEntitiesOfClass(AiAndroidEntity.class, new AABB(p.blockPosition()).inflate(8), b -> b.isAlive() && b.ownerUuid() != null && b.isOwner(p) && b.pilot() == null)
                .stream().min(Comparator.comparingDouble(b -> b.distanceToSqr(p))).orElse(null);
        if (near == null) return Component.translatable("ai.modtek.reserve.none_near");
        if (near.reserve()) {
            near.setReserve(false);
            if (data(p).hasUUID("Id") && data(p).getUUID("Id").equals(near.getUUID())) p.getPersistentData().remove(KEY);
            return Component.translatable("ai.modtek.reserve.off", near.aiName());
        }
        AiAndroidEntity old = find(p);
        if (old != null) old.setReserve(false);
        near.setJob(null);
        near.setTask(null);
        near.setReserve(true);
        write(p, near);
        return Component.translatable(near.energy() < FE ? "ai.modtek.reserve.on_weak" : "ai.modtek.reserve.on", near.aiName(), FE / 1000);
    }

    @Nullable
    private static ServerLevel level(ServerPlayer p) {
        ResourceLocation id = ResourceLocation.tryParse(data(p).getString("Dim"));
        return id == null ? null : p.server.getLevel(ResourceKey.create(Registries.DIMENSION, id));
    }

    @Nullable
    private static AiAndroidEntity find(ServerPlayer p) {
        ServerLevel l = level(p);
        return l != null && data(p).hasUUID("Id") && l.getEntity(data(p).getUUID("Id")) instanceof AiAndroidEntity b && b.isAlive() && b.reserve() && b.isOwner(p) ? b : null;
    }

    /** O corpo conta ao dono onde esta e como esta; se o dono escolheu outro, este acorda. */
    public static void second(AiAndroidEntity b) {
        ServerPlayer p = b.ownerUuid() == null || b.getServer() == null ? null : b.getServer().getPlayerList().getPlayer(b.ownerUuid());
        if (p == null) return;
        CompoundTag t = data(p);
        if (t.hasUUID("Id") && t.getUUID("Id").equals(b.getUUID())) write(p, b);
        else b.setReserve(false);
    }

    /** O corpo reserva foi destruido. */
    public static void lost(AiAndroidEntity b) {
        ServerPlayer p = b.ownerUuid() == null || b.getServer() == null ? null : b.getServer().getPlayerList().getPlayer(b.ownerUuid());
        if (p == null) return;
        if (!data(p).hasUUID("Id") || !data(p).getUUID("Id").equals(b.getUUID())) return;
        p.getPersistentData().remove(KEY);
        p.displayClientMessage(Component.translatable("ai.modtek.reserve.lost", b.aiName()).withStyle(net.minecraft.ChatFormatting.RED), false);
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onDeath(LivingDeathEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || e.getSource().is(DamageTypes.GENERIC_KILL)) return;
        if (SurgeryScene.waiting(p) || wake(p)) {
            p.setHealth(1);
            e.setCanceled(true);
        }
    }

    /** O corpo em uso acabou: comeca a transmissao para a reserva. Falso = nao ha reserva pronta, e a morte segue normal. */
    public static boolean wake(ServerPlayer p) {
        if (!PlayerBodyState.isSynthetic(p) || p.isSpectator() || !ready(p)) return false;
        ServerLevel to = level(p);
        if (to == null) return false;
        BodyForms.end(p, false);
        p.setHealth(1);
        p.clearFire();
        p.removeAllEffects();
        if (p.getY() < p.level().getMinBuildHeight() + 1) {                                        // no vazio: o corpo cai onde pisou por ultimo
            CompoundTag g = p.getPersistentData().getCompound(RigPowers.GROUND);
            boolean here = g.getString("Dim").equals(p.level().dimension().location().toString());
            p.teleportTo(here ? g.getDouble("X") : p.getX(), here ? g.getDouble("Y") + .1 : p.level().getMinBuildHeight() + 1, here ? g.getDouble("Z") : p.getZ());
        }
        ChunkPos c = new ChunkPos(BlockPos.of(data(p).getLong("Pos")));
        to.getChunkSource().addRegionTicket(TICKET, c, 2, c);                                      // acorda o pedaco do mundo onde ele esta
        boolean[] ok = {false};
        SurgeryScene.back(p, SurgeryScene.RESERVE, p.blockPosition(), p.position(), () -> ok[0] = swap(p), () -> {
            if (!ok[0] && p.isAlive()) {
                p.displayClientMessage(Component.translatable("ai.modtek.reserve.failed").withStyle(net.minecraft.ChatFormatting.RED), false);
                p.kill();
            }
        });
        return true;
    }

    /** Troca de corpo de verdade. */
    public static boolean swap(ServerPlayer p) {
        AiAndroidEntity next = find(p);
        if (next == null || next.energy() < FE) return false;
        CompoundTag pd = p.getPersistentData(), mind = BodyMind.mind(p);
        AiAndroidEntity old = BodyUnit.build(p, p.level());
        old.moveTo(p.getX(), p.getY(), p.getZ(), p.getYRot(), 0);
        old.setMode(AiAndroidEntity.MODE_GUARD);
        old.shutDown();
        p.serverLevel().addFreshEntity(old);
        if (mind != null) merge(mind, next.mind());                                                // o que ela aprendeu vai junto
        RigEffects.clear(p);
        next.setReserve(false);
        next.setEnergy(next.energy() - FE);
        float hp = next.getHealth() / next.getMaxHealth();
        BodyUnit.store(p, next);
        pd.remove(KEY);
        p.stopRiding();
        p.teleportTo((ServerLevel) next.level(), next.getX(), next.getY(), next.getZ(), next.getYRot(), 0);
        p.setDeltaMovement(Vec3.ZERO);
        p.fallDistance = 0;
        p.setHealth(Math.max(1, hp * p.getMaxHealth()));
        next.discard();
        PlayerBodyState.sync(p);
        RigPowers.fx(p, RigPowers.FX_BLINK, p.position().add(0, 1, 0));
        p.displayClientMessage(Component.translatable("ai.modtek.reserve.awake", old.blockPosition().getX(), old.blockPosition().getY(), old.blockPosition().getZ()).withStyle(net.minecraft.ChatFormatting.AQUA), false);
        return true;
    }

    /** Soma o que um sabe ao que o outro sabe: fica o maior de cada. */
    static void merge(CompoundTag from, CompoundTag to) {
        for (String k : from.getAllKeys()) {
            if (from.get(k) instanceof CompoundTag g) {
                CompoundTag have = to.getCompound(k);
                for (String i : g.getAllKeys()) if (g.contains(i, net.minecraft.nbt.Tag.TAG_ANY_NUMERIC)) have.putInt(i, Math.max(have.getInt(i), g.getInt(i)));
                to.put(k, have);
            } else to.put(k, from.get(k).copy());
        }
    }

    static void copy(CompoundTag from, CompoundTag to) {
        for (String k : new String[]{KEY, BodyForms.WAIT}) if (from.contains(k)) to.put(k, from.getCompound(k).copy());
    }

    /** Distancia ate ele, ou -1 em outra dimensao. */
    public static int distance(ServerPlayer p) {
        return data(p).getString("Dim").equals(p.level().dimension().location().toString()) ? (int) Math.sqrt(BlockPos.of(data(p).getLong("Pos")).distSqr(p.blockPosition())) : -1;
    }

    static UUID id(Player p) { return data(p).hasUUID("Id") ? data(p).getUUID("Id") : new UUID(0, 0); }
}
