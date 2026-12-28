package com.modtek.powers;

import com.modtek.ModTek;
import com.modtek.core.ModNetwork;
import com.modtek.datacenter.DataNetwork;
import com.modtek.surgery.ImplantData;
import com.modtek.surgery.PlayerImplants;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Fase 5, base comum: a cada segundo o Sinal de quem tem chip de pilar recarrega {@value #RECHARGE} se estiver ao
 * alcance de uma rede publicada (Roteador 64 blocos / Antena global) com Data-Center online. Sincroniza so quando muda.
 */
@Mod.EventBusSubscriber(modid = ModTek.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class SignalEvents {
    public static final int RECHARGE = 250;

    private SignalEvents() {}

    @SubscribeEvent
    public static void onTick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.player instanceof ServerPlayer sp) || sp.tickCount % 20 != 0) return;
        ImplantData d = PlayerImplants.data(sp);
        if (!d.anyPillar() || d.signal() >= ImplantData.MAX_SIGNAL) return;
        if (DataNetwork.reachable((ServerLevel) sp.level(), sp.blockPosition()) == null) return;
        d.setSignal(d.signal() + RECHARGE);
        ModNetwork.sendTo(sp, ModNetwork.SyncImplantsPacket.of(sp));
    }
}
