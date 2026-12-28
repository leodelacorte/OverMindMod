package com.modtek.ai.client;

import static com.modtek.datacenter.client.Era3Gui.*;

import com.modtek.ai.AiSiteDesign;
import com.modtek.datacenter.HardwarePart;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/**
 * Renderizador WYSIWYG compartilhado entre:
 * - o preview ao vivo no Editor Web do Terminal de IA;
 * - o viewport real do Navegador dentro do Monitor do PC.
 *
 * Suporta scroll vertical suave abaixo da navbar fixa e centralizacao dinamica do Hero.
 */
@OnlyIn(Dist.CLIENT)
public final class AiSiteRenderer {
    public static final int CANVAS_W = 260;
    public static final int CANVAS_H = 132;
    private static final int NAV_H = 13;

    /** Hitboxes interativas em coordenadas do canvas logico (CANVAS_W x CANVAS_H). */
    public static final class HitMap {
        public int ctaX, ctaY, ctaW, ctaH;
        public int chatX, chatY, chatW, chatH;
        public int plantsX, plantsY, plantsW, plantsH;
        public int navHomeX, navHomeW, navSobreX, navSobreW, navStatusX, navStatusW, navMuralX, navMuralW;

        public void reset() {
            ctaW = ctaH = chatW = chatH = plantsW = plantsH = 0;
            navHomeW = navSobreW = navStatusW = navMuralW = 0;
        }

        public static boolean hitNav(double cx, double cy, int x, int w) {
            return w > 0 && cy >= 0 && cy < NAV_H && cx >= x && cx < x + w;
        }

        public static boolean hit(double cx, double cy, int x, int y, int w, int h) {
            return w > 0 && h > 0 && cy >= NAV_H && cx >= x && cx < x + w && cy >= y && cy < y + h;
        }
    }

    /** Dados ao vivo mostrados nos widgets dinamicos (no preview do terminal usa placeholders). */
    public record LiveData(
            boolean online,
            int version,
            int latency,
            int runningRacks,
            int totalRacks,
            long ramGb,
            long vramGb,
            long storageGb,
            int cpu,
            int totalOutput,
            int plantCount,
            int visits
    ) {
        public static LiveData preview(int version, int runningRacks, int totalRacks, long ram, long vram, long storage, int cpu) {
            return new LiveData(true, Math.max(1, version), 6, runningRacks, totalRacks, ram, vram, storage, cpu, 1240, 3, 42);
        }
    }

    private AiSiteRenderer() {}

    /**
     * Renderiza o site e retorna o scroll maximo (em pixels logicos do canvas; 0 se couber inteiro).
     * subPage: 0 = Inicio, 1 = /sobre, 2 = /status, 3 = /mural.
     */
    public static int render(GuiGraphics g, Font font, AiSiteDesign site, LiveData live,
                             int destX, int destY, int destW, int destH, long time,
                             int scrollY, HitMap hits, int mouseCanvasX, int mouseCanvasY) {
        return render(g, font, site, live, destX, destY, destW, destH, time, scrollY, 0, java.util.List.of(), hits, mouseCanvasX, mouseCanvasY);
    }

    public static int render(GuiGraphics g, Font font, AiSiteDesign site, LiveData live,
                             int destX, int destY, int destW, int destH, long time,
                             int scrollY, int subPage, HitMap hits, int mouseCanvasX, int mouseCanvasY) {
        return render(g, font, site, live, destX, destY, destW, destH, time, scrollY, subPage, java.util.List.of(), hits, mouseCanvasX, mouseCanvasY);
    }

    public static int render(GuiGraphics g, Font font, AiSiteDesign site, LiveData live,
                             int destX, int destY, int destW, int destH, long time,
                             int scrollY, int subPage, java.util.List<String> guestbook,
                             HitMap hits, int mouseCanvasX, int mouseCanvasY) {
        if (hits != null) hits.reset();
        float sx = destW / (float) CANVAS_W;
        float sy = destH / (float) CANVAS_H;
        outer = Math.min(sx, sy);

        int contentTotalH = subPage == 0 ? measureContentHeight(site) : 0;
        int visibleH = CANVAS_H - NAV_H - 4;
        int maxScroll = Math.max(0, contentTotalH - visibleH);
        int clampedScroll = Math.max(0, Math.min(scrollY, maxScroll));

        int fg = site.isLightBg() ? 0xFF1A2430 : 0xFFEAF2F8;
        int muted = site.isLightBg() ? 0xFF566678 : 0xFF93A6B8;
        int cardBg = site.isLightBg() ? 0xDDE0E8F0 : 0xCC121E28;
        int cardBorder = (site.primaryColor() & 0x00FFFFFF) | 0x88000000;

        // 1. Background + Sidebar rail + Scrollable blocks (clipped below navbar)
        int navDestY = destY + Math.round(NAV_H * sy);
        g.enableScissor(destX, destY, destX + destW, destY + destH);
        g.pose().pushPose();
        g.pose().translate(destX, destY, 0);
        g.pose().scale(sx, sy, 1f);
        drawBackground(g, site, time);

        int padX = 8;
        int contentX = padX;
        int contentW = CANVAS_W - padX * 2 - (maxScroll > 0 ? 5 : 0);

        if (site.layout() == AiSiteDesign.LAYOUT_SIDEBAR) {
            int railW = 68;
            g.fill(0, NAV_H, railW, CANVAS_H, mix(site.bgColor(), site.primaryColor(), 0.10f));
            g.fill(railW - 1, NAV_H, railW, CANVAS_H, cardBorder);
            drawLogo(g, 22, 22, 24, site.logo(), site.primaryColor(), site.accentColor());
            centered(g, font, Component.literal(trim(site.title(), 13)), railW / 2, 52, fg, 0.5f);
            g.fill(10, 62, railW - 10, 63, cardBorder);
            text(g, font, Component.literal("STATUS"), 8, 69, muted, 0.42f);
            text(g, font, Component.literal(live.online() ? "ONLINE" : "OFFLINE"), 8, 77, live.online() ? VERDE : VERMELHO, 0.5f);
            text(g, font, Component.literal(com.modtek.core.Lang.of("text.modtek.site.latency")), 8, 88, muted, 0.42f);
            text(g, font, Component.literal(live.latency() + " ms"), 8, 96, site.accentColor(), 0.5f);
            text(g, font, Component.literal("RACKS"), 8, 107, muted, 0.42f);
            text(g, font, Component.literal(live.runningRacks() + "/" + live.totalRacks()), 8, 115, fg, 0.5f);
            contentX = railW + 7;
            contentW = CANVAS_W - contentX - 7 - (maxScroll > 0 ? 4 : 0);
        }
        g.pose().popPose();
        g.disableScissor();

        // 2. Scrollable content area (scissored strictly below the sticky navbar!)
        g.enableScissor(destX, navDestY, destX + destW, destY + destH);
        g.pose().pushPose();
        g.pose().translate(destX, destY, 0);
        g.pose().scale(sx, sy, 1f);

        int curY = NAV_H + 4 - clampedScroll;

        if (subPage == 1) {
            // /sobre — Ficha institucional do site
            g.fill(contentX, curY, contentX + contentW, curY + 26, cardBg);
            g.fill(contentX, curY, contentX + 3, curY + 26, site.primaryColor());
            text(g, font, Component.literal(com.modtek.core.Lang.of("text.modtek.site.about_of", site.title())), contentX + 8, curY + 4, site.accentColor(), 0.72f);
            text(g, font, Component.literal(com.modtek.ai.AiSiteDesign.shown(site.subtitle())), contentX + 8, curY + 14, muted, 0.48f);
            curY += 32;
            g.fill(contentX, curY, contentX + contentW, curY + 34, cardBg);
            text(g, font, Component.literal(com.modtek.core.Lang.of("text.modtek.site.domain", site.domain())), contentX + 8, curY + 5, fg, 0.5f);
            text(g, font, Component.literal(com.modtek.core.Lang.of("text.modtek.site.model", live.version())), contentX + 8, curY + 14, site.accentColor(), 0.48f);
            text(g, font, Component.literal(com.modtek.core.Lang.of("text.modtek.site.cluster", live.runningRacks(), live.totalRacks())), contentX + 8, curY + 23, muted, 0.48f);
        } else if (subPage == 2) {
            // /status — Telemetria tecnica do cluster
            g.fill(contentX, curY, contentX + contentW, curY + 14, cardBg);
            g.fill(contentX + 4, curY + 5, contentX + 8, curY + 9, live.online() ? VERDE : VERMELHO);
            text(g, font, Component.literal(com.modtek.core.Lang.of("text.modtek.site.tech") + " · " + (live.online() ? "ONLINE" : "OFFLINE") + " (" + live.latency() + " ms)"), contentX + 12, curY + 4, fg, 0.5f);
            curY += 18;
            String[][] rows = {
                    {"RAM", HardwarePart.gb(live.ramGb()), "VRAM", HardwarePart.gb(live.vramGb())},
                    {com.modtek.core.Lang.of("text.modtek.site.disk"), HardwarePart.gb(live.storageGb()), "CPU", live.cpu() + " pts"},
                    {com.modtek.core.Lang.of("text.modtek.site.plants"), String.valueOf(live.plantCount()), com.modtek.core.Lang.of("text.modtek.site.output"), "+" + live.totalOutput() + " FE/t"}
            };
            for (String[] row : rows) {
                int hw = (contentW - 4) / 2;
                g.fill(contentX, curY, contentX + hw, curY + 20, cardBg);
                g.fill(contentX, curY + 19, contentX + hw, curY + 20, site.primaryColor());
                text(g, font, Component.literal(row[0]), contentX + 5, curY + 3, muted, 0.42f);
                text(g, font, Component.literal(row[1]), contentX + 5, curY + 10, fg, 0.55f);
                g.fill(contentX + hw + 4, curY, contentX + contentW, curY + 20, cardBg);
                g.fill(contentX + hw + 4, curY + 19, contentX + contentW, curY + 20, site.accentColor());
                text(g, font, Component.literal(row[2]), contentX + hw + 9, curY + 3, muted, 0.42f);
                text(g, font, Component.literal(row[3]), contentX + hw + 9, curY + 10, fg, 0.55f);
                curY += 23;
            }
        } else if (subPage == 3) {
            // /mural — Mural visual de recados da rede
            g.fill(contentX, curY, contentX + contentW, curY + 14, cardBg);
            g.fill(contentX, curY, contentX + 3, curY + 14, site.accentColor());
            int count = guestbook != null ? guestbook.size() : 0;
            text(g, font, Component.literal(com.modtek.core.Lang.of("text.modtek.site.wall", count)), contentX + 7, curY + 4, site.accentColor(), 0.48f);
            curY += 17;
            if (guestbook == null || guestbook.isEmpty()) {
                g.fill(contentX, curY, contentX + contentW, curY + 24, cardBg);
                centered(g, font, Component.literal(com.modtek.core.Lang.of("text.modtek.site.wall_none")), contentX + contentW / 2, curY + 6, muted, 0.46f);
                centered(g, font, Component.literal(com.modtek.core.Lang.of("text.modtek.site.wall_write")), contentX + contentW / 2, curY + 14, site.accentColor(), 0.42f);
            } else {
                int from = Math.max(0, guestbook.size() - 5);
                for (int i = guestbook.size() - 1; i >= from; i--) {
                    String rawMsg = guestbook.get(i);
                    int colon = rawMsg.indexOf(':');
                    String author = colon > 0 ? rawMsg.substring(0, colon) : com.modtek.core.Lang.of("text.modtek.site.visitor");
                    String body = colon > 0 ? rawMsg.substring(colon + 1).trim() : rawMsg;
                    g.fill(contentX, curY, contentX + contentW, curY + 14, cardBg);
                    g.fill(contentX, curY, contentX + 2, curY + 14, site.primaryColor());
                    text(g, font, Component.literal(trim(author, 14) + ": "), contentX + 5, curY + 4, site.accentColor(), 0.42f);
                    int authorOff = Math.round(font.width(trim(author, 14) + ": ") * 0.42f);
                    text(g, font, Component.literal(trim(body, 42)), contentX + 5 + authorOff, curY + 4, fg, 0.42f);
                    curY += 16;
                }
            }
        } else {
        for (byte raw : site.blockOrder()) {
            int blk = raw;
            if (!site.isBlockEnabled(blk)) continue;
            int bh = blockHeight(site, blk);

            // Skip blocks completely outside viewport
            if (curY + bh >= NAV_H && curY <= CANVAS_H) {
                switch (blk) {
                    case AiSiteDesign.BLK_HERO -> {
                        if (site.layout() == AiSiteDesign.LAYOUT_CENTER) {
                            int logoSz = 14;
                            int gap = 5;
                            int rawTitleW = Math.max(1, font.width(site.title()));
                            float tScale = Math.min(0.92f, (contentW - logoSz - gap - 8) / (float) rawTitleW);
                            tScale = Math.max(0.45f, tScale);
                            int scaledTitleW = Math.round(rawTitleW * tScale);
                            int totalW = logoSz + gap + scaledTitleW;
                            int startX = contentX + (contentW - totalW) / 2;
                            drawLogo(g, startX, curY + 1, logoSz, site.logo(), site.primaryColor(), site.accentColor());
                            int titleY = curY + 1 + Math.max(0, (logoSz - Math.round(8 * tScale)) / 2);
                            text(g, font, Component.literal(site.title()), startX + logoSz + gap, titleY, site.accentColor(), tScale);

                            int rawSubW = Math.max(1, font.width(com.modtek.ai.AiSiteDesign.shown(site.subtitle())));
                            float sScale = Math.min(0.52f, (contentW - 6) / (float) rawSubW);
                            sScale = Math.max(0.38f, sScale);
                            centered(g, font, Component.literal(com.modtek.ai.AiSiteDesign.shown(site.subtitle())), contentX + contentW / 2, curY + 18, muted, sScale);
                        } else {
                            if (site.layout() == AiSiteDesign.LAYOUT_CARDS) {
                                g.fill(contentX, curY, contentX + contentW, curY + bh, cardBg);
                                g.fill(contentX, curY, contentX + 3, curY + bh, site.primaryColor());
                            }
                            int rawTitleW = Math.max(1, font.width(site.title()));
                            float tScale = Math.min(0.85f, (contentW - 12) / (float) rawTitleW);
                            tScale = Math.max(0.45f, tScale);
                            int rawSubW = Math.max(1, font.width(com.modtek.ai.AiSiteDesign.shown(site.subtitle())));
                            float sScale = Math.min(0.48f, (contentW - 12) / (float) rawSubW);
                            sScale = Math.max(0.38f, sScale);
                            text(g, font, Component.literal(site.title()), contentX + 7, curY + 3, site.accentColor(), tScale);
                            text(g, font, Component.literal(com.modtek.ai.AiSiteDesign.shown(site.subtitle())), contentX + 7, curY + 13, muted, sScale);
                        }
                    }
                    case AiSiteDesign.BLK_STATUS -> {
                        g.fill(contentX, curY, contentX + contentW, curY + bh, cardBg);
                        g.fill(contentX, curY, contentX + contentW, curY + 1, cardBorder);
                        g.fill(contentX + 4, curY + 4, contentX + 8, curY + 8, live.online() ? VERDE : VERMELHO);
                        String statusTxt = (live.online() ? "ONLINE" : "OFFLINE") + "  •  " + com.modtek.core.Lang.of("text.modtek.site.ai_v", live.version()) + "  •  " + live.latency() + " ms";
                        text(g, font, Component.literal(statusTxt), contentX + 12, curY + 3, fg, 0.48f);
                    }
                    case AiSiteDesign.BLK_WAVE -> {
                        g.fill(contentX, curY, contentX + contentW, curY + bh, mix(site.bgColor(), 0xFF000000, site.isLightBg() ? 0.08f : 0.25f));
                        for (int i = 2; i < contentW - 2; i += 3) {
                            double v = Math.sin((i + time * 1.8) * 0.09) * Math.cos(i * 0.04 + time * 0.05);
                            int barH = (int) Math.max(2, Math.round(Math.abs(v) * (bh - 4)));
                            g.fill(contentX + i, curY + bh - 2 - barH, contentX + i + 2, curY + bh - 2, mix(site.primaryColor(), site.bgColor(), 0.35f));
                            g.fill(contentX + i, curY + bh - 2 - barH, contentX + i + 2, curY + bh - 1 - barH, site.accentColor());
                        }
                    }
                    case AiSiteDesign.BLK_STATS -> {
                        int cols = 3, gap = 3;
                        int cw = (contentW - gap * (cols - 1)) / cols;
                        String[][] items = {
                                {"RAM", HardwarePart.gb(live.ramGb())},
                                {"VRAM", HardwarePart.gb(live.vramGb())},
                                {com.modtek.core.Lang.of("text.modtek.site.disk"), HardwarePart.gb(live.storageGb())}
                        };
                        for (int i = 0; i < cols; i++) {
                            int bx = contentX + i * (cw + gap);
                            g.fill(bx, curY, bx + cw, curY + bh, cardBg);
                            g.fill(bx, curY + bh - 1, bx + cw, curY + bh, site.primaryColor());
                            text(g, font, Component.literal(items[i][0]), bx + 4, curY + 3, muted, 0.42f);
                            text(g, font, Component.literal(items[i][1]), bx + 4, curY + 10, fg, 0.52f);
                        }
                    }
                    case AiSiteDesign.BLK_CTA -> {
                        int bw = Math.min(contentW, Math.max(82, font.width(com.modtek.ai.AiSiteDesign.shown(site.ctaText())) + 20));
                        int bx = site.layout() == AiSiteDesign.LAYOUT_CENTER ? contentX + (contentW - bw) / 2 : contentX;
                        boolean hov = hits != null && HitMap.hit(mouseCanvasX, mouseCanvasY, bx, curY, bw, bh);
                        int fill = hov ? mix(site.primaryColor(), 0xFFFFFFFF, 0.25f) : site.primaryColor();
                        g.fill(bx, curY, bx + bw, curY + bh, fill);
                        g.fill(bx, curY + bh - 2, bx + bw, curY + bh, site.accentColor());
                        int btnText = luminance(fill) > 155 ? 0xFF0E1620 : 0xFFFFFFFF;
                        centered(g, font, Component.literal(com.modtek.ai.AiSiteDesign.shown(site.ctaText())), bx + bw / 2, curY + 4, btnText, 0.55f);
                        if (hits != null) {
                            hits.ctaX = bx; hits.ctaY = curY; hits.ctaW = bw; hits.ctaH = bh;
                        }
                    }
                    case AiSiteDesign.BLK_CHAT -> {
                        boolean hov = hits != null && HitMap.hit(mouseCanvasX, mouseCanvasY, contentX, curY, contentW, bh);
                        g.fill(contentX, curY, contentX + contentW, curY + bh, hov ? mix(cardBg, site.primaryColor(), 0.2f) : cardBg);
                        g.fill(contentX, curY, contentX + 2, curY + bh, site.accentColor());
                        text(g, font, Component.literal(com.modtek.core.Lang.of("text.modtek.site.ask")), contentX + 6, curY + 5, muted, 0.48f);
                        text(g, font, Component.literal(com.modtek.core.Lang.of("text.modtek.site.open")), contentX + contentW - 30, curY + 5, site.accentColor(), 0.46f);
                        if (hits != null) {
                            hits.chatX = contentX; hits.chatY = curY; hits.chatW = contentW; hits.chatH = bh;
                        }
                    }
                    case AiSiteDesign.BLK_PLANTS -> {
                        boolean hov = hits != null && HitMap.hit(mouseCanvasX, mouseCanvasY, contentX, curY, contentW, bh);
                        g.fill(contentX, curY, contentX + contentW, curY + bh, hov ? mix(cardBg, site.primaryColor(), 0.2f) : cardBg);
                        g.fill(contentX, curY, contentX + 2, curY + bh, AMBAR);
                        String txt = com.modtek.core.Lang.of("text.modtek.site.plants_n", live.plantCount(), live.totalOutput());
                        text(g, font, Component.literal(txt), contentX + 6, curY + 5, fg, 0.48f);
                        text(g, font, Component.literal(com.modtek.core.Lang.of("text.modtek.site.see")), contentX + contentW - 22, curY + 5, AMBAR, 0.46f);
                        if (hits != null) {
                            hits.plantsX = contentX; hits.plantsY = curY; hits.plantsW = contentW; hits.plantsH = bh;
                        }
                    }
                    case AiSiteDesign.BLK_TEXT -> {
                        g.fill(contentX, curY, contentX + contentW, curY + bh, cardBg);
                        g.fill(contentX, curY, contentX + 2, curY + bh, site.primaryColor());
                        java.util.List<net.minecraft.util.FormattedCharSequence> wrapped =
                                font.split(Component.literal(com.modtek.ai.AiSiteDesign.shown(site.bodyText())), Math.round((contentW - 12) / 0.5f));
                        int lines = Math.min(2, wrapped.size());
                        for (int li = 0; li < lines; li++) {
                            StringBuilder line = new StringBuilder();
                            wrapped.get(li).accept((at, style, c) -> { line.appendCodePoint(c); return true; });
                            text(g, font, Component.literal(line.toString()), contentX + 6, curY + 4 + li * 7, fg, 0.45f);
                        }
                    }
                    case AiSiteDesign.BLK_SHOWCASE -> {
                        int cols = 3, gap = 3;
                        int cw = (contentW - gap * (cols - 1)) / cols;
                        // Showcase uses player's independently chosen preset (0..3)!
                        net.minecraft.world.item.ItemStack[] items = switch (site.showcasePreset()) {
                            case 1 -> new net.minecraft.world.item.ItemStack[]{
                                    new net.minecraft.world.item.ItemStack(com.modtek.core.ModItems.SUPERCRITICAL_CONTROLLER.get()),
                                    new net.minecraft.world.item.ItemStack(com.modtek.core.ModItems.ELECTROCHEM_CONTROLLER.get()),
                                    new net.minecraft.world.item.ItemStack(com.modtek.core.ModItems.ARC_REACTOR_CONTROLLER.get())
                            };
                            case 2 -> new net.minecraft.world.item.ItemStack[]{
                                    new net.minecraft.world.item.ItemStack(com.modtek.core.ModItems.NEURAL_LINK_IMPLANT.get()),
                                    new net.minecraft.world.item.ItemStack(com.modtek.core.ModItems.EXO_SERVO_IMPLANT.get()),
                                    new net.minecraft.world.item.ItemStack(com.modtek.core.ModItems.OPTIC_HUD_IMPLANT.get())
                            };
                            case 3 -> new net.minecraft.world.item.ItemStack[]{
                                    new net.minecraft.world.item.ItemStack(com.modtek.core.ModItems.BRASS_INGOT.get()),
                                    new net.minecraft.world.item.ItemStack(com.modtek.core.ModItems.TITANIUM_INGOT.get()),
                                    new net.minecraft.world.item.ItemStack(com.modtek.core.ModItems.SILICON.get())
                            };
                            default -> new net.minecraft.world.item.ItemStack[]{
                                    new net.minecraft.world.item.ItemStack(com.modtek.core.ModItems.HARDWARE.get(HardwarePart.CPU_TIER2).get()),
                                    new net.minecraft.world.item.ItemStack(com.modtek.core.ModItems.HARDWARE.get(HardwarePart.GPU_512GB).get()),
                                    new net.minecraft.world.item.ItemStack(com.modtek.core.ModItems.EXOTIC_ISOTOPE.get())
                            };
                        };
                        for (int i = 0; i < 3; i++) {
                            int bx = contentX + i * (cw + gap);
                            g.fill(bx, curY, bx + cw, curY + bh, cardBg);
                            g.fill(bx, curY, bx + cw, curY + 1, cardBorder);
                            g.renderItem(items[i], bx + 4, curY + 3);
                            text(g, font, Component.literal(font.plainSubstrByWidth(items[i].getHoverName().getString(), Math.round((cw - 24) / 0.5f))), bx + 22, curY + 8, fg, 0.42f);
                        }
                    }
                    default -> {}
                }
            }
            curY += bh + 3;
        }
        }

        // Subtle scrollbar indicator when scrollable
        if (maxScroll > 0) {
            int trackX = CANVAS_W - 4;
            int trackY = NAV_H + 3;
            int trackH = CANVAS_H - NAV_H - 6;
            g.fill(trackX, trackY, trackX + 2, trackY + trackH, 0x44000000);
            int thumbH = Math.max(14, Math.round(trackH * (visibleH / (float) contentTotalH)));
            int thumbY = trackY + Math.round((trackH - thumbH) * (clampedScroll / (float) maxScroll));
            g.fill(trackX, thumbY, trackX + 2, thumbY + thumbH, site.primaryColor());
        }

        g.pose().popPose();
        g.disableScissor();

        // 3. Sticky top mini-navbar (always crisp on top!)
        g.enableScissor(destX, destY, destX + destW, destY + destH);
        g.pose().pushPose();
        g.pose().translate(destX, destY, 0);
        g.pose().scale(sx, sy, 1f);
        g.fill(0, 0, CANVAS_W, NAV_H, mix(site.bgColor(), site.primaryColor(), 0.16f));
        g.fill(0, NAV_H - 1, CANVAS_W, NAV_H, cardBorder);
        drawLogo(g, 5, 2, 9, site.logo(), site.primaryColor(), site.accentColor());
        text(g, font, Component.literal(trim(site.domain(), 13)), 18, 4, fg, 0.5f);
        // Subpage navigation links in navbar
        int lx = CANVAS_W - 146;
        text(g, font, Component.literal(com.modtek.core.Lang.of("text.modtek.site.home")), lx, 4, subPage == 0 ? site.accentColor() : muted, 0.46f);
        text(g, font, Component.literal(com.modtek.core.Lang.of("text.modtek.site.about")), lx + 24, 4, subPage == 1 ? site.accentColor() : muted, 0.46f);
        text(g, font, Component.literal("Status"), lx + 46, 4, subPage == 2 ? site.accentColor() : muted, 0.46f);
        text(g, font, Component.literal(com.modtek.core.Lang.of("text.modtek.site.wall_tab")), lx + 72, 4, subPage == 3 ? site.accentColor() : muted, 0.46f);
        if (hits != null) {
            hits.navHomeX = lx - 2; hits.navHomeW = 23;
            hits.navSobreX = lx + 22; hits.navSobreW = 22;
            hits.navStatusX = lx + 44; hits.navStatusW = 25;
            hits.navMuralX = lx + 70; hits.navMuralW = 24;
        }
        if (live.online()) {
            String badge = "v" + live.version() + " · " + live.visits();
            int badgeW = Math.round(font.width(badge) * 0.40f);
            int badgeX = Math.max(lx + 100, CANVAS_W - 5 - badgeW);
            g.fill(badgeX - 6, 4, badgeX - 2, 8, VERDE);
            text(g, font, Component.literal(badge), badgeX, 4, site.accentColor(), 0.40f);
        }
        g.pose().popPose();
        g.disableScissor();

        return maxScroll;
    }

    /** Quanto o site esta encolhido (1 = no Navegador do PC). */
    private static float outer = 1f;

    /**
     * Letra nitida contando com o encolhimento da amostra. Quando nem assim cabe (miniatura), vira uma barrinha do tamanho
     * da frase: letra maior que o lugar dela era o que fazia uma linha cair em cima da outra.
     */
    private static void text(GuiGraphics g, Font font, Component t, int x, int y, int color, float scale) {
        float real = com.modtek.core.client.GuiFx.crisp(scale * outer) / outer;
        if (real > scale * 1.3f) {
            int w = Math.round(font.width(t) * scale), h = Math.max(2, Math.round(5 * scale));
            g.fill(x, y + 1, x + w, y + 1 + h, color & 0x00FFFFFF | 0xA0000000);
            return;
        }
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(real, real, 1f);
        g.drawString(font, t, 0, 0, color, false);
        g.pose().popPose();
    }

    private static void centered(GuiGraphics g, Font font, Component t, int cx, int y, int color, float scale) {
        float real = com.modtek.core.client.GuiFx.crisp(scale * outer) / outer;
        text(g, font, t, Math.round(cx - font.width(t) * (real > scale * 1.3f ? scale : real) / 2), y, color, scale);
    }

    private static int blockHeight(AiSiteDesign site, int blk) {
        return switch (blk) {
            case AiSiteDesign.BLK_HERO -> site.layout() == AiSiteDesign.LAYOUT_CENTER ? 28 : 22;
            case AiSiteDesign.BLK_STATUS -> 11;
            case AiSiteDesign.BLK_WAVE -> 16;
            case AiSiteDesign.BLK_STATS -> 20;
            case AiSiteDesign.BLK_CTA -> 14;
            case AiSiteDesign.BLK_CHAT, AiSiteDesign.BLK_PLANTS -> 15;
            case AiSiteDesign.BLK_TEXT -> 18;
            case AiSiteDesign.BLK_SHOWCASE -> 22;
            default -> 0;
        };
    }

    private static int measureContentHeight(AiSiteDesign site) {
        int h = 4;
        for (byte raw : site.blockOrder()) {
            if (site.isBlockEnabled(raw)) h += blockHeight(site, raw) + 3;
        }
        return h;
    }

    private static void drawBackground(GuiGraphics g, AiSiteDesign site, long time) {
        g.fill(0, 0, CANVAS_W, CANVAS_H, site.bgColor());
        int lineCol = mix(site.bgColor(), site.primaryColor(), site.isLightBg() ? 0.14f : 0.18f);
        if (site.bgStyle() == AiSiteDesign.BG_GRID) {
            for (int x = 12; x < CANVAS_W; x += 12) g.fill(x, 0, x + 1, CANVAS_H, lineCol);
            for (int y = 12; y < CANVAS_H; y += 12) g.fill(0, y, CANVAS_W, y + 1, lineCol);
        } else if (site.bgStyle() == AiSiteDesign.BG_WAVES) {
            for (int x = 0; x < CANVAS_W; x += 4) {
                int wy = 32 + (int) (Math.sin((x + time * 1.4) * 0.04) * 8);
                g.fill(x, wy, x + 4, wy + 2, lineCol);
                int wy2 = 86 + (int) (Math.cos((x - time * 1.1) * 0.035) * 10);
                g.fill(x, wy2, x + 4, wy2 + 2, lineCol);
            }
        }
    }

    /** Desenha um dos 5 logos geometricos em pixel art limpo. */
    public static void drawLogo(GuiGraphics g, int x, int y, int size, int logo, int primary, int accent) {
        int m = size / 2;
        int q = Math.max(1, size / 4);
        switch (logo) {
            case AiSiteDesign.LOGO_CORE -> {
                g.fill(x, y, x + size, y + size, primary);
                g.fill(x + 1, y + 1, x + size - 1, y + size - 1, 0xFF0E1A22);
                g.fill(x + q, y + q, x + size - q, y + size - q, accent);
            }
            case AiSiteDesign.LOGO_BOLT -> {
                g.fill(x + m - 1, y, x + size - 1, y + m, accent);
                g.fill(x + 1, y + m - 1, x + m + 1, y + m + 1, primary);
                g.fill(x + 2, y + m, x + m, y + size, accent);
            }
            case AiSiteDesign.LOGO_CRYSTAL -> {
                g.fill(x + m - 1, y, x + m + 1, y + size, accent);
                g.fill(x + 1, y + q, x + size - 1, y + size - q, primary);
                g.fill(x + m - 1, y + 1, x + m + 1, y + size - 1, accent);
            }
            case AiSiteDesign.LOGO_HEX -> {
                g.fill(x + q, y, x + size - q, y + size, primary);
                g.fill(x, y + q, x + size, y + size - q, primary);
                g.fill(x + q, y + q, x + size - q, y + size - q, accent);
            }
            default -> { // ORB
                g.fill(x + 1, y + 1, x + size - 1, y + size - 1, primary);
                g.fill(x + q, y + q, x + size - q, y + size - q, accent);
                g.fill(x + q, y + q, x + q + 1, y + q + 1, 0xFFFFFFFF);
            }
        }
    }

    private static int luminance(int argb) {
        int r = (argb >> 16) & 0xFF, g = (argb >> 8) & 0xFF, b = argb & 0xFF;
        return (r * 299 + g * 587 + b * 114) / 1000;
    }

    private static String trim(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max - 1) + "…";
    }
}
