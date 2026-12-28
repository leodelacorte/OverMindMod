package com.modtek.datacenter.client;

import static com.modtek.datacenter.client.Era3Gui.*;

import com.modtek.ai.MarketData;
import com.modtek.core.ModNetwork;
import com.modtek.core.client.GuiFx;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.List;

/** Paginas tek://mercado.tek e tek://correio.tek do navegador. Coordenadas relativas a area do site. */
@OnlyIn(Dist.CLIENT)
public final class MarketPages {
    public static ModNetwork.MarketPacket data = new ModNetwork.MarketPacket(List.of(), List.of(), List.of(), 0);
    static final int ROWS = 4, ROW_Y = 18, ROW_H = 22, LILAS = 0xFFB388FF;
    static int scroll;

    private MarketPages() {}

    static void clear() {
        data = new ModNetwork.MarketPacket(List.of(), List.of(), List.of(), 0);
        scroll = 0;
    }

    private static void head(GuiGraphics g, Font f, int x, int y, int w, int h, String key, int color) {
        g.fill(x, y, x + w, y + h, 0xFF0D1119);
        g.fill(x, y, x + w, y + 14, 0xFF1A1F2E);
        g.fill(x, y + 13, x + w, y + 14, color);
        text(g, f, Component.translatable(key), x + 6, y + 4, color, .55f);
        if (data.waiting() > 0) {
            Component c = Component.translatable("market.modtek.waiting", data.waiting());
            text(g, f, c, x + w - 6 - Math.round(f.width(c) * .45f), y + 5, AMBAR, .45f);
        }
    }

    private static void stack(GuiGraphics g, Font f, ItemStack s, int x, int y) {
        g.fill(x - 1, y - 1, x + 17, y + 17, 0xFF0A0E15);
        g.renderItem(s, x, y);
        g.renderItemDecorations(f, s, x, y);
    }

    static void market(GuiGraphics g, Font f, int x, int y, int w, int h, int mx, int my) {
        head(g, f, x, y, w, h, "market.modtek.title", LILAS);
        List<MarketData.Offer> list = data.offers();
        LocalPlayer p = Minecraft.getInstance().player;
        scroll = Math.max(0, Math.min(scroll, list.size() - ROWS));
        if (list.isEmpty()) centered(g, f, Component.translatable("market.modtek.empty"), x + w / 2, y + 54, FRACO, .55f);
        for (int i = 0; i < ROWS && i + scroll < list.size(); i++) {
            MarketData.Offer o = list.get(i + scroll);
            int ry = ROW_Y + i * ROW_H;
            boolean own = p != null && o.seller().equals(p.getUUID());
            g.fill(x + 4, y + ry, x + w - 4, y + ry + 20, 0xFF161C29);
            g.fill(x + 4, y + ry, x + 6, y + ry + 20, own ? AMBAR : LILAS);
            stack(g, f, o.item(), x + 10, y + ry + 2);
            GuiFx.clip(g, f, o.item().getHoverName(), x + 32, y + ry + 2, 94, TEXTO);
            GuiFx.clip(g, f, Component.translatable("market.modtek.by", o.name()), x + 32, y + ry + 12, 70, FRACO);
            text(g, f, Component.translatable("market.modtek.for"), x + 130, y + ry + 8, FRACO, .45f);
            stack(g, f, o.price(), x + 150, y + ry + 2);
            button(g, x + w - 60, y + ry + 4, 50, 12, false, in(mx, my, w - 60, ry + 4, 50, 12), own ? AMBAR : VERDE);
            centered(g, f, Component.translatable(own ? "market.modtek.cancel" : "market.modtek.buy"), x + w - 35, y + ry + 8, TEXTO, .45f);
        }
        int by = h - 24;                                                                // anunciar: o que esta nas maos agora
        g.fill(x, y + by, x + w, y + h, 0xFF1A1F2E);
        if (p == null) return;
        ItemStack item = p.getMainHandItem(), price = p.getOffhandItem();
        if (item.isEmpty() || price.isEmpty()) {
            GuiFx.clip(g, f, Component.translatable("market.modtek.how"), x + 6, y + by + 8, w - 12, FRACO);
            return;
        }
        text(g, f, Component.translatable("market.modtek.you_give"), x + 6, y + by + 10, FRACO, .45f);
        stack(g, f, item, x + 50, y + by + 4);
        text(g, f, Component.translatable("market.modtek.for"), x + 72, y + by + 10, FRACO, .45f);
        stack(g, f, price, x + 92, y + by + 4);
        button(g, x + w - 70, y + by + 6, 62, 13, false, in(mx, my, w - 70, by + 6, 62, 13), LILAS);
        centered(g, f, Component.translatable("market.modtek.sell"), x + w - 39, y + by + 10, TEXTO, .5f);
    }

    /** Dica do item sob o mouse, por cima de tudo. */
    static void tip(GuiGraphics g, Font f, int mx, int my, int screenX, int screenY) {
        int i = (my - ROW_Y) / ROW_H + scroll;
        if (my < ROW_Y || my >= ROW_Y + ROWS * ROW_H || i >= data.offers().size()) return;
        MarketData.Offer o = data.offers().get(i);
        if (in(mx, my, 10, ROW_Y, 16, ROWS * ROW_H)) g.renderTooltip(f, o.item(), screenX, screenY);
        else if (in(mx, my, 150, ROW_Y, 16, ROWS * ROW_H)) g.renderTooltip(f, o.price(), screenX, screenY);
    }

    /** Devolve {acao, argumento} do clique, ou null. */
    static long[] click(int mx, int my, int w, int h) {
        for (int i = 0; i < ROWS && i + scroll < data.offers().size(); i++)
            if (in(mx, my, w - 60, ROW_Y + i * ROW_H + 4, 50, 12)) return new long[]{9, data.offers().get(i + scroll).id()};
        return in(mx, my, w - 70, h - 18, 62, 13) ? new long[]{8, 0} : null;
    }

    static void mail(GuiGraphics g, Font f, int x, int y, int w, int h) {
        head(g, f, x, y, w, h, "market.modtek.mail_title", CIANO);
        List<String> list = data.mail();
        if (list.isEmpty()) centered(g, f, Component.translatable("market.modtek.mail_empty"), x + w / 2, y + 48, FRACO, .55f);
        for (int i = 0; i < Math.min(7, list.size()); i++) {
            String m = list.get(list.size() - 1 - i);
            int ry = y + 18 + i * 12, cut = Math.max(0, m.indexOf(':'));
            g.fill(x + 4, ry, x + w - 4, ry + 11, i % 2 == 0 ? 0xFF161C29 : 0xFF121722);
            GuiFx.clip(g, f, Component.literal(m.substring(0, cut)), x + 7, ry + 2, 50, CIANO_CLARO);
            GuiFx.clip(g, f, Component.literal(m.substring(Math.min(m.length(), cut + 2))), x + 60, ry + 2, w - 68, TEXTO);
        }
        GuiFx.clip(g, f, Component.translatable("market.modtek.known", String.join(", ", data.names())), x + 6, y + h - 30, w - 12, FRACO);
    }
}
