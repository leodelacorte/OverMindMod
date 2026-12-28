package com.modtek.sovereign.artillery;
import net.minecraft.world.entity.player.Player;
/** Stub minimo para PlanetaryWeaponsServer. */
public final class PlanetaryWeaponsServer {
    private PlanetaryWeaponsServer() {}
    public static boolean isPlanetary(ArmWeapon w) { return false; }
    public static void tick(Player p, ArmWeapon w, boolean firing) {}
    public static boolean hasActiveProjectiles(Player p) { return false; }
    public static void clear(java.util.UUID id) {}
    public static void clearAll() {}
}
