package com.modtek.machines.arcreactor.client;

import static com.modtek.machines.arcreactor.ArcReactorControllerBlockEntity.*;

import java.util.Random;

import com.modtek.machines.arcreactor.ArcGas;
import com.modtek.machines.arcreactor.ArcReactorMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/**
 * Painel de laboratorio do Reator de Arco (ceramica clara, ciano/violeta eletrico e ambar). Esquerda: gas nobre
 * ativo (nome, cor, tanque) e o slot de capsula. Centro: visor com o arco animado entre os eletrodos (cor do gas).
 * Direita: refrigerante, temperatura do vidro (zona segura / perigo / desarme), estabilidade, energia, FE/t e kV.
 */
@OnlyIn(Dist.CLIENT)
public class ArcReactorScreen extends AbstractContainerScreen<ArcReactorMenu> {
    private static final int CERAMICA = 0xFFE9E4F1, CERAMICA_LUZ = 0xFFFAF6FE, CERAMICA_SOMBRA = 0xFFC2BAD6, BORDA = 0xFF7C729E;
    private static final int TINTA = 0xFF2A2632, TINTA_FRACA = 0xFF5C5666, VISOR = 0xFF1C2630, LATAO = 0xFFC89B54;
    private static final int AMBAR = 0xFFFF9F1C, AMBAR_CLARO = 0xFFFFC46B, CIANO = 0xFF2BB7D1, VIOLETA = 0xFF9B7BFF;
    private static final int VERDE = 0xFF4DB35A, VERMELHO = 0xFFE5483A;

    private static final int GAS_X = 10, BY0 = 27, BY1 = 79;
    private static final int VX = 62, VY = 18, VW = 86, VH = 66;                 // visor do arco
    private static final int COOL_X = 154, TEMP_X = 168, STAB_X = 182, EN_X = 196, BW = 10;
    private static final float T_SCALE = 700f;
    private static final int BTN_Y = 94, BTN_H = 16;
    private static final int[][] BTN = {{62, 86}, {154, 87}};

    public ArcReactorScreen(ArcReactorMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        imageWidth = 248;
        imageHeight = 222;
        inventoryLabelX = ArcReactorMenu.INV_X;
        inventoryLabelY = ArcReactorMenu.INV_Y - 11;
    }

    private long gameTick() {
        return minecraft != null && minecraft.level != null ? minecraft.level.getGameTime() : 0;
    }

    private int gasColor() {
        ArcGas g = menu.gas();
        return g == ArcGas.NONE ? 0xFF8FA3AE : 0xFF000000 | g.color;
    }

    // ------------------------------------------------------------------ fundo
    @Override
    protected void renderBg(GuiGraphics g, float pt, int mouseX, int mouseY) {
        int x = leftPos, y = topPos;
        com.modtek.core.client.GuiFrames.frame(g, x, y, imageWidth, imageHeight, com.modtek.core.client.GuiFrames.Family.INDIGO);
        g.fill(x + 6, y + 15, x + imageWidth - 6, y + 16, CERAMICA_SOMBRA);
        g.fill(x + 6, y + 88, x + imageWidth - 6, y + 89, CERAMICA_SOMBRA);
        g.fill(x + 6, y + 126, x + imageWidth - 6, y + 127, CERAMICA_SOMBRA);

        // gas: tanque, slot e lampada da cor do gas
        bar(g, GAS_X, menu.gasMb() / (float) GAS_MAX, gasColor());
        slotFrame(g, x + ArcReactorMenu.GAS_SLOT_X - 1, y + ArcReactorMenu.GAS_SLOT_Y - 1);
        recess(g, x + 30, y + 68, 24, 10);
        if (menu.gas() != ArcGas.NONE) {
            float pulse = menu.arcLit() ? 0.75f + 0.25f * Mth.sin(gameTick() * 0.6f) : 0.35f;
            g.fill(x + 31, y + 69, x + 53, y + 77, mix(VISOR, gasColor(), pulse));
        }

        arcView(g, x + VX, y + VY);

        bar(g, COOL_X, menu.coolant() / (float) COOL_MAX, menu.coolantKind() == 2 ? 0xFF8FE6F2 : 0xFF3F76E4);
        tempBar(g);
        int st = menu.stability();
        bar(g, STAB_X, st / 100f, st >= 80 ? VIOLETA : st >= 50 ? AMBAR : VERMELHO);
        bar(g, EN_X, menu.energy() / (float) BUFFER, AMBAR);
        recess(g, x + 210, y + 26, 31, 54);

        int mx = mouseX - leftPos, my = mouseY - topPos;
        for (int i = 0; i < BTN.length; i++) {
            int bx = x + BTN[i][0], by = y + BTN_Y, w = BTN[i][1];
            boolean on = i == 0 ? menu.running() : menu.overclock();
            int face = i == 0 && menu.tripped() ? 0xFFF0B4AE : on ? (i == 0 ? VERDE : VIOLETA) : 0xFFD5DADF;
            boolean hover = in(mx, my, BTN[i][0], BTN_Y, w, BTN_H);
            g.fill(bx, by, bx + w, by + BTN_H, BORDA);
            g.fill(bx + 1, by + 1, bx + w - 1, by + BTN_H - 1, hover ? mix(face, 0xFFFFFFFF, .25f) : face);
            g.fill(bx + 1, by + 1, bx + w - 1, by + 2, 0x60FFFFFF);
            g.fill(bx + 1, by + BTN_H - 2, bx + w - 1, by + BTN_H - 1, 0x30000000);
            g.fill(bx + 4, by + 6, bx + 8, by + 10, on ? 0xFFFFFFFF : BORDA);
        }
    }

    /** Visor: eletrodos em cima e embaixo, arco em zigue-zague com ramos e brilho da cor do gas. */
    private void arcView(GuiGraphics g, int x, int y) {
        recess(g, x, y, VW, VH);
        int cx = x + VW / 2;
        int top = y + 14, bottom = y + VH - 14;
        // eletrodos
        g.fill(cx - 9, y + 2, cx + 10, y + 6, 0xFF8D96A0);
        g.fill(cx - 5, y + 6, cx + 6, y + 9, 0xFFB86A3C);
        g.fill(cx - 2, y + 9, cx + 3, top, 0xFF5E6670);
        g.fill(cx - 9, y + VH - 6, cx + 10, y + VH - 2, 0xFF8D96A0);
        g.fill(cx - 5, y + VH - 9, cx + 6, y + VH - 6, 0xFFB86A3C);
        g.fill(cx - 2, bottom, cx + 3, y + VH - 9, 0xFF5E6670);
        // vidro dos lados
        g.fill(x + 3, y + 2, x + 5, y + VH - 2, 0x40AEE8F0);
        g.fill(x + VW - 5, y + 2, x + VW - 3, y + VH - 2, 0x40AEE8F0);
        float arc = menu.arc();
        if (arc < 0.05f || menu.gas() == ArcGas.NONE) return;
        int col = gasColor();
        long t = gameTick();
        // brilho suave
        for (int r = 18; r > 4; r -= 4) {
            int a = Math.round(28 * arc * (1f - r / 22f) + 8);
            g.fill(cx - r, top + 2, cx + r + 1, bottom - 2, (a << 24) | (col & 0xFFFFFF));
        }
        Random rnd = new Random(t / 2 * 31L + 7);
        int amp = menu.overclock() ? 9 : 6;
        int steps = 9;
        int px = cx, py = top;
        for (int i = 1; i <= steps; i++) {
            int ny = top + (bottom - top) * i / steps;
            int nx = i == steps ? cx : cx + rnd.nextInt(amp * 2 + 1) - amp;
            line(g, px, py, nx, ny, 0xFFFFFFFF, menu.overclock() ? 2 : 1);
            line(g, px + 1, py, nx + 1, ny, col, 1);
            if (rnd.nextInt(3) == 0) {                                            // ramo ate o vidro
                int side = rnd.nextBoolean() ? 1 : -1;
                int bx = cx + side * (VW / 2 - 6), by = ny + rnd.nextInt(11) - 5;
                int mxp = (nx + bx) / 2, myp = (ny + by) / 2 + rnd.nextInt(7) - 3;
                line(g, nx, ny, mxp, myp, col, 1);
                line(g, mxp, myp, bx, by, mix(col, VISOR, .4f), 1);
            }
            px = nx;
            py = ny;
        }
    }

    private static void line(GuiGraphics g, int x0, int y0, int x1, int y1, int c, int w) {
        int n = Math.max(Math.abs(x1 - x0), Math.abs(y1 - y0));
        for (int i = 0; i <= n; i++) {
            int x = x0 + (n == 0 ? 0 : (x1 - x0) * i / n), y = y0 + (n == 0 ? 0 : (y1 - y0) * i / n);
            g.fill(x, y, x + w, y + w, c);
        }
    }

    private void tempBar(GuiGraphics g) {
        int x = leftPos + TEMP_X, y0 = topPos + BY0, y1 = topPos + BY1, h0 = y1 - y0;
        recess(g, x - 1, y0 - 1, BW + 2, h0 + 2);
        int safeY = y1 - Math.round(h0 * SAFE_TEMP / T_SCALE), tripY = y1 - Math.round(h0 * TRIP_TEMP / T_SCALE);
        g.fill(x, safeY, x + BW, y1, 0xFF1E3A2C);                                   // zona segura
        g.fill(x, tripY, x + BW, safeY, 0xFF4A2A22);                                // perigo
        g.fill(x, y0, x + BW, tripY, 0xFF6A1E1A);                                   // desarme
        float t = menu.temperature();
        int h = Math.round(h0 * Mth.clamp(t / T_SCALE, 0f, 1f));
        if (h > 0) {
            int c = t >= TRIP_TEMP ? VERMELHO : t >= SAFE_TEMP ? AMBAR : t > 250 ? 0xFFE8C24A : CIANO;
            g.fill(x + 2, y1 - h, x + BW - 2, y1, c);
            com.modtek.core.client.GuiFx.flow(g, x + 2, y1 - h, x + BW - 2, y1, c);
        }
        g.fill(x - 1, safeY, x + BW + 1, safeY + 1, AMBAR);
        g.fill(x - 1, tripY, x + BW + 1, tripY + 1, VERMELHO);
    }

    private void bar(GuiGraphics g, int bx, float fill, int color) {
        int x = leftPos + bx, y0 = topPos + BY0, y1 = topPos + BY1;
        recess(g, x - 1, y0 - 1, (bx == GAS_X ? 12 : BW) + 2, y1 - y0 + 2);
        int w = bx == GAS_X ? 12 : BW;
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
        return Component.translatable("gui.modtek.arc_reactor." + key, args);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        com.modtek.core.client.GuiFx.fit(g, font, title, 8, 6, imageWidth - 76, TINTA);
        Component gasName = tr("gas." + menu.gas().name().toLowerCase());
        g.drawString(font, gasName, imageWidth - 8 - font.width(gasName), 6,
                menu.gas() == ArcGas.NONE ? TINTA_FRACA : mix(gasColor(), TINTA, .45f), false);

        smallCentered(g, tr("label.gas"), GAS_X + 6, 19, TINTA, .55f);
        small(g, tr("label.canister"), 30, 37, TINTA, .5f);
        smallCentered(g, tr("label.cool"), COOL_X + BW / 2, 19, TINTA, .5f);
        smallCentered(g, Component.literal("°C"), TEMP_X + BW / 2, 19, TINTA, .55f);
        smallCentered(g, tr("label.stab"), STAB_X + BW / 2, 19, TINTA, .5f);
        smallCentered(g, Component.literal("FE"), EN_X + BW / 2, 19, TINTA, .55f);
        smallCentered(g, Component.literal(Math.round(menu.temperature()) + "°"), TEMP_X + BW / 2, 82, TINTA, .5f);
        smallCentered(g, Component.literal(menu.stability() + "%"), STAB_X + BW / 2, 82, TINTA, .5f);

        // visor: tensao
        small(g, Component.literal(String.format("%.1f kV", menu.kv())), VX + 4, VY + VH - 9,
                menu.arcLit() ? mix(gasColor(), 0xFFFFFFFF, .3f) : 0xFF8FA3AE, .55f);

        smallCentered(g, tr("label.gen"), 225, 19, TINTA, .5f);
        Component fe = Component.literal(String.valueOf(menu.output()));
        float s = menu.output() >= 1000 ? 0.9f : 1.2f;
        g.pose().pushPose();
        g.pose().translate(225 - font.width(fe) * s / 2f, 31, 0);
        g.pose().scale(s, s, 1f);
        g.drawString(font, fe, 0, 0, menu.arcLit() ? AMBAR : 0xFF8FA3AE, false);
        g.pose().popPose();
        smallCentered(g, Component.literal("FE/t"), 225, 43, 0xFF8FA3AE, .55f);
        if (menu.overclock()) smallCentered(g, Component.literal("+40%"), 225, 53, VIOLETA, .7f);
        Component out = menu.connected() ? Component.literal("→ " + menu.pushed()) : tr("no_cable");
        smallCentered(g, out, 225, 70, menu.connected() ? AMBAR_CLARO : VERMELHO, .5f);

        Component[] btn = {tr(menu.running() ? "btn.off" : "btn.ignite"),
                tr("btn.overclock", Component.translatable(menu.overclock() ? "gui.modtek.on" : "gui.modtek.off"))};
        com.modtek.core.client.GuiFx.buttons(g, font, btn, BTN, BTN_Y + 4, 11, TINTA);

        Component status;
        int col;
        if (!menu.formed()) { status = tr("status.unformed"); col = VERMELHO; }
        else if (menu.tripped()) { status = tr("status.tripped", Math.round(REARM_TEMP)); col = VERMELHO; }
        else if (menu.gas() == ArcGas.NONE) { status = tr("status.no_gas"); col = TINTA_FRACA; }
        else if (!menu.running()) { status = tr("status.stopped"); col = TINTA_FRACA; }
        else if (menu.noCoolant()) { status = tr("status.no_coolant"); col = VERMELHO; }
        else if (menu.danger()) { status = tr("status.danger"); col = 0xFFD07A10; }
        else if (menu.arc() < 0.95f) { status = tr("status.igniting"); col = 0xFF6A55D0; }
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
        if (in(mx, my, GAS_X - 1, BY0 - 1, 14, BY1 - BY0 + 2)) {
            tip = tr("tip.gas", menu.gasMb(), GAS_MAX);
        } else if (in(mx, my, 30, 68, 24, 10)) {
            tip = tr("tip.gases");
        } else if (in(mx, my, VX, VY, VW, VH)) {
            tip = tr("tip.arc", String.format("%.1f", menu.kv()));
        } else if (in(mx, my, COOL_X - 1, BY0 - 1, BW + 2, BY1 - BY0 + 2)) {
            tip = tr("tip.cool." + menu.coolantKind(), menu.coolant(), COOL_MAX);
        } else if (in(mx, my, TEMP_X - 1, BY0 - 1, BW + 2, BY1 - BY0 + 2)) {
            tip = tr("tip.temp", String.format("%.0f", menu.temperature()), Math.round(SAFE_TEMP), Math.round(TRIP_TEMP));
        } else if (in(mx, my, STAB_X - 1, BY0 - 1, BW + 2, BY1 - BY0 + 2)) {
            tip = tr("tip.stab", menu.stability());
        } else if (in(mx, my, EN_X - 1, BY0 - 1, BW + 2, BY1 - BY0 + 2)) {
            tip = Component.translatable("gui.modtek.energy", menu.energy(), BUFFER);
        } else if (buttonAt(mx, my) >= 0) {
            tip = tr("tip.btn." + buttonAt(mx, my));
        } else if (hoveredSlot != null && !hoveredSlot.hasItem() && hoveredSlot.index < SLOTS) {
            tip = tr("tip.slot");
        }
        if (tip != null) {
            g.renderTooltip(font, font.split(tip, 200), mouseX, mouseY);
        }
    }

    private static boolean in(int mx, int my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }
}
