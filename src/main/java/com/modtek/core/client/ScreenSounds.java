package com.modtek.core.client;

import com.modtek.ModTek;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Clique de abrir/fechar em toda tela de maquina do ModTek (sons gui.open / gui.close). */
@Mod.EventBusSubscriber(modid = ModTek.MOD_ID, value = Dist.CLIENT)
public final class ScreenSounds {
    private ScreenSounds() {}

    private static boolean ours(Object screen) {
        return screen instanceof AbstractContainerScreen<?> && screen.getClass().getName().startsWith("com.modtek.");
    }

    private static void play(String id) {
        SoundEvent ev = com.modtek.core.ModSounds.get(id);
        if (ev != null) Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(ev, 1f, 0.5f));
    }

    @SubscribeEvent
    public static void opening(ScreenEvent.Opening e) {
        if (ours(e.getNewScreen()) && !ours(e.getCurrentScreen())) play("gui.open");
    }

    @SubscribeEvent
    public static void closing(ScreenEvent.Closing e) {
        if (ours(e.getScreen())) play("gui.close");
    }
}
