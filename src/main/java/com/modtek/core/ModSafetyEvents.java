package com.modtek.core;

import com.modtek.ModTek;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.MissingMappingsEvent;

/**
 * Protecao de mundos antigos: registra e ignora com seguranca IDs {@code modtek:*} removidos ou renomeados,
 * evitando travamentos silenciosos ou perda de carregamento de saves antigos.
 */
@Mod.EventBusSubscriber(modid = ModTek.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class ModSafetyEvents {
    private ModSafetyEvents() {}

    @SubscribeEvent
    public static void onMissingBlocks(MissingMappingsEvent event) {
        for (MissingMappingsEvent.Mapping<Block> m : event.getMappings(ForgeRegistries.Keys.BLOCKS, ModTek.MOD_ID)) {
            ModTek.LOGGER.warn("Bloco antigo ausente no save ignorado com seguranca: {}", m.getKey());
            m.ignore();
        }
        for (MissingMappingsEvent.Mapping<Item> m : event.getMappings(ForgeRegistries.Keys.ITEMS, ModTek.MOD_ID)) {
            ModTek.LOGGER.warn("Item antigo ausente no save ignorado com seguranca: {}", m.getKey());
            m.ignore();
        }
    }
}
