package com.modtek.powers.cymatic;

import com.modtek.ModTek;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Contra-frequencia: enquanto ativa, ataques de mobs da frequencia sintonizada causam so 20% do dano. */
@Mod.EventBusSubscriber(modid = ModTek.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class CymaticEvents {
    private CymaticEvents() {}

    @SubscribeEvent
    public static void onHurt(LivingHurtEvent e) {
        if (!(e.getEntity() instanceof Player p) || e.getSource().getEntity() == null) return;
        var pd = p.getPersistentData();
        if (pd.getLong("ModTekCounterUntil") < p.level().getGameTime()) return;
        if (Resonance.of(e.getSource().getEntity().getType()) == pd.getInt("ModTekCounterHz")) e.setAmount(e.getAmount() * 0.2f);
    }
}
