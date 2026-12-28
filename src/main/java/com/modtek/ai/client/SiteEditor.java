package com.modtek.ai.client;

import static com.modtek.datacenter.client.Era3Gui.*;

import com.modtek.ai.AiSiteDesign;
import com.modtek.ai.AiTerminalMenu;
import com.modtek.core.ModNetwork;
import com.modtek.core.client.GuiFx;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.List;
import java.util.function.Consumer;

/**
 * Aba "Site" do Terminal de IA. Modo simples: escolher um modelo, dar nome, frase e cor, publicar. Modo avancado: endereco,
 * botao, texto, logo, layout, fundo, cores e a ordem dos blocos. Tudo cabe em 316x214 (a menor tela do jogo tem 320x240).
 */
@OnlyIn(Dist.CLIENT)
final class SiteEditor {
    static final int W = 316, H = 214;
    private static final int TOP = 36, FOOT = 190, FOOT_H = 16;
    /** Modelos a esquerda e a amostra grande a direita. */
    private static final int THUMB_W = 60, THUMB_H = 30, THUMB_STEP = 32, BIG_X = 128, BIG_W = 180, BIG_H = 91;
    private static final int SIDE_X = 156, SIDE_W = 152, SIDE_H = 77, LIST_W = 142;
    private static final String[] BLOCK_KEYS = {"hero", "status", "wave", "stats", "cta", "chat", "plants", "text", "showcase"};
    private static final String[] TARGETS = {"primary", "accent", "bg"};

    private final AiTerminalMenu menu;
    private final Font font;
    AiSiteDesign draft;
    private boolean advanced, blocks, syncing, visible;
    private int target, page, scroll, maxScroll, saved, erase, left, top, waiting, failed;
    private AiSiteDesign sent;
    private final AiSiteRenderer.HitMap hits = new AiSiteRenderer.HitMap();
    /** nome, frase, endereco, botao, texto livre. */
    private final EditBox[] box = new EditBox[5];

    SiteEditor(AiTerminalMenu menu, Font font, AiSiteDesign draft) {
        this.menu = menu;
        this.font = font;
        this.draft = draft;
    }

    void init(int left, int top, Consumer<EditBox> add) {
        int[] max = {28, 46, 28, 22, 96};
        for (int i = 0; i < box.length; i++) {
            box[i] = new EditBox(font, 0, 0, 100, 14, Component.translatable("gui.modtek.web.field." + i));
            box[i].setMaxLength(max[i]);
            box[i].setResponder(v -> typed());
            add.accept(box[i]);
        }
        fill();
        place(left, top, visible);
    }

    /** Põe as caixas de texto no lugar da tela e do modo de agora. */
    void place(int left, int top, boolean visible) {
        this.left = left;
        this.top = top;
        this.visible = visible;
        if (box[0] == null) return;
        put(box[0], 44, 134, 96, !advanced);
        put(box[1], 188, 134, 120, !advanced);
        for (int i = 2; i < 5; i++) put(box[i], 8, 64 + (i - 2) * 27, LIST_W, advanced && !blocks);
    }

    private void put(EditBox b, int x, int y, int w, boolean show) {
        b.setPosition(left + x, top + y);
        b.setWidth(w);
        b.setVisible(visible && show);
        if (!b.isVisible()) b.setFocused(false);
    }

    private void fill() {
        syncing = true;
        String[] v = {draft.title(), AiSiteDesign.shown(draft.subtitle()), draft.domain(), AiSiteDesign.shown(draft.ctaText()), AiSiteDesign.shown(draft.bodyText())};
        for (int i = 0; i < box.length; i++) {
            box[i].setValue(v[i]);
            box[i].moveCursorToStart();
        }
        syncing = false;
    }

    /** Caixa vazia guarda o texto de antes; texto de fabrica nao tocado continua traduzido para quem visita. */
    private String read(int i, String old) {
        String v = box[i].getValue();
        return v.isBlank() || v.equals(AiSiteDesign.shown(old)) ? old : v;
    }

    private void typed() {
        if (syncing) return;
        draft = draft.withTexts(read(2, draft.domain()), read(0, draft.title()), read(1, draft.subtitle()), read(3, draft.ctaText()), read(4, draft.bodyText()));
    }

    void tick() {
        if (saved > 0) saved--;
        if (erase > 0) erase--;
        if (failed > 0) failed--;
        if (waiting == 0) return;
        waiting--;
        AiSiteDesign now = menu.site();                                              // so diz "Pronto!" quando o servidor devolve o site salvo
        if (menu.published() && now.withDomain("").equals(sent.withDomain(""))) {
            waiting = 0;
            saved = 40;
            if (draft.equals(sent) && !now.domain().equals(draft.domain())) {        // endereco ja usado por outro: mostra o que ficou valendo
                draft = draft.withDomain(now.domain());
                fill();
            }
        } else if (waiting == 0) failed = 60;
    }

    EditBox focused() {
        for (EditBox b : box) if (b != null && b.isFocused()) return b;
        return null;
    }

    // ------------------------------------------------------------------ desenho
    private void label(GuiGraphics g, String key, int x, int y, int w, int color, Object... args) { GuiFx.fit(g, font, Component.translatable(key, args), left + x, top + y, w, color); }

    private void button(GuiGraphics g, Component t, int x, int y, int w, int h, boolean on, int mx, int my, int color) {
        com.modtek.datacenter.client.Era3Gui.button(g, left + x, top + y, w, h, on, in(mx, my, x, y, w, h), color);
        int tw = Math.min(w - 2, font.width(t));
        GuiFx.fit(g, font, t, left + x + (w - tw) / 2, top + y + (h - 8) / 2, w - 2, TEXTO);
    }

    private void preview(GuiGraphics g, AiSiteDesign d, int x, int y, int w, int h, int mx, int my, boolean live, long time) {
        g.fill(left + x - 1, top + y - 1, left + x + w + 1, top + y + h + 1, 0xFF2B3A4B);
        AiSiteRenderer.LiveData data = AiSiteRenderer.LiveData.preview(Math.max(1, menu.effective().ordinal()), menu.runningRacks(), menu.racks(), menu.ram(), menu.vram(), menu.storage(), menu.cpu());
        int cx = (int) ((mx - x) * (AiSiteRenderer.CANVAS_W / (float) w)), cy = (int) ((my - y) * (AiSiteRenderer.CANVAS_H / (float) h));
        int max = AiSiteRenderer.render(g, font, d, data, left + x, top + y, w, h, live ? time : 0, live ? scroll : 0, live ? page : 0, List.of(), live ? hits : null, cx, cy);
        if (live) {
            maxScroll = max;
            scroll = Math.min(scroll, max);
        }
    }

    void render(GuiGraphics g, int mx, int my, long time) {
        if (advanced) advanced(g, mx, my, time);
        else simple(g, mx, my, time);
        button(g, Component.translatable(advanced ? "gui.modtek.web.simple" : "gui.modtek.web.advanced"), 8, FOOT, 70, FOOT_H, false, mx, my, CIANO);
        button(g, Component.translatable(erase > 0 ? "gui.modtek.web.reset.sure" : "gui.modtek.web.reset"), 82, FOOT, 70, FOOT_H, erase > 0, mx, my, VERMELHO);
        button(g, Component.translatable(failed > 0 ? "gui.modtek.web.failed" : waiting > 0 ? "gui.modtek.web.sending" : saved > 0 ? "gui.modtek.web.saved" : menu.published() ? "gui.modtek.web.save" : "gui.modtek.web.publish"), BIG_X + 32, FOOT, 148, FOOT_H, true, mx, my, failed > 0 ? VERMELHO : saved > 0 ? VERDE : CIANO);
    }

    private void simple(GuiGraphics g, int mx, int my, long time) {
        for (int t = 0; t < 3; t++) {
            int y = TOP + t * THUMB_STEP;
            boolean on = draft.blockMask() == draft.withTemplate(t).blockMask() && draft.layout() == draft.withTemplate(t).layout(), over = in(mx, my, 8, y, 114, THUMB_H);
            g.fill(left + 6, top + y - 2, left + 122, top + y + THUMB_H + 2, on ? CIANO : over ? 0xFF5E6A78 : 0xFF263152);
            g.fill(left + 7, top + y - 1, left + 121, top + y + THUMB_H + 1, 0xFF182038);
            preview(g, draft.withTemplate(t), 8, y, THUMB_W, THUMB_H, -1, -1, false, time);
            label(g, "gui.modtek.web.tpl." + t, 73, y + 11, 46, on ? CIANO_CLARO : TEXTO);
        }
        preview(g, draft, BIG_X, TOP, BIG_W, BIG_H, mx, my, true, time);
        label(g, "gui.modtek.web.field.0", 8, 137, 34, CIANO);
        label(g, "gui.modtek.web.field.1", 150, 137, 36, CIANO);
        label(g, "gui.modtek.web.color", 8, 160, 34, CIANO);
        for (int i = 0; i < AiSiteDesign.THEME_COLORS.length; i++) {
            int x = left + 44 + i * 33, y = top + 155;
            int[] c = AiSiteDesign.THEME_COLORS[i];
            boolean on = draft.primaryColor() == c[0] && draft.bgColor() == c[2];
            g.fill(x - 1, y - 1, x + 29, y + 17, on ? 0xFFFFFFFF : in(mx, my, 44 + i * 33, 155, 28, 16) ? CIANO : 0xFF2C3846);
            g.fill(x, y, x + 28, y + 16, c[2]);
            g.fill(x + 3, y + 3, x + 14, y + 13, c[0]);
            g.fill(x + 14, y + 3, x + 25, y + 13, c[1]);
        }
        if (menu.published()) label(g, menu.online() ? "gui.modtek.web.at" : "gui.modtek.web.asleep", 8, 177, 300, menu.online() ? VERDE : AMBAR, menu.site().domain());
        else label(g, "gui.modtek.web.hint", 8, 177, 300, FRACO);
    }

    private void advanced(GuiGraphics g, int mx, int my, long time) {
        button(g, Component.translatable("gui.modtek.web.sub.text"), 8, TOP, 69, 14, !blocks, mx, my, AMBAR);
        button(g, Component.translatable("gui.modtek.web.sub.blocks"), 81, TOP, 69, 14, blocks, mx, my, AMBAR);
        if (blocks) {
            byte[] order = draft.blockOrder();
            for (int i = 0; i < order.length; i++) {
                int y = 54 + i * 15;
                boolean on = draft.isBlockEnabled(order[i]);
                g.fill(left + 8, top + y, left + 8 + LIST_W, top + y + 13, on ? 0xFF173240 : 0xFF161C24);
                if (in(mx, my, 8, y, 108, 13)) g.fill(left + 8, top + y, left + 116, top + y + 13, 0x30FFFFFF);
                g.fill(left + 11, top + y + 3, left + 18, top + y + 10, CERAMICA_SOMBRA);
                g.fill(left + 12, top + y + 4, left + 17, top + y + 9, on ? VERDE : VISOR);
                label(g, "gui.modtek.web.blk." + BLOCK_KEYS[order[i]], 22, y + 3, 92, on ? TEXTO : FRACO);
                button(g, Component.literal("▲"), 118, y, 15, 13, false, mx, my, CIANO);
                button(g, Component.literal("▼"), 135, y, 15, 13, false, mx, my, CIANO);
            }
        } else {
            for (int i = 2; i < 5; i++) label(g, "gui.modtek.web.field." + i, 8, 54 + (i - 2) * 27, LIST_W, CIANO);
            button(g, Component.translatable("text.modtek.web.showcase", Component.translatable("gui.modtek.web.showcase." + draft.showcasePreset())), 8, 137, LIST_W, 15, false, mx, my, AMBAR);
            label(g, "gui.modtek.web.logo", 8, 163, 34, CIANO);
            for (int i = 0; i < 5; i++) {
                int x = left + 44 + i * 21, y = top + 158;
                g.fill(x - 1, y - 1, x + 18, y + 18, draft.logo() == i ? CIANO_CLARO : 0xFF3A4452);
                g.fill(x, y, x + 17, y + 17, draft.bgColor());
                AiSiteRenderer.drawLogo(g, x + 2, y + 2, 13, i, draft.primaryColor(), draft.accentColor());
            }
        }
        preview(g, draft, SIDE_X, TOP, SIDE_W, SIDE_H, mx, my, true, time);
        for (int p = 0; p < 4; p++) button(g, Component.translatable("text.modtek.site_page." + p), SIDE_X + p * 38, 116, 37, 13, page == p, mx, my, CIANO);
        button(g, Component.translatable("gui.modtek.web.layout." + draft.layout()), SIDE_X, 132, 75, 13, false, mx, my, CIANO);
        button(g, Component.translatable("gui.modtek.web.bg." + draft.bgStyle()), SIDE_X + 77, 132, 75, 13, false, mx, my, CIANO);
        for (int i = 0; i < 3; i++) button(g, Component.translatable("gui.modtek.web.col." + TARGETS[i]), SIDE_X + i * 51, 148, 50, 13, target == i, mx, my, AMBAR);
        int now = target == 0 ? draft.primaryColor() : target == 1 ? draft.accentColor() : draft.bgColor();
        for (int i = 0; i < AiSiteDesign.COLOR_SWATCHES.length; i++) {
            int x = left + SIDE_X + i % 8 * 19, y = top + 164 + i / 8 * 12, c = AiSiteDesign.COLOR_SWATCHES[i];
            g.fill(x, y, x + 18, y + 11, c == now ? 0xFFFFFFFF : 0xFF2B3646);
            g.fill(x + 1, y + 1, x + 17, y + 10, c);
        }
    }

    // ------------------------------------------------------------------ mouse
    private boolean changed(AiSiteDesign d, boolean texts) {
        draft = d;
        if (texts) fill();
        return done();
    }

    private boolean done() {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1f));
        return true;
    }

    private void save() {
        draft = AiSiteDesign.sanitize(draft, menu.networkName());
        fill();
        sent = draft;
        waiting = 60;
        saved = failed = 0;
        ModNetwork.CHANNEL.sendToServer(new ModNetwork.SaveSitePacket(menu.pos(), draft));
    }

    boolean click(int x, int y) {
        if (in(x, y, 8, FOOT, 70, FOOT_H)) {
            advanced = !advanced;
            page = scroll = 0;
            place(left, top, visible);
            return done();
        }
        if (in(x, y, 82, FOOT, 70, FOOT_H)) {                                        // apagar tudo pede dois cliques
            if (erase > 0) {
                erase = 0;
                return changed(AiSiteDesign.defaultFor(menu.networkName()), true);
            }
            erase = 60;
            return done();
        }
        if (in(x, y, BIG_X + 32, FOOT, 148, FOOT_H)) {
            if (waiting == 0 && saved < 25) save();                                 // cliques seguidos contam como um
            return done();
        }
        int px = advanced ? SIDE_X : BIG_X, pw = advanced ? SIDE_W : BIG_W, ph = advanced ? SIDE_H : BIG_H;
        if (in(x, y, px, TOP, pw, ph)) {
            double cx = (x - px) * (AiSiteRenderer.CANVAS_W / (double) pw), cy = (y - TOP) * (AiSiteRenderer.CANVAS_H / (double) ph);
            int[][] nav = {{hits.navHomeX, hits.navHomeW}, {hits.navSobreX, hits.navSobreW}, {hits.navStatusX, hits.navStatusW}, {hits.navMuralX, hits.navMuralW}};
            for (int i = 0; i < 4; i++) if (AiSiteRenderer.HitMap.hitNav(cx, cy, nav[i][0], nav[i][1])) return page(i);
            return true;
        }
        return advanced ? clickAdvanced(x, y) : clickSimple(x, y);
    }

    private boolean page(int p) {
        page = p;
        scroll = 0;
        return done();
    }

    private boolean clickSimple(int x, int y) {
        for (int t = 0; t < 3; t++) if (in(x, y, 8, TOP + t * THUMB_STEP, 114, THUMB_H)) {
            page = scroll = 0;
            return changed(draft.withTemplate(t), true);
        }
        for (int i = 0; i < AiSiteDesign.THEME_COLORS.length; i++) if (in(x, y, 44 + i * 33, 155, 28, 16)) return changed(draft.withTheme(i), false);
        return false;
    }

    private boolean clickAdvanced(int x, int y) {
        if (in(x, y, 8, TOP, 69, 14) || in(x, y, 81, TOP, 69, 14)) {
            blocks = x >= 81;
            place(left, top, visible);
            return done();
        }
        for (int p = 0; p < 4; p++) if (in(x, y, SIDE_X + p * 38, 116, 37, 13)) return page(p);
        if (in(x, y, SIDE_X, 132, 75, 13)) return changed(draft.withLook((draft.layout() + 1) % 3, draft.bgStyle(), draft.logo(), draft.showcasePreset()), false);
        if (in(x, y, SIDE_X + 77, 132, 75, 13)) return changed(draft.withLook(draft.layout(), (draft.bgStyle() + 1) % 3, draft.logo(), draft.showcasePreset()), false);
        for (int i = 0; i < 3; i++) if (in(x, y, SIDE_X + i * 51, 148, 50, 13)) {
            target = i;
            return done();
        }
        for (int i = 0; i < AiSiteDesign.COLOR_SWATCHES.length; i++) if (in(x, y, SIDE_X + i % 8 * 19, 164 + i / 8 * 12, 18, 11)) {
            int c = AiSiteDesign.COLOR_SWATCHES[i];
            return changed(draft.withColors(target == 0 ? c : draft.primaryColor(), target == 1 ? c : draft.accentColor(), target == 2 ? c : draft.bgColor()), false);
        }
        if (!blocks) {
            if (in(x, y, 8, 137, LIST_W, 15)) return changed(draft.withLook(draft.layout(), draft.bgStyle(), draft.logo(), (draft.showcasePreset() + 1) % AiSiteDesign.SHOWCASE_COUNT), false);
            for (int i = 0; i < 5; i++) if (in(x, y, 43 + i * 21, 157, 19, 19)) return changed(draft.withLook(draft.layout(), draft.bgStyle(), i, draft.showcasePreset()), false);
            return false;
        }
        byte[] order = draft.blockOrder();
        for (int i = 0; i < order.length; i++) {
            int yy = 54 + i * 15;
            if (in(x, y, 118, yy, 15, 13)) return changed(draft.moveBlock(order[i], -1), false);
            if (in(x, y, 135, yy, 15, 13)) return changed(draft.moveBlock(order[i], 1), false);
            if (in(x, y, 8, yy, 108, 13)) return changed(draft.toggleBlock(order[i]), false);
        }
        return false;
    }

    boolean scroll(int x, int y, double by) {
        if (maxScroll <= 0 || !in(x, y, advanced ? SIDE_X : BIG_X, TOP, advanced ? SIDE_W : BIG_W, advanced ? SIDE_H : BIG_H)) return false;
        scroll = Math.max(0, Math.min(maxScroll, scroll - (int) Math.signum(by) * 14));
        return true;
    }
}
