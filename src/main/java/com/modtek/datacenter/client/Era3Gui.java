package com.modtek.datacenter.client;

import com.modtek.core.ModItems;
import com.modtek.datacenter.HardwarePart;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/** Desenho comum das telas da Era 3: grafite, molduras de ceramica branca e graficos ciano. */
@OnlyIn(Dist.CLIENT)
public final class Era3Gui {
    public static final int GRAFITE = 0xFF1D2640, GRAFITE_LUZ = 0xFF2E3B60, GRAFITE_SOMBRA = 0xFF131A2E;
    public static final int CERAMICA = 0xFFE4E8EC, CERAMICA_SOMBRA = 0xFFAEB6C0, VISOR = 0xFF0E1A22, GRADE = 0xFF16303C;
    public static final int CIANO = 0xFF35D6F0, CIANO_CLARO = 0xFFAFF4FF, CIANO_ESCURO = 0xFF1A6F82;
    public static final int TEXTO = 0xFFDCE6EE, FRACO = 0xFF8A97A4, AMBAR = 0xFFFFB347, VERMELHO = 0xFFFF5A4A, VERDE = 0xFF5BD68A;

    private Era3Gui() {}

    public static void panel(GuiGraphics g, int x, int y, int w, int h) {
        panel(g, x, y, w, h, com.modtek.core.client.GuiFrames.Family.AZUL);
    }

    /** Moldura da familia por fora; paineis pequenos (abas laterais) levam uma borda fina para encostar no principal. */
    public static void panel(GuiGraphics g, int x, int y, int w, int h, com.modtek.core.client.GuiFrames.Family f) {
        com.modtek.core.client.GuiFrames.frame(g, x, y, w, h, f, w < 80 ? 2 : com.modtek.core.client.GuiFrames.B);
    }

    public static void led(GuiGraphics g, int x, int y, int w) {
        g.fill(x, y, x + w, y + 1, CIANO_ESCURO);
    }

    public static void screen(GuiGraphics g, int x, int y, int w, int h) {
        g.fill(x, y, x + w, y + h, CERAMICA_SOMBRA);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, VISOR);
        for (int gx = x + 6; gx < x + w - 1; gx += 6) g.fill(gx, y + 1, gx + 1, y + h - 1, GRADE);
        for (int gy = y + 6; gy < y + h - 1; gy += 6) g.fill(x + 1, gy, x + w - 1, gy + 1, GRADE);
        if (w > 20 && h > 20) com.modtek.core.client.GuiFx.scanlines(g, x + 1, y + 1, x + w - 1, y + h - 1);   // so visores grandes
    }

    /** Moldura de slot; vazio mostra o icone fantasma da peca esperada. */
    public static void slot(GuiGraphics g, int x, int y, boolean empty, HardwarePart ghost) {
        g.fill(x - 1, y - 1, x + 17, y + 17, CERAMICA_SOMBRA);
        g.fill(x, y, x + 16, y + 16, 0xFF263152);
        g.fill(x, y + 15, x + 16, y + 16, CIANO_ESCURO);
        if (empty && ghost != null) {
            g.renderItem(new ItemStack(ModItems.HARDWARE.get(ghost).get()), x, y);
            g.fill(x, y, x + 16, y + 16, 0xB8263152);
        }
    }

    /** Icone fantasma de cada tipo de baia. */
    public static HardwarePart ghost(HardwarePart.Type type) {
        return switch (type) {
            case MOTHERBOARD -> HardwarePart.MOTHERBOARD;
            case CPU -> HardwarePart.CPU_TIER1;
            case RAM -> HardwarePart.RAM_16GB;
            case GPU -> HardwarePart.GPU_16GB;
            case DRIVE -> HardwarePart.DRIVE_500GB;
            case CPU_COOLER -> HardwarePart.PC_CPU_COOLER;
            case PSU -> HardwarePart.PC_PSU;
            default -> HardwarePart.SILICON_WAFER;
        };
    }

    public static void vbar(GuiGraphics g, int x, int y0, int y1, int w, float fill, int color) {
        screen(g, x - 1, y0 - 1, w + 2, y1 - y0 + 2);
        int h = Math.round((y1 - y0) * Mth.clamp(fill, 0f, 1f));
        if (h > 0) {
            g.fill(x, y1 - h, x + w, y1, color);
            com.modtek.core.client.GuiFx.flow(g, x, y1 - h, x + w, y1, color);
            g.fill(x, y1 - h, x + 1, y1, 0x50FFFFFF);
        }
    }

    public static void hbar(GuiGraphics g, int x, int y, int w, int h, float fill, int color) {
        screen(g, x - 1, y - 1, w + 2, h + 2);
        int ww = Math.round(w * Mth.clamp(fill, 0f, 1f));
        if (ww > 0) {
            g.fill(x, y, x + ww, y + h, color);
            com.modtek.core.client.GuiFx.flow(g, x, y, x + ww, y + h, color);
        }
    }

    public static void button(GuiGraphics g, int x, int y, int w, int h, boolean on, boolean hover, int onColor) {
        int face = on ? 0xFF14485A : GRAFITE_LUZ;
        if (on && onColor == AMBAR) face = 0xFF5A3A22;
        g.fill(x, y, x + w, y + h, CERAMICA_SOMBRA);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, hover ? mix(face, 0xFF5E6A78, .5f) : face);
        g.fill(x + 1, y + h - 2, x + w - 1, y + h - 1, on ? onColor : CIANO_ESCURO);
    }

    public static void text(GuiGraphics g, Font font, Component t, int x, int y, int color, float scale) {
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        scale = com.modtek.core.client.GuiFx.crisp(scale);
        g.pose().scale(scale, scale, 1f);
        g.drawString(font, t, 0, 0, color, false);
        g.pose().popPose();
    }

    public static void centered(GuiGraphics g, Font font, Component t, int cx, int y, int color, float scale) {
        text(g, font, t, Math.round(cx - font.width(t) * scale / 2), y, color, scale);
    }

    public static int mix(int a, int b, float t) {
        int r = Math.round(((a >> 16) & 0xFF) * (1 - t) + ((b >> 16) & 0xFF) * t);
        int gg = Math.round(((a >> 8) & 0xFF) * (1 - t) + ((b >> 8) & 0xFF) * t);
        int bb = Math.round((a & 0xFF) * (1 - t) + (b & 0xFF) * t);
        return 0xFF000000 | (r << 16) | (gg << 8) | bb;
    }

    public static boolean in(int mx, int my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }
}
