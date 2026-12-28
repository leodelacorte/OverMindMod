package com.modtek.machines.electrochem.client;

import static com.modtek.machines.electrochem.ElectrochemControllerBlockEntity.*;

import com.modtek.machines.electrochem.ElectrochemMenu;
import com.modtek.machines.electrochem.ElectrochemMetal;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/**
 * Painel de laboratorio da Usina Eletroquimica (ceramica clara, ciano/esmeralda para o acido, ambar para a energia).
 * Esquerda: Anodo e Catodo com barra de desgaste e 2 reservas. Centro: corte do tanque (nivel e cor do banho,
 * placas encolhendo, bolhas) com a pureza. Direita: acido limpo, acido gasto, energia e FE/t. Embaixo: 2 botoes.
 */
@OnlyIn(Dist.CLIENT)
public class ElectrochemScreen extends AbstractContainerScreen<ElectrochemMenu> {
    private static final int CERAMICA = 0xFFECE6DA, CERAMICA_LUZ = 0xFFFBF7EE, CERAMICA_SOMBRA = 0xFFC6C0B0, BORDA = 0xFF6E8A7E;
    private static final int TINTA = 0xFF2A2632, TINTA_FRACA = 0xFF5C5666, VISOR = 0xFF1C2630, LATAO = 0xFFC89B54;
    private static final int AMBAR = 0xFFFF9F1C, AMBAR_CLARO = 0xFFFFC46B, VERDE = 0xFF4DB35A, VERMELHO = 0xFFE5483A;
    public static final int ACIDO_LIMPO = 0xFF4FE3C1, ACIDO_GASTO = 0xFFB59A2E;

    private static final int TX = 74, TY = 18, TW = 76, TH = 66;               // corte do tanque
    private static final int BY0 = 27, BY1 = 79, BW = 12, CLEAN_X = 157, SPENT_X = 173, EN_X = 189;
    private static final int WEAR_X = 31, BTN_Y = 94, BTN_H = 16;
    private static final int[][] BTN = {{74, 80}, {158, 82}};                   // x, largura

    public ElectrochemScreen(ElectrochemMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        imageWidth = 248;
        imageHeight = 222;
        inventoryLabelX = ElectrochemMenu.INV_X;
        inventoryLabelY = ElectrochemMenu.INV_Y - 11;
    }

    private long gameTick() {
        return minecraft != null && minecraft.level != null ? minecraft.level.getGameTime() : 0;
    }

    public static int acidColor(float saturation) {
        return mix(ACIDO_LIMPO, ACIDO_GASTO, Mth.clamp(saturation, 0f, 1f));
    }

    // ------------------------------------------------------------------ fundo
    @Override
    protected void renderBg(GuiGraphics g, float pt, int mouseX, int mouseY) {
        int x = leftPos, y = topPos;
        com.modtek.core.client.GuiFrames.frame(g, x, y, imageWidth, imageHeight, com.modtek.core.client.GuiFrames.Family.AZULEJO);
        g.fill(x + 6, y + 15, x + imageWidth - 6, y + 16, CERAMICA_SOMBRA);
        g.fill(x + 6, y + 88, x + imageWidth - 6, y + 89, CERAMICA_SOMBRA);
        g.fill(x + 6, y + 126, x + imageWidth - 6, y + 127, CERAMICA_SOMBRA);

        // placas: slots, barras de desgaste e reservas
        int[][] slots = {{ElectrochemMenu.ANODE_X, ElectrochemMenu.ANODE_Y}, {ElectrochemMenu.CATHODE_X, ElectrochemMenu.CATHODE_Y},
                {ElectrochemMenu.RESERVE_X, ElectrochemMenu.ANODE_Y}, {ElectrochemMenu.RESERVE_X, ElectrochemMenu.CATHODE_Y}};
        for (int[] s : slots) slotFrame(g, x + s[0] - 1, y + s[1] - 1);
        wearBar(g, x + WEAR_X, y + ElectrochemMenu.ANODE_Y, menu.lifeA(), menu.metalA());
        wearBar(g, x + WEAR_X, y + ElectrochemMenu.CATHODE_Y, menu.lifeB(), menu.metalB());

        tankView(g, x + TX, y + TY);

        bar(g, CLEAN_X, menu.clean() / (float) TANK_MAX, menu.cleanKind() == 1 ? 0xFF3F76E4 : ACIDO_LIMPO);
        bar(g, SPENT_X, menu.spent() / (float) TANK_MAX, menu.spentFull() ? VERMELHO : ACIDO_GASTO);
        bar(g, EN_X, menu.energy() / (float) BUFFER, AMBAR);
        recess(g, x + 205, y + 26, 36, 54);

        int mx = mouseX - leftPos, my = mouseY - topPos;
        for (int i = 0; i < BTN.length; i++) {
            int bx = x + BTN[i][0], by = y + BTN_Y, w = BTN[i][1];
            boolean on = i == 0 ? menu.running() : menu.overloadButton() || menu.heatBelow();
            int face = on ? (i == 0 ? VERDE : AMBAR) : 0xFFD5DADF;
            boolean hover = in(mx, my, BTN[i][0], BTN_Y, w, BTN_H);
            g.fill(bx, by, bx + w, by + BTN_H, BORDA);
            g.fill(bx + 1, by + 1, bx + w - 1, by + BTN_H - 1, hover ? mix(face, 0xFFFFFFFF, .25f) : face);
            g.fill(bx + 1, by + 1, bx + w - 1, by + 2, 0x60FFFFFF);
            g.fill(bx + 1, by + BTN_H - 2, bx + w - 1, by + BTN_H - 1, 0x30000000);
            g.fill(bx + 4, by + 6, bx + 8, by + 10, on ? 0xFFFFFFFF : BORDA);
        }
    }

    private void wearBar(GuiGraphics g, int x, int y, float life, ElectrochemMetal metal) {
        recess(g, x - 1, y - 1, 6, 18);
        int h = Math.round(16 * Mth.clamp(life, 0f, 1f));
        if (h > 0) {
            int c = life > .5f ? VERDE : life > .2f ? AMBAR : VERMELHO;
            g.fill(x, y + 16 - h, x + 4, y + 16, c);
            com.modtek.core.client.GuiFx.flow(g, x, y + 16 - h, x + 4, y + 16, c);
        }
        if (metal != ElectrochemMetal.NONE) g.fill(x + 6, y, x + 8, y + 16, 0xFF000000 | metal.color);   // cor do metal
    }

    /** Corte do tanque: banho com a cor da saturacao, 6 placas alternadas (encolhem com o desgaste) e bolhas. */
    private void tankView(GuiGraphics g, int x, int y) {
        recess(g, x, y, TW, TH);
        int ix = x + 2, iy = y + 2, iw = TW - 4, ih = TH - 4;
        g.fill(ix, iy, ix + iw, iy + 5, 0xFF8D96A0);                            // suporte de eletrodos
        g.fill(ix, iy + 4, ix + iw, iy + 5, 0xFF5E6670);
        float level = Mth.clamp(menu.bath() / (float) BATH_MAX, 0f, 1f);
        int lh = Math.round((ih - 8) * level), top = iy + ih - lh;
        int acid = acidColor(menu.saturation());
        if (lh > 0) {
            g.fill(ix, top, ix + iw, iy + ih, (acid & 0x00FFFFFF) | 0xC0000000);
            g.fill(ix, top, ix + iw, top + 1, mix(acid, 0xFFFFFFFF, .45f));
        }
        for (int i = 0; i < 6; i++) {                                           // placas penduradas
            boolean anode = i % 2 == 0;
            ElectrochemMetal m = anode ? menu.metalA() : menu.metalB();
            if (m == ElectrochemMetal.NONE) continue;
            float life = anode ? menu.lifeA() : menu.lifeB();
            int px = ix + 6 + i * 12, full = ih - 12, ph = Math.round(full * (0.3f + 0.7f * life));
            g.fill(px + 1, iy + 4, px + 3, iy + 8, 0xFFC89B54);                  // garra de latao
            g.fill(px, iy + 7, px + 4, iy + 7 + ph, 0xFF000000 | m.color);
            g.fill(px, iy + 7, px + 1, iy + 7 + ph, 0x50FFFFFF);
        }
        if (menu.generating() && lh > 4) {                                       // bolhas subindo
            long t = gameTick();
            int count = menu.overloadButton() || menu.heatBelow() ? 14 : 7;
            for (int k = 0; k < count; k++) {
                int seed = k * 7919;
                int span = Math.max(1, lh - 2);
                int by = iy + ih - 2 - (int) ((t * (1 + seed % 3) + seed) % span);
                int bx = ix + 3 + (seed / 3) % (iw - 6);
                g.fill(bx, by, bx + 2, by + 2, 0xB0FFFFFF);
            }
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

    static int mix(int a, int b, float t) {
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
        return Component.translatable("gui.modtek.electrochem." + key, args);
    }

    private static Component metalName(ElectrochemMetal m) {
        return tr("metal." + m.name().toLowerCase());
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        com.modtek.core.client.GuiFx.fit(g, font, title, 8, 6, imageWidth - 76, TINTA);
        Component fluid = tr("fluid." + menu.cleanKind());
        g.drawString(font, fluid, imageWidth - 8 - font.width(fluid), 6, TINTA_FRACA, false);

        small(g, tr("label.anode"), ElectrochemMenu.ANODE_X - 1, 21, TINTA, .55f);
        small(g, tr("label.cathode"), ElectrochemMenu.CATHODE_X - 1, 49, TINTA, .55f);
        small(g, tr("label.reserve"), ElectrochemMenu.RESERVE_X - 1, 21, TINTA, .55f);
        ElectrochemMetal.Pair pair = menu.pair();
        Component pairText = pair == ElectrochemMetal.Pair.NONE
                ? tr(menu.metalA() == ElectrochemMetal.NONE || menu.metalB() == ElectrochemMetal.NONE ? "pair.missing" : "pair.invalid")
                : tr("pair." + pair.name().toLowerCase(), pair.output);
        small(g, pairText, 9, 79, pair == ElectrochemMetal.Pair.NONE ? VERMELHO : TINTA_FRACA, .5f);

        int purity = Math.round((1f - menu.saturation()) * 100);
        g.fill(TX + 1, TY + 1, TX + TW - 1, TY + 9, 0xE0182026);                   // faixa escura: o texto nao briga com os eletrodos
        small(g, tr("purity", purity), TX + 4, TY + 3, purity >= 70 ? 0xFF8FF0D8 : purity >= 30 ? AMBAR_CLARO : VERMELHO, .55f);

        smallCentered(g, tr("label.clean"), CLEAN_X + BW / 2, 19, TINTA, .5f);
        smallCentered(g, tr("label.spent"), SPENT_X + BW / 2, 19, TINTA, .5f);
        smallCentered(g, Component.literal("FE"), EN_X + BW / 2, 19, TINTA, .55f);

        smallCentered(g, tr("label.gen"), 223, 19, TINTA, .55f);
        Component fe = Component.literal(String.valueOf(menu.output()));
        float s = menu.output() >= 1000 ? 1.0f : 1.3f;
        g.pose().pushPose();
        g.pose().translate(223 - font.width(fe) * s / 2f, 31, 0);
        g.pose().scale(s, s, 1f);
        g.drawString(font, fe, 0, 0, menu.generating() ? AMBAR : 0xFF8FA3AE, false);
        g.pose().popPose();
        smallCentered(g, Component.literal("FE/t"), 223, 44, 0xFF8FA3AE, .55f);
        if (menu.overloadButton() || menu.heatBelow()) smallCentered(g, Component.literal("x2"), 223, 54, AMBAR, .8f);
        Component out = menu.connected() ? Component.literal("→ " + menu.pushed()) : tr("no_cable");
        smallCentered(g, out, 223, 70, menu.connected() ? AMBAR_CLARO : VERMELHO, .5f);

        Component[] btn = {tr(menu.running() ? "btn.off" : "btn.on"),
                tr(menu.heatBelow() ? "btn.overload_heat" : "btn.overload",
                        Component.translatable(menu.overloadButton() || menu.heatBelow() ? "gui.modtek.on" : "gui.modtek.off"))};
        com.modtek.core.client.GuiFx.buttons(g, font, btn, BTN, BTN_Y + 4, 11, TINTA);

        Component status;
        int col;
        if (!menu.formed()) { status = tr("status.unformed"); col = VERMELHO; }
        else if (menu.bath() <= 0) { status = tr("status.no_acid"); col = TINTA_FRACA; }
        else if (menu.pair() == ElectrochemMetal.Pair.NONE) { status = tr("status.no_pair"); col = TINTA_FRACA; }
        else if (menu.saturated()) { status = tr("status.saturated"); col = VERMELHO; }
        else if (!menu.running()) { status = tr("status.stopped"); col = TINTA_FRACA; }
        else if (menu.spentFull()) { status = tr("status.spent_full"); col = 0xFFD07A10; }
        else if (menu.overloadButton() || menu.heatBelow()) { status = tr("status.overload"); col = 0xFFD07A10; }
        else { status = tr("status.generating"); col = 0xFF1C9A80; }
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
        if (in(mx, my, WEAR_X - 1, ElectrochemMenu.ANODE_Y - 1, 9, 18)) {
            tip = tr("tip.wear", metalName(menu.metalA()), Math.round(menu.lifeA() * 100));
        } else if (in(mx, my, WEAR_X - 1, ElectrochemMenu.CATHODE_Y - 1, 9, 18)) {
            tip = tr("tip.wear", metalName(menu.metalB()), Math.round(menu.lifeB() * 100));
        } else if (in(mx, my, TX, TY, TW, TH)) {
            tip = tr("tip.tank", menu.bath(), BATH_MAX, Math.round((1f - menu.saturation()) * 100));
        } else if (in(mx, my, CLEAN_X - 1, BY0 - 1, BW + 2, BY1 - BY0 + 2)) {
            tip = tr("tip.clean", menu.clean(), TANK_MAX);
        } else if (in(mx, my, SPENT_X - 1, BY0 - 1, BW + 2, BY1 - BY0 + 2)) {
            tip = tr("tip.spent", menu.spent(), TANK_MAX);
        } else if (in(mx, my, EN_X - 1, BY0 - 1, BW + 2, BY1 - BY0 + 2)) {
            tip = Component.translatable("gui.modtek.energy", menu.energy(), BUFFER);
        } else if (buttonAt(mx, my) >= 0) {
            tip = tr("tip.btn." + buttonAt(mx, my));
        } else if (in(mx, my, 8, 76, 64, 10)) {
            tip = tr("tip.pairs");
        } else if ((hoveredSlot == null || !hoveredSlot.hasItem()) && hoveredSlot != null && hoveredSlot.index < SLOTS) {
            tip = tr(hoveredSlot.index < SLOT_RESERVE_A ? "tip.slot_active" : "tip.slot_reserve");
        }
        if (tip != null) {
            g.renderTooltip(font, font.split(tip, 200), mouseX, mouseY);
        }
    }

    private static boolean in(int mx, int my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }
}
