package com.modtek.core.guide.client;

import com.modtek.ModTek;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Botao "?" no canto de toda tela de maquina do mod: abre o manual na pagina dela; fechar o manual volta para a maquina. */
@Mod.EventBusSubscriber(modid = ModTek.MOD_ID, value = Dist.CLIENT)
public final class HelpButton {
    private HelpButton() {}

    @SubscribeEvent
    public static void onInit(ScreenEvent.Init.Post e) {
        if (!(e.getScreen() instanceof AbstractContainerScreen<?> s) || !s.getClass().getName().startsWith("com.modtek.")) return;
        int page = GuidePages.of(topic(s));
        if (page > 1) e.addListener(new Button(s.getGuiLeft() + s.getXSize() - 6, s.getGuiTop() - 7, page));
    }

    /** O bloco dono da tela: vem do titulo (block.modtek.X, gui.modtek.X.title) ou, sem isso, do nome da tela. */
    private static String topic(AbstractContainerScreen<?> s) {
        if (s.getTitle().getContents() instanceof TranslatableContents t) {
            String[] p = t.getKey().split("\\.");
            if (p.length >= 3 && p[1].equals(ModTek.MOD_ID)) return p[2];
        }
        return s.getClass().getSimpleName();
    }

    private static final class Button extends AbstractButton {
        private final int page;

        Button(int x, int y, int page) {
            super(x, y, 13, 12, Component.literal("?"));
            this.page = page;
            setTooltip(Tooltip.create(Component.translatable("gui.modtek.help")));
        }

        @Override
        public void onPress() {
            GuideBookClient.openPage(page);
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mx, int my, float pt) {
            g.fill(getX(), getY(), getX() + width, getY() + height, isHoveredOrFocused() ? 0xFFFF9F1C : 0xFFC89B54);
            g.fill(getX() + 1, getY() + 1, getX() + width - 1, getY() + height - 1, 0xFF2B2E33);
            g.drawString(Minecraft.getInstance().font, "?", getX() + 4, getY() + 2, isHoveredOrFocused() ? 0xFFFFFFFF : 0xFFF2E6CF, false);
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput out) {
            defaultButtonNarrationText(out);
        }
    }
}
