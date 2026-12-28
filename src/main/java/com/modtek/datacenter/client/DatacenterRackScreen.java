package com.modtek.datacenter.client;

import static com.modtek.datacenter.client.Era3Gui.*;

import com.modtek.datacenter.DatacenterRackBlockEntity;
import com.modtek.datacenter.DatacenterRackMenu;
import com.modtek.datacenter.HardwarePart;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/** Tela do Rack (Era 3): baias com icones fantasmas, temperatura, energia e o hardware somado. */
@OnlyIn(Dist.CLIENT)
public class DatacenterRackScreen extends AbstractContainerScreen<DatacenterRackMenu> {
    private static final int TX = 104, EX = 118, BY0 = 22, BY1 = 92, SX = 134;

    public DatacenterRackScreen(DatacenterRackMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        imageWidth = 208;
        imageHeight = 200;
        inventoryLabelX = DatacenterRackMenu.INV_X;
        inventoryLabelY = DatacenterRackMenu.INV_Y - 10;
    }

    @Override
    protected void renderBg(GuiGraphics g, float pt, int mouseX, int mouseY) {
        int x = leftPos, y = topPos;
        panel(g, x, y, imageWidth, imageHeight);
        led(g, x + 6, y + 15, imageWidth - 12);
        led(g, x + 6, y + 104, imageWidth - 12);
        for (int i = 0; i < DatacenterRackBlockEntity.SLOTS; i++) {
            int[] p = DatacenterRackMenu.POS[i];
            slot(g, x + p[0], y + p[1], menu.getSlot(i).getItem().isEmpty(), ghost(DatacenterRackBlockEntity.slotType(i)));
        }
        float t = menu.temperature();
        vbar(g, x + TX, y + BY0, y + BY1, 8, (t - 20f) / 90f, t >= 95 ? VERMELHO : t >= 70 ? AMBAR : CIANO);
        int tripY = y + BY1 - Math.round((BY1 - BY0) * (95f - 20f) / 90f);
        g.fill(x + TX - 1, tripY, x + TX + 9, tripY + 1, VERMELHO);
        vbar(g, x + EX, y + BY0, y + BY1, 8, menu.energy() / (float) DatacenterRackBlockEntity.CAPACITY, AMBAR);
        screen(g, x + SX, y + BY0 - 1, 66, BY1 - BY0 + 2);
        boolean blink = minecraft != null && minecraft.level != null && minecraft.level.getGameTime() / 6 % 2 == 0;
        int led = menu.overheated() ? (blink ? VERMELHO : 0xFF5A1A16) : menu.running() ? CIANO : 0xFF2E3640;
        g.fill(x + SX + 58, y + BY0 + 3, x + SX + 62, y + BY0 + 7, led);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        g.drawString(font, title, 8, 6, TEXTO, false);
        text(g, font, Component.translatable("gui.modtek.rack.mb"), 13, 17, FRACO, .45f);
        text(g, font, Component.translatable("gui.modtek.rack.cpu"), 40, 17, FRACO, .45f);
        text(g, font, Component.translatable("gui.modtek.rack.ram"), 13, 43, FRACO, .45f);
        text(g, font, Component.translatable("gui.modtek.rack.gpu"), 13, 69, FRACO, .45f);
        text(g, font, Component.translatable("gui.modtek.rack.drive"), 58, 69, FRACO, .45f);
        centered(g, font, Component.literal("°C"), TX + 4, 15, TEXTO, .5f);
        centered(g, font, Component.literal("FE"), EX + 4, 15, TEXTO, .5f);
        centered(g, font, Component.literal(Math.round(menu.temperature()) + "°"), TX + 4, 95, TEXTO, .5f);

        int sx = SX + 4, yy = BY0 + 3;
        Component status = Component.translatable(menu.overheated() ? "gui.modtek.rack.status.hot"
                : menu.running() ? (menu.training() ? "gui.modtek.rack.status.training" : "gui.modtek.rack.status.on")
                : menu.hasMinimum() ? "gui.modtek.rack.status.no_power" : "gui.modtek.rack.status.empty");
        text(g, font, status, sx, yy, menu.overheated() ? VERMELHO : menu.running() ? CIANO_CLARO : AMBAR, .5f);
        String[] lines = {
                "RAM  " + HardwarePart.gb(menu.ram()),
                "VRAM " + HardwarePart.gb(menu.vram()),
                "DISK " + HardwarePart.gb(menu.storage()),
                "CPU  " + menu.cpu() + " pts",
                "-" + (menu.running() ? menu.draw() : menu.rawDraw()) + " FE/t",
                "COOL x" + menu.coolers()};
        for (int i = 0; i < lines.length; i++) {
            text(g, font, Component.literal(lines[i]), sx, yy + 10 + i * 9, i == 4 ? AMBAR : i == 5 ? CIANO : TEXTO, .55f);
        }
        g.drawString(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, TEXTO, false);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float pt) {
        renderBackground(g);
        super.render(g, mouseX, mouseY, pt);
        renderTooltip(g, mouseX, mouseY);
        int mx = mouseX - leftPos, my = mouseY - topPos;
        Component tip = null;
        if (in(mx, my, TX - 1, BY0 - 1, 10, BY1 - BY0 + 2)) {
            tip = Component.translatable("gui.modtek.rack.tip.temp", String.format("%.1f", menu.temperature()));
        } else if (in(mx, my, EX - 1, BY0 - 1, 10, BY1 - BY0 + 2)) {
            tip = Component.translatable("gui.modtek.energy", menu.energy(), DatacenterRackBlockEntity.CAPACITY);
        } else if (in(mx, my, SX, BY0, 66, BY1 - BY0)) {
            tip = Component.translatable("gui.modtek.rack.tip.stats");
        } else if (hoveredSlot != null && !hoveredSlot.hasItem() && hoveredSlot.index < DatacenterRackBlockEntity.SLOTS) {
            tip = Component.translatable("gui.modtek.slot." + DatacenterRackBlockEntity.slotType(hoveredSlot.index).name().toLowerCase());
        }
        if (tip != null) g.renderTooltip(font, font.split(tip, 200), mouseX, mouseY);
    }
}
