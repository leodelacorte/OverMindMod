package com.modtek.core;

import com.modtek.ModTek;
import com.modtek.ai.AiTerminalMenu;
import com.modtek.datacenter.DatacenterRackMenu;
import com.modtek.datacenter.PcCaseMenu;
import com.modtek.datacenter.PcMonitorMenu;
import com.modtek.machines.accelerator.AcceleratorMenu;
import com.modtek.machines.arcreactor.ArcReactorMenu;
import com.modtek.machines.crystallizer.CrystallizerMenu;
import com.modtek.machines.electrochem.ElectrochemMenu;
import com.modtek.machines.furnace.InductionFurnaceMenu;
import com.modtek.machines.peltier.PeltierGeneratorMenu;
import com.modtek.machines.piezo.PiezoGeneratorMenu;
import com.modtek.machines.supercritical.SupercriticalMenu;
import com.modtek.machines.wind.WindTurbineMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraftforge.common.extensions.IForgeMenuType;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** Registro das telas (menus) das maquinas. */
public final class ModMenus {
    private ModMenus() {}

    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(ForgeRegistries.MENU_TYPES, ModTek.MOD_ID);

    public static final RegistryObject<MenuType<InductionFurnaceMenu>> INDUCTION_FURNACE = MENUS.register("induction_furnace",
            () -> IForgeMenuType.create(InductionFurnaceMenu::new));

    public static final RegistryObject<MenuType<com.modtek.machines.workbench.WorkbenchMenu>> ENGINEERING_WORKBENCH = MENUS.register("engineering_workbench",
            () -> IForgeMenuType.create(com.modtek.machines.workbench.WorkbenchMenu::new));

    public static final RegistryObject<MenuType<com.modtek.machines.shaping.ShapingMenu>> SHAPING_MACHINE = MENUS.register("shaping_machine",
            () -> IForgeMenuType.create(com.modtek.machines.shaping.ShapingMenu::new));

    public static final RegistryObject<MenuType<PeltierGeneratorMenu>> PELTIER_GENERATOR = MENUS.register("peltier_generator",
            () -> IForgeMenuType.create(PeltierGeneratorMenu::new));

    public static final RegistryObject<MenuType<WindTurbineMenu>> WIND_TURBINE = MENUS.register("wind_turbine",
            () -> IForgeMenuType.create(WindTurbineMenu::new));

    public static final RegistryObject<MenuType<SupercriticalMenu>> SUPERCRITICAL = MENUS.register("supercritical",
            () -> IForgeMenuType.create(SupercriticalMenu::new));

    public static final RegistryObject<MenuType<ElectrochemMenu>> ELECTROCHEM = MENUS.register("electrochem",
            () -> IForgeMenuType.create(ElectrochemMenu::new));

    public static final RegistryObject<MenuType<ArcReactorMenu>> ARC_REACTOR = MENUS.register("arc_reactor",
            () -> IForgeMenuType.create(ArcReactorMenu::new));

    public static final RegistryObject<MenuType<CrystallizerMenu>> CRYSTALLIZER = MENUS.register("crystallizer",
            () -> IForgeMenuType.create(CrystallizerMenu::new));

    public static final RegistryObject<MenuType<AcceleratorMenu>> ACCELERATOR = MENUS.register("accelerator",
            () -> IForgeMenuType.create(AcceleratorMenu::new));

    public static final RegistryObject<MenuType<PiezoGeneratorMenu>> PIEZO_GENERATOR = MENUS.register("piezo_generator",
            () -> IForgeMenuType.create(PiezoGeneratorMenu::new));

    public static final RegistryObject<MenuType<DatacenterRackMenu>> DATACENTER_RACK = MENUS.register("datacenter_rack",
            () -> IForgeMenuType.create(DatacenterRackMenu::new));

    public static final RegistryObject<MenuType<PcCaseMenu>> PC_CASE = MENUS.register("pc_case",
            () -> IForgeMenuType.create(PcCaseMenu::new));

    public static final RegistryObject<MenuType<AiTerminalMenu>> AI_TERMINAL = MENUS.register("ai_terminal",
            () -> IForgeMenuType.create(AiTerminalMenu::new));

    public static final RegistryObject<MenuType<PcMonitorMenu>> PC_MONITOR = MENUS.register("pc_monitor",
            () -> IForgeMenuType.create(PcMonitorMenu::new));

    public static final RegistryObject<MenuType<com.modtek.surgery.SurgicalChamberMenu>> SURGICAL_CHAMBER = MENUS.register("surgical_chamber",
            () -> IForgeMenuType.create(com.modtek.surgery.SurgicalChamberMenu::new));
    public static final RegistryObject<MenuType<com.modtek.robotics.AndroidMenu>> ANDROID = MENUS.register("android",
            () -> IForgeMenuType.create(com.modtek.robotics.AndroidMenu::new));

    /** Tela unica das maquinas utilitarias (core/machine). */
    public static final RegistryObject<MenuType<com.modtek.core.machine.UtilityMenu>> UTILITY = MENUS.register("utility",
            () -> IForgeMenuType.create(com.modtek.core.machine.UtilityMenu::new));

    public static void register(IEventBus bus) {
        MENUS.register(bus);
    }
}
