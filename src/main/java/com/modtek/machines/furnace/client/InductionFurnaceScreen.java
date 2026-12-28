package com.modtek.machines.furnace.client;

import static com.modtek.machines.furnace.InductionFurnaceBlockEntity.*;
import static com.modtek.machines.furnace.InductionFurnaceMenu.SLOT_XY;

import java.util.List;

import com.modtek.machines.furnace.InductionFurnaceMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/**
 * Painel de Inducao, desenhado em codigo com a paleta da Era 1 (grafite, aco, latao e ambar): ingredientes e
 * fundente a esquerda, o cadinho no centro brilhando conforme a temperatura, saida e molde a direita; embaixo o
 * status, a barra de temperatura (0 a 2000 C, com marca do alvo) e o progresso da fusao.
 */
@OnlyIn(Dist.CLIENT)
public class InductionFurnaceScreen extends AbstractContainerScreen<InductionFurnaceMenu> {
    private static final int GRAFITE = 0xFF26181C, CORPO = 0xFF472F34, CORPO_LUZ = 0xFF70504E, CORPO_SOMBRA = 0xFF332126;
    private static final int LATAO = 0xFFC89B54, LATAO_SOMBRA = 0xFF8A6630, AMBAR = 0xFFFF9F1C, PAPEL = 0xFFF2E6CF;
    private static final int TEXTO_FRACO = 0xFFDCC8BA;

    private static final int CRUCIBLE_X = 88, CRUCIBLE_Y = 56, CRUCIBLE_R = 14;
    private static final int BAR_X0 = 8, BAR_X1 = 168, TEMP_BAR_Y = 112, PROG_BAR_Y = 122, BAR_H = 6;
    private static final int ENERGY_X = 8, ENERGY_Y0 = 31, ENERGY_Y1 = 97, ENERGY_W = 8;

    public InductionFurnaceScreen(InductionFurnaceMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        imageWidth = 176;
        imageHeight = 216;
        inventoryLabelY = 10_000; // sem rotulo "Inventario" (espaco das barras)
    }

    /** Cor incandescente para uma temperatura (mesmas faixas do modelo no mundo). */
    public static int heatColor(float t) {
        float[][] stops = {{20, 0x4A, 0x50, 0x59}, {500, 130, 32, 20}, {950, 232, 92, 24}, {1400, 255, 200, 90}, {2000, 255, 246, 220}};
        for (int i = 1; i < stops.length; i++) {
            if (t <= stops[i][0] || i == stops.length - 1) {
                float k = Mth.clamp((t - stops[i - 1][0]) / (stops[i][0] - stops[i - 1][0]), 0f, 1f);
                return FastColor.ARGB32.color(255,
                        (int) Mth.lerp(k, stops[i - 1][1], stops[i][1]),
                        (int) Mth.lerp(k, stops[i - 1][2], stops[i][2]),
                        (int) Mth.lerp(k, stops[i - 1][3], stops[i][3]));
            }
        }
        return CORPO;
    }

    // ------------------------------------------------------------------ fundo
    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        int x = leftPos, y = topPos;
        com.modtek.core.client.GuiFrames.frame(g, x, y, imageWidth, imageHeight, com.modtek.core.client.GuiFrames.Family.TIJOLO);
        g.fill(x + 2, y + 28, x + imageWidth - 2, y + 29, CORPO_SOMBRA);     // faixa do cabecalho

        // slots da maquina (recesso escuro); saida maior, com moldura de latao
        for (int i = 0; i < SLOTS; i++) {
            int sx = x + SLOT_XY[i][0], sy = y + SLOT_XY[i][1];
            if (i == SLOT_OUT) {
                g.fill(sx - 5, sy - 5, sx + 21, sy + 21, LATAO);
                g.fill(sx - 4, sy - 4, sx + 21, sy + 21, LATAO_SOMBRA);
                g.fill(sx - 4, sy - 4, sx + 20, sy + 20, CORPO_SOMBRA);
            }
            recess(g, sx - 1, sy - 1, 18, 18);
        }
        for (int row = 0; row < 4; row++) {
            for (int col = 0; col < 9; col++) {
                int sy = y + InductionFurnaceMenu.INV_Y + row * 18 + (row == 3 ? 4 : 0);
                recess(g, x + 7 + col * 18, sy - 1, 18, 18);
            }
        }

        // tubos de latao: ingredientes -> cadinho -> saida
        int cy = y + CRUCIBLE_Y, cx = x + CRUCIBLE_X;
        g.fill(x + 48, y + 39, x + 60, y + 41, LATAO);
        g.fill(x + 48, y + 61, x + 60, y + 63, LATAO);
        g.fill(x + 48, y + 89, x + 60, y + 91, LATAO);
        g.fill(x + 58, y + 39, x + 60, y + 91, LATAO);
        g.fill(x + 60, cy - 1, cx - CRUCIBLE_R - 2, cy + 1, LATAO);
        g.fill(cx + CRUCIBLE_R + 2, cy - 1, x + 133, cy + 1, LATAO);
        g.fill(x + 137, y + 67, x + 139, y + 78, LATAO_SOMBRA);              // molde sob a saida

        // cadinho: aro de latao, interior na cor do calor, nucleo mais claro fundindo
        float temp = menu.temperature();
        int heat = heatColor(temp);
        disc(g, cx, cy, CRUCIBLE_R + 2, LATAO_SOMBRA);
        disc(g, cx, cy, CRUCIBLE_R + 1, LATAO);
        disc(g, cx, cy, CRUCIBLE_R - 1, heat);
        if (temp > 300) {
            disc(g, cx, cy, CRUCIBLE_R / 2, heatColor(Math.min(MAX_TEMP, temp + 350)));
        }

        // bateria (vertical, de baixo para cima)
        recess(g, x + ENERGY_X - 1, y + ENERGY_Y0 - 1, ENERGY_W + 2, ENERGY_Y1 - ENERGY_Y0 + 2);
        int h = Math.round((ENERGY_Y1 - ENERGY_Y0) * Math.min(1f, menu.energy() / (float) CAPACITY));
        if (h > 0) {
            g.fill(x + ENERGY_X, y + ENERGY_Y1 - h, x + ENERGY_X + ENERGY_W, y + ENERGY_Y1, AMBAR);
            com.modtek.core.client.GuiFx.flow(g, x + ENERGY_X, y + ENERGY_Y1 - h, x + ENERGY_X + ENERGY_W, y + ENERGY_Y1, AMBAR);
            g.fill(x + ENERGY_X, y + ENERGY_Y1 - h, x + ENERGY_X + 2, y + ENERGY_Y1, 0xFFFFC46B);
        }

        // barra de temperatura (gradiente 0..2000 C) com a marca do alvo
        recess(g, x + BAR_X0 - 1, y + TEMP_BAR_Y - 1, BAR_X1 - BAR_X0 + 2, BAR_H + 2);
        int filled = Math.round((BAR_X1 - BAR_X0) * Mth.clamp(temp / MAX_TEMP, 0f, 1f));
        for (int i = 0; i < filled; i++) {
            g.fill(x + BAR_X0 + i, y + TEMP_BAR_Y, x + BAR_X0 + i + 1, y + TEMP_BAR_Y + BAR_H,
                    heatColor(MAX_TEMP * i / (BAR_X1 - BAR_X0)));
        }
        if (menu.target() > 0) {
            int tx = x + BAR_X0 + Math.round((BAR_X1 - BAR_X0) * menu.target() / MAX_TEMP);
            g.fill(tx, y + TEMP_BAR_Y - 2, tx + 1, y + TEMP_BAR_Y + BAR_H + 2, PAPEL);
        }

        // progresso da fusao em segmentos ambar
        recess(g, x + BAR_X0 - 1, y + PROG_BAR_Y - 1, BAR_X1 - BAR_X0 + 2, BAR_H + 2);
        int segs = Math.round(menu.progress() * 40);
        for (int i = 0; i < segs; i++) {
            g.fill(x + BAR_X0 + i * 4, y + PROG_BAR_Y, x + BAR_X0 + i * 4 + 3, y + PROG_BAR_Y + BAR_H, AMBAR);
        }
        int st = menu.status();                                               // engrenagem rodando na ponta do progresso
        com.modtek.core.client.GuiFx.gear(g, x + BAR_X0 + 3 + Math.round(menu.progress() * (BAR_X1 - BAR_X0 - 6)), y + PROG_BAR_Y + BAR_H / 2,
                menu.progress(), st == MELTING, 0xFFC89B54, 0xFF8A6630);
    }

    private static void recess(GuiGraphics g, int x, int y, int w, int h) {
        g.fill(x, y, x + w, y + h, CORPO_LUZ);
        g.fill(x, y, x + w - 1, y + h - 1, GRAFITE);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, CORPO_SOMBRA);
    }

    private static void disc(GuiGraphics g, int cx, int cy, int r, int color) {
        for (int dy = -r; dy <= r; dy++) {
            int w = (int) Math.round(Math.sqrt(r * r - dy * dy));
            g.fill(cx - w, cy + dy, cx + w + 1, cy + dy + 1, color);
        }
    }

    // ------------------------------------------------------------------ textos
    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        com.modtek.core.client.GuiFx.clip(g, font, title, 8, 7, imageWidth - 16, PAPEL);
        g.drawString(font, Component.translatable("gui.modtek.induction_furnace.temp", menu.temperature()), 8, 18, TEXTO_FRACO, false);
        Component power = Component.translatable("gui.modtek.induction_furnace.power", menu.powerPercent());
        g.drawString(font, power, imageWidth - 8 - font.width(power), 18, TEXTO_FRACO, false);

        Component heat = menu.target() > 0
                ? Component.translatable("gui.modtek.induction_furnace.heat", menu.temperature(), menu.target())
                : Component.translatable("gui.modtek.induction_furnace.heat_idle", menu.temperature());
        g.drawString(font, heat, CRUCIBLE_X - font.width(heat) / 2, CRUCIBLE_Y + CRUCIBLE_R + 6, PAPEL, false);

        int st = menu.status();
        int color = st == MELTING ? AMBAR : st == HEATING ? 0xFFFFC46B : st == IDLE ? TEXTO_FRACO : 0xFFFF6B4A;
        g.drawString(font, Component.translatable("gui.modtek.induction_furnace.status." + st), 8, 101, color, false);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderBackground(g);
        super.render(g, mouseX, mouseY, partialTick);
        renderTooltip(g, mouseX, mouseY);
        int mx = mouseX - leftPos, my = mouseY - topPos;
        if (in(mx, my, ENERGY_X - 1, ENERGY_Y0 - 1, ENERGY_W + 2, ENERGY_Y1 - ENERGY_Y0 + 2)) {
            g.renderTooltip(font, Component.translatable("gui.modtek.energy", menu.energy(), CAPACITY), mouseX, mouseY);
        } else if (in(mx, my, BAR_X0, TEMP_BAR_Y - 2, BAR_X1 - BAR_X0, BAR_H + 4)) {
            g.renderTooltip(font, Component.translatable("gui.modtek.induction_furnace.temp_bar", menu.temperature(), menu.target()), mouseX, mouseY);
        } else if (in(mx, my, BAR_X0, PROG_BAR_Y - 1, BAR_X1 - BAR_X0, BAR_H + 2)) {
            g.renderTooltip(font, Component.translatable("gui.modtek.induction_furnace.progress", Math.round(menu.progress() * 100)), mouseX, mouseY);
        } else if (hoveredSlot != null && !hoveredSlot.hasItem() && hoveredSlot.index < SLOTS) {
            g.renderComponentTooltip(font, List.of(Component.translatable("gui.modtek.induction_furnace.slot." + hoveredSlot.index)), mouseX, mouseY);
        }
    }

    private static boolean in(int mx, int my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }
}
