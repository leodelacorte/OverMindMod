package com.modtek.datacenter.client;

import static com.modtek.datacenter.client.Era3Gui.*;

import java.util.ArrayList;
import java.util.List;

import com.modtek.ai.AiVersion;
import com.modtek.ai.TekPortalRegistry;
import com.modtek.datacenter.HardwarePart;
import com.modtek.datacenter.os.OsState;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/**
 * Renderizador visual dos portais built-in da internet tek:// dentro do PcMonitorScreen.
 */
@OnlyIn(Dist.CLIENT)
public final class TekPortalRenderer {
    private TekPortalRenderer() {}

    public static void renderWiki(GuiGraphics g, Font font, int vx, int vy, int vw, int vh, int topicIdx, int mx, int my, int relVx, int relVy) {
        g.fill(vx, vy, vx + vw, vy + vh, 0xFF0A1620);
        g.fill(vx, vy, vx + vw, vy + 14, 0xFF102432);
        g.fill(vx, vy + 13, vx + vw, vy + 14, CIANO);
        text(g, font, Component.translatable("text.modtek.tek_portal_renderer.1"), vx + 6, vy + 4, CIANO_CLARO, .55f);

        // Left topic rail
        int railW = 62;
        g.fill(vx, vy + 14, vx + railW, vy + vh, 0xFF0D1B26);
        g.fill(vx + railW, vy + 14, vx + railW + 1, vy + vh, 0xFF1E3A4C);
        for (int i = 0; i < TekPortalRegistry.WIKI.size(); i++) {
            var topic = TekPortalRegistry.WIKI.get(i);
            int ty = vy + 18 + i * 18;
            boolean sel = i == topicIdx;
            boolean hov = in(mx, my, relVx + 3, relVy + 18 + i * 18, railW - 6, 15);
            g.fill(vx + 3, ty, vx + railW - 3, ty + 15, sel ? 0xFF183C52 : (hov ? 0xFF122C3C : 0xFF0F222E));
            if (sel) g.fill(vx + 3, ty, vx + 5, ty + 15, CIANO_CLARO);
            text(g, font, Component.literal(topic.label()), vx + 8, ty + 4, sel ? CIANO_CLARO : TEXTO, .45f);
        }

        // Right article body
        var cur = TekPortalRegistry.WIKI.get(Math.max(0, Math.min(topicIdx, TekPortalRegistry.WIKI.size() - 1)));
        int bx = vx + railW + 8, by = vy + 20, bw = vw - railW - 16;
        g.fill(bx, by, bx + bw, by + 15, 0xFF122836);
        g.fill(bx, by, bx + 3, by + 15, CIANO);
        text(g, font, Component.literal(cur.title()), bx + 7, by + 4, CIANO_CLARO, .56f);
        int ly = by + 22;
        for (String line : cur.lines()) {
            text(g, font, Component.literal(line), bx + 2, ly, TEXTO, .44f);
            ly += 11;
        }
        text(g, font, Component.literal("tek://wiki.tek/" + cur.id()), bx + 2, vy + vh - 10, FRACO, .40f);
    }

    public static void renderNews(GuiGraphics g, Font font, int vx, int vy, int vw, int vh, OsState s) {
        g.fill(vx, vy, vx + vw, vy + vh, 0xFF14110D);
        g.fill(vx, vy, vx + vw, vy + 14, 0xFF281E12);
        g.fill(vx, vy + 13, vx + vw, vy + 14, AMBAR);
        text(g, font, Component.translatable("text.modtek.tek_portal_renderer.2"), vx + 6, vy + 4, AMBAR, .53f);

        List<String[]> items = new ArrayList<>();
        // Live world headlines derived strictly from OsState
        int netFe = s.totalOutput() - s.draw();
        if (s.hotRacks() > 0 || s.temp() >= 80f) {
            items.add(new String[]{com.modtek.core.Lang.of("text.modtek.site.n_alert"), com.modtek.core.Lang.of("text.modtek.site.n1", Math.round(s.temp())), "0xFFFF5A4A"});
        } else {
            items.add(new String[]{com.modtek.core.Lang.of("text.modtek.site.n_heat"), com.modtek.core.Lang.of("text.modtek.site.n2", Math.round(s.temp()), s.runningRacks(), s.racks()), "0xFF4CE09B"});
        }
        int threats = s.cameras().stream().mapToInt(c -> c.hostiles() + c.intruders()).sum();
        if (threats > 0) {
            items.add(new String[]{com.modtek.core.Lang.of("text.modtek.site.n_sec"), com.modtek.core.Lang.of("text.modtek.site.n3", threats), "0xFFFF5A4A"});
        } else if (!s.cameras().isEmpty()) {
            items.add(new String[]{com.modtek.core.Lang.of("text.modtek.site.n_sec"), com.modtek.core.Lang.of("text.modtek.site.n4", s.cameras().size()), "0xFF35D6F0"});
        }
        items.add(new String[]{com.modtek.core.Lang.of("text.modtek.site.n_energy"), com.modtek.core.Lang.of("text.modtek.site.n5", (netFe >= 0 ? "+" : "") + netFe, s.totalOutput()), netFe >= 0 ? "0xFF4CE09B" : "0xFFFF5A4A"});
        if (s.trainingTarget() > 0) {
            items.add(new String[]{com.modtek.core.Lang.of("text.modtek.site.n_train"), com.modtek.core.Lang.of("text.modtek.site.n6", s.trainingTarget(), s.trainingPct(), s.trainingEtaSec()), "0xFFB388FF"});
        } else {
            items.add(new String[]{com.modtek.core.Lang.of("text.modtek.site.ai"), com.modtek.core.Lang.of("text.modtek.site.n7", s.network(), s.version(), s.siteVisits()), "0xFF35D6F0"});
        }
        if (!s.eventLogs().isEmpty()) {
            String last = s.eventLogs().get(s.eventLogs().size() - 1);
            items.add(new String[]{"LOG", last.length() > 46 ? last.substring(0, 45) + "…" : last, "0xFFFFB347"});
        }

        int y = vy + 20;
        for (int i = 0; i < Math.min(5, items.size()); i++) {
            String[] it = items.get(i);
            int col = (int) Long.parseLong(it[2].substring(2), 16);
            g.fill(vx + 6, y, vx + vw - 6, y + 19, 0xFF1E1914);
            g.fill(vx + 6, y, vx + 9, y + 19, col);
            text(g, font, Component.literal("[" + it[0] + "]"), vx + 13, y + 3, col, .42f);
            text(g, font, Component.literal(it[1]), vx + 13, y + 10, TEXTO, .43f);
            y += 22;
        }
    }

    public static void renderForum(GuiGraphics g, Font font, int vx, int vy, int vw, int vh, int threadIdx, int mx, int my, int relVx, int relVy) {
        g.fill(vx, vy, vx + vw, vy + vh, 0xFF0A1614);
        g.fill(vx, vy, vx + vw, vy + 14, 0xFF102822);
        g.fill(vx, vy + 13, vx + vw, vy + 14, VERDE);
        text(g, font, Component.translatable("text.modtek.tek_portal_renderer.3"), vx + 6, vy + 4, VERDE, .52f);

        if (threadIdx >= 0 && threadIdx < TekPortalRegistry.FORUM.size()) {
            var th = TekPortalRegistry.FORUM.get(threadIdx);
            int bx = vx + 6, by = vy + 19;
            button(g, bx, by, 44, 11, false, in(mx, my, relVx + 6, relVy + 19, 44, 11), VERDE);
            centered(g, font, Component.translatable("text.modtek.tek_portal_renderer.4"), bx + 22, by + 3, TEXTO, .42f);
            text(g, font, Component.literal(com.modtek.core.Lang.of("text.modtek.site.by", th.tag(), th.author())), bx + 52, by + 3, AMBAR, .44f);
            g.fill(bx, by + 15, vx + vw - 6, by + 30, 0xFF132C26);
            text(g, font, Component.literal(th.title()), bx + 6, by + 19, VERDE, .50f);
            int ly = by + 36;
            for (String l : th.body()) {
                text(g, font, Component.literal(l), bx + 4, ly, TEXTO, .45f);
                ly += 11;
            }
            return;
        }

        int y = vy + 19;
        for (int i = 0; i < TekPortalRegistry.FORUM.size(); i++) {
            var th = TekPortalRegistry.FORUM.get(i);
            boolean hov = in(mx, my, relVx + 6, relVy + 19 + i * 21, vw - 12, 18);
            g.fill(vx + 6, y, vx + vw - 6, y + 18, hov ? 0xFF16362E : 0xFF0F241E);
            g.fill(vx + 6, y, vx + 9, y + 18, VERDE);
            text(g, font, Component.literal(th.title()), vx + 13, y + 3, TEXTO, .48f);
            text(g, font, Component.literal(com.modtek.core.Lang.of("text.modtek.site.by", th.tag(), th.author())), vx + 13, y + 10, FRACO, .40f);
            text(g, font, Component.translatable("text.modtek.tek_portal_renderer.5"), vx + vw - 40, y + 6, VERDE, .42f);
            y += 21;
        }
    }

    public static void renderCalc(GuiGraphics g, Font font, int vx, int vy, int vw, int vh, OsState s, int targetVer, int mx, int my, int relVx, int relVy) {
        g.fill(vx, vy, vx + vw, vy + vh, 0xFF120E1E);
        g.fill(vx, vy, vx + vw, vy + 14, 0xFF201836);
        g.fill(vx, vy + 13, vx + vw, vy + 14, 0xFFB388FF);
        text(g, font, Component.translatable("text.modtek.tek_portal_renderer.6"), vx + 6, vy + 4, 0xFFD8BEFF, .52f);

        int sel = Math.max(1, Math.min(4, targetVer));
        for (int v = 1; v <= 4; v++) {
            int bx = vx + 6 + (v - 1) * 42;
            button(g, bx, vy + 19, 38, 12, sel == v, in(mx, my, relVx + 6 + (v - 1) * 42, relVy + 19, 38, 12), 0xFFB388FF);
            centered(g, font, Component.literal(com.modtek.core.Lang.of("text.modtek.site.ai_v", v)), bx + 19, vy + 22, TEXTO, .44f);
        }

        AiVersion t = AiVersion.byId(sel);
        String[] labels = {"Racks", "RAM", "VRAM", com.modtek.core.Lang.of("text.modtek.site.disk")};
        long[] have = {s.runningRacks(), s.ram(), s.vram(), s.storage()};
        long[] need = {t.racks, t.ram, t.vram, t.storage};
        int y = vy + 37;
        for (int i = 0; i < 4; i++) {
            float pct = need[i] <= 0 ? 1f : Math.min(1f, have[i] / (float) need[i]);
            long miss = Math.max(0, need[i] - have[i]);
            String val = i == 0
                    ? have[i] + " / " + need[i] + (miss > 0 ? " " + com.modtek.core.Lang.of("text.modtek.site.miss", miss) : " ✓")
                    : HardwarePart.gb(have[i]) + " / " + HardwarePart.gb(need[i]) + (miss > 0 ? " " + com.modtek.core.Lang.of("text.modtek.site.miss", HardwarePart.gb(miss)) : " ✓");
            text(g, font, Component.literal(labels[i] + ": " + val), vx + 8, y, miss == 0 ? VERDE : TEXTO, .45f);
            hbar(g, vx + 8, y + 8, vw - 16, 5, pct, miss == 0 ? VERDE : 0xFFB388FF);
            y += 18;
        }
        int estDraw = Math.max(s.draw(), t.racks * 500);
        text(g, font, Component.translatable("text.modtek.tek_portal_renderer.7", estDraw, s.totalOutput()),
                vx + 8, vy + vh - 16, s.totalOutput() >= estDraw ? VERDE : AMBAR, .42f);
    }

    public static void renderArchive(GuiGraphics g, Font font, int vx, int vy, int vw, int vh) {
        g.fill(vx, vy, vx + vw, vy + vh, 0xFF14080A);
        for (int sy = vy; sy < vy + vh; sy += 3) g.fill(vx, sy, vx + vw, sy + 1, 0x18FF5A4A);
        g.fill(vx, vy, vx + vw, vy + 14, 0xFF280E12);
        g.fill(vx, vy + 13, vx + vw, vy + 14, VERMELHO);
        text(g, font, Component.translatable("text.modtek.tek_portal_renderer.8"), vx + 6, vy + 4, VERMELHO, .50f);
        int y = vy + 22;
        for (String line : TekPortalRegistry.archive()) {
            text(g, font, Component.literal(line), vx + 8, y, 0xFFFFB8B0, .43f);
            y += 16;
        }
        text(g, font, Component.translatable("text.modtek.tek_portal_renderer.9"), vx + 8, vy + vh - 12, AMBAR, .42f);
    }
}
