package com.modtek.machines.piezo.client;

import static com.modtek.machines.piezo.PiezoGeneratorBlockEntity.*;

import com.modtek.machines.piezo.PiezoCrystalItem;
import com.modtek.machines.piezo.PiezoGeneratorMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/**
 * Tela do Gerador de Vibracao (Era 1: grafite fosco, aco escovado, latao e ambar). Esquerda: slot do cristal em
 * moldura de latao e barra de integridade. Centro: osciloscopio de fosforo ambar com os picos dos ultimos 6 s
 * (1 coluna a cada 5 ticks) e a leitura do ultimo pulso (+FE e classe). Direita: buffer de FE.
 */
@OnlyIn(Dist.CLIENT)
public class PiezoGeneratorScreen extends AbstractContainerScreen<PiezoGeneratorMenu> {
    private static final int GRAFITE = 0xFF2A1C1E, CORPO = 0xFF503936, CORPO_LUZ = 0xFF7A5A4C, SOMBRA = 0xFF382629;
    private static final int LATAO = 0xFFC89B54, LATAO_SOMBRA = 0xFF8A6630, AMBAR = 0xFFFF9F1C, AMBAR_CLARO = 0xFFFFC46B;
    private static final int PAPEL = 0xFFF2E6CF, FRACO = 0xFFD6C6B4, VERMELHO = 0xFFFF5A3C, FOSFORO = 0xFF1A140A;

    private static final int INT_X = 44, INT_Y0 = 22, INT_Y1 = 70;
    private static final int SX = 56, SY = 18, SW = 86, SH = 44;
    private static final int EN_X = 152, EN_Y0 = 18, EN_Y1 = 70;

    public PiezoGeneratorScreen(PiezoGeneratorMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        imageWidth = 176;
        imageHeight = 166;
        inventoryLabelY = 73;
    }

    // ------------------------------------------------------------------ fundo
    @Override
    protected void renderBg(GuiGraphics g, float pt, int mouseX, int mouseY) {
        int x = leftPos, y = topPos;
        com.modtek.core.client.GuiFrames.frame(g, x, y, imageWidth, imageHeight, com.modtek.core.client.GuiFrames.Family.MADEIRA);

        // cristal: moldura de latao e barra de integridade
        int sx = x + PiezoGeneratorMenu.CRYSTAL_X - 3, sy = y + PiezoGeneratorMenu.CRYSTAL_Y - 3;
        g.fill(sx, sy, sx + 22, sy + 22, LATAO_SOMBRA);
        g.fill(sx, sy, sx + 21, sy + 21, LATAO);
        g.fill(sx + 2, sy + 2, sx + 20, sy + 20, GRAFITE);
        g.fill(sx + 3, sy + 3, sx + 19, sy + 19, SOMBRA);
        recess(g, x + INT_X - 1, y + INT_Y0 - 1, 7, INT_Y1 - INT_Y0 + 2);
        float integ = menu.integrity() / (float) PiezoCrystalItem.MAX_INTEGRITY;
        int h = Math.round((INT_Y1 - INT_Y0) * Mth.clamp(integ, 0f, 1f));
        if (h > 0) {
            int c = integ > .5f ? AMBAR : integ > .2f ? 0xFFE07A1A : VERMELHO;
            g.fill(x + INT_X, y + INT_Y1 - h, x + INT_X + 5, y + INT_Y1, c);
            com.modtek.core.client.GuiFx.flow(g, x + INT_X, y + INT_Y1 - h, x + INT_X + 5, y + INT_Y1, c);
            g.fill(x + INT_X, y + INT_Y1 - h, x + INT_X + 1, y + INT_Y1, 0x40FFFFFF);
        }
        for (int k = 1; k < 5; k++) {
            int ty = y + INT_Y1 - (INT_Y1 - INT_Y0) * k / 5;
            g.fill(x + INT_X + 3, ty, x + INT_X + 5, ty + 1, 0x80000000);
        }

        scope(g, x + SX, y + SY);

        // buffer de FE
        recess(g, x + EN_X - 1, y + EN_Y0 - 1, 10, EN_Y1 - EN_Y0 + 2);
        int eh = Math.round((EN_Y1 - EN_Y0) * Math.min(1f, menu.energy() / (float) CAPACITY));
        if (eh > 0) {
            g.fill(x + EN_X, y + EN_Y1 - eh, x + EN_X + 8, y + EN_Y1, AMBAR);
            g.fill(x + EN_X, y + EN_Y1 - eh, x + EN_X + 2, y + EN_Y1, AMBAR_CLARO);
        }
    }

    /** Osciloscopio: grade de fosforo, linha de base no meio e um pico simetrico por coluna (mais nova a direita). */
    private void scope(GuiGraphics g, int x, int y) {
        g.fill(x - 2, y - 2, x + SW + 2, y + SH + 2, LATAO_SOMBRA);
        g.fill(x - 2, y - 2, x + SW + 1, y + SH + 1, LATAO);
        g.fill(x - 1, y - 1, x + SW + 1, y + SH + 1, GRAFITE);
        g.fill(x, y, x + SW, y + SH, FOSFORO);
        for (int gx = x + 10; gx < x + SW; gx += 11) g.fill(gx, y, gx + 1, y + SH, 0xFF2E2210);
        for (int gy = y + 11; gy < y + SH; gy += 11) g.fill(x, gy, x + SW, gy + 1, 0xFF2E2210);
        int mid = y + SH / 2;
        g.fill(x, mid, x + SW, mid + 1, 0xFF5A3E14);
        float colW = SW / (float) HISTORY;
        for (int k = 0; k < HISTORY; k++) {
            int v = menu.history(k);
            if (v <= 0) continue;
            int cx = x + Math.round(k * colW + colW / 2f);
            int hh = Math.max(1, Math.round((SH / 2f - 2) * v / 100f));
            float age = (k + 1f) / HISTORY;                                              // mais nova = mais viva
            int col = mix(0xFF6A4410, v > 60 ? AMBAR_CLARO : AMBAR, age);
            g.fill(cx - 1, mid - hh, cx + 1, mid + hh + 1, col);
            g.fill(cx - 2, mid - hh / 3, cx + 2, mid + hh / 3 + 1, col);
        }
        if (menu.sinceLast() < 6) {                                                       // brilho no impacto
            g.fill(x, y, x + SW, y + SH, 0x30FF9F1C);
        }
    }

    private static void recess(GuiGraphics g, int x, int y, int w, int h) {
        g.fill(x, y, x + w, y + h, FRACO);
        g.fill(x, y, x + w - 1, y + h - 1, GRAFITE);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, SOMBRA);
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

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        com.modtek.core.client.GuiFx.fit(g, font, title, 8, 6, imageWidth - 16, PAPEL);
        small(g, Component.translatable("gui.modtek.piezo.crystal"), PiezoGeneratorMenu.CRYSTAL_X - 3, 25, LATAO, .55f);
        Component integ = menu.hasCrystal()
                ? Component.literal(menu.integrity() * 100 / PiezoCrystalItem.MAX_INTEGRITY + "%")
                : Component.translatable("gui.modtek.piezo.empty");
        small(g, integ, PiezoGeneratorMenu.CRYSTAL_X - 2, 59, menu.hasCrystal() ? AMBAR : VERMELHO, .6f);
        small(g, Component.literal("FE"), EN_X + 1, 9, FRACO, .55f);

        // ultimo pulso
        int cls = menu.lastClass();
        Component pulse = menu.lastFe() > 0
                ? Component.translatable("gui.modtek.piezo.pulse", menu.lastFe(), Component.translatable("gui.modtek.piezo.class." + cls))
                : Component.translatable("gui.modtek.piezo.waiting");
        com.modtek.core.client.GuiFx.fit(g, font, pulse, SX, SY + SH + 2, SW, cls == STRONG ? AMBAR_CLARO : cls > 0 ? AMBAR : FRACO);
        Component out = menu.connected()
                ? Component.translatable("gui.modtek.piezo.out", menu.pushed())
                : Component.translatable("gui.modtek.piezo.no_cable");
        com.modtek.core.client.GuiFx.fit(g, font, out, SX + 14, SY + SH + 10, SW - 14, menu.connected() ? FRACO : VERMELHO);
        g.drawString(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, PAPEL, false);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float pt) {
        renderBackground(g);
        super.render(g, mouseX, mouseY, pt);
        renderTooltip(g, mouseX, mouseY);
        int mx = mouseX - leftPos, my = mouseY - topPos;
        Component tip = null;
        if (in(mx, my, INT_X - 1, INT_Y0 - 1, 7, INT_Y1 - INT_Y0 + 2)) {
            tip = Component.translatable("gui.modtek.piezo.tip.integrity", menu.integrity(), PiezoCrystalItem.MAX_INTEGRITY);
        } else if (in(mx, my, SX, SY, SW, SH)) {
            tip = Component.translatable("gui.modtek.piezo.tip.scope");
        } else if (in(mx, my, EN_X - 1, EN_Y0 - 1, 10, EN_Y1 - EN_Y0 + 2)) {
            tip = Component.translatable("gui.modtek.energy", menu.energy(), CAPACITY);
        } else if (hoveredSlot != null && hoveredSlot.index == 0 && !hoveredSlot.hasItem()) {
            tip = Component.translatable("gui.modtek.piezo.tip.slot");
        }
        if (tip != null) g.renderTooltip(font, font.split(tip, 190), mouseX, mouseY);
    }

    private static boolean in(int mx, int my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }
}
