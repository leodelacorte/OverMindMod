package com.modtek.core.machine.client;

import com.modtek.core.energy.EnergyCubeBlockEntity;
import com.modtek.core.client.GuiFrames;
import com.modtek.core.machine.UpgradeItem;
import com.modtek.core.machine.UtilityMachine;
import com.modtek.core.machine.UtilityMenu;
import com.modtek.datacenter.client.Era3Gui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import static com.modtek.core.machine.UtilityMenu.GRID_X;
import static com.modtek.core.machine.UtilityMenu.GRID_Y;

/** Tela unica das maquinas utilitarias: energia, motivo de parada, inventario, tanques, modulos, redstone e lados. */
@OnlyIn(Dist.CLIENT)
public class UtilityScreen extends AbstractContainerScreen<UtilityMenu> {
    private static final int BTN_Y = 102, BTN_H = 13, RED_W = 62, MODE_X = 92, MODE_W = 46, SIDE_X = 142, SIDE_W = 11;
    private static final int[] SIDE_COLOR = {0xFF8A97A4, 0xFF35D6F0, 0xFFFFB347, 0xFF3A2026};

    public UtilityScreen(UtilityMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        family = GuiFrames.of(menu.be.id);
        imageWidth = 218;
        imageHeight = 208;
        inventoryLabelY = 10_000;
    }

    private final GuiFrames.Family family;

    private static final int ART_X = 170, ART_Y = 7;

    private void slot(GuiGraphics g, int x, int y) {
        GuiFrames.recess(g, x - 1, y - 1, 18, 18, family);
    }

    private void bar(GuiGraphics g, int x, int y0, int y1, int w, float fill) {
        GuiFrames.recess(g, x - 1, y0 - 1, w + 2, y1 - y0 + 2, family);
        int h = Math.round((y1 - y0) * Math.max(0f, Math.min(1f, fill)));
        g.fill(x, y1 - h, x + w, y1, 0xFFFF9F1C);
        com.modtek.core.client.GuiFx.flow(g, x, y1 - h, x + w, y1, 0xFFFF9F1C);
        g.fill(x, y1 - h, x + 2, y1, 0xFFFFC46B);
    }

    private void button(GuiGraphics g, int x, int y, int w, boolean on, boolean hover) {
        GuiFrames.button(g, x, y, w, BTN_H, on, hover, family);
    }

    private static String key(Enum<?> e) {
        return e.name().toLowerCase(Locale.ROOT);
    }

    @Override
    protected void renderBg(GuiGraphics g, float pt, int mouseX, int mouseY) {
        int x = leftPos, y = topPos, mx = mouseX - x, my = mouseY - y;
        GuiFrames.frame(g, x, y, imageWidth, imageHeight, family);
        GuiFrames.art(g, x + ART_X, y + ART_Y, menu.be.id, menu.status() == UtilityMachine.Status.WORKING, family);
        bar(g, x + 10, y + GRID_Y, y + GRID_Y + 54, 8, menu.energy() / (float) menu.be.capacity());
        for (Slot s : menu.slots) slot(g, x + s.x, y + s.y);
        for (int i = 0; i < menu.be.tanks(); i++) {
            Era3Gui.hbar(g, x + GRID_X, y + tankY(i), 160, 8, menu.tank(i) / (float) menu.be.tankCapacity(), i == 0 ? 0xFF3F7BE0 : Era3Gui.VERDE);
        }
        button(g, x + GRID_X, y + BTN_Y, RED_W, menu.redstone() != 0, hit(mx, my, GRID_X, RED_W));
        if (menu.be.modes() > 1) button(g, x + MODE_X, y + BTN_Y, MODE_W, true, hit(mx, my, MODE_X, MODE_W));
        for (int i = 0; i < 6; i++) {
            int bx = SIDE_X + i * (SIDE_W + 1);
            button(g, x + bx, y + BTN_Y, SIDE_W, false, hit(mx, my, bx, SIDE_W));
            g.fill(x + bx + 1, y + BTN_Y + BTN_H - 3, x + bx + SIDE_W - 1, y + BTN_Y + BTN_H - 1, SIDE_COLOR[Math.floorMod(menu.side(i), 4)]);
        }
    }

    private int tankY(int i) {
        return GRID_Y + (menu.be.slots() > 0 ? 24 : 4) + i * 14;
    }

    private static boolean hit(int mx, int my, int x, int w) {
        return Era3Gui.in(mx, my, x, BTN_Y, w, BTN_H);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        com.modtek.core.client.GuiFx.clip(g, font, title, 10, 8, 154, family == GuiFrames.Family.MADEIRA || family == GuiFrames.Family.TIJOLO ? 0xFFF2E6CF : Era3Gui.CIANO_CLARO);
        UtilityMachine.Status st = menu.status();
        int color = st == UtilityMachine.Status.WORKING ? Era3Gui.VERDE : st == UtilityMachine.Status.IDLE ? Era3Gui.FRACO : Era3Gui.AMBAR;
        Component status = Component.translatable("gui.modtek.machine.status." + key(st), menu.statusItem().getDescription());
        fit(g, status, 10, 20, 154, color);
        if (menu.be.hasInfo()) fit(g, Component.translatable("gui.modtek.machine.info." + menu.be.id, menu.info(0), menu.info(1)), 10, 30, 198, Era3Gui.TEXTO);
        redstoneIcon(g, menu.redstone(), GRID_X + 2, BTN_Y + 2);
        fit(g, Component.translatable("gui.modtek.machine.redstone." + menu.redstone()), GRID_X + 12, BTN_Y + 3, RED_W - 14, Era3Gui.TEXTO);
        if (menu.be.modes() > 1) {
            fit(g, Component.translatable("gui.modtek.machine.mode." + menu.be.id + "." + menu.mode()), MODE_X + 3, BTN_Y + 3, MODE_W - 6, Era3Gui.TEXTO);
        }
        for (int i = 0; i < 6; i++) {
            Era3Gui.centered(g, font, Component.translatable("gui.modtek.machine.side." + Direction.values()[i].getSerializedName() + ".short"),
                    SIDE_X + i * (SIDE_W + 1) + SIDE_W / 2 + 1, BTN_Y + 3, Era3Gui.TEXTO, 0.75f);
        }
    }

    /** Icone do modo de redstone (8 px): po cinza = ignora, tocha acesa = liga com sinal, tocha riscada = para com sinal. */
    private static void redstoneIcon(GuiGraphics g, int mode, int x, int y) {
        var item = mode == 0 ? net.minecraft.world.item.Items.GUNPOWDER : net.minecraft.world.item.Items.REDSTONE_TORCH;
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(0.5f, 0.5f, 1f);
        g.renderItem(new net.minecraft.world.item.ItemStack(item), 0, 0);
        g.pose().popPose();
        if (mode == 2) {
            g.pose().pushPose();
            g.pose().translate(0, 0, 200);                                    // risco por cima do item
            for (int k = 0; k < 8; k++) g.fill(x + k, y + 7 - k, x + k + 1, y + 8 - k, 0xFFFF5A4A);
            g.pose().popPose();
        }
    }

    private void fit(GuiGraphics g, Component c, int x, int y, int w, int color) {
        Era3Gui.text(g, font, c, x, y, color, Math.min(1f, w / (float) Math.max(1, font.width(c))));
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        int x = (int) mx - leftPos, y = (int) my - topPos, press = -1;
        if (hit(x, y, GRID_X, RED_W)) press = 0;
        else if (menu.be.modes() > 1 && hit(x, y, MODE_X, MODE_W)) press = 1;
        for (int i = 0; i < 6; i++) if (hit(x, y, SIDE_X + i * (SIDE_W + 1), SIDE_W)) press = 10 + i;
        if (press >= 0 && minecraft != null && minecraft.gameMode != null) {
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, press);
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1f));
            return true;
        }
        return super.mouseClicked(mx, my, button);
    }

    private final com.modtek.core.client.GuiFx.EnergyGraph graph = new com.modtek.core.client.GuiFx.EnergyGraph();

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float pt) {
        graph.sample(menu.energy() / (float) Math.max(1, menu.be.capacity()));
        renderBackground(g);
        super.render(g, mouseX, mouseY, pt);
        renderTooltip(g, mouseX, mouseY);
        int mx = mouseX - leftPos, my = mouseY - topPos;
        List<Component> tip = new ArrayList<>();
        if (Era3Gui.in(mx, my, 9, GRID_Y - 1, 10, 56)) {
            tip.add(Component.literal(EnergyCubeBlockEntity.formatFe(menu.energy()) + " / " + EnergyCubeBlockEntity.formatFe(menu.be.capacity())));
            if (menu.boost() > 100) tip.add(Component.translatable("gui.modtek.machine.boost", menu.boost() - 100));
        }
        for (int i = 0; i < menu.be.tanks(); i++) {
            if (Era3Gui.in(mx, my, GRID_X, tankY(i), 160, 8)) {
                tip.add(Component.translatable("gui.modtek.machine.tank." + menu.be.id + "." + i, menu.tank(i), menu.be.tankCapacity()));
            }
        }
        for (int i = 0; i < 6; i++) {
            if (hit(mx, my, SIDE_X + i * (SIDE_W + 1), SIDE_W)) {
                tip.add(Component.translatable("gui.modtek.machine.side." + Direction.values()[i].getSerializedName()));
                tip.add(Component.translatable("gui.modtek.machine.sidemode." + Math.floorMod(menu.side(i), 4)));
            }
        }
        if (hoveredSlot != null && !hoveredSlot.hasItem()) {
            int up = hoveredSlot.index - menu.be.slots();
            if (up >= 0 && up < UpgradeItem.Type.values().length) {
                UpgradeItem.Type t = UpgradeItem.Type.values()[up];
                tip.add(Component.translatable("item.modtek." + key(t) + "_upgrade"));
                if (!menu.be.accepts(t)) tip.add(Component.translatable("gui.modtek.machine.upgrade_no"));
            }
        }
        if (Era3Gui.in(mx, my, 9, GRID_Y - 1, 10, 56)) graph.draw(g, font, mouseX, mouseY, width);   // carga nos ultimos 30 s
        for (int i = 0; i < 6; i++) {
            if (hit(mx, my, SIDE_X + i * (SIDE_W + 1), SIDE_W)) {                                   // mapa dos 6 lados
                int[] cols = new int[6];
                String[] let = new String[6];
                for (int d = 0; d < 6; d++) {
                    cols[d] = SIDE_COLOR[Math.floorMod(menu.side(d), 4)];
                    let[d] = Component.translatable("gui.modtek.machine.side." + Direction.values()[d].getSerializedName() + ".short").getString();
                }
                com.modtek.core.client.GuiFx.sideNet(g, font, mouseX, mouseY, width, cols, let, i);
            }
        }
        if (!tip.isEmpty()) g.renderComponentTooltip(font, tip, mouseX, mouseY);
    }
}
