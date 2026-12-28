package com.modtek.sovereign.client;

import com.modtek.ModTek;
import com.modtek.sovereign.energy.ForgedMetal;
import com.modtek.sovereign.energy.MetalReserve;
import com.modtek.sovereign.item.SovereignArmorItem;
import com.modtek.sovereign.item.SovereignDamage;
import com.modtek.sovereign.registry.ModItems;
import com.modtek.surgery.BodyArmor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Medidor de metal liquido no canto da tela: uma gota da cor da liga e um tubo de vidro com o metal ondulando dentro.
 * O nivel anda suave; o que acabou de ser gasto fica um instante claro antes de sumir, e o que entrou acende o tubo.
 * Embaixo, quatro tracos: capacete, peitoral, calcas e botas (ou as partes do corpo), do verde ao vermelho.
 */
@Mod.EventBusSubscriber(modid = ModTek.MOD_ID, value = Dist.CLIENT)
public final class MetalHud {
    private static final int W = 104, HI = 9;
    private static final String[] DROP = {"....#....", "....#....", "...###...", "...###...", "..#####..", ".#######.", ".#######.", "#########", "#########", ".#######.", "..#####.."};
    private static final EquipmentSlot[] PIECES = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

    /** Nivel mostrado, rastro do gasto, brilho de quando entra metal, e o tempo do ultimo quadro. */
    private static float level = -1, trail, flash, last;

    private MetalHud() {
    }

    @SubscribeEvent
    public static void onGui(RenderGuiEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui || mc.options.renderDebug) return;
        ItemStack chest = BodyArmor.part(mc.player, EquipmentSlot.CHEST);
        if (!chest.is(ModItems.SOVEREIGN_CHESTPLATE.get())) {
            level = -1;
            return;
        }
        float t = mc.player.tickCount + event.getPartialTick(), amount = MetalReserve.get(chest) / MetalReserve.MAX;
        float dt = Mth.clamp(t - last, 0, 5);
        last = t;
        if (level < 0) level = trail = amount;
        if (amount > level + .004f) flash = 1;
        level += (amount - level) * Math.min(1, dt * .25f);
        trail = trail < level ? level : Math.max(level, trail - dt * .006f);
        flash = Math.max(0, flash - dt * .06f);
        draw(event.getGuiGraphics(), mc.font, 8, event.getGuiGraphics().guiHeight() - 30, t, chest, mc, amount);
    }

    private static void draw(GuiGraphics g, Font font, int x, int y, float t, ItemStack chest, Minecraft mc, float amount) {
        ForgedMetal m = ForgedMetal.of(chest);
        int[] ramp = m.ramp();
        boolean low = amount <= .2f;
        float beat = low ? .5f + .5f * Mth.sin(t * .35f) : 0;
        int glow = 0xFF000000 | m.glow(), edge = 0xFF000000 | MetalPaint.mix(MetalPaint.mix(ramp[1], ramp[2], .25f), 0xFF4A3C, beat), bx = x + 17, by = y + 9;

        for (int r = 0; r < DROP.length; r++) for (int c = 0; c < 9; c++) {                      // gota
            if (DROP[r].charAt(c) != '#') continue;
            boolean rim = r == 0 || r == DROP.length - 1 || c == 0 || c == 8 || DROP[r].charAt(c - 1) != '#' || DROP[r].charAt(c + 1) != '#' || DROP[r - 1].charAt(c) != '#' || DROP[r + 1].charAt(c) != '#';
            int col = rim ? ramp[0] : c < 4 && r > 4 && r < 8 ? ramp[2] : ramp[1];
            g.fill(x + 1 + c, y + 7 + r, x + 2 + c, y + 8 + r, 0xFF000000 | MetalPaint.mix(col, 0xFF4A3C, beat * .7f));
        }

        // tubo de vidro com cantos cortados
        g.fill(bx - 2, by, bx + W + 2, by + HI, 0xFF0C1016);
        g.fill(bx, by - 2, bx + W, by + HI + 2, 0xFF0C1016);
        g.fill(bx - 1, by - 1, bx + W + 1, by + HI + 1, 0xFF0C1016);
        g.fill(bx, by - 1, bx + W, by, edge);
        g.fill(bx, by + HI, bx + W, by + HI + 1, 0xFF000000 | MetalPaint.mix(edge & 0xFFFFFF, 0, .45f));
        g.fill(bx - 1, by, bx, by + HI, edge);
        g.fill(bx + W, by, bx + W + 1, by + HI, 0xFF000000 | MetalPaint.mix(edge & 0xFFFFFF, 0, .45f));
        g.fillGradient(bx, by, bx + W, by + HI, 0xFF151B24, 0xFF232C39);

        int fill = Math.round(W * level), ghost = Math.round(W * trail);
        if (ghost > fill) g.fill(bx + fill, by + 2, bx + ghost, by + HI - 1, 0x70000000 | m.glow());
        for (int i = 0; i < fill; i++) {
            float wave = Mth.sin(i * .16f + t * .13f) + .7f * Mth.sin(i * .37f - t * .09f);
            int lead = Math.max(0, 3 - (fill - i));                                                // a ponta e arredondada, como uma gota
            MetalPaint.column(g, bx + i, by + 1 + (wave > .7f ? 0 : 1) + lead, by + HI - lead / 2, i / (float) W, m, t);
        }
        // metal que o capacete e a capa recolhidos soltaram para o resto da armadura
        float freed = amount > 0 ? Math.min(1 - amount, MetalFlow.freed(mc.player, mc.getFrameTime())) : 0;
        int extra = Math.round(W * freed);
        for (int i = 0; i < extra; i += 2) g.fill(bx + fill + i, by + 4, bx + fill + i + 1, by + 6, glow);
        for (int i = 1; i < 4; i++) g.fill(bx + W * i / 4, by + HI - 3, bx + W * i / 4 + 1, by + HI, 0x70000000);
        g.fill(bx + 1, by + 1, bx + W - 1, by + 2, 0x38FFFFFF);                                    // reflexo do vidro
        if (flash > .02f) g.fill(bx, by, bx + W, by + HI, (int) (flash * 110) << 24 | m.glow());

        Component name = MetalPaint.name(m);
        small(g, font, name, bx, y - 1, 0xFF000000 | MetalPaint.mix(ramp[2], 0xFFFFFF, .3f));
        String pct = Math.round(amount * 100) + "%";
        int px = bx + W - font.width(pct);
        g.drawString(font, pct, px, y - 2, low ? 0xFF000000 | MetalPaint.mix(0xFF8A80, 0xFFFFFF, beat * .5f) : 0xFFF2F5F8, true);
        if (freed > .005f) {
            String s = "+" + Math.round(freed * 100) + "%";
            small(g, font, Component.literal(s), px - 4 - Math.round(font.width(s) * .75f), y - 1, glow);
        }

        for (int i = 0; i < 4; i++) {                                                             // estado das pecas
            ItemStack s = BodyArmor.part(mc.player, PIECES[i]);
            int w = W / 4 - 2, sx = bx + i * (W / 4) + 1, sy = by + HI + 3;
            g.fill(sx - 1, sy - 1, sx + w + 1, sy + 3, 0xC00C1016);
            if (!(s.getItem() instanceof SovereignArmorItem)) continue;
            float k = 1 - s.getDamageValue() / (float) Math.max(1, s.getMaxDamage());
            boolean hole = SovereignDamage.isDamaged(s, mc.player.level());
            int col = hole ? 0xFF000000 | MetalPaint.mix(0xFF4A3C, 0x401410, .5f + .5f * Mth.sin(t * .4f)) : MetalPaint.health(k);
            g.fill(sx, sy, sx + Math.max(1, Math.round(w * k)), sy + 2, col);
        }
        if (amount <= .3f) small(g, font, Component.translatable("hud.modtek.metal.refill", MetalPaint.name(m.refill())), x, y - 11, 0xFFFFC44D);
    }

    private static void small(GuiGraphics g, Font font, Component s, int x, int y, int color) {
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(.75f, .75f, 1);
        g.drawString(font, s, 0, 0, color, true);
        g.pose().popPose();
    }
}
