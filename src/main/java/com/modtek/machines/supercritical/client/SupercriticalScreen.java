package com.modtek.machines.supercritical.client;

import static com.modtek.machines.supercritical.SupercriticalControllerBlockEntity.*;

import com.modtek.machines.supercritical.SupercriticalGas;
import com.modtek.machines.supercritical.SupercriticalMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/**
 * Painel da Camara Supercritica em ceramica clara com mostradores escuros. Linha de cima: diagrama de fases
 * (P x T, zona supercritica e o ponto atual), medidores de Pressao / Temperatura / Rotor, barras de Gas,
 * Resfriamento e Energia, e a leitura de FE/t. Linha do meio: slots (capsula de gas, catalisador) e os 3 botoes.
 */
@OnlyIn(Dist.CLIENT)
public class SupercriticalScreen extends AbstractContainerScreen<SupercriticalMenu> {
    private static final int CERAMICA = 0xFFF0E2D2, CERAMICA_LUZ = 0xFFFCF4E8, CERAMICA_SOMBRA = 0xFFD0B8A4, BORDA = 0xFF9A7262;
    private static final int TINTA = 0xFF2A2632, TINTA_FRACA = 0xFF5C5666, VISOR = 0xFF1C2630, VISOR_GRADE = 0xFF2A3742;
    private static final int LATAO = 0xFFC89B54, AMBAR = 0xFFFF9F1C, AMBAR_CLARO = 0xFFFFC46B, CIANO = 0xFF2BB7D1;
    private static final int CIANO_CLARO = 0xFF8FE6F2, VERDE = 0xFF4DB35A, VERMELHO = 0xFFE5483A;

    // diagrama de fases
    private static final int DX = 8, DY = 18, DW = 86, DH = 66;
    private static final float T_MIN = -20f, T_MAX = 120f, P_MAX = 22f;
    // medidores e barras (y comum)
    private static final int BY0 = 27, BY1 = 79;
    private static final int P_X = 101, T_X = 117, R_X = 133, GW = 10;
    private static final int GAS_X = 153, COOL_X = 169, EN_X = 185, BW = 12;
    // botoes
    private static final int BTN_X = 52, BTN_Y = 94, BTN_W = 60, BTN_H = 16, BTN_STEP = 63, BUTTONS = 3;

    public SupercriticalScreen(SupercriticalMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        imageWidth = 248;
        imageHeight = 222;
        inventoryLabelX = SupercriticalMenu.INV_X;
        inventoryLabelY = SupercriticalMenu.INV_Y - 11;
    }

    private long gameTick() {
        return minecraft != null && minecraft.level != null ? minecraft.level.getGameTime() : 0;
    }

    // ------------------------------------------------------------------ fundo
    @Override
    protected void renderBg(GuiGraphics g, float pt, int mouseX, int mouseY) {
        int x = leftPos, y = topPos;
        com.modtek.core.client.GuiFrames.frame(g, x, y, imageWidth, imageHeight, com.modtek.core.client.GuiFrames.Family.FORNALHA);
        g.fill(x + 6, y + 15, x + imageWidth - 6, y + 16, CERAMICA_SOMBRA);
        g.fill(x + 6, y + 88, x + imageWidth - 6, y + 89, CERAMICA_SOMBRA);
        g.fill(x + 6, y + 126, x + imageWidth - 6, y + 127, CERAMICA_SOMBRA);

        phaseDiagram(g, x + DX, y + DY);

        // medidores
        SupercriticalGas gas = shownGas();
        float p = menu.pressure(), t = menu.temperature();
        gauge(g, P_X, p / 25f, menu.warning() ? VERMELHO : menu.supercritical() ? AMBAR : CIANO,
                gas.pc / 25f, menu.gas() == SupercriticalGas.NONE ? -1 : gas.safePressure / 25f);
        gauge(g, T_X, (t + 20f) / 220f, t > 150 ? VERMELHO : t >= gas.tc ? AMBAR : CIANO, (gas.tc + 20f) / 220f, -1);
        gauge(g, R_X, menu.rotor(), menu.supercritical() ? AMBAR : LATAO, -1, -1);

        // barras de gas, resfriamento e energia
        int gasCol = menu.gas() == SupercriticalGas.NOBLE ? 0xFFB58CFF : 0xFFB9DDE3;
        bar(g, GAS_X, menu.gasMb() / (float) GAS_MAX, gasCol);
        bar(g, COOL_X, menu.coolant() / (float) COOL_MAX, menu.coolantKind() == 2 ? CIANO_CLARO : 0xFF3F76E4);
        bar(g, EN_X, menu.energy() / (float) BUFFER, AMBAR);

        // visor de geracao
        recess(g, x + 203, y + 26, 38, 54);

        // slots
        slotFrame(g, x + SupercriticalMenu.GAS_X - 1, y + SupercriticalMenu.SLOT_Y - 1);
        slotFrame(g, x + SupercriticalMenu.CAT_X - 1, y + SupercriticalMenu.SLOT_Y - 1);
        if (menu.catalystLevel() > 0) {                                                  // carga do catalisador
            int w = Math.round(16 * menu.catalystPercent() / 100f);
            g.fill(x + SupercriticalMenu.CAT_X, y + SupercriticalMenu.SLOT_Y + 17, x + SupercriticalMenu.CAT_X + w,
                    y + SupercriticalMenu.SLOT_Y + 19, menu.catalystLevel() == 2 ? 0xFFB58CFF : CIANO);
        }

        // botoes
        int mx = mouseX - leftPos, my = mouseY - topPos;
        for (int i = 0; i < BUTTONS; i++) {
            int bx = x + BTN_X + i * BTN_STEP, by = y + BTN_Y;
            boolean on = i == 0 ? menu.running() : i == 1 ? menu.venting() : menu.autoCycle();
            int face = on ? (i == 0 ? VERDE : i == 1 ? AMBAR : CIANO) : 0xFFD5DADF;
            boolean hover = in(mx, my, BTN_X + i * BTN_STEP, BTN_Y, BTN_W, BTN_H);
            g.fill(bx, by, bx + BTN_W, by + BTN_H, BORDA);
            g.fill(bx + 1, by + 1, bx + BTN_W - 1, by + BTN_H - 1, hover ? mix(face, 0xFFFFFFFF, .25f) : face);
            g.fill(bx + 1, by + 1, bx + BTN_W - 1, by + 2, 0x60FFFFFF);
            g.fill(bx + 1, by + BTN_H - 2, bx + BTN_W - 1, by + BTN_H - 1, 0x30000000);
            g.fill(bx + 4, by + 6, bx + 8, by + 10, on ? 0xFFFFFFFF : BORDA);              // lampada
        }
    }

    /** Gas usado para desenhar o diagrama (CO2 quando vazio). */
    private SupercriticalGas shownGas() {
        return menu.gas() == SupercriticalGas.NONE ? SupercriticalGas.CO2 : menu.gas();
    }

    private int px(float t) {
        return Math.round((t - T_MIN) / (T_MAX - T_MIN) * (DW - 4));
    }

    private int py(float p) {
        return Math.round((1f - p / P_MAX) * (DH - 4));
    }

    private void phaseDiagram(GuiGraphics g, int x, int y) {
        SupercriticalGas gas = shownGas();
        recess(g, x, y, DW, DH);
        int ix = x + 2, iy = y + 2, iw = DW - 4, ih = DH - 4;
        for (int k = 1; k < 4; k++) {
            g.fill(ix + iw * k / 4, iy, ix + iw * k / 4 + 1, iy + ih, VISOR_GRADE);
            g.fill(ix, iy + ih * k / 4, ix + iw, iy + ih * k / 4 + 1, VISOR_GRADE);
        }
        // zona supercritica
        int cx = ix + px(gas.tc), cy = iy + py(gas.pc);
        boolean inZone = menu.supercritical();
        float pulse = inZone ? 0.5f + 0.5f * Mth.sin(gameTick() * 0.25f) : 0f;
        int zone = inZone ? mix(0xFF4A3A1C, 0xFF7A5420, pulse) : 0xFF1F3A44;
        g.fill(cx, iy, ix + iw, cy, zone);
        // curva de saturacao (liquido | gas) ate o ponto critico
        for (int sx = 0; sx <= cx - ix; sx++) {
            float t = T_MIN + sx / (float) iw * (T_MAX - T_MIN);
            float p = gas.pc * (float) Math.pow((t + 273f) / (gas.tc + 273f), 9);
            int sy = iy + py(p);
            if (sy >= iy && sy < iy + ih) g.fill(ix + sx, sy, ix + sx + 1, sy + 1, CIANO_CLARO);
        }
        // linhas tracejadas do ponto critico
        for (int k = iy; k < iy + ih; k += 3) g.fill(cx, k, cx + 1, k + 1, 0xFF5E6F7A);
        for (int k = ix; k < ix + iw; k += 3) g.fill(k, cy, k + 1, cy + 1, 0xFF5E6F7A);
        g.fill(cx - 1, cy - 1, cx + 2, cy + 2, CIANO_CLARO);
        // ponto atual
        if (menu.gas() != SupercriticalGas.NONE) {
            int ox = ix + Mth.clamp(px(menu.temperature()), 0, iw - 1);
            int oy = iy + Mth.clamp(py(menu.pressure()), 0, ih - 1);
            int col = gameTick() / 5 % 2 == 0 ? 0xFFFFFFFF : inZone ? AMBAR : CIANO;
            g.fill(ox - 2, oy - 1, ox + 3, oy + 2, col);
            g.fill(ox - 1, oy - 2, ox + 2, oy + 3, col);
        }
    }

    private void gauge(GuiGraphics g, int bx, float fill, int color, float markCyan, float markRed) {
        int x = leftPos + bx, y0 = topPos + BY0, y1 = topPos + BY1;
        recess(g, x - 1, y0 - 1, GW + 2, y1 - y0 + 2);
        for (int k = 1; k < 10; k++) {
            int ty = y1 - (y1 - y0) * k / 10;
            g.fill(x, ty, x + (k % 5 == 0 ? 4 : 2), ty + 1, VISOR_GRADE);
        }
        int h = Math.round((y1 - y0) * Mth.clamp(fill, 0f, 1f));
        if (h > 0) {
            g.fill(x + 2, y1 - h, x + GW - 2, y1, color);
            com.modtek.core.client.GuiFx.flow(g, x + 2, y1 - h, x + GW - 2, y1, color);
            g.fill(x + 2, y1 - h, x + 3, y1, 0x50FFFFFF);
        }
        if (markCyan >= 0) {
            int my = y1 - Math.round((y1 - y0) * Mth.clamp(markCyan, 0f, 1f));
            g.fill(x - 1, my, x + GW + 1, my + 1, CIANO_CLARO);
        }
        if (markRed >= 0) {
            int my = y1 - Math.round((y1 - y0) * Mth.clamp(markRed, 0f, 1f));
            g.fill(x - 1, my, x + GW + 1, my + 1, VERMELHO);
        }
    }

    private void bar(GuiGraphics g, int bx, float fill, int color) {
        int x = leftPos + bx, y0 = topPos + BY0, y1 = topPos + BY1;
        recess(g, x - 1, y0 - 1, BW + 2, y1 - y0 + 2);
        int h = Math.round((y1 - y0) * Mth.clamp(fill, 0f, 1f));
        if (h > 0) {
            g.fill(x, y1 - h, x + BW, y1, color);
            com.modtek.core.client.GuiFx.flow(g, x, y1 - h, x + BW, y1, color);
            g.fill(x, y1 - h, x + 2, y1, mix(color, 0xFFFFFFFF, .35f));
        }
        for (int k = 1; k < 4; k++) {
            int ty = y1 - (y1 - y0) * k / 4;
            g.fill(x + BW - 3, ty, x + BW, ty + 1, 0x80000000);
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
        return Component.translatable("gui.modtek.supercritical." + key, args);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        com.modtek.core.client.GuiFx.fit(g, font, title, 8, 6, imageWidth - 56, TINTA);
        Component gasName = tr("gas." + menu.gas().name().toLowerCase());
        g.drawString(font, gasName, imageWidth - 8 - font.width(gasName), 6, menu.gas() == SupercriticalGas.NONE ? TINTA_FRACA : TINTA, false);

        // diagrama
        SupercriticalGas gas = shownGas();
        int cx = DX + 2 + px(gas.tc), cy = DY + 2 + py(gas.pc);
        small(g, tr("phase.liquid"), DX + 4, DY + 5, CIANO_CLARO, .5f);
        small(g, tr("phase.gas"), DX + 4, DY + DH - 9, CIANO_CLARO, .5f);
        small(g, tr("phase.super"), cx + 3, DY + 5, menu.supercritical() ? AMBAR_CLARO : CIANO_CLARO, .5f);
        small(g, Component.literal("Pc " + String.format("%.2f", gas.pc)), cx + 3, cy + 2, 0xFF8FA3AE, .45f);
        small(g, Component.literal("T →"), DX + DW - 14, DY + DH - 8, 0xFF8FA3AE, .45f);
        small(g, Component.literal("P ↑"), DX + 4, DY + 20, 0xFF8FA3AE, .45f);

        // medidores
        smallCentered(g, tr("label.p"), P_X + GW / 2, 19, TINTA, .55f);
        smallCentered(g, tr("label.t"), T_X + GW / 2, 19, TINTA, .55f);
        smallCentered(g, tr("label.rotor"), R_X + GW / 2, 19, TINTA, .55f);
        smallCentered(g, Component.literal(String.format("%.1f", menu.pressure())), P_X + GW / 2, 82, TINTA, .5f);
        smallCentered(g, Component.literal(Math.round(menu.temperature()) + "°"), T_X + GW / 2, 82, TINTA, .5f);
        smallCentered(g, Component.literal(Math.round(menu.rotor() * 100) + "%"), R_X + GW / 2, 82, TINTA, .5f);
        smallCentered(g, tr("label.gas"), GAS_X + BW / 2, 19, TINTA, .55f);
        smallCentered(g, tr("label.cool"), COOL_X + BW / 2, 19, TINTA, .55f);
        smallCentered(g, Component.literal("FE"), EN_X + BW / 2, 19, TINTA, .55f);

        // visor de geracao
        smallCentered(g, tr("label.gen"), 222, 19, TINTA, .55f);
        Component fe = Component.literal(String.valueOf(menu.output()));
        float s = menu.output() >= 1000 ? 1.0f : 1.3f;
        g.pose().pushPose();
        g.pose().translate(222 - font.width(fe) * s / 2f, 31, 0);
        g.pose().scale(s, s, 1f);
        g.drawString(font, fe, 0, 0, menu.supercritical() ? AMBAR : CIANO_CLARO, false);
        g.pose().popPose();
        smallCentered(g, Component.literal("FE/t"), 222, 44, 0xFF8FA3AE, .55f);
        smallCentered(g, tr("label.stab"), 222, 53, 0xFF8FA3AE, .5f);
        int st = menu.stability();
        smallCentered(g, Component.literal(st + "%"), 222, 59, st >= 80 ? VERDE : st >= 60 ? AMBAR : VERMELHO, .7f);
        Component out = menu.connected() ? Component.literal("→ " + menu.pushed()) : tr("no_cable");
        smallCentered(g, out, 222, 70, menu.connected() ? AMBAR_CLARO : VERMELHO, .5f);

        // botoes
        Component[] btn = {tr(menu.running() ? "btn.stop" : "btn.start"), tr("btn.vent"),
                tr("btn.auto", Component.translatable(menu.autoCycle() ? "gui.modtek.on" : "gui.modtek.off"))};
        for (int i = 0; i < BUTTONS; i++) {
            small(g, btn[i], BTN_X + i * BTN_STEP + 11, BTN_Y + 5, TINTA, .6f);
        }

        // linha de status
        Component status;
        int col;
        if (!menu.formed()) { status = tr("status.unformed"); col = VERMELHO; }
        else if (menu.gas() == SupercriticalGas.NONE) { status = tr("status.no_gas"); col = TINTA_FRACA; }
        else if (menu.venting()) { status = tr("status.venting"); col = 0xFFD07A10; }
        else if (menu.noCoolant()) { status = tr("status.no_coolant"); col = VERMELHO; }
        else if (!menu.running()) { status = tr("status.stopped"); col = TINTA_FRACA; }
        else if (menu.supercritical()) { status = tr("status.super"); col = 0xFFD07A10; }
        else { status = tr("status.pressurizing"); col = 0xFF1C8FA6; }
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
        for (int i = 0; i < BUTTONS; i++) {
            if (in(mx, my, BTN_X + i * BTN_STEP, BTN_Y, BTN_W, BTN_H)) return i;
        }
        return -1;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float pt) {
        renderBackground(g);
        super.render(g, mouseX, mouseY, pt);
        renderTooltip(g, mouseX, mouseY);
        int mx = mouseX - leftPos, my = mouseY - topPos;
        SupercriticalGas gas = shownGas();
        Component tip = null;
        if (in(mx, my, DX, DY, DW, DH)) {
            tip = tr("tip.phase", String.format("%.2f", gas.pc), String.format("%.1f", gas.tc));
        } else if (in(mx, my, P_X - 1, BY0 - 1, GW + 2, BY1 - BY0 + 2)) {
            tip = tr("tip.pressure", String.format("%.2f", menu.pressure()), String.format("%.2f", gas.pc),
                    String.format("%.0f", gas.safePressure));
        } else if (in(mx, my, T_X - 1, BY0 - 1, GW + 2, BY1 - BY0 + 2)) {
            tip = tr("tip.temp", String.format("%.1f", menu.temperature()), String.format("%.1f", gas.tc));
        } else if (in(mx, my, R_X - 1, BY0 - 1, GW + 2, BY1 - BY0 + 2)) {
            tip = tr("tip.rotor", Math.round(menu.rotor() * 100));
        } else if (in(mx, my, GAS_X - 1, BY0 - 1, BW + 2, BY1 - BY0 + 2)) {
            tip = tr("tip.gas", menu.gasMb(), GAS_MAX);
        } else if (in(mx, my, COOL_X - 1, BY0 - 1, BW + 2, BY1 - BY0 + 2)) {
            tip = tr("tip.cool." + menu.coolantKind(), menu.coolant(), COOL_MAX);
        } else if (in(mx, my, EN_X - 1, BY0 - 1, BW + 2, BY1 - BY0 + 2)) {
            tip = Component.translatable("gui.modtek.energy", menu.energy(), BUFFER);
        } else if (buttonAt(mx, my) >= 0) {
            tip = tr("tip.btn." + buttonAt(mx, my));
        } else if (in(mx, my, 203, 26, 38, 54)) {
            tip = tr("tip.stab");
        } else if ((hoveredSlot == null || !hoveredSlot.hasItem()) && in(mx, my, SupercriticalMenu.GAS_X - 1, SupercriticalMenu.SLOT_Y - 1, 18, 18)) {
            tip = tr("tip.slot_gas");
        } else if (in(mx, my, SupercriticalMenu.CAT_X - 1, SupercriticalMenu.SLOT_Y - 1, 18, 21)
                && (hoveredSlot == null || !hoveredSlot.hasItem())) {
            tip = tr("tip.slot_cat");
        }
        if (tip != null) {
            g.renderTooltip(font, font.split(tip, 200), mouseX, mouseY);
        }
    }

    private static boolean in(int mx, int my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }
}
