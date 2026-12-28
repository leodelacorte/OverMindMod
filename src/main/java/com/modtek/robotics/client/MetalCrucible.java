package com.modtek.robotics.client;

import com.modtek.robotics.AndroidSkinStationBlockEntity;
import com.modtek.sovereign.client.MetalPaint;
import com.modtek.sovereign.energy.ForgedMetal;
import com.modtek.sovereign.registry.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.ArrayList;
import java.util.List;

/** O tanque da aba Reparo: funil, vidro e metal ondulando. O lingote voa ate o funil, cai, derrete e espirra. */
@OnlyIn(Dist.CLIENT)
final class MetalCrucible {
    /** Dentro do painel de 96 x 150: boca do funil, e o vidro. */
    private static final int MOUTH = 24, TOP = 40, BOTTOM = 122, L = 22, R = 74, MID = 48, FLY = 9, FALL = 8, MELT = 9;

    private static final class Drop {
        ItemStack item;
        ForgedMetal metal;
        float units, x, y;
        int age;
    }

    private static final class Spark {
        float x, y, vx, vy;
        int age, color;
    }

    private final List<Drop> drops = new ArrayList<>();
    private final List<Spark> sparks = new ArrayList<>();
    /** O quanto a superficie esta agitada, e ha quanto tempo foi o ultimo mergulho. */
    private float splash;
    /** Nivel desenhado: so sobe quando o lingote mergulha. */
    private float shown = -1, shownOld;

    static boolean over(int mx, int my, int px, int py) { return mx >= px && mx < px + 96 && my >= py && my < py + 126; }

    /** Metal que ainda esta caindo: o servidor pode ja ter somado parte dele, entao a conta e para menos. */
    float falling() { return (float) drops.stream().filter(d -> d.age < 2).mapToDouble(d -> d.units).sum(); }

    ForgedMetal metal(AndroidSkinStationBlockEntity be) { return be.units() >= 1 || drops.isEmpty() ? be.metal() : drops.get(0).metal; }

    void add(ItemStack s, ForgedMetal.Melt m, int n, int x, int y) {
        int shown = Math.min(n, 8);                                                          // uma pilha inteira vira ate 8 lingotes caindo
        for (int i = 0; i < shown; i++) {
            Drop d = new Drop();
            d.item = s.copyWithCount(1);
            d.metal = m.metal();
            d.units = m.units() * n / (float) shown;
            d.x = x;
            d.y = y;
            d.age = -i * 3;
            drops.add(d);
        }
    }

    private int level(AndroidSkinStationBlockEntity be, float pt) { return Math.round((BOTTOM - TOP - 4) * (shown < 0 ? be.units() : Mth.lerp(pt, shownOld, shown)) / AndroidSkinStationBlockEntity.METAL_MAX); }

    void tick(AndroidSkinStationBlockEntity be) {
        splash *= .9f;
        float waiting = (float) drops.stream().filter(d -> d.age < FLY + FALL).mapToDouble(d -> d.units).sum();
        shownOld = shown < 0 ? be.units() : shown;
        float goal = waiting > 0 ? Math.max(shownOld, be.units() - waiting) : be.units();
        shown = shownOld + (goal - shownOld) * .25f;
        for (Drop d : drops) {
            if (++d.age != FLY + FALL) continue;
            splash = Math.min(1, splash + .6f);
            var r = Minecraft.getInstance().level.random;
            for (int i = 0; i < 9; i++) {
                Spark s = new Spark();
                s.x = MID + r.nextFloat() * 8 - 4;
                s.y = BOTTOM - 2 - level(be, 1);
                s.vx = (r.nextFloat() - .5f) * 3.4f;
                s.vy = -1.2f - r.nextFloat() * 2.2f;
                s.color = i % 3 == 0 ? 0xFFFFFF : i % 3 == 1 ? d.metal.ramp()[2] : 0xFFB040;
                sparks.add(s);
            }
            Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(ModSounds.LIQUID_HISS.get(), 1.3f + r.nextFloat() * .3f, .5f));
        }
        drops.removeIf(d -> d.age >= FLY + FALL + MELT);
        for (Spark s : sparks) {
            s.age++;
            s.x += s.vx;
            s.y += s.vy;
            s.vy += .32f;
            if (s.x < L + 3 || s.x > R - 4) s.vx = -s.vx * .5f;
        }
        sparks.removeIf(s -> s.age > 14 || s.y > BOTTOM - 2 - level(be, 1) + 3 && s.vy > 0);
    }

    void draw(GuiGraphics g, int px, int py, AndroidSkinStationBlockEntity be, float t, float pt, boolean carrying, boolean over) {
        ForgedMetal m = be.metal();
        int edge = carrying ? over ? 0xFF8CFFB8 : 0xFFFFC44D : 0xFFB08D54;
        for (int i = 0; i < 12; i++) {                                                       // funil: largo em cima, da largura do gargalo embaixo
            int w = 32 - i * 3 / 2, y = py + MOUTH + 4 + i;
            g.fill(px + MID - w, y, px + MID + w, y + 1, 0xFF3A2C18);
            g.fill(px + MID - w, y, px + MID - w + 3, y + 1, 0xFFD9B478);
            g.fill(px + MID - w + 3, y, px + MID + w - 3, y + 1, i < 2 ? 0xFF120D08 : 0xFF1C140C);
            g.fill(px + MID + w - 3, y, px + MID + w, y + 1, 0xFF7C5C30);
        }
        g.fill(px + MID - 34, py + MOUTH + 1, px + MID + 34, py + MOUTH + 4, edge);
        g.fill(px + MID - 34, py + MOUTH + 1, px + MID + 34, py + MOUTH + 2, 0x60FFFFFF);
        if (carrying || be.units() < 1 && drops.isEmpty()) {                                 // seta mostrando onde soltar
            int a = py + 6 + Math.round(3 * Mth.sin(t * .25f));
            for (int i = 0; i < 7; i++) g.fill(px + MID - 7 + i, a + 6 + i, px + MID + 7 - i, a + 7 + i, edge);
            g.fill(px + MID - 3, a, px + MID + 3, a + 6, edge);
        }
        g.fill(px + L - 2, py + TOP - 1, px + R + 2, py + BOTTOM + 2, 0xFF4C6A78);
        g.fill(px + L, py + TOP, px + R, py + BOTTOM, 0xFF0A1118);
        int fill = level(be, pt), bottom = py + BOTTOM - 1;
        if (fill > 0) {
            for (int i = 0; i < R - L - 2; i++) {
                float mid = 1 - Math.abs(i - (R - L - 2) / 2f) / ((R - L) / 2f);
                int wave = Math.round(Mth.sin(t * .1f + i * .22f) * .9f + splash * (Mth.sin(t * .9f - Math.abs(i - 25) * .45f) * 4 * (.3f + mid)));
                MetalPaint.column(g, px + L + 1 + i, Math.max(py + TOP + 1, bottom - Math.max(1, fill + wave)), bottom, i / 50f, m, t);
            }
            g.fillGradient(px + L + 1, Math.max(py + TOP + 1, bottom - fill - 14), px + R - 1, Math.max(py + TOP + 1, bottom - fill), m.glow() & 0xFFFFFF, (int) (40 + 90 * splash) << 24 | m.glow() & 0xFFFFFF);
        }
        for (int i = 1; i < 4; i++) g.fill(px + R - 8, py + TOP + (BOTTOM - TOP) * i / 4, px + R - 1, py + TOP + (BOTTOM - TOP) * i / 4 + 1, 0x90D8F0F8);
        g.fill(px + L + 3, py + TOP + 3, px + L + 5, py + BOTTOM - 4, 0x40FFFFFF);          // reflexo do vidro
        g.fill(px + L - 4, py + BOTTOM, px + R + 4, py + BOTTOM + 3, 0xFFB08D54);
        g.fill(px + L - 4, py + BOTTOM + 2, px + R + 4, py + BOTTOM + 3, 0xFF6B4E26);
    }

    /** Por cima de tudo: o que voa, o que cai e os respingos. */
    void drops(GuiGraphics g, int px, int py, AndroidSkinStationBlockEntity be, float pt) {
        int surface = BOTTOM - 2 - level(be, pt);
        for (Drop d : drops) {
            float t = d.age + pt, x, y, size = 1, heat = 0;
            if (t < 0) continue;
            if (t < FLY) {
                float k = t / FLY;
                x = Mth.lerp(k, d.x, MID);
                y = Mth.lerp(k, d.y, MOUTH - 4) - Mth.sin(k * Mth.PI) * 22;
            } else if (t < FLY + FALL) {
                float k = (t - FLY) / FALL;
                x = MID;
                y = Mth.lerp(k * k, MOUTH - 4, surface - 3);
                size = 1 - .25f * k;
                heat = k * .6f;
            } else {
                float k = (t - FLY - FALL) / MELT;
                x = MID;
                y = surface - 3 + 7 * k;
                size = .75f * (1 - k);
                heat = 1 - k;
            }
            g.pose().pushPose();
            g.pose().translate(px + x, py + y, 200);
            g.pose().scale(size, size, 1);
            g.pose().mulPose(com.mojang.math.Axis.ZP.rotationDegrees(t * 16));
            g.renderItem(d.item, -8, -8);
            g.pose().popPose();
            if (heat > .02f) {
                g.pose().pushPose();
                g.pose().translate(0, 0, 380);
                for (int i = 0; i < 4; i++) {
                    int r = 3 + i * 3, cx = Math.round(px + x), cy = Math.round(py + y);
                    g.fill(cx - r, cy - r / 2, cx + r, cy + r / 2, (int) (heat * 46) << 24 | 0xFFB040);
                }
                g.pose().popPose();
            }
        }
        g.pose().pushPose();
        g.pose().translate(0, 0, 390);
        for (Spark s : sparks) {
            int x = Math.round(px + s.x + s.vx * pt), y = Math.round(py + s.y + s.vy * pt), w = s.age < 6 ? 2 : 1;
            g.fill(x, y, x + w, y + w, 0xFF000000 | s.color);
        }
        g.pose().popPose();
    }
}
