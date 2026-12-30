package com.modtek.factory.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import com.modtek.core.ModNetwork;
import com.modtek.factory.WarehouseBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

/** O estoque do armazem: procurar, pegar (esquerdo: pilha; direito: um) e guardar a mochila. */
public class WarehouseScreen extends Screen {
    private static final int COLS = 11, ROWS = 6, CELL = 22, PW = COLS * CELL + 16, PH = ROWS * CELL + 66;
    private final BlockPos pos;
    private List<WarehouseBlockEntity.Entry> entries = new ArrayList<>();
    private int used, slots, scroll, ticks;
    private EditBox search;

    private WarehouseScreen(BlockPos pos) {
        super(Component.translatable("block.modtek.warehouse"));
        this.pos = pos;
    }

    public static void open(BlockPos pos) { Minecraft.getInstance().setScreen(new WarehouseScreen(pos)); }

    /** Chegou a contagem do servidor. */
    public static void receive(BlockPos pos, List<WarehouseBlockEntity.Entry> list, int used, int slots) {
        if (Minecraft.getInstance().screen instanceof WarehouseScreen s && s.pos.equals(pos)) {
            s.entries = list;
            s.used = used;
            s.slots = slots;
        }
    }

    private void send(int op, net.minecraft.world.item.ItemStack item, int amount) { ModNetwork.CHANNEL.sendToServer(new ModNetwork.WarehousePacket(pos, op, item, amount)); }

    private int px() { return (width - PW) / 2; }
    private int py() { return (height - PH) / 2; }

    @Override
    protected void init() {
        String old = search == null ? "" : search.getValue();
        search = addRenderableWidget(new EditBox(font, px() + 8, py() + 20, PW - 16, 14, Component.translatable("gui.modtek.warehouse.search")));
        search.setValue(old);
        search.setResponder(s -> scroll = 0);
        setInitialFocus(search);
        send(0, net.minecraft.world.item.ItemStack.EMPTY, 0);
    }

    @Override
    public void tick() {
        search.tick();
        if (++ticks % 10 == 0) send(0, net.minecraft.world.item.ItemStack.EMPTY, 0);
    }

    private List<WarehouseBlockEntity.Entry> shown() {
        String q = search.getValue().toLowerCase(Locale.ROOT).trim();
        return q.isEmpty() ? entries : entries.stream().filter(e -> e.item().getHoverName().getString().toLowerCase(Locale.ROOT).contains(q)).toList();
    }

    private static String count(int n) { return n < 1000 ? String.valueOf(n) : n < 10_000 ? String.format(Locale.ROOT, "%.1fk", n / 1000f) : n / 1000 + "k"; }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        renderBackground(g);
        int x = px(), y = py();
        g.fill(x, y, x + PW, y + PH, 0xF0181B22);
        g.fill(x, y, x + PW, y + 2, 0xFF35D6F0);
        g.drawString(font, title, x + 8, y + 8, 0xFFFFFF, false);
        String full = used + "/" + slots;
        g.drawString(font, full, x + PW - 8 - font.width(full), y + 8, 0x9AA4B4, false);
        List<WarehouseBlockEntity.Entry> list = shown();
        scroll = Math.max(0, Math.min(scroll, Math.max(0, (list.size() + COLS - 1) / COLS - ROWS)));
        WarehouseBlockEntity.Entry hot = null;
        for (int i = 0; i < COLS * ROWS; i++) {
            int cx = x + 8 + i % COLS * CELL, cy = y + 40 + i / COLS * CELL, at = scroll * COLS + i;
            boolean over = mx >= cx && my >= cy && mx < cx + CELL - 2 && my < cy + CELL - 2;
            g.fill(cx, cy, cx + CELL - 2, cy + CELL - 2, over ? 0xFF2C3446 : 0xFF20242E);
            if (at >= list.size()) continue;
            var e = list.get(at);
            g.renderItem(e.item(), cx + 2, cy + 2);
            g.renderItemDecorations(font, e.item(), cx + 2, cy + 2, count(e.count()));
            if (over) hot = e;
        }
        g.fill(x + 8, y + PH - 22, x + PW - 8, y + PH - 6, mx >= x + 8 && mx < x + PW - 8 && my >= y + PH - 22 && my < y + PH - 6 ? 0xFF2F7462 : 0xFF1C5046);
        g.drawCenteredString(font, Component.translatable("gui.modtek.warehouse.deposit"), width / 2, y + PH - 18, 0xFFFFFF);
        if (slots == 0) g.drawCenteredString(font, Component.translatable("gui.modtek.warehouse.empty"), width / 2, y + 90, 0xFF8A6A);
        super.render(g, mx, my, partial);
        if (hot != null) g.renderTooltip(font, Component.literal(hot.count() + "x ").append(hot.item().getHoverName()), mx, my);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        int x = px(), y = py();
        if (mx >= x + 8 && mx < x + PW - 8 && my >= y + PH - 22 && my < y + PH - 6) {
            send(2, net.minecraft.world.item.ItemStack.EMPTY, 0);
            return true;
        }
        List<WarehouseBlockEntity.Entry> list = shown();
        int col = (int) Math.floor((mx - x - 8) / CELL), row = (int) Math.floor((my - y - 40) / CELL), at = (scroll + row) * COLS + col;
        if (col >= 0 && col < COLS && row >= 0 && row < ROWS && at < list.size()) {
            send(1, list.get(at).item(), button == 1 ? 1 : 64);
            return true;
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double delta) {
        scroll -= (int) Math.signum(delta);
        return true;
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
