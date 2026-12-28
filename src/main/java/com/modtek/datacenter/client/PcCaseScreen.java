package com.modtek.datacenter.client;

import static com.modtek.datacenter.client.Era3Gui.*;

import com.modtek.datacenter.PcCaseBlockEntity;
import com.modtek.datacenter.PcCaseMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/** Montagem do Gabinete (Era 3): baias com icones fantasmas, o que falta para ligar, consumo e energia. */
@OnlyIn(Dist.CLIENT)
public class PcCaseScreen extends AbstractContainerScreen<PcCaseMenu> {
    private static final String[] LABELS = {"mb", "cpu", "cooler", "ram", "ram", "gpu", "drive", "psu"};
    private static final int EX = 156, EY0 = 22, EY1 = 70;

    public PcCaseScreen(PcCaseMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        imageWidth = 176;
        imageHeight = 180;
        inventoryLabelY = PcCaseMenu.INV_Y - 10;
    }

    @Override
    protected void renderBg(GuiGraphics g, float pt, int mouseX, int mouseY) {
        int x = leftPos, y = topPos;
        panel(g, x, y, imageWidth, imageHeight);
        led(g, x + 6, y + 15, imageWidth - 12);
        led(g, x + 6, y + 84, imageWidth - 12);
        for (int i = 0; i < PcCaseBlockEntity.SLOTS; i++) {
            int[] p = PcCaseMenu.POS[i];
            slot(g, x + p[0], y + p[1], menu.getSlot(i).getItem().isEmpty(), ghost(PcCaseBlockEntity.slotType(i)));
        }
        vbar(g, x + EX, y + EY0, y + EY1, 8, menu.energy() / (float) PcCaseBlockEntity.CAPACITY, AMBAR);
        g.fill(x + 10, y + 26, x + 14, y + 30, menu.powered() ? CIANO : 0xFF3A2020);           // botao power
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        g.drawString(font, title, 8, 6, TEXTO, false);
        for (int i = 0; i < PcCaseBlockEntity.SLOTS; i++) {
            if (i == 4) continue;
            int[] p = PcCaseMenu.POS[i];
            text(g, font, Component.translatable("gui.modtek.pc.slot." + LABELS[i]), p[0] - 1, p[1] - 7, FRACO, .45f);
        }
        centered(g, font, Component.literal("FE"), EX + 4, 15, TEXTO, .5f);
        Component status;
        int col;
        if (menu.powered()) {
            status = Component.translatable("gui.modtek.pc.on", menu.draw());
            col = CIANO_CLARO;
        } else if (!menu.complete()) {
            StringBuilder sb = new StringBuilder();
            String[] keys = {"mb", "cpu", "cooler", "ram", "drive", "psu"};
            for (int b = 0; b < keys.length; b++) {
                if ((menu.missing() & (1 << b)) != 0) {
                    if (sb.length() > 0) sb.append(", ");
                    sb.append(Component.translatable("gui.modtek.pc.slot." + keys[b]).getString());
                }
            }
            status = Component.translatable("gui.modtek.pc.missing", sb.toString());
            col = AMBAR;
        } else {
            status = Component.translatable("gui.modtek.pc.no_power", menu.draw());
            col = VERMELHO;
        }
        text(g, font, status, 10, 74, col, .5f);
        if (menu.deskSources() > 0) text(g, font, Component.translatable("gui.modtek.pc.desk_power"), 126, 74, FRACO, .45f);
        g.drawString(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, TEXTO, false);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float pt) {
        renderBackground(g);
        super.render(g, mouseX, mouseY, pt);
        renderTooltip(g, mouseX, mouseY);
        int mx = mouseX - leftPos, my = mouseY - topPos;
        if (in(mx, my, EX - 1, EY0 - 1, 10, EY1 - EY0 + 2)) {
            g.renderTooltip(font, Component.translatable("gui.modtek.energy", menu.energy(), PcCaseBlockEntity.CAPACITY), mouseX, mouseY);
        } else if (hoveredSlot != null && !hoveredSlot.hasItem() && hoveredSlot.index < PcCaseBlockEntity.SLOTS) {
            g.renderTooltip(font, font.split(Component.translatable("gui.modtek.slot."
                    + PcCaseBlockEntity.slotType(hoveredSlot.index).name().toLowerCase()), 180), mouseX, mouseY);
        }
    }
}
