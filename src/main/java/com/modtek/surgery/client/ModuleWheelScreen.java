package com.modtek.surgery.client;

import com.modtek.sovereign.client.ModKeybinds;
import com.modtek.surgery.Rig;
import com.modtek.surgery.Rig.Module;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.lwjgl.glfw.GLFW;

import java.util.List;

/** Roda dos modulos acionaveis: aparece com a tecla segurada; soltar em cima de um escolhe qual ela usa. */
@OnlyIn(Dist.CLIENT)
public class ModuleWheelScreen extends Screen {
    private static final int R = 70, HALF = 17;
    private final List<Module> all;
    private final boolean photo;
    private int hovered = -1;

    public ModuleWheelScreen(List<Module> all, boolean photo) {
        super(Component.translatable("key.modtek.body_module"));
        this.all = all;
        this.photo = photo;
    }

    @Override
    public boolean isPauseScreen() { return false; }

    @Override
    public void tick() {
        InputConstants.Key k = ModKeybinds.MODULE.getKey();
        long w = minecraft.getWindow().getWindow();
        boolean held = k.getType() == InputConstants.Type.MOUSE ? GLFW.glfwGetMouseButton(w, k.getValue()) == GLFW.GLFW_PRESS : InputConstants.isKeyDown(w, k.getValue());
        if (!held && !photo) pick();
    }

    private void pick() {
        if (hovered >= 0) RigVision.select(all.get(hovered));
        onClose();
    }

    @Override
    public boolean mouseClicked(double x, double y, int b) {
        pick();
        return true;
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        int cx = width / 2, cy = height / 2, n = all.size(), c = 0xFF000000 | Rig.of(Minecraft.getInstance().player).power().color;
        double dx = mx - cx, dy = my - cy;
        hovered = dx * dx + dy * dy < 400 ? -1 : Math.floorMod((int) Math.round((Math.atan2(dy, dx) + Math.PI / 2) / (2 * Math.PI) * n), n);
        g.fill(0, 0, width, height, 0x60000008);
        for (int i = 0; i < n; i++) {
            double a = i * 2 * Math.PI / n - Math.PI / 2;
            int x = cx + (int) Math.round(Math.cos(a) * R), y = cy + (int) Math.round(Math.sin(a) * R);
            boolean on = i == hovered, now = all.get(i) == RigVision.selected();
            g.fill(x - HALF, y - HALF, x + HALF, y + HALF, on ? 0xF01F4450 : 0xD0101820);
            g.renderOutline(x - HALF, y - HALF, HALF * 2, HALF * 2, on || now ? c : 0xFF4C5A68);
            g.pose().pushPose();
            g.pose().translate(x - 12, y - 12, 0);
            g.pose().scale(1.5f, 1.5f, 1);
            g.renderItem(new ItemStack(all.get(i).item()), 0, 0);
            g.pose().popPose();
        }
        Module m = hovered >= 0 ? all.get(hovered) : RigVision.selected();
        if (m == null) return;
        g.drawCenteredString(font, Component.translatable("gui.modtek.rig.module." + m.id()), cx, cy - 8, c);
        g.drawCenteredString(font, Component.translatable("gui.modtek.rig.do." + m.id()), cx, cy + 4, 0xFFD5DCE8);
    }
}
