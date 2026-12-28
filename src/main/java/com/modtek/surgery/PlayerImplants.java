package com.modtek.surgery;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;

/**
 * Fachada dos chips do jogador (mesma API de antes), agora sobre a capability {@link ImplantData}.
 * {@link #migrateLegacy} traz os implantes do formato antigo (NBT persistente do jogador) na primeira entrada.
 */
public final class PlayerImplants {
    private static final String LEGACY = "ModTekImplants", LEGACY_OFF = "ModTekImplantsOff";

    private PlayerImplants() {}

    public static ImplantData data(Player p) {
        return p.getCapability(ImplantData.CAP).orElseGet(ImplantData::new);
    }

    public static boolean has(Player p, ImplantType t) {
        return data(p).has(t);
    }

    public static boolean isEnabled(Player p, ImplantType t) {
        return data(p).enabled(t);
    }

    public static void setEnabled(Player p, ImplantType t, boolean on) {
        data(p).setEnabled(t, on);
    }

    /** Instala (com calibracao 100) ou remove. */
    public static void set(Player p, ImplantType t, boolean installed) {
        if (installed) data(p).install(t, 100);
        else data(p).remove(t);
    }

    public static int calibration(Player p, ImplantType t) {
        return data(p).calibration(t);
    }

    public static int load(Player p) {
        return data(p).load();
    }

    public static int count(Player p) {
        return data(p).count();
    }

    public static void copy(Player from, Player to) {
        from.reviveCaps();
        data(to).copyFrom(data(from));
        from.invalidateCaps();
    }

    /** Converte o formato antigo (antes da capability) e apaga as chaves velhas. */
    public static void migrateLegacy(Player p) {
        CompoundTag pd = p.getPersistentData();
        if (!pd.contains(LEGACY)) return;
        CompoundTag on = pd.getCompound(LEGACY), off = pd.getCompound(LEGACY_OFF);
        for (ImplantType t : ImplantType.values()) {
            if (on.getBoolean(t.id)) {
                data(p).install(t, 100);
                if (off.getBoolean(t.id)) data(p).setEnabled(t, false);
            }
        }
        pd.remove(LEGACY);
        pd.remove(LEGACY_OFF);
    }
}
