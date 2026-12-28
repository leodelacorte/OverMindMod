package com.modtek.machines.wind.client;

import static com.modtek.machines.wind.WindTurbineBlockEntity.*;
import static com.modtek.machines.wind.WindTurbineMenu.*;

import java.util.ArrayList;
import java.util.List;

import com.modtek.machines.wind.AxialBearingItem;
import com.modtek.machines.wind.WindTurbineMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/**
 * Tela da Turbina Eolica Vertical (Darrieus), 3 colunas acima do inventario:
 * ESQUERDA = aerodinamica (radar de fluxo 5x5, clima, altitude, vento e obstrucao);
 * CENTRO = mancal e seguranca (relogio de carga/sobregiro, slot do rolamento com integridade, slot de graxa);
 * DIREITA = eletrica (capacitor de 12 segmentos, telemetria de saida e os 3 controles).
 */
@OnlyIn(Dist.CLIENT)
public class WindTurbineScreen extends AbstractContainerScreen<WindTurbineMenu> {
    private static final int GRAFITE = 0xFF2A1C1E, CORPO = 0xFF503936, CORPO_LUZ = 0xFF7A5A4C, SOMBRA = 0xFF382629;
    private static final int LATAO = 0xFFC89B54, LATAO_SOMBRA = 0xFF8A6630, AMBAR = 0xFFFF9F1C, AMBAR_ESCURO = 0xFF7A4A14;
    private static final int PAPEL = 0xFFF2E6CF, FRACO = 0xFFD6C6B4, VERDE = 0xFF6BCB5A, VERMELHO = 0xFFFF5A3C;
    private static final int ACO = 0xFF9AA3AD, CHUVA = 0xFF7FB0E0, APAGADO = 0xFF5C6169;

    // radar
    private static final int RADAR_X = 8, RADAR_Y = 23, CELL = 9, CELL_STEP = 10;
    private static final int ICON_X = 61, ICON_Y = 23, ICON_STEP = 12;
    // relogio de carga
    private static final int DIAL_X = 108, DIAL_Y = 36, DIAL_R = 13;
    // capacitor e controles
    private static final int CAP_X = 146, CAP_Y = 20, SEGMENTS = 12, SEG_STEP = 5;
    private static final int BTN_X = 144, BTN_W = 62, BTN_Y = 84, BTN_H = 9, BTN_STEP = 10;

    public WindTurbineScreen(WindTurbineMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        imageWidth = 212;
        imageHeight = 200;
        inventoryLabelY = 10_000;
    }

    private long gameTick() {
        return minecraft != null && minecraft.level != null ? minecraft.level.getGameTime() : 0;
    }

    // ------------------------------------------------------------------ fundo
    @Override
    protected void renderBg(GuiGraphics g, float pt, int mouseX, int mouseY) {
        int x = leftPos, y = topPos;
        com.modtek.core.client.GuiFrames.frame(g, x, y, imageWidth, imageHeight, com.modtek.core.client.GuiFrames.Family.MADEIRA);
        g.fill(x + 3, y + 15, x + imageWidth - 3, y + 16, SOMBRA);
        g.fill(x + 74, y + 17, x + 75, y + 114, SOMBRA);
        g.fill(x + 141, y + 17, x + 142, y + 114, SOMBRA);
        g.fill(x + 3, y + 115, x + imageWidth - 3, y + 116, SOMBRA);

        statusLed(g, x + 7, y + 5);
        radar(g, x, y);
        weatherIcons(g, x, y);
        dial(g, x + DIAL_X, y + DIAL_Y);

        // slots do mancal
        recess(g, x + BEARING_X - 1, y + SLOT_Y - 1, 18, 18);
        g.fill(x + BEARING_X - 2, y + SLOT_Y - 2, x + BEARING_X + 18, y + SLOT_Y - 1, LATAO);     // borda de latao
        g.fill(x + BEARING_X - 2, y + SLOT_Y - 1, x + BEARING_X - 1, y + SLOT_Y + 17, LATAO);
        recess(g, x + LUBE_X - 1, y + SLOT_Y - 1, 18, 18);
        ItemStack bearing = menu.bearing();
        g.fill(x + BEARING_X, y + SLOT_Y + 18, x + BEARING_X + 16, y + SLOT_Y + 20, GRAFITE);
        if (bearing.getItem() instanceof AxialBearingItem) {
            float integ = AxialBearingItem.integrity(bearing);
            int col = integ > .5f ? VERDE : integ > .2f ? AMBAR : VERMELHO;
            g.fill(x + BEARING_X, y + SLOT_Y + 18, x + BEARING_X + Math.max(1, Math.round(16 * integ)), y + SLOT_Y + 20, col);
        }
        g.fill(x + LUBE_X, y + SLOT_Y + 18, x + LUBE_X + 16, y + SLOT_Y + 20, GRAFITE);
        int lw = Math.round(16 * menu.lube() / (float) LUBE_MAX);
        if (lw > 0) {
            g.fill(x + LUBE_X, y + SLOT_Y + 18, x + LUBE_X + lw, y + SLOT_Y + 20, 0xFFC08A3A);
            com.modtek.core.client.GuiFx.flow(g, x + LUBE_X, y + SLOT_Y + 18, x + LUBE_X + lw, y + SLOT_Y + 20, 0xFFC08A3A);
        }

        capacitor(g, x + CAP_X, y + CAP_Y);
        for (int i = 0; i < 3; i++) {
            int by = y + BTN_Y + i * BTN_STEP;
            g.fill(x + BTN_X, by, x + BTN_X + BTN_W, by + BTN_H, LATAO_SOMBRA);
            g.fill(x + BTN_X + 1, by + 1, x + BTN_X + BTN_W - 1, by + BTN_H - 1, SOMBRA);
            g.fill(x + BTN_X + 2, by + 2, x + BTN_X + 7, by + 7, buttonLed(i));
        }

        for (int row = 0; row < 4; row++) {
            for (int col = 0; col < 9; col++) {
                recess(g, x + INV_X - 1 + col * 18, y + INV_Y - 1 + row * 18 + (row == 3 ? 4 : 0), 18, 18);
            }
        }
    }

    private int buttonLed(int i) {
        return switch (i) {
            case 0 -> menu.brake() ? VERMELHO : 0xFF3E6B35;
            case 1 -> menu.autoBrake() ? VERDE : APAGADO;
            default -> menu.redstoneMode() == RS_IGNORE ? APAGADO : menu.redstonePowered() ? 0xFFFF3020 : 0xFF6A1E16;
        };
    }

    /** Ambar fixo = gerando; ambar piscando = sobregiro; cinza = parado. */
    private void statusLed(GuiGraphics g, int x, int y) {
        boolean blink = (gameTick() / 3) % 2 == 0;
        int c = menu.overspeed() ? (blink ? AMBAR : AMBAR_ESCURO) : menu.output() > 0.5f ? AMBAR : APAGADO;
        g.fill(x - 1, y - 1, x + 6, y + 6, LATAO_SOMBRA);
        g.fill(x, y, x + 5, y + 5, c);
        g.fill(x + 1, y + 1, x + 2, y + 2, 0x80FFFFFF);
    }

    private void radar(GuiGraphics g, int x, int y) {
        int rx = x + RADAR_X, ry = y + RADAR_Y;
        recess(g, rx - 2, ry - 2, 5 * CELL_STEP + 3, 5 * CELL_STEP + 3);
        int blocked = menu.blockedMask(), turb = menu.turbulenceMask();
        for (int bit = 0; bit < 25; bit++) {
            int cx = rx + (bit % 5) * CELL_STEP, cy = ry + (bit / 5) * CELL_STEP;
            boolean b = (blocked & (1 << bit)) != 0;
            int col = b ? (innerCell(bit) ? 0xFFB0402A : 0xFF9A5A1C) : 0xFF23262B;
            g.fill(cx, cy, cx + CELL, cy + CELL, col);
            if (!b) g.fill(cx, cy, cx + CELL, cy + 1, 0xFF2C3036);
            if (bit == 12) {                                                   // a propria Darrieus no centro
                g.fill(cx + 4, cy + 1, cx + 5, cy + 8, ACO);
                g.fill(cx + 2, cy + 2, cx + 3, cy + 7, FRACO);
                g.fill(cx + 6, cy + 2, cx + 7, cy + 7, FRACO);
                g.fill(cx + 3, cy + 4, cx + 6, cy + 5, LATAO);
            }
            if ((turb & (1 << bit)) != 0) spiral(g, cx, cy);
        }
        // seta do norte
        g.fill(rx + 24, ry - 6, rx + 25, ry - 3, PAPEL);
        g.fill(rx + 23, ry - 5, rx + 26, ry - 4, PAPEL);
        if (!menu.skyOpen()) {
            g.fill(rx - 1, ry - 1, rx + 5 * CELL_STEP, ry + 5 * CELL_STEP, 0xD0101214);
        }
    }

    /** Espiral dupla (turbulencia de turbina vizinha). */
    private static void spiral(GuiGraphics g, int cx, int cy) {
        int c = 0xFFB8D8F0;
        int[][] px = {{2, 2}, {3, 1}, {5, 1}, {6, 2}, {6, 4}, {5, 4}, {4, 3}, {3, 5}, {2, 6}, {3, 7}, {5, 7}, {6, 6}, {4, 5}};
        for (int[] p : px) g.fill(cx + p[0], cy + p[1], cx + p[0] + 1, cy + p[1] + 1, c);
    }

    private void weatherIcons(GuiGraphics g, int x, int y) {
        int w = menu.weather();
        boolean sky = menu.skyOpen();
        for (int i = 0; i < 3; i++) {
            int ix = x + ICON_X, iy = y + ICON_Y + i * ICON_STEP;
            boolean on = i == 0 ? sky : w == i && sky;
            recess(g, ix - 1, iy - 1, 12, 12);
            int a = on ? 0xFF : 0x55;
            switch (i) {
                case 0 -> {                                                    // ceu aberto (sol)
                    g.fill(ix + 3, iy + 3, ix + 7, iy + 7, alpha(AMBAR, a));
                    g.fill(ix + 4, iy + 1, ix + 6, iy + 2, alpha(AMBAR, a));
                    g.fill(ix + 4, iy + 8, ix + 6, iy + 9, alpha(AMBAR, a));
                    g.fill(ix + 1, iy + 4, ix + 2, iy + 6, alpha(AMBAR, a));
                    g.fill(ix + 8, iy + 4, ix + 9, iy + 6, alpha(AMBAR, a));
                }
                case 1 -> {                                                    // chuva
                    g.fill(ix + 1, iy + 2, ix + 9, iy + 5, alpha(FRACO, a));
                    g.fill(ix + 2, iy + 6, ix + 3, iy + 8, alpha(CHUVA, a));
                    g.fill(ix + 5, iy + 6, ix + 6, iy + 9, alpha(CHUVA, a));
                    g.fill(ix + 7, iy + 6, ix + 8, iy + 8, alpha(CHUVA, a));
                }
                default -> {                                                   // tempestade
                    g.fill(ix + 1, iy + 1, ix + 9, iy + 4, alpha(APAGADO + 0x101010, a));
                    g.fill(ix + 5, iy + 4, ix + 7, iy + 6, alpha(0xFFFFE060, a));
                    g.fill(ix + 4, iy + 6, ix + 6, iy + 7, alpha(0xFFFFE060, a));
                    g.fill(ix + 3, iy + 7, ix + 5, iy + 9, alpha(0xFFFFE060, a));
                }
            }
        }
        // turbulencia
        int ix = x + ICON_X, iy = y + ICON_Y + 3 * ICON_STEP;
        recess(g, ix - 1, iy - 1, 12, 12);
        if (menu.neighbours() > 0) spiral(g, ix + 1, iy + 1);
    }

    private static int alpha(int c, int a) {
        return (a << 24) | (c & 0xFFFFFF);
    }

    /** Relogio de carga: aco (seguro), ambar (potencia maxima) e vermelho (dano ao rolamento). */
    private void dial(GuiGraphics g, int cx, int cy) {
        for (int dy = -DIAL_R - 1; dy <= DIAL_R + 1; dy++) {
            for (int dx = -DIAL_R - 1; dx <= DIAL_R + 1; dx++) {
                double r = Math.sqrt(dx * dx + dy * dy);
                if (r <= DIAL_R + 1.2) {
                    int c = r > DIAL_R + .2 ? LATAO_SOMBRA : r > DIAL_R - .8 ? LATAO : 0xFF1E2024;
                    g.fill(cx + dx, cy + dy, cx + dx + 1, cy + dy + 1, c);
                }
            }
        }
        for (int deg = -120; deg <= 120; deg += 2) {
            float f = (deg + 120) / 240f;
            int c = f < 0.6f ? ACO : f < 0.85f ? AMBAR : VERMELHO;
            double rad = Math.toRadians(deg);
            for (double r = DIAL_R - 4; r <= DIAL_R - 2; r += .7) {
                int px = cx + (int) Math.round(Math.sin(rad) * r), py = cy - (int) Math.round(Math.cos(rad) * r);
                g.fill(px, py, px + 1, py + 1, c);
            }
        }
        float load = menu.load();
        if (menu.overspeed() && !menu.autoBraking()) load += (float) (Math.random() - .5) * .04f;
        double rad = Math.toRadians(-120 + 240 * Mth.clamp(load, 0f, 1.03f));
        int needle = menu.overspeed() ? VERMELHO : PAPEL;
        for (double r = 0; r <= DIAL_R - 3; r += .5) {
            int px = cx + (int) Math.round(Math.sin(rad) * r), py = cy - (int) Math.round(Math.cos(rad) * r);
            g.fill(px, py, px + 1, py + 1, needle);
        }
        g.fill(cx - 1, cy - 1, cx + 2, cy + 2, LATAO);
    }

    /** Coluna do capacitor: 12 segmentos em ambar quente (0 / 16.000 FE). */
    private void capacitor(GuiGraphics g, int x, int y) {
        recess(g, x - 2, y - 2, 12, SEGMENTS * SEG_STEP + 3);
        float fill = menu.energy() / (float) CAPACITY * SEGMENTS;
        for (int i = 0; i < SEGMENTS; i++) {
            int sy = y + (SEGMENTS - 1 - i) * SEG_STEP;
            float f = Mth.clamp(fill - i, 0f, 1f);
            int c = f >= 1f ? AMBAR : f > 0f ? AMBAR_ESCURO : 0xFF26292E;
            g.fill(x, sy, x + 8, sy + SEG_STEP - 1, c);
            if (f >= 1f) g.fill(x, sy, x + 2, sy + SEG_STEP - 1, 0xFFFFC46B);
        }
        int full = (int) Math.ceil(fill);                                     // barra viva por cima dos segmentos cheios
        if (full > 0) com.modtek.core.client.GuiFx.flow(g, x, y + (SEGMENTS - full) * SEG_STEP, x + 8, y + SEGMENTS * SEG_STEP - 1, AMBAR);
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

    private static String f1(float v) {
        return String.format("%.1f", v);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        com.modtek.core.client.GuiFx.fit(g, font, title, 16, 5, imageWidth - 84, PAPEL);
        Component alt = Component.literal("Y=" + menu.altitude() + " • " + f1(menu.altitudeFactor()) + "x");
        small(g, alt, Math.round(imageWidth - 8 - font.width(alt) * .7f), 6, LATAO, .7f);

        // ---- esquerda: aerodinamica
        small(g, Component.literal("N"), RADAR_X + 27, RADAR_Y - 7, PAPEL, .5f);
        if (!menu.skyOpen()) {
            smallCentered(g, Component.translatable("gui.modtek.wind.sky_blocked"), RADAR_X + 24, RADAR_Y + 18, VERMELHO, .55f);
            smallCentered(g, Component.literal("0 FE/t"), RADAR_X + 24, RADAR_Y + 26, VERMELHO, .55f);
        }
        int ly = 77;
        int obs = menu.obstruction();
        Component[] lines = {
                Component.translatable("gui.modtek.wind.speed", f1(menu.windSpeed())),
                Component.translatable("gui.modtek.wind.obstruction", obs),
                Component.translatable("gui.modtek.wind.weather." + menu.weather()),
                Component.translatable("gui.modtek.wind.neighbours", menu.neighbours())};
        int[] colors = {PAPEL, obs == 0 ? VERDE : obs < 40 ? AMBAR : VERMELHO, menu.weather() == WEATHER_STORM ? AMBAR : FRACO,
                menu.neighbours() > 0 ? AMBAR : FRACO};
        for (int i = 0; i < lines.length; i++) {
            small(g, lines[i], 8, ly + i * 9, colors[i], .6f);
        }

        // ---- centro: mancal e seguranca
        smallCentered(g, Component.translatable("gui.modtek.wind.zone_bearing"), DIAL_X, 17, LATAO, .5f);
        smallCentered(g, Component.translatable("gui.modtek.wind.bearing_slot"), BEARING_X + 8, SLOT_Y + 22, FRACO, .5f);
        smallCentered(g, Component.translatable("gui.modtek.wind.lube_slot"), LUBE_X + 8, SLOT_Y + 22, FRACO, .5f);
        ItemStack bearing = menu.bearing();
        Component tierLine = bearing.getItem() instanceof AxialBearingItem b
                ? Component.translatable("gui.modtek.wind.tier", b.tier(), String.format("%.2f", b.efficiency()))
                : Component.translatable("gui.modtek.wind.no_bearing");
        smallCentered(g, tierLine, DIAL_X, 83, bearing.isEmpty() ? VERMELHO : PAPEL, .55f);
        smallCentered(g, Component.translatable("gui.modtek.wind.lube", menu.lube(), LUBE_MAX), DIAL_X, 91, FRACO, .55f);
        Component warn = null;
        int warnCol = VERMELHO;
        if (menu.jammed()) warn = Component.translatable("gui.modtek.wind.jammed");
        else if (menu.overspeed() && menu.autoBraking()) { warn = Component.translatable("gui.modtek.wind.auto_braking"); warnCol = AMBAR; }
        else if (menu.overspeed()) warn = Component.translatable("gui.modtek.wind.overspeed");
        else if (menu.brake()) { warn = Component.translatable("gui.modtek.wind.braked"); warnCol = FRACO; }
        else if (menu.redstoneMode() != RS_IGNORE && menu.output() <= 0 && menu.redstonePowered() == (menu.redstoneMode() == RS_LOCK)) {
            warn = Component.translatable("gui.modtek.wind.rs_locked");
            warnCol = FRACO;
        }
        if (warn != null && (warnCol != VERMELHO || (gameTick() / 8) % 2 == 0)) {
            smallCentered(g, warn, DIAL_X, 101, warnCol, .55f);
        }

        // ---- direita: eletrica
        int tx = CAP_X + 12;
        small(g, Component.translatable("gui.modtek.wind.generation"), tx, 21, FRACO, .5f);
        small(g, Component.literal("+" + f1(menu.output())), tx, 28, AMBAR, .85f);
        small(g, Component.literal("FE/t"), tx, 37, AMBAR, .5f);
        Component ceil = menu.ceiling() < 0 ? Component.translatable("gui.modtek.wind.ceiling_inf")
                : Component.translatable("gui.modtek.wind.ceiling", menu.ceiling());
        small(g, ceil, tx, 46, FRACO, .5f);
        small(g, Component.translatable("gui.modtek.wind.out_label"), tx, 58, FRACO, .5f);
        Component out = menu.connected() ? Component.translatable("gui.modtek.wind.out", menu.pushed())
                : Component.translatable("gui.modtek.wind.no_cable");
        small(g, out, tx, 65, menu.connected() ? AMBAR : VERMELHO, .55f);

        Component[] btn = {
                Component.translatable("gui.modtek.wind.btn_brake",
                        Component.translatable(menu.brake() ? "gui.modtek.wind.locked" : "gui.modtek.wind.released")),
                Component.translatable("gui.modtek.wind.btn_auto",
                        Component.translatable(menu.autoBrake() ? "gui.modtek.wind.safe" : "gui.modtek.off")),
                Component.translatable("gui.modtek.wind.btn_rs", Component.translatable("gui.modtek.wind.rs." + menu.redstoneMode()))};
        for (int i = 0; i < 3; i++) {
            small(g, btn[i], BTN_X + 9, BTN_Y + 2 + i * BTN_STEP, PAPEL, .5f);
        }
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
        for (int i = 0; i < 3; i++) {
            if (in(mx, my, BTN_X, BTN_Y + i * BTN_STEP, BTN_W, BTN_H)) return i;
        }
        return -1;
    }

    private final com.modtek.core.client.GuiFx.EnergyGraph graph = new com.modtek.core.client.GuiFx.EnergyGraph();

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float pt) {
        graph.sample(menu.energy() / (float) CAPACITY);
        renderBackground(g);
        super.render(g, mouseX, mouseY, pt);
        renderTooltip(g, mouseX, mouseY);
        int mx = mouseX - leftPos, my = mouseY - topPos;
        List<Component> tip = tooltipAt(mx, my);
        if (in(mx, my, CAP_X - 2, CAP_Y - 2, 12, SEGMENTS * SEG_STEP + 3)) graph.draw(g, font, mouseX, mouseY, width);
        if (!tip.isEmpty()) {
            g.renderComponentTooltip(font, tip, mouseX, mouseY);
        }
    }

    private List<Component> tooltipAt(int mx, int my) {
        List<Component> tip = new ArrayList<>();
        if (hoveredSlot != null && hoveredSlot.index == SLOT_BEARING) {
            if (menu.spinning() && hoveredSlot.hasItem()) tip.add(Component.translatable("gui.modtek.wind.brake_first"));
            else if (!hoveredSlot.hasItem()) tip.add(Component.translatable("gui.modtek.wind.bearing_hint"));
            return tip;
        }
        if (hoveredSlot != null && hoveredSlot.index == SLOT_LUBE && !hoveredSlot.hasItem()) {
            tip.add(Component.translatable("gui.modtek.wind.lube_hint"));
            return tip;
        }
        if (in(mx, my, RADAR_X, RADAR_Y, 5 * CELL_STEP, 5 * CELL_STEP)) {
            if (!menu.skyOpen()) {
                tip.add(Component.translatable("gui.modtek.wind.sky_blocked_tip"));
                return tip;
            }
            int bit = (my - RADAR_Y) / CELL_STEP * 5 + (mx - RADAR_X) / CELL_STEP;
            Component dir = Component.translatable("gui.modtek.dir." + direction(bit));
            if (bit == 12) tip.add(Component.translatable("gui.modtek.wind.radar_self"));
            else if ((menu.blockedMask() & (1 << bit)) != 0)
                tip.add(Component.translatable("gui.modtek.wind.radar_blocked", dir, innerCell(bit) ? 10 : 5));
            else tip.add(Component.translatable("gui.modtek.wind.radar_free", dir));
            if ((menu.turbulenceMask() & (1 << bit)) != 0) tip.add(Component.translatable("gui.modtek.wind.radar_turbulence"));
            return tip;
        }
        for (int i = 0; i < 4; i++) {
            if (in(mx, my, ICON_X - 1, ICON_Y - 1 + i * ICON_STEP, 12, 12)) {
                tip.add(Component.translatable("gui.modtek.wind.icon." + i));
                return tip;
            }
        }
        if (in(mx, my, DIAL_X - DIAL_R, DIAL_Y - DIAL_R, DIAL_R * 2 + 1, DIAL_R * 2 + 1)) {
            tip.add(Component.translatable("gui.modtek.wind.dial", Math.round(menu.load() / 0.85f * 100)));
            return tip;
        }
        if (in(mx, my, CAP_X - 2, CAP_Y - 2, 12, SEGMENTS * SEG_STEP + 3)) {
            tip.add(Component.translatable("gui.modtek.energy", menu.energy(), CAPACITY));
            tip.add(Component.translatable("gui.modtek.wind.raw_vs_limited", f1(menu.rawOutput()), f1(menu.output())));
            tip.add(Component.translatable("gui.modtek.wind.delivered", menu.pushed()));
            return tip;
        }
        int b = buttonAt(mx, my);
        if (b >= 0) tip.add(Component.translatable("gui.modtek.wind.btn_tip." + b));
        if (in(mx, my, 6, 4, 8, 8)) tip.add(Component.translatable("gui.modtek.wind.led"));
        return tip;
    }

    private static String direction(int bit) {
        int dx = bit % 5 - 2, dz = bit / 5 - 2;
        return (dz < 0 ? "n" : dz > 0 ? "s" : "") + (dx > 0 ? "e" : dx < 0 ? "w" : "");
    }

    private static boolean in(int mx, int my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }
}
