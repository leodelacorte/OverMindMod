package com.modtek.sovereign.client.screen;

import com.mojang.blaze3d.platform.InputConstants;
import com.modtek.sovereign.client.ArmorAction;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

/** Roda de acoes da armadura: aparece enquanto a tecla esta pressionada; soltar sobre uma acao executa. */
public class ActionWheelScreen extends Screen {
    private static final int WIDTH = 84, HEIGHT = 18, RX = 128, RY = 84, DEAD_ZONE = 18;
    /** O corpo robotico nao tem armadura, capuz nem capa para recolher. */
    private final ArmorAction[] ACTIONS = java.util.Arrays.stream(ArmorAction.values()).filter(a -> !a.clothes() || !(net.minecraft.client.Minecraft.getInstance().player != null
            && com.modtek.surgery.BodyArmor.isBody(net.minecraft.client.Minecraft.getInstance().player))).toArray(ArmorAction[]::new);

    private final InputConstants.Key key;
    private int hovered = -1;
    private boolean chosen;

    public ActionWheelScreen(InputConstants.Key key) {
        super(Component.translatable(net.minecraft.client.Minecraft.getInstance().player != null && com.modtek.surgery.BodyArmor.isBody(net.minecraft.client.Minecraft.getInstance().player)
                ? "gui.modtek.wheel.title_body" : "gui.modtek.wheel.title"));
        this.key = key;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private boolean held() {
        long window = this.minecraft.getWindow().getWindow();
        return key.getType() == InputConstants.Type.MOUSE ? GLFW.glfwGetMouseButton(window, key.getValue()) == GLFW.GLFW_PRESS
                : InputConstants.isKeyDown(window, key.getValue());
    }

    @Override
    public void tick() {
        if (!held()) choose();
    }

    private void choose() {
        if (chosen) return;
        chosen = true;
        this.onClose();
        if (hovered >= 0) ACTIONS[hovered].run();
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        choose();
        return true;
    }

    private double angle(int i) {
        return i * 2 * Math.PI / ACTIONS.length - Math.PI / 2;                        // a primeira fica em cima
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        int cx = this.width / 2, cy = this.height / 2;
        double dx = mouseX - cx, dy = mouseY - cy;
        hovered = -1;
        if (dx * dx + dy * dy > DEAD_ZONE * DEAD_ZONE) {
            double a = Math.atan2(dy / RY, dx / RX), best = 9;                         // direcao na mesma elipse dos botoes
            for (int i = 0; i < ACTIONS.length; i++) {
                double off = Math.abs(Math.IEEEremainder(a - angle(i), 2 * Math.PI));
                if (off < best) {
                    best = off;
                    hovered = i;
                }
            }
        }
        g.fill(0, 0, this.width, this.height, 0x50000008);
        for (int i = 0; i < ACTIONS.length; i++) {
            boolean on = hovered == i;
            int x = cx + (int) Math.round(Math.cos(angle(i)) * RX) - WIDTH / 2, y = cy + (int) Math.round(Math.sin(angle(i)) * RY) - HEIGHT / 2;
            g.fill(x, y, x + WIDTH, y + HEIGHT, on ? 0xE04A3812 : 0xD0101520);
            g.renderOutline(x, y, WIDTH, HEIGHT, on ? 0xFFFF9F1C : 0xFF5B6577);
            g.drawCenteredString(this.font, ACTIONS[i].label(), cx + (int) Math.round(Math.cos(angle(i)) * RX), y + 5, on ? 0xFFFFFFFF : 0xFFD5DCE8);
        }
        g.drawCenteredString(this.font, Component.translatable("gui.modtek.wheel.release", key.getDisplayName()), cx, cy - 4, 0xFFB8C0CC);
    }
}
