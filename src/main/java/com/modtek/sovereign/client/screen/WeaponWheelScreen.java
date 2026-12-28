package com.modtek.sovereign.client.screen;

import com.mojang.blaze3d.platform.InputConstants;
import com.modtek.sovereign.artillery.ArmWeapon;
import com.modtek.sovereign.network.ModNetworking;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

/** Roda de armas: aparece enquanto V está pressionado; solta a tecla sobre a arma desejada. */
public class WeaponWheelScreen extends Screen {
    private static final int WIDTH = 104;
    private static final int HEIGHT = 28;
    /** Posição de cada arma em relação ao centro: cima, direita, baixo, esquerda. */
    private static final int[][] PLACES = {{0, -58}, {104, 0}, {0, 58}, {-104, 0}};

    private final InputConstants.Key key;
    private final ArmWeapon[] arsenal;
    private int hovered;
    private boolean chosen;

    public WeaponWheelScreen(InputConstants.Key key, ArmWeapon[] arsenal) {
        super(Component.translatable("text.modtek.weapon_wheel_screen.1"));
        this.key = key;
        this.arsenal = arsenal;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private boolean held() {
        long window = this.minecraft.getWindow().getWindow();
        if (key.getType() == InputConstants.Type.MOUSE) {
            return GLFW.glfwGetMouseButton(window, key.getValue()) == GLFW.GLFW_PRESS;
        }
        return InputConstants.isKeyDown(window, key.getValue());
    }

    @Override
    public void tick() {
        if (!held()) {
            choose();
        }
    }

    private void choose() {
        if (!chosen) {
            chosen = true;
            if (hovered > 0) {
                ModNetworking.sendToServer(new ModNetworking.WeaponSelectPacket(arsenal[hovered - 1].ordinal()));
            }
            this.onClose();
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        choose();
        return true;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        int cx = this.width / 2, cy = this.height / 2;
        double dx = mouseX - cx, dy = mouseY - cy;
        hovered = 0;
        if (dx * dx + dy * dy > 18 * 18) {
            // Setores em X: o lado mais "forte" do movimento decide
            hovered = Math.abs(dx) * 0.6D > Math.abs(dy) ? (dx > 0 ? 2 : 4) : (dy < 0 ? 1 : 3);
        }
        g.fill(0, 0, this.width, this.height, 0x50000008);
        for (int i = 0; i < 4; i++) {
            boolean on = hovered == i + 1;
            int x = cx + PLACES[i][0] - WIDTH / 2, y = cy + PLACES[i][1] - HEIGHT / 2;
            g.fill(x, y, x + WIDTH, y + HEIGHT, on ? 0xE04A1218 : 0xD0101520);
            g.renderOutline(x, y, WIDTH, HEIGHT, on ? 0xFFFF6A5C : 0xFF5B6577);
            g.drawCenteredString(this.font, arsenal[i].displayName(), x + WIDTH / 2, y + 5,
                    on ? 0xFFFFFFFF : 0xFFD5DCE8);
            g.drawCenteredString(this.font, arsenal[i].hint(), x + WIDTH / 2, y + 16, 0xFF8C96A8);
        }
        g.drawCenteredString(this.font, Component.translatable("gui.modtek.wheel.release", key.getDisplayName()), cx, cy - 4, 0xFFB8C0CC);
    }
}
