package com.modtek.sovereign.registry;

import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;

import java.util.function.Supplier;

/**
 * Ponte para os sons ja registrados pelo {@link com.modtek.core.ModSounds} (a partir do sounds.json),
 * mantendo o contrato {@code .get()} sem duplicar registros no Forge.
 */
public final class ModSounds {
    private static Supplier<SoundEvent> sound(String id, SoundEvent fallback) {
        return () -> {
            SoundEvent s = com.modtek.core.ModSounds.get(id);
            return s != null ? s : fallback;
        };
    }

    public static final Supplier<SoundEvent> VOID_DASH = sound("void_dash", SoundEvents.ENDERMAN_TELEPORT);
    public static final Supplier<SoundEvent> ENTROPY_BEAM = sound("entropy_beam", SoundEvents.BEACON_ACTIVATE);
    public static final Supplier<SoundEvent> CHRONOS_REWIND = sound("chronos_rewind", SoundEvents.BEACON_DEACTIVATE);
    public static final Supplier<SoundEvent> SEISMIC_SLAM = sound("seismic_slam", SoundEvents.GENERIC_EXPLODE);
    public static final Supplier<SoundEvent> ASTRAL_SUMMON = sound("astral_summon", SoundEvents.ENCHANTMENT_TABLE_USE);
    public static final Supplier<SoundEvent> TRANSMUTE_CAST = sound("transmute_cast", SoundEvents.AMETHYST_BLOCK_RESONATE);

    public static final Supplier<SoundEvent> INJECT_STAB = sound("inject_stab", SoundEvents.IRON_GOLEM_HURT);
    public static final Supplier<SoundEvent> INJECT_FLOW = sound("inject_flow", SoundEvents.BREWING_STAND_BREW);
    public static final Supplier<SoundEvent> INJECT_POWER = sound("inject_power", SoundEvents.BEACON_POWER_SELECT);

    public static final Supplier<SoundEvent> IMPACT_HEAVY = sound("impact_heavy", SoundEvents.ANVIL_LAND);
    public static final Supplier<SoundEvent> IMPACT_METAL = sound("impact_metal", SoundEvents.IRON_GOLEM_HURT);
    public static final Supplier<SoundEvent> ENERGY_PULSE = sound("energy_pulse", SoundEvents.BEACON_AMBIENT);
    public static final Supplier<SoundEvent> ENERGY_CHARGE = sound("energy_charge", SoundEvents.RESPAWN_ANCHOR_CHARGE);
    public static final Supplier<SoundEvent> SERVO_OPEN = sound("servo_open", SoundEvents.PISTON_EXTEND);
    public static final Supplier<SoundEvent> SERVO_CLOSE = sound("servo_close", SoundEvents.PISTON_CONTRACT);
    public static final Supplier<SoundEvent> LIQUID_POUR = sound("liquid_pour", SoundEvents.BUCKET_EMPTY_LAVA);
    public static final Supplier<SoundEvent> LIQUID_HISS = sound("liquid_hiss", SoundEvents.FIRE_EXTINGUISH);
    public static final Supplier<SoundEvent> FORGE_HAMMER = sound("forge_hammer", SoundEvents.ANVIL_USE);
    public static final Supplier<SoundEvent> CHIME = sound("chime", SoundEvents.AMETHYST_BLOCK_CHIME);
    public static final Supplier<SoundEvent> UI_CLICK = sound("ui_click", SoundEvents.UI_BUTTON_CLICK.value());
    public static final Supplier<SoundEvent> PICKUP_BLIP = sound("pickup_blip", SoundEvents.ITEM_PICKUP);
    public static final Supplier<SoundEvent> CHAIN_RATTLE = sound("chain_rattle", SoundEvents.CHAIN_PLACE);
    public static final Supplier<SoundEvent> WHIP_CRACK = sound("whip_crack", SoundEvents.PLAYER_ATTACK_SWEEP);
    public static final Supplier<SoundEvent> BLADE_SWISH = sound("blade_swish", SoundEvents.PLAYER_ATTACK_SWEEP);
    public static final Supplier<SoundEvent> LAUNCH_WHOOSH = sound("launch_whoosh", SoundEvents.FIREWORK_ROCKET_LAUNCH);
    public static final Supplier<SoundEvent> FIRE_CRACKLE = sound("fire_crackle", SoundEvents.FIRE_AMBIENT);
    public static final Supplier<SoundEvent> POWER_DOWN = sound("power_down", SoundEvents.BEACON_DEACTIVATE);
    public static final Supplier<SoundEvent> REVIVE = sound("revive", SoundEvents.TOTEM_USE);

    private ModSounds() {
    }
}
