package com.modtek.datacenter.client;

import static com.modtek.datacenter.client.Era3Gui.*;

import java.util.List;

import com.modtek.ai.AiSiteDesign;
import com.modtek.ai.client.AiSiteRenderer;
import com.modtek.core.ModItems;
import com.modtek.core.ModNetwork;
import com.modtek.datacenter.HardwarePart;
import com.modtek.datacenter.PcMonitorMenu;
import com.modtek.datacenter.os.OsClientCache;
import com.modtek.datacenter.os.OsState;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.lwjgl.glfw.GLFW;

/**
 * Sistema Operacional da IA no Monitor com Navegador integrado:
 * - Ao abrir o PC, o jogador cai no portal do Navegador (tek://inicio) listando os sites de IA
 *   alcancaveis pela rede (com logo, cores e dominio customizados criados no Terminal de IA).
 * - Clicando no card do site (ou digitando o dominio na barra de enderecos), entra no site exato
 *   desenhado no Editor Web do Terminal, liberando tambem as abas Usinas e Assistente.
 */
@OnlyIn(Dist.CLIENT)
public class PcMonitorScreen extends AbstractContainerScreen<PcMonitorMenu> {
    private static final int W = 280, H = 196, TAB_Y = 18, TAB_H = 13, CX = 8, CY = 36, CW = 264, CH = 152;
    private static final String[] TABS = {"browser", "plants", "assistant", "pc"};
    private static final String HOME_URL = "tek://inicio";
    private static final String SEARCH_URL = "tek://busca";

    // Browser viewport inside tab 0 (below 16px address bar)
    private static final int ADDR_Y = CY + 1, ADDR_H = 12;
    private static final int VIEW_X = CX + 2, VIEW_Y = CY + 16, VIEW_W = CW - 4, VIEW_H = CH - 18;

    private int tab, scroll;
    private int pcSubTab; // 0=Pecas, 1=Energia(GPU), 2=Notas(SSD), 3=Planejador, 4=Implantes, 5=Cameras CRT
    private int selectedCam;
    private int siteScroll, siteMaxScroll, siteSubPage;
    private int dirScroll;
    private int wikiTopic;
    private int forumThread = -1;
    private int calcVersion = 4;
    private int logFilter; // 0=Tudo, 1=Cam, 2=FE/Term, 3=IA
    private String currentUrl = HOME_URL;
    private String searchQuery = "";
    private boolean enteredSite = false;
    private final java.util.List<String> navHistory = new java.util.ArrayList<>(java.util.List.of(HOME_URL));
    private int navIndex = 0;
    private final java.util.Set<String> bookmarks = new java.util.LinkedHashSet<>();
    private final AiSiteRenderer.HitMap siteHits = new AiSiteRenderer.HitMap();

    private EditBox input;
    private EditBox urlBox;
    private EditBox searchBox;
    private EditBox muralBox;
    private EditBox noteBox;
    private String lastSyncedNote = "";

    public PcMonitorScreen(PcMonitorMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        imageWidth = W;
        imageHeight = H;
        OsClientCache.state = OsState.empty();
    }

    @Override
    protected void init() {
        super.init();
        input = new EditBox(font, leftPos + CX + 4, topPos + CY + CH - 16, CW - 8, 12, Component.empty());
        input.setMaxLength(120);
        input.setBordered(true);
        input.setVisible(false);
        addRenderableWidget(input);

        urlBox = new EditBox(font, leftPos + CX + 64, topPos + ADDR_Y, CW - 108, ADDR_H, Component.empty());
        urlBox.setMaxLength(64);
        urlBox.setValue(currentUrl);
        urlBox.setBordered(true);
        urlBox.setVisible(false);
        addRenderableWidget(urlBox);

        searchBox = new EditBox(font, leftPos + VIEW_X + 10, topPos + VIEW_Y + 21, VIEW_W - 20, 12, Component.empty());
        searchBox.setMaxLength(40);
        searchBox.setValue(searchQuery);
        searchBox.setBordered(true);
        searchBox.setVisible(false);
        searchBox.setResponder(v -> {
            searchQuery = v == null ? "" : v;
            dirScroll = 0;
        });
        addRenderableWidget(searchBox);

        muralBox = new EditBox(font, leftPos + VIEW_X + 6, topPos + VIEW_Y + VIEW_H - 16, VIEW_W - 58, 12, Component.empty());
        muralBox.setMaxLength(110);
        muralBox.setBordered(true);
        muralBox.setVisible(false);
        addRenderableWidget(muralBox);

        noteBox = new EditBox(font, leftPos + CX + 6, topPos + CY + 30, CW - 54, 13, Component.empty());
        noteBox.setMaxLength(240);
        noteBox.setBordered(true);
        noteBox.setVisible(false);
        addRenderableWidget(noteBox);
    }

    private OsState st() {
        return OsClientCache.state;
    }

    private long time() {
        return minecraft != null && minecraft.level != null ? minecraft.level.getGameTime() : 0;
    }

    private void setSubPage(String domain, int page) {
        siteSubPage = page;
        siteScroll = 0;
        String suffix = switch (page) {
            case 1 -> "/sobre";
            case 2 -> "/status";
            case 3 -> "/mural";
            default -> "";
        };
        currentUrl = "tek://" + domain + suffix;
        if (urlBox != null) urlBox.setValue(currentUrl);
    }

    private void navigateTo(String rawUrl) {
        navigateTo(rawUrl, true);
    }

    private void navigateTo(String rawUrl, boolean pushHistory) {
        String clean = rawUrl == null ? "" : rawUrl.trim().toLowerCase(java.util.Locale.ROOT);
        siteScroll = 0;
        siteSubPage = 0;
        dirScroll = 0;
        forumThread = -1;
        if (clean.isEmpty() || clean.equals("inicio") || clean.equals("home") || clean.equals(HOME_URL)) {
            currentUrl = HOME_URL;
        } else if (clean.equals("busca") || clean.equals(SEARCH_URL) || clean.startsWith(SEARCH_URL + " ") || clean.startsWith("busca ")) {
            currentUrl = SEARCH_URL;
            int sp = clean.indexOf(' ');
            searchQuery = sp > 0 ? clean.substring(sp + 1).trim() : "";
            if (searchBox != null) searchBox.setValue(searchQuery);
        } else if (com.modtek.ai.TekPortalRegistry.find(clean) != null) {
            var meta = com.modtek.ai.TekPortalRegistry.find(clean);
            currentUrl = "tek://" + meta.domain();
        } else {
            String stripped = clean.startsWith("tek://") ? clean.substring(6) : clean;
            int slash = stripped.indexOf('/');
            String domPart = slash >= 0 ? stripped.substring(0, slash) : stripped;
            String pathPart = slash >= 0 ? stripped.substring(slash + 1) : "";
            String dom = AiSiteDesign.sanitizeDomain(domPart);
            int sub = switch (pathPart) {
                case "sobre", "about" -> 1;
                case "status", "telemetria" -> 2;
                case "mural", "guestbook", "recados" -> 3;
                default -> 0;
            };
            String suffix = switch (sub) {
                case 1 -> "/sobre";
                case 2 -> "/status";
                case 3 -> "/mural";
                default -> "";
            };
            siteSubPage = sub;
            currentUrl = "tek://" + dom + suffix;
            OsState s = st();
            if (findSiteByUrl(s, currentUrl) != null) {
                enteredSite = true;
                send(5, 0, ""); // Real visit counter!
            }
        }
        if (pushHistory && (navHistory.isEmpty() || !navHistory.get(navIndex).equalsIgnoreCase(currentUrl))) {
            while (navHistory.size() > navIndex + 1) navHistory.remove(navHistory.size() - 1);
            navHistory.add(currentUrl);
            if (navHistory.size() > 24) navHistory.remove(0);
            navIndex = navHistory.size() - 1;
        }
        if (urlBox != null) {
            urlBox.setValue(currentUrl);
            urlBox.setFocused(false);
        }
    }

    private void navBack() {
        if (navIndex > 0) {
            navIndex--;
            navigateTo(navHistory.get(navIndex), false);
        }
    }

    private void navForward() {
        if (navIndex + 1 < navHistory.size()) {
            navIndex++;
            navigateTo(navHistory.get(navIndex), false);
        }
    }

    private void toggleBookmark() {
        if (isViewingHome() || isViewingSearch()) return;
        if (!bookmarks.remove(currentUrl)) {
            if (bookmarks.size() >= 6) {
                var it = bookmarks.iterator();
                it.next();
                it.remove();
            }
            bookmarks.add(currentUrl);
        }
    }

    private static String baseDomainUrl(String url) {
        if (url == null) return "";
        String s = url.startsWith("tek://") ? url.substring(6) : url;
        int slash = s.indexOf('/');
        if (slash >= 0) s = s.substring(0, slash);
        return "tek://" + s;
    }

    private static OsState.SiteSummary findSiteByUrl(OsState s, String url) {
        if (s.status() != 0 || url == null) return null;
        String base = baseDomainUrl(url);
        for (OsState.SiteSummary entry : s.sites()) {
            if (base.equalsIgnoreCase("tek://" + entry.domain())) return entry;
        }
        if (s.site() != null && base.equalsIgnoreCase("tek://" + s.site().domain())) {
            return new OsState.SiteSummary(s.site(), s.version(), s.link());
        }
        return null;
    }

    /** O servidor so manda loja e correio com a pagina aberta. */
    private boolean watching;

    private boolean onPortal(String domain) {
        return currentUrl.equalsIgnoreCase("tek://" + domain);
    }

    /** Recado no mural do site ou carta no correio, conforme a pagina. */
    private void sendMural() {
        String msg = muralBox.getValue().trim();
        if (msg.isEmpty()) return;
        send(onPortal("correio.tek") ? 10 : 6, 0, msg);
        muralBox.setValue("");
    }

    private boolean isViewingHome() {
        return currentUrl.equalsIgnoreCase(HOME_URL);
    }

    private boolean isViewingSearch() {
        return currentUrl.equalsIgnoreCase(SEARCH_URL);
    }

    private List<OsState.SiteSummary> reachableSites(OsState s) {
        List<OsState.SiteSummary> list = s.sites();
        if (list.isEmpty() && s.site() != null) {
            return List.of(new OsState.SiteSummary(s.site(), s.version(), s.link()));
        }
        return list;
    }

    private List<OsState.SiteSummary> filteredSites(OsState s) {
        List<OsState.SiteSummary> all = reachableSites(s);
        String q = searchQuery == null ? "" : searchQuery.trim().toLowerCase(java.util.Locale.ROOT);
        if (q.isEmpty()) return all;
        List<OsState.SiteSummary> out = new java.util.ArrayList<>();
        for (OsState.SiteSummary e : all) {
            if (e.domain().toLowerCase(java.util.Locale.ROOT).contains(q)
                    || e.title().toLowerCase(java.util.Locale.ROOT).contains(q)
                    || e.design().subtitle().toLowerCase(java.util.Locale.ROOT).contains(q)) {
                out.add(e);
            }
        }
        return out;
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        OsState s = st();
        boolean showChat = tab == 2 && s.status() == 0 && enteredSite && s.keyboard();
        input.setVisible(showChat);
        if (!showChat) input.setFocused(false);

        boolean showUrl = tab == 0 && s.status() == 0;
        urlBox.setVisible(showUrl);
        if (!showUrl) urlBox.setFocused(false);

        boolean showSearch = tab == 0 && s.status() == 0 && isViewingSearch();
        searchBox.setVisible(showSearch);
        if (!showSearch) searchBox.setFocused(false);

        boolean showMural = tab == 0 && s.status() == 0 && (findSiteByUrl(s, currentUrl) != null && siteSubPage == 3 || onPortal("correio.tek"));
        boolean market = tab == 0 && s.status() == 0 && (onPortal("mercado.tek") || onPortal("correio.tek"));
        if (market != watching) {
            watching = market;
            if (market) MarketPages.clear();
            send(7, market ? 1 : 0, "");
        }
        muralBox.setVisible(showMural);
        if (!showMural) muralBox.setFocused(false);

        boolean showNote = tab == 3 && pcSubTab == 2 && s.pcPowered();
        noteBox.setVisible(showNote);
        if (showNote) {
            noteBox.setMaxLength(Math.max(40, s.pcNoteMax()));
            if (!noteBox.isFocused() && !s.pcNote().equals(lastSyncedNote)) {
                lastSyncedNote = s.pcNote();
                noteBox.setValue(s.pcNote());
            }
        } else {
            noteBox.setFocused(false);
        }
    }

    // =============================================================================================
    @Override
    protected void renderBg(GuiGraphics g, float pt, int mouseX, int mouseY) {
        int x = leftPos, y = topPos;
        panel(g, x, y, W, H);
        int mx = mouseX - leftPos, my = mouseY - topPos;
        for (int i = 0; i < TABS.length; i++) {
            int tx = CX + i * 66;
            button(g, x + tx, y + TAB_Y, 64, TAB_H, tab == i, in(mx, my, tx, TAB_Y, 64, TAB_H), CIANO);
        }
        screen(g, x + CX, y + CY - 2, CW, CH + 2);
        OsState s = st();
        if (s.status() != 0 && !(tab == 3 && s.status() != 1)) {
            error503(g, x + CX, y + CY - 2, s.status());
            return;
        }
        switch (tab) {
            case 0 -> browserTab(g, x, y, s, mx, my);
            case 1 -> {
                if (!enteredSite) siteRequiredPrompt(g, x + CX + 6, y + CY + 4, s, mx, my);
                else plantsTab(g, x + CX + 6, y + CY + 4, s, mx, my);
            }
            case 2 -> {
                if (!enteredSite) siteRequiredPrompt(g, x + CX + 6, y + CY + 4, s, mx, my);
                else assistantTab(g, x + CX + 6, y + CY + 4, s);
            }
            default -> pcTab(g, x + CX + 6, y + CY + 4, s, mx, my);
        }
    }

    private void siteRequiredPrompt(GuiGraphics g, int x, int y, OsState s, int mx, int my) {
        String dom = s.site() != null ? s.site().domain() : "ia.tek";
        int pCol = s.site() != null ? s.site().primaryColor() : CIANO;
        int aCol = s.site() != null ? s.site().accentColor() : CIANO_CLARO;
        if (s.site() != null) {
            AiSiteRenderer.drawLogo(g, x + CW / 2 - 16, y + 20, 20, s.site().logo(), pCol, aCol);
        }
        centered(g, font, Component.translatable("gui.modtek.browser.gate.title"), x + CW / 2 - 6, y + 48, TEXTO, .8f);
        centered(g, font, Component.translatable("gui.modtek.browser.gate.desc", dom), x + CW / 2 - 6, y + 64, FRACO, .55f);
        int bx = CX + CW / 2 - 74, by = CY + 86, bw = 148, bh = 18;
        button(g, leftPos + bx, topPos + by, bw, bh, true, in(mx, my, bx, by, bw, bh), pCol);
        centered(g, font, Component.literal("tek://" + dom), leftPos + bx + bw / 2, topPos + by + 5, TEXTO, .6f);
    }

    private void browserTab(GuiGraphics g, int x, int y, OsState s, int mx, int my) {
        // Address bar: [←] [→] [⌂] [⌕] [ urlBox ] [★] [Ir]
        button(g, x + CX + 2, y + ADDR_Y, 13, ADDR_H, navIndex > 0, in(mx, my, CX + 2, ADDR_Y, 13, ADDR_H), CIANO);
        button(g, x + CX + 16, y + ADDR_Y, 13, ADDR_H, navIndex + 1 < navHistory.size(), in(mx, my, CX + 16, ADDR_Y, 13, ADDR_H), CIANO);
        button(g, x + CX + 30, y + ADDR_Y, 15, ADDR_H, isViewingHome(), in(mx, my, CX + 30, ADDR_Y, 15, ADDR_H), CIANO);
        button(g, x + CX + 46, y + ADDR_Y, 15, ADDR_H, isViewingSearch(), in(mx, my, CX + 46, ADDR_Y, 15, ADDR_H), VERDE);
        boolean starred = bookmarks.contains(currentUrl);
        button(g, x + CX + CW - 42, y + ADDR_Y, 13, ADDR_H, starred, in(mx, my, CX + CW - 42, ADDR_Y, 13, ADDR_H), AMBAR);
        button(g, x + CX + CW - 28, y + ADDR_Y, 26, ADDR_H, false, in(mx, my, CX + CW - 28, ADDR_Y, 26, ADDR_H), AMBAR);

        var portal = com.modtek.ai.TekPortalRegistry.find(currentUrl);
        OsState.SiteSummary viewing = findSiteByUrl(s, currentUrl);
        if (portal != null) {
            siteMaxScroll = 0;
            switch (portal.domain()) {
                case "wiki.tek" -> TekPortalRenderer.renderWiki(g, font, x + VIEW_X, y + VIEW_Y, VIEW_W, VIEW_H, wikiTopic, mx, my, VIEW_X, VIEW_Y);
                case "noticias.tek" -> TekPortalRenderer.renderNews(g, font, x + VIEW_X, y + VIEW_Y, VIEW_W, VIEW_H, s);
                case "forum.tek" -> TekPortalRenderer.renderForum(g, font, x + VIEW_X, y + VIEW_Y, VIEW_W, VIEW_H, forumThread, mx, my, VIEW_X, VIEW_Y);
                case "calc.tek" -> TekPortalRenderer.renderCalc(g, font, x + VIEW_X, y + VIEW_Y, VIEW_W, VIEW_H, s, calcVersion, mx, my, VIEW_X, VIEW_Y);
                case "arquivos.tek" -> TekPortalRenderer.renderArchive(g, font, x + VIEW_X, y + VIEW_Y, VIEW_W, VIEW_H);
                case "mercado.tek" -> MarketPages.market(g, font, x + VIEW_X, y + VIEW_Y, VIEW_W, VIEW_H, mx - VIEW_X, my - VIEW_Y);
                case "correio.tek" -> {
                    MarketPages.mail(g, font, x + VIEW_X, y + VIEW_Y, VIEW_W, VIEW_H);
                    int bx = VIEW_X + VIEW_W - 48, by = VIEW_Y + VIEW_H - 16;
                    button(g, x + bx, y + by, 42, 12, false, in(mx, my, bx, by, 42, 12), VERDE);
                    centered(g, font, Component.translatable("market.modtek.send"), x + bx + 21, y + by + 3, TEXTO, .48f);
                }
                default -> renderBrowser404(g, x + VIEW_X, y + VIEW_Y, mx, my);
            }
        } else if (viewing != null) {
            int renderH = siteSubPage == 3 ? VIEW_H - 20 : VIEW_H;
            AiSiteRenderer.LiveData live = new AiSiteRenderer.LiveData(
                    true, viewing.version(), s.latency(),
                    s.runningRacks(), s.racks(),
                    s.ram(), s.vram(), s.storage(), s.cpu(),
                    s.totalOutput(), s.plants().size(), s.siteVisits()
            );
            int canvasMx = Math.round((mx - VIEW_X) * (AiSiteRenderer.CANVAS_W / (float) VIEW_W));
            int canvasMy = Math.round((my - VIEW_Y) * (AiSiteRenderer.CANVAS_H / (float) renderH));
            siteMaxScroll = AiSiteRenderer.render(g, font, viewing.design(), live, x + VIEW_X, y + VIEW_Y, VIEW_W, renderH,
                    time(), siteScroll, siteSubPage, s.guestbook(), siteHits, canvasMx, canvasMy);
            if (siteScroll > siteMaxScroll) siteScroll = siteMaxScroll;
            if (siteSubPage == 3) {
                g.fill(x + VIEW_X, y + VIEW_Y + VIEW_H - 20, x + VIEW_X + VIEW_W, y + VIEW_Y + VIEW_H, 0xFF0C1822);
                g.fill(x + VIEW_X, y + VIEW_Y + VIEW_H - 20, x + VIEW_X + VIEW_W, y + VIEW_Y + VIEW_H - 19, viewing.primaryColor());
                int bx = VIEW_X + VIEW_W - 48, by = VIEW_Y + VIEW_H - 16;
                button(g, x + bx, y + by, 42, 12, false, in(mx, my, bx, by, 42, 12), VERDE);
                centered(g, font, Component.translatable("text.modtek.pc_monitor_screen.1"), x + bx + 21, y + by + 3, TEXTO, .48f);
            }
        } else if (isViewingHome()) {
            siteMaxScroll = 0;
            renderBrowserHome(g, x + VIEW_X, y + VIEW_Y, s, mx, my);
        } else if (isViewingSearch()) {
            siteMaxScroll = 0;
            renderBrowserSearch(g, x + VIEW_X, y + VIEW_Y, s, mx, my);
        } else {
            siteMaxScroll = 0;
            renderBrowser404(g, x + VIEW_X, y + VIEW_Y, mx, my);
        }
    }

    private static String linkBadge(int linkType) {
        return switch (linkType) {
            case OsState.LINK_FIBER -> "FIBRA";
            case OsState.LINK_LAN -> "WI-FI";
            default -> "ANTENA";
        };
    }

    private void drawSiteCard(GuiGraphics g, int vx, int cy, int relX, int relY, OsState.SiteSummary card, int latency, int mx, int my) {
        boolean hov = in(mx, my, relX, relY, VIEW_W - 20, 26);
        g.fill(vx + 10, cy, vx + VIEW_W - 10, cy + 26, hov ? 0xFF193242 : 0xFF11212B);
        g.fill(vx + 10, cy, vx + 13, cy + 26, card.primaryColor());
        g.fill(vx + 10, cy + 25, vx + VIEW_W - 10, cy + 26, hov ? card.accentColor() : 0xFF234152);
        AiSiteRenderer.drawLogo(g, vx + 18, cy + 5, 16, card.logo(), card.primaryColor(), card.accentColor());
        text(g, font, Component.literal(card.title()), vx + 40, cy + 4, TEXTO, .65f);
        String lock = card.isProtected() ? " [PRIV]" : " [PUB]";
        text(g, font, Component.literal("tek://" + card.domain() + lock), vx + 40, cy + 14, card.isProtected() ? AMBAR : card.accentColor(), .48f);
        text(g, font, Component.literal("v" + card.version() + ".0 · " + linkBadge(card.linkType()) + " · " + latency + "ms"),
                vx + VIEW_W - 92, cy + 5, VERDE, .43f);
        text(g, font, Component.translatable("gui.modtek.browser.enter"), vx + VIEW_W - 56, cy + 15, CIANO_CLARO, .48f);
    }

    private void renderBrowserHome(GuiGraphics g, int vx, int vy, OsState s, int mx, int my) {
        g.fill(vx, vy, vx + VIEW_W, vy + VIEW_H, 0xFF0A141B);
        for (int gx = vx + 12; gx < vx + VIEW_W; gx += 12) g.fill(gx, vy, gx + 1, vy + VIEW_H, 0xFF10222E);
        for (int gy = vy + 12; gy < vy + VIEW_H; gy += 12) g.fill(vx, gy, vx + VIEW_W, gy + 1, 0xFF10222E);

        text(g, font, Component.translatable("gui.modtek.browser.home.title"), vx + 10, vy + 7, CIANO_CLARO, .68f);
        int dbx = VIEW_X + VIEW_W - 76, dby = VIEW_Y + 6;
        button(g, leftPos + dbx, topPos + dby, 66, 13, false, in(mx, my, dbx, dby, 66, 13), VERDE);
        centered(g, font, Component.literal("tek://busca"), leftPos + dbx + 33, topPos + dby + 3, TEXTO, .46f);

        // Quick-access pills for built-in tek:// portals!
        String[] pDom = {"mercado.tek", "correio.tek", "wiki.tek", "noticias.tek", "forum.tek", "calc.tek"};
        String[] pLbl = names("text.modtek.portal_tab.", 6);
        int[] pCol = {MarketPages.LILAS, CIANO, CIANO, AMBAR, VERDE, 0xFFB388FF};
        for (int i = 0; i < pDom.length; i++) {
            int px = VIEW_X + 10 + i * 40, py = vy + 21;
            button(g, vx + 10 + i * 40, py, 38, 13, false, in(mx, my, px, VIEW_Y + 21, 38, 13), pCol[i]);
            centered(g, font, Component.literal(pLbl[i]), vx + 10 + i * 40 + 19, py + 4, TEXTO, .46f);
        }

        List<OsState.SiteSummary> list = reachableSites(s);
        int maxRows = 3;
        dirScroll = Math.max(0, Math.min(dirScroll, Math.max(0, list.size() - maxRows)));
        for (int i = 0; i < Math.min(maxRows, list.size() - dirScroll); i++) {
            OsState.SiteSummary card = list.get(i + dirScroll);
            int cy = vy + 39 + i * 29;
            drawSiteCard(g, vx, cy, VIEW_X + 10, VIEW_Y + 39 + i * 29, card, s.latency(), mx, my);
        }
        if (!bookmarks.isEmpty()) {
            StringBuilder bm = new StringBuilder("★ ");
            int cnt = 0;
            for (String b : bookmarks) {
                if (cnt++ >= 3) break;
                bm.append(b.replace("tek://", "")).append("  ");
            }
            text(g, font, Component.literal(bm.toString()), vx + 10, vy + VIEW_H - 9, AMBAR, .40f);
        } else if (list.size() > maxRows) {
            text(g, font, Component.translatable("text.modtek.pc_monitor_screen.2", (dirScroll + 1), Math.min(list.size(), dirScroll + maxRows), list.size()),
                    vx + 10, vy + VIEW_H - 9, FRACO, .42f);
        }
    }

    private void renderBrowserSearch(GuiGraphics g, int vx, int vy, OsState s, int mx, int my) {
        g.fill(vx, vy, vx + VIEW_W, vy + VIEW_H, 0xFF0A1618);
        for (int gx = vx + 12; gx < vx + VIEW_W; gx += 12) g.fill(gx, vy, gx + 1, vy + VIEW_H, 0xFF10282C);
        List<OsState.SiteSummary> aiSites = filteredSites(s);
        List<com.modtek.ai.TekPortalRegistry.PortalMeta> portals = com.modtek.ai.TekPortalRegistry.search(searchQuery, !searchQuery.isBlank());
        int total = portals.size() + aiSites.size();
        text(g, font, Component.translatable("text.modtek.pc_monitor_screen.3", total), vx + 10, vy + 7, VERDE, .62f);

        if (total == 0) {
            centered(g, font, Component.translatable("text.modtek.pc_monitor_screen.4"), vx + VIEW_W / 2, vy + 58, AMBAR, .56f);
            return;
        }
        int maxRows = 3;
        dirScroll = Math.max(0, Math.min(dirScroll, Math.max(0, total - maxRows)));
        for (int i = 0; i < Math.min(maxRows, total - dirScroll); i++) {
            int idx = i + dirScroll;
            int cy = vy + 37 + i * 30;
            int relX = VIEW_X + 10, relY = VIEW_Y + 37 + i * 30;
            if (idx < portals.size()) {
                var p = portals.get(idx);
                boolean hov = in(mx, my, relX, relY, VIEW_W - 20, 26);
                g.fill(vx + 10, cy, vx + VIEW_W - 10, cy + 26, hov ? 0xFF1A2F3A : 0xFF102028);
                g.fill(vx + 10, cy, vx + 13, cy + 26, p.color());
                g.fill(vx + 10, cy + 25, vx + VIEW_W - 10, cy + 26, hov ? p.color() : 0xFF234152);
                text(g, font, Component.literal(p.title()), vx + 18, cy + 4, TEXTO, .60f);
                text(g, font, Component.literal("tek://" + p.domain() + "  [PORTAL]"), vx + 18, cy + 14, p.color(), .46f);
                text(g, font, Component.translatable("gui.modtek.browser.enter"), vx + VIEW_W - 56, cy + 14, CIANO_CLARO, .48f);
            } else {
                drawSiteCard(g, vx, cy, relX, relY, aiSites.get(idx - portals.size()), s.latency(), mx, my);
            }
        }
        if (total > maxRows) {
            text(g, font, Component.translatable("text.modtek.pc_monitor_screen.5", total), vx + 10, vy + VIEW_H - 9, FRACO, .42f);
        }
    }

    private void renderBrowser404(GuiGraphics g, int vx, int vy, int mx, int my) {
        g.fill(vx, vy, vx + VIEW_W, vy + VIEW_H, 0xFF140E14);
        centered(g, font, Component.translatable("text.modtek.pc_monitor_screen.6"), vx + VIEW_W / 2, vy + 24, VERMELHO, 1.8f);
        centered(g, font, Component.translatable("gui.modtek.browser.404"), vx + VIEW_W / 2, vy + 52, TEXTO, .65f);
        centered(g, font, Component.literal(currentUrl), vx + VIEW_W / 2, vy + 66, AMBAR, .55f);
        int bx = VIEW_X + VIEW_W / 2 - 52, by = VIEW_Y + 86, bw = 104, bh = 16;
        button(g, leftPos + bx, topPos + by, bw, bh, false, in(mx, my, bx, by, bw, bh), CIANO);
        centered(g, font, Component.translatable("gui.modtek.browser.back_home"), leftPos + bx + bw / 2, topPos + by + 5, TEXTO, .52f);
    }

    private void error503(GuiGraphics g, int x, int y, int status) {
        boolean blink = time() / 10 % 2 == 0;
        g.fill(x + 1, y + 1, x + CW - 1, y + CH + 1, 0xFF12060A);
        for (int k = 0; k < CH; k += 3) g.fill(x + 1, y + 1 + k, x + CW - 1, y + 2 + k, 0x22FF5A4A);
        centered(g, font, Component.translatable("text.modtek.pc_monitor_screen.7"), x + CW / 2, y + 28, blink ? VERMELHO : 0xFFB03A30, 2.2f);
        centered(g, font, Component.translatable("gui.modtek.os.503"), x + CW / 2, y + 58, TEXTO, .8f);
        centered(g, font, Component.translatable("gui.modtek.os.503." + status), x + CW / 2, y + 74, AMBAR, .6f);
        List<FormattedCharSequence> help = font.split(Component.translatable("gui.modtek.os.503.help." + status), 300);
        for (int i = 0; i < help.size(); i++) {
            g.pose().pushPose();
            g.pose().translate(x + 18, y + 96 + i * 8, 0);
            g.pose().scale(com.modtek.core.client.GuiFx.crisp(.6f), com.modtek.core.client.GuiFx.crisp(.6f), 1f);
            g.drawString(font, help.get(i), 0, 0, FRACO, false);
            g.pose().popPose();
        }
    }

    private void plantsTab(GuiGraphics g, int x, int y, OsState s, int mx, int my) {
        text(g, font, Component.translatable("gui.modtek.os.total", s.totalOutput()), x, y, AMBAR, .65f);
        if (s.version() < 2) {
            text(g, font, Component.translatable("gui.modtek.os.plants.v1"), x, y + 14, FRACO, .55f);
            return;
        }
        if (s.version() >= 4) {
            int bx = CX + CW - 92, by = CY + 1;
            button(g, leftPos + bx, topPos + by, 84, 11, s.autoOpt(), in(mx, my, bx, by, 84, 11), CIANO);
        }
        List<OsState.Plant> list = s.plants();
        if (list.isEmpty()) {
            text(g, font, Component.translatable("gui.modtek.os.plants.none"), x, y + 14, FRACO, .55f);
            return;
        }
        int rows = 12;
        scroll = Math.max(0, Math.min(scroll, list.size() - rows));
        for (int i = 0; i < Math.min(rows, list.size() - scroll); i++) {
            OsState.Plant p = list.get(i + scroll);
            int ry = y + 14 + i * 11;
            g.fill(x - 2, ry - 1, x + CW - 14, ry + 9, i % 2 == 0 ? 0x22FFFFFF : 0x11FFFFFF);
            g.fill(x, ry + 2, x + 4, ry + 6, p.running() ? VERDE : VERMELHO);
            text(g, font, Component.literal((i + scroll + 1) + ". ").append(p.name()), x + 7, ry + 1, TEXTO, .55f);
            text(g, font, Component.literal(p.output() + " FE/t"), x + 150, ry + 1, AMBAR, .55f);
            if (s.version() >= 3 && p.controllable()) {
                int bx = CX + 6 + CW - 52, by = CY + 4 + 14 + i * 11 - 1;
                button(g, leftPos + bx, topPos + by, 36, 10, p.running(), in(mx, my, bx, by, 36, 10), CIANO);
            }
        }
    }

    private void assistantTab(GuiGraphics g, int x, int y, OsState s) {
        text(g, font, Component.translatable("gui.modtek.os.assistant", "v" + s.version() + ".0"), x, y, CIANO, .6f);
        if (com.modtek.ai.client.RecipeCardScreen.hasLast()) {
            g.fill(x + CW - 84, y - 2, x + CW - 14, y + 9, 0xFF16323A);
            g.renderOutline(x + CW - 84, y - 2, 70, 11, CIANO);
            com.modtek.core.client.GuiFx.fit(g, font, Component.translatable("gui.modtek.card.again"), x + CW - 81, y, 64, TEXTO);
        }
        int ly = y + 12;
        int maxLines = 14;
        List<Component> chat = s.chat();
        java.util.ArrayList<FormattedCharSequence> lines = new java.util.ArrayList<>();
        for (Component c : chat) lines.addAll(font.split(c, (int) ((CW - 14) / .6f)));
        int from = Math.max(0, lines.size() - maxLines);
        for (int i = from; i < lines.size(); i++) {
            g.pose().pushPose();
            g.pose().translate(x, ly + (i - from) * 8, 0);
            g.pose().scale(com.modtek.core.client.GuiFx.crisp(.6f), com.modtek.core.client.GuiFx.crisp(.6f), 1f);
            g.drawString(font, lines.get(i), 0, 0, TEXTO, false);
            g.pose().popPose();
        }
        if (!s.keyboard()) text(g, font, Component.translatable("gui.modtek.os.no_keyboard"), x, y + CH - 18, AMBAR, .6f);
    }

    private void pcTab(GuiGraphics g, int x, int y, OsState s, int mx, int my) {
        // 8 compact sub-apps inside Meu PC: Pecas | FE | Notas | Plan | Impl | Cam | Treino | Rede
        for (int i = 0; i < 8; i++) {
            int relBx = CX + 6 + CW - 262 + i * 32;
            int col = i == 5 ? VERDE : (i == 6 ? 0xFFB388FF : (i == 7 ? CIANO_CLARO : (i == 1 || i == 4 ? AMBAR : CIANO)));
            button(g, leftPos + relBx, y - 1, 30, 11, pcSubTab == i, in(mx, my, relBx, CY + 3, 30, 11), col);
        }
        if (pcSubTab == 6) {
            renderTrainingApp(g, x, y + 18, s);
            return;
        }
        if (pcSubTab == 7) {
            renderTopologyApp(g, x, y + 18, s);
            return;
        }
        if (pcSubTab == 5) {
            renderCrtCameras(g, x, y + 16, s, mx, my);
            return;
        }
        if (pcSubTab == 3) {
            // App Planejador de Cluster (proxima versao da IA + balanco FE/t)
            int nextV = Math.min(4, Math.max(1, s.version() + 1));
            com.modtek.ai.AiVersion target = com.modtek.ai.AiVersion.byId(nextV);
            text(g, font, (s.version() >= 4 ? Component.translatable("text.modtek.pc_monitor_screen.8") : Component.translatable("text.modtek.pc_monitor_screen.9", target.label())), x, y + 18, CIANO_CLARO, .62f);
            String[] names = {"Racks", "RAM", "VRAM", "DISCO"};
            long[] have = {s.runningRacks(), s.ram(), s.vram(), s.storage()};
            long[] need = {target.racks, target.ram, target.vram, target.storage};
            for (int i = 0; i < 4; i++) {
                int ry = y + 34 + i * 20;
                float pct = need[i] <= 0 ? 1f : Math.min(1f, have[i] / (float) need[i]);
                String label = i == 0
                        ? names[i] + ": " + have[i] + " / " + need[i]
                        : names[i] + ": " + HardwarePart.gb(have[i]) + " / " + HardwarePart.gb(need[i]);
                text(g, font, Component.literal(label), x, ry, pct >= 1f ? VERDE : TEXTO, .52f);
                hbar(g, x, ry + 9, CW - 24, 6, pct, pct >= 1f ? VERDE : AMBAR);
            }
            int net = s.totalOutput() - s.draw();
            text(g, font, Component.translatable("text.modtek.os.balance", s.totalOutput(), s.draw(), (net >= 0 ? "+" : "") + net),
                    x, y + 120, net >= 0 ? VERDE : VERMELHO, .54f);
            return;
        }
        if (pcSubTab == 4) {
            // App Controle de Implantes (liga/desliga individualmente sem desinstalar!)
            text(g, font, Component.translatable("text.modtek.os.implants"), x, y + 18, CIANO_CLARO, .62f);
            com.modtek.surgery.ImplantType[] all = com.modtek.surgery.ImplantType.values();
            for (int i = 0; i < all.length; i++) {
                int ry = y + 34 + i * 17;
                boolean has = minecraft != null && minecraft.player != null && com.modtek.surgery.PlayerImplants.has(minecraft.player, all[i]);
                boolean en = has && com.modtek.surgery.PlayerImplants.isEnabled(minecraft.player, all[i]);
                g.fill(x, ry, x + CW - 24, ry + 15, has ? 0xFF132632 : 0xFF161A20);
                g.fill(x, ry, x + 3, ry + 15, has ? (en ? VERDE : AMBAR) : 0xFF3E4856);
                text(g, font, all[i].displayName(), x + 8, ry + 4, has ? TEXTO : FRACO, .54f);
                if (has) {
                    int relBx = CX + 6 + CW - 76;
                    button(g, leftPos + relBx, ry + 1, 48, 13, en, in(mx, my, relBx, CY + 4 + 34 + i * 17 + 1, 48, 13), VERDE);
                    centered(g, font, (en ? Component.translatable("text.modtek.pc_monitor_screen.10") : Component.translatable("text.modtek.pc_monitor_screen.11")), leftPos + relBx + 24, ry + 5, TEXTO, .46f);
                } else {
                    text(g, font, Component.translatable("text.modtek.os.not_installed"), x + CW - 84, ry + 6, FRACO, .46f);
                }
            }
            return;
        }
        if (pcSubTab == 1) {
            // App Energia (requer GPU no gabinete!)
            if (!s.pcHasGpu()) {
                centered(g, font, Component.translatable("text.modtek.os.need_gpu"), x + CW / 2 - 6, y + 36, AMBAR, 1.0f);
                centered(g, font, Component.translatable("text.modtek.os.need_gpu1"), x + CW / 2 - 6, y + 58, FRACO, .58f);
                centered(g, font, Component.translatable("text.modtek.os.need_gpu2"), x + CW / 2 - 6, y + 68, FRACO, .58f);
                return;
            }
            text(g, font, Component.translatable("text.modtek.os.history"), x, y + 16, CIANO, .55f);
            int[] hist = s.powerHistory();
            int max = 100;
            for (int v : hist) if (v > max) max = v;
            int gx = x, gy = y + 28, gw = 148, gh = 68;
            g.fill(gx, gy, gx + gw, gy + gh, 0xFF0A141C);
            if (hist.length > 0) {
                int bw = Math.max(2, gw / hist.length - 1);
                for (int i = 0; i < hist.length; i++) {
                    int bh = Math.round(gh * (hist[i] / (float) max));
                    int bx = gx + 2 + i * (bw + 1);
                    if (bh > 0) {
                        g.fill(bx, gy + gh - bh, bx + bw, gy + gh, CIANO_ESCURO);
                        g.fill(bx, gy + gh - bh, bx + bw, gy + gh - bh + 2, CIANO_CLARO);
                    }
                }
            }
            text(g, font, Component.translatable("text.modtek.os.peak", max, s.totalOutput()), x, gy + gh + 5, AMBAR, .5f);
            // Real 2D Top-Down Plant Radar using actual (dx, dz) world coordinates relative to PC!
            int rx = x + 158, ry = y + 28, rsz = 84;
            int rcx = rx + rsz / 2, rcy = ry + rsz / 2;
            text(g, font, Component.translatable("text.modtek.os.radar"), rx, y + 16, CIANO, .55f);
            g.fill(rx, ry, rx + rsz, ry + rsz, 0xFF0A1614);
            g.fill(rx, rcy, rx + rsz, rcy + 1, 0x3335D6F0);
            g.fill(rcx, ry, rcx + 1, ry + rsz, 0x3335D6F0);
            g.fill(rcx - 1, rcy - 1, rcx + 2, rcy + 2, CIANO_CLARO);
            net.minecraft.core.BlockPos base = menu.pos;
            List<OsState.Plant> ps = s.plants();
            float range = s.version() >= 4 ? 128f : 64f;
            int half = rsz / 2 - 5;
            for (OsState.Plant p : ps) {
                net.minecraft.core.BlockPos bp = net.minecraft.core.BlockPos.of(p.pos());
                float dx = (bp.getX() - base.getX()) / range;
                float dz = (bp.getZ() - base.getZ()) / range;
                int px = rcx + Math.round(net.minecraft.util.Mth.clamp(dx, -1f, 1f) * half);
                int py = rcy + Math.round(net.minecraft.util.Mth.clamp(dz, -1f, 1f) * half);
                g.fill(px - 1, py - 1, px + 2, py + 2, p.running() ? VERDE : VERMELHO);
            }
            text(g, font, Component.translatable("text.modtek.os.radar_key"), rx, ry + rsz + 4, FRACO, .44f);
            return;
        }
        if (pcSubTab == 2) {
            // App Notas & Logs filtravel (salvo no SSD do PC!)
            text(g, font, Component.translatable("text.modtek.os.notes", s.pcNoteMax()), x, y + 16, CIANO, .5f);
            button(g, x + CW - 54, y + 26, 40, 13, false, in(mx, my, CX + 6 + CW - 54, CY + 30, 40, 13), VERDE);
            text(g, font, Component.translatable("text.modtek.os.logs"), x, y + 48, AMBAR, .52f);
            // Category filter pills: Tudo | Cam | FE | IA
            String[] fLbl = new String[4];
            for (int i = 0; i < 4; i++) fLbl[i] = Component.translatable("text.modtek.os.log_filter." + i).getString();
            int[] fCol = {CIANO, VERDE, AMBAR, 0xFFB388FF};
            for (int i = 0; i < 4; i++) {
                int fx = CX + 6 + 68 + i * 36;
                button(g, leftPos + fx, y + 46, 33, 10, logFilter == i, in(mx, my, fx, CY + 50, 33, 10), fCol[i]);
                centered(g, font, Component.literal(fLbl[i]), leftPos + fx + 16, y + 49, TEXTO, .40f);
            }
            java.util.List<String> filtered = new java.util.ArrayList<>();
            for (String raw : s.eventLogs()) {
                String l = com.modtek.ai.AiMemorySavedData.read(raw).getString();
                String lo = l.toLowerCase(java.util.Locale.ROOT);
                boolean keep = switch (logFilter) {
                    case 1 -> lo.contains("câm") || lo.contains("cam") || lo.contains("intru") || lo.contains("ameaç") || lo.contains("hostil");
                    case 2 -> lo.contains("fe") || lo.contains("temp") || lo.contains("°c") || lo.contains("rack") || lo.contains("ups") || lo.contains("queda") || lo.contains("blackout");
                    case 3 -> lo.contains("ia") || lo.contains("treino") || lo.contains("checkpoint") || lo.contains("regra") || lo.contains("train") || lo.contains("rule") || lo.contains("ai ") || lo.contains("v2") || lo.contains("v3") || lo.contains("v4");
                    default -> true;
                };
                if (keep) filtered.add(l);
            }
            if (filtered.isEmpty()) {
                text(g, font, Component.translatable("text.modtek.os.no_logs"), x, y + 61, FRACO, .5f);
            } else {
                int from = Math.max(0, filtered.size() - 7);
                for (int i = from; i < filtered.size(); i++) {
                    String line = filtered.get(i);
                    String lo = line.toLowerCase(java.util.Locale.ROOT);
                    int col = (lo.contains("alerta") || lo.contains("erro") || lo.contains("queda") || lo.contains("hostil"))
                            ? VERMELHO : (lo.contains("throttl") || lo.contains("aviso") || lo.contains("regra") ? AMBAR : TEXTO);
                    text(g, font, Component.literal("• " + (line.length() > 54 ? line.substring(0, 53) + "…" : line)),
                            x, y + 61 + (i - from) * 10, col, .46f);
                }
            }
            return;
        }
        text(g, font, Component.translatable(s.pcPowered() ? "gui.modtek.os.pc.on" : "gui.modtek.os.pc.off", s.pcDraw()), x, y,
                s.pcPowered() ? CIANO_CLARO : VERMELHO, .56f);
        String[] slots = {"mb", "cpu", "cooler", "ram", "ram", "gpu", "drive", "psu"};
        int[] parts = s.pcParts();
        for (int i = 0; i < Math.min(parts.length, slots.length); i++) {
            int ry = y + 12 + i * 17;
            Component label = Component.translatable("gui.modtek.pc.slot." + slots[i]);
            text(g, font, label, x, ry + 5, FRACO, .55f);
            if (parts[i] >= 0 && parts[i] < HardwarePart.values().length) {
                HardwarePart p = HardwarePart.values()[parts[i]];
                g.renderItem(new ItemStack(ModItems.HARDWARE.get(p).get()), x + 60, ry);
                Component name = Component.translatable("item.modtek." + p.id);
                text(g, font, name, x + 80, ry + 2, TEXTO, .55f);
                String spec = switch (p.type) {
                    case RAM, GPU, DRIVE -> HardwarePart.gb(p.capacity);
                    case CPU -> p.capacity + " pts";
                    default -> "";
                };
                text(g, font, Component.literal(spec + (p.fe > 0 ? "  -" + p.fe + " FE/t" : "")), x + 80, ry + 9, CIANO, .5f);
            } else {
                text(g, font, Component.translatable("gui.modtek.os.pc.empty"), x + 60, ry + 5, 0xFF5E6A78, .55f);
            }
        }
    }

    private void renderCrtCameras(GuiGraphics g, int x, int y, OsState s, int mx, int my) {
        List<OsState.CameraFeed> cams = s.cameras();
        int crtX = x + 68, crtY = y, crtW = CW - 80, crtH = 104;
        boolean blink = (time() / 12) % 2 == 0;

        if (cams.isEmpty()) {
            g.fill(x, y, x + CW - 12, y + 116, 0xFF06110C);
            for (int sy = y; sy < y + 116; sy += 3) g.fill(x, sy, x + CW - 12, sy + 1, 0x2230FF90);
            centered(g, font, Component.translatable("text.modtek.pc_monitor_screen.12"), x + (CW - 12) / 2, y + 36, blink ? VERMELHO : 0xFF702828, 1.4f);
            centered(g, font, Component.translatable("text.modtek.pc_monitor_screen.13"), x + (CW - 12) / 2, y + 60, 0xFF70D8A0, .52f);
            centered(g, font, Component.translatable("text.modtek.pc_monitor_screen.14"), x + (CW - 12) / 2, y + 72, FRACO, .46f);
            return;
        }

        if (selectedCam >= cams.size()) selectedCam = 0;
        // Left selector list
        for (int i = 0; i < Math.min(6, cams.size()); i++) {
            OsState.CameraFeed c = cams.get(i);
            int ry = y + i * 18;
            boolean sel = i == selectedCam;
            boolean hov = in(mx, my, CX + 6, CY + 20 + i * 18, 62, 16);
            boolean threat = c.hostiles() > 0 || c.intruders() > 0;
            g.fill(x, ry, x + 62, ry + 16, sel ? 0xFF14382A : (hov ? 0xFF0E241C : 0xFF0A1712));
            g.fill(x, ry, x + 2, ry + 16, sel ? VERDE : 0xFF1E4434);
            int led = threat ? (blink ? VERMELHO : 0xFF662020) : (c.degraded() ? AMBAR : VERDE);
            g.fill(x + 5, ry + 6, x + 9, ry + 10, led);
            text(g, font, Component.literal("CAM 0" + (i + 1)), x + 13, ry + 2, sel ? 0xFFA8FFD0 : TEXTO, .48f);
            String stTxt = threat ? (c.hostiles() + c.intruders()) + " ALERTA" : (c.degraded() ? "DEGRAD." : "LIVRE");
            text(g, font, Component.literal(stTxt), x + 13, ry + 9, threat ? VERMELHO : (c.degraded() ? AMBAR : 0xFF56C08A), .38f);
        }

        // Right CRT live tactical viewport
        OsState.CameraFeed cam = cams.get(selectedCam);
        net.minecraft.core.BlockPos cp = net.minecraft.core.BlockPos.of(cam.pos());
        g.fill(crtX - 1, crtY - 1, crtX + crtW + 1, crtY + crtH + 1, 0xFF285842);
        g.fill(crtX, crtY, crtX + crtW, crtY + crtH, 0xFF06130D);

        // Tactical radar grid (range ±12 blocks)
        int rcx = crtX + crtW / 2, rcy = crtY + crtH / 2;
        g.fill(crtX, rcy, crtX + crtW, rcy + 1, 0x332CE896);
        g.fill(rcx, crtY, rcx + 1, crtY + crtH, 0x332CE896);
        // Inner ±6m box
        int halfW = crtW / 2 - 8, halfH = crtH / 2 - 12;
        g.fill(rcx - halfW / 2, rcy - halfH / 2, rcx + halfW / 2, rcy - halfH / 2 + 1, 0x222CE896);
        g.fill(rcx - halfW / 2, rcy + halfH / 2, rcx + halfW / 2, rcy + halfH / 2 + 1, 0x222CE896);
        g.fill(rcx - halfW / 2, rcy - halfH / 2, rcx - halfW / 2 + 1, rcy + halfH / 2, 0x222CE896);
        g.fill(rcx + halfW / 2, rcy - halfH / 2, rcx + halfW / 2 + 1, rcy + halfH / 2, 0x222CE896);
        // Camera center marker
        g.fill(rcx - 1, rcy - 1, rcx + 2, rcy + 2, 0xFF88FFCA);

        // Live entity blips from server scan
        OsState.CamBlip firstThreat = null;
        for (OsState.CamBlip bl : cam.blips()) {
            int bx = rcx + Math.round((bl.dx() / 12f) * halfW);
            int by = rcy + Math.round((bl.dz() / 12f) * halfH);
            if (bl.kind() == 0) {
                if (firstThreat == null) firstThreat = bl;
                int cCol = blink ? VERMELHO : 0xFFCC3333;
                g.fill(bx - 3, by, bx + 4, by + 1, cCol);
                g.fill(bx, by - 3, bx + 1, by + 4, cCol);
                g.fill(bx - 1, by - 1, bx + 2, by + 2, VERMELHO);
            } else if (bl.kind() == 1) {
                if (firstThreat == null) firstThreat = bl;
                g.fill(bx - 2, by - 2, bx + 3, by + 3, AMBAR);
            } else {
                g.fill(bx - 1, by - 1, bx + 2, by + 2, CIANO_CLARO);
            }
            text(g, font, Component.literal(bl.label()), bx + 4, by - 3, bl.kind() == 0 ? 0xFFFF8888 : (bl.kind() == 1 ? AMBAR : CIANO_CLARO), .36f);
        }

        // CRT scanlines + moving sweep bar
        for (int sy = crtY; sy < crtY + crtH; sy += 2) {
            g.fill(crtX, sy, crtX + crtW, sy + 1, 0x1A000000);
        }
        int sweepY = crtY + (int) ((time() * 2L) % crtH);
        g.fill(crtX, sweepY, crtX + crtW, Math.min(crtY + crtH, sweepY + 3), 0x2444FFAA);

        // Static interference bars when network is saturated
        if (cam.degraded()) {
            for (int k = 0; k < 5; k++) {
                int ny = crtY + (int) (((time() * 7 + k * 23) % (crtH - 2)));
                g.fill(crtX, ny, crtX + crtW, ny + 1, 0x55AAFFCC);
            }
            centered(g, font, Component.translatable("text.modtek.pc_monitor_screen.15"), rcx, crtY + 14, AMBAR, .44f);
        }

        // Top CRT overlay: REC + CAM + XYZ
        g.fill(crtX + 4, crtY + 4, crtX + 8, crtY + 8, blink ? VERMELHO : 0xFF4A1010);
        text(g, font, Component.literal("REC  CAM 0" + (selectedCam + 1)), crtX + 11, crtY + 3, 0xFF9CFFC8, .44f);
        String xyz = cp.getX() + ", " + cp.getY() + ", " + cp.getZ();
        text(g, font, Component.literal(xyz), crtX + crtW - Math.round(font.width(xyz) * 0.40f) - 4, crtY + 3, 0xFF66CC9A, .40f);

        // Bottom telemetry bar
        g.fill(crtX, crtY + crtH - 12, crtX + crtW, crtY + crtH, 0xCC04100A);
        text(g, font, snapshot(cam.snapshot()), crtX + 4, crtY + crtH - 9,
                (cam.hostiles() > 0 || cam.intruders() > 0) ? VERMELHO : 0xFF6CE8AA, .42f);

        // Legend + target hint under CRT
        String info = firstThreat != null
                ? Component.translatable("text.modtek.cam.near", firstThreat.label(), firstThreat.dx(), firstThreat.dz()).getString()
                : Component.translatable("text.modtek.cam.range").getString();
        text(g, font, Component.literal(info), crtX, crtY + crtH + 5, firstThreat != null ? AMBAR : FRACO, .44f);
    }

    private void renderTrainingApp(GuiGraphics g, int x, int y, OsState s) {
        int bw = CW - 16;
        g.fill(x, y, x + bw, y + 114, 0xFF0C1220);
        g.fill(x, y, x + bw, y + 1, 0xFFB388FF);
        text(g, font, Component.translatable("text.modtek.pc_monitor_screen.16", s.version()), x + 8, y + 6, 0xFFD8BEFF, .58f);

        if (s.trainingTarget() <= 0) {
            centered(g, font, Component.translatable("text.modtek.pc_monitor_screen.17"), x + bw / 2, y + 36, FRACO, .66f);
            centered(g, font, Component.translatable("text.modtek.pc_monitor_screen.18"), x + bw / 2, y + 52, CIANO, .48f);
        } else {
            int pct = Math.max(0, Math.min(100, s.trainingPct()));
            text(g, font, Component.translatable("text.modtek.pc_monitor_screen.19", s.trainingTarget(), pct, s.trainingEtaSec()),
                    x + 8, y + 24, TEXTO, .54f);
            int px = x + 8, py = y + 38, pw = bw - 16;
            hbar(g, px, py, pw, 12, pct / 100f, pct >= 75 ? VERDE : 0xFFB388FF);
            // Checkpoint markers at 25%, 50%, 75%
            for (int cp : new int[]{25, 50, 75}) {
                int cx = px + Math.round(pw * (cp / 100f));
                boolean reached = pct >= cp;
                g.fill(cx, py - 2, cx + 1, py + 14, reached ? VERDE : AMBAR);
                text(g, font, Component.literal(cp + "%"), cx - 7, py + 16, reached ? VERDE : FRACO, .40f);
            }
            text(g, font, Component.translatable("text.modtek.pc_monitor_screen.20"),
                    x + 8, y + 66, 0xFF9AC8FF, .44f);
        }

        // Cluster thermal & power footer
        int tempCol = s.temp() >= 80f ? VERMELHO : (s.temp() >= 65f ? AMBAR : VERDE);
        g.fill(x + 8, y + 84, x + bw - 8, y + 106, 0xFF121C2C);
        text(g, font, Component.translatable("text.modtek.pc_monitor_screen.21", s.runningRacks(), s.racks(), Math.round(s.temp())),
                x + 14, y + 89, tempCol, .48f);
        text(g, font, (s.temp() >= 80f ? Component.translatable("text.modtek.pc_monitor_screen.22") : Component.translatable("text.modtek.pc_monitor_screen.23")),
                x + 14, y + 97, s.temp() >= 80f ? VERMELHO : FRACO, .42f);
    }

    private void renderTopologyApp(GuiGraphics g, int x, int y, OsState s) {
        int bw = CW - 16;
        g.fill(x, y, x + bw, y + 114, 0xFF09141C);
        g.fill(x, y, x + bw, y + 1, CIANO);
        text(g, font, Component.translatable("text.modtek.pc_monitor_screen.24", s.network()), x + 8, y + 6, CIANO_CLARO, .56f);

        // Visual node diagram: [PC] --- [LINK] --- [IA] ---> [Racks / Usinas / Cam]
        int cy = y + 48;
        g.fill(x + 42, cy, x + 104, cy + 2, CIANO);
        g.fill(x + 136, cy, x + 178, cy + 2, s.temp() >= 80f ? VERMELHO : VERDE);

        // Node PC
        g.fill(x + 10, cy - 12, x + 46, cy + 14, 0xFF142A3A);
        g.fill(x + 10, cy - 12, x + 46, cy - 10, CIANO_CLARO);
        centered(g, font, Component.literal("PC"), x + 28, cy - 4, TEXTO, .50f);
        centered(g, font, Component.literal(s.pcPowered() ? "ON" : "OFF"), x + 28, cy + 4, s.pcPowered() ? VERDE : VERMELHO, .38f);

        // Link badge
        centered(g, font, Component.literal(linkBadge(s.link())), x + 74, cy - 10, CIANO_CLARO, .42f);
        centered(g, font, Component.literal(s.latency() + " ms"), x + 74, cy + 5, VERDE, .40f);

        // Node IA
        g.fill(x + 102, cy - 14, x + 142, cy + 16, 0xFF1A1432);
        g.fill(x + 102, cy - 14, x + 142, cy - 12, 0xFFB388FF);
        centered(g, font, Component.literal(com.modtek.core.Lang.of("text.modtek.site.ai_v0", s.version())), x + 122, cy - 5, 0xFFD8BEFF, .48f);
        centered(g, font, Component.translatable("text.modtek.pc_monitor_screen.25"), x + 122, cy + 4, VERDE, .38f);

        // Right fanout: Racks / Usinas / Cameras
        String[] names = {"Racks: " + s.runningRacks() + "/" + s.racks(),
                com.modtek.core.Lang.of("text.modtek.site.plants_c") + s.plants().size(),
                com.modtek.core.Lang.of("text.modtek.site.cams") + s.cameras().size()};
        int[] cols = {s.temp() >= 80f ? VERMELHO : VERDE, AMBAR, CIANO_CLARO};
        for (int i = 0; i < 3; i++) {
            int ny = y + 22 + i * 24;
            g.fill(x + 178, ny, x + bw - 8, ny + 18, 0xFF10222E);
            g.fill(x + 178, ny, x + 181, ny + 18, cols[i]);
            text(g, font, Component.literal(names[i]), x + 186, ny + 5, TEXTO, .45f);
        }

        // Bottom summary
        text(g, font, Component.literal("RAM: " + HardwarePart.gb(s.ram()) + "  ·  VRAM: " + HardwarePart.gb(s.vram())
                + "  ·  Disco: " + HardwarePart.gb(s.storage())), x + 8, y + 98, FRACO, .43f);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        g.drawString(font, title, 8, 6, TEXTO, false);
        OsState s = st();
        Component net = s.status() == 0 ? Component.literal(s.network() + "  " + s.latency() + " ms") : Component.translatable("gui.modtek.os.offline");
        g.drawString(font, net, W - 8 - font.width(net), 6, s.status() == 0 ? CIANO : VERMELHO, false);
        for (int i = 0; i < TABS.length; i++) {
            centered(g, font, Component.translatable("gui.modtek.os.tab." + TABS[i]), CX + i * 66 + 32, TAB_Y + 3, TEXTO, .6f);
        }
        if (s.status() == 0 && tab == 0) {
            centered(g, font, Component.literal("←"), CX + 8, ADDR_Y + 3, TEXTO, .56f);
            centered(g, font, Component.literal("→"), CX + 22, ADDR_Y + 3, TEXTO, .56f);
            centered(g, font, Component.literal("⌂"), CX + 37, ADDR_Y + 3, TEXTO, .58f);
            centered(g, font, Component.literal("⌕"), CX + 53, ADDR_Y + 3, TEXTO, .58f);
            centered(g, font, Component.literal("★"), CX + CW - 35, ADDR_Y + 3, bookmarks.contains(currentUrl) ? AMBAR : FRACO, .56f);
            centered(g, font, Component.translatable("gui.modtek.browser.go"), CX + CW - 15, ADDR_Y + 3, TEXTO, .52f);
        }
        if (tab == 3) {
            String[] pTabs = names("text.modtek.pc_tab.", 8);
            for (int i = 0; i < 8; i++) {
                centered(g, font, Component.literal(pTabs[i]), CX + 6 + CW - 262 + i * 32 + 15, CY + 5, TEXTO, .39f);
            }
            if (pcSubTab == 2) {
                centered(g, font, Component.translatable("text.modtek.os.save"), CX + 6 + CW - 34, CY + 33, TEXTO, .48f);
            }
        }
        if (s.status() == 0 && enteredSite && tab == 1) {
            if (s.version() >= 4) {
                centered(g, font, Component.translatable(s.autoOpt() ? "gui.modtek.os.auto.on" : "gui.modtek.os.auto.off"), CX + CW - 50, CY + 3, TEXTO, .5f);
            }
            if (s.version() >= 3) {
                int rows = Math.min(12, s.plants().size() - scroll);
                for (int i = 0; i < rows; i++) {
                    OsState.Plant p = s.plants().get(i + scroll);
                    if (p.controllable()) {
                        centered(g, font, Component.translatable(p.running() ? "gui.modtek.os.stop" : "gui.modtek.os.start"),
                                CX + 6 + CW - 34, CY + 4 + 14 + i * 11 + 1, TEXTO, .5f);
                    }
                }
            }
        }
    }

    // =============================================================================================
    @Override
    public boolean mouseClicked(double mxd, double myd, int button) {
        int mx = (int) mxd - leftPos, my = (int) myd - topPos;
        if (button == 0) {
            for (int i = 0; i < TABS.length; i++) {
                if (in(mx, my, CX + i * 66, TAB_Y, 64, TAB_H)) {
                    tab = i;
                    scroll = 0;
                    return true;
                }
            }
            OsState s = st();
            if (s.status() == 0 && tab == 2 && enteredSite && com.modtek.ai.client.RecipeCardScreen.hasLast() && in(mx, my, CX + 6 + CW - 84, CY + 2, 70, 11)) {
                com.modtek.ai.client.RecipeCardScreen.again();
                return true;
            }
            if (s.status() != 1 && tab == 3) {
                for (int i = 0; i < 8; i++) {
                    int bx = CX + 6 + CW - 262 + i * 32;
                    if (in(mx, my, bx, CY + 3, 30, 11)) {
                        pcSubTab = i;
                        return true;
                    }
                }
                if (pcSubTab == 5) {
                    List<OsState.CameraFeed> cams = s.cameras();
                    for (int i = 0; i < Math.min(6, cams.size()); i++) {
                        if (in(mx, my, CX + 6, CY + 20 + i * 18, 62, 16)) {
                            selectedCam = i;
                            return true;
                        }
                    }
                }
                if (pcSubTab == 2 && in(mx, my, CX + 6 + CW - 54, CY + 30, 40, 13)) {
                    String txt = noteBox.getValue();
                    lastSyncedNote = txt;
                    send(3, 0, txt);
                    return true;
                }
                if (pcSubTab == 2) {
                    for (int i = 0; i < 4; i++) {
                        int fx = CX + 6 + 68 + i * 36;
                        if (in(mx, my, fx, CY + 50, 33, 10)) {
                            logFilter = i;
                            return true;
                        }
                    }
                }
                if (pcSubTab == 4) {
                    com.modtek.surgery.ImplantType[] all = com.modtek.surgery.ImplantType.values();
                    for (int i = 0; i < all.length; i++) {
                        int relBx = CX + 6 + CW - 76;
                        int relBy = CY + 4 + 34 + i * 17 + 1;
                        if (in(mx, my, relBx, relBy, 48, 13)) {
                            send(4, i, "");
                            return true;
                        }
                    }
                }
            }
            if (s.status() == 0) {
                // Click inside Browser tab
                if (tab == 0) {
                    if (in(mx, my, CX + 2, ADDR_Y, 13, ADDR_H)) { navBack(); return true; }
                    if (in(mx, my, CX + 16, ADDR_Y, 13, ADDR_H)) { navForward(); return true; }
                    if (in(mx, my, CX + 30, ADDR_Y, 15, ADDR_H)) { navigateTo(HOME_URL); return true; }
                    if (in(mx, my, CX + 46, ADDR_Y, 15, ADDR_H)) { navigateTo(SEARCH_URL); return true; }
                    if (in(mx, my, CX + CW - 42, ADDR_Y, 13, ADDR_H)) { toggleBookmark(); return true; }
                    if (in(mx, my, CX + CW - 28, ADDR_Y, 26, ADDR_H)) { navigateTo(urlBox.getValue()); return true; }

                    var portal = com.modtek.ai.TekPortalRegistry.find(currentUrl);
                    OsState.SiteSummary viewing = findSiteByUrl(s, currentUrl);
                    if (portal != null) {
                        if (portal.domain().equals("wiki.tek")) {
                            for (int i = 0; i < com.modtek.ai.TekPortalRegistry.WIKI.size(); i++) {
                                if (in(mx, my, VIEW_X + 3, VIEW_Y + 18 + i * 18, 56, 15)) {
                                    wikiTopic = i;
                                    return true;
                                }
                            }
                        } else if (portal.domain().equals("forum.tek")) {
                            if (forumThread >= 0) {
                                if (in(mx, my, VIEW_X + 6, VIEW_Y + 19, 44, 11)) {
                                    forumThread = -1;
                                    return true;
                                }
                            } else {
                                for (int i = 0; i < com.modtek.ai.TekPortalRegistry.FORUM.size(); i++) {
                                    if (in(mx, my, VIEW_X + 6, VIEW_Y + 19 + i * 21, VIEW_W - 12, 18)) {
                                        forumThread = i;
                                        return true;
                                    }
                                }
                            }
                        } else if (portal.domain().equals("mercado.tek")) {
                            long[] a = MarketPages.click(mx - VIEW_X, my - VIEW_Y, VIEW_W, VIEW_H);
                            if (a != null) {
                                send((int) a[0], a[1], "");
                                return true;
                            }
                        } else if (portal.domain().equals("correio.tek")) {
                            if (in(mx, my, VIEW_X + VIEW_W - 48, VIEW_Y + VIEW_H - 16, 42, 12)) {
                                sendMural();
                                return true;
                            }
                        } else if (portal.domain().equals("calc.tek")) {
                            for (int v = 1; v <= 4; v++) {
                                if (in(mx, my, VIEW_X + 6 + (v - 1) * 42, VIEW_Y + 19, 38, 12)) {
                                    calcVersion = v;
                                    return true;
                                }
                            }
                        }
                    } else if (viewing != null) {
                        if (siteSubPage == 3) {
                            int bx = VIEW_X + VIEW_W - 48, by = VIEW_Y + VIEW_H - 16;
                            if (in(mx, my, bx, by, 42, 12)) {
                                sendMural();
                                return true;
                            }
                        }
                        int renderH = siteSubPage == 3 ? VIEW_H - 20 : VIEW_H;
                        float cx = (mx - VIEW_X) * (AiSiteRenderer.CANVAS_W / (float) VIEW_W);
                        float cy = (my - VIEW_Y) * (AiSiteRenderer.CANVAS_H / (float) renderH);
                        if (AiSiteRenderer.HitMap.hitNav(cx, cy, siteHits.navHomeX, siteHits.navHomeW)) {
                            setSubPage(viewing.domain(), 0); return true;
                        }
                        if (AiSiteRenderer.HitMap.hitNav(cx, cy, siteHits.navSobreX, siteHits.navSobreW)) {
                            setSubPage(viewing.domain(), 1); return true;
                        }
                        if (AiSiteRenderer.HitMap.hitNav(cx, cy, siteHits.navStatusX, siteHits.navStatusW)) {
                            setSubPage(viewing.domain(), 2); return true;
                        }
                        if (AiSiteRenderer.HitMap.hitNav(cx, cy, siteHits.navMuralX, siteHits.navMuralW)) {
                            setSubPage(viewing.domain(), 3); return true;
                        }
                        if (AiSiteRenderer.HitMap.hit(cx, cy, siteHits.ctaX, siteHits.ctaY, siteHits.ctaW, siteHits.ctaH)
                                || AiSiteRenderer.HitMap.hit(cx, cy, siteHits.chatX, siteHits.chatY, siteHits.chatW, siteHits.chatH)) {
                            tab = 2;
                            return true;
                        }
                        if (AiSiteRenderer.HitMap.hit(cx, cy, siteHits.plantsX, siteHits.plantsY, siteHits.plantsW, siteHits.plantsH)) {
                            tab = 1;
                            return true;
                        }
                    } else if (isViewingHome()) {
                        if (in(mx, my, VIEW_X + VIEW_W - 76, VIEW_Y + 6, 66, 13)) {
                            navigateTo(SEARCH_URL);
                            return true;
                        }
                        String[] pDom = {"mercado.tek", "correio.tek", "wiki.tek", "noticias.tek", "forum.tek", "calc.tek"};
                        for (int i = 0; i < pDom.length; i++) {
                            if (in(mx, my, VIEW_X + 10 + i * 40, VIEW_Y + 21, 38, 13)) {
                                navigateTo("tek://" + pDom[i]);
                                return true;
                            }
                        }
                        List<OsState.SiteSummary> list = reachableSites(s);
                        for (int i = 0; i < Math.min(3, list.size() - dirScroll); i++) {
                            int relX = VIEW_X + 10, relY = VIEW_Y + 39 + i * 29;
                            if (in(mx, my, relX, relY, VIEW_W - 20, 26)) {
                                navigateTo("tek://" + list.get(i + dirScroll).domain());
                                return true;
                            }
                        }
                    } else if (isViewingSearch()) {
                        List<com.modtek.ai.TekPortalRegistry.PortalMeta> portals = com.modtek.ai.TekPortalRegistry.search(searchQuery, !searchQuery.isBlank());
                        List<OsState.SiteSummary> aiSites = filteredSites(s);
                        int total = portals.size() + aiSites.size();
                        for (int i = 0; i < Math.min(3, total - dirScroll); i++) {
                            int relX = VIEW_X + 10, relY = VIEW_Y + 37 + i * 30;
                            if (in(mx, my, relX, relY, VIEW_W - 20, 26)) {
                                int idx = i + dirScroll;
                                if (idx < portals.size()) navigateTo("tek://" + portals.get(idx).domain());
                                else navigateTo("tek://" + aiSites.get(idx - portals.size()).domain());
                                return true;
                            }
                        }
                    } else {
                        int bx = VIEW_X + VIEW_W / 2 - 52, by = VIEW_Y + 86, bw = 104, bh = 16;
                        if (in(mx, my, bx, by, bw, bh)) {
                            navigateTo(HOME_URL);
                            return true;
                        }
                    }
                }
                // Site gate button inside Plants / Assistant tabs
                if ((tab == 1 || tab == 2) && !enteredSite) {
                    int bx = CX + CW / 2 - 74, by = CY + 86, bw = 148, bh = 18;
                    if (in(mx, my, bx, by, bw, bh) && s.site() != null) {
                        navigateTo("tek://" + s.site().domain());
                        tab = 0;
                        return true;
                    }
                }
                if (tab == 1 && enteredSite) {
                    if (s.version() >= 4 && in(mx, my, CX + CW - 92, CY + 1, 84, 11)) {
                        send(2, 0, "");
                        return true;
                    }
                    if (s.version() >= 3) {
                        int rows = Math.min(12, s.plants().size() - scroll);
                        for (int i = 0; i < rows; i++) {
                            OsState.Plant p = s.plants().get(i + scroll);
                            if (p.controllable() && in(mx, my, CX + 6 + CW - 52, CY + 4 + 14 + i * 11 - 1, 36, 10)) {
                                send(1, p.pos(), "");
                                return true;
                            }
                        }
                    }
                }
            }
        }
        return super.mouseClicked(mxd, myd, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double delta) {
        if (tab == 0 && onPortal("mercado.tek")) {
            MarketPages.scroll -= (int) Math.signum(delta);
            return true;
        }
        if (tab == 0 && (isViewingHome() || isViewingSearch())) {
            dirScroll = Math.max(0, dirScroll - (int) Math.signum(delta));
            return true;
        }
        if (tab == 0 && siteMaxScroll > 0) {
            siteScroll = Math.max(0, Math.min(siteMaxScroll, siteScroll - (int) Math.signum(delta) * 14));
            return true;
        }
        if (tab == 1 && enteredSite) {
            scroll -= (int) Math.signum(delta);
            return true;
        }
        return super.mouseScrolled(mx, my, delta);
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (muralBox != null && muralBox.isVisible() && muralBox.isFocused()) {
            if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
                sendMural();
                return true;
            }
            if (key == GLFW.GLFW_KEY_ESCAPE) {
                muralBox.setFocused(false);
                return true;
            }
            muralBox.keyPressed(key, scan, mods);
            return true;
        }
        if (searchBox != null && searchBox.isVisible() && searchBox.isFocused()) {
            if (key == GLFW.GLFW_KEY_ESCAPE) {
                searchBox.setFocused(false);
                return true;
            }
            searchBox.keyPressed(key, scan, mods);
            return true;
        }
        if (noteBox != null && noteBox.isVisible() && noteBox.isFocused()) {
            if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
                lastSyncedNote = noteBox.getValue();
                send(3, 0, lastSyncedNote);
                noteBox.setFocused(false);
                return true;
            }
            if (key == GLFW.GLFW_KEY_ESCAPE) {
                noteBox.setFocused(false);
                return true;
            }
            noteBox.keyPressed(key, scan, mods);
            return true;
        }
        if (urlBox != null && urlBox.isVisible() && urlBox.isFocused()) {
            if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
                navigateTo(urlBox.getValue());
                return true;
            }
            if (key == GLFW.GLFW_KEY_ESCAPE) {
                urlBox.setFocused(false);
                return true;
            }
            urlBox.keyPressed(key, scan, mods);
            return true;
        }
        if (input != null && input.isVisible() && input.isFocused()) {
            if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
                String text = input.getValue().trim();
                if (!text.isEmpty()) send(0, 0, text);
                input.setValue("");
                return true;
            }
            if (key != GLFW.GLFW_KEY_ESCAPE) {
                input.keyPressed(key, scan, mods);
                return true;
            }
        }
        return super.keyPressed(key, scan, mods);
    }

    private static void send(int action, long arg, String text) {
        ModNetwork.CHANNEL.sendToServer(new ModNetwork.OsActionPacket(action, arg, text));
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float pt) {
        renderBackground(g);
        super.render(g, mouseX, mouseY, pt);
        if (watching && onPortal("mercado.tek")) MarketPages.tip(g, font, mouseX - leftPos - VIEW_X, mouseY - topPos - VIEW_Y, mouseX, mouseY);
    }

    private static String[] names(String key, int n) {
        String[] out = new String[n];
        for (int i = 0; i < n; i++) out[i] = Component.translatable(key + i).getString();
        return out;
    }

    /** "hostis|intrusos|sinal ruim" da camera, em palavras. */
    private static Component snapshot(String s) {
        String[] p = s.split("\\|");
        if (p.length != 3) return Component.literal(s);
        var c = p[0].equals("0") && p[1].equals("0") ? Component.translatable("text.modtek.cam.clear") : Component.translatable("text.modtek.cam.count", p[0], p[1]);
        return p[2].equals("1") ? c.append(" ").append(Component.translatable("text.modtek.cam.weak")) : c;
    }
}
