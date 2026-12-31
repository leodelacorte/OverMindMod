package com.modtek.core;

import com.modtek.ModTek;
import com.modtek.ai.AiTerminalBlock;
import com.modtek.datacenter.DatacenterRackBlock;
import com.modtek.datacenter.DcMachineBlock;
import com.modtek.datacenter.FiberOpticCableBlock;
import com.modtek.datacenter.NetworkCableBlock;
import com.modtek.core.energy.EnergyCableBlock;
import com.modtek.datacenter.KeyboardAndMouseBlock;
import com.modtek.datacenter.ModularDeskBlock;
import com.modtek.datacenter.InfiniteNetworkCoreBlockEntity;
import com.modtek.datacenter.NetworkRouterBlockEntity;
import com.modtek.datacenter.PcCaseBlock;
import com.modtek.datacenter.PcMonitorBlock;
import com.modtek.datacenter.RackCoolerBlockEntity;
import com.modtek.datacenter.UplinkAntennaBlockEntity;
import com.modtek.machines.accelerator.AcceleratorControllerBlock;
import com.modtek.machines.accelerator.AcceleratorPortBlock;
import com.modtek.machines.arc.ArcCutterBlock;
import com.modtek.machines.arcreactor.ArcElectrodeBlock;
import com.modtek.machines.arcreactor.ArcReactorControllerBlock;
import com.modtek.machines.arcreactor.ArcReactorPortBlock;
import com.modtek.machines.crystallizer.CrystallizerControllerBlock;
import com.modtek.machines.crystallizer.CrystallizerPortBlock;
import com.modtek.machines.crystallizer.ThermalCoreBlock;
import com.modtek.machines.electrochem.ElectrochemControllerBlock;
import com.modtek.machines.electrochem.ElectrochemPortBlock;
import com.modtek.machines.furnace.InductionFurnaceBlock;
import com.modtek.machines.lathe.CncLatheBlock;
import com.modtek.machines.peltier.PeltierGeneratorBlock;
import com.modtek.machines.piezo.BuddingPiezoBlock;
import com.modtek.machines.piezo.PiezoGeneratorBlock;
import net.minecraft.world.level.block.AmethystClusterBlock;
import com.modtek.machines.source.CreativeSourceBlock;
import com.modtek.machines.supercritical.SupercriticalControllerBlock;
import com.modtek.machines.supercritical.SupercriticalPartBlock;
import com.modtek.machines.supercritical.SupercriticalPartGlassBlock;
import com.modtek.machines.supercritical.SupercriticalPortBlock;
import com.modtek.machines.supercritical.SupercriticalRotorBlock;
import com.modtek.machines.wind.WindTurbineBlock;
import com.modtek.machines.workbench.EngineeringWorkbenchBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.GlassBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** Registro de blocos do ModTek. */
public final class ModBlocks {
    private ModBlocks() {}

    private static final DeferredRegister<net.minecraft.world.level.block.Block> BLOCKS =
            DeferredRegister.create(ForgeRegistries.BLOCKS, ModTek.MOD_ID);

    /** Luz do Forno de Inducao por faixa de calor (frio, ~500 C, ~950 C, ~1400 C+). */
    private static final int[] LIGHT_BY_HEAT = {2, 7, 11, 14};

    public static final RegistryObject<EngineeringWorkbenchBlock> ENGINEERING_WORKBENCH = BLOCKS.register("engineering_workbench",
            () -> new EngineeringWorkbenchBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_GRAY)
                    .strength(3.5F, 6.0F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.METAL)
                    .lightLevel(state -> 6) // lampadas e tubos ambar iluminam um pouco em volta
                    .noOcclusion()));

    public static final RegistryObject<CncLatheBlock> CNC_LATHE = BLOCKS.register("cnc_lathe",
            () -> new CncLatheBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_GRAY)
                    .strength(3.5F, 6.0F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.METAL)
                    .lightLevel(state -> state.getValue(CncLatheBlock.RUNNING) ? 8 : 4) // luminaria e valvula ambar
                    .noOcclusion()));

    public static final RegistryObject<ArcCutterBlock> ARC_CUTTER = BLOCKS.register("arc_cutter",
            () -> new ArcCutterBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_GRAY)
                    .strength(3.5F, 6.0F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.METAL)
                    .lightLevel(state -> state.getValue(ArcCutterBlock.RUNNING) ? 11 : 3) // arco eletrico + valvula
                    .noOcclusion()));

    public static final RegistryObject<InductionFurnaceBlock> INDUCTION_FURNACE = BLOCKS.register("induction_furnace",
            () -> new InductionFurnaceBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_GRAY)
                    .strength(3.5F, 6.0F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.METAL)
                    .lightLevel(state -> LIGHT_BY_HEAT[state.getValue(InductionFurnaceBlock.HEAT)]) // metal incandescente
                    .noOcclusion()));

    public static final RegistryObject<PeltierGeneratorBlock> PELTIER_GENERATOR = BLOCKS.register("peltier_generator",
            () -> new PeltierGeneratorBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_GRAY)
                    .strength(3.5F, 6.0F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.METAL)
                    .lightLevel(state -> state.getValue(PeltierGeneratorBlock.LIT) ? 10 : 2) // camara quente e filamentos
                    .noOcclusion()));

    public static final RegistryObject<WindTurbineBlock> WIND_TURBINE = BLOCKS.register("wind_turbine",
            () -> new WindTurbineBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_GRAY)
                    .strength(3.5F, 6.0F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.METAL)
                    .lightLevel(state -> state.getValue(WindTurbineBlock.LIT) ? 7 : 0) // farol e barra
                    .noOcclusion()));

    // ---------------- Gerador de Vibracao / Impacto (Era 1) e o casulo piezoeletrico ----------------
    public static final RegistryObject<PiezoGeneratorBlock> PIEZO_GENERATOR = BLOCKS.register("piezo_generator",
            () -> new PiezoGeneratorBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_GRAY)
                    .strength(3.5F, 6.0F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.METAL)
                    .lightLevel(state -> state.getValue(PiezoGeneratorBlock.ACTIVE) ? 10
                            : state.getValue(PiezoGeneratorBlock.HAS_CRYSTAL) ? 4 : 0) // cristal e lampada ambar
                    .noOcclusion()));

    /** Rocha de Casulo Piezoeletrico: casca do casulo (pedra escura estriada com veios ambar). */
    public static final RegistryObject<Block> PIEZO_CASING_STONE = BLOCKS.register("piezo_casing_stone",
            () -> new Block(BlockBehaviour.Properties.copy(Blocks.DEEPSLATE).strength(3.0F, 6.0F)));

    public static final RegistryObject<BuddingPiezoBlock> BUDDING_PIEZO_BLOCK = BLOCKS.register("budding_piezo_block",
            () -> new BuddingPiezoBlock(BlockBehaviour.Properties.copy(Blocks.BUDDING_AMETHYST).mapColor(MapColor.COLOR_ORANGE)));

    /** Aglomerado e brotos (4 estagios, como a ametista): luz 1 / 2 / 4 / 5. */
    public static final RegistryObject<AmethystClusterBlock> PIEZO_CLUSTER = BLOCKS.register("piezo_cluster",
            () -> new AmethystClusterBlock(7, 3, BlockBehaviour.Properties.copy(Blocks.AMETHYST_CLUSTER).mapColor(MapColor.COLOR_ORANGE)));
    public static final RegistryObject<AmethystClusterBlock> LARGE_PIEZO_BUD = BLOCKS.register("large_piezo_bud",
            () -> new AmethystClusterBlock(5, 3, BlockBehaviour.Properties.copy(Blocks.LARGE_AMETHYST_BUD).mapColor(MapColor.COLOR_ORANGE)));
    public static final RegistryObject<AmethystClusterBlock> MEDIUM_PIEZO_BUD = BLOCKS.register("medium_piezo_bud",
            () -> new AmethystClusterBlock(4, 3, BlockBehaviour.Properties.copy(Blocks.MEDIUM_AMETHYST_BUD).mapColor(MapColor.COLOR_ORANGE)));
    public static final RegistryObject<AmethystClusterBlock> SMALL_PIEZO_BUD = BLOCKS.register("small_piezo_bud",
            () -> new AmethystClusterBlock(3, 4, BlockBehaviour.Properties.copy(Blocks.SMALL_AMETHYST_BUD).mapColor(MapColor.COLOR_ORANGE)));

    /** Fase 1: Projetor Holografico (biblioteca de simulacao + holograma da obra no terreno). */
    public static final RegistryObject<com.modtek.simulation.HoloProjectorBlock> HOLO_PROJECTOR = BLOCKS.register("holo_projector",
            () -> new com.modtek.simulation.HoloProjectorBlock(BlockBehaviour.Properties.of().mapColor(MapColor.METAL)
                    .strength(3f, 6f).requiresCorrectToolForDrops().noOcclusion()
                    .lightLevel(s -> s.getValue(com.modtek.simulation.HoloProjectorBlock.ACTIVE) ? 9 : 3)));

    public static final RegistryObject<CreativeSourceBlock> CREATIVE_SOURCE = BLOCKS.register("creative_source",
            () -> new CreativeSourceBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_ORANGE)
                    .strength(2.0F, 6.0F)
                    .sound(SoundType.METAL)
                    .lightLevel(state -> 10)
                    .noOcclusion()));

    public static final RegistryObject<GlassBlock> BOROSILICATE_GLASS = BLOCKS.register("borosilicate_glass",
            () -> new GlassBlock(BlockBehaviour.Properties.copy(Blocks.GLASS).strength(0.6F, 8.0F)));

    // ---------------- Minerios Survival (Era 1 -> 3) ----------------
    public static final RegistryObject<Block> ZINC_ORE = BLOCKS.register("zinc_ore",
            () -> new GlintOreBlock(BlockBehaviour.Properties.copy(Blocks.IRON_ORE).strength(3.0F, 3.0F)));
    public static final RegistryObject<Block> TIN_ORE = BLOCKS.register("tin_ore",
            () -> new GlintOreBlock(BlockBehaviour.Properties.copy(Blocks.COPPER_ORE).strength(3.0F, 3.0F)));
    public static final RegistryObject<Block> DEEPSLATE_TITANIUM_ORE = BLOCKS.register("deepslate_titanium_ore",
            () -> new GlintOreBlock(BlockBehaviour.Properties.copy(Blocks.DEEPSLATE_DIAMOND_ORE).strength(4.5F, 6.0F)));

    // ---------------- Camara de Gas Supercritico (multibloco 3x5x3, Era 2) ----------------
    private static BlockBehaviour.Properties ceramic() {
        return BlockBehaviour.Properties.of()
                .mapColor(MapColor.QUARTZ)
                .strength(4.0F, 9.0F)
                .requiresCorrectToolForDrops()
                .sound(SoundType.METAL).noOcclusion();
    }

    public static final RegistryObject<SupercriticalControllerBlock> SUPERCRITICAL_CONTROLLER = BLOCKS.register("supercritical_controller",
            () -> new SupercriticalControllerBlock(ceramic()
                    .lightLevel(state -> state.getValue(SupercriticalControllerBlock.FORMED) ? 7 : 2))); // tela

    public static final RegistryObject<Block> SUPERCRITICAL_COMPRESSOR_BASE = BLOCKS.register("supercritical_compressor_base",
            () -> new SupercriticalPartBlock(ceramic().noOcclusion()));

    public static final RegistryObject<GlassBlock> SUPERCRITICAL_REINFORCED_GLASS = BLOCKS.register("supercritical_reinforced_glass",
            () -> new SupercriticalPartGlassBlock(BlockBehaviour.Properties.copy(Blocks.GLASS).strength(1.5F, 12.0F).sound(SoundType.GLASS).noOcclusion()));

    public static final RegistryObject<SupercriticalRotorBlock> SUPERCRITICAL_ROTOR_CORE = BLOCKS.register("supercritical_rotor_core",
            () -> new SupercriticalRotorBlock(ceramic()
                    .mapColor(MapColor.COLOR_ORANGE)
                    .noOcclusion()
                    .lightLevel(state -> state.getValue(SupercriticalRotorBlock.LIT) ? 13 : 0))); // vortice ambar

    public static final RegistryObject<Block> SUPERCRITICAL_RADIATOR = BLOCKS.register("supercritical_radiator",
            () -> new SupercriticalPartBlock(ceramic().noOcclusion()));

    public static final RegistryObject<SupercriticalPortBlock> SUPERCRITICAL_FLUID_PORT = BLOCKS.register("supercritical_fluid_port",
            () -> new SupercriticalPortBlock(ceramic(), true));

    public static final RegistryObject<SupercriticalPortBlock> SUPERCRITICAL_ENERGY_PORT = BLOCKS.register("supercritical_energy_port",
            () -> new SupercriticalPortBlock(ceramic(), false));

    // ---------------- Usina Eletroquimica (multibloco 5x4x3, Era 2) ----------------
    public static final RegistryObject<ElectrochemControllerBlock> ELECTROCHEM_CONTROLLER = BLOCKS.register("electrochem_controller",
            () -> new ElectrochemControllerBlock(ceramic()
                    .lightLevel(state -> state.getValue(ElectrochemControllerBlock.FORMED) ? 7 : 2)));

    public static final RegistryObject<Block> ELECTROCHEM_TANK_BASE = BLOCKS.register("electrochem_tank_base",
            () -> new SupercriticalPartBlock(ceramic().noOcclusion()));

    public static final RegistryObject<GlassBlock> ELECTROCHEM_GLASS = BLOCKS.register("electrochem_glass",
            () -> new SupercriticalPartGlassBlock(BlockBehaviour.Properties.copy(Blocks.GLASS).strength(1.5F, 12.0F).sound(SoundType.GLASS).noOcclusion()));

    public static final RegistryObject<Block> ELECTROCHEM_ELECTRODE_RACK = BLOCKS.register("electrochem_electrode_rack",
            () -> new SupercriticalPartBlock(ceramic().noOcclusion()));

    public static final RegistryObject<Block> ELECTROCHEM_EXHAUST = BLOCKS.register("electrochem_exhaust",
            () -> new SupercriticalPartBlock(ceramic().noOcclusion()));

    public static final RegistryObject<ElectrochemPortBlock> ELECTROCHEM_FLUID_IN = BLOCKS.register("electrochem_fluid_in",
            () -> new ElectrochemPortBlock(ceramic(), ElectrochemPortBlock.Kind.FLUID_IN));

    public static final RegistryObject<ElectrochemPortBlock> ELECTROCHEM_FLUID_OUT = BLOCKS.register("electrochem_fluid_out",
            () -> new ElectrochemPortBlock(ceramic(), ElectrochemPortBlock.Kind.FLUID_OUT));

    public static final RegistryObject<ElectrochemPortBlock> ELECTROCHEM_ENERGY_PORT = BLOCKS.register("electrochem_energy_port",
            () -> new ElectrochemPortBlock(ceramic(), ElectrochemPortBlock.Kind.ENERGY));

    public static final RegistryObject<ElectrochemPortBlock> ELECTROCHEM_PLATE_FEEDER = BLOCKS.register("electrochem_plate_feeder",
            () -> new ElectrochemPortBlock(ceramic(), ElectrochemPortBlock.Kind.FEEDER));

    // ---------------- Reator de Arco em Gas Nobre (multibloco 3x5x3, Era 2) ----------------
    public static final RegistryObject<ArcReactorControllerBlock> ARC_REACTOR_CONTROLLER = BLOCKS.register("arc_reactor_controller",
            () -> new ArcReactorControllerBlock(ceramic()
                    .lightLevel(state -> state.getValue(ArcReactorControllerBlock.FORMED) ? 7 : 2)));

    public static final RegistryObject<Block> ARC_REACTOR_BASE = BLOCKS.register("arc_reactor_base",
            () -> new SupercriticalPartBlock(ceramic().noOcclusion()));

    public static final RegistryObject<GlassBlock> ARC_REACTOR_GLASS = BLOCKS.register("arc_reactor_glass",
            () -> new SupercriticalPartGlassBlock(BlockBehaviour.Properties.copy(Blocks.GLASS).strength(1.5F, 12.0F).sound(SoundType.GLASS).noOcclusion()));

    public static final RegistryObject<ArcElectrodeBlock> ARC_REACTOR_ELECTRODE = BLOCKS.register("arc_reactor_electrode",
            () -> new ArcElectrodeBlock(ceramic()
                    .noOcclusion()
                    .lightLevel(state -> state.getValue(ArcElectrodeBlock.LIT) ? 14 : 0))); // arco ilumina a camara

    public static final RegistryObject<Block> ARC_REACTOR_COOLING_CAP = BLOCKS.register("arc_reactor_cooling_cap",
            () -> new SupercriticalPartBlock(ceramic().noOcclusion()));

    public static final RegistryObject<ArcReactorPortBlock> ARC_REACTOR_GAS_PORT = BLOCKS.register("arc_reactor_gas_port",
            () -> new ArcReactorPortBlock(ceramic(), ArcReactorPortBlock.Kind.GAS));

    public static final RegistryObject<ArcReactorPortBlock> ARC_REACTOR_COOLANT_PORT = BLOCKS.register("arc_reactor_coolant_port",
            () -> new ArcReactorPortBlock(ceramic(), ArcReactorPortBlock.Kind.COOLANT));

    public static final RegistryObject<ArcReactorPortBlock> ARC_REACTOR_ENERGY_PORT = BLOCKS.register("arc_reactor_energy_port",
            () -> new ArcReactorPortBlock(ceramic(), ArcReactorPortBlock.Kind.ENERGY));

    // ---------------- Torre de Cristalizacao Reativa (multibloco 3x6x3, Era 2) ----------------
    public static final RegistryObject<CrystallizerControllerBlock> CRYSTALLIZER_CONTROLLER = BLOCKS.register("crystallizer_controller",
            () -> new CrystallizerControllerBlock(ceramic()
                    .lightLevel(state -> state.getValue(CrystallizerControllerBlock.FORMED) ? 7 : 2)));

    public static final RegistryObject<Block> CRYSTALLIZER_BASE = BLOCKS.register("crystallizer_base",
            () -> new SupercriticalPartBlock(ceramic().noOcclusion()));

    public static final RegistryObject<GlassBlock> CRYSTALLIZER_GLASS = BLOCKS.register("crystallizer_glass",
            () -> new SupercriticalPartGlassBlock(BlockBehaviour.Properties.copy(Blocks.GLASS).strength(1.5F, 12.0F).sound(SoundType.GLASS).noOcclusion()));

    public static final RegistryObject<ThermalCoreBlock> CRYSTALLIZER_THERMAL_CORE = BLOCKS.register("crystallizer_thermal_core",
            () -> new ThermalCoreBlock(ceramic()
                    .lightLevel(state -> state.getValue(ThermalCoreBlock.LIT) ? 10 : 0))); // bicos azul-gelo

    public static final RegistryObject<Block> CRYSTALLIZER_TOP_CAP = BLOCKS.register("crystallizer_top_cap",
            () -> new SupercriticalPartBlock(ceramic().noOcclusion()));

    public static final RegistryObject<CrystallizerPortBlock> CRYSTALLIZER_FLUID_IN = BLOCKS.register("crystallizer_fluid_in",
            () -> new CrystallizerPortBlock(ceramic(), CrystallizerPortBlock.Kind.FLUID_IN));

    public static final RegistryObject<CrystallizerPortBlock> CRYSTALLIZER_ITEM_OUT = BLOCKS.register("crystallizer_item_out",
            () -> new CrystallizerPortBlock(ceramic(), CrystallizerPortBlock.Kind.ITEM_OUT));

    public static final RegistryObject<CrystallizerPortBlock> CRYSTALLIZER_ENERGY_PORT = BLOCKS.register("crystallizer_energy_port",
            () -> new CrystallizerPortBlock(ceramic(), CrystallizerPortBlock.Kind.ENERGY));

    // ---------------- Acelerador de Particulas em Anel (multibloco 7x3x7, Era 3) ----------------
    /** Era 3: carcaca de titanio grafite (mais dura que a ceramica da Era 2). */
    private static BlockBehaviour.Properties titanium() {
        return BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_GRAY)
                .strength(6.0F, 20.0F)
                .requiresCorrectToolForDrops()
                .sound(SoundType.NETHERITE_BLOCK).noOcclusion();
    }

    public static final RegistryObject<AcceleratorControllerBlock> ACCELERATOR_CONTROLLER = BLOCKS.register("accelerator_controller",
            () -> new AcceleratorControllerBlock(titanium()
                    .lightLevel(state -> state.getValue(AcceleratorControllerBlock.FORMED) ? 9 : 3))); // tela holografica

    public static final RegistryObject<Block> ACCELERATOR_CASING = BLOCKS.register("accelerator_casing",
            () -> new SupercriticalPartBlock(titanium().noOcclusion().lightLevel(state -> 3)));

    public static final RegistryObject<Block> ACCELERATOR_SUPERMAGNET = BLOCKS.register("accelerator_supermagnet",
            () -> new SupercriticalPartBlock(titanium().noOcclusion().strength(8.0F, 30.0F).lightLevel(state -> 6)));

    public static final RegistryObject<GlassBlock> ACCELERATOR_BEAM_GLASS = BLOCKS.register("accelerator_beam_glass",
            () -> new SupercriticalPartGlassBlock(BlockBehaviour.Properties.copy(Blocks.GLASS).strength(3.0F, 20.0F).sound(SoundType.GLASS).noOcclusion()));

    public static final RegistryObject<Block> ACCELERATOR_COLLISION_CHAMBER = BLOCKS.register("accelerator_collision_chamber",
            () -> new SupercriticalPartBlock(titanium().noOcclusion().lightLevel(state -> 5)));

    public static final RegistryObject<AcceleratorPortBlock> ACCELERATOR_ENERGY_IN = BLOCKS.register("accelerator_energy_in",
            () -> new AcceleratorPortBlock(titanium(), AcceleratorPortBlock.Kind.ENERGY_IN));

    public static final RegistryObject<AcceleratorPortBlock> ACCELERATOR_ENERGY_OUT = BLOCKS.register("accelerator_energy_out",
            () -> new AcceleratorPortBlock(titanium(), AcceleratorPortBlock.Kind.ENERGY_OUT));

    public static final RegistryObject<AcceleratorPortBlock> ACCELERATOR_COOLANT_PORT = BLOCKS.register("accelerator_coolant_port",
            () -> new AcceleratorPortBlock(titanium(), AcceleratorPortBlock.Kind.COOLANT));

    public static final RegistryObject<AcceleratorPortBlock> ACCELERATOR_ITEM_PORT = BLOCKS.register("accelerator_item_port",
            () -> new AcceleratorPortBlock(titanium(), AcceleratorPortBlock.Kind.ITEM));

    // ---------------- Computacao (Era 3): Data Center, rede, Terminal de IA e PC Pessoal ----------------
    private static BlockBehaviour.Properties tech() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GRAY).strength(4.0F, 12.0F)
                .requiresCorrectToolForDrops().sound(SoundType.NETHERITE_BLOCK).noOcclusion();
    }

    public static final RegistryObject<DatacenterRackBlock> DATACENTER_RACK = BLOCKS.register("datacenter_rack",
            () -> new DatacenterRackBlock(tech().noOcclusion().lightLevel(s -> s.getValue(DatacenterRackBlock.POWERED) ? 6 : 0)));

    public static final RegistryObject<DcMachineBlock> RACK_COOLER = BLOCKS.register("rack_cooler",
            () -> new DcMachineBlock(tech().noOcclusion().lightLevel(s -> s.getValue(DcMachineBlock.ACTIVE) ? 5 : 0),
                    ModBlockEntities.RACK_COOLER, RackCoolerBlockEntity::new, Block.box(0, 0, 0, 16, 16, 16)));

    // ---- cabos em 4 niveis (o nivel 1 mantem o id antigo); ver TieredCable
    public static final RegistryObject<FiberOpticCableBlock> FIBER_OPTIC_CABLE = fiber("fiber_optic_cable", 1);
    public static final RegistryObject<FiberOpticCableBlock> FIBER_OPTIC_CABLE_T2 = fiber("fiber_optic_cable_t2", 2);
    public static final RegistryObject<FiberOpticCableBlock> FIBER_OPTIC_CABLE_T3 = fiber("fiber_optic_cable_t3", 3);
    public static final RegistryObject<FiberOpticCableBlock> FIBER_OPTIC_CABLE_T4 = fiber("fiber_optic_cable_t4", 4);

    public static final RegistryObject<EnergyCableBlock> ENERGY_CABLE = energyCable("energy_cable", 1);
    public static final RegistryObject<EnergyCableBlock> ENERGY_CABLE_T2 = energyCable("energy_cable_t2", 2);
    public static final RegistryObject<EnergyCableBlock> ENERGY_CABLE_T3 = energyCable("energy_cable_t3", 3);
    public static final RegistryObject<EnergyCableBlock> ENERGY_CABLE_T4 = energyCable("energy_cable_t4", 4);

    public static final RegistryObject<NetworkCableBlock> NETWORK_CABLE = networkCable("network_cable", 1);
    public static final RegistryObject<NetworkCableBlock> NETWORK_CABLE_T2 = networkCable("network_cable_t2", 2);
    public static final RegistryObject<NetworkCableBlock> NETWORK_CABLE_T3 = networkCable("network_cable_t3", 3);
    public static final RegistryObject<NetworkCableBlock> NETWORK_CABLE_T4 = networkCable("network_cable_t4", 4);

    private static RegistryObject<FiberOpticCableBlock> fiber(String id, int tier) {
        return BLOCKS.register(id, () -> new FiberOpticCableBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_CYAN)
                .strength(0.5F).sound(SoundType.WOOL).noOcclusion().lightLevel(s -> 2 + tier), tier));
    }

    private static RegistryObject<EnergyCableBlock> energyCable(String id, int tier) {
        return BLOCKS.register(id, () -> new EnergyCableBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GRAY)
                .strength(0.5F + 0.25F * tier).sound(tier >= 3 ? SoundType.METAL : SoundType.WOOL).noOcclusion()
                .lightLevel(s -> tier == 4 ? 4 : 0), tier));
    }

    private static RegistryObject<NetworkCableBlock> networkCable(String id, int tier) {
        return BLOCKS.register(id, () -> new NetworkCableBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLUE)
                .strength(0.3F).sound(SoundType.WOOL).noOcclusion()
                .lightLevel(s -> s.getValue(NetworkCableBlock.ACTIVE) ? 2 : 0), tier));
    }

    public static final RegistryObject<DcMachineBlock> NETWORK_ROUTER = BLOCKS.register("network_router",
            () -> new DcMachineBlock(tech().noOcclusion().lightLevel(s -> s.getValue(DcMachineBlock.ACTIVE) ? 6 : 0),
                    ModBlockEntities.NETWORK_ROUTER, NetworkRouterBlockEntity::new, net.minecraft.world.phys.shapes.Shapes.or(Block.box(0, 0, 0, 16, 10, 16), Block.box(3, 10, 3, 13, 16, 13))));

    public static final RegistryObject<DcMachineBlock> UPLINK_ANTENNA = BLOCKS.register("uplink_antenna",
            () -> new DcMachineBlock(tech().noOcclusion().lightLevel(s -> s.getValue(DcMachineBlock.ACTIVE) ? 7 : 0),
                    ModBlockEntities.UPLINK_ANTENNA, UplinkAntennaBlockEntity::new, Block.box(1, 0, 1, 15, 16, 15)));

    /** Criativo, sem receita: FE infinita + Internet num raio de 128 blocos. */
    public static final RegistryObject<DcMachineBlock> INFINITE_NETWORK_CORE = BLOCKS.register("infinite_network_core",
            () -> new DcMachineBlock(tech().noOcclusion().strength(-1.0F, 3_600_000.0F).lightLevel(s -> 12),
                    ModBlockEntities.INFINITE_NETWORK_CORE, InfiniteNetworkCoreBlockEntity::new, Block.box(0, 0, 0, 16, 16, 16)));

    public static final RegistryObject<AiTerminalBlock> AI_TERMINAL = BLOCKS.register("ai_terminal",
            () -> new AiTerminalBlock(tech().noOcclusion().lightLevel(s -> s.getValue(AiTerminalBlock.ONLINE) ? 10 : 3)));

    public static final RegistryObject<ModularDeskBlock> MODULAR_DESK = BLOCKS.register("modular_desk",
            () -> new ModularDeskBlock(tech().strength(2.0F, 6.0F).noOcclusion()));

    public static final RegistryObject<PcMonitorBlock> PC_MONITOR = BLOCKS.register("pc_monitor",
            () -> new PcMonitorBlock(tech().strength(1.5F, 6.0F).noOcclusion().lightLevel(s -> s.getValue(PcMonitorBlock.ACTIVE) ? 8 : 0)));

    public static final RegistryObject<KeyboardAndMouseBlock> KEYBOARD_AND_MOUSE = BLOCKS.register("keyboard_and_mouse",
            () -> new KeyboardAndMouseBlock(tech().strength(0.8F, 3.0F).noOcclusion().noCollission().lightLevel(s -> 4)));

    public static final RegistryObject<PcCaseBlock> PC_CASE_STANDARD = BLOCKS.register("pc_case_standard",
            () -> new PcCaseBlock(tech().strength(2.5F, 8.0F).noOcclusion().lightLevel(s -> s.getValue(PcCaseBlock.POWERED) ? 5 : 0), false));

    public static final RegistryObject<PcCaseBlock> PC_CASE_PANORAMIC = BLOCKS.register("pc_case_panoramic",
            () -> new PcCaseBlock(tech().strength(2.5F, 8.0F).noOcclusion().lightLevel(s -> s.getValue(PcCaseBlock.POWERED) ? 8 : 0), true));

    // ---------------- Fase 5: Tubos Logisticos (Item e Fluido) ----------------
    public static final RegistryObject<com.modtek.core.logistics.ItemDrumBlock> ITEM_DRUM = BLOCKS.register("item_drum",
            () -> new com.modtek.core.logistics.ItemDrumBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GRAY).strength(2.5F, 8.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).noOcclusion(), 64));
    public static final RegistryObject<com.modtek.core.logistics.ItemDrumBlock> ITEM_DRUM_LARGE = BLOCKS.register("item_drum_large",
            () -> new com.modtek.core.logistics.ItemDrumBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GRAY).strength(3.0F, 8.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).noOcclusion(), 512));
    public static final RegistryObject<com.modtek.core.transport.TransportPadBlock> TRANSPORT_PAD = BLOCKS.register("transport_pad",
            () -> new com.modtek.core.transport.TransportPadBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).strength(3.0F, 8.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).noOcclusion()));
    public static final RegistryObject<com.modtek.machines.engine.AtomizedEngineBlock> ATOMIZED_ENGINE = BLOCKS.register("atomized_engine",
            () -> new com.modtek.machines.engine.AtomizedEngineBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GRAY).strength(3.0F, 8.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).noOcclusion()));
    public static final RegistryObject<com.modtek.core.logistics.ConveyorBlock> CONVEYOR = BLOCKS.register("conveyor",
            () -> new com.modtek.core.logistics.ConveyorBlock(BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(1.5F, 6.0F).sound(SoundType.METAL).noOcclusion()));
    public static final RegistryObject<com.modtek.core.logistics.LogisticsBlock> BELT_SPLITTER = logistics("belt_splitter", com.modtek.core.logistics.LogisticsPiece.SPLITTER);
    public static final RegistryObject<com.modtek.core.logistics.LogisticsBlock> BELT_FILTER = logistics("belt_filter", com.modtek.core.logistics.LogisticsPiece.FILTER);
    public static final RegistryObject<com.modtek.core.logistics.LogisticsBlock> BELT_LIFT = logistics("belt_lift", com.modtek.core.logistics.LogisticsPiece.LIFT);
    public static final RegistryObject<com.modtek.core.logistics.LogisticsBlock> BELT_BRIDGE = logistics("belt_bridge", com.modtek.core.logistics.LogisticsPiece.BRIDGE);
    public static final RegistryObject<com.modtek.core.logistics.LogisticsBlock> BELT_PRESS = logistics("belt_press", com.modtek.core.logistics.LogisticsPiece.PRESS);
    public static final RegistryObject<com.modtek.core.logistics.LogisticsBlock> BELT_SAW = logistics("belt_saw", com.modtek.core.logistics.LogisticsPiece.SAW);

    private static RegistryObject<com.modtek.core.logistics.LogisticsBlock> logistics(String id, com.modtek.core.logistics.LogisticsPiece piece) {
        return BLOCKS.register(id, () -> new com.modtek.core.logistics.LogisticsBlock(
                BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(1.5F, 6.0F).sound(SoundType.METAL).noOcclusion(), piece));
    }

    public static final RegistryObject<com.modtek.factory.RobotArmBlock> ROBOT_ARM = BLOCKS.register("robot_arm",
            () -> new com.modtek.factory.RobotArmBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_ORANGE).strength(2F, 6.0F).sound(SoundType.METAL).noOcclusion().lightLevel(st -> 9)));
    public static final RegistryObject<com.modtek.hardware.HwBenchBlock> HW_BENCH = BLOCKS.register("hw_bench",
            () -> new com.modtek.hardware.HwBenchBlock(BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(2F, 6.0F).sound(SoundType.METAL).noOcclusion().lightLevel(s -> 10)));
    public static final RegistryObject<com.modtek.factory.PenBlock> ANIMAL_PEN = BLOCKS.register("animal_pen",
            () -> new com.modtek.factory.PenBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GREEN).strength(2F, 6.0F).sound(SoundType.METAL).noOcclusion().lightLevel(st -> 9), false));
    public static final RegistryObject<com.modtek.factory.PenBlock> MOB_GRINDER = BLOCKS.register("mob_grinder",
            () -> new com.modtek.factory.PenBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_RED).strength(2F, 6.0F).sound(SoundType.METAL).noOcclusion().lightLevel(st -> 9), true));
    public static final RegistryObject<com.modtek.factory.QuarryBlock> QUARRY = BLOCKS.register("quarry",
            () -> new com.modtek.factory.QuarryBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_ORANGE).strength(2F, 6.0F).sound(SoundType.METAL).noOcclusion().lightLevel(st -> 9)));
    public static final RegistryObject<com.modtek.factory.FactoryBrainBlock> FACTORY_BRAIN = BLOCKS.register("factory_brain",
            () -> new com.modtek.factory.FactoryBrainBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_PURPLE).strength(2F, 6.0F).sound(SoundType.METAL).noOcclusion().lightLevel(st -> 9)));
    public static final RegistryObject<com.modtek.factory.StorageBlock> WAREHOUSE = BLOCKS.register("warehouse",
            () -> new com.modtek.factory.StorageBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_CYAN).strength(2F, 6.0F).sound(SoundType.METAL).noOcclusion().lightLevel(st -> 9), false));
    public static final RegistryObject<com.modtek.factory.StorageBlock> WAREHOUSE_SHELF = BLOCKS.register("warehouse_shelf",
            () -> new com.modtek.factory.ShelfBlock(BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(2F, 6.0F).sound(SoundType.METAL).noOcclusion()));
    public static final RegistryObject<com.modtek.core.logistics.ItemPipeBlock> ITEM_PIPE = BLOCKS.register("item_pipe",
            () -> new com.modtek.core.logistics.ItemPipeBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_GRAY).strength(1.5F, 6.0F).sound(SoundType.METAL).noOcclusion()));
    public static final RegistryObject<com.modtek.core.logistics.FluidPipeBlock> FLUID_PIPE = BLOCKS.register("fluid_pipe",
            () -> new com.modtek.core.logistics.FluidPipeBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_LIGHT_BLUE).strength(1.5F, 6.0F).sound(SoundType.METAL).noOcclusion()));


    // ---------------- Fase 5: Acustica & Cimatica ----------------
    public static final RegistryObject<com.modtek.machines.shaping.ResonantHammerBlock> RESONANT_HAMMER = BLOCKS.register("resonant_hammer",
            () -> new com.modtek.machines.shaping.ResonantHammerBlock(titanium().noOcclusion()));


    // ---------------- Fase 4: Camara Cirurgica (multibloco 3x4x3, Era 3) ----------------
    public static final RegistryObject<com.modtek.surgery.SurgicalChamberBlock> SURGICAL_CHAMBER = BLOCKS.register("surgical_chamber",
            () -> new com.modtek.surgery.SurgicalChamberBlock(tech().noOcclusion().lightLevel(s -> 8)));
    public static final RegistryObject<Block> SURGICAL_BASE = BLOCKS.register("surgical_base",
            () -> new SupercriticalPartBlock(titanium().noOcclusion()));
    public static final RegistryObject<Block> SURGICAL_FRAME = BLOCKS.register("surgical_frame",
            () -> new SupercriticalPartBlock(titanium().noOcclusion()));
    public static final RegistryObject<Block> PRECISION_ARM = BLOCKS.register("precision_arm",
            () -> new SupercriticalPartBlock(titanium().noOcclusion()));
    public static final RegistryObject<Block> OPERATING_LAMP = BLOCKS.register("operating_lamp",
            () -> new SupercriticalPartBlock(titanium().noOcclusion().lightLevel(s -> 10)));

    // ---------------- Infraestrutura: Cubos de Energia T1-T4 e Tanque Industrial ----------------
    public static final RegistryObject<com.modtek.core.energy.EnergyCubeBlock> ENERGY_CUBE_T1 = BLOCKS.register("energy_cube_t1",
            () -> new com.modtek.core.energy.EnergyCubeBlock(tech().noOcclusion().lightLevel(s -> 4), 1));
    public static final RegistryObject<com.modtek.core.energy.EnergyCubeBlock> ENERGY_CUBE_T2 = BLOCKS.register("energy_cube_t2",
            () -> new com.modtek.core.energy.EnergyCubeBlock(tech().noOcclusion().lightLevel(s -> 6), 2));
    public static final RegistryObject<com.modtek.core.energy.EnergyCubeBlock> ENERGY_CUBE_T3 = BLOCKS.register("energy_cube_t3",
            () -> new com.modtek.core.energy.EnergyCubeBlock(tech().noOcclusion().lightLevel(s -> 8), 3));
    public static final RegistryObject<com.modtek.core.energy.EnergyCubeBlock> ENERGY_CUBE_T4 = BLOCKS.register("energy_cube_t4",
            () -> new com.modtek.core.energy.EnergyCubeBlock(tech().noOcclusion().lightLevel(s -> 11), 4));
    public static final RegistryObject<com.modtek.core.logistics.FluidTankBlock> FLUID_TANK = BLOCKS.register("fluid_tank",
            () -> new com.modtek.core.logistics.FluidTankBlock(tech().noOcclusion()));

    // ---------------- Automacao Mecanica & Robotica IA ----------------
    public static final RegistryObject<com.modtek.automation.MechanicalArmBlock> MECHANICAL_ARM = BLOCKS.register("mechanical_arm",
            () -> new com.modtek.automation.MechanicalArmBlock(tech().noOcclusion()));
    public static final RegistryObject<com.modtek.automation.MechanicalSawBlock> MECHANICAL_SAW = BLOCKS.register("mechanical_saw",
            () -> new com.modtek.automation.MechanicalSawBlock(tech().noOcclusion()));
    public static final RegistryObject<com.modtek.automation.MechanicalDrillBlock> MECHANICAL_DRILL = BLOCKS.register("mechanical_drill",
            () -> new com.modtek.automation.MechanicalDrillBlock(tech().noOcclusion()));
    public static final RegistryObject<com.modtek.automation.MechanicalHarvesterBlock> MECHANICAL_HARVESTER = BLOCKS.register("mechanical_harvester",
            () -> new com.modtek.automation.MechanicalHarvesterBlock(tech().noOcclusion()));
    public static final RegistryObject<com.modtek.automation.AutoAssemblerBlock> AUTO_ASSEMBLER = BLOCKS.register("auto_assembler",
            () -> new com.modtek.automation.AutoAssemblerBlock(tech().noOcclusion()));
    public static final RegistryObject<com.modtek.automation.FarmStationBlock> FARM_STATION = BLOCKS.register("farm_station",
            () -> new com.modtek.automation.FarmStationBlock(tech().noOcclusion()));
    public static final RegistryObject<com.modtek.automation.FarmRailBlock> FARM_RAIL = BLOCKS.register("farm_rail",
            () -> new com.modtek.automation.FarmRailBlock(tech().noOcclusion()));
    public static final RegistryObject<Block> INDUSTRIAL_CASING = BLOCKS.register("industrial_casing", () -> new com.modtek.automation.IndustrialCasingBlock(tech().noOcclusion()));
    public static final RegistryObject<com.modtek.automation.MegaMachineBlock> MEGA_PRESS = BLOCKS.register("mega_press",
            () -> new com.modtek.automation.MegaMachineBlock(tech().noOcclusion()));
    public static final RegistryObject<com.modtek.automation.MegaMachineBlock> MEGA_CRUSHER = BLOCKS.register("mega_crusher",
            () -> new com.modtek.automation.MegaMachineBlock(tech().noOcclusion()));
    public static final RegistryObject<com.modtek.automation.MegaMachineBlock> MEGA_FURNACE = BLOCKS.register("mega_furnace",
            () -> new com.modtek.automation.MegaMachineBlock(tech().noOcclusion()));
    public static final RegistryObject<com.modtek.robotics.DroneDockBlock> DRONE_DOCK = BLOCKS.register("drone_dock",
            () -> new com.modtek.robotics.DroneDockBlock(tech().lightLevel(s -> 6)));

    // ---------------- Endgame AAA: Power Sinks, Quimica, UPS, Redstone, Camera ----------------
    public static final RegistryObject<com.modtek.endgame.MatterSynthesizerBlock> MATTER_SYNTHESIZER = BLOCKS.register("matter_synthesizer",
            () -> new com.modtek.endgame.MatterSynthesizerBlock(tech().noOcclusion().lightLevel(s -> 10)));
    public static final RegistryObject<com.modtek.endgame.LaserQuarryBlock> LASER_QUARRY = BLOCKS.register("laser_quarry",
            () -> new com.modtek.endgame.LaserQuarryBlock(tech().noOcclusion().lightLevel(s -> 9)));
    public static final RegistryObject<com.modtek.chemistry.CryoPlantBlock> CRYO_PLANT = BLOCKS.register("cryo_plant",
            () -> new com.modtek.chemistry.CryoPlantBlock(tech().noOcclusion().lightLevel(s -> 10)));
    public static final RegistryObject<com.modtek.chemistry.AcidRecyclerBlock> ACID_RECYCLER = BLOCKS.register("acid_recycler",
            () -> new com.modtek.chemistry.AcidRecyclerBlock(tech().noOcclusion().lightLevel(s -> 5)));
    public static final RegistryObject<com.modtek.chemistry.LeachingVatBlock> LEACHING_VAT = BLOCKS.register("leaching_vat",
            () -> new com.modtek.chemistry.LeachingVatBlock(tech().noOcclusion().lightLevel(s -> 10)));
    public static final RegistryObject<com.modtek.datacenter.DatacenterUpsBlock> DATACENTER_UPS = BLOCKS.register("datacenter_ups",
            () -> new com.modtek.datacenter.DatacenterUpsBlock(tech().noOcclusion().lightLevel(s -> 4)));
    public static final RegistryObject<com.modtek.datacenter.SecurityCameraBlock> SECURITY_CAMERA = BLOCKS.register("security_camera",
            () -> new com.modtek.datacenter.SecurityCameraBlock(tech().noOcclusion().lightLevel(s -> 4)));
    public static final RegistryObject<com.modtek.ai.bench.NeuralBenchBlock> NEURAL_BENCH = BLOCKS.register("neural_bench",
            () -> new com.modtek.ai.bench.NeuralBenchBlock(tech().noOcclusion().lightLevel(s -> 10)));
    public static final RegistryObject<com.modtek.surgery.BodyPrototypeBlock> BODY_PROTOTYPE = BLOCKS.register("body_prototype",
            () -> new com.modtek.surgery.BodyPrototypeBlock(tech().noOcclusion().lightLevel(s -> 5)));
    public static final RegistryObject<com.modtek.robotics.AndroidSkinStationBlock> ANDROID_SKIN_STATION = BLOCKS.register("android_skin_station",
            () -> new com.modtek.robotics.AndroidSkinStationBlock(tech().noOcclusion().lightLevel(s -> 5)));
    public static final RegistryObject<com.modtek.surgery.AdvancedSurgeryStationBlock> ADVANCED_SURGERY_STATION = BLOCKS.register("advanced_surgery_station",
            () -> new com.modtek.surgery.AdvancedSurgeryStationBlock(tech().noOcclusion().lightLevel(s -> 10)));
    public static final RegistryObject<com.modtek.surgery.CryoChamberBlock> CRYO_CHAMBER = BLOCKS.register("cryo_chamber",
            () -> new com.modtek.surgery.CryoChamberBlock(tech().noOcclusion().lightLevel(s -> 7)));

    public static void register(IEventBus bus) {
        BLOCKS.register(bus);
    }
}
