package com.modtek.sovereign.event;

import com.modtek.ModTek;
import com.modtek.sovereign.capability.ModPlayerState;
import com.modtek.sovereign.energy.MetalCosts;
import com.modtek.sovereign.energy.MetalReserve;
import com.modtek.sovereign.item.SovereignArmorItem;
import com.modtek.sovereign.network.ModNetworking;
import com.modtek.sovereign.registry.ModItems;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.ProjectileImpactEvent;
import net.minecraftforge.event.entity.living.LivingFallEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Eventos de combate e sobrevivência da Armadura Tecnomágica:
 * - Imunidade a queda com o Set Completo
 */
@Mod.EventBusSubscriber(modid = ModTek.MOD_ID)
public final class SovereignEvents {
    private SovereignEvents() {
    }

    /** Paga uma proteção com metal. No cliente só confere se haveria o bastante. */
    private static boolean power(Player player, float cost) {
        if (player instanceof ServerPlayer server) {
            return MetalReserve.spend(server, cost);
        }
        return MetalReserve.fraction(player) * MetalReserve.MAX >= MetalReserve.cost(player, cost);
    }

    @SubscribeEvent
    public static void onLivingFall(LivingFallEvent event) {
        if (event.getEntity() instanceof Player player && SovereignArmorItem.hasFullSet(player)) {
            // A proteção nunca falha; o que ela gasta para amortecer é que sai da reserva
            if (player instanceof ServerPlayer server && event.getDistance() > 3.0F) {
                MetalReserve.drain(server, Math.min(MetalCosts.FALL_LIMIT, (event.getDistance() - 3.0F) * MetalCosts.FALL_PER_BLOCK));
            }
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onLivingHurt(LivingHurtEvent event) {
        if (!(event.getEntity() instanceof Player player) || player.level().isClientSide) return;
        if (event.getSource().getSourcePosition() == null) return;
        // Sem ModPlayerState opcional: protecao de capa desativada ate integracao futura
    }
}
