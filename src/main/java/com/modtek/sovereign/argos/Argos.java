package com.modtek.sovereign.argos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
/** Stub para modulo opcional Argos removido do pacote exportado. */
public final class Argos {
    private Argos() {}
    public enum Perk { NONE, OVERLOAD, COLLECT, MARK, REPAIR, SHIELD, THRUST }
    public enum Protocol { AIM, OVERLOAD, COLLECT, MARK, REPAIR, SHIELD, THRUST }
    public static boolean installed(ItemStack s) { return false; }
    public static boolean active(Player p, Perk perk) { return false; }
    public static boolean on(Player p, Perk perk) { return false; }
    public static boolean runs(Player p, Protocol pr) { return false; }
    public static float dmgBoost(Player p) { return 1.0f; }
    public static boolean canLock(Player p) { return false; }
}
