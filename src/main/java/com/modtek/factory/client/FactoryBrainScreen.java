package com.modtek.factory.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import com.modtek.factory.FactoryBrainBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;

/** O que a fabrica ja aprendeu: um item por linha, com o nivel e quanto falta para o proximo. So le o bloco. */
public class FactoryBrainScreen extends Screen {
    private static final int PW = 216, ROW = 22, ROWS = 6, TOP = 48, PH = TOP + ROWS * ROW + 8;
    private static final int[] TONE = {0xFF6A7284, 0xFF45D4FF, 0xFF7C8CFF, 0xFFA86BFF, 0xFFF0E2FF};

    private final BlockPos pos;
    private int scroll;

    private FactoryBrainScreen(BlockPos pos) {
        super(Component.translatable("block.modtek.factory_brain"));
        this.pos = pos;
    }

    public static void open(BlockPos pos) { Minecraft.getInstance().setScreen(new FactoryBrainScreen(pos)); }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        renderBackground(g);
        if (minecraft == null || minecraft.level == null || !(minecraft.level.getBlockEntity(pos) instanceof FactoryBrainBlockEntity be)) {
            onClose();
            return;
        }
        int x = (width - PW) / 2, y = (height - PH) / 2;
        g.fill(x, y, x + PW, y + PH, 0xF0191A26);
        g.fill(x, y, x + PW, y + 2, be.on() ? 0xFFA86BFF : 0xFFFF3B3B);
        g.drawString(font, title, x + 8, y + 8, 0xFFFFFF, false);
        Component fe = Component.translatable("gui.modtek.brain.energy", be.stored());
        g.drawString(font, fe, x + PW - 8 - font.width(fe), y + 8, 0x9AA4B4, false);
        if (be.on()) {
            g.drawString(font, Component.translatable("gui.modtek.brain.linked", be.linked()), x + 8, y + 21, 0xC9B4FF, false);
            Component haste = Component.translatable("gui.modtek.brain.haste", be.haste());
            g.drawString(font, haste, x + PW - 8 - font.width(haste), y + 21, 0x9AA4B4, false);
            g.drawString(font, Component.translatable("gui.modtek.brain.memory", be.thinking(), be.slots()), x + 8, y + 32, 0x9AA4B4, false);
            for (int i = 0; i < be.slots(); i++)                                        // uma luz por vaga da memoria
                g.fill(x + PW - 14 - i * 8, y + 34, x + PW - 8 - i * 8, y + 38, be.slots() - 1 - i < be.thinking() ? 0xFFA86BFF : 0xFF33364A);
        } else g.drawString(font, Component.translatable("gui.modtek.brain.off"), x + 8, y + 26, 0xFF7A6A, false);

        List<Map.Entry<ResourceLocation, Integer>> list = be.known();
        scroll = Math.max(0, Math.min(scroll, list.size() - ROWS));
        if (list.isEmpty()) {
            int ty = y + TOP + 40;
            for (var l : font.split(Component.translatable("gui.modtek.brain.empty"), PW - 32)) {
                g.drawString(font, l, x + (PW - font.width(l)) / 2, ty, 0x9AA4B4, false);
                ty += 10;
            }
        }
        List<Component> tip = null;
        for (int i = 0; i < ROWS && scroll + i < list.size(); i++) {
            var e = list.get(scroll + i);
            Item item = ForgeRegistries.ITEMS.getValue(e.getKey());
            if (item == null) continue;
            int points = e.getValue(), l = FactoryBrainBlockEntity.levelOf(points), ry = y + TOP + i * ROW;
            boolean active = be.on() && be.thinking(e.getKey()), over = mx >= x + 8 && mx < x + PW - 12 && my >= ry && my < ry + ROW - 2;
            g.fill(x + 8, ry, x + PW - 12, ry + ROW - 2, over ? 0xFF33364A : 0xFF262837);
            if (active) g.fill(x + 8, ry, x + 10, ry + ROW - 2, 0xFFA86BFF);
            g.renderItem(new ItemStack(item), x + 13, ry + 2);
            Component level = FactoryBrainBlockEntity.levelName(l);
            int lw = font.width(level);
            g.drawString(font, font.plainSubstrByWidth(item.getDescription().getString(), PW - 62 - lw), x + 34, ry + 3, 0xE6E9F0, false);
            g.drawString(font, level, x + PW - 17 - lw, ry + 3, TONE[l], false);
            int bx = x + 34, bw = PW - 51;
            g.fill(bx, ry + 14, bx + bw, ry + 17, 0xFF15151F);
            g.fill(bx, ry + 14, bx + Math.round(bw * FactoryBrainBlockEntity.progress(points)), ry + 17, TONE[l]);
            if (over) {
                tip = new ArrayList<>();
                tip.add(item.getDescription());
                tip.add(Component.translatable("gui.modtek.brain.times", points / FactoryBrainBlockEntity.POINT));
                tip.add(Component.translatable("gui.modtek.brain.bonus", Math.round(FactoryBrainBlockEntity.speed(l) * 100), Math.round(FactoryBrainBlockEntity.energy(l) * 100)));
                if (l < FactoryBrainBlockEntity.MASTER) tip.add(Component.translatable("gui.modtek.brain.next", FactoryBrainBlockEntity.times(l + 1)));
                tip.add(Component.translatable(active ? "gui.modtek.brain.active" : "gui.modtek.brain.idle"));
            }
        }
        if (list.size() > ROWS) {                                                       // barra de rolagem
            int h = ROWS * ROW - 2, bar = Math.max(10, h * ROWS / list.size()), by = y + TOP + (h - bar) * scroll / (list.size() - ROWS);
            g.fill(x + PW - 8, y + TOP, x + PW - 5, y + TOP + h, 0xFF15151F);
            g.fill(x + PW - 8, by, x + PW - 5, by + bar, 0xFFA86BFF);
        }
        super.render(g, mx, my, partial);
        if (tip != null) g.renderComponentTooltip(font, tip, mx, my);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double delta) {
        scroll -= (int) Math.signum(delta);
        return true;
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
