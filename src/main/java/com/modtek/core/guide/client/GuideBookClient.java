package com.modtek.core.guide.client;

import com.modtek.core.guide.GeneratorManualItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/** Abre o manual do mod (paginas traduziveis, com ilustracoes @img) na GuideBookScreen. */
@OnlyIn(Dist.CLIENT)
public final class GuideBookClient {
    private GuideBookClient() {}

    /** Na pagina que explica este bloco ou item (sem pagina propria: no indice). */
    public static void openAbout(String id) {
        openPage(GuidePages.of(id));
    }

    /** Por cima da tela atual: fechar o manual volta para ela, sem fechar a maquina no servidor. */
    static void openPage(int page) {
        Screen back = Minecraft.getInstance().screen;
        GuideBookScreen s = new GuideBookScreen(GeneratorManualItem.PAGE_KEY, GeneratorManualItem.PAGES);
        s.show(page, back);
        Minecraft.getInstance().setScreen(s);
    }

    public static void open(String pageKey, int pages) {
        Minecraft.getInstance().setScreen(new GuideBookScreen(pageKey, pages));
    }
}
