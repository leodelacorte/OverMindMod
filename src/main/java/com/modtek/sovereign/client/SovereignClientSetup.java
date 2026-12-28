package com.modtek.sovereign.client;

import com.modtek.ModTek;
import com.modtek.sovereign.client.renderer.ChestLiquidLayer;
import com.modtek.sovereign.client.renderer.SovereignCapeLayer;
import com.modtek.sovereign.client.renderer.SovereignThrusterLayer;
import com.modtek.sovereign.client.renderer.WeaponArmLayer;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;

/** Registra o modelo de voo e as camadas visuais da armadura Sovereign no jogador. */
@Mod.EventBusSubscriber(modid = ModTek.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class SovereignClientSetup {
    private SovereignClientSetup() {
    }

    private static void useFlightModel(EntityRenderersEvent.AddLayers event, PlayerRenderer renderer, boolean slim) {
        FlightPlayerModel model = new FlightPlayerModel(
                event.getEntityModels().bakeLayer(slim ? ModelLayers.PLAYER_SLIM : ModelLayers.PLAYER), slim);
        ObfuscationReflectionHelper.setPrivateValue(LivingEntityRenderer.class,
                (LivingEntityRenderer<?, ?>) renderer, model, "f_115290_");
    }

    @SubscribeEvent
    public static void onAddLayers(EntityRenderersEvent.AddLayers event) {
        for (String skin : event.getSkins()) {
            if (event.getSkin(skin) instanceof PlayerRenderer pr) {
                useFlightModel(event, pr, "slim".equals(skin));
                pr.addLayer(new SovereignCapeLayer(pr));
                pr.addLayer(new SovereignThrusterLayer(pr));
                pr.addLayer(new com.modtek.sovereign.client.renderer.CyberBodyLayer(pr));
                pr.addLayer(new WeaponArmLayer(pr));
                pr.addLayer(new ChestLiquidLayer(pr));
            }
        }
    }
}
