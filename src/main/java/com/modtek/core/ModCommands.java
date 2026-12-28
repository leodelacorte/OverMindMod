package com.modtek.core;

import com.modtek.ModTek;
import com.modtek.ai.ModNetworkSavedData;
import com.modtek.datacenter.DataNetwork;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Comandos administrativos do ModTek:
 * - /modtek perf -> exibe metricas de performance da rede de dados, memoria JVM e redes tek:// publicadas.
 */
@Mod.EventBusSubscriber(modid = ModTek.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class ModCommands {
    private ModCommands() {}

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("modtek")
                .then(Commands.literal("perf")
                        .executes(ctx -> {
                            Runtime rt = Runtime.getRuntime();
                            long usedMb = (rt.totalMemory() - rt.freeMemory()) / (1024 * 1024);
                            long maxMb = rt.maxMemory() / (1024 * 1024);
                            int nets = ModNetworkSavedData.get(ctx.getSource().getServer()).all().size();
                            long scans = DataNetwork.scanCount();
                            double avgUs = DataNetwork.avgScanMicros();
                            ctx.getSource().sendSuccess(() -> Component.literal(
                                    "[OverMind Perf] JVM: " + usedMb + "/" + maxMb + " MB | Redes tek://: " + nets
                                            + " | Scans DataNetwork: " + scans + " (" + String.format("%.1f", avgUs) + " µs/scan)")
                                    .withStyle(ChatFormatting.AQUA), false);
                            return 1;
                        })));
    }
}
