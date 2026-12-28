package com.modtek.sovereign.artillery;
import com.modtek.sovereign.energy.ForgedMetal;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
/** Stubs minimos para armas planetarias removidas do pacote exportado. */
public final class PlanetaryImbue {
    private PlanetaryImbue() {}
    public static ForgedMetal alloy(Player p) { return null; }
    public static String elementLabel(ForgedMetal m) { return ""; }
    public static void onHit(Player p, LivingEntity target, Vec3 at, ArmWeapon w, boolean beam) {}
    public static void onImpact(Player p, LivingEntity target, Vec3 at, ArmWeapon w, boolean slam) {}
}
