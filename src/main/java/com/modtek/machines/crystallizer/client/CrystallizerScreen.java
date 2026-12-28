package com.modtek.machines.crystallizer.client;

import static com.modtek.machines.crystallizer.CrystallizerControllerBlockEntity.*;

import com.modtek.machines.crystallizer.CrystallizerMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/**
 * Painel de laboratorio da Torre de Cristalizacao (ceramica clara, azul-gelo e ambar). Esquerda: tanque de solucao,
 * slot de reagente (com a carga) e slot dos cristais. Centro: corte da torre (solucao, nevasca, pilha no fundo).
 * Direita: temperatura de precipitacao, acumulo no fundo (alerta ENTUPIDO), energia, FE/t e estado do pulso.
 */
@OnlyIn(Dist.CLIENT)
public class CrystallizerScreen extends AbstractContainerScreen<CrystallizerMenu> {
    private static final int CERAMICA = 0xFFE6EEF0, CERAMICA_LUZ = 0xFFF8FCFC, CERAMICA_SOMBRA = 0xFFB8CCD2, BORDA = 0xFF6E94A2;
    private static final int TINTA = 0xFF2A2632, TINTA_FRACA = 0xFF5C5666, VISOR = 0xFF1C2630, LATAO = 0xFFC89B54;
    private static final int AMBAR = 0xFFFF9F1C, AMBAR_CLARO = 0xFFFFC46B, GELO = 0xFF9FE3F5, GELO_CLARO = 0xFFDDF6FF;
    private static final int VERDE = 0xFF4DB35A, VERMELHO = 0xFFE5483A;
    public static final int SOLUCAO = 0xFFBFE6F5;

    private static final int SOL_X = 10, SOL_W = 16, BY0 = 27, BY1 = 79;
    private static final int TX = 60, TY = 18, TW = 50, TH = 66;
    private static final int TEMP_X = 116, PILE_X = 132, PILE_W = 14, EN_X = 152, BW = 10;
    private static final float T_MIN = -10f, T_MAX = 40f;
    private static final int BTN_Y = 94, BTN_H = 16;
    private static final int[][] BTN = {{60, 86}, {150, 91}};

    public CrystallizerScreen(CrystallizerMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        imageWidth = 248;
        imageHeight = 222;
        inventoryLabelX = CrystallizerMenu.INV_X;
        inventoryLabelY = CrystallizerMenu.INV_Y - 11;
    }

    private long gameTick() {
        return minecraft != null && minecraft.level != null ? minecraft.level.getGameTime() : 0;
    }

    // ------------------------------------------------------------------ fundo
    @Override
    protected void renderBg(GuiGraphics g, float pt, int mouseX, int mouseY) {
        int x = leftPos, y = topPos;
        com.modtek.core.client.GuiFrames.frame(g, x, y, imageWidth, imageHeight, com.modtek.core.client.GuiFrames.Family.GELO);
        g.fill(x + 6, y + 15, x + imageWidth - 6, y + 16, CERAMICA_SOMBRA);
        g.fill(x + 6, y + 88, x + imageWidth - 6, y + 89, CERAMICA_SOMBRA);
        g.fill(x + 6, y + 126, x + imageWidth - 6, y + 127, CERAMICA_SOMBRA);

        bar(g, SOL_X, SOL_W, menu.solution() / (float) TANK_MAX, menu.solutionKind() == 1 ? 0xFF3F76E4 : SOLUCAO);
        slotFrame(g, x + CrystallizerMenu.REAGENT_X - 1, y + CrystallizerMenu.REAGENT_Y - 1);
        slotFrame(g, x + CrystallizerMenu.OUTPUT_X - 1, y + CrystallizerMenu.OUTPUT_Y - 1);
        int cw = Math.round(16 * menu.reagentPercent() / 100f);                     // carga do reagente
        g.fill(x + CrystallizerMenu.REAGENT_X, y + CrystallizerMenu.REAGENT_Y + 17, x + CrystallizerMenu.REAGENT_X + 16,
                y + CrystallizerMenu.REAGENT_Y + 19, 0xFFB4BBC2);
        if (cw > 0) {
            g.fill(x + CrystallizerMenu.REAGENT_X, y + CrystallizerMenu.REAGENT_Y + 17, x + CrystallizerMenu.REAGENT_X + cw,
                    y + CrystallizerMenu.REAGENT_Y + 19, menu.reagentTier() == 2 ? 0xFFB58CFF : GELO);
        }

        towerView(g, x + TX, y + TY);
        tempBar(g);
        pileBar(g);
        bar(g, EN_X, BW, menu.energy() / (float) BUFFER, AMBAR);
        recess(g, x + 168, y + 26, 73, 54);

        int mx = mouseX - leftPos, my = mouseY - topPos;
        for (int i = 0; i < BTN.length; i++) {
            int bx = x + BTN[i][0], by = y + BTN_Y, w = BTN[i][1];
            boolean on = i == 0 ? menu.running() : menu.pulse();
            boolean ready = i == 1 && menu.running() && menu.cooldown() == 0;
            int face = on ? (i == 0 ? VERDE : GELO) : ready ? 0xFFE3F3F8 : 0xFFD5DADF;
            boolean hover = in(mx, my, BTN[i][0], BTN_Y, w, BTN_H);
            g.fill(bx, by, bx + w, by + BTN_H, BORDA);
            g.fill(bx + 1, by + 1, bx + w - 1, by + BTN_H - 1, hover ? mix(face, 0xFFFFFFFF, .25f) : face);
            g.fill(bx + 1, by + 1, bx + w - 1, by + 2, 0x60FFFFFF);
            g.fill(bx + 1, by + BTN_H - 2, bx + w - 1, by + BTN_H - 1, 0x30000000);
            g.fill(bx + 4, by + 6, bx + 8, by + 10, on ? 0xFFFFFFFF : BORDA);
            if (i == 1 && menu.cooldown() > 0) {                                       // recarga do pulso
                int cwid = Math.round((w - 2) * menu.cooldown() / (float) PULSE_COOLDOWN);
                g.fill(bx + 1, by + BTN_H - 3, bx + 1 + cwid, by + BTN_H - 2, 0xFF7FB8D0);
            }
        }
    }

    /** Corte da torre: solucao perolada, flocos caindo enquanto gera, pilha de cristais no fundo. */
    private void towerView(GuiGraphics g, int x, int y) {
        recess(g, x, y, TW, TH);
        int ix = x + 2, iy = y + 2, iw = TW - 4, ih = TH - 4;
        g.fill(ix, iy, ix + iw, iy + 4, 0xFF8D96A0);                                   // nucleo termico
        for (int k = 0; k < 4; k++) g.fill(ix + 6 + k * 10, iy + 4, ix + 9 + k * 10, iy + 6, menu.generating() ? GELO : LATAO);
        float level = Mth.clamp(menu.solution() / (TANK_MAX * 0.5f), 0f, 1f);
        int lh = Math.round((ih - 8) * level), top = iy + ih - lh;
        if (lh > 0) {
            g.fill(ix, top, ix + iw, iy + ih, 0xA0BFE6F5);
            g.fill(ix, top, ix + iw, top + 1, GELO_CLARO);
        }
        int ph = Math.round((ih - 10) * 0.45f * menu.pile() / PILE_MAX);                 // pilha no fundo
        if (ph > 0) {
            int base = iy + ih;
            g.fill(ix, base - ph, ix + iw, base, menu.clogged() ? 0xFFE8F0F8 : 0xFFCDEFFA);
            for (int k = 0; k < 7; k++) {                                              // pontas de cristal
                int cx = ix + 3 + k * 6, sh = Math.min(ph + 4, 4 + (k * 37 % 5));
                g.fill(cx, base - ph - sh + 3, cx + 2, base - ph + 1, 0xFFF4FCFF);
            }
        }
        if (menu.generating() && lh > 6) {                                              // nevasca
            long t = gameTick();
            int count = menu.pulse() ? 26 : 12;
            int floor = iy + ih - ph - 2;
            for (int k = 0; k < count; k++) {
                int seed = k * 7919 + 13;
                int span = Math.max(1, floor - top - 2);
                int fy = top + 2 + (int) ((t * (1 + seed % 2) / 2 + seed) % span);
                int fx = ix + 2 + (seed / 7) % (iw - 4) + (int) Math.round(Math.sin((t + seed) * 0.15) * 1.5);
                g.fill(fx, fy, fx + 1, fy + 1, 0xFFFFFFFF);
                if (k % 3 == 0) {
                    g.fill(fx - 1, fy, fx + 2, fy + 1, 0xC0E6F8FF);
                    g.fill(fx, fy - 1, fx + 1, fy + 2, 0xC0E6F8FF);
                }
            }
        }
    }

    private void tempBar(GuiGraphics g) {
        int x = leftPos + TEMP_X, y0 = topPos + BY0, y1 = topPos + BY1, h0 = y1 - y0;
        recess(g, x - 1, y0 - 1, BW + 2, h0 + 2);
        int zoneY = y1 - Math.round(h0 * (PRECIP_TEMP - T_MIN) / (T_MAX - T_MIN));
        g.fill(x, zoneY, x + BW, y1, 0xFF1E3A48);                                       // zona de precipitacao
        float t = menu.temperature();
        int h = Math.round(h0 * Mth.clamp((t - T_MIN) / (T_MAX - T_MIN), 0f, 1f));
        if (h > 0) {
            g.fill(x + 2, y1 - h, x + BW - 2, y1, t <= PRECIP_TEMP - 10 ? GELO : t <= PRECIP_TEMP ? 0xFF8FC8E0 : AMBAR);
            com.modtek.core.client.GuiFx.flow(g, x + 2, y1 - h, x + BW - 2, y1, t <= PRECIP_TEMP - 10 ? GELO : t <= PRECIP_TEMP ? 0xFF8FC8E0 : AMBAR);
        }
        g.fill(x - 1, zoneY, x + BW + 1, zoneY + 1, GELO_CLARO);
    }

    private void pileBar(GuiGraphics g) {
        int x = leftPos + PILE_X, y0 = topPos + BY0, y1 = topPos + BY1, h0 = y1 - y0;
        recess(g, x - 1, y0 - 1, PILE_W + 2, h0 + 2);
        float f = menu.pile() / (float) PILE_MAX;
        int h = Math.round(h0 * Mth.clamp(f, 0f, 1f));
        boolean blink = gameTick() / 6 % 2 == 0;
        int c = f >= 1f ? (blink ? VERMELHO : 0xFF8A2A20) : f > .75f ? AMBAR : GELO;
        if (h > 0) {
            g.fill(x, y1 - h, x + PILE_W, y1, c);
            com.modtek.core.client.GuiFx.flow(g, x, y1 - h, x + PILE_W, y1, c);
            g.fill(x, y1 - h, x + 2, y1, mix(c, 0xFFFFFFFF, .4f));
        }
        int warn = y1 - Math.round(h0 * 0.75f);
        g.fill(x - 1, warn, x + PILE_W + 1, warn + 1, AMBAR);
    }

    private void bar(GuiGraphics g, int bx, int w, float fill, int color) {
        int x = leftPos + bx, y0 = topPos + BY0, y1 = topPos + BY1;
        recess(g, x - 1, y0 - 1, w + 2, y1 - y0 + 2);
        int h = Math.round((y1 - y0) * Mth.clamp(fill, 0f, 1f));
        if (h > 0) {
            g.fill(x, y1 - h, x + w, y1, color);
            com.modtek.core.client.GuiFx.flow(g, x, y1 - h, x + w, y1, color);
            g.fill(x, y1 - h, x + 2, y1, mix(color, 0xFFFFFFFF, .35f));
        }
    }

    private static void recess(GuiGraphics g, int x, int y, int w, int h) {
        g.fill(x, y, x + w, y + h, CERAMICA_LUZ);
        g.fill(x, y, x + w - 1, y + h - 1, BORDA);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, VISOR);
    }

    private static void slotFrame(GuiGraphics g, int x, int y) {
        g.fill(x, y, x + 18, y + 18, CERAMICA_LUZ);
        g.fill(x, y, x + 17, y + 17, BORDA);
        g.fill(x + 1, y + 1, x + 17, y + 17, 0xFFB4BBC2);
    }

    private static int mix(int a, int b, float t) {
        int r = Math.round(((a >> 16) & 0xFF) * (1 - t) + ((b >> 16) & 0xFF) * t);
        int gg = Math.round(((a >> 8) & 0xFF) * (1 - t) + ((b >> 8) & 0xFF) * t);
        int bb = Math.round((a & 0xFF) * (1 - t) + (b & 0xFF) * t);
        return 0xFF000000 | (r << 16) | (gg << 8) | bb;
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

    private static Component tr(String key, Object... args) {
        return Component.translatable("gui.modtek.crystallizer." + key, args);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        com.modtek.core.client.GuiFx.clip(g, font, title, 8, 6, imageWidth - 96, TINTA);
        Component fluid = tr("fluid." + menu.solutionKind());
        g.drawString(font, fluid, imageWidth - 8 - font.width(fluid), 6, TINTA_FRACA, false);

        smallCentered(g, tr("label.solution"), SOL_X + SOL_W / 2, 19, TINTA, .45f);
        small(g, tr("label.reagent"), CrystallizerMenu.REAGENT_X - 1, 21, TINTA, .5f);
        small(g, tr("label.crystals"), CrystallizerMenu.OUTPUT_X - 1, 54, TINTA, .5f);
        smallCentered(g, Component.literal("°C"), TEMP_X + BW / 2, 19, TINTA, .55f);
        smallCentered(g, tr("label.pile"), PILE_X + PILE_W / 2, 19, TINTA, .5f);
        smallCentered(g, Component.literal("FE"), EN_X + BW / 2, 19, TINTA, .55f);
        smallCentered(g, Component.literal(String.format("%.0f°", menu.temperature())), TEMP_X + BW / 2, 82, TINTA, .5f);
        int pct = Math.round(menu.pile() * 100f / PILE_MAX);
        boolean blink = gameTick() / 6 % 2 == 0;
        if (pct >= 90 && blink) {
            smallCentered(g, tr("clogged"), PILE_X + PILE_W / 2, 82, VERMELHO, .45f);
        } else {
            smallCentered(g, Component.literal(pct + "%"), PILE_X + PILE_W / 2, 82, pct > 75 ? 0xFFD07A10 : TINTA, .5f);
        }

        // visor de geracao
        smallCentered(g, tr("label.gen"), 204, 19, TINTA, .5f);
        Component fe = Component.literal(String.valueOf(menu.output()));
        g.pose().pushPose();
        g.pose().translate(204 - font.width(fe) * 1.3f / 2f, 30, 0);
        g.pose().scale(1.3f, 1.3f, 1f);
        g.drawString(font, fe, 0, 0, menu.generating() ? AMBAR : 0xFF8FA3AE, false);
        g.pose().popPose();
        smallCentered(g, Component.literal("FE/t"), 204, 43, 0xFF8FA3AE, .55f);
        Component pulse = menu.pulse() ? tr("pulse.active", (menu.pulseTicks() + 19) / 20)
                : menu.cooldown() > 0 ? tr("pulse.cooldown", (menu.cooldown() + 19) / 20) : tr("pulse.ready");
        smallCentered(g, pulse, 204, 53, menu.pulse() ? GELO_CLARO : menu.cooldown() > 0 ? 0xFF8FA3AE : GELO, .55f);
        Component reagent = tr("tier." + menu.reagentTier(), tierOutput(menu.reagentTier()));
        smallCentered(g, reagent, 204, 62, 0xFF8FA3AE, .5f);
        Component out = menu.connected() ? Component.literal("→ " + menu.pushed()) : tr("no_cable");
        smallCentered(g, out, 204, 71, menu.connected() ? AMBAR_CLARO : VERMELHO, .5f);

        Component[] btn = {tr(menu.running() ? "btn.off" : "btn.on"), tr("btn.pulse")};
        com.modtek.core.client.GuiFx.buttons(g, font, btn, BTN, BTN_Y + 4, 11, TINTA);

        Component status;
        int col;
        if (!menu.formed()) { status = tr("status.unformed"); col = VERMELHO; }
        else if (menu.clogged()) { status = tr("status.clogged"); col = VERMELHO; }
        else if (menu.noSolution()) { status = tr("status.no_solution"); col = TINTA_FRACA; }
        else if (menu.noReagent()) { status = tr("status.no_reagent"); col = TINTA_FRACA; }
        else if (!menu.running()) { status = tr("status.stopped"); col = TINTA_FRACA; }
        else if (menu.temperature() > PRECIP_TEMP - 0.5f) { status = tr("status.cooling"); col = 0xFF1C8FA6; }
        else if (menu.pile() > PILE_MAX * 3 / 4) { status = tr("status.pile_high"); col = 0xFFD07A10; }
        else if (menu.pulse()) { status = tr("status.pulse"); col = 0xFF1C8FA6; }
        else { status = tr("status.running"); col = 0xFF1C8FA6; }
        small(g, status, 9, 115, col, .75f);

        g.drawString(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, TINTA, false);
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
        for (int i = 0; i < BTN.length; i++) {
            if (in(mx, my, BTN[i][0], BTN_Y, BTN[i][1], BTN_H)) return i;
        }
        return -1;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float pt) {
        renderBackground(g);
        super.render(g, mouseX, mouseY, pt);
        renderTooltip(g, mouseX, mouseY);
        int mx = mouseX - leftPos, my = mouseY - topPos;
        Component tip = null;
        if (in(mx, my, SOL_X - 1, BY0 - 1, SOL_W + 2, BY1 - BY0 + 2)) {
            tip = tr("tip.solution", menu.solution(), TANK_MAX);
        } else if (in(mx, my, TX, TY, TW, TH)) {
            tip = tr("tip.tower");
        } else if (in(mx, my, TEMP_X - 1, BY0 - 1, BW + 2, BY1 - BY0 + 2)) {
            tip = tr("tip.temp", String.format("%.1f", menu.temperature()), Math.round(PRECIP_TEMP));
        } else if (in(mx, my, PILE_X - 1, BY0 - 1, PILE_W + 2, BY1 - BY0 + 2)) {
            tip = tr("tip.pile", menu.pile(), PILE_MAX);
        } else if (in(mx, my, EN_X - 1, BY0 - 1, BW + 2, BY1 - BY0 + 2)) {
            tip = Component.translatable("gui.modtek.energy", menu.energy(), BUFFER);
        } else if (buttonAt(mx, my) >= 0) {
            tip = tr("tip.btn." + buttonAt(mx, my));
        } else if (hoveredSlot != null && !hoveredSlot.hasItem() && hoveredSlot.index < SLOTS) {
            tip = tr(hoveredSlot.index == SLOT_REAGENT ? "tip.slot_reagent" : "tip.slot_output");
        }
        if (tip != null) {
            g.renderTooltip(font, font.split(tip, 200), mouseX, mouseY);
        }
    }

    private static boolean in(int mx, int my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }
}
