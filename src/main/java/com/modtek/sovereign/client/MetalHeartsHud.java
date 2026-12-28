package com.modtek.sovereign.client;

import com.modtek.ModTek;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Os corações de metal: um coração novo, de placas de aço rebitadas com um núcleo azul aceso, que ocupa só os
 * espaços vazios da barra de vida (nunca uma fileira a mais) e esvazia a cada golpe.
 */
@Mod.EventBusSubscriber(modid = ModTek.MOD_ID, value = Dist.CLIENT)
public final class MetalHeartsHud {
    private static float pool;
    private static long until;

    private static final String[] SHAPE = {
            ".##...##.",
            "#########",
            "#########",
            "#########",
            "#########",
            ".#######.",
            "..#####..",
            "...###...",
            "....#...."};

    private MetalHeartsHud() {
    }

    public static void set(float hp, int ticks) {
        pool = hp;
        Minecraft mc = Minecraft.getInstance();
        until = mc.level == null ? 0L : mc.level.getGameTime() + ticks;
    }

    /** Se há corações de metal ocupando a barra agora. */
    public static boolean active() {
        Minecraft mc = Minecraft.getInstance();
        return pool > 0.0F && mc.level != null && mc.level.getGameTime() < until;
    }

    @SubscribeEvent
    public static void onOverlay(RenderGuiOverlayEvent.Post event) {
        if (event.getOverlay() != VanillaGuiOverlay.PLAYER_HEALTH.type()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        if (player == null || mc.level == null || mc.options.hideGui || pool <= 0.0F || mc.level.getGameTime() >= until) {
            return;
        }
        int health = Mth.ceil(player.getHealth());
        int max = Mth.ceil(player.getMaxHealth());
        // Nunca mais do que falta para a barra cheia
        int fill = Math.min(Mth.ceil(pool), Math.max(0, max - health));
        if (fill <= 0) {
            return;
        }
        long left = until - mc.level.getGameTime();
        boolean fading = left < 60 && (left / 4) % 2 == 0;
        GuiGraphics g = event.getGuiGraphics();
        int rows = Mth.ceil(max / 20.0F);
        int rowHeight = Math.max(10 - (rows - 2), 3);
        int left0 = g.guiWidth() / 2 - 91, top = g.guiHeight() - 39;
        float time = (player.tickCount + event.getPartialTick()) * 0.12F;
        for (int i = 0; i < Mth.ceil(max / 2.0F); i++) {
            int lo = Math.max(2 * i, health), hi = Math.min(2 * i + 2, health + fill);
            if (hi <= lo) {
                continue;
            }
            // Parte do coração que o metal ocupa: o lado direito se a vida ocupa a esquerda
            int from = lo > 2 * i ? 5 : 0, to = hi < 2 * i + 2 ? 4 : 8;
            heart(g, left0 + i % 10 * 8, top - i / 10 * rowHeight, from, to, time + i * 0.6F, fading);
        }
    }

    private static boolean solid(int r, int c) {
        return r >= 0 && r < 9 && c >= 0 && c < 9 && SHAPE[r].charAt(c) == '#';
    }

    private static void heart(GuiGraphics g, int x, int y, int from, int to, float time, boolean fading) {
        for (int r = 0; r < 9; r++) {
            for (int c = from; c <= to; c++) {
                if (!solid(r, c)) {
                    continue;
                }
                boolean edge = !solid(r - 1, c) || !solid(r + 1, c) || !solid(r, c - 1) || !solid(r, c + 1);
                // Aço escovado, mais claro no alto
                float shade = 0.95F - r * 0.075F;
                int red = (int) (shade * 150), green = (int) (shade * 168), blue = (int) (shade * 198);
                // Emendas das placas: uma linha no meio e outra atravessando o alto
                if (c == 4 && r >= 2 || r == 3 && (c == 2 || c == 6)) {
                    red *= 0.6F;
                    green *= 0.62F;
                    blue *= 0.7F;
                }
                // Rebites
                if ((r == 2 && (c == 1 || c == 7)) || (r == 5 && (c == 3 || c == 5))) {
                    red = green = blue = 235;
                }
                // O núcleo azul aceso no centro do coração, pulsando
                if (r >= 3 && r <= 4 && c >= 3 && c <= 5 && !(c == 3 && r == 4 || c == 5 && r == 4)) {
                    float pulse = 0.65F + 0.35F * (float) Math.sin(time * 1.6F);
                    red = (int) (60 + 90 * pulse);
                    green = (int) (170 + 85 * pulse);
                    blue = 255;
                }
                if (edge) {
                    red = (int) (red * 0.45F);
                    green = (int) (green * 0.5F);
                    blue = (int) (blue * 0.6F);
                }
                if (fading) {
                    red /= 2;
                    green /= 2;
                    blue /= 2;
                }
                g.fill(x + c, y + r, x + c + 1, y + r + 1, 0xFF000000 | Mth.clamp(red, 0, 255) << 16 | Mth.clamp(green, 0, 255) << 8 | Mth.clamp(blue, 0, 255));
            }
        }
    }
}
