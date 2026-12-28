package com.modtek.datacenter;

import com.modtek.ModTek;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.event.level.ExplosionEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Invalida o cache de topologia da rede de dados quando um bloco de rede entra ou sai do mundo. */
@Mod.EventBusSubscriber(modid = ModTek.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class DataNetworkEvents {
    private DataNetworkEvents() {}

    @SubscribeEvent
    public static void onPlace(BlockEvent.EntityPlaceEvent e) {
        if (e.getPlacedBlock().getBlock() instanceof DataLinkBlock) DataNetwork.invalidate();
    }

    @SubscribeEvent
    public static void onBreak(BlockEvent.BreakEvent e) {
        if (e.getState().getBlock() instanceof DataLinkBlock) DataNetwork.invalidate();
    }

    @SubscribeEvent
    public static void onExplode(ExplosionEvent.Detonate e) {
        DataNetwork.invalidate();
    }
}
