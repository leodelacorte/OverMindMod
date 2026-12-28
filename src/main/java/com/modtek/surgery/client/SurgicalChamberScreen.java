package com.modtek.surgery.client;

import static com.modtek.datacenter.client.Era3Gui.*;

import com.modtek.surgery.ImplantItem;
import com.modtek.surgery.ImplantType;
import com.modtek.surgery.PlayerImplants;
import com.modtek.surgery.SurgicalChamberBlockEntity;
import com.modtek.surgery.SurgicalChamberMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.ArrayList;
import java.util.List;

/**
 * Painel da Camara Cirurgica (Fase 4): a esquerda os 8 chips (instalado / no inventario / faltando, nivel e carga
 * neural); a direita o chip escolhido com cada requisito do Data-Center marcado (✔/✘), precisao e risco estimados e
 * o botao INSTALAR/REMOVER; embaixo a carga neural do jogador e o progresso da cirurgia por etapa.
 */
@OnlyIn(Dist.CLIENT)
public class SurgicalChamberScreen extends AbstractContainerScreen<SurgicalChamberMenu> {
    private static final int ROW = 19, LIST_X = 8, LIST_Y = 34, LIST_W = 140, RX = 156, RW = 136;
    private static final int BTN_X = RX + 4, BTN_Y = 162, BTN_W = RW - 8, BTN_H = 14;
    private int selected = 0;

    public SurgicalChamberScreen(SurgicalChamberMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        imageWidth = 300;
        imageHeight = 210;
    }

    private Player player() {
        return minecraft == null ? null : minecraft.player;
    }

    private boolean hasChipItem(ImplantType t) {
        Player p = player();
        if (p == null) return false;
        if (p.isCreative()) return true;
        for (ItemStack s : p.getInventory().items) if (s.getItem() instanceof ImplantItem it && it.type == t) return true;
        return false;
    }

    /** Requisitos do chip escolhido: texto + atendido. */
    private List<Object[]> checks(ImplantType t, boolean remove) {
        Player p = player();
        List<Object[]> l = new ArrayList<>();
        int load = p == null ? 0 : PlayerImplants.load(p);
        l.add(new Object[]{Component.translatable("surgery.modtek.req.formed"), menu.formed()});
        l.add(new Object[]{Component.translatable("surgery.modtek.req.inside"), menu.inside()});
        l.add(new Object[]{Component.translatable("surgery.modtek.req.ai"), menu.aiOk()});
        if (remove) {
            l.add(new Object[]{Component.translatable("surgery.modtek.req.energy", menu.energy(), t.fe / 4), menu.energy() >= t.fe / 4});
            return l;
        }
        l.add(new Object[]{Component.translatable("surgery.modtek.req.cpu", menu.cpu(), t.cpu), menu.cpu() >= t.cpu});
        l.add(new Object[]{Component.translatable("surgery.modtek.req.coolers", menu.coolers(), t.coolers), menu.coolers() >= t.coolers});
        l.add(new Object[]{Component.translatable("surgery.modtek.req.temp", Math.round(menu.maxTemp()), Math.round(t.maxTemp)), menu.maxTemp() <= t.maxTemp});
        l.add(new Object[]{Component.translatable("surgery.modtek.req.energy", menu.energy(), t.fe), menu.energy() >= t.fe / 4});
        l.add(new Object[]{Component.translatable("surgery.modtek.req.load", load, t.load, ImplantType.MAX_LOAD), load + t.load <= ImplantType.MAX_LOAD});
        l.add(new Object[]{Component.translatable("surgery.modtek.req.chip"), hasChipItem(t)});
        return l;
    }

    @Override
    protected void renderBg(GuiGraphics g, float pt, int mouseX, int mouseY) {
        int x = leftPos, y = topPos, mx = mouseX - x, my = mouseY - y;
        panel(g, x, y, imageWidth, imageHeight, com.modtek.core.client.GuiFrames.Family.CLINICA);
        led(g, x + 6, y + 15, imageWidth - 12);
        hbar(g, x + 150, y + 20, 142, 6, menu.energy() / (float) SurgicalChamberBlockEntity.CAPACITY, CIANO);
        Player p = player();
        ImplantType[] all = ImplantType.values();
        for (int i = 0; i < all.length; i++) {
            int ry = y + LIST_Y + i * ROW;
            boolean has = p != null && PlayerImplants.has(p, all[i]);
            boolean item = hasChipItem(all[i]);
            boolean hover = in(mx, my, LIST_X, LIST_Y + i * ROW, LIST_W, ROW - 2);
            screen(g, x + LIST_X, ry, LIST_W, ROW - 2);
            if (i == selected || hover) g.fill(x + LIST_X + 1, ry + 1, x + LIST_X + LIST_W - 1, ry + ROW - 3, i == selected ? GRADE : 0xFF122028);
            g.fill(x + LIST_X + 1, ry + 1, x + LIST_X + 3, ry + ROW - 3, has ? VERDE : item ? CIANO : CIANO_ESCURO);
            g.renderItem(new ItemStack(SurgicalChamberMenu.implantItem(all[i])), x + LIST_X + 5, ry + 1);
            for (int k = 0; k < all[i].load; k++) g.fill(x + LIST_X + LIST_W - 8 - k * 5, ry + 12, x + LIST_X + LIST_W - 5 - k * 5, ry + 15,
                    all[i].pillar() ? AMBAR : CIANO_CLARO);
        }
        // painel do chip escolhido
        screen(g, x + RX, y + LIST_Y, RW, 150);
        ImplantType t = all[selected];
        boolean remove = p != null && PlayerImplants.has(p, t);
        boolean ok = menu.stage() == SurgicalChamberBlockEntity.IDLE && checks(t, remove).stream().allMatch(c -> (boolean) c[1]);
        button(g, x + BTN_X, y + BTN_Y, BTN_W, BTN_H, ok, in(mx, my, BTN_X, BTN_Y, BTN_W, BTN_H), remove ? AMBAR : VERDE);
        // carga neural (8 segmentos) e progresso
        int load = p == null ? 0 : PlayerImplants.load(p);
        for (int k = 0; k < ImplantType.MAX_LOAD; k++) {
            int sx = x + 8 + k * 17;
            g.fill(sx, y + 199, sx + 15, y + 204, k < load ? (k >= 6 ? AMBAR : CIANO) : GRAFITE_SOMBRA);
        }
        hbar(g, x + 150, y + 199, 142, 5, menu.stage() == 0 ? 0 : menu.progress(), menu.paused() ? AMBAR : VERDE);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        g.drawString(font, title, 8, 5, TEXTO, false);
        text(g, font, Component.literal(menu.energy() + " / " + SurgicalChamberBlockEntity.CAPACITY + " FE"), 150, 28, CIANO_CLARO, .48f);
        Player p = player();
        ImplantType[] all = ImplantType.values();
        for (int i = 0; i < all.length; i++) {
            int ry = LIST_Y + i * ROW;
            boolean has = p != null && PlayerImplants.has(p, all[i]);
            text(g, font, all[i].displayName(), LIST_X + 24, ry + 3, has ? VERDE : TEXTO, .5f);
            Component sub = has ? Component.translatable("surgery.modtek.installed_calib", PlayerImplants.calibration(p, all[i]))
                    : hasChipItem(all[i]) ? Component.translatable("surgery.modtek.in_inventory") : Component.translatable("surgery.modtek.tier", all[i].tier);
            text(g, font, sub, LIST_X + 24, ry + 11, has ? CIANO_CLARO : FRACO, .42f);
        }
        ImplantType t = all[selected];
        boolean remove = p != null && PlayerImplants.has(p, t);
        int y = LIST_Y + 4;
        text(g, font, t.displayName(), RX + 4, y, t.pillar() ? AMBAR : CIANO_CLARO, .58f);
        y += 9;
        for (FormattedCharSequence line : font.split(t.shortDesc(), (int) ((RW - 8) / .44f))) {
            g.pose().pushPose();
            g.pose().translate(RX + 4, y, 0);
            g.pose().scale(com.modtek.core.client.GuiFx.crisp(.44f), com.modtek.core.client.GuiFx.crisp(.44f), 1f);
            g.drawString(font, line, 0, 0, FRACO, false);
            g.pose().popPose();
            y += 5;
        }
        y += 3;
        for (Object[] c : checks(t, remove)) {
            boolean good = (boolean) c[1];
            text(g, font, Component.literal(good ? "✔ " : "✘ ").append((Component) c[0]), RX + 4, y, good ? VERDE : VERMELHO, .46f);
            y += 7;
        }
        if (!remove) {
            float prec = SurgicalChamberBlockEntity.precision(t, new SurgicalChamberBlockEntity.Report(menu.aiOk(), menu.cpu(), menu.coolers(), menu.maxTemp()));
            y += 2;
            text(g, font, Component.translatable("surgery.modtek.estimate", Math.round(prec * 100), Math.round((1 - prec) * 35),
                    Math.round(60 + 40 * prec)), RX + 4, y, TEXTO, .44f);
        }
        centered(g, font, Component.translatable(remove ? "surgery.modtek.btn_remove" : "surgery.modtek.btn_install"), BTN_X + BTN_W / 2, BTN_Y + 4, TEXTO, .5f);
        int load = p == null ? 0 : PlayerImplants.load(p);
        text(g, font, Component.translatable("surgery.modtek.neural_load", load, ImplantType.MAX_LOAD), 8, 191, TEXTO, .46f);
        int st = menu.stage();
        Component stage = st == 0 ? Component.translatable("surgery.modtek.stage.0")
                : Component.translatable("surgery.modtek.stage." + st).append(menu.operating() >= 0
                ? Component.literal(" · ").append(all[menu.operating()].displayName()) : Component.empty())
                .append(menu.paused() ? Component.translatable("surgery.modtek.stage.paused") : Component.empty());
        text(g, font, stage, 150, 191, st == 0 ? FRACO : menu.paused() ? AMBAR : VERDE, .46f);
    }

    @Override
    public boolean mouseClicked(double mxd, double myd, int button) {
        int mx = (int) mxd - leftPos, my = (int) myd - topPos;
        if (button == 0 && minecraft != null && minecraft.gameMode != null) {
            for (int i = 0; i < ImplantType.values().length; i++) {
                if (in(mx, my, LIST_X, LIST_Y + i * ROW, LIST_W, ROW - 2)) {
                    selected = i;
                    return true;
                }
            }
            if (in(mx, my, BTN_X, BTN_Y, BTN_W, BTN_H)) {
                ImplantType t = ImplantType.values()[selected];
                boolean remove = player() != null && PlayerImplants.has(player(), t);
                minecraft.gameMode.handleInventoryButtonClick(menu.containerId, (remove ? SurgicalChamberMenu.REMOVE : 0) + t.ordinal());
                return true;
            }
        }
        return super.mouseClicked(mxd, myd, button);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float pt) {
        renderBackground(g);
        super.render(g, mouseX, mouseY, pt);
        int mx = mouseX - leftPos, my = mouseY - topPos;
        for (int i = 0; i < ImplantType.values().length; i++) {
            if (in(mx, my, LIST_X + 4, LIST_Y + i * ROW, 18, 18)) {
                g.renderTooltip(font, new ItemStack(SurgicalChamberMenu.implantItem(ImplantType.values()[i])), mouseX, mouseY);
            }
        }
    }
}
