package com.modtek.core;

import com.modtek.ModTek;
import com.modtek.ai.AiTerminalBlockEntity;
import com.modtek.core.energy.EnergyCableBlockEntity;
import com.modtek.datacenter.DatacenterRackBlockEntity;
import com.modtek.datacenter.InfiniteNetworkCoreBlockEntity;
import com.modtek.datacenter.NetworkRouterBlockEntity;
import com.modtek.datacenter.PcCaseBlockEntity;
import com.modtek.datacenter.PcMonitorBlockEntity;
import com.modtek.datacenter.RackCoolerBlockEntity;
import com.modtek.datacenter.UplinkAntennaBlockEntity;
import com.modtek.machines.accelerator.AcceleratorControllerBlockEntity;
import com.modtek.machines.accelerator.AcceleratorPortBlockEntity;
import com.modtek.machines.arc.ArcCutterBlockEntity;
import com.modtek.machines.arcreactor.ArcReactorControllerBlockEntity;
import com.modtek.machines.arcreactor.ArcReactorPortBlockEntity;
import com.modtek.machines.crystallizer.CrystallizerControllerBlockEntity;
import com.modtek.machines.crystallizer.CrystallizerPortBlockEntity;
import com.modtek.machines.electrochem.ElectrochemControllerBlockEntity;
import com.modtek.machines.electrochem.ElectrochemPortBlockEntity;
import com.modtek.machines.furnace.InductionFurnaceBlockEntity;
import com.modtek.machines.lathe.CncLatheBlockEntity;
import com.modtek.machines.peltier.PeltierGeneratorBlockEntity;
import com.modtek.machines.piezo.PiezoGeneratorBlockEntity;
import com.modtek.machines.source.CreativeSourceBlockEntity;
import com.modtek.machines.supercritical.SupercriticalControllerBlockEntity;
import com.modtek.machines.supercritical.SupercriticalPortBlockEntity;
import com.modtek.machines.wind.WindTurbineBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** Registro dos tipos de block entity do ModTek. */
public final class ModBlockEntities {
    private ModBlockEntities() {}

    private static final DeferredRegister<BlockEntityType<?>> TYPES =
            DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, ModTek.MOD_ID);

    @SuppressWarnings("DataFlowIssue")
    public static final RegistryObject<BlockEntityType<CncLatheBlockEntity>> CNC_LATHE = TYPES.register("cnc_lathe",
            () -> BlockEntityType.Builder.of(CncLatheBlockEntity::new, ModBlocks.CNC_LATHE.get()).build(null));

    @SuppressWarnings("DataFlowIssue")
    public static final RegistryObject<BlockEntityType<ArcCutterBlockEntity>> ARC_CUTTER = TYPES.register("arc_cutter",
            () -> BlockEntityType.Builder.of(ArcCutterBlockEntity::new, ModBlocks.ARC_CUTTER.get()).build(null));

    @SuppressWarnings("DataFlowIssue")
    public static final RegistryObject<BlockEntityType<InductionFurnaceBlockEntity>> INDUCTION_FURNACE = TYPES.register("induction_furnace",
            () -> BlockEntityType.Builder.of(InductionFurnaceBlockEntity::new, ModBlocks.INDUCTION_FURNACE.get()).build(null));

    @SuppressWarnings("DataFlowIssue")
    public static final RegistryObject<BlockEntityType<com.modtek.simulation.HoloProjectorBlockEntity>> HOLO_PROJECTOR = TYPES.register("holo_projector",
            () -> BlockEntityType.Builder.of(com.modtek.simulation.HoloProjectorBlockEntity::new, ModBlocks.HOLO_PROJECTOR.get()).build(null));


    public static final RegistryObject<BlockEntityType<com.modtek.machines.shaping.ResonantHammerBlockEntity>> RESONANT_HAMMER = TYPES.register("resonant_hammer",
            () -> BlockEntityType.Builder.of(com.modtek.machines.shaping.ResonantHammerBlockEntity::new, ModBlocks.RESONANT_HAMMER.get()).build(null));


    public static final RegistryObject<BlockEntityType<CreativeSourceBlockEntity>> CREATIVE_SOURCE = TYPES.register("creative_source",
            () -> BlockEntityType.Builder.of(CreativeSourceBlockEntity::new, ModBlocks.CREATIVE_SOURCE.get()).build(null));

    @SuppressWarnings("DataFlowIssue")
    public static final RegistryObject<BlockEntityType<PeltierGeneratorBlockEntity>> PELTIER_GENERATOR = TYPES.register("peltier_generator",
            () -> BlockEntityType.Builder.of(PeltierGeneratorBlockEntity::new, ModBlocks.PELTIER_GENERATOR.get()).build(null));

    @SuppressWarnings("DataFlowIssue")
    public static final RegistryObject<BlockEntityType<WindTurbineBlockEntity>> WIND_TURBINE = TYPES.register("wind_turbine",
            () -> BlockEntityType.Builder.of(WindTurbineBlockEntity::new, ModBlocks.WIND_TURBINE.get()).build(null));

    @SuppressWarnings("DataFlowIssue")
    public static final RegistryObject<BlockEntityType<SupercriticalControllerBlockEntity>> SUPERCRITICAL_CONTROLLER = TYPES.register("supercritical_controller",
            () -> BlockEntityType.Builder.of(SupercriticalControllerBlockEntity::new, ModBlocks.SUPERCRITICAL_CONTROLLER.get()).build(null));

    /** Valvula de Fluido e Tomada FE usam o mesmo tipo (so repassam a capacidade do terminal). */
    @SuppressWarnings("DataFlowIssue")
    public static final RegistryObject<BlockEntityType<SupercriticalPortBlockEntity>> SUPERCRITICAL_PORT = TYPES.register("supercritical_port",
            () -> BlockEntityType.Builder.of(SupercriticalPortBlockEntity::new,
                    ModBlocks.SUPERCRITICAL_FLUID_PORT.get(), ModBlocks.SUPERCRITICAL_ENERGY_PORT.get()).build(null));

    @SuppressWarnings("DataFlowIssue")
    public static final RegistryObject<BlockEntityType<ElectrochemControllerBlockEntity>> ELECTROCHEM_CONTROLLER = TYPES.register("electrochem_controller",
            () -> BlockEntityType.Builder.of(ElectrochemControllerBlockEntity::new, ModBlocks.ELECTROCHEM_CONTROLLER.get()).build(null));

    /** As 4 portas da usina usam o mesmo tipo (so repassam a capacidade do terminal). */
    @SuppressWarnings("DataFlowIssue")
    public static final RegistryObject<BlockEntityType<ElectrochemPortBlockEntity>> ELECTROCHEM_PORT = TYPES.register("electrochem_port",
            () -> BlockEntityType.Builder.of(ElectrochemPortBlockEntity::new, ModBlocks.ELECTROCHEM_FLUID_IN.get(),
                    ModBlocks.ELECTROCHEM_FLUID_OUT.get(), ModBlocks.ELECTROCHEM_ENERGY_PORT.get(),
                    ModBlocks.ELECTROCHEM_PLATE_FEEDER.get()).build(null));

    @SuppressWarnings("DataFlowIssue")
    public static final RegistryObject<BlockEntityType<ArcReactorControllerBlockEntity>> ARC_REACTOR_CONTROLLER = TYPES.register("arc_reactor_controller",
            () -> BlockEntityType.Builder.of(ArcReactorControllerBlockEntity::new, ModBlocks.ARC_REACTOR_CONTROLLER.get()).build(null));

    /** As 3 portas do reator usam o mesmo tipo (so repassam a capacidade do terminal). */
    @SuppressWarnings("DataFlowIssue")
    public static final RegistryObject<BlockEntityType<ArcReactorPortBlockEntity>> ARC_REACTOR_PORT = TYPES.register("arc_reactor_port",
            () -> BlockEntityType.Builder.of(ArcReactorPortBlockEntity::new, ModBlocks.ARC_REACTOR_GAS_PORT.get(),
                    ModBlocks.ARC_REACTOR_COOLANT_PORT.get(), ModBlocks.ARC_REACTOR_ENERGY_PORT.get()).build(null));

    @SuppressWarnings("DataFlowIssue")
    public static final RegistryObject<BlockEntityType<CrystallizerControllerBlockEntity>> CRYSTALLIZER_CONTROLLER = TYPES.register("crystallizer_controller",
            () -> BlockEntityType.Builder.of(CrystallizerControllerBlockEntity::new, ModBlocks.CRYSTALLIZER_CONTROLLER.get()).build(null));

    /** As 3 portas da torre usam o mesmo tipo (so repassam a capacidade do terminal). */
    @SuppressWarnings("DataFlowIssue")
    public static final RegistryObject<BlockEntityType<CrystallizerPortBlockEntity>> CRYSTALLIZER_PORT = TYPES.register("crystallizer_port",
            () -> BlockEntityType.Builder.of(CrystallizerPortBlockEntity::new, ModBlocks.CRYSTALLIZER_FLUID_IN.get(),
                    ModBlocks.CRYSTALLIZER_ITEM_OUT.get(), ModBlocks.CRYSTALLIZER_ENERGY_PORT.get()).build(null));

    @SuppressWarnings("DataFlowIssue")
    public static final RegistryObject<BlockEntityType<AcceleratorControllerBlockEntity>> ACCELERATOR_CONTROLLER = TYPES.register("accelerator_controller",
            () -> BlockEntityType.Builder.of(AcceleratorControllerBlockEntity::new, ModBlocks.ACCELERATOR_CONTROLLER.get()).build(null));

    /** As 4 portas do acelerador usam o mesmo tipo (so repassam a capacidade do terminal). */
    @SuppressWarnings("DataFlowIssue")
    public static final RegistryObject<BlockEntityType<AcceleratorPortBlockEntity>> ACCELERATOR_PORT = TYPES.register("accelerator_port",
            () -> BlockEntityType.Builder.of(AcceleratorPortBlockEntity::new, ModBlocks.ACCELERATOR_ENERGY_IN.get(),
                    ModBlocks.ACCELERATOR_ENERGY_OUT.get(), ModBlocks.ACCELERATOR_COOLANT_PORT.get(),
                    ModBlocks.ACCELERATOR_ITEM_PORT.get()).build(null));

    @SuppressWarnings("DataFlowIssue")
    public static final RegistryObject<BlockEntityType<PiezoGeneratorBlockEntity>> PIEZO_GENERATOR = TYPES.register("piezo_generator",
            () -> BlockEntityType.Builder.of(PiezoGeneratorBlockEntity::new, ModBlocks.PIEZO_GENERATOR.get()).build(null));

    @SuppressWarnings("DataFlowIssue")
    public static final RegistryObject<BlockEntityType<DatacenterRackBlockEntity>> DATACENTER_RACK = TYPES.register("datacenter_rack",
            () -> BlockEntityType.Builder.of(DatacenterRackBlockEntity::new, ModBlocks.DATACENTER_RACK.get()).build(null));

    @SuppressWarnings("DataFlowIssue")
    public static final RegistryObject<BlockEntityType<RackCoolerBlockEntity>> RACK_COOLER = TYPES.register("rack_cooler",
            () -> BlockEntityType.Builder.of(RackCoolerBlockEntity::new, ModBlocks.RACK_COOLER.get()).build(null));

    @SuppressWarnings("DataFlowIssue")
    public static final RegistryObject<BlockEntityType<EnergyCableBlockEntity>> ENERGY_CABLE = TYPES.register("energy_cable",
            () -> BlockEntityType.Builder.of(EnergyCableBlockEntity::new, ModBlocks.ENERGY_CABLE.get(),
                    ModBlocks.ENERGY_CABLE_T2.get(), ModBlocks.ENERGY_CABLE_T3.get(), ModBlocks.ENERGY_CABLE_T4.get()).build(null));

    @SuppressWarnings("DataFlowIssue")
    public static final RegistryObject<BlockEntityType<NetworkRouterBlockEntity>> NETWORK_ROUTER = TYPES.register("network_router",
            () -> BlockEntityType.Builder.of(NetworkRouterBlockEntity::new, ModBlocks.NETWORK_ROUTER.get()).build(null));

    @SuppressWarnings("DataFlowIssue")
    public static final RegistryObject<BlockEntityType<UplinkAntennaBlockEntity>> UPLINK_ANTENNA = TYPES.register("uplink_antenna",
            () -> BlockEntityType.Builder.of(UplinkAntennaBlockEntity::new, ModBlocks.UPLINK_ANTENNA.get()).build(null));

    @SuppressWarnings("DataFlowIssue")
    public static final RegistryObject<BlockEntityType<InfiniteNetworkCoreBlockEntity>> INFINITE_NETWORK_CORE = TYPES.register("infinite_network_core",
            () -> BlockEntityType.Builder.of(InfiniteNetworkCoreBlockEntity::new, ModBlocks.INFINITE_NETWORK_CORE.get()).build(null));

    @SuppressWarnings("DataFlowIssue")
    public static final RegistryObject<BlockEntityType<AiTerminalBlockEntity>> AI_TERMINAL = TYPES.register("ai_terminal",
            () -> BlockEntityType.Builder.of(AiTerminalBlockEntity::new, ModBlocks.AI_TERMINAL.get()).build(null));

    @SuppressWarnings("DataFlowIssue")
    public static final RegistryObject<BlockEntityType<PcCaseBlockEntity>> PC_CASE = TYPES.register("pc_case",
            () -> BlockEntityType.Builder.of(PcCaseBlockEntity::new, ModBlocks.PC_CASE_STANDARD.get(), ModBlocks.PC_CASE_PANORAMIC.get()).build(null));

    @SuppressWarnings("DataFlowIssue")
    public static final RegistryObject<BlockEntityType<PcMonitorBlockEntity>> PC_MONITOR = TYPES.register("pc_monitor",
            () -> BlockEntityType.Builder.of(PcMonitorBlockEntity::new, ModBlocks.PC_MONITOR.get()).build(null));

    @SuppressWarnings("DataFlowIssue")
    public static final RegistryObject<BlockEntityType<com.modtek.core.logistics.ItemDrumBlockEntity>> ITEM_DRUM = TYPES.register("item_drum",
            () -> BlockEntityType.Builder.of(com.modtek.core.logistics.ItemDrumBlockEntity::new, ModBlocks.ITEM_DRUM.get(), ModBlocks.ITEM_DRUM_LARGE.get()).build(null));
    public static final RegistryObject<BlockEntityType<com.modtek.core.transport.TransportPadBlockEntity>> TRANSPORT_PAD = TYPES.register("transport_pad",
            () -> BlockEntityType.Builder.of(com.modtek.core.transport.TransportPadBlockEntity::new, ModBlocks.TRANSPORT_PAD.get()).build(null));
    public static final RegistryObject<BlockEntityType<com.modtek.machines.engine.AtomizedEngineBlockEntity>> ATOMIZED_ENGINE = TYPES.register("atomized_engine",
            () -> BlockEntityType.Builder.of(com.modtek.machines.engine.AtomizedEngineBlockEntity::new, ModBlocks.ATOMIZED_ENGINE.get()).build(null));
    public static final RegistryObject<BlockEntityType<com.modtek.core.logistics.ConveyorBlockEntity>> CONVEYOR = TYPES.register("conveyor",
            () -> BlockEntityType.Builder.of(com.modtek.core.logistics.ConveyorBlockEntity::new, ModBlocks.CONVEYOR.get()).build(null));
    public static final RegistryObject<BlockEntityType<com.modtek.core.logistics.LogisticsBlockEntity>> LOGISTICS = TYPES.register("logistics",
            () -> BlockEntityType.Builder.of(com.modtek.core.logistics.LogisticsBlockEntity::new, ModBlocks.BELT_SPLITTER.get(), ModBlocks.BELT_FILTER.get(), ModBlocks.BELT_LIFT.get(), ModBlocks.BELT_BRIDGE.get(), ModBlocks.BELT_PRESS.get(), ModBlocks.BELT_SAW.get()).build(null));
    public static final RegistryObject<BlockEntityType<com.modtek.factory.RobotArmBlockEntity>> ROBOT_ARM = TYPES.register("robot_arm",
            () -> BlockEntityType.Builder.of(com.modtek.factory.RobotArmBlockEntity::new, ModBlocks.ROBOT_ARM.get()).build(null));
    public static final RegistryObject<BlockEntityType<com.modtek.hardware.HwBenchBlockEntity>> HW_BENCH = TYPES.register("hw_bench",
            () -> BlockEntityType.Builder.of(com.modtek.hardware.HwBenchBlockEntity::new, ModBlocks.HW_BENCH.get()).build(null));
    public static final RegistryObject<BlockEntityType<com.modtek.factory.PenBlockEntity>> PEN = TYPES.register("pen",
            () -> BlockEntityType.Builder.of(com.modtek.factory.PenBlockEntity::new, ModBlocks.ANIMAL_PEN.get(), ModBlocks.MOB_GRINDER.get()).build(null));
    public static final RegistryObject<BlockEntityType<com.modtek.factory.QuarryBlockEntity>> QUARRY = TYPES.register("quarry",
            () -> BlockEntityType.Builder.of(com.modtek.factory.QuarryBlockEntity::new, ModBlocks.QUARRY.get()).build(null));
    public static final RegistryObject<BlockEntityType<com.modtek.factory.FactoryBrainBlockEntity>> FACTORY_BRAIN = TYPES.register("factory_brain",
            () -> BlockEntityType.Builder.of(com.modtek.factory.FactoryBrainBlockEntity::new, ModBlocks.FACTORY_BRAIN.get()).build(null));
    public static final RegistryObject<BlockEntityType<com.modtek.factory.WarehouseBlockEntity>> WAREHOUSE = TYPES.register("warehouse",
            () -> BlockEntityType.Builder.of(com.modtek.factory.WarehouseBlockEntity::new, ModBlocks.WAREHOUSE.get()).build(null));
    public static final RegistryObject<BlockEntityType<com.modtek.factory.ShelfBlockEntity>> SHELF = TYPES.register("warehouse_shelf",
            () -> BlockEntityType.Builder.of(com.modtek.factory.ShelfBlockEntity::new, ModBlocks.WAREHOUSE_SHELF.get()).build(null));
    public static final RegistryObject<BlockEntityType<com.modtek.core.logistics.ItemPipeBlockEntity>> ITEM_PIPE = TYPES.register("item_pipe",
            () -> BlockEntityType.Builder.of(com.modtek.core.logistics.ItemPipeBlockEntity::new, ModBlocks.ITEM_PIPE.get()).build(null));

    @SuppressWarnings("DataFlowIssue")
    public static final RegistryObject<BlockEntityType<com.modtek.core.logistics.FluidPipeBlockEntity>> FLUID_PIPE = TYPES.register("fluid_pipe",
            () -> BlockEntityType.Builder.of(com.modtek.core.logistics.FluidPipeBlockEntity::new, ModBlocks.FLUID_PIPE.get()).build(null));

    @SuppressWarnings("DataFlowIssue")
    public static final RegistryObject<BlockEntityType<com.modtek.surgery.SurgicalChamberBlockEntity>> SURGICAL_CHAMBER = TYPES.register("surgical_chamber",
            () -> BlockEntityType.Builder.of(com.modtek.surgery.SurgicalChamberBlockEntity::new, ModBlocks.SURGICAL_CHAMBER.get()).build(null));

    @SuppressWarnings("DataFlowIssue")
    public static final RegistryObject<BlockEntityType<com.modtek.core.energy.EnergyCubeBlockEntity>> ENERGY_CUBE = TYPES.register("energy_cube",
            () -> BlockEntityType.Builder.of(com.modtek.core.energy.EnergyCubeBlockEntity::new,
                    ModBlocks.ENERGY_CUBE_T1.get(), ModBlocks.ENERGY_CUBE_T2.get(),
                    ModBlocks.ENERGY_CUBE_T3.get(), ModBlocks.ENERGY_CUBE_T4.get()).build(null));

    @SuppressWarnings("DataFlowIssue")
    public static final RegistryObject<BlockEntityType<com.modtek.core.logistics.FluidTankBlockEntity>> FLUID_TANK = TYPES.register("fluid_tank",
            () -> BlockEntityType.Builder.of(com.modtek.core.logistics.FluidTankBlockEntity::new, ModBlocks.FLUID_TANK.get()).build(null));

    @SuppressWarnings("DataFlowIssue")
    public static final RegistryObject<BlockEntityType<com.modtek.automation.MechanicalArmBlockEntity>> MECHANICAL_ARM = TYPES.register("mechanical_arm",
            () -> BlockEntityType.Builder.of(com.modtek.automation.MechanicalArmBlockEntity::new, ModBlocks.MECHANICAL_ARM.get()).build(null));
    @SuppressWarnings("DataFlowIssue")
    public static final RegistryObject<BlockEntityType<com.modtek.automation.MechanicalSawBlockEntity>> MECHANICAL_SAW = TYPES.register("mechanical_saw",
            () -> BlockEntityType.Builder.of(com.modtek.automation.MechanicalSawBlockEntity::new, ModBlocks.MECHANICAL_SAW.get()).build(null));
    @SuppressWarnings("DataFlowIssue")
    public static final RegistryObject<BlockEntityType<com.modtek.automation.MechanicalDrillBlockEntity>> MECHANICAL_DRILL = TYPES.register("mechanical_drill",
            () -> BlockEntityType.Builder.of(com.modtek.automation.MechanicalDrillBlockEntity::new, ModBlocks.MECHANICAL_DRILL.get()).build(null));
    @SuppressWarnings("DataFlowIssue")
    public static final RegistryObject<BlockEntityType<com.modtek.automation.MechanicalHarvesterBlockEntity>> MECHANICAL_HARVESTER = TYPES.register("mechanical_harvester",
            () -> BlockEntityType.Builder.of(com.modtek.automation.MechanicalHarvesterBlockEntity::new, ModBlocks.MECHANICAL_HARVESTER.get()).build(null));
    @SuppressWarnings("DataFlowIssue")
    public static final RegistryObject<BlockEntityType<com.modtek.automation.AutoAssemblerBlockEntity>> AUTO_ASSEMBLER = TYPES.register("auto_assembler",
            () -> BlockEntityType.Builder.of(com.modtek.automation.AutoAssemblerBlockEntity::new, ModBlocks.AUTO_ASSEMBLER.get()).build(null));
    @SuppressWarnings("DataFlowIssue")
    public static final RegistryObject<BlockEntityType<com.modtek.automation.FarmStationBlockEntity>> FARM_STATION = TYPES.register("farm_station",
            () -> BlockEntityType.Builder.of(com.modtek.automation.FarmStationBlockEntity::new, ModBlocks.FARM_STATION.get()).build(null));
    @SuppressWarnings("DataFlowIssue")
    public static final RegistryObject<BlockEntityType<com.modtek.automation.MegaMachineBlockEntity>> MEGA_MACHINE = TYPES.register("mega_machine",
            () -> BlockEntityType.Builder.of(com.modtek.automation.MegaMachineBlockEntity::new, ModBlocks.MEGA_PRESS.get(), ModBlocks.MEGA_CRUSHER.get(), ModBlocks.MEGA_FURNACE.get()).build(null));
    @SuppressWarnings("DataFlowIssue")
    public static final RegistryObject<BlockEntityType<com.modtek.robotics.DroneDockBlockEntity>> DRONE_DOCK = TYPES.register("drone_dock",
            () -> BlockEntityType.Builder.of(com.modtek.robotics.DroneDockBlockEntity::new, ModBlocks.DRONE_DOCK.get()).build(null));

    @SuppressWarnings("DataFlowIssue")
    public static final RegistryObject<BlockEntityType<com.modtek.endgame.MatterSynthesizerBlockEntity>> MATTER_SYNTHESIZER = TYPES.register("matter_synthesizer",
            () -> BlockEntityType.Builder.of(com.modtek.endgame.MatterSynthesizerBlockEntity::new, ModBlocks.MATTER_SYNTHESIZER.get()).build(null));
    @SuppressWarnings("DataFlowIssue")
    public static final RegistryObject<BlockEntityType<com.modtek.endgame.LaserQuarryBlockEntity>> LASER_QUARRY = TYPES.register("laser_quarry",
            () -> BlockEntityType.Builder.of(com.modtek.endgame.LaserQuarryBlockEntity::new, ModBlocks.LASER_QUARRY.get()).build(null));
    @SuppressWarnings("DataFlowIssue")
    public static final RegistryObject<BlockEntityType<com.modtek.chemistry.CryoPlantBlockEntity>> CRYO_PLANT = TYPES.register("cryo_plant",
            () -> BlockEntityType.Builder.of(com.modtek.chemistry.CryoPlantBlockEntity::new, ModBlocks.CRYO_PLANT.get()).build(null));
    @SuppressWarnings("DataFlowIssue")
    public static final RegistryObject<BlockEntityType<com.modtek.chemistry.LeachingVatBlockEntity>> LEACHING_VAT = TYPES.register("leaching_vat",
            () -> BlockEntityType.Builder.of(com.modtek.chemistry.LeachingVatBlockEntity::new, ModBlocks.LEACHING_VAT.get()).build(null));

    public static final RegistryObject<BlockEntityType<com.modtek.chemistry.AcidRecyclerBlockEntity>> ACID_RECYCLER = TYPES.register("acid_recycler",
            () -> BlockEntityType.Builder.of(com.modtek.chemistry.AcidRecyclerBlockEntity::new, ModBlocks.ACID_RECYCLER.get()).build(null));
    @SuppressWarnings("DataFlowIssue")
    public static final RegistryObject<BlockEntityType<com.modtek.datacenter.DatacenterUpsBlockEntity>> DATACENTER_UPS = TYPES.register("datacenter_ups",
            () -> BlockEntityType.Builder.of(com.modtek.datacenter.DatacenterUpsBlockEntity::new, ModBlocks.DATACENTER_UPS.get()).build(null));
    @SuppressWarnings("DataFlowIssue")
    public static final RegistryObject<BlockEntityType<com.modtek.datacenter.SecurityCameraBlock.SecurityCameraBlockEntity>> SECURITY_CAMERA = TYPES.register("security_camera",
            () -> BlockEntityType.Builder.of(com.modtek.datacenter.SecurityCameraBlock.SecurityCameraBlockEntity::new, ModBlocks.SECURITY_CAMERA.get()).build(null));
    @SuppressWarnings("DataFlowIssue")
    public static final RegistryObject<BlockEntityType<com.modtek.surgery.AdvancedSurgeryStationBlockEntity>> ADVANCED_SURGERY_STATION = TYPES.register("advanced_surgery_station",
            () -> BlockEntityType.Builder.of(com.modtek.surgery.AdvancedSurgeryStationBlockEntity::new, ModBlocks.ADVANCED_SURGERY_STATION.get()).build(null));
    @SuppressWarnings("DataFlowIssue")
    public static final RegistryObject<BlockEntityType<com.modtek.surgery.BodyPrototypeBlockEntity>> BODY_PROTOTYPE = TYPES.register("body_prototype",
            () -> BlockEntityType.Builder.of(com.modtek.surgery.BodyPrototypeBlockEntity::new, ModBlocks.BODY_PROTOTYPE.get()).build(null));
    public static final RegistryObject<BlockEntityType<com.modtek.ai.bench.NeuralBenchBlockEntity>> NEURAL_BENCH = TYPES.register("neural_bench",
            () -> BlockEntityType.Builder.of(com.modtek.ai.bench.NeuralBenchBlockEntity::new, ModBlocks.NEURAL_BENCH.get()).build(null));
    public static final RegistryObject<BlockEntityType<com.modtek.robotics.AndroidSkinStationBlockEntity>> ANDROID_SKIN_STATION = TYPES.register("android_skin_station",
            () -> BlockEntityType.Builder.of(com.modtek.robotics.AndroidSkinStationBlockEntity::new, ModBlocks.ANDROID_SKIN_STATION.get()).build(null));
    public static final RegistryObject<BlockEntityType<com.modtek.surgery.CryoChamberBlockEntity>> CRYO_CHAMBER = TYPES.register("cryo_chamber",
            () -> BlockEntityType.Builder.of(com.modtek.surgery.CryoChamberBlockEntity::new, ModBlocks.CRYO_CHAMBER.get()).build(null));

    public static void register(IEventBus bus) {
        TYPES.register(bus);
    }
}
