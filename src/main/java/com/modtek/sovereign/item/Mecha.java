package com.modtek.sovereign.item;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
/** Stub para modulo opcional removido do pacote exportado. */
public final class Mecha {
    public static final double SCALE = 1.0D;
    public static final double SCALE_Y = 1.0D;
    private Mecha() {}
    public static boolean active(Player p) { return false; }
    public static boolean active(ItemStack s) { return false; }
    public static boolean armed(Player p) { return false; }
    public static boolean armed(ItemStack s) { return false; }
    public static boolean unlocked(ItemStack s) { return false; }
    public static int mode(ItemStack s) { return 0; }
    public static boolean flying(Player p) { return false; }
    public static double heighten(Player p) { return 1.0; }
    public static double heighten(Player p, float pt) { return 1.0; }
    public static double widen(Player p) { return 1.0; }
    public static double widen(Player p, float pt) { return 1.0; }
    public static float scale(Player p) { return 1.0f; }
    public static float boost(Player p) { return 1.0f; }
}
