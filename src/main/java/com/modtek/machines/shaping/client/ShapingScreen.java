package com.modtek.machines.shaping.client;

import com.modtek.machines.shaping.ShapingKind;
import com.modtek.machines.shaping.ShapingMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.List;

import static com.modtek.machines.shaping.ShapingMachineBlockEntity.*;

/**
 * Painel CNC / Painel de Corte (paleta da Era 1, igual ao Painel de Inducao): materia-prima e ferramenta a
 * esquerda, os 6 perfis/gabaritos no meio (clique escolhe), peca e subproduto a direita; embaixo status,
 * consumo e progresso.
 */
@OnlyIn(Dist.CLIENT)
public class ShapingScreen extends AbstractContainerScreen<ShapingMenu> {
    private static final int GRAFITE = 0xFF2A1C1E, CORPO = 0xFF503936, CORPO_LUZ = 0xFF7A5A4C, CORPO_SOMBRA = 0xFF382629;
    private static final int LATAO = 0xFFC89B54, LATAO_SOMBRA = 0xFF8A6630, AMBAR = 0xFFFF9F1C, PAPEL = 0xFFF2E6CF;
    private static final int TEXTO_FRACO = 0xFFD6C6B4;
    private static final int BTN_X = 50, BTN_Y = 32, BTN_W = 38, BTN_H = 16, BTN_GAP = 2;
    private static final int ENERGY_X = 8, ENERGY_Y0 = 32, ENERGY_Y1 = 90, ENERGY_W = 8;
    private static final int MODE_Y = 87, MODE_W = 78, MODE_H = 10;
    private static final int BAR_X0 = 8, BAR_X1 = 168, PROG_Y = 110, BAR_H = 6;

    public ShapingScreen(ShapingMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        imageWidth = 176;
        imageHeight = 206;
        inventoryLabelY = 10_000;
    }

    private int[] button(int i) {
        return new int[]{BTN_X + (i % 2) * (BTN_W + BTN_GAP), BTN_Y + (i / 2) * (BTN_H + BTN_GAP)};
    }

    @Override
    protected void renderBg(GuiGraphics g, float pt, int mouseX, int mouseY) {
        int x = leftPos, y = topPos;
        com.modtek.core.client.GuiFrames.frame(g, x, y, imageWidth, imageHeight, com.modtek.core.client.GuiFrames.Family.MADEIRA);
        com.modtek.core.client.GuiFrames.art(g, x + imageWidth - 46, y + 6, menu.kind() == ShapingKind.HAMMER ? "hammer" : menu.kind() == ShapingKind.LATHE ? "lathe" : "cutter",
                menu.status() == WORKING || menu.status() == SLOW, com.modtek.core.client.GuiFrames.Family.MADEIRA);
        g.fill(x + 2, y + 28, x + imageWidth - 50, y + 29, CORPO_SOMBRA);
        for (int i = 0; i < SLOTS; i++) {
            int sx = x + ShapingMenu.SLOT_XY[i][0], sy = y + ShapingMenu.SLOT_XY[i][1];
            if (i == OUT) {
                g.fill(sx - 5, sy - 5, sx + 21, sy + 21, LATAO);
                g.fill(sx - 4, sy - 4, sx + 21, sy + 21, LATAO_SOMBRA);
                g.fill(sx - 4, sy - 4, sx + 20, sy + 20, CORPO_SOMBRA);
            }
            recess(g, sx - 1, sy - 1, 18, 18);
        }
        for (int row = 0; row < 4; row++)
            for (int col = 0; col < 9; col++)
                recess(g, x + 7 + col * 18, y + ShapingMenu.INV_Y + row * 18 + (row == 3 ? 4 : 0) - 1, 18, 18);

        // tubos de latao: entrada -> perfis -> saida
        g.fill(x + 44, y + 41, x + BTN_X, y + 43, LATAO);
        int bx1 = BTN_X + 2 * BTN_W + BTN_GAP;
        g.fill(x + bx1, y + 49, x + 133, y + 51, LATAO);

        // perfis (botoes)
        ShapingKind kind = menu.kind();
        for (int i = 0; i < kind.profiles.length; i++) {
            int[] b = button(i);
            boolean sel = i == menu.profile(), hover = in(mouseX - x, mouseY - y, b[0], b[1], BTN_W, BTN_H);
            g.fill(x + b[0], y + b[1], x + b[0] + BTN_W, y + b[1] + BTN_H, sel ? LATAO : hover ? CORPO_LUZ : GRAFITE);
            g.fill(x + b[0] + 1, y + b[1] + 1, x + b[0] + BTN_W - 1, y + b[1] + BTN_H - 1, sel ? 0xFF6B4E22 : CORPO_SOMBRA);
        }

        if (menu.kind() != com.modtek.machines.shaping.ShapingKind.HAMMER) {          // botao do modo de trabalho
            boolean hover = in(mouseX - x, mouseY - y, BTN_X, MODE_Y, MODE_W, MODE_H);
            g.fill(x + BTN_X, y + MODE_Y, x + BTN_X + MODE_W, y + MODE_Y + MODE_H, hover ? LATAO : GRAFITE);
            g.fill(x + BTN_X + 1, y + MODE_Y + 1, x + BTN_X + MODE_W - 1, y + MODE_Y + MODE_H - 1, CORPO_SOMBRA);
        }

        // bateria
        recess(g, x + ENERGY_X - 1, y + ENERGY_Y0 - 1, ENERGY_W + 2, ENERGY_Y1 - ENERGY_Y0 + 2);
        int h = Math.round((ENERGY_Y1 - ENERGY_Y0) * Math.min(1f, menu.energy() / (float) CAPACITY));
        if (h > 0) {
            g.fill(x + ENERGY_X, y + ENERGY_Y1 - h, x + ENERGY_X + ENERGY_W, y + ENERGY_Y1, AMBAR);
            com.modtek.core.client.GuiFx.flow(g, x + ENERGY_X, y + ENERGY_Y1 - h, x + ENERGY_X + ENERGY_W, y + ENERGY_Y1, AMBAR);
            g.fill(x + ENERGY_X, y + ENERGY_Y1 - h, x + ENERGY_X + 2, y + ENERGY_Y1, 0xFFFFC46B);
        }

        // progresso em segmentos ambar
        recess(g, x + BAR_X0 - 1, y + PROG_Y - 1, BAR_X1 - BAR_X0 + 2, BAR_H + 2);
        int segs = Math.round(menu.progress() * 40);
        for (int i = 0; i < segs; i++) g.fill(x + BAR_X0 + i * 4, y + PROG_Y, x + BAR_X0 + i * 4 + 3, y + PROG_Y + BAR_H, AMBAR);
        int st = menu.status();                                               // engrenagem rodando na ponta do progresso
        com.modtek.core.client.GuiFx.gear(g, x + BAR_X0 + 3 + Math.round(menu.progress() * (BAR_X1 - BAR_X0 - 6)), y + PROG_Y + BAR_H / 2,
                menu.progress(), st == WORKING || st == SLOW, LATAO, LATAO_SOMBRA);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        ShapingKind kind = menu.kind();
        com.modtek.core.client.GuiFx.clip(g, font, title, 8, 7, imageWidth - 60, PAPEL);
        Component power = Component.translatable("gui.modtek.shaping.power", kind.idealFe, kind.minFe);
        com.modtek.core.client.GuiFx.fit(g, font, power, 8, 18, imageWidth - 60, TEXTO_FRACO);
        for (int i = 0; i < kind.profiles.length; i++) {
            int[] b = button(i);
            Component name = Component.translatable("gui.modtek.profile." + kind.id + "." + kind.profiles[i]);
            float s = Math.min(1f, (BTN_W - 4) / (float) font.width(name));
            g.pose().pushPose();
            g.pose().translate(b[0] + BTN_W / 2f, b[1] + (BTN_H - 8 * s) / 2f + 1, 0);
            g.pose().scale(s, s, 1);
            g.drawString(font, name, -font.width(name) / 2, 0, i == menu.profile() ? PAPEL : TEXTO_FRACO, false);
            g.pose().popPose();
        }
        if (kind != com.modtek.machines.shaping.ShapingKind.HAMMER) {
            Component label = Component.translatable("gui.modtek.shaping.mode." + menu.mode());
            float s = Math.min(1f, (MODE_W - 4) / (float) font.width(label));
            g.pose().pushPose();
            g.pose().translate(BTN_X + MODE_W / 2f, MODE_Y + (MODE_H - 8 * s) / 2f + 0.5f, 0);
            g.pose().scale(s, s, 1);
            g.drawString(font, label, -font.width(label) / 2, 0, menu.mode() == NORMAL ? TEXTO_FRACO : AMBAR, false);
            g.pose().popPose();
        }
        int st = menu.status();
        int color = st == WORKING ? AMBAR : st == SLOW ? 0xFFFFC46B : st == IDLE ? TEXTO_FRACO : 0xFFFF6B4A;
        com.modtek.core.client.GuiFx.fit(g, font, Component.translatable("gui.modtek.shaping.status." + st), 8, 98, 160, color);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        ShapingKind kind = menu.kind();
        if (kind != ShapingKind.HAMMER && in((int) mx - leftPos, (int) my - topPos, BTN_X, MODE_Y, MODE_W, MODE_H)
                && minecraft != null && minecraft.gameMode != null) {
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, MODE_BUTTON);
            minecraft.getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(
                    net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK, 1f));
            return true;
        }
        for (int i = 0; i < kind.profiles.length; i++) {
            int[] b = button(i);
            if (in((int) mx - leftPos, (int) my - topPos, b[0], b[1], BTN_W, BTN_H) && minecraft != null && minecraft.gameMode != null) {
                minecraft.gameMode.handleInventoryButtonClick(menu.containerId, i);
                minecraft.getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(
                        net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK, 1f));
                return true;
            }
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float pt) {
        renderBackground(g);
        super.render(g, mouseX, mouseY, pt);
        renderTooltip(g, mouseX, mouseY);
        int mx = mouseX - leftPos, my = mouseY - topPos;
        if (menu.kind() != ShapingKind.HAMMER && in(mx, my, BTN_X, MODE_Y, MODE_W, MODE_H)) {
            g.renderTooltip(font, font.split(Component.translatable("gui.modtek.shaping.mode_tip." + menu.mode()), 160), mouseX, mouseY);
        }
        if (in(mx, my, ENERGY_X - 1, ENERGY_Y0 - 1, ENERGY_W + 2, ENERGY_Y1 - ENERGY_Y0 + 2)) {
            g.renderTooltip(font, Component.translatable("gui.modtek.energy", menu.energy(), CAPACITY), mouseX, mouseY);
        } else if (hoveredSlot != null && !hoveredSlot.hasItem() && hoveredSlot.index < SLOTS) {
            g.renderComponentTooltip(font, List.of(Component.translatable("gui.modtek.shaping.slot." + menu.kind().id + "." + hoveredSlot.index)), mouseX, mouseY);
        }
    }

    private static void recess(GuiGraphics g, int x, int y, int w, int h) {
        g.fill(x, y, x + w, y + h, CORPO_LUZ);
        g.fill(x, y, x + w - 1, y + h - 1, GRAFITE);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, CORPO_SOMBRA);
    }

    private static boolean in(int mx, int my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }
}
