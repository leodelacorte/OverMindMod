package com.modtek.machines.accelerator.client;

import static com.modtek.machines.accelerator.AcceleratorControllerBlockEntity.*;

import com.modtek.machines.accelerator.AcceleratorMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/**
 * Console high-tech do Acelerador (Era 3): grafite escuro, molduras de ceramica branca e graficos holograficos
 * ciano. Mini-anel 7x7 com o pacote de particulas girando conforme a velocidade (0,00c a 0,99c), temperatura dos
 * superimas em K (zona supercondutora e linha de quench), refrigerante, energia de ignicao e gerada, FE/t gerado e
 * consumido, slots de alvo e isotopo com o progresso da colisao e os 3 botoes.
 */
@OnlyIn(Dist.CLIENT)
public class AcceleratorScreen extends AbstractContainerScreen<AcceleratorMenu> {
    private static final int GRAFITE = 0xFF1D2640, GRAFITE_LUZ = 0xFF2E3B60, GRAFITE_SOMBRA = 0xFF131A2E;
    private static final int CERAMICA = 0xFFE4E8EC, CERAMICA_SOMBRA = 0xFFAEB6C0, VISOR = 0xFF0E1A22, GRADE = 0xFF16303C;
    private static final int CIANO = 0xFF35D6F0, CIANO_CLARO = 0xFFAFF4FF, CIANO_ESCURO = 0xFF1A6F82;
    private static final int TEXTO = 0xFFDCE6EE, TEXTO_FRACO = 0xFF8A97A4, AMBAR = 0xFFFFB347, VERMELHO = 0xFFFF5A4A, VERDE = 0xFF5BD68A;

    private static final int RX = 8, RY = 18, RS = 68;                           // mini-anel
    private static final int BY0 = 27, BY1 = 79;
    private static final int TEMP_X = 84, COOL_X = 98, IN_X = 116, OUT_X = 130, BW = 10;
    private static final float T_SCALE = 12f;
    private static final int BTN_Y = 94, BTN_H = 16;
    private static final int[][] BTN = {{80, 54}, {137, 54}, {194, 47}};

    public AcceleratorScreen(AcceleratorMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        imageWidth = 248;
        imageHeight = 222;
        inventoryLabelX = AcceleratorMenu.INV_X;
        inventoryLabelY = AcceleratorMenu.INV_Y - 11;
    }

    private float gameTime(float pt) {
        return minecraft != null && minecraft.level != null ? minecraft.level.getGameTime() + pt : 0;
    }

    // ------------------------------------------------------------------ fundo
    @Override
    protected void renderBg(GuiGraphics g, float pt, int mouseX, int mouseY) {
        int x = leftPos, y = topPos;
        com.modtek.core.client.GuiFrames.frame(g, x, y, imageWidth, imageHeight, com.modtek.core.client.GuiFrames.Family.AZUL);
        g.fill(x + 6, y + 15, x + imageWidth - 6, y + 16, CIANO_ESCURO);             // faixas de LED
        g.fill(x + 6, y + 88, x + imageWidth - 6, y + 89, CIANO_ESCURO);
        g.fill(x + 6, y + 126, x + imageWidth - 6, y + 127, CIANO_ESCURO);

        ring(g, x + RX, y + RY, pt);
        tempBar(g);
        bar(g, COOL_X, menu.coolant() / (float) COOL_MAX, menu.coolantKind() == 2 ? CIANO_CLARO : 0xFF4F86E8);
        bar(g, IN_X, menu.energyIn() / (float) IN_BUFFER, AMBAR);
        bar(g, OUT_X, menu.energyOut() / (float) OUT_BUFFER, CIANO);
        screen(g, x + 146, y + 26, 95, 54);

        // slots e progresso da colisao
        slotFrame(g, x + AcceleratorMenu.TARGET_X - 1, y + AcceleratorMenu.SLOT_Y - 1);
        slotFrame(g, x + AcceleratorMenu.ISOTOPE_X - 1, y + AcceleratorMenu.SLOT_Y - 1);
        int px = x + 29, py = y + AcceleratorMenu.SLOT_Y + 5;
        screen(g, px, py, 25, 7);
        int w = Math.round(23 * menu.progress());
        if (w > 0) g.fill(px + 1, py + 1, px + 1 + w, py + 6, menu.colliding() ? CIANO : CIANO_ESCURO);

        int mx = mouseX - leftPos, my = mouseY - topPos;
        for (int i = 0; i < BTN.length; i++) {
            int bx = x + BTN[i][0], by = y + BTN_Y, bw = BTN[i][1];
            boolean on = i == 0 ? menu.running() : i == 1 ? menu.collideMode() : menu.dumping();
            int face = on ? (i == 2 ? 0xFF5A3A22 : 0xFF14485A) : GRAFITE_LUZ;
            boolean hover = in(mx, my, BTN[i][0], BTN_Y, bw, BTN_H);
            g.fill(bx, by, bx + bw, by + BTN_H, CERAMICA_SOMBRA);
            g.fill(bx + 1, by + 1, bx + bw - 1, by + BTN_H - 1, hover ? mix(face, 0xFF5E6A78, .5f) : face);
            g.fill(bx + 1, by + BTN_H - 2, bx + bw - 1, by + BTN_H - 1, on ? (i == 2 ? AMBAR : CIANO) : CIANO_ESCURO);
        }
    }

    /** Mini-anel 7x7: perimetro de blocos, cantos (superimas), terminal, camara e o pacote girando. */
    private void ring(GuiGraphics g, int x, int y, float pt) {
        screen(g, x, y, RS, RS - 2);
        int cell = 8, ox = x + (RS - 7 * cell) / 2, oy = y + 4;
        for (int a = 0; a < 7; a++) {
            for (int d = 0; d < 7; d++) {
                if (a != 0 && a != 6 && d != 0 && d != 6) continue;
                int cx = ox + a * cell, cy = oy + d * cell;
                boolean corner = (a == 0 || a == 6) && (d == 0 || d == 6);
                boolean chamber = a == 3 && d == 0, terminal = a == 3 && d == 6;
                int c = corner ? 0xFF2A5866 : chamber ? 0xFF3E4A58 : terminal ? 0xFF5A6470 : 0xFF183C48;
                g.fill(cx + 1, cy + 1, cx + cell - 1, cy + cell - 1, c);
                if (corner) g.fill(cx + 3, cy + 3, cx + 5, cy + 5, CIANO);
                if (chamber && menu.colliding()) {
                    float f = 0.5f + 0.5f * Mth.sin(gameTime(pt) * 0.8f);
                    g.fill(cx + 1, cy + 1, cx + cell - 1, cy + cell - 1, mix(CIANO, 0xFFFFFFFF, f));
                }
            }
        }
        // trilha do feixe e o pacote
        float v = menu.speed();
        int left = ox + cell / 2, right = ox + 6 * cell + cell / 2, top = oy + cell / 2, bottom = oy + 6 * cell + cell / 2;
        int trail = v > 0.01f ? mix(CIANO_ESCURO, CIANO, Math.min(1f, v)) : 0xFF1E3440;
        g.fill(left, top, right + 1, top + 1, trail);
        g.fill(left, bottom, right + 1, bottom + 1, trail);
        g.fill(left, top, left + 1, bottom + 1, trail);
        g.fill(right, top, right + 1, bottom + 1, trail);
        if (v > 0.005f) {
            float s = (gameTime(pt) * v * 0.08f) % 1f;                                  // fracao da volta
            for (int k = 0; k < 6; k++) {                                              // cauda
                float sk = ((s - k * 0.012f) % 1f + 1f) % 1f;
                int[] p = ringPoint(sk, left, top, right, bottom);
                int c = k == 0 ? 0xFFFFFFFF : mix(CIANO, GRAFITE, k / 6f);
                int r = k == 0 ? 2 : 1;
                g.fill(p[0] - r, p[1] - r, p[0] + r + 1, p[1] + r + 1, c);
            }
        }
    }

    private static int[] ringPoint(float s, int l, int t, int r, int b) {
        float w = r - l, h = b - t, per = 2 * (w + h), d = s * per;
        if (d < w) return new int[]{Math.round(l + d), t};
        d -= w;
        if (d < h) return new int[]{r, Math.round(t + d)};
        d -= h;
        if (d < w) return new int[]{Math.round(r - d), b};
        d -= w;
        return new int[]{l, Math.round(b - d)};
    }

    private void tempBar(GuiGraphics g) {
        int x = leftPos + TEMP_X, y0 = topPos + BY0, y1 = topPos + BY1, h0 = y1 - y0;
        screen(g, x - 1, y0 - 1, BW + 2, h0 + 2);
        int superY = y1 - Math.round(h0 * T_SUPER / T_SCALE), quenchY = y1 - Math.round(h0 * T_QUENCH / T_SCALE);
        g.fill(x, superY, x + BW, y1, 0xFF0F3442);                                    // zona supercondutora
        g.fill(x, y0, x + BW, quenchY, 0xFF3A1616);                                   // quench
        float t = menu.temperature();
        int h = Math.round(h0 * Mth.clamp(t / T_SCALE, 0f, 1f));
        if (h > 0) {
            int c = t < T_SUPER ? CIANO : t < T_QUENCH ? AMBAR : VERMELHO;
            g.fill(x + 2, y1 - h, x + BW - 2, y1, c);
            com.modtek.core.client.GuiFx.flow(g, x + 2, y1 - h, x + BW - 2, y1, c);
        }
        g.fill(x - 1, superY, x + BW + 1, superY + 1, CIANO_CLARO);
        g.fill(x - 1, quenchY, x + BW + 1, quenchY + 1, VERMELHO);
    }

    private void bar(GuiGraphics g, int bx, float fill, int color) {
        int x = leftPos + bx, y0 = topPos + BY0, y1 = topPos + BY1;
        screen(g, x - 1, y0 - 1, BW + 2, y1 - y0 + 2);
        int h = Math.round((y1 - y0) * Mth.clamp(fill, 0f, 1f));
        if (h > 0) {
            g.fill(x, y1 - h, x + BW, y1, color);
            com.modtek.core.client.GuiFx.flow(g, x, y1 - h, x + BW, y1, color);
            g.fill(x, y1 - h, x + 2, y1, mix(color, 0xFFFFFFFF, .4f));
        }
        for (int k = 1; k < 4; k++) {
            int ty = y1 - (y1 - y0) * k / 4;
            g.fill(x + BW - 3, ty, x + BW, ty + 1, 0x60000000);
        }
    }

    /** Painel holografico: moldura clara fina e fundo escuro com grade ciano. */
    private static void screen(GuiGraphics g, int x, int y, int w, int h) {
        g.fill(x, y, x + w, y + h, CERAMICA_SOMBRA);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, VISOR);
        for (int gx = x + 6; gx < x + w - 1; gx += 6) g.fill(gx, y + 1, gx + 1, y + h - 1, GRADE);
        for (int gy = y + 6; gy < y + h - 1; gy += 6) g.fill(x + 1, gy, x + w - 1, gy + 1, GRADE);
    }

    private static void slotFrame(GuiGraphics g, int x, int y) {
        g.fill(x, y, x + 18, y + 18, CERAMICA_SOMBRA);
        g.fill(x + 1, y + 1, x + 17, y + 17, 0xFF2E3640);
        g.fill(x + 1, y + 16, x + 17, y + 17, CIANO_ESCURO);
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
        return Component.translatable("gui.modtek.accelerator." + key, args);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        com.modtek.core.client.GuiFx.fit(g, font, title, 8, 6, imageWidth - 66, TEXTO);
        Component v = Component.literal(String.format("%.3fc", menu.speed()));
        g.drawString(font, v, imageWidth - 8 - font.width(v), 6, menu.speed() >= V_COLLIDE ? CIANO_CLARO : TEXTO_FRACO, false);

        // velocidade no meio do anel
        Component vc = Component.literal(String.format("%.2fc", menu.speed()));
        g.pose().pushPose();
        g.pose().translate(RX + RS / 2f - font.width(vc) * 0.6f, RY + RS / 2f - 6, 0);
        g.pose().scale(1.2f, 1.2f, 1f);
        g.drawString(font, vc, 0, 0, menu.speed() >= V_COLLIDE ? CIANO_CLARO : CIANO, false);
        g.pose().popPose();
        smallCentered(g, tr(menu.colliding() ? "ring.colliding" : menu.speed() >= V_COLLIDE ? "ring.critical" : "ring.accel"),
                RX + RS / 2, RY + RS / 2 + 6, TEXTO_FRACO, .45f);

        smallCentered(g, Component.literal("K"), TEMP_X + BW / 2, 19, TEXTO, .55f);
        smallCentered(g, tr("label.cool"), COOL_X + BW / 2, 19, TEXTO, .5f);
        smallCentered(g, tr("label.in"), IN_X + BW / 2, 19, TEXTO, .5f);
        smallCentered(g, tr("label.out"), OUT_X + BW / 2, 19, TEXTO, .5f);
        float t = menu.temperature();
        smallCentered(g, Component.literal(t > 99 ? String.format("%.0f", t) : String.format("%.1f", t)), TEMP_X + BW / 2, 82,
                t < T_SUPER ? CIANO : t < T_QUENCH ? AMBAR : VERMELHO, .5f);

        // painel de energia
        small(g, tr("label.gen"), 150, 29, TEXTO_FRACO, .5f);
        Component gen = Component.literal(String.valueOf(menu.generated()));
        g.pose().pushPose();
        g.pose().translate(150, 35, 0);
        g.pose().scale(1.3f, 1.3f, 1f);
        g.drawString(font, gen, 0, 0, menu.generated() > 0 ? CIANO_CLARO : TEXTO_FRACO, false);
        g.pose().popPose();
        small(g, Component.literal("FE/t"), 152 + Math.round(font.width(gen) * 1.3f), 39, TEXTO_FRACO, .5f);
        small(g, tr("consumed", menu.consumed()), 150, 50, menu.consumed() > 0 ? AMBAR : TEXTO_FRACO, .5f);
        small(g, tr("target." + menu.targetTier(), tierOutput(menu.targetTier())), 150, 58, TEXTO_FRACO, .5f);
        small(g, menu.connected() ? tr("pushed", menu.pushed()) : tr("no_cable"), 150, 66, menu.connected() ? CIANO : VERMELHO, .5f);

        small(g, tr("label.target"), AcceleratorMenu.TARGET_X - 1, 115 - 28, TEXTO_FRACO, .45f);
        small(g, tr("label.isotope"), AcceleratorMenu.ISOTOPE_X - 3, 115 - 28, TEXTO_FRACO, .45f);

        Component[] btn = {tr(menu.running() ? "btn.stop" : "btn.accel"),
                tr("btn.collide", Component.translatable(menu.collideMode() ? "gui.modtek.on" : "gui.modtek.off")), tr("btn.dump")};
        for (int i = 0; i < BTN.length; i++) {
            smallCentered(g, btn[i], BTN[i][0] + BTN[i][1] / 2, BTN_Y + 5, TEXTO, .55f);
        }

        Component status;
        int col;
        if (!menu.formed()) { status = tr("status.unformed"); col = VERMELHO; }
        else if (menu.quenched()) { status = tr("status.quenched"); col = VERMELHO; }
        else if (menu.dumping()) { status = tr("status.dumping"); col = AMBAR; }
        else if (menu.temperature() >= T_SUPER && menu.noCoolant()) { status = tr("status.no_coolant"); col = VERMELHO; }
        else if (menu.temperature() >= T_SUPER) { status = tr("status.cooling"); col = CIANO; }
        else if (!menu.running()) { status = tr("status.stopped"); col = TEXTO_FRACO; }
        else if (menu.noPower()) { status = tr("status.no_power"); col = AMBAR; }
        else if (menu.colliding()) { status = tr("status.colliding"); col = CIANO_CLARO; }
        else if (menu.speed() >= V_COLLIDE) { status = tr(menu.collideMode() ? "status.no_target" : "status.coasting"); col = CIANO; }
        else { status = tr("status.accelerating"); col = CIANO; }
        small(g, status, 9, 115, col, .75f);
        if (menu.noCoolant() && menu.formed() && !menu.quenched()) small(g, tr("warn_coolant"), 9, 122, VERMELHO, .5f);

        g.drawString(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, TEXTO, false);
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
        if (in(mx, my, RX, RY, RS, RS)) {
            tip = tr("tip.ring", String.format("%.3f", menu.speed()), Math.round(V_COLLIDE * 100));
        } else if (in(mx, my, TEMP_X - 1, BY0 - 1, BW + 2, BY1 - BY0 + 2)) {
            tip = tr("tip.temp", String.format("%.1f", menu.temperature()), String.format("%.1f", T_SUPER), String.format("%.1f", T_QUENCH));
        } else if (in(mx, my, COOL_X - 1, BY0 - 1, BW + 2, BY1 - BY0 + 2)) {
            tip = tr("tip.cool." + menu.coolantKind(), menu.coolant(), COOL_MAX);
        } else if (in(mx, my, IN_X - 1, BY0 - 1, BW + 2, BY1 - BY0 + 2)) {
            tip = tr("tip.in", menu.energyIn(), IN_BUFFER, ACCEL_COST);
        } else if (in(mx, my, OUT_X - 1, BY0 - 1, BW + 2, BY1 - BY0 + 2)) {
            tip = tr("tip.out", menu.energyOut(), OUT_BUFFER);
        } else if (buttonAt(mx, my) >= 0) {
            tip = tr("tip.btn." + buttonAt(mx, my));
        } else if (in(mx, my, 29, AcceleratorMenu.SLOT_Y + 5, 25, 7)) {
            tip = tr("tip.progress", Math.round(menu.progress() * 100));
        } else if (hoveredSlot != null && !hoveredSlot.hasItem() && hoveredSlot.index < SLOTS) {
            tip = tr(hoveredSlot.index == SLOT_TARGET ? "tip.slot_target" : "tip.slot_isotope");
        }
        if (tip != null) {
            g.renderTooltip(font, font.split(tip, 210), mouseX, mouseY);
        }
    }

    private static boolean in(int mx, int my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }
}
