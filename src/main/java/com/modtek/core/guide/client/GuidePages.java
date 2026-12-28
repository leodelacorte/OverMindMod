package com.modtek.core.guide.client;

import java.util.LinkedHashMap;
import java.util.Map;

/** Bloco, item ou tela -> pagina do manual que fala dele. Vale o primeiro prefixo que bater. */
public final class GuidePages {
    private static final Map<String, Integer> PAGES = new LinkedHashMap<>();

    static {
        put(2, "peltier");
        put(8, "wind_turbine", "axial_bearing", "industrial_grease");
        put(14, "piezo");
        put(19, "supercritical");
        put(23, "electrochem");
        put(27, "arc_reactor");
        put(31, "crystallizer");
        put(35, "accelerator");
        put(40, "induction_furnace", "carbon_steel", "brass", "bronze", "ingot_mold");
        put(41, "item_pipe", "fluid_pipe");
        put(42, "datacenter_rack", "rack_cooler", "rack", "motherboard", "cpu_", "ram_", "gpu_", "drive_");
        put(45, "pc_case", "keyboard", "modular_desk");
        put(47, "engineer_diary");
        put(49, "engineering_w", "workbench", "Workbench");
        put(51, "mechanical_arm");
        put(52, "mechanical_");
        put(53, "speed_upgrade", "efficiency_upgrade", "range_upgrade");
        put(55, "cnc_lathe", "lathe_bit");
        put(56, "arc_cutter", "cutting");
        put(57, "resonant_hammer", "resonator_crystal");
        put(59, "leaching_vat");
        put(60, "acid_recycler");
        put(61, "cryo_plant");
        put(63, "ai_terminal", "datacenter_ups", "network_cable", "fiber_");
        put(66, "chip_");
        put(67, "network_", "uplink", "pc_", "os");
        put(71, "surgical", "neural_link", "exo_servo", "optic_hud", "kinetic_shield", "thermal_core");
        put(73, "photonic", "cymatic", "prism", "photon", "light_loom", "tuning_fork", "resonant_bell");
        put(74, "echo");
        put(75, "android", "Android", "neural_drive");
        put(77, "drone_dock");
        put(78, "holo_projector", "blueprint_scanner", "simulation");
        put(79, "advanced_surgery", "cryo_chamber");
        put(82, "sovereign", "injection");
    }

    private GuidePages() {}

    private static void put(int page, String... prefixes) {
        for (String p : prefixes) PAGES.put(p, page);
    }

    /** 1 (indice) quando nao ha pagina propria. */
    public static int of(String id) {
        for (Map.Entry<String, Integer> e : PAGES.entrySet()) if (id.startsWith(e.getKey())) return e.getValue();
        return 1;
    }
}
