package com.modtek.sovereign.client;

import com.modtek.sovereign.energy.ForgedMetal;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

/** Pintura do metal liquido nas telas: a barra do canto e o tanque da cabine usam o mesmo desenho. */
public final class MetalPaint {
    private MetalPaint() {}

    public static Component name(ForgedMetal m) { return Component.translatable("metal.modtek." + m.id()); }

    /** Uma coluna de 1 ponto: crista clara, corpo da liga, fundo escuro, e um reflexo que passa de vez em quando. */
    public static void column(GuiGraphics g, int x, int top, int bottom, float at, ForgedMetal m, float time) {
        if (bottom <= top) return;
        int[] c = m.ramp();
        float sweep = (time * .012f) % 2.2f - .6f, near = Math.max(0, 1 - Math.abs(at - sweep) * 7);
        float ripple = .5f + .5f * Mth.sin(at * 13 + time * .09f) * Mth.sin(at * 5 - time * .05f);
        int light = mix(mix(c[1], c[2], .35f + .45f * ripple), 0xFFFFFF, near * .6f), dark = mix(c[0], c[1], .45f + .3f * ripple);
        g.fillGradient(x, top, x + 1, bottom, 0xFF000000 | light, 0xFF000000 | dark);
        g.fill(x, top, x + 1, top + 1, 0xFF000000 | mix(c[2], 0xFFFFFF, .5f));
    }

    /** Verde, amarelo, vermelho conforme a peca se gasta. */
    public static int health(float k) { return 0xFF000000 | (k > .5f ? mix(0xF0C040, 0x6AD88A, (k - .5f) * 2) : mix(0xE8453A, 0xF0C040, Mth.clamp(k, 0, 1) * 2)); }

    static int mix(int a, int b, float t) {
        t = Mth.clamp(t, 0, 1);
        int r = (int) Mth.lerp(t, a >> 16 & 255, b >> 16 & 255), g = (int) Mth.lerp(t, a >> 8 & 255, b >> 8 & 255), l = (int) Mth.lerp(t, a & 255, b & 255);
        return r << 16 | g << 8 | l;
    }
}
