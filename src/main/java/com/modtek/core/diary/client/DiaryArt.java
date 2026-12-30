package com.modtek.core.diary.client;

import com.modtek.core.diary.Diary;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.math.Axis;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.List;

/** O desenho de cada pagina do Diario: o que entra, a maquina girando no meio e o que sai. */
@OnlyIn(Dist.CLIENT)
final class DiaryArt {
    static final int W = 135, H = 98;
    private static final int LAPIS = 0xFF8C7F68, LINHA = 0x22507090, RAIO = 0xFFFFB020, RAIO_BORDA = 0xFF8A4A00;
    private static final String[] BOLT = {"...##", "..##.", ".##..", "#####", "..##.", ".##..", "##..."};

    /** left/right: itens separados por espaco ("raio" = energia); in: a direita tambem entra na maquina; power: precisa de energia. */
    private record Scene(String left, String center, String right, boolean in, boolean power) {}

    private DiaryArt() {}

    private static Scene of(Diary.Step s) {
        return switch (s) {
            case ENERGY -> new Scene("minecraft:magma_block", "peltier_generator", "minecraft:water_bucket", true, false);
            case FURNACE -> new Scene("minecraft:copper_ingot*2 zinc_ingot ingot_mold", "induction_furnace", "brass_ingot", false, true);
            case STEEL -> new Scene("minecraft:iron_ingot minecraft:coal", "induction_furnace", "carbon_steel_ingot", false, true);
            case LATHE -> new Scene("lathe_bit_steel minecraft:iron_ingot", "cnc_lathe", "precision_shaft", false, true);
            case BENCH -> new Scene("precision_shaft bearing_ring brass_ingot", "engineering_workbench", "mechanical_arm", false, false);
            case PROTO -> new Scene("precision_shaft*2 bearing_ring*2 brass_ingot*2", "body_prototype", "", false, false);
            case FARM -> new Scene("farm_rail", "farm_station", "minecraft:wheat", false, true);
            case AUTOMATE -> new Scene("minecraft:chest", "mechanical_arm", "induction_furnace", false, true);
            case PLANT -> new Scene("minecraft:chest", "crystallizer_controller", "raio", false, false);
            case RACK -> new Scene("motherboard_item cpu_tier1 ram_16gb drive_500gb", "datacenter_rack", "rack_cooler", true, true);
            case CORE -> new Scene("silicon_wafer cpu_tier1 network_cable", "neural_bench", "ai_core", false, false);
            case AI -> new Scene("ai_core datacenter_rack network_cable", "ai_terminal", "", false, true);
            case IMPLANT -> new Scene("neural_link_implant", "surgical_chamber", "minecraft:player_head", true, true);
            case UNIT -> new Scene("precision_shaft neural_drive", "body_prototype", "android_chassis", false, false);
            case UNIT_SKILL -> new Scene("chip_engineer chip_sentinel chip_companion", "android_chassis", "minecraft:experience_bottle", false, false);
            case MODULE -> new Scene("module_sensor module_shield module_legs", "android_skin_station", "android_chassis", false, false);
            case PILLAR -> new Scene("photonic_chip cymatic_chip echo_chip", "surgical_chamber", "minecraft:player_head", true, true);
            case SYNTHETIC -> new Scene("minecraft:player_head", "advanced_surgery_station", "cryo_chamber", false, true);
            case FLIGHT -> new Scene("", "sovereign_chestplate", "minecraft:elytra", false, false);
            case MARK -> new Scene("android_chassis", "arc_reactor_controller", "titanium_plate", false, false);
            case FORM -> new Scene("core_supercapacitor core_antimatter", "android_chassis", "exotic_isotope", false, false);
        };
    }

    private static float time() { return (Util.getMillis() % 1_000_000L) / 1000f; }

    /** Desenha a cena em (x, y). Os itens tocados pelo mouse vao para {@code hits} (x, y, item). */
    static void draw(GuiGraphics g, Font font, Diary.Step s, int x, int y, boolean done, List<DiaryScreen.Hit> hits) {
        g.fill(x, y, x + W, y + H, done ? 0xFFDDEBD6 : 0xFFEADFC6);
        for (int k = 9; k < W; k += 9) g.fill(x + k, y, x + k + 1, y + H, LINHA);
        for (int k = 9; k < H; k += 9) g.fill(x, y + k, x + W, y + k + 1, LINHA);
        dashed(g, x, y, W, H, done ? 0xFF5D8C55 : LAPIS);
        Scene c = of(s);
        int mid = x + W / 2, cy = y + H / 2 - 4;
        int[] l = column(g, font, c.left, x + 6, cy, hits), r = column(g, font, c.right, x + W - 24, cy, hits);
        for (int yy : l) arrow(g, x + 27, mid - 25, yy, 0);
        for (int yy : r) {
            if (c.in) arrow(g, x + W - 27, mid + 25, yy, 1);
            else arrow(g, mid + 25, x + W - 27, yy, 2);
        }
        ItemStack big = new ItemStack(Diary.item(c.center));
        model(g, big, mid, cy, c.center.equals("induction_furnace") || c.center.equals("engineering_workbench") ? 26 : 36);   // as de dois blocos
        hits.add(new DiaryScreen.Hit(mid - 18, cy - 18, 36, big));
        if (c.power) {                                                              // energia chega por baixo
            float up = time() * 1.4f % 1f;
            bolt(g, mid - 5, y + H - 20 - Math.round(up * 4), 2);
        }
        if (s == Diary.Step.ENERGY) bolt(g, mid - 5, y + 5 - Math.round(Mth.sin(time() * 4)), 2);
        label(g, font, s, ".left", x + 3, y + H - 11, false);
        label(g, font, s, ".right", x + W - 3, y + H - 11, true);
    }

    private static void label(GuiGraphics g, Font font, Diary.Step s, String side, int x, int y, boolean right) {
        String key = s.key() + side;
        if (!I18n.exists(key)) return;
        Component t = Component.translatable(key);
        g.drawString(font, t, right ? x - font.width(t) : x, y, side.equals(".left") ? 0xFFB3431C : 0xFF1F6FA8, false);
    }

    /** Itens empilhados numa coluna; devolve a altura de cada seta. */
    private static int[] column(GuiGraphics g, Font font, String ids, int x, int cy, List<DiaryScreen.Hit> hits) {
        if (ids.isEmpty()) return new int[0];
        if (ids.equals("raio")) {
            bolt(g, x, cy - 10, 3);
            return new int[]{cy};
        }
        List<ItemStack> all = new ArrayList<>();
        for (String s : ids.split(" ")) {
            int star = s.indexOf('*');
            Item i = Diary.item(star < 0 ? s : s.substring(0, star));
            if (i != null) all.add(new ItemStack(i, star < 0 ? 1 : Integer.parseInt(s.substring(star + 1))));
        }
        int[] at = new int[all.size()];
        int step = 20, top = cy - step * all.size() / 2 + 2;
        for (int k = 0; k < at.length; k++) {
            int yy = top + k * step;
            g.renderItem(all.get(k), x, yy);
            g.renderItemDecorations(font, all.get(k), x, yy);
            hits.add(new DiaryScreen.Hit(x, yy, 16, all.get(k)));
            at[k] = yy + 8;
        }
        return at;
    }

    /** Seta tracejada que anda no sentido do que se move. */
    private static void arrow(GuiGraphics g, int from, int to, int y, int kind) {
        int dir = to > from ? 1 : -1, len = Math.abs(to - from);
        int shift = (int) (time() * 12) % 6;
        int color = kind == 1 ? 0xFF1F6FA8 : kind == 2 ? 0xFF3F7D3A : 0xFFB3431C;
        for (int k = 0; k < len - 3; k++) {
            if (Math.floorMod(k - shift, 6) >= 4) continue;
            int xx = from + dir * k;
            g.fill(xx, y, xx + 1, y + 1, color);
        }
        for (int k = 0; k < 3; k++) g.fill(to - dir * k, y - k, to - dir * k + 1, y + k + 1, color);
    }

    static void dashed(GuiGraphics g, int x, int y, int w, int h, int c) {
        for (int k = 0; k < w; k += 6) {
            g.fill(x + k, y, Math.min(x + w, x + k + 4), y + 1, c);
            g.fill(x + k, y + h - 1, Math.min(x + w, x + k + 4), y + h, c);
        }
        for (int k = 0; k < h; k += 6) {
            g.fill(x, y + k, x + 1, Math.min(y + h, y + k + 4), c);
            g.fill(x + w - 1, y + k, x + w, Math.min(y + h, y + k + 4), c);
        }
    }

    static void bolt(GuiGraphics g, int x, int y, int px) {
        for (int pass = 0; pass < 2; pass++)
            for (int r = 0; r < BOLT.length; r++) for (int c = 0; c < 5; c++) {
                if (BOLT[r].charAt(c) != '#') continue;
                int xx = x + c * px, yy = y + r * px, b = pass == 0 ? 1 : 0;
                g.fill(xx - b, yy - b, xx + px + b, yy + px + b, pass == 0 ? RAIO_BORDA : RAIO);
            }
    }

    /** O bloco em 3D, balancando para os dois lados com a frente virada para quem le; item chato vira icone grande. */
    static void model(GuiGraphics g, ItemStack s, int cx, int cy, int size) {
        Minecraft mc = Minecraft.getInstance();
        BakedModel m = mc.getItemRenderer().getModel(s, mc.level, null, 0);
        if (!m.isGui3d()) {
            float k = size / 16f;
            g.pose().pushPose();
            g.pose().translate(cx - size / 2f, cy - size / 2f + Mth.sin(time() * 2) * 1.5f, 0);
            g.pose().scale(k, k, 1f);
            g.renderItem(s, 0, 0);
            g.pose().popPose();
            return;
        }
        g.flush();
        g.pose().pushPose();
        g.pose().translate(cx, cy, 150);
        g.pose().mulPoseMatrix(new Matrix4f().scaling(1f, -1f, 1f));
        g.pose().scale(size, size, size);
        g.pose().mulPose(Axis.XP.rotationDegrees(24));
        g.pose().mulPose(Axis.YP.rotationDegrees(180 + 35 * Mth.sin(time() * .8f)));
        Lighting.setupFor3DItems();
        mc.getItemRenderer().render(s, ItemDisplayContext.NONE, false, g.pose(), g.bufferSource(), 0xF000F0, OverlayTexture.NO_OVERLAY, m);
        g.flush();
        g.pose().popPose();
    }
}
