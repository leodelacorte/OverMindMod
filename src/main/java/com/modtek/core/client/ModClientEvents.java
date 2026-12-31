package com.modtek.core.client;

import com.modtek.ModTek;
import com.modtek.core.ModBlockEntities;
import com.modtek.core.ModMenus;
import com.modtek.ai.client.AiTerminalRenderer;
import com.modtek.ai.client.AiTerminalScreen;
import com.modtek.datacenter.client.DatacenterRackRenderer;
import com.modtek.datacenter.client.DatacenterRackScreen;
import com.modtek.datacenter.client.PcCaseRenderer;
import com.modtek.datacenter.client.PcCaseScreen;
import com.modtek.datacenter.client.PcMonitorScreen;
import com.modtek.machines.accelerator.client.AcceleratorRenderer;
import com.modtek.machines.accelerator.client.AcceleratorScreen;
import com.modtek.machines.arc.client.ArcCutterRenderer;
import com.modtek.machines.arcreactor.client.ArcReactorRenderer;
import com.modtek.machines.arcreactor.client.ArcReactorScreen;
import com.modtek.machines.crystallizer.client.CrystallizerRenderer;
import com.modtek.machines.crystallizer.client.CrystallizerScreen;
import com.modtek.machines.electrochem.client.ElectrochemRenderer;
import com.modtek.machines.electrochem.client.ElectrochemScreen;
import com.modtek.machines.furnace.client.InductionFurnaceRenderer;
import com.modtek.machines.furnace.client.InductionFurnaceScreen;
import com.modtek.machines.lathe.client.CncLatheRenderer;
import com.modtek.machines.peltier.client.PeltierGeneratorRenderer;
import com.modtek.machines.peltier.client.PeltierGeneratorScreen;
import com.modtek.machines.piezo.client.PiezoGeneratorRenderer;
import com.modtek.machines.piezo.client.PiezoGeneratorScreen;
import com.modtek.machines.supercritical.client.SupercriticalRenderer;
import com.modtek.machines.supercritical.client.SupercriticalScreen;
import com.modtek.machines.wind.client.WindTurbineRenderer;
import com.modtek.machines.wind.client.WindTurbineScreen;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.ModelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraftforge.fml.common.Mod;

/** Registros so do cliente: renderizadores de block entity e modelos parciais (pecas animadas). */
@Mod.EventBusSubscriber(modid = ModTek.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ModClientEvents {
    private ModClientEvents() {}

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ModBlockEntities.ROBOT_ARM.get(), ctx -> new com.modtek.factory.client.RobotArmRenderer());
        event.registerBlockEntityRenderer(ModBlockEntities.CNC_LATHE.get(), CncLatheRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.RESONANT_HAMMER.get(), com.modtek.machines.shaping.client.ResonantHammerRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.SURGICAL_CHAMBER.get(), com.modtek.surgery.client.SurgicalChamberRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.HOLO_PROJECTOR.get(), com.modtek.simulation.client.HoloProjectorRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.ARC_CUTTER.get(), ArcCutterRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.INDUCTION_FURNACE.get(), InductionFurnaceRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.PELTIER_GENERATOR.get(), PeltierGeneratorRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.WIND_TURBINE.get(), WindTurbineRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.PIEZO_GENERATOR.get(), PiezoGeneratorRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.SUPERCRITICAL_CONTROLLER.get(), SupercriticalRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.ELECTROCHEM_CONTROLLER.get(), ElectrochemRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.ARC_REACTOR_CONTROLLER.get(), ArcReactorRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.CRYSTALLIZER_CONTROLLER.get(), CrystallizerRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.ACCELERATOR_CONTROLLER.get(), AcceleratorRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.DATACENTER_RACK.get(), DatacenterRackRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.PC_CASE.get(), PcCaseRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.AI_TERMINAL.get(), AiTerminalRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.CONVEYOR.get(), ctx -> new com.modtek.core.client.ConveyorRenderer());
        event.registerBlockEntityRenderer(ModBlockEntities.LOGISTICS.get(), ctx -> new com.modtek.core.client.ConveyorRenderer());
        com.modtek.core.machine.client.MachineRenderers.register(event);
        com.modtek.core.client.MovingRenderers.register(event);
        event.registerEntityRenderer(com.modtek.core.ModEntities.AI_DRONE.get(), com.modtek.robotics.client.AiDroneRenderer::new);
        event.registerEntityRenderer(com.modtek.core.ModEntities.AI_ANDROID.get(), com.modtek.robotics.client.AiAndroidRenderer::new);
        event.registerEntityRenderer(com.modtek.core.ModEntities.WORKER_ROBOT.get(), com.modtek.robotics.client.WorkerRobotRenderer::new);
        event.registerEntityRenderer(com.modtek.core.ModEntities.HUMAN_BODY.get(), com.modtek.surgery.client.HumanBodyRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.BODY_PROTOTYPE.get(), com.modtek.surgery.client.BodyPrototypeRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.ANDROID_SKIN_STATION.get(), com.modtek.robotics.client.AndroidSkinStationRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.HW_BENCH.get(), ctx -> new com.modtek.hardware.client.HwRenderer());
        event.registerBlockEntityRenderer(ModBlockEntities.QUARRY.get(), ctx -> new com.modtek.factory.client.QuarryRenderer());
        event.registerBlockEntityRenderer(ModBlockEntities.SHELF.get(), ctx -> new com.modtek.factory.client.ShelfRenderer());
        event.registerBlockEntityRenderer(ModBlockEntities.PEN.get(), ctx -> new com.modtek.factory.client.PenRenderer());
        event.registerBlockEntityRenderer(ModBlockEntities.FACTORY_BRAIN.get(), ctx -> new com.modtek.factory.client.FactoryBrainRenderer());
        event.registerBlockEntityRenderer(ModBlockEntities.WAREHOUSE.get(), ctx -> new com.modtek.factory.client.WarehouseRenderer());
        event.registerBlockEntityRenderer(ModBlockEntities.NEURAL_BENCH.get(), com.modtek.ai.bench.client.BenchRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.CRYO_CHAMBER.get(), com.modtek.surgery.client.CryoChamberRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.ADVANCED_SURGERY_STATION.get(), com.modtek.surgery.client.AdvancedSurgeryStationRenderer::new);
    }

    @SubscribeEvent
    public static void clientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            MenuScreens.register(ModMenus.UTILITY.get(), com.modtek.core.machine.client.UtilityScreen::new);
            MenuScreens.register(ModMenus.ANDROID.get(), com.modtek.robotics.client.AndroidScreen::new);
            MenuScreens.register(ModMenus.INDUCTION_FURNACE.get(), InductionFurnaceScreen::new);
            MenuScreens.register(ModMenus.ENGINEERING_WORKBENCH.get(), com.modtek.machines.workbench.client.WorkbenchScreen::new);
            MenuScreens.register(ModMenus.SHAPING_MACHINE.get(), com.modtek.machines.shaping.client.ShapingScreen::new);
            MenuScreens.register(ModMenus.PELTIER_GENERATOR.get(), PeltierGeneratorScreen::new);
            MenuScreens.register(ModMenus.WIND_TURBINE.get(), WindTurbineScreen::new);
            MenuScreens.register(ModMenus.PIEZO_GENERATOR.get(), PiezoGeneratorScreen::new);
            MenuScreens.register(ModMenus.SUPERCRITICAL.get(), SupercriticalScreen::new);
            MenuScreens.register(ModMenus.ELECTROCHEM.get(), ElectrochemScreen::new);
            MenuScreens.register(ModMenus.ARC_REACTOR.get(), ArcReactorScreen::new);
            MenuScreens.register(ModMenus.CRYSTALLIZER.get(), CrystallizerScreen::new);
            MenuScreens.register(ModMenus.ACCELERATOR.get(), AcceleratorScreen::new);
            MenuScreens.register(ModMenus.DATACENTER_RACK.get(), DatacenterRackScreen::new);
            MenuScreens.register(ModMenus.PC_CASE.get(), PcCaseScreen::new);
            MenuScreens.register(ModMenus.AI_TERMINAL.get(), AiTerminalScreen::new);
            MenuScreens.register(ModMenus.PC_MONITOR.get(), PcMonitorScreen::new);
            MenuScreens.register(ModMenus.SURGICAL_CHAMBER.get(), com.modtek.surgery.client.SurgicalChamberScreen::new);
        });
    }

    @SubscribeEvent
    public static void registerPartialModels(ModelEvent.RegisterAdditional event) {
        com.modtek.core.machine.client.MachineRenderers.PARTS.forEach(n -> event.register(com.modtek.core.client.Fx.id(n)));
        com.modtek.ai.bench.client.BenchRenderer.PARTS.forEach(n -> event.register(com.modtek.core.client.Fx.id("neural_bench_" + n)));
        com.modtek.robotics.client.WorkerRobotRenderer.PARTS.forEach(n -> event.register(com.modtek.core.client.Fx.id(n)));
        com.modtek.core.client.MovingRenderers.PARTS.forEach(n -> event.register(com.modtek.core.client.Fx.id(n)));
        com.modtek.factory.client.Moving.PARTS.forEach(n -> event.register(com.modtek.core.client.Fx.id(n)));
        com.modtek.factory.client.FactoryBrainRenderer.PARTS.forEach(n -> event.register(com.modtek.core.client.Fx.id(n)));
        com.modtek.factory.client.RobotArmRenderer.PARTS.forEach(n -> event.register(com.modtek.core.client.Fx.id(n)));
        for (String n : new String[]{"cnc_lathe_barra", "cnc_lathe_peca", "arc_cutter_chapa"}) event.register(com.modtek.core.client.Fx.id(n));
        event.register(CncLatheRenderer.SPINDLE);
        event.register(CncLatheRenderer.CARRIAGE);
        event.register(CncLatheRenderer.TIP);
        event.register(ArcCutterRenderer.HEAD);
        event.register(ArcCutterRenderer.TIP);
        event.register(InductionFurnaceRenderer.NEEDLE);
        event.register(PeltierGeneratorRenderer.FAN);
        event.register(PeltierGeneratorRenderer.NEEDLE_HOT);
        event.register(PeltierGeneratorRenderer.NEEDLE_COLD);
        event.register(PeltierGeneratorRenderer.CURVES);
        event.register(PeltierGeneratorRenderer.GLASS);
        event.register(PeltierGeneratorRenderer.CORE_ON);
        event.register(PeltierGeneratorRenderer.CORE_OFF);
        event.register(WindTurbineRenderer.ROTOR);
        event.register(WindTurbineRenderer.ANEMO);
        event.register(WindTurbineRenderer.NEEDLE_WIND);
        event.register(WindTurbineRenderer.NEEDLE_LOAD);
        event.register(WindTurbineRenderer.LEVER);
        event.register(WindTurbineRenderer.BEARING);
        event.register(WindTurbineRenderer.HUB);
        event.register(PiezoGeneratorRenderer.PLATE);
        PcCaseRenderer.allModels().forEach(event::register);
        event.register(SupercriticalRenderer.ROTOR);
        event.register(com.modtek.machines.shaping.client.ResonantHammerRenderer.HEAD);
        event.register(CrystallizerRenderer.SHELL);
        event.register(CrystallizerRenderer.SHELL_GLASS);
        for (var r : new net.minecraft.resources.ResourceLocation[]{SupercriticalRenderer.SHELL, SupercriticalRenderer.SHELL_GLASS,
                ArcReactorRenderer.SHELL, ArcReactorRenderer.SHELL_GLASS, ElectrochemRenderer.SHELL, ElectrochemRenderer.SHELL_GLASS,
                AcceleratorRenderer.SHELL, AcceleratorRenderer.SHELL_GLASS}) event.register(r);
        for (var b : new net.minecraft.resources.ResourceLocation[]{CrystallizerRenderer.SHELL, SupercriticalRenderer.SHELL,
                ArcReactorRenderer.SHELL, ElectrochemRenderer.SHELL, AcceleratorRenderer.SHELL}) {
            event.register(ShellRender.part(b, "_lights"));
        }
        var sc = com.modtek.surgery.client.SurgicalChamberRenderer.SHELL;
        for (var r : new net.minecraft.resources.ResourceLocation[]{sc, ShellRender.part(sc, "_glass"), ShellRender.part(sc, "_lights"),
                com.modtek.surgery.client.SurgicalChamberRenderer.ARM_L, com.modtek.surgery.client.SurgicalChamberRenderer.ARM_R}) event.register(r);
        for (var b : new net.minecraft.resources.ResourceLocation[]{sc, CrystallizerRenderer.SHELL, SupercriticalRenderer.SHELL, ArcReactorRenderer.SHELL, ElectrochemRenderer.SHELL, AcceleratorRenderer.SHELL}) {
            event.register(ShellRender.part(b, "_ac"));
            event.register(ShellRender.part(b, "_ac_luz"));
        }
        for (var b : new net.minecraft.resources.ResourceLocation[]{CrystallizerRenderer.SHELL, SupercriticalRenderer.SHELL, ArcReactorRenderer.SHELL}) {
            event.register(ShellRender.part(b, "_fan"));
        }
    }

    /** Vidros e grades de construcao com moldura conectada (ConnectedGlassModel). */
    /** bloco -> largura da moldura (px de 32) que some entre blocos iguais; _ctm de tools/texturas e tools/decoracao. */
    private static final java.util.Map<String, Integer> CONNECTED_GLASS = new java.util.HashMap<>();

    static {
        for (String e : new String[]{"workshop", "ceramic", "titanium"}) {
            CONNECTED_GLASS.put(e + "_glass", 3);
            CONNECTED_GLASS.put(e + "_panel", 5);             // parede de tabuas, azulejos ou chapas com uma moldura so
            CONNECTED_GLASS.put(e + "_grate", 3);
            CONNECTED_GLASS.put(e + "_lamp", 7);              // varias luminarias viram um painel de luz
            CONNECTED_GLASS.put(e + "_panel_smooth", 3);      // painel liso: parede continua
        }
        CONNECTED_GLASS.put("borosilicate_glass", 3);
    }

    @SubscribeEvent
    public static void connectGlass(ModelEvent.ModifyBakingResult event) {
        var models = event.getModels();
        for (var e : models.entrySet()) {
            var id = e.getKey();
            if (id instanceof net.minecraft.client.resources.model.ModelResourceLocation m && m.getNamespace().equals(ModTek.MOD_ID)
                    && !m.getVariant().equals("inventory") && CONNECTED_GLASS.containsKey(m.getPath())) {
                e.setValue(new ConnectedGlassModel(e.getValue(), CONNECTED_GLASS.get(m.getPath())));
            }
        }
    }
}
