package com.modtek.sovereign.sentinel;

import com.modtek.ModTek;
import com.modtek.sovereign.energy.MetalCosts;
import com.modtek.sovereign.energy.MetalReserve;
import com.modtek.sovereign.item.SovereignArmorItem;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Coletor: ligado, o metal da armadura puxa os itens soltos num raio de 8 blocos. Gasta metal so enquanto puxa. */
@Mod.EventBusSubscriber(modid = ModTek.MOD_ID)
public final class SentinelServer {
    public static final double RADIUS = 8;
    private static final String ON = "ModTekCollector";

    private SentinelServer() {}

    public static void toggleCollect(ServerPlayer p) {
        if (!SovereignArmorItem.hasFullSet(p)) return;
        boolean on = !p.getPersistentData().getBoolean(ON);
        p.getPersistentData().putBoolean(ON, on);
        p.displayClientMessage(Component.translatable(on ? "message.modtek.collector.on" : "message.modtek.collector.off"), true);
    }

    @SubscribeEvent
    public static void onTick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.player instanceof ServerPlayer p) || !p.getPersistentData().getBoolean(ON)
                || p.isSpectator() || !p.isAlive() || !SovereignArmorItem.hasFullSet(p)) return;
        boolean pay = p.tickCount % 20 == 0, pulled = false;
        if (MetalReserve.fraction(p) <= 0) return;
        Vec3 to = p.position().add(0, 0.6, 0);
        for (ItemEntity it : p.level().getEntitiesOfClass(ItemEntity.class, p.getBoundingBox().inflate(RADIUS))) {
            // "PreventRemoteMovement": sinal usado por esteiras e imas de outros mods para nao tirar o item delas
            if (!it.isAlive() || it.hasPickUpDelay() || it.getPersistentData().getBoolean("PreventRemoteMovement")) continue;
            Vec3 d = to.subtract(it.position());
            it.setDeltaMovement(d.normalize().scale(Math.min(0.45, d.length() * 0.25)));
            it.hasImpulse = true;
            pulled = true;
        }
        if (pay && pulled) MetalReserve.drain(p, MetalCosts.SENTINEL_UPKEEP);
    }
}
