package com.modtek.sovereign.client;
import com.modtek.sovereign.client.armor.ArmorMesh;
import net.minecraft.world.entity.player.Player;
/** Stubs minimos para MechaClient / MechaPlates / MechaRig. */
public final class MechaClient {
    private MechaClient() {}
    public static float progress(Player p, float pt) { return 0.0f; }
    public static float ease(float x) { return x; }
    public static double heighten(Player p, float pt) { return 1.0; }
    public static double widen(Player p, float pt) { return 1.0; }
}
