package com.modtek.ai;

import com.modtek.core.Lang;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Registro 100% offline e gratuito da internet ficticia built-in (tek://).
 * Fica disponivel mesmo em singleplayer e tambem aparece no tek://busca.
 */
public final class TekPortalRegistry {
    private TekPortalRegistry() {}

    public record PortalMeta(String domain, String title, String desc, int color, boolean hidden) {
        @Override public String title() { return Lang.of(title); }

        @Override public String desc() { return Lang.of(desc); }
    }

    /** As linhas de um texto na lingua de quem le. */
    private static String[] all(String[] keys) { return java.util.Arrays.stream(keys).map(Lang::of).toArray(String[]::new); }

    public record WikiTopic(String id, String label, String title, String[] lines) {
        @Override public String label() { return Lang.of(label); }

        @Override public String title() { return Lang.of(title); }

        @Override public String[] lines() { return all(lines); }
    }

    public record ForumThread(String author, String tag, String title, String[] body) {
        @Override public String tag() { return Lang.of(tag); }

        @Override public String title() { return Lang.of(title); }

        @Override public String[] body() { return all(body); }
    }


    public static final List<PortalMeta> PORTALS = List.of(
            new PortalMeta("wiki.tek", "portal.modtek.1", "portal.modtek.2", 0xFF35D6F0, false),
            new PortalMeta("noticias.tek", "portal.modtek.3", "portal.modtek.4", 0xFFFFB347, false),
            new PortalMeta("forum.tek", "portal.modtek.5", "portal.modtek.6", 0xFF4CE09B, false),
            new PortalMeta("calc.tek", "portal.modtek.7", "portal.modtek.8", 0xFFB388FF, false),
            new PortalMeta("mercado.tek", "portal.modtek.9", "portal.modtek.10", 0xFFB388FF, false),
            new PortalMeta("correio.tek", "portal.modtek.11", "portal.modtek.12", 0xFF35D6F0, false),
            new PortalMeta("arquivos.tek", "portal.modtek.13", "portal.modtek.14", 0xFFFF5A4A, true)
    );

    public static final List<WikiTopic> WIKI = List.of(
            new WikiTopic("dc", "portal.modtek.15", "portal.modtek.16", new String[]{
                    "portal.modtek.17",
                    "portal.modtek.18",
                    "portal.modtek.19",
                    "portal.modtek.20",
                    "portal.modtek.21"
            }),
            new WikiTopic("ia", "portal.modtek.22", "portal.modtek.23", new String[]{
                    "portal.modtek.24",
                    "portal.modtek.25",
                    "portal.modtek.26",
                    "portal.modtek.27",
                    "portal.modtek.28"
            }),
            new WikiTopic("bot", "portal.modtek.29", "portal.modtek.30", new String[]{
                    "portal.modtek.31",
                    "portal.modtek.32",
                    "portal.modtek.33",
                    "portal.modtek.34",
                    "portal.modtek.35"
            }),
            new WikiTopic("chem", "portal.modtek.36", "portal.modtek.37", new String[]{
                    "portal.modtek.38",
                    "portal.modtek.39",
                    "portal.modtek.40",
                    "portal.modtek.41",
                    "portal.modtek.42"
            }),
            new WikiTopic("acc", "portal.modtek.43", "portal.modtek.44", new String[]{
                    "portal.modtek.45",
                    "portal.modtek.46",
                    "portal.modtek.47",
                    "portal.modtek.48",
                    "portal.modtek.49"
            }),
            new WikiTopic("imp", "portal.modtek.50", "portal.modtek.51", new String[]{
                    "portal.modtek.52",
                    "portal.modtek.53",
                    "portal.modtek.54"
            })
    );

    public static final List<ForumThread> FORUM = List.of(
            new ForumThread("Eng_Rafa", "portal.modtek.55", "portal.modtek.56", new String[]{
                    "portal.modtek.57",
                    "portal.modtek.58",
                    "portal.modtek.59",
                    "portal.modtek.60"
            }),
            new ForumThread("MilaDev", "portal.modtek.61", "portal.modtek.62", new String[]{
                    "portal.modtek.63",
                    "portal.modtek.64",
                    "portal.modtek.65"
            }),
            new ForumThread("BrunoSec", "portal.modtek.66", "portal.modtek.67", new String[]{
                    "portal.modtek.68",
                    "portal.modtek.69",
                    "portal.modtek.70",
                    "portal.modtek.71"
            }),
            new ForumThread("Kadu_Nether", "portal.modtek.72", "portal.modtek.73", new String[]{
                    "portal.modtek.74",
                    "portal.modtek.75",
                    "portal.modtek.76"
            }),
            new ForumThread("ViviTech", "portal.modtek.77", "portal.modtek.78", new String[]{
                    "portal.modtek.79",
                    "portal.modtek.80",
                    "portal.modtek.81",
                    "portal.modtek.82"
            })
    );

    private static final String[] ARCHIVE = {
            "portal.modtek.83",
            "portal.modtek.84",
            "portal.modtek.85",
            "portal.modtek.86",
            "portal.modtek.87"
    };

    public static String[] archive() { return all(ARCHIVE); }

    public static PortalMeta find(String domain) {
        if (domain == null) return null;
        String clean = domain.trim().toLowerCase(Locale.ROOT);
        if (clean.startsWith("tek://")) clean = clean.substring(6);
        int sl = clean.indexOf('/');
        if (sl >= 0) clean = clean.substring(0, sl);
        for (PortalMeta p : PORTALS) {
            if (p.domain().equalsIgnoreCase(clean)) return p;
        }
        return null;
    }

    public static List<PortalMeta> search(String query, boolean includeHidden) {
        String q = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        List<PortalMeta> out = new ArrayList<>();
        for (PortalMeta p : PORTALS) {
            if (p.hidden() && !includeHidden && q.isEmpty()) continue;
            if (q.isEmpty() || p.domain().contains(q) || p.title().toLowerCase(Locale.ROOT).contains(q)
                    || p.desc().toLowerCase(Locale.ROOT).contains(q)) {
                out.add(p);
            }
        }
        return out;
    }
}
