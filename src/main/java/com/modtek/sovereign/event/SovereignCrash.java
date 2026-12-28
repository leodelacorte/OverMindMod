package com.modtek.sovereign.event;

import com.modtek.sovereign.item.SovereignArmorItem;
import com.modtek.sovereign.item.SovereignDamage;
import com.modtek.sovereign.network.ModNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.ForgeEventFactory;

/** Colisão em voo turbo: explosão que abre cratera, fere quem está perto e avaria a armadura. */
@net.minecraftforge.fml.common.Mod.EventBusSubscriber(modid = com.modtek.ModTek.MOD_ID)
public final class SovereignCrash {
    public static final float MIN_SPEED = 1.2F;
    private static final float MAX_SPEED = 3.2F;
    private static final String TAG_LAST_CRASH = "SovereignLastCrash";
    private static final EquipmentSlot[] ARMOR = {
            EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

    private SovereignCrash() {
    }

    /**
     * Explosão real (quebra blocos e causa dano, poupando quem bateu), executada direto no servidor
     * para não enviar as partículas e o som do Minecraft: o visual é o do próprio mod.
     */
    private static void explode(ServerLevel level, ServerPlayer player, float power) {
        Vec3 center = player.position().add(0.0D, 0.6D, 0.0D).add(player.getLookAngle().scale(1.3D));
        float radius = 2.5F + 4.0F * power;
        Explosion explosion = new Explosion(level, player, center.x, center.y, center.z, radius,
                false, Explosion.BlockInteraction.DESTROY_WITH_DECAY);
        if (ForgeEventFactory.onExplosionStart(level, explosion)) {
            return;
        }
        explosion.explode();
        explosion.finalizeExplosion(false);
    }

    // ---- o servidor mede o voo: o cliente avisa a batida, mas nao escolhe a forca dela
    private static final int PEAK_TICKS = 20;
    private static final class Pace {
        Vec3 last;
        double peak;
        long at;
    }
    private static final java.util.Map<java.util.UUID, Pace> PACE = new java.util.HashMap<>();

    /** Guarda a maior velocidade (blocos por tick) que o servidor viu no ultimo segundo; teleporte nao conta. */
    public static void track(ServerPlayer player, long now) {
        Pace p = PACE.computeIfAbsent(player.getUUID(), k -> new Pace());
        double v = p.last == null ? 0 : player.position().distanceTo(p.last);
        p.last = player.position();
        if (v < 10 && v >= p.peak || now - p.at > PEAK_TICKS || now < p.at) {
            p.peak = v < 10 ? v : 0;
            p.at = now;
        }
    }

    /** Velocidade aceita: a informada, limitada pela medida (com folga para atraso da rede). */
    static float believable(ServerPlayer player, float reported) {
        Pace p = PACE.get(player.getUUID());
        return p == null || !Float.isFinite(reported) ? 0f : (float) Math.min(reported, p.peak * 1.3 + 0.15);
    }

    @net.minecraftforge.eventbus.api.SubscribeEvent
    public static void onTick(net.minecraftforge.event.TickEvent.PlayerTickEvent e) {
        if (e.phase == net.minecraftforge.event.TickEvent.Phase.END && e.player instanceof ServerPlayer p) track(p, p.level().getGameTime());
    }

    @net.minecraftforge.eventbus.api.SubscribeEvent
    public static void onLogout(net.minecraftforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent e) {
        PACE.remove(e.getEntity().getUUID());
    }

    public static void trigger(ServerPlayer player, float reported) {
        float reportedSpeed = believable(player, reported);
        if (!SovereignArmorItem.canArmorFly(player) || !(reportedSpeed >= MIN_SPEED)) {
            return;
        }
        ServerLevel level = player.serverLevel();
        long now = level.getGameTime();
        long last = player.getPersistentData().getLong(TAG_LAST_CRASH);
        if (last != 0L && now >= last && now - last < 40L) {
            return;
        }
        player.getPersistentData().putLong(TAG_LAST_CRASH, now);
        // Parte do metal se espalha na batida; fechar os buracos custa o resto (ver MetalEvents)
        com.modtek.sovereign.energy.MetalReserve.drain(player, com.modtek.sovereign.energy.MetalCosts.CRASH);
        float power = Mth.clamp(reportedSpeed, MIN_SPEED, MAX_SPEED) / MAX_SPEED;

        for (EquipmentSlot slot : ARMOR) {
            ItemStack stack = com.modtek.surgery.BodyArmor.part(player, slot);
            if (stack.isEmpty()) {
                continue;
            }
            stack.getOrCreateTag().putLong(SovereignDamage.TAG_DAMAGED_UNTIL, now + SovereignDamage.REPAIR_TICKS);
            if (stack.isDamageableItem() && !player.isCreative()) {
                // Desgasta bastante, mas nunca chega a destruir a peça
                int wear = (int) (stack.getMaxDamage() * 0.12F * power) + 5;
                wear = Math.min(wear, stack.getMaxDamage() - stack.getDamageValue() - 1);
                if (wear > 0) {
                    stack.setDamageValue(stack.getDamageValue() + wear);
                }
            }
        }

        explode(level, player, power);
        level.playSound(null, player.blockPosition(), com.modtek.sovereign.registry.ModSounds.SEISMIC_SLAM.get(),
                net.minecraft.sounds.SoundSource.PLAYERS, 1.4F, 0.7F);
        level.playSound(null, player.blockPosition(), com.modtek.sovereign.registry.ModSounds.IMPACT_METAL.get(),
                net.minecraft.sounds.SoundSource.PLAYERS, 1.2F, 0.6F);

        Vec3 look = player.getLookAngle();
        ModNetworking.sendToTrackingAndSelf(player, new ModNetworking.SyncCosmicVfxPacket(
                player.getId(), ModNetworking.SyncCosmicVfxPacket.VFX_CRASH, 0xFF8A2A,
                player.getX(), player.getY() + 0.9D, player.getZ(), look.x, look.y, look.z));
        player.displayClientMessage(Component.translatable("text.modtek.sovereign_crash.1")
                .withStyle(ChatFormatting.RED), true);
    }
}
