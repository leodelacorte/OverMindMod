package com.modtek.ai;

import java.util.Locale;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;

/**
 * Design visual (no-code) v2 do site de uma IA criado no Terminal de IA.
 * Inclui bodyText dedicado para o bloco Texto e showcasePreset livre para a Vitrine.
 */
public record AiSiteDesign(
        String domain,
        String title,
        String subtitle,
        String ctaText,
        String bodyText,
        int showcasePreset,
        int theme,
        int layout,
        int bgStyle,
        int logo,
        int primaryColor,
        int accentColor,
        int bgColor,
        byte[] blockOrder,
        int blockMask
) {
    public static final int BLK_HERO = 0;
    public static final int BLK_STATUS = 1;
    public static final int BLK_WAVE = 2;
    public static final int BLK_STATS = 3;
    public static final int BLK_CTA = 4;
    public static final int BLK_CHAT = 5;
    public static final int BLK_PLANTS = 6;
    public static final int BLK_TEXT = 7;
    public static final int BLK_SHOWCASE = 8;
    public static final int BLOCK_COUNT = 9;

    public static final int SHOWCASE_COUNT = 4; // 0=Hardware, 1=Multiblocos, 2=Implantes, 3=Ligas & Minerios

    public static final int[][] THEME_COLORS = {
            {0xFF35D6F0, 0xFFAFF4FF, 0xFF0C1820}, // 0: Ciano Tech
            {0xFFFFB347, 0xFFFFE09A, 0xFF1A140C}, // 1: Ambar Industrial
            {0xFFB388FF, 0xFF6EF0FF, 0xFF141024}, // 2: Violeta Quantico
            {0xFF4CE09B, 0xFFB8FFE0, 0xFF0B1C16}, // 3: Esmeralda Bio
            {0xFF2B6CB0, 0xFF38B2AC, 0xFFEBF2F7}, // 4: Branco Clean
            {0xFF36F08A, 0xFFA8FFD0, 0xFF05130C}, // 5: Terminal CRT Verde
            {0xFFFF3E9D, 0xFF44F2FF, 0xFF12081C}, // 6: Neon Cyberpunk
            {0xFFC084FC, 0xFFF472B6, 0xFF160E28}, // 7: Ametista Vaporwave
    };

    public static final int[] COLOR_SWATCHES = {
            0xFF35D6F0, 0xFF6EF0FF, 0xFF4CE09B, 0xFF5BD68A,
            0xFFFFB347, 0xFFFF7A45, 0xFFFF5A4A, 0xFFF472B6,
            0xFFB388FF, 0xFF60A5FA, 0xFFE4E8EC, 0xFF2B6CB0,
            0xFF0C1820, 0xFF1A140C, 0xFF141024, 0xFFEBF2F7
    };

    public static final int LAYOUT_CENTER = 0, LAYOUT_SIDEBAR = 1, LAYOUT_CARDS = 2;
    public static final int BG_GRID = 0, BG_WAVES = 1, BG_SOLID = 2;
    public static final int LOGO_ORB = 0, LOGO_CORE = 1, LOGO_BOLT = 2, LOGO_CRYSTAL = 3, LOGO_HEX = 4;
    public static final int DEFAULT_MASK = (1 << BLOCK_COUNT) - 1;

    public static byte[] defaultOrder() {
        return new byte[]{BLK_HERO, BLK_STATUS, BLK_WAVE, BLK_STATS, BLK_TEXT, BLK_SHOWCASE, BLK_CTA, BLK_CHAT, BLK_PLANTS};
    }

    /** Textos de fabrica: ficam gravados em portugues e aparecem na lingua de quem visita. O que o dono escreveu nao muda. */
    private static final java.util.List<String> FACTORY = java.util.List.of("Assistente Neural do Cluster", "Abrir Assistente", "Bem-vindo ao portal da IA local. Monitore energia e controle sua base.", "Painel Industrial em Tempo Real", "Ver Usinas", "Status operacional em tempo real dos geradores e racks.", "Interface neural minimalista.", "Conversar", "Acesso direto ao assistente neural da base.", "Assistente Neural", "Bem-vindo ao portal da IA local.");

    public static String shown(String text) {
        int i = FACTORY.indexOf(text);
        return i < 0 ? text : com.modtek.core.Lang.of("site.modtek.default." + i);
    }

    public static AiSiteDesign defaultFor(String networkName) {
        String slug = sanitizeDomain(networkName.toLowerCase(Locale.ROOT) + ".tek");
        if (slug.isEmpty()) slug = "ia.tek";
        int[] t = THEME_COLORS[0];
        return new AiSiteDesign(
                slug,
                networkName.isBlank() ? "OVERMIND IA" : networkName,
                "Assistente Neural do Cluster",
                "Abrir Assistente",
                "Bem-vindo ao portal da IA local. Monitore energia e controle sua base.",
                0,
                0, LAYOUT_CENTER, BG_GRID, LOGO_ORB,
                t[0], t[1], t[2],
                defaultOrder(), DEFAULT_MASK
        );
    }

    public AiSiteDesign withDomain(String d) {
        return new AiSiteDesign(d, title, subtitle, ctaText, bodyText, showcasePreset, theme, layout, bgStyle, logo, primaryColor, accentColor, bgColor, blockOrder.clone(), blockMask);
    }

    public AiSiteDesign withTexts(String domain, String title, String subtitle, String cta, String body) {
        return new AiSiteDesign(domain, title, subtitle, cta, body, showcasePreset, theme, layout, bgStyle, logo, primaryColor, accentColor, bgColor, blockOrder.clone(), blockMask);
    }

    public AiSiteDesign withLook(int layout, int bg, int logo, int showcase) {
        return new AiSiteDesign(domain, title, subtitle, ctaText, bodyText, showcase, theme, layout, bg, logo, primaryColor, accentColor, bgColor, blockOrder.clone(), blockMask);
    }

    public AiSiteDesign withColors(int primary, int accent, int bg) {
        return new AiSiteDesign(domain, title, subtitle, ctaText, bodyText, showcasePreset, theme, layout, bgStyle, logo, primary, accent, bg, blockOrder.clone(), blockMask);
    }

    public AiSiteDesign withTheme(int idx) {
        int i = Math.floorMod(idx, THEME_COLORS.length);
        int[] t = THEME_COLORS[i];
        return new AiSiteDesign(domain, title, subtitle, ctaText, bodyText, showcasePreset, i, layout, bgStyle, logo, t[0], t[1], t[2], blockOrder.clone(), blockMask);
    }

    public AiSiteDesign withTemplate(int tpl) {
        return switch (tpl) {
            case 1 -> new AiSiteDesign(domain, title, "Painel Industrial em Tempo Real", "Ver Usinas",
                    "Status operacional em tempo real dos geradores e racks.", 1,
                    1, LAYOUT_CARDS, BG_GRID, LOGO_CORE, THEME_COLORS[1][0], THEME_COLORS[1][1], THEME_COLORS[1][2],
                    new byte[]{BLK_STATUS, BLK_HERO, BLK_STATS, BLK_PLANTS, BLK_WAVE, BLK_SHOWCASE, BLK_CTA, BLK_CHAT, BLK_TEXT},
                    (1 << BLK_STATUS) | (1 << BLK_HERO) | (1 << BLK_STATS) | (1 << BLK_PLANTS) | (1 << BLK_WAVE) | (1 << BLK_SHOWCASE) | (1 << BLK_CTA));
            case 2 -> new AiSiteDesign(domain, title, "Interface neural minimalista.", "Conversar",
                    "Acesso direto ao assistente neural da base.", 2,
                    4, LAYOUT_CENTER, BG_SOLID, LOGO_HEX, THEME_COLORS[4][0], THEME_COLORS[4][1], THEME_COLORS[4][2],
                    new byte[]{BLK_HERO, BLK_TEXT, BLK_CTA, BLK_CHAT, BLK_STATUS, BLK_STATS, BLK_WAVE, BLK_SHOWCASE, BLK_PLANTS},
                    (1 << BLK_HERO) | (1 << BLK_TEXT) | (1 << BLK_CTA) | (1 << BLK_CHAT));
            default -> new AiSiteDesign(domain, title, "Assistente Neural do Cluster", "Abrir Assistente",
                    "Bem-vindo ao portal da IA local. Monitore energia e controle sua base.", 0,
                    0, LAYOUT_CENTER, BG_GRID, LOGO_ORB, THEME_COLORS[0][0], THEME_COLORS[0][1], THEME_COLORS[0][2],
                    defaultOrder(), DEFAULT_MASK);
        };
    }

    public boolean isBlockEnabled(int blk) {
        return blk >= 0 && blk < BLOCK_COUNT && (blockMask & (1 << blk)) != 0;
    }

    public AiSiteDesign toggleBlock(int blk) {
        if (blk < 0 || blk >= BLOCK_COUNT) return this;
        return new AiSiteDesign(domain, title, subtitle, ctaText, bodyText, showcasePreset, theme, layout, bgStyle, logo, primaryColor, accentColor, bgColor, blockOrder.clone(), blockMask ^ (1 << blk));
    }

    public AiSiteDesign moveBlock(int blk, int dir) {
        byte[] order = blockOrder.clone();
        int idx = -1;
        for (int i = 0; i < order.length; i++) {
            if (order[i] == blk) { idx = i; break; }
        }
        int dst = idx + dir;
        if (idx < 0 || dst < 0 || dst >= order.length) return this;
        byte tmp = order[idx];
        order[idx] = order[dst];
        order[dst] = tmp;
        return new AiSiteDesign(domain, title, subtitle, ctaText, bodyText, showcasePreset, theme, layout, bgStyle, logo, primaryColor, accentColor, bgColor, order, blockMask);
    }

    public boolean isLightBg() {
        int r = (bgColor >> 16) & 0xFF, g = (bgColor >> 8) & 0xFF, b = bgColor & 0xFF;
        return (r * 299 + g * 587 + b * 114) / 1000 > 155;
    }

    public static String sanitizeDomain(String raw) {
        if (raw == null) return "ia.tek";
        String s = raw.trim().toLowerCase(Locale.ROOT)
                .replace("tek://", "").replace("http://", "").replace("https://", "")
                .replaceAll("[^a-z0-9._-]", "");
        if (s.length() > 28) s = s.substring(0, 28);
        if (s.isEmpty()) return "ia.tek";
        if (!s.contains(".")) s = s + ".tek";
        return s;
    }

    private static String clampText(String raw, int max, String fallback) {
        if (raw == null) return fallback;
        String s = raw.trim();
        if (s.length() > max) s = s.substring(0, max);
        return s.isEmpty() ? fallback : s;
    }

    public static AiSiteDesign sanitize(AiSiteDesign d, String fallbackName) {
        if (d == null) return defaultFor(fallbackName);
        return new AiSiteDesign(
                sanitizeDomain(d.domain),
                clampText(d.title, 28, fallbackName.isBlank() ? "OVERMIND IA" : fallbackName),
                clampText(d.subtitle, 46, "Assistente Neural"),
                clampText(d.ctaText, 22, "Abrir Assistente"),
                clampText(d.bodyText, 96, "Bem-vindo ao portal da IA local."),
                Math.floorMod(d.showcasePreset, SHOWCASE_COUNT),
                Math.max(0, Math.min(THEME_COLORS.length - 1, d.theme)),
                Math.max(0, Math.min(2, d.layout)),
                Math.max(0, Math.min(2, d.bgStyle)),
                Math.max(0, Math.min(4, d.logo)),
                d.primaryColor | 0xFF000000,
                d.accentColor | 0xFF000000,
                d.bgColor | 0xFF000000,
                validateOrder(d.blockOrder),
                d.blockMask & DEFAULT_MASK
        );
    }

    private static byte[] validateOrder(byte[] in) {
        if (in == null) return defaultOrder();
        if (in.length == 7) {
            byte[] up = new byte[BLOCK_COUNT];
            System.arraycopy(in, 0, up, 0, 7);
            up[7] = BLK_TEXT; up[8] = BLK_SHOWCASE;
            return up;
        }
        if (in.length != BLOCK_COUNT) return defaultOrder();
        boolean[] seen = new boolean[BLOCK_COUNT];
        for (byte b : in) {
            if (b < 0 || b >= BLOCK_COUNT || seen[b]) return defaultOrder();
            seen[b] = true;
        }
        return in.clone();
    }

    public CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putString("Domain", domain);
        t.putString("Title", title);
        t.putString("Subtitle", subtitle);
        t.putString("Cta", ctaText);
        t.putString("Body", bodyText);
        t.putInt("Showcase", showcasePreset);
        t.putInt("Theme", theme);
        t.putInt("Layout", layout);
        t.putInt("BgStyle", bgStyle);
        t.putInt("Logo", logo);
        t.putInt("Primary", primaryColor);
        t.putInt("Accent", accentColor);
        t.putInt("Bg", bgColor);
        t.putByteArray("Order", blockOrder);
        t.putInt("Mask", blockMask);
        return t;
    }

    public static AiSiteDesign load(CompoundTag t, String fallbackName) {
        if (t == null || t.isEmpty() || !t.contains("Domain")) return defaultFor(fallbackName);
        return sanitize(new AiSiteDesign(
                t.getString("Domain"),
                t.getString("Title"),
                t.getString("Subtitle"),
                t.getString("Cta"),
                t.contains("Body") ? t.getString("Body") : "Bem-vindo ao portal da IA local.",
                t.getInt("Showcase"),
                t.getInt("Theme"),
                t.getInt("Layout"),
                t.getInt("BgStyle"),
                t.getInt("Logo"),
                t.contains("Primary") ? t.getInt("Primary") : THEME_COLORS[0][0],
                t.contains("Accent") ? t.getInt("Accent") : THEME_COLORS[0][1],
                t.contains("Bg") ? t.getInt("Bg") : THEME_COLORS[0][2],
                t.contains("Order") ? t.getByteArray("Order") : defaultOrder(),
                t.contains("Mask") ? t.getInt("Mask") : DEFAULT_MASK
        ), fallbackName);
    }

    public void write(FriendlyByteBuf buf) {
        buf.writeUtf(domain, 32);
        buf.writeUtf(title, 32);
        buf.writeUtf(subtitle, 64);
        buf.writeUtf(ctaText, 32);
        buf.writeUtf(bodyText, 128);
        buf.writeVarInt(showcasePreset);
        buf.writeVarInt(theme);
        buf.writeVarInt(layout);
        buf.writeVarInt(bgStyle);
        buf.writeVarInt(logo);
        buf.writeInt(primaryColor);
        buf.writeInt(accentColor);
        buf.writeInt(bgColor);
        buf.writeByteArray(blockOrder);
        buf.writeVarInt(blockMask);
    }

    public static AiSiteDesign read(FriendlyByteBuf buf) {
        return sanitize(new AiSiteDesign(
                buf.readUtf(32),
                buf.readUtf(32),
                buf.readUtf(64),
                buf.readUtf(32),
                buf.readUtf(128),
                buf.readVarInt(),
                buf.readVarInt(),
                buf.readVarInt(),
                buf.readVarInt(),
                buf.readVarInt(),
                buf.readInt(),
                buf.readInt(),
                buf.readInt(),
                buf.readByteArray(BLOCK_COUNT),
                buf.readVarInt()
        ), "OVERMIND IA");
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof AiSiteDesign other)) return false;
        return showcasePreset == other.showcasePreset && theme == other.theme && layout == other.layout
                && bgStyle == other.bgStyle && logo == other.logo && primaryColor == other.primaryColor
                && accentColor == other.accentColor && bgColor == other.bgColor && blockMask == other.blockMask
                && domain.equals(other.domain) && title.equals(other.title) && subtitle.equals(other.subtitle)
                && ctaText.equals(other.ctaText) && bodyText.equals(other.bodyText)
                && java.util.Arrays.equals(blockOrder, other.blockOrder);
    }

    @Override
    public int hashCode() {
        int r = java.util.Objects.hash(domain, title, subtitle, ctaText, bodyText, showcasePreset, theme, layout, bgStyle, logo, primaryColor, accentColor, bgColor, blockMask);
        return 31 * r + java.util.Arrays.hashCode(blockOrder);
    }
}
