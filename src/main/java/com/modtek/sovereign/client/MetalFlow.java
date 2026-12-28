package com.modtek.sovereign.client;

import com.modtek.ModTek;
import com.modtek.sovereign.energy.MetalReserve;
import com.modtek.sovereign.item.SovereignArmorItem;
import com.modtek.sovereign.registry.ModItems;
import com.modtek.sovereign.sentinel.Sentinel;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * Para onde vai o metal líquido: a armadura divide a reserva entre as partes que estão à mostra. Recolher o
 * capacete (M) ou a capa (N) solta o metal deles, que escorre e refaz o que estiver faltando no resto; o drone
 * no ar leva um pedaço. O desenho anda aos poucos até o novo valor, então repor o metal refaz a armadura
 * escorrendo. Isso muda só o que aparece: o combustível continua sendo o da reserva.
 */
@Mod.EventBusSubscriber(modid = ModTek.MOD_ID, value = Dist.CLIENT)
public final class MetalFlow {
    /** Fatia da reserva que o capacete e a capa ocupam quando estão à mostra. */
    private static final float HELMET_SHARE = 0.18F;
    private static final float CAPE_SHARE = 0.16F;
    /** Quanto o desenho anda por tick: do vazio ao cheio em uns três segundos. */
    private static final float SPEED = 0.016F;

    /** Por jogador: o valor desenhado no tick anterior e no atual. */
    private static final Map<Player, float[]> SHOWN = new WeakHashMap<>();

    private MetalFlow() {
    }

    /** Metal liberado pelas partes recolhidas, em fração da reserva cheia; acompanha a animação. */
    public static float freed(LivingEntity wearer, float partialTick) {
        if (!(wearer instanceof Player player)
                || !com.modtek.surgery.BodyArmor.part(player, EquipmentSlot.CHEST).is(ModItems.SOVEREIGN_CHESTPLATE.get())) {
            return 0.0F;
        }
        float freed = (1.0F - LiquidAssembly.capeDeploy(player, partialTick)) * CAPE_SHARE;
        if (com.modtek.surgery.BodyArmor.part(player, EquipmentSlot.HEAD).getItem() instanceof SovereignArmorItem) {
            freed += (1.0F - LiquidAssembly.progress(player, EquipmentSlot.HEAD, partialTick)) * HELMET_SHARE;
        }
        return freed;
    }

    /** Quanto de armadura o metal consegue manter formado, de 0 a 1. */
    public static float coverage(LivingEntity wearer, float partialTick) {
        float[] shown = wearer instanceof Player player ? SHOWN.get(player) : null;
        return shown == null ? target(wearer, partialTick) : Mth.lerp(partialTick, shown[0], shown[1]);
    }

    private static float target(LivingEntity wearer, float partialTick) {
        float reserve = MetalReserve.fraction(wearer);
        // Sem metal nenhum não há o que realocar
        if (reserve <= 0.0F) {
            return 0.0F;
        }
        boolean away = Sentinel.isOut(com.modtek.surgery.BodyArmor.part(wearer, EquipmentSlot.CHEST));
        // O drone no ar faz falta mesmo com a reserva cheia
        float base = away ? Math.min(reserve, 0.76F) - Sentinel.SHARE : reserve;
        return Math.max(0.0F, Math.min(1.0F, base + freed(wearer, partialTick)));
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (event.phase != TickEvent.Phase.END || mc.isPaused()) {
            return;
        }
        if (mc.level == null) {
            SHOWN.clear();
            return;
        }
        for (Player player : mc.level.players()) {
            float goal = target(player, 1.0F);
            float[] shown = SHOWN.get(player);
            if (shown == null) {
                SHOWN.put(player, new float[]{goal, goal});
            } else {
                shown[0] = shown[1];
                shown[1] += Mth.clamp(goal - shown[1], -SPEED, SPEED);
            }
        }
    }
}
