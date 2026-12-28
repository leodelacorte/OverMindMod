package com.modtek.sovereign.artillery;

import com.modtek.sovereign.item.SovereignArmorItem;
import com.modtek.sovereign.registry.ModItems;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.Arrays;

/**
 * Armas em que o metal líquido se transforma depois de uma injeção. Cada injeção traz um arsenal de quatro e
 * o peitoral guarda uma por vez. A posição na lista é o número usado em {@code WeaponShapes}.
 */
public enum ArmWeapon {
    NONE(""),
    MINIGUN("artillery"),
    CANNON("artillery"),
    LANCES("artillery"),
    MISSILES("artillery"),
    BLADE("warrior"),
    HAMMER("warrior"),
    WHIP("warrior"),
    CLAWS("warrior"),
    VOLT_CARBINE("zarkio"),
    ARC_CANNON("zarkio"),
    LIGHTNING_LANCES("zarkio"),
    SPARK_DARTS("zarkio"),
    PRISM_RIFLE("kiral"),
    FOCUS_LASER("kiral"),
    MIRROR_BLADES("kiral"),
    REFRACT_MISSILES("kiral"),
    THORN_BURST("tarnio"),
    SAP_CANNON("tarnio"),
    PETRIFIED_LANCES("tarnio"),
    SPORE_SWARM("tarnio"),
    PRESSURE_CANNON("barkon"),
    TECTONIC_BEAM("barkon"),
    BASALT_LANCES("barkon"),
    TECTONIC_CHARGES("barkon"),
    CRYO_SMG("sulen"),
    GLACIAL_JET("sulen"),
    ICE_SPIKES("sulen"),
    MIST_TORPEDOES("sulen");

    /** Tag no peitoral com a injeção aplicada. */
    public static final String TAG_INJECTION = "Injection";
    public static final String ARTILLERY = "artillery";
    public static final String WARRIOR = "warrior";
    public static final String ZARKIO = "zarkio";
    public static final String KIRAL = "kiral";
    public static final String TARNIO = "tarnio";
    public static final String BARKON = "barkon";
    public static final String SULEN = "sulen";
    /** Arma montada no braço (0 = braço normal) e a última usada. */
    public static final String TAG_WEAPON = "ArmWeapon";
    public static final String TAG_LAST = "LastArmWeapon";

    private final String injection;

    ArmWeapon(String injection) { this.injection = injection; }

    private String key() { return "weapon.modtek." + name().toLowerCase(java.util.Locale.ROOT); }

    public Component displayName() { return Component.translatable(key()); }

    public Component hint() { return Component.translatable(key() + ".hint"); }

    /** Arma de corpo a corpo, do Guerreiro. */
    public boolean melee() {
        return WARRIOR.equals(injection);
    }

    public boolean belongsTo(String kind) {
        return this != NONE && injection.equals(kind);
    }

    public static ArmWeapon byIndex(int index) {
        return index > 0 && index < values().length ? values()[index] : NONE;
    }

    /** As quatro armas de uma injeção. */
    public static ArmWeapon[] arsenal(String kind) {
        return Arrays.stream(values()).filter(weapon -> weapon.belongsTo(kind)).toArray(ArmWeapon[]::new);
    }

    /**
     * Injeção do peitoral: metais planetários (Zárkio, Kíral, Tárnio, Bárkon, Súlen) liberam
     * seu arsenal exclusivo de 4 skills de Metal Líquido + Elemento no [V]!
     */
    public static String injection(ItemStack chest) {
        if (!chest.is(ModItems.SOVEREIGN_CHESTPLATE.get())) {
            return "";
        }
        com.modtek.sovereign.energy.ForgedMetal alloy = com.modtek.sovereign.energy.ForgedMetal.of(chest);
        if (alloy == com.modtek.sovereign.energy.ForgedMetal.ZARKIO) return ZARKIO;
        if (alloy == com.modtek.sovereign.energy.ForgedMetal.KIRAL) return KIRAL;
        if (alloy == com.modtek.sovereign.energy.ForgedMetal.TARNIO) return TARNIO;
        if (alloy == com.modtek.sovereign.energy.ForgedMetal.BARKON) return BARKON;
        if (alloy == com.modtek.sovereign.energy.ForgedMetal.SULEN) return SULEN;
        return chest.hasTag() ? chest.getTag().getString(TAG_INJECTION) : "";
    }

    public static boolean isInjected(ItemStack chest) {
        return arsenal(injection(chest)).length > 0;
    }

    /** Arma montada agora; nenhuma se a armadura está escondida, sem metal ou sem a injeção dela. */
    public static ArmWeapon equipped(Player player) {
        ItemStack chest = com.modtek.surgery.BodyArmor.part(player, EquipmentSlot.CHEST);
        if (!isInjected(chest) || chest.getTag().getBoolean(SovereignArmorItem.TAG_HIDDEN)
                || com.modtek.sovereign.energy.MetalReserve.get(chest) <= 0.0F) {
            return NONE;
        }
        ArmWeapon weapon = byIndex(chest.getTag().getInt(TAG_WEAPON));
        return weapon.belongsTo(injection(chest)) ? weapon : NONE;
    }
}
