package com.modtek.ai.client;

import static com.modtek.datacenter.client.Era3Gui.*;

import com.modtek.ai.AiTerminalMenu;
import com.modtek.ai.AiVersion;
import com.modtek.datacenter.HardwarePart;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.lwjgl.glfw.GLFW;

/** Console do Terminal de IA: a aba Cluster (maquinas, modelos e botoes da IA) e a aba Site ({@link SiteEditor}). */
@OnlyIn(Dist.CLIENT)
public class AiTerminalScreen extends AbstractContainerScreen<AiTerminalMenu> {
    private static final int W_CLUSTER = 280, H_CLUSTER = 190;

    private static final int TOP_TAB_Y = 18, TOP_TAB_H = 14;
    private static final int CLUSTER_BTN_Y = 164, CLUSTER_BTN_H = 16;
    private static final int[][] CLUSTER_BTN = {{8, 64}, {75, 64}, {142, 64}, {209, 63}};

    private int mainTab = 0; // 0 = Cluster, 1 = Site, 2 = Poder
    private static final int POWER_X = 90, POWER_Y = 160, POWER_W = 100, POWER_H = 20;
    private SiteEditor editor;
    private net.minecraft.client.gui.components.Button library;

    public AiTerminalScreen(AiTerminalMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        imageWidth = W_CLUSTER;
        imageHeight = H_CLUSTER;
    }

    private void switchMainTab(int next) {
        if (mainTab == next) return;
        mainTab = next;
        if (minecraft != null) init(minecraft, width, height);                       // refaz tudo no tamanho novo: nenhum botao fica no lugar antigo
    }

    @Override
    protected void init() {
        imageWidth = mainTab != 1 ? W_CLUSTER : SiteEditor.W;
        imageHeight = mainTab != 1 ? H_CLUSTER : SiteEditor.H;
        clearWidgets();
        super.init();
        // Fase 1: biblioteca de simulacao (pastas Farms/, Maquinas_do_Mod/...) direto do terminal
        library = addRenderableWidget(net.minecraft.client.gui.components.Button.builder(Component.translatable("gui.modtek.sim.open"),
                b -> com.modtek.simulation.client.SimulationScreen.open(null)).bounds(leftPos + imageWidth - 80, topPos - 18, 72, 14).build());
        library.visible = mainTab == 0;
        if (editor == null) editor = new SiteEditor(menu, font, menu.site());
        editor.init(leftPos, topPos, this::addRenderableWidget);
        editor.place(leftPos, topPos, mainTab == 1);
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        editor.tick();
    }

    private long time() {
        return minecraft != null && minecraft.level != null ? minecraft.level.getGameTime() : 0;
    }

    // =============================================================================================
    @Override
    protected void renderBg(GuiGraphics g, float pt, int mouseX, int mouseY) {
        int x = leftPos, y = topPos;
        int mx = mouseX - leftPos, my = mouseY - topPos;
        panel(g, x, y, imageWidth, imageHeight);
        led(g, x + 6, y + 14, imageWidth - 12);

        // 2 abas principais no topo
        button(g, x + 8, y + TOP_TAB_Y, 72, TOP_TAB_H, mainTab == 0, in(mx, my, 8, TOP_TAB_Y, 72, TOP_TAB_H), CIANO);
        button(g, x + 84, y + TOP_TAB_Y, 82, TOP_TAB_H, mainTab == 1, in(mx, my, 84, TOP_TAB_Y, 82, TOP_TAB_H), AMBAR);

        button(g, x + 170, y + TOP_TAB_Y, 72, TOP_TAB_H, mainTab == 2, in(mx, my, 170, TOP_TAB_Y, 72, TOP_TAB_H), menu.chip() == null ? CIANO : menu.chip().color);

        if (mainTab == 0) {
            renderClusterBg(g, x, y, mx, my);
        } else if (mainTab == 2) {
            renderPowerBg(g, x, y, mx, my);
        } else {
            editor.render(g, mx, my, time());
        }
    }

    private void renderClusterBg(GuiGraphics g, int x, int y, int mx, int my) {
        screen(g, x + 8, y + 36, 108, 104);
        screen(g, x + 120, y + 36, 152, 104);
        hbar(g, x + 9, y + 148, W_CLUSTER - 18, 6, menu.progress(), menu.training() ? CIANO : CIANO_ESCURO);
        boolean[] on = {menu.booted(), menu.training(), menu.published(), menu.overclock() > 0};
        for (int i = 0; i < CLUSTER_BTN.length; i++) {
            button(g, x + CLUSTER_BTN[i][0], y + CLUSTER_BTN_Y, CLUSTER_BTN[i][1], CLUSTER_BTN_H,
                    on[i], in(mx, my, CLUSTER_BTN[i][0], CLUSTER_BTN_Y, CLUSTER_BTN[i][1], CLUSTER_BTN_H),
                    i == 1 || i == 3 ? AMBAR : CIANO);
        }
    }

    /** Aba Poder: o chip grande girando na luz dele, o que ele faz, o Foco e um botao so. */
    private void renderPowerBg(GuiGraphics g, int x, int y, int mx, int my) {
        com.modtek.ai.AiPersonality chip = menu.chip();
        screen(g, x + 8, y + 36, 84, 104);
        screen(g, x + 96, y + 36, 176, 104);
        int color = chip == null ? FRACO : chip.color;
        hbar(g, x + 9, y + 146, W_CLUSTER - 18, 8, menu.focus(), color);
        boolean ready = chip != null && menu.online() && menu.focus() >= 1f;
        button(g, x + POWER_X, y + POWER_Y, POWER_W, POWER_H, ready, in(mx, my, POWER_X, POWER_Y, POWER_W, POWER_H), color);
        if (chip == null) return;
        float beat = .5f + .5f * net.minecraft.util.Mth.sin((System.currentTimeMillis() % 100_000) / (ready ? 180f : 600f));
        int cx = x + 50, cy = y + 84;
        for (int r = 34; r > 0; r -= 4) {                                              // halo em degraus, mais forte com o Foco cheio
            int a = (int) ((10 + 14 * menu.focus()) * (.6f + .4f * beat));
            g.fill(cx - r, cy - r, cx + r, cy + r, a << 24 | color & 0xFFFFFF);
        }
        g.pose().pushPose();
        g.pose().translate(cx, cy + (beat - .5f) * 2, 0);
        g.pose().scale(3.2f, 3.2f, 1);
        g.renderItem(new net.minecraft.world.item.ItemStack(com.modtek.robotics.AiAndroidEntity.chipItemFor(chip)), -8, -8);
        g.pose().popPose();
    }

    private void renderPowerLabels(GuiGraphics g) {
        com.modtek.ai.AiPersonality chip = menu.chip();
        if (chip == null) {
            int yy = 60;
            for (var l : font.split(Component.translatable("ai.modtek.power.no_chip"), 160)) {
                g.drawString(font, l, 104, yy, AMBAR, false);
                yy += 11;
            }
        } else {
            g.drawString(font, Component.translatable("ai.modtek.power." + chip.id), 104, 44, chip.color, false);
            int yy = 60;
            for (var l : font.split(Component.translatable("ai.modtek.power." + chip.id + ".tip"), 160)) {
                g.drawString(font, l, 104, yy, TEXTO, false);
                yy += 11;
            }
            text(g, font, Component.translatable("gui.modtek.power.talk"), 104, 127, FRACO, .8f);
        }
        boolean ready = chip != null && menu.online() && menu.focus() >= 1f;
        Component b = Component.translatable(chip == null ? "gui.modtek.power.none" : !menu.online() ? "gui.modtek.ai.off" : ready ? "gui.modtek.power.use" : "gui.modtek.power.charging", Math.round(menu.focus() * 100));
        g.drawString(font, b, POWER_X + (POWER_W - font.width(b)) / 2, POWER_Y + 6, ready ? 0xFFFFFFFF : TEXTO, false);
    }

    private static int ok(boolean b) {
        return b ? VERDE : VERMELHO;
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        g.drawString(font, title, 8, 5, TEXTO, false);
        Component state = Component.translatable(menu.online() ? "gui.modtek.ai.online" : menu.booted() ? "gui.modtek.ai.booting" : "gui.modtek.ai.off");
        g.drawString(font, state, imageWidth - 8 - font.width(state), 5, menu.online() ? CIANO_CLARO : menu.booted() ? AMBAR : FRACO, false);

        centered(g, font, Component.translatable("gui.modtek.ai.tab.cluster"), 44, TOP_TAB_Y + 4, TEXTO, .58f);
        centered(g, font, Component.translatable("gui.modtek.ai.tab.web"), 125, TOP_TAB_Y + 4, TEXTO, .58f);

        centered(g, font, Component.translatable("gui.modtek.ai.tab.power"), 206, TOP_TAB_Y + 4, TEXTO, .58f);
        if (mainTab == 0) renderClusterLabels(g);
        else if (mainTab == 2) renderPowerLabels(g);
    }

    private void renderClusterLabels(GuiGraphics g) {
        int yy = 40;
        text(g, font, Component.translatable("gui.modtek.ai.cluster"), 12, yy, CIANO, .55f);
        String[] lines = {
                menu.networkName(),
                "Racks " + menu.runningRacks() + "/" + menu.racks(),
                "RAM  " + HardwarePart.gb(menu.ram()),
                "VRAM " + HardwarePart.gb(menu.vram()),
                "DISK " + HardwarePart.gb(menu.storage()),
                "CPU  " + menu.cpu() + " (x" + String.format("%.1f", menu.speed()) + ")",
                "-" + menu.draw() + " FE/t",
                String.format("%.0f°C", menu.maxTemp()) + (menu.hot() ? " !" : ""),
                "LAN " + (menu.router() ? "OK" : "--") + "  WAN " + (menu.antenna() ? "OK" : "--")};
        int[] colors = {TEXTO, TEXTO, TEXTO, TEXTO, TEXTO, TEXTO, AMBAR, menu.hot() ? VERMELHO : TEXTO, menu.antenna() ? CIANO_CLARO : FRACO};
        for (int i = 0; i < lines.length; i++) text(g, font, Component.literal(lines[i]), 12, yy + 10 + i * 10, colors[i], .55f);
        if (menu.booted() && (System.currentTimeMillis() / 500) % 2 == 0) {     // cursor de terminal piscando na ultima linha
            int cx = 12 + Math.round(font.width(lines[lines.length - 1]) * .55f) + 2, cy = yy + 10 + (lines.length - 1) * 10;
            g.fill(cx, cy + 4, cx + 3, cy + 5, CIANO_CLARO);
        }

        text(g, font, Component.translatable("gui.modtek.ai.models"), 124, 40, CIANO, .55f);
        for (int v = 1; v <= 4; v++) {
            AiVersion ver = AiVersion.byId(v);
            int ry = 50 + (v - 1) * 22;
            boolean trained = menu.trained().ordinal() >= v, eff = menu.effective().ordinal() == v, tgt = menu.target().ordinal() == v;
            int c = eff ? CIANO_CLARO : trained ? TEXTO : tgt ? AMBAR : FRACO;
            text(g, font, Component.translatable("gui.modtek.ai.v" + v), 124, ry, c, .55f);
            String mark = eff ? "●" : trained ? "✓" : tgt ? "…" : "";
            text(g, font, Component.literal(mark), 262, ry, c, .6f);
            text(g, font, Component.literal("RAM " + HardwarePart.gb(ver.ram)), 124, ry + 8, ok(menu.ram() >= ver.ram), .45f);
            text(g, font, Component.literal("VRAM " + HardwarePart.gb(ver.vram)), 166, ry + 8, ok(menu.vram() >= ver.vram), .45f);
            text(g, font, Component.literal("DISK " + HardwarePart.gb(ver.storage)), 214, ry + 8, ok(menu.storage() >= ver.storage), .45f);
            if (ver.racks > 1) text(g, font, Component.literal("x" + ver.racks + " racks"), 226, ry, ok(menu.runningRacks() >= ver.racks), .45f);
        }

        Component train = menu.training()
                ? Component.translatable("gui.modtek.ai.training", menu.target().label(), Math.round(menu.progress() * 100))
                : Component.translatable("gui.modtek.ai.trained_label", menu.trained().label(), menu.effective().label());
        if (menu.hint() != 0) {
            boolean blink = (System.currentTimeMillis() / 600) % 2 == 0;
            text(g, font, Component.translatable("gui.modtek.ai.hint." + menu.hint()), 10, 156, blink ? AMBAR : TEXTO, .5f);
        } else {
            text(g, font, train, 10, 156, menu.training() ? AMBAR : FRACO, .5f);
        }

        Component[] btn = {Component.translatable(menu.booted() ? "gui.modtek.ai.btn.shutdown" : "gui.modtek.ai.btn.boot"),
                Component.translatable(menu.training() ? "gui.modtek.ai.btn.cancel" : "gui.modtek.ai.btn.train"),
                Component.translatable(menu.published() ? "gui.modtek.ai.btn.unpublish" : "gui.modtek.ai.btn.publish"),
                Component.translatable(menu.overclock() > 0 ? "gui.modtek.ai.btn.oc_on" : menu.overclock() < 0 ? "gui.modtek.ai.btn.oc_wait" : "gui.modtek.ai.btn.oc", Math.abs(menu.overclock()))};
        for (int i = 0; i < CLUSTER_BTN.length; i++) {
            centered(g, font, btn[i], CLUSTER_BTN[i][0] + CLUSTER_BTN[i][1] / 2, CLUSTER_BTN_Y + 5, TEXTO, .55f);
        }
    }

    // =============================================================================================
    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        int rx = (int) mx - leftPos, ry = (int) my - topPos;
        if (button == 0) {
            if (in(rx, ry, 8, TOP_TAB_Y, 72, TOP_TAB_H)) {
                switchMainTab(0);
                return true;
            }
            if (in(rx, ry, 84, TOP_TAB_Y, 82, TOP_TAB_H)) {
                switchMainTab(1);
                return true;
            }
            if (in(rx, ry, 170, TOP_TAB_Y, 72, TOP_TAB_H)) {
                switchMainTab(2);
                return true;
            }
            if (mainTab == 2) {
                if (!in(rx, ry, POWER_X, POWER_Y, POWER_W, POWER_H) || minecraft == null || minecraft.gameMode == null) return super.mouseClicked(mx, my, button);
                minecraft.gameMode.handleInventoryButtonClick(menu.containerId, 4);
                if (menu.chip() != null && menu.focus() >= 1f && menu.online()) onClose();       // fecha para voce ver acontecer
                return true;
            }

            if (mainTab == 0) {
                for (int i = 0; i < CLUSTER_BTN.length; i++) {
                    if (in(rx, ry, CLUSTER_BTN[i][0], CLUSTER_BTN_Y, CLUSTER_BTN[i][1], CLUSTER_BTN_H)
                            && minecraft != null && minecraft.gameMode != null) {
                        minecraft.gameMode.handleInventoryButtonClick(menu.containerId, i);
                        return true;
                    }
                }
            } else {
                return editor.click(rx, ry) || super.mouseClicked(mx, my, button);
            }
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double delta) {
        int rx = (int) mx - leftPos, ry = (int) my - topPos;
        if (mainTab == 1 && editor.scroll(rx, ry, delta)) return true;
        return super.mouseScrolled(mx, my, delta);
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (mainTab == 1) {
            EditBox focused = editor.focused();
            if (focused != null) {
                if (key == GLFW.GLFW_KEY_ESCAPE) {
                    focused.setFocused(false);
                    return true;
                }
                focused.keyPressed(key, scan, mods);
                return true;
            }
        }
        return super.keyPressed(key, scan, mods);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float pt) {
        renderBackground(g);
        super.render(g, mouseX, mouseY, pt);
        int mx = mouseX - leftPos, my = mouseY - topPos;
        if (mainTab == 0) {
            if (in(mx, my, 8, 48, 108, 90)) hardwareTip(g, (my - 48) / 10, mouseX, mouseY);
            for (int i = 0; i < CLUSTER_BTN.length; i++) {
                if (in(mx, my, CLUSTER_BTN[i][0], CLUSTER_BTN_Y, CLUSTER_BTN[i][1], CLUSTER_BTN_H)) {
                    g.renderTooltip(font, font.split(Component.translatable("gui.modtek.ai.tip.btn." + i), 200), mouseX, mouseY);
                }
            }
        }
    }

    /** Painel "hardware -> efeito" (Fase 3, item 7): passar o mouse na linha mostra o que aquela peca libera agora. */
    private void hardwareTip(GuiGraphics g, int line, int mouseX, int mouseY) {
        long v = menu.vram();
        int holo = v >= 256 ? 64 : v >= 64 ? 32 : v >= 16 ? 16 : 9;
        Component tip = switch (line) {
            case 2 -> Component.translatable("gui.modtek.ai.effect.ram", menu.routines(), menu.ram() / com.modtek.core.ModConfig.ARM_ROUTINE_RAM.get(),
                    menu.echoes(), menu.ram() / com.modtek.core.ModConfig.ECHO_RAM.get(), menu.ram() / com.modtek.core.ModConfig.BUILD_RAM.get());
            case 3 -> Component.translatable("gui.modtek.ai.effect.vram", holo);
            case 4 -> Component.translatable("gui.modtek.ai.effect.disk", menu.projects(), menu.storage() / com.modtek.core.ModConfig.GB_PER_PROJECT.get());
            case 5 -> Component.translatable("gui.modtek.ai.effect.cpu", Math.round(Math.min(com.modtek.core.ModConfig.CPU_SPEED_CAP.get() * 100, menu.cpu())));
            case 7 -> Component.translatable("gui.modtek.ai.effect.temp");
            case 8 -> Component.translatable("gui.modtek.ai.effect.net");
            default -> null;
        };
        if (tip != null) g.renderTooltip(font, font.split(tip, 200), mouseX, mouseY);
    }
}
