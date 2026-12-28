package com.modtek.core;

import com.modtek.ModTek;
import net.minecraft.advancements.Advancement;
import net.minecraft.advancements.AdvancementProgress;
import net.minecraft.server.level.ServerPlayer;

/** Concede conquistas baseadas em acao real (ex.: salvar site no Editor Web, concluir IA v4.0). */
public final class AdvancementHelper {
    private AdvancementHelper() {}

    public static void award(ServerPlayer player, String id) {
        if (player == null || player.getServer() == null) return;
        Advancement adv = player.getServer().getAdvancements().getAdvancement(ModTek.id(id));
        if (adv == null) return;
        AdvancementProgress prog = player.getAdvancements().getOrStartProgress(adv);
        if (!prog.isDone()) {
            for (String crit : prog.getRemainingCriteria()) {
                player.getAdvancements().award(adv, crit);
            }
        }
    }
}
