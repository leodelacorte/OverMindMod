package com.modtek.powers.client;

import com.modtek.ModTek;
import com.modtek.surgery.ImplantData;
import com.modtek.surgery.PlayerImplants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** HUD do Sinal (Fase 5): barra violeta/dourada acima da hotbar, so com chip de pilar instalado. */
@Mod.EventBusSubscriber(modid = ModTek.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class SignalHud {
    private static final int VIOLETA = 0xFFA064F0, OURO = 0xFFDEB24A, FUNDO = 0xC0141018;

    private SignalHud() {}

    @SubscribeEvent
    public static void render(RenderGuiOverlayEvent.Post e) {
        if (e.getOverlay() != VanillaGuiOverlay.HOTBAR.type()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui) return;
        ImplantData d = PlayerImplants.data(mc.player);
        if (!d.anyPillar()) return;
        GuiGraphics g = e.getGuiGraphics();
        int w = 81, x = e.getWindow().getGuiScaledWidth() / 2 - 91, y = e.getWindow().getGuiScaledHeight() - 32 - (mc.player.isCreative() ? 0 : 18);
        g.fill(x, y, x + w + 2, y + 5, FUNDO);
        int fill = Math.round(w * d.signal() / (float) ImplantData.MAX_SIGNAL);
        g.fill(x + 1, y + 1, x + 1 + fill, y + 4, VIOLETA);
        g.fill(x + 1, y + 1, x + 1 + fill, y + 2, OURO);
        g.pose().pushPose();
        g.pose().translate(x + w + 5, y - 1, 0);
        g.pose().scale(.6f, .6f, 1);
        g.drawString(mc.font, Component.translatable("hud.modtek.signal", d.signal()), 0, 0, OURO, true);
        g.pose().popPose();
    }
}
