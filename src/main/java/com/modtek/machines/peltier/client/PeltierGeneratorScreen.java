package com.modtek.machines.peltier.client;

import static com.modtek.machines.peltier.PeltierGeneratorBlockEntity.*;

import java.util.List;

import com.modtek.machines.furnace.client.InductionFurnaceScreen;
import com.modtek.machines.peltier.PeltierGeneratorMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/**
 * Telemetria da Celula Peltier, em 3 zonas como o bloco: ESQUERDA = lado quente (termometro, fonte detectada,
 * fluxo de calor); CENTRO = nucleo termoeletrico (pastilhas que acendem com a geracao, deltaT, barra de equilibrio
 * termico e os 2 seletores); DIREITA = lado frio (termometro -100..200 C, status da fonte fria, saida e buffer de FE).
 * Sem slots nem inventario: a celula nao tem pecas internas.
 */
@OnlyIn(Dist.CLIENT)
public class PeltierGeneratorScreen extends AbstractContainerScreen<PeltierGeneratorMenu> {
    private static final int GRAFITE = 0xFF26181C, CORPO = 0xFF472F34, CORPO_LUZ = 0xFF70504E, SOMBRA = 0xFF332126;
    private static final int LATAO = 0xFFC89B54, LATAO_SOMBRA = 0xFF8A6630, AMBAR = 0xFFFF9F1C, PAPEL = 0xFFF2E6CF;
    private static final int FRACO = 0xFFDCC8BA, VERDE = 0xFF6BCB5A, VERMELHO = 0xFFFF5A3C, GELO = 0xFF7FC8E8;

    private static final int BAR_Y0 = 30, BAR_Y1 = 126;
    private static final int HOT_BAR_X = 8, COLD_BAR_X = 150, BUF_X = 198, BAR_W = 7;
    private static final int SEL_X = 68, SEL_W = 76, SEL_Y = 102, SEL_H = 10, SEL_STEP = 12, SELECTORS = 2;
    private static final int CORE_X = 72, CORE_Y = 30, CORE_W = 70, CORE_H = 32;

    public PeltierGeneratorScreen(PeltierGeneratorMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        imageWidth = 214;
        imageHeight = 136;
        inventoryLabelY = 10_000;
    }

    // ------------------------------------------------------------------ fundo
    @Override
    protected void renderBg(GuiGraphics g, float pt, int mouseX, int mouseY) {
        int x = leftPos, y = topPos;
        com.modtek.core.client.GuiFrames.frame(g, x, y, imageWidth, imageHeight, com.modtek.core.client.GuiFrames.Family.TIJOLO);
        // divisorias das 3 zonas (como o bloco: quente | ponte | frio)
        g.fill(x + 65, y + 16, x + 66, y + 132, SOMBRA);
        g.fill(x + 146, y + 16, x + 147, y + 132, SOMBRA);

        // ---- zona quente
        float th = menu.tHot();
        thermometer(g, HOT_BAR_X, th / 1400f, InductionFurnaceScreen.heatColor(th), -1);
        int flow = Mth.clamp(Math.round((th - 25) / 1400f * 5), 0, 5);          // seta de fluxo de calor
        long tick = minecraft != null && minecraft.level != null ? minecraft.level.getGameTime() : 0;
        for (int i = 0; i < 5; i++) {
            boolean on = i < flow;
            int c = on ? ((tick / 3 + i) % 5 == 0 ? 0xFFFFD08A : AMBAR) : SOMBRA;
            chevron(g, x + 22 + i * 8, y + 96, c);
        }

        // ---- zona central: nucleo termoeletrico
        core(g, x + CORE_X, y + CORE_Y, th);
        // barra de equilibrio termico: verde = dissipando bem; ambar = no limite; vermelho = saturando
        int tc = menu.tCold();
        float range = Math.max(1, th - menu.coldBase());
        float eff = Mth.clamp((th - tc) / range, 0f, 1f);
        int eqCol = eff < .25f ? VERMELHO : tc >= BOIL_TEMP || eff < .6f ? AMBAR : VERDE;
        recess(g, x + 69, y + 89, 76, 7);
        g.fill(x + 70, y + 90, x + 70 + Math.round(74 * eff), y + 95, eqCol);
        for (int i = 0; i < SELECTORS; i++) {
            int sy = y + SEL_Y + i * SEL_STEP;
            g.fill(x + SEL_X, sy, x + SEL_X + SEL_W, sy + SEL_H, LATAO_SOMBRA);
            g.fill(x + SEL_X + 1, sy + 1, x + SEL_X + SEL_W - 1, sy + SEL_H - 1, SOMBRA);
            boolean on = i == 0 ? menu.fan() > 0 : menu.capMode() == CAP_PEAK;
            g.fill(x + SEL_X + 2, sy + 3, x + SEL_X + 6, sy + 7, on ? AMBAR : LATAO);           // botao giratorio
        }

        // ---- zona fria: termometro -100..200 com faixa vermelha acima de 100 C
        int coldCol = tc < 0 ? GELO : tc < BOIL_TEMP ? 0xFF8FD3A0 : tc < 300 ? AMBAR : VERMELHO;
        int redFrom = BAR_Y1 - Math.round((BAR_Y1 - BAR_Y0) * (BOIL_TEMP + 100) / 300f);
        thermometer(g, COLD_BAR_X, (tc + 100) / 300f, coldCol, redFrom);
        // buffer de FE
        recess(g, x + BUF_X - 1, y + BAR_Y0 - 1, BAR_W + 2, BAR_Y1 - BAR_Y0 + 2);
        int cap = BUFFER;
        int h = Math.round((BAR_Y1 - BAR_Y0) * Math.min(1f, menu.energy() / (float) cap));
        if (h > 0) {
            g.fill(x + BUF_X, y + BAR_Y1 - h, x + BUF_X + BAR_W, y + BAR_Y1, AMBAR);
            com.modtek.core.client.GuiFx.flow(g, x + BUF_X, y + BAR_Y1 - h, x + BUF_X + BAR_W, y + BAR_Y1, AMBAR);
            g.fill(x + BUF_X, y + BAR_Y1 - h, x + BUF_X + 2, y + BAR_Y1, 0xFFFFC46B);
        }

    }

    /**
     * Nucleo: placa quente em cima (cor da temperatura), placa fria embaixo, 8 pares de pastilhas N/P no meio que
     * acendem em ambar conforme a geracao.
     */
    private void core(GuiGraphics g, int x, int y, float th) {
        recess(g, x - 1, y - 1, CORE_W + 2, CORE_H + 2);
        int hot = menu.hotSource() == com.modtek.machines.peltier.PeltierSources.Hot.NONE ? CORPO_LUZ : InductionFurnaceScreen.heatColor(th);
        int tc = menu.tCold();
        int cold = tc < 0 ? GELO : tc < BOIL_TEMP ? 0xFF8FD3A0 : AMBAR;
        g.fill(x, y, x + CORE_W, y + 5, hot);
        g.fill(x, y + CORE_H - 5, x + CORE_W, y + CORE_H, cold);
        float glow = Mth.clamp(menu.output() / MAX_OUTPUT, 0f, 1f);
        long tick = minecraft != null && minecraft.level != null ? minecraft.level.getGameTime() : 0;
        for (int i = 0; i < 8; i++) {
            int px = x + 3 + i * 8;
            boolean n = i % 2 == 0;
            int base = n ? 0xFF5A6270 : 0xFF6E5A48;                             // pastilha N (aco) / P (cobre)
            int lit = glow > 0 && (tick / 4 + i) % 8 != 0 ? mix(base, AMBAR, Math.min(1f, 0.25f + glow)) : base;
            g.fill(px, y + 7, px + 5, y + CORE_H - 7, glow > 0.01f ? lit : base);
            g.fill(px, y + 7, px + 1, y + CORE_H - 7, 0x40FFFFFF);
            g.fill(px + (n ? 0 : 2), y + 5, px + (n ? 7 : 5), y + 7, LATAO);    // pontes de cobre alternadas
        }
    }

    private static int mix(int a, int b, float t) {
        int r = Math.round(((a >> 16) & 0xFF) * (1 - t) + ((b >> 16) & 0xFF) * t);
        int gg = Math.round(((a >> 8) & 0xFF) * (1 - t) + ((b >> 8) & 0xFF) * t);
        int bb = Math.round((a & 0xFF) * (1 - t) + (b & 0xFF) * t);
        return 0xFF000000 | (r << 16) | (gg << 8) | bb;
    }

    private void thermometer(GuiGraphics g, int bx, float fill, int color, int redFromY) {
        int x = leftPos + bx, y0 = topPos + BAR_Y0, y1 = topPos + BAR_Y1;
        recess(g, x - 1, y0 - 1, BAR_W + 2, y1 - y0 + 2);
        if (redFromY >= 0) {
            g.fill(x + BAR_W - 1, y0, x + BAR_W, topPos + redFromY, 0xFF8A2A20);              // faixa de risco
        }
        int h = Math.round((y1 - y0) * Mth.clamp(fill, 0f, 1f));
        if (h > 0) {
            g.fill(x, y1 - h, x + BAR_W - 1, y1, color);
            com.modtek.core.client.GuiFx.flow(g, x, y1 - h, x + BAR_W - 1, y1, color);
        }
        g.fill(x - 1, y1 + 1, x + BAR_W + 1, y1 + 4, color);                                       // bulbo
    }

    private static void chevron(GuiGraphics g, int x, int y, int c) {
        for (int k = 0; k < 4; k++) {
            g.fill(x + k, y - 3 + k, x + k + 2, y - 2 + k, c);
            g.fill(x + k, y + 3 - k, x + k + 2, y + 4 - k, c);
        }
    }

    private static void recess(GuiGraphics g, int x, int y, int w, int h) {
        g.fill(x, y, x + w, y + h, CORPO_LUZ);
        g.fill(x, y, x + w - 1, y + h - 1, GRAFITE);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, SOMBRA);
    }

    // ------------------------------------------------------------------ textos
    private void small(GuiGraphics g, Component text, int x, int y, int color, float scale) {
        scale = com.modtek.core.client.GuiFx.crisp(scale);
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(scale, scale, 1f);
        g.drawString(font, text, 0, 0, color, false);
        g.pose().popPose();
    }

    private void smallCentered(GuiGraphics g, Component text, int cx, int y, int color, float scale) {
        scale = com.modtek.core.client.GuiFx.crisp(scale);
        small(g, text, Math.round(cx - font.width(text) * scale / 2), y, color, scale);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        com.modtek.core.client.GuiFx.fit(g, font, title, 8, 6, imageWidth - 16, PAPEL);
        smallCentered(g, Component.translatable("gui.modtek.peltier.zone_hot"), 33, 19, AMBAR, .6f);
        smallCentered(g, Component.translatable("gui.modtek.peltier.zone_core"), 106, 19, LATAO, .6f);
        smallCentered(g, Component.translatable("gui.modtek.peltier.zone_cold"), 180, 19, GELO, .6f);

        // quente
        small(g, Component.literal(menu.tHot() + "°C"), 19, 32, PAPEL, .8f);
        List<net.minecraft.util.FormattedCharSequence> hotName = font.split(
                Component.translatable("gui.modtek.peltier.hot." + menu.hotSource().name().toLowerCase()), 70);
        for (int i = 0; i < hotName.size(); i++) {
            g.pose().pushPose();
            g.pose().translate(19, 44 + i * 6, 0);
            g.pose().scale(com.modtek.core.client.GuiFx.crisp(.6f), com.modtek.core.client.GuiFx.crisp(.6f), 1f);
            g.drawString(font, hotName.get(i), 0, 0, FRACO, false);
            g.pose().popPose();
        }
        smallCentered(g, Component.translatable("gui.modtek.peltier.heat_flow"), 41, 104, FRACO, .55f);

        // ponte: deltaT grande
        int dT = Math.max(0, menu.tHot() - menu.tCold());
        Component big = Component.literal("ΔT " + dT + "°C");
        g.pose().pushPose();
        g.pose().translate(106 - font.width(big) * 0.65f, 71, 0);
        g.pose().scale(1.3f, 1.3f, 1f);
        g.drawString(font, big, 0, 0, PAPEL, false);
        g.pose().popPose();
        smallCentered(g, Component.translatable("gui.modtek.peltier.output", String.format("%.1f", menu.output())), 106, 82, AMBAR, .6f);
        Component[] sel = {
                Component.translatable("gui.modtek.peltier.fans", Component.translatable(menu.fan() > 0 ? "gui.modtek.on" : "gui.modtek.off")),
                Component.translatable("gui.modtek.peltier.cap", Component.translatable(menu.capMode() == CAP_PEAK ? "gui.modtek.peltier.cap_peak" : "gui.modtek.peltier.cap_cont"))};
        for (int i = 0; i < SELECTORS; i++) {
            small(g, sel[i], SEL_X + 8, SEL_Y + 2 + i * SEL_STEP, PAPEL, .6f);
        }

        // frio
        small(g, Component.literal(menu.tCold() + "°C"), 161, 32, PAPEL, .8f);
        List<net.minecraft.util.FormattedCharSequence> coldName = font.split(
                Component.translatable("gui.modtek.peltier.cold." + menu.coldSource().name().toLowerCase()), 52);
        int ly = 44;
        for (net.minecraft.util.FormattedCharSequence line : coldName) {
            g.pose().pushPose();
            g.pose().translate(161, ly, 0);
            g.pose().scale(com.modtek.core.client.GuiFx.crisp(.6f), com.modtek.core.client.GuiFx.crisp(.6f), 1f);
            g.drawString(font, line, 0, 0, FRACO, false);
            g.pose().popPose();
            ly += 6;
        }
        int st = menu.coldStatus();
        int stCol = st == ST_STABLE ? VERDE : st == ST_NO_HEAT ? FRACO : AMBAR;
        List<net.minecraft.util.FormattedCharSequence> status = font.split(
                Component.translatable("gui.modtek.peltier.status." + st, menu.coldSeconds()), 52);
        ly += 3;
        for (net.minecraft.util.FormattedCharSequence line : status) {
            g.pose().pushPose();
            g.pose().translate(161, ly, 0);
            g.pose().scale(com.modtek.core.client.GuiFx.crisp(.6f), com.modtek.core.client.GuiFx.crisp(.6f), 1f);
            g.drawString(font, line, 0, 0, stCol, false);
            g.pose().popPose();
            ly += 6;
        }
        Component out = menu.connected()
                ? Component.translatable("gui.modtek.peltier.out", menu.pushed())
                : Component.translatable("gui.modtek.peltier.no_cable");
        com.modtek.core.client.GuiFx.fit(g, font, Component.translatable("gui.modtek.peltier.out_label"), 161, 106, 35, FRACO);
        com.modtek.core.client.GuiFx.fit(g, font, out, 161, 115, 35, menu.connected() ? AMBAR : VERMELHO);
    }

    // ------------------------------------------------------------------ cliques e dicas
    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        int id = buttonAt((int) mx - leftPos, (int) my - topPos);
        if (id >= 0 && button == 0 && minecraft != null && minecraft.gameMode != null) {
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id);
            return true;
        }
        return super.mouseClicked(mx, my, button);
    }

    private int buttonAt(int mx, int my) {
        for (int i = 0; i < SELECTORS; i++) {
            if (in(mx, my, SEL_X, SEL_Y + i * SEL_STEP, SEL_W, SEL_H)) return i;
        }
        return -1;
    }

    private final com.modtek.core.client.GuiFx.EnergyGraph graph = new com.modtek.core.client.GuiFx.EnergyGraph();

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float pt) {
        graph.sample(menu.energy() / (float) BUFFER);
        renderBackground(g);
        super.render(g, mouseX, mouseY, pt);
        renderTooltip(g, mouseX, mouseY);
        int mx = mouseX - leftPos, my = mouseY - topPos;
        if (in(mx, my, BUF_X - 1, BAR_Y0 - 1, BAR_W + 2, BAR_Y1 - BAR_Y0 + 2)) {
            g.renderTooltip(font, Component.translatable("gui.modtek.energy", menu.energy(), BUFFER), mouseX, mouseY);
            graph.draw(g, font, mouseX, mouseY, width);                       // carga nos ultimos 30 s
        } else if (buttonAt(mx, my) >= 0) {
            g.renderTooltip(font, Component.translatable("gui.modtek.peltier.sel_tip." + buttonAt(mx, my)), mouseX, mouseY);
        } else if (in(mx, my, CORE_X - 1, CORE_Y - 1, CORE_W + 2, CORE_H + 2)) {
            g.renderTooltip(font, Component.translatable("gui.modtek.peltier.core_tip"), mouseX, mouseY);
        } else if (in(mx, my, 69, 89, 76, 7)) {
            g.renderTooltip(font, Component.translatable("gui.modtek.peltier.equilibrium"), mouseX, mouseY);
        }
    }

    private static boolean in(int mx, int my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }
}
