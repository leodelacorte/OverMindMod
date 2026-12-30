package com.modtek.core;

import com.modtek.ModTek;
import com.modtek.core.guide.GeneratorManualItem;
import com.modtek.datacenter.HardwareItem;
import com.modtek.datacenter.HardwarePart;
import com.modtek.machines.piezo.PiezoCrystalItem;
import com.modtek.machines.wind.AxialBearingItem;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** Registro de itens do ModTek (inclui os BlockItems). Texturas dos itens simples: tools/itens/gerar_itens.py. */
public final class ModItems {
    private ModItems() {}

    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, ModTek.MOD_ID);

    // ---------------- blocos ----------------
    public static final RegistryObject<BlockItem> ENGINEERING_WORKBENCH = ITEMS.register("engineering_workbench",
            () -> new BlockItem(ModBlocks.ENGINEERING_WORKBENCH.get(), new Item.Properties()));

    public static final RegistryObject<BlockItem> CNC_LATHE = ITEMS.register("cnc_lathe",
            () -> new BlockItem(ModBlocks.CNC_LATHE.get(), new Item.Properties()));

    public static final RegistryObject<BlockItem> ARC_CUTTER = ITEMS.register("arc_cutter",
            () -> new BlockItem(ModBlocks.ARC_CUTTER.get(), new Item.Properties()));

    public static final RegistryObject<BlockItem> INDUCTION_FURNACE = ITEMS.register("induction_furnace",
            () -> new BlockItem(ModBlocks.INDUCTION_FURNACE.get(), new Item.Properties()));

    public static final RegistryObject<BlockItem> PELTIER_GENERATOR = ITEMS.register("peltier_generator",
            () -> new BlockItem(ModBlocks.PELTIER_GENERATOR.get(), new Item.Properties()));

    public static final RegistryObject<BlockItem> WIND_TURBINE = ITEMS.register("wind_turbine",
            () -> new BlockItem(ModBlocks.WIND_TURBINE.get(), new Item.Properties()));

    public static final RegistryObject<BlockItem> PIEZO_GENERATOR = block(ModBlocks.PIEZO_GENERATOR);
    public static final RegistryObject<BlockItem> PIEZO_CASING_STONE = block(ModBlocks.PIEZO_CASING_STONE);
    public static final RegistryObject<BlockItem> BUDDING_PIEZO_BLOCK = block(ModBlocks.BUDDING_PIEZO_BLOCK);
    public static final RegistryObject<BlockItem> PIEZO_CLUSTER = block(ModBlocks.PIEZO_CLUSTER);
    public static final RegistryObject<BlockItem> LARGE_PIEZO_BUD = block(ModBlocks.LARGE_PIEZO_BUD);
    public static final RegistryObject<BlockItem> MEDIUM_PIEZO_BUD = block(ModBlocks.MEDIUM_PIEZO_BUD);
    public static final RegistryObject<BlockItem> SMALL_PIEZO_BUD = block(ModBlocks.SMALL_PIEZO_BUD);
    /** Cristal Piezoeletrico: 500 pulsos no Gerador de Vibracao (integridade no NBT). */
    public static final RegistryObject<PiezoCrystalItem> PIEZO_CRYSTAL = ITEMS.register("piezo_crystal",
            () -> new PiezoCrystalItem(new Item.Properties()));

    /** Fase 2: Disco de Rotina (treino por demonstracao do Braco Mecanico). */
    public static final RegistryObject<com.modtek.automation.RoutineDiscItem> ROUTINE_DISC = ITEMS.register("routine_disc",
            com.modtek.automation.RoutineDiscItem::new);
    // Fase 5: Fotonica
    public static final RegistryObject<BlockItem> PHOTON_PRISM = ITEMS.register("photon_prism", () -> new BlockItem(ModBlocks.PHOTON_PRISM.get(), new Item.Properties()));
    public static final RegistryObject<BlockItem> LIGHT_LOOM = ITEMS.register("light_loom", () -> new BlockItem(ModBlocks.LIGHT_LOOM.get(), new Item.Properties()));
    public static final RegistryObject<com.modtek.powers.photonic.PrismGauntletItem> PRISM_GAUNTLET = ITEMS.register("prism_gauntlet",
            com.modtek.powers.photonic.PrismGauntletItem::new);
    // Fase 5: Acustica & Cimatica
    public static final RegistryObject<BlockItem> RESONANT_HAMMER = ITEMS.register("resonant_hammer", () -> new BlockItem(ModBlocks.RESONANT_HAMMER.get(), new Item.Properties()));
    public static final RegistryObject<BlockItem> RESONANT_BELL = ITEMS.register("resonant_bell", () -> new BlockItem(ModBlocks.RESONANT_BELL.get(), new Item.Properties()));
    public static final RegistryObject<com.modtek.powers.cymatic.TuningForkItem> TUNING_FORK = ITEMS.register("tuning_fork",
            com.modtek.powers.cymatic.TuningForkItem::new);
    public static final RegistryObject<com.modtek.machines.shaping.ShapingToolItem> RESONATOR_CRYSTAL = ITEMS.register("resonator_crystal",
            () -> new com.modtek.machines.shaping.ShapingToolItem(com.modtek.machines.shaping.ShapingKind.HAMMER, 1, 256, 1f));
    public static final String[] DUST_IDS = {"iron_dust", "gold_dust", "copper_dust", "zinc_dust", "tin_dust", "titanium_dust", "rock_grit",
            "iron_concentrate", "gold_concentrate", "copper_concentrate", "zinc_concentrate", "tin_concentrate", "titanium_concentrate"};
    public static final java.util.Map<String, RegistryObject<Item>> DUSTS = new java.util.LinkedHashMap<>();

    static {
        for (String id : DUST_IDS) DUSTS.put(id, simple(id));
    }

    // Fase 5: Bobinas de Eco
    public static final RegistryObject<BlockItem> ECHO_COIL = ITEMS.register("echo_coil", () -> new BlockItem(ModBlocks.ECHO_COIL.get(), new Item.Properties()));
    public static final RegistryObject<com.modtek.powers.echo.EchoDiscItem> ECHO_DISC = ITEMS.register("echo_disc", com.modtek.powers.echo.EchoDiscItem::new);
    public static final RegistryObject<com.modtek.powers.echo.EchoReelItem> ECHO_REEL = ITEMS.register("echo_reel", com.modtek.powers.echo.EchoReelItem::new);
    public static final RegistryObject<BlockItem> HOLO_PROJECTOR = ITEMS.register("holo_projector",
            () -> new BlockItem(ModBlocks.HOLO_PROJECTOR.get(), new Item.Properties()));
    public static final RegistryObject<BlockItem> CREATIVE_SOURCE = ITEMS.register("creative_source",
            () -> new BlockItem(ModBlocks.CREATIVE_SOURCE.get(), new Item.Properties().rarity(Rarity.EPIC)));

    public static final RegistryObject<BlockItem> BOROSILICATE_GLASS = ITEMS.register("borosilicate_glass",
            () -> new BlockItem(ModBlocks.BOROSILICATE_GLASS.get(), new Item.Properties()));

    public static final RegistryObject<BlockItem> ZINC_ORE = block(ModBlocks.ZINC_ORE);
    public static final RegistryObject<BlockItem> TIN_ORE = block(ModBlocks.TIN_ORE);
    public static final RegistryObject<BlockItem> DEEPSLATE_TITANIUM_ORE = block(ModBlocks.DEEPSLATE_TITANIUM_ORE);

    // ---------------- Camara de Gas Supercritico ----------------
    public static final RegistryObject<BlockItem> SUPERCRITICAL_CONTROLLER = block(ModBlocks.SUPERCRITICAL_CONTROLLER);
    public static final RegistryObject<BlockItem> SUPERCRITICAL_COMPRESSOR_BASE = block(ModBlocks.SUPERCRITICAL_COMPRESSOR_BASE);
    public static final RegistryObject<BlockItem> SUPERCRITICAL_REINFORCED_GLASS = block(ModBlocks.SUPERCRITICAL_REINFORCED_GLASS);
    public static final RegistryObject<BlockItem> SUPERCRITICAL_ROTOR_CORE = block(ModBlocks.SUPERCRITICAL_ROTOR_CORE);
    public static final RegistryObject<BlockItem> SUPERCRITICAL_RADIATOR = block(ModBlocks.SUPERCRITICAL_RADIATOR);
    public static final RegistryObject<BlockItem> SUPERCRITICAL_FLUID_PORT = block(ModBlocks.SUPERCRITICAL_FLUID_PORT);
    public static final RegistryObject<BlockItem> SUPERCRITICAL_ENERGY_PORT = block(ModBlocks.SUPERCRITICAL_ENERGY_PORT);
    /** Capsulas de gas de trabalho: cada uma enche 1000 mB do circuito fechado. */
    public static final RegistryObject<Item> CO2_CANISTER = ITEMS.register("co2_canister",
            () -> new Item(new Item.Properties().stacksTo(16)));
    public static final RegistryObject<Item> NOBLE_GAS_CANISTER = ITEMS.register("noble_gas_canister",
            () -> new Item(new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON)));

    // ---------------- Usina Eletroquimica ----------------
    public static final RegistryObject<BlockItem> ELECTROCHEM_CONTROLLER = block(ModBlocks.ELECTROCHEM_CONTROLLER);
    public static final RegistryObject<BlockItem> ELECTROCHEM_TANK_BASE = block(ModBlocks.ELECTROCHEM_TANK_BASE);
    public static final RegistryObject<BlockItem> ELECTROCHEM_GLASS = block(ModBlocks.ELECTROCHEM_GLASS);
    public static final RegistryObject<BlockItem> ELECTROCHEM_ELECTRODE_RACK = block(ModBlocks.ELECTROCHEM_ELECTRODE_RACK);
    public static final RegistryObject<BlockItem> ELECTROCHEM_EXHAUST = block(ModBlocks.ELECTROCHEM_EXHAUST);
    public static final RegistryObject<BlockItem> ELECTROCHEM_FLUID_IN = block(ModBlocks.ELECTROCHEM_FLUID_IN);
    public static final RegistryObject<BlockItem> ELECTROCHEM_FLUID_OUT = block(ModBlocks.ELECTROCHEM_FLUID_OUT);
    public static final RegistryObject<BlockItem> ELECTROCHEM_ENERGY_PORT = block(ModBlocks.ELECTROCHEM_ENERGY_PORT);
    public static final RegistryObject<BlockItem> ELECTROCHEM_PLATE_FEEDER = block(ModBlocks.ELECTROCHEM_PLATE_FEEDER);

    // ---------------- Reator de Arco em Gas Nobre (xenonio = NOBLE_GAS_CANISTER) ----------------
    public static final RegistryObject<BlockItem> ARC_REACTOR_CONTROLLER = block(ModBlocks.ARC_REACTOR_CONTROLLER);
    public static final RegistryObject<BlockItem> ARC_REACTOR_BASE = block(ModBlocks.ARC_REACTOR_BASE);
    public static final RegistryObject<BlockItem> ARC_REACTOR_GLASS = block(ModBlocks.ARC_REACTOR_GLASS);
    public static final RegistryObject<BlockItem> ARC_REACTOR_ELECTRODE = block(ModBlocks.ARC_REACTOR_ELECTRODE);
    public static final RegistryObject<BlockItem> ARC_REACTOR_COOLING_CAP = block(ModBlocks.ARC_REACTOR_COOLING_CAP);
    public static final RegistryObject<BlockItem> ARC_REACTOR_GAS_PORT = block(ModBlocks.ARC_REACTOR_GAS_PORT);
    public static final RegistryObject<BlockItem> ARC_REACTOR_COOLANT_PORT = block(ModBlocks.ARC_REACTOR_COOLANT_PORT);
    public static final RegistryObject<BlockItem> ARC_REACTOR_ENERGY_PORT = block(ModBlocks.ARC_REACTOR_ENERGY_PORT);
    public static final RegistryObject<Item> ARGON_CANISTER = ITEMS.register("argon_canister",
            () -> new Item(new Item.Properties().stacksTo(16)));
    public static final RegistryObject<Item> NEON_CANISTER = ITEMS.register("neon_canister",
            () -> new Item(new Item.Properties().stacksTo(16)));

    // ---------------- Torre de Cristalizacao Reativa ----------------
    public static final RegistryObject<BlockItem> CRYSTALLIZER_CONTROLLER = block(ModBlocks.CRYSTALLIZER_CONTROLLER);
    public static final RegistryObject<BlockItem> CRYSTALLIZER_BASE = block(ModBlocks.CRYSTALLIZER_BASE);
    public static final RegistryObject<BlockItem> CRYSTALLIZER_GLASS = block(ModBlocks.CRYSTALLIZER_GLASS);
    public static final RegistryObject<BlockItem> CRYSTALLIZER_THERMAL_CORE = block(ModBlocks.CRYSTALLIZER_THERMAL_CORE);
    public static final RegistryObject<BlockItem> CRYSTALLIZER_TOP_CAP = block(ModBlocks.CRYSTALLIZER_TOP_CAP);
    public static final RegistryObject<BlockItem> CRYSTALLIZER_FLUID_IN = block(ModBlocks.CRYSTALLIZER_FLUID_IN);
    public static final RegistryObject<BlockItem> CRYSTALLIZER_ITEM_OUT = block(ModBlocks.CRYSTALLIZER_ITEM_OUT);
    public static final RegistryObject<BlockItem> CRYSTALLIZER_ENERGY_PORT = block(ModBlocks.CRYSTALLIZER_ENERGY_PORT);
    /** Subproduto que cai no fundo da torre; 9 viram 1 quartzo (redissolvido). */
    public static final RegistryObject<Item> PRECIPITATED_CRYSTAL = simple("precipitated_crystal");

    // ---------------- Acelerador de Particulas em Anel (Era 3) ----------------
    public static final RegistryObject<BlockItem> ACCELERATOR_CONTROLLER = block(ModBlocks.ACCELERATOR_CONTROLLER);
    public static final RegistryObject<BlockItem> ACCELERATOR_CASING = block(ModBlocks.ACCELERATOR_CASING);
    public static final RegistryObject<BlockItem> ACCELERATOR_SUPERMAGNET = block(ModBlocks.ACCELERATOR_SUPERMAGNET);
    public static final RegistryObject<BlockItem> ACCELERATOR_BEAM_GLASS = block(ModBlocks.ACCELERATOR_BEAM_GLASS);
    public static final RegistryObject<BlockItem> ACCELERATOR_COLLISION_CHAMBER = block(ModBlocks.ACCELERATOR_COLLISION_CHAMBER);
    public static final RegistryObject<BlockItem> ACCELERATOR_ENERGY_IN = block(ModBlocks.ACCELERATOR_ENERGY_IN);
    public static final RegistryObject<BlockItem> ACCELERATOR_ENERGY_OUT = block(ModBlocks.ACCELERATOR_ENERGY_OUT);
    public static final RegistryObject<BlockItem> ACCELERATOR_COOLANT_PORT = block(ModBlocks.ACCELERATOR_COOLANT_PORT);
    public static final RegistryObject<BlockItem> ACCELERATOR_ITEM_PORT = block(ModBlocks.ACCELERATOR_ITEM_PORT);
    /** Isotopo Exotico: sintetizado nas colisoes; material do Reator de Fusao (Era 3). Brilha como encantado. */
    public static final RegistryObject<Item> EXOTIC_ISOTOPE = ITEMS.register("exotic_isotope",
            () -> new Item(new Item.Properties().rarity(Rarity.EPIC)) {
                @Override
                public boolean isFoil(net.minecraft.world.item.ItemStack stack) {
                    return true;
                }
            });

    // ---------------- Computacao (Era 3): blocos ----------------
    public static final RegistryObject<BlockItem> DATACENTER_RACK = block(ModBlocks.DATACENTER_RACK);
    public static final RegistryObject<BlockItem> RACK_COOLER = block(ModBlocks.RACK_COOLER);
    public static final RegistryObject<BlockItem> FIBER_OPTIC_CABLE = block(ModBlocks.FIBER_OPTIC_CABLE);
    public static final RegistryObject<BlockItem> FIBER_OPTIC_CABLE_T2 = block(ModBlocks.FIBER_OPTIC_CABLE_T2);
    public static final RegistryObject<BlockItem> FIBER_OPTIC_CABLE_T3 = block(ModBlocks.FIBER_OPTIC_CABLE_T3);
    public static final RegistryObject<BlockItem> FIBER_OPTIC_CABLE_T4 = block(ModBlocks.FIBER_OPTIC_CABLE_T4);
    public static final RegistryObject<BlockItem> NETWORK_CABLE = block(ModBlocks.NETWORK_CABLE);
    public static final RegistryObject<BlockItem> NETWORK_CABLE_T2 = block(ModBlocks.NETWORK_CABLE_T2);
    public static final RegistryObject<BlockItem> NETWORK_CABLE_T3 = block(ModBlocks.NETWORK_CABLE_T3);
    public static final RegistryObject<BlockItem> NETWORK_CABLE_T4 = block(ModBlocks.NETWORK_CABLE_T4);
    public static final RegistryObject<BlockItem> ENERGY_CABLE = block(ModBlocks.ENERGY_CABLE);
    public static final RegistryObject<BlockItem> ENERGY_CABLE_T2 = block(ModBlocks.ENERGY_CABLE_T2);
    public static final RegistryObject<BlockItem> ENERGY_CABLE_T3 = block(ModBlocks.ENERGY_CABLE_T3);
    public static final RegistryObject<BlockItem> ENERGY_CABLE_T4 = block(ModBlocks.ENERGY_CABLE_T4);
    public static final RegistryObject<BlockItem> NETWORK_ROUTER = block(ModBlocks.NETWORK_ROUTER);
    public static final RegistryObject<BlockItem> INFINITE_NETWORK_CORE = block(ModBlocks.INFINITE_NETWORK_CORE);
    public static final RegistryObject<BlockItem> UPLINK_ANTENNA = block(ModBlocks.UPLINK_ANTENNA);
    public static final RegistryObject<BlockItem> AI_TERMINAL = block(ModBlocks.AI_TERMINAL);
    public static final RegistryObject<BlockItem> MODULAR_DESK = block(ModBlocks.MODULAR_DESK);
    public static final RegistryObject<BlockItem> PC_MONITOR = block(ModBlocks.PC_MONITOR);
    public static final RegistryObject<BlockItem> KEYBOARD_AND_MOUSE = block(ModBlocks.KEYBOARD_AND_MOUSE);
    public static final RegistryObject<BlockItem> PC_CASE_STANDARD = block(ModBlocks.PC_CASE_STANDARD);
    public static final RegistryObject<BlockItem> PC_CASE_PANORAMIC = block(ModBlocks.PC_CASE_PANORAMIC);

    // ---------------- Hardware da Era 3 (Data Center / PC): um item por HardwarePart ----------------
    public static final java.util.Map<HardwarePart, RegistryObject<HardwareItem>> HARDWARE = registerHardware();

    private static java.util.Map<HardwarePart, RegistryObject<HardwareItem>> registerHardware() {
        java.util.Map<HardwarePart, RegistryObject<HardwareItem>> map = new java.util.EnumMap<>(HardwarePart.class);
        for (HardwarePart p : HardwarePart.values()) {
            map.put(p, ITEMS.register(p.id, () -> new HardwareItem(p)));
        }
        return map;
    }

    // ---------------- metais e ligas (Forno de Inducao) ----------------
    public static final RegistryObject<Item> ZINC_INGOT = simple("zinc_ingot");
    public static final RegistryObject<Item> TIN_INGOT = simple("tin_ingot");
    public static final RegistryObject<Item> BRASS_INGOT = simple("brass_ingot");
    public static final RegistryObject<Item> BRONZE_INGOT = simple("bronze_ingot");
    public static final RegistryObject<Item> CARBON_STEEL_INGOT = simple("carbon_steel_ingot");
    public static final RegistryObject<Item> CHAMPAGNE_GOLD_INGOT = simple("champagne_gold_ingot");
    public static final RegistryObject<Item> TITANIUM_INGOT = simple("titanium_ingot");
    public static final RegistryObject<Item> TITANIUM_SILICON_INGOT = simple("titanium_silicon_ingot");
    public static final RegistryObject<Item> SILICON = simple("silicon");
    public static final RegistryObject<Item> GLASS_DUST = simple("glass_dust");
    public static final RegistryObject<Item> INGOT_MOLD = ITEMS.register("ingot_mold", () -> new Item(new Item.Properties().stacksTo(1)));

    // ---------------- Torno CNC e Corte a Arco: chapas, pecas, subprodutos e ferramentas ----------------
    /** Ordem = ordem na aba criativa (tools/pecas/gerar_pecas.py usa a mesma lista). */
    public static final String[] PART_IDS = {
            "iron_plate", "copper_plate", "brass_plate", "steel_plate", "titanium_plate", "silicon_plate",
            "precision_shaft", "bearing_ring", "contact_pin", "conductive_bushing", "micrometric_screw", "instrument_housing",
            "hardened_shaft", "armored_bearing", "titanium_shaft",
            "iron_contact_strip", "thin_structural_beam", "copper_contact_strip", "circuit_die", "cladding_plate",
            "reinforced_steel_beam", "steel_vent_grille", "motherboard_base", "server_panel",
            "metal_shavings", "metal_scrap"};
    public static final java.util.Map<String, RegistryObject<Item>> PARTS = new java.util.LinkedHashMap<>();

    static {
        for (String id : PART_IDS) PARTS.put(id, simple(id));
    }

    public static Item part(String id) {
        return PARTS.get(id).get();
    }

    public static final RegistryObject<com.modtek.machines.shaping.ShapingToolItem> LATHE_BIT_STEEL = ITEMS.register("lathe_bit_steel",
            () -> new com.modtek.machines.shaping.ShapingToolItem(com.modtek.machines.shaping.ShapingKind.LATHE, 1, 64, 1f));
    public static final RegistryObject<com.modtek.machines.shaping.ShapingToolItem> LATHE_BIT_CARBIDE = ITEMS.register("lathe_bit_carbide",
            () -> new com.modtek.machines.shaping.ShapingToolItem(com.modtek.machines.shaping.ShapingKind.LATHE, 2, 320, 1f));
    public static final RegistryObject<com.modtek.machines.shaping.ShapingToolItem> LATHE_BIT_DIAMOND = ITEMS.register("lathe_bit_diamond",
            () -> new com.modtek.machines.shaping.ShapingToolItem(com.modtek.machines.shaping.ShapingKind.LATHE, 3, 2048, 1.5f));
    public static final RegistryObject<com.modtek.machines.shaping.ShapingToolItem> ELECTRODE_GRAPHITE = ITEMS.register("electrode_graphite",
            () -> new com.modtek.machines.shaping.ShapingToolItem(com.modtek.machines.shaping.ShapingKind.ARC, 1, 48, 1f));
    public static final RegistryObject<com.modtek.machines.shaping.ShapingToolItem> ELECTRODE_TUNGSTEN = ITEMS.register("electrode_tungsten",
            () -> new com.modtek.machines.shaping.ShapingToolItem(com.modtek.machines.shaping.ShapingKind.ARC, 2, 400, 1f));

    // ---------------- Turbina Eolica: rolamentos axiais (tier, limite de vento, eficiencia, desgaste/s, integridade) ----
    public static final RegistryObject<AxialBearingItem> AXIAL_BEARING_T1 = ITEMS.register("axial_bearing_t1",
            () -> new AxialBearingItem(1, 75f, 1.00f, 1, 7_200));
    public static final RegistryObject<AxialBearingItem> AXIAL_BEARING_T2 = ITEMS.register("axial_bearing_t2",
            () -> new AxialBearingItem(2, 180f, 1.35f, 1, 14_400));
    public static final RegistryObject<AxialBearingItem> AXIAL_BEARING_T3 = ITEMS.register("axial_bearing_t3",
            () -> new AxialBearingItem(3, Float.MAX_VALUE, 1.75f, 1, 144_000));
    /** Graxa Industrial: cada frasco abastece 250 mB do micro-tanque de lubrificante da turbina. */
    public static final RegistryObject<Item> INDUSTRIAL_GREASE = ITEMS.register("industrial_grease",
            () -> new Item(new Item.Properties().stacksTo(16)));

    // ---------------- livros ----------------
    public static final RegistryObject<GeneratorManualItem> GENERATOR_MANUAL = ITEMS.register("generator_manual",
            GeneratorManualItem::new);
    public static final RegistryObject<com.modtek.core.diary.DiaryItem> ENGINEER_DIARY = ITEMS.register("engineer_diary",
            com.modtek.core.diary.DiaryItem::new);

    // ---------------- Fase 5: Tubos Logisticos ----------------
    public static final RegistryObject<BlockItem> CONVEYOR = block(ModBlocks.CONVEYOR);
    public static final RegistryObject<BlockItem> BELT_SPLITTER = block(ModBlocks.BELT_SPLITTER);
    public static final RegistryObject<BlockItem> BELT_FILTER = block(ModBlocks.BELT_FILTER);
    public static final RegistryObject<BlockItem> BELT_LIFT = block(ModBlocks.BELT_LIFT);
    public static final RegistryObject<BlockItem> BELT_BRIDGE = block(ModBlocks.BELT_BRIDGE);
    public static final RegistryObject<BlockItem> BELT_PRESS = block(ModBlocks.BELT_PRESS);
    public static final RegistryObject<BlockItem> BELT_SAW = block(ModBlocks.BELT_SAW);
    public static final RegistryObject<BlockItem> ITEM_PIPE = block(ModBlocks.ITEM_PIPE);
    public static final RegistryObject<BlockItem> FLUID_PIPE = block(ModBlocks.FLUID_PIPE);

    // ---------------- Fase 6: Camara Cirurgica & Implantes Ciberneticos ----------------
    public static final RegistryObject<BlockItem> SURGICAL_CHAMBER = block(ModBlocks.SURGICAL_CHAMBER);
    public static final RegistryObject<BlockItem> SURGICAL_BASE = ITEMS.register("surgical_base", () -> new BlockItem(ModBlocks.SURGICAL_BASE.get(), new Item.Properties()));
    public static final RegistryObject<BlockItem> SURGICAL_FRAME = ITEMS.register("surgical_frame", () -> new BlockItem(ModBlocks.SURGICAL_FRAME.get(), new Item.Properties()));
    public static final RegistryObject<BlockItem> PRECISION_ARM = ITEMS.register("precision_arm", () -> new BlockItem(ModBlocks.PRECISION_ARM.get(), new Item.Properties()));
    public static final RegistryObject<BlockItem> OPERATING_LAMP = ITEMS.register("operating_lamp", () -> new BlockItem(ModBlocks.OPERATING_LAMP.get(), new Item.Properties()));
    public static final RegistryObject<com.modtek.surgery.ImplantItem> NEURAL_LINK_IMPLANT = ITEMS.register("neural_link_implant",
            () -> new com.modtek.surgery.ImplantItem(com.modtek.surgery.ImplantType.NEURAL_LINK));
    public static final RegistryObject<com.modtek.surgery.ImplantItem> EXO_SERVO_IMPLANT = ITEMS.register("exo_servo_implant",
            () -> new com.modtek.surgery.ImplantItem(com.modtek.surgery.ImplantType.EXO_SERVO));
    public static final RegistryObject<com.modtek.surgery.ImplantItem> THERMAL_CORE_IMPLANT = ITEMS.register("thermal_core_implant",
            () -> new com.modtek.surgery.ImplantItem(com.modtek.surgery.ImplantType.THERMAL_CORE));
    public static final RegistryObject<com.modtek.surgery.ImplantItem> OPTIC_HUD_IMPLANT = ITEMS.register("optic_hud_implant",
            () -> new com.modtek.surgery.ImplantItem(com.modtek.surgery.ImplantType.OPTIC_HUD));

    // ---------------- Infraestrutura: Cubos de Energia T1-T4, Tanque e Chave Inglesa ----------------
    public static final RegistryObject<BlockItem> ENERGY_CUBE_T1 = block(ModBlocks.ENERGY_CUBE_T1);
    public static final RegistryObject<BlockItem> ENERGY_CUBE_T2 = block(ModBlocks.ENERGY_CUBE_T2);
    public static final RegistryObject<BlockItem> ENERGY_CUBE_T3 = block(ModBlocks.ENERGY_CUBE_T3);
    public static final RegistryObject<BlockItem> ENERGY_CUBE_T4 = block(ModBlocks.ENERGY_CUBE_T4);
    public static final RegistryObject<BlockItem> FLUID_TANK = block(ModBlocks.FLUID_TANK);
    public static final RegistryObject<com.modtek.core.item.EngineeringWrenchItem> ENGINEERING_WRENCH = ITEMS.register("engineering_wrench",
            com.modtek.core.item.EngineeringWrenchItem::new);

    // ---------------- Automacao Mecanica & Robotica IA ----------------
    public static final RegistryObject<BlockItem> MECHANICAL_ARM = block(ModBlocks.MECHANICAL_ARM);
    public static final RegistryObject<BlockItem> MECHANICAL_SAW = block(ModBlocks.MECHANICAL_SAW);
    public static final RegistryObject<BlockItem> MECHANICAL_DRILL = block(ModBlocks.MECHANICAL_DRILL);
    public static final RegistryObject<BlockItem> MECHANICAL_HARVESTER = block(ModBlocks.MECHANICAL_HARVESTER);
    public static final RegistryObject<BlockItem> AUTO_ASSEMBLER = block(ModBlocks.AUTO_ASSEMBLER);
    public static final RegistryObject<BlockItem> FARM_STATION = block(ModBlocks.FARM_STATION);
    public static final RegistryObject<BlockItem> FARM_RAIL = block(ModBlocks.FARM_RAIL);
    public static final RegistryObject<BlockItem> INDUSTRIAL_CASING = block(ModBlocks.INDUSTRIAL_CASING);
    public static final RegistryObject<BlockItem> MEGA_PRESS = block(ModBlocks.MEGA_PRESS);
    public static final RegistryObject<BlockItem> MEGA_CRUSHER = block(ModBlocks.MEGA_CRUSHER);
    public static final RegistryObject<BlockItem> MEGA_FURNACE = block(ModBlocks.MEGA_FURNACE);
    public static final RegistryObject<Item> FARM_HEAD_BLADE = ITEMS.register("farm_head_blade", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> FARM_HEAD_PLANTER = ITEMS.register("farm_head_planter", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> FARM_HEAD_SPRINKLER = ITEMS.register("farm_head_sprinkler", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> FARM_HEAD_COLLECTOR = ITEMS.register("farm_head_collector", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> FARM_BEAM = ITEMS.register("farm_beam", () -> new Item(new Item.Properties()));
    public static final RegistryObject<BlockItem> DRONE_DOCK = block(ModBlocks.DRONE_DOCK);

    // ---------------- Endgame AAA: Power Sinks, Quimica, UPS, Redstone, Camera, Ferramentas ----------------
    public static final RegistryObject<BlockItem> MATTER_SYNTHESIZER = block(ModBlocks.MATTER_SYNTHESIZER);
    public static final RegistryObject<BlockItem> LASER_QUARRY = block(ModBlocks.LASER_QUARRY);
    public static final RegistryObject<BlockItem> CRYO_PLANT = block(ModBlocks.CRYO_PLANT);
    public static final RegistryObject<BlockItem> ACID_RECYCLER = block(ModBlocks.ACID_RECYCLER);
    public static final RegistryObject<BlockItem> LEACHING_VAT = block(ModBlocks.LEACHING_VAT);
    public static final RegistryObject<BlockItem> DATACENTER_UPS = block(ModBlocks.DATACENTER_UPS);
    public static final RegistryObject<BlockItem> SECURITY_CAMERA = block(ModBlocks.SECURITY_CAMERA);
    public static final RegistryObject<com.modtek.robotics.BlueprintScannerItem> BLUEPRINT_SCANNER = ITEMS.register("blueprint_scanner",
            com.modtek.robotics.BlueprintScannerItem::new);
    public static final RegistryObject<com.modtek.core.item.PlasmaMultitoolItem> PLASMA_MULTITOOL = ITEMS.register("plasma_multitool",
            com.modtek.core.item.PlasmaMultitoolItem::new);
    // Modulos de melhoria das maquinas utilitarias
    public static final RegistryObject<com.modtek.core.machine.UpgradeItem> SPEED_UPGRADE = ITEMS.register("speed_upgrade",
            () -> new com.modtek.core.machine.UpgradeItem(com.modtek.core.machine.UpgradeItem.Type.SPEED));
    public static final RegistryObject<com.modtek.core.machine.UpgradeItem> EFFICIENCY_UPGRADE = ITEMS.register("efficiency_upgrade",
            () -> new com.modtek.core.machine.UpgradeItem(com.modtek.core.machine.UpgradeItem.Type.EFFICIENCY));
    public static final RegistryObject<com.modtek.core.machine.UpgradeItem> RANGE_UPGRADE = ITEMS.register("range_upgrade",
            () -> new com.modtek.core.machine.UpgradeItem(com.modtek.core.machine.UpgradeItem.Type.RANGE));
    // Corpo robotico: modulos e nucleos (Estacao de Skin, aba Modulos)
    public static final java.util.Map<com.modtek.surgery.Rig.Module, RegistryObject<Item>> MODULES = new java.util.EnumMap<>(com.modtek.surgery.Rig.Module.class);
    static { for (var m : com.modtek.surgery.Rig.Module.values()) MODULES.put(m, rig("module_" + m.id(), m.cpu > 1 ? net.minecraft.world.item.Rarity.RARE : net.minecraft.world.item.Rarity.UNCOMMON)); }
    public static final RegistryObject<Item> CORE_SUPERCAPACITOR = rig("core_supercapacitor", net.minecraft.world.item.Rarity.UNCOMMON),
            CORE_ARC = rig("core_arc", net.minecraft.world.item.Rarity.RARE), CORE_ANTIMATTER = rig("core_antimatter", net.minecraft.world.item.Rarity.EPIC);

    private static RegistryObject<Item> rig(String id, net.minecraft.world.item.Rarity r) { return ITEMS.register(id, () -> new com.modtek.surgery.RigItem(id, r)); }

    // Fase 4: chips de pilar (abrem os sistemas da Fase 5)
    public static final RegistryObject<com.modtek.surgery.ImplantItem> PHOTONIC_CHIP = ITEMS.register("photonic_chip",
            () -> new com.modtek.surgery.ImplantItem(com.modtek.surgery.ImplantType.PHOTONIC));
    public static final RegistryObject<com.modtek.surgery.ImplantItem> CYMATIC_CHIP = ITEMS.register("cymatic_chip",
            () -> new com.modtek.surgery.ImplantItem(com.modtek.surgery.ImplantType.CYMATIC));
    public static final RegistryObject<com.modtek.surgery.ImplantItem> ECHO_CHIP = ITEMS.register("echo_chip",
            () -> new com.modtek.surgery.ImplantItem(com.modtek.surgery.ImplantType.ECHO));
    public static final RegistryObject<com.modtek.surgery.ImplantItem> KINETIC_SHIELD_IMPLANT = ITEMS.register("kinetic_shield_implant",
            () -> new com.modtek.surgery.ImplantItem(com.modtek.surgery.ImplantType.KINETIC_SHIELD));

    // Chips de Personalidade + Drive Neural + Chassi de Androide
    public static final RegistryObject<BlockItem> NEURAL_BENCH = block(ModBlocks.NEURAL_BENCH);
    public static final RegistryObject<Item> AI_CORE = ITEMS.register("ai_core", com.modtek.ai.bench.AiCoreItem::new);
    public static final RegistryObject<Item> CHIP_ANALYST = ITEMS.register("chip_analyst",
            () -> new com.modtek.ai.PersonalityChipItem(com.modtek.ai.AiPersonality.ANALYST));
    public static final RegistryObject<Item> CHIP_ENGINEER = ITEMS.register("chip_engineer",
            () -> new com.modtek.ai.PersonalityChipItem(com.modtek.ai.AiPersonality.ENGINEER));
    public static final RegistryObject<Item> CHIP_SENTINEL = ITEMS.register("chip_sentinel",
            () -> new com.modtek.ai.PersonalityChipItem(com.modtek.ai.AiPersonality.SENTINEL));
    public static final RegistryObject<Item> CHIP_CHAOTIC = ITEMS.register("chip_chaotic",
            () -> new com.modtek.ai.PersonalityChipItem(com.modtek.ai.AiPersonality.CHAOTIC));
    public static final RegistryObject<Item> CHIP_COMPANION = ITEMS.register("chip_companion",
            () -> new com.modtek.ai.PersonalityChipItem(com.modtek.ai.AiPersonality.COMPANION));
    public static final RegistryObject<Item> NEURAL_DRIVE = ITEMS.register("neural_drive",
            com.modtek.robotics.NeuralDriveItem::new);
    public static final RegistryObject<Item> ANDROID_CHASSIS = ITEMS.register("android_chassis",
            com.modtek.robotics.AndroidChassisItem::new);
    public static final RegistryObject<Item> WORKER_ROBOT = ITEMS.register("worker_robot",
            com.modtek.robotics.WorkerRobotItem::new);
    public static final RegistryObject<BlockItem> BODY_PROTOTYPE = block(ModBlocks.BODY_PROTOTYPE);
    public static final RegistryObject<BlockItem> ANDROID_SKIN_STATION = block(ModBlocks.ANDROID_SKIN_STATION);
    public static final RegistryObject<BlockItem> ADVANCED_SURGERY_STATION = block(ModBlocks.ADVANCED_SURGERY_STATION);
    public static final RegistryObject<BlockItem> CRYO_CHAMBER = block(ModBlocks.CRYO_CHAMBER);
    public static final RegistryObject<Item> SYNTHETIC_FLESH_BODY = simple("synthetic_flesh_body");
    /** Nao tem receita nem aba: e o corpo do proprio jogador depois da transferencia. */
    public static final RegistryObject<Item> HUMAN_BODY = ITEMS.register("human_body", com.modtek.surgery.HumanBodyItem::new);

    public static final RegistryObject<BlockItem> ITEM_DRUM = block(ModBlocks.ITEM_DRUM);
    public static final RegistryObject<BlockItem> ITEM_DRUM_LARGE = block(ModBlocks.ITEM_DRUM_LARGE);
    public static final RegistryObject<BlockItem> TRANSPORT_PAD = block(ModBlocks.TRANSPORT_PAD);
    public static final RegistryObject<BlockItem> ATOMIZED_ENGINE = block(ModBlocks.ATOMIZED_ENGINE);
    public static final RegistryObject<Item> ATOMIZED_FUEL = simple("atomized_fuel");
    public static final RegistryObject<Item> PURE_FUEL = simple("pure_fuel");
    public static final RegistryObject<Item> COIL_MAGNET = ITEMS.register("coil_magnet", com.modtek.core.item.CoilMagnetItem::new);
    public static final RegistryObject<Item> SHOCK_BATON = ITEMS.register("shock_baton", com.modtek.core.item.ShockBatonItem::new);
    public static final RegistryObject<Item> GRAPPLE_HOOK = ITEMS.register("grapple_hook", com.modtek.core.item.GrappleHookItem::new);

    private static RegistryObject<BlockItem> block(RegistryObject<? extends net.minecraft.world.level.block.Block> block) {
        return ITEMS.register(block.getId().getPath(), () -> new BlockItem(block.get(), new Item.Properties()));
    }

    private static RegistryObject<Item> simple(String name) {
        return ITEMS.register(name, () -> new Item(new Item.Properties()));
    }

    public static void register(IEventBus bus) {
        ITEMS.register(bus);
    }
}
