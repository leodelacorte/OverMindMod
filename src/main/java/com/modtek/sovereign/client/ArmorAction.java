package com.modtek.sovereign.client;

import com.modtek.sovereign.network.ModNetworking;
import com.modtek.sovereign.network.PerkActionPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/** Acoes da armadura: as mesmas na roda de acoes e nas teclas diretas (que vem sem tecla definida). */
public enum ArmorAction {
    ARMOR(() -> ModNetworking.sendToServer(new ModNetworking.ToggleArmorPacket())),
    MASK(() -> ModNetworking.sendToServer(new ModNetworking.ToggleMaskPacket())),
    CAPE(() -> ModNetworking.sendToServer(new ModNetworking.ToggleCapePacket())),
    OVERLOAD(() -> perk(PerkActionPacket.OVERLOAD)),
    MARK(() -> perk(PerkActionPacket.MARK)),
    REPAIR(() -> perk(PerkActionPacket.REPAIR)),
    COLLECT(() -> perk(PerkActionPacket.COLLECT)),
    CAMERA(() -> {
        FlightEffects.cameraBank = !FlightEffects.cameraBank;
        var player = Minecraft.getInstance().player;
        if (player != null) player.displayClientMessage(Component.translatable(FlightEffects.cameraBank ? "message.modtek.camera_bank.on" : "message.modtek.camera_bank.off"), true);
    });

    private final Runnable action;

    ArmorAction(Runnable action) {
        this.action = action;
    }

    /** So faz sentido para quem veste a armadura. */
    public boolean clothes() { return this == ARMOR || this == MASK || this == CAPE; }

    public void run() {
        action.run();
    }

    public Component label() {
        return Component.translatable("gui.modtek.wheel." + name().toLowerCase(java.util.Locale.ROOT));
    }

    private static void perk(int id) {
        ModNetworking.sendToServer(new PerkActionPacket(id));
    }
}
