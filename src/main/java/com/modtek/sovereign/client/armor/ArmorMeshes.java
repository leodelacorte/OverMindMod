package com.modtek.sovereign.client.armor;

import com.modtek.ModTek;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterClientReloadListenersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.io.IOException;
import java.io.Reader;

/** Guarda o modelo da armadura carregado dos recursos e o esquece quando eles são recarregados. */
@Mod.EventBusSubscriber(modid = ModTek.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ArmorMeshes {
    private static final ResourceLocation SOVEREIGN =
            new ResourceLocation(ModTek.MOD_ID, "geo/armor/sovereign_armor.geo.json");
    private static ArmorMesh sovereign;

    private ArmorMeshes() {
    }

    public static ArmorMesh sovereign() {
        if (sovereign == null) {
            try (Reader reader = Minecraft.getInstance().getResourceManager().getResourceOrThrow(SOVEREIGN).openAsReader()) {
                sovereign = ArmorMesh.parse(reader);
            } catch (IOException e) {
                throw new IllegalStateException("Modelo da armadura ausente: " + SOVEREIGN, e);
            }
        }
        return sovereign;
    }

    @SubscribeEvent
    public static void onReloadListeners(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener((ResourceManagerReloadListener) manager -> {
            sovereign = null;
            MechaPlates.forget();
            ArmorPainter.forget();
            ArmorGlow.forget();
        });
    }
}
