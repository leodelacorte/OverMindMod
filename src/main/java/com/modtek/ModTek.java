package com.modtek;

import com.modtek.core.ModBlockEntities;
import com.modtek.core.ModBlocks;
import com.modtek.core.ModCreativeTabs;
import com.modtek.core.ModItems;
import com.modtek.core.ModMenus;
import com.modtek.core.ModRecipes;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Ponto de entrada do ModTek (Forge 1.20.1). Cada fase do roadmap registra seus sistemas aqui. */
@Mod(ModTek.MOD_ID)
public class ModTek {
    public static final String MOD_ID = "modtek";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    public ModTek() {
        IEventBus modEventBus = FMLJavaModLoadingContext.get().getModEventBus();
        ModBlocks.register(modEventBus);
        com.modtek.core.ModSounds.register(modEventBus);
        com.modtek.core.ModParticles.register(modEventBus);
        com.modtek.core.ModFluids.register(modEventBus);
        com.modtek.core.ModDecor.register(modEventBus);
        ModItems.register(modEventBus);
        com.modtek.sovereign.registry.ModItems.register(modEventBus);
        ModBlockEntities.register(modEventBus);
        com.modtek.core.ModEntities.register(modEventBus);
        ModMenus.register(modEventBus);
        ModRecipes.register(modEventBus);
        ModCreativeTabs.register(modEventBus);
        com.modtek.core.ModNetwork.register();
        com.modtek.sovereign.network.ModNetworking.register();
        // O corpo robotico usa o sistema Soberano (metal liquido, voo, armas) como partes internas, sem vestir armadura.
        com.modtek.surgery.PlayerBodyState.registerBodyAdapter(new com.modtek.surgery.PlayerBodyState.BodyAdapter(
                com.modtek.surgery.PlayerBodyState.DEFAULT_BODY_ID,
                com.modtek.surgery.BodyArmor::wear, com.modtek.surgery.BodyArmor::remove
        ));
        net.minecraftforge.fml.ModLoadingContext.get().registerConfig(net.minecraftforge.fml.config.ModConfig.Type.SERVER, com.modtek.core.ModConfig.SPEC);
        net.minecraftforge.fml.ModLoadingContext.get().registerConfig(net.minecraftforge.fml.config.ModConfig.Type.CLIENT, com.modtek.core.ModClientConfig.SPEC);
        LOGGER.info("OverMind inicializado (Forge 1.20.1)");
    }

    /** {@code modtek:<path>} */
    public static ResourceLocation id(String path) {
        return new ResourceLocation(MOD_ID, path);
    }
}
