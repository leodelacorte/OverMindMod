package com.modtek.core.diary.client;

import com.modtek.ai.client.RecipeCardScreen;
import com.modtek.core.ModNetwork;
import com.modtek.core.client.GuiFx;
import com.modtek.core.diary.Diary;
import com.modtek.core.diary.Diary.Step;
import com.modtek.core.guide.client.GuideBookClient;
import com.mojang.math.Axis;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.ArrayList;
import java.util.List;

/**
 * Diario do Engenheiro, um caderno de oficina: o desenho a esquerda, poucas palavras e um bilhete a direita, e o caminho do
 * capitulo embaixo. Pagina feita ganha cor e um carimbo; apertar o carimbo entrega o premio. Clicar num item abre a receita.
 */
@OnlyIn(Dist.CLIENT)
public class DiaryScreen extends Screen {
    private static final int W = 312, H = 214, PAGE_W = 147, PAGE_H = 152, LEFT = 8, RIGHT = 157, TOP = 20, PATH = 176;
    private static final int COURO = 0xFF3A2A22, COURO_LUZ = 0xFF5A4234, LATAO = 0xFFC89B54, LATAO_SOMBRA = 0xFF8A6630, AMBAR = 0xFFFF9F1C;
    private static final int PAPEL = 0xFFF2E6CF, PAPEL_SOMBRA = 0xFFC4B696, TINTA = 0xFF2B2E33, TITULO = 0xFF8F5A10, VERDE = 0xFF3F7D3A, BILHETE = 0xFF1C6B78;

    /** Item desenhado que reage ao mouse. */
    record Hit(int x, int y, int size, ItemStack stack) {}

    static CompoundTag state = new CompoundTag();

    /** Chegou estado novo do servidor. */
    public static void receive(CompoundTag now, int finished, boolean open) {
        state = now;
        if (finished >= 0 && finished < Step.values().length) DiaryHud.finished(Step.values()[finished]);
        if (open) Minecraft.getInstance().setScreen(new DiaryScreen());
    }

    private final List<Hit> hits = new ArrayList<>();
    private Step page;
    private int chapter;
    private long stamped;

    public DiaryScreen() {
        super(Component.translatable("item.modtek.engineer_diary"));
        Step first = null;
        for (Step s : Step.values()) if (first == null && Diary.waiting(state, s)) first = s;   // premio esperando: abre nele
        if (first == null) first = Diary.current(state);
        turn(first == null ? Step.FORM : first);
    }

    private void turn(Step to) {
        page = to;
        chapter = to.chapter;
    }

    @Override
    public boolean isPauseScreen() { return false; }

    private static boolean in(double mx, double my, int x, int y, int w, int h) { return mx >= x && mx < x + w && my >= y && my < y + h; }

    private int left() { return (width - W) / 2; }

    private int top() { return (height - H) / 2; }

    private static float time() { return (Util.getMillis() % 1_000_000L) / 1000f; }

    /** Pagina que ja da para abrir: feita ou a de agora. */
    private static boolean known(Step s) { return Diary.done(state, s) || s == Diary.current(state); }

    private static boolean open(int chapter) {
        for (Step s : Step.values()) if (s.chapter == chapter && known(s)) return true;
        return false;
    }

    private static List<Step> steps(int chapter) {
        List<Step> out = new ArrayList<>();
        for (Step s : Step.values()) if (s.chapter == chapter) out.add(s);
        return out;
    }

    /** x do icone k no caminho de n etapas. */
    private static int pathX(int k, int n) { return 16 + (n < 2 ? 0 : k * Math.min(44, 200 / (n - 1))); }

    // ------------------------------------------------------------------ desenho
    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float pt) {
        renderBackground(g);
        hits.clear();
        int x = left(), y = top(), mx = mouseX - x, my = mouseY - y;
        g.fill(x, y, x + W, y + H, 0xFF1E1511);
        g.fill(x + 1, y + 1, x + W - 1, y + H - 1, COURO_LUZ);
        g.fill(x + 2, y + 2, x + W - 1, y + H - 1, COURO);
        for (int[] c : new int[][]{{0, 0}, {W - 9, 0}, {0, H - 9}, {W - 9, H - 9}}) {
            g.fill(x + c[0], y + c[1], x + c[0] + 9, y + c[1] + 9, LATAO_SOMBRA);
            g.fill(x + c[0] + 1, y + c[1] + 1, x + c[0] + 8, y + c[1] + 8, LATAO);
            g.fill(x + c[0] + 4, y + c[1] + 4, x + c[0] + 5, y + c[1] + 5, LATAO_SOMBRA);
        }
        tabs(g, x, y, mx, my);
        for (int px : new int[]{LEFT, RIGHT}) {
            g.fill(x + px, y + TOP, x + px + PAGE_W, y + TOP + PAGE_H, PAPEL_SOMBRA);
            g.fill(x + px, y + TOP, x + px + PAGE_W - 1, y + TOP + PAGE_H - 1, PAPEL);
        }
        for (int k = 0; k < 6; k++) {                                              // dobra do meio
            int c = (0x2C - k * 7) << 24;
            g.fill(x + LEFT + PAGE_W - 1 - k, y + TOP, x + LEFT + PAGE_W - k, y + TOP + PAGE_H, c);
            g.fill(x + RIGHT + k, y + TOP, x + RIGHT + k + 1, y + TOP + PAGE_H, c);
        }
        boolean done = Diary.done(state, page);
        drawing(g, x + LEFT, y + TOP, done, mx - LEFT, my - TOP);
        words(g, x + RIGHT, y + TOP, done);
        path(g, x, y, mx, my);
        super.render(g, mouseX, mouseY, pt);
        for (Hit h : hits) if (in(mouseX, mouseY, h.x, h.y, h.size, h.size)) {
            g.renderComponentTooltip(font, List.of(h.stack.getHoverName(), Component.translatable("diary.modtek.click_recipe").withStyle(ChatFormatting.GRAY)), mouseX, mouseY);
            return;
        }
        int n = overPath(mx, my);
        if (n >= 0) g.renderTooltip(font, known(steps(chapter).get(n)) ? Component.translatable(steps(chapter).get(n).key() + ".title") : Component.translatable("diary.modtek.unknown"), mouseX, mouseY);
    }

    private void tabs(GuiGraphics g, int x, int y, int mx, int my) {
        for (int c = 0; c < Diary.CHAPTERS; c++) {
            int tx = 12 + c * 73;
            boolean on = c == chapter, open = open(c);
            g.fill(x + tx, y + (on ? 4 : 6), x + tx + 70, y + TOP, on ? PAPEL : open && in(mx, my, tx, 4, 70, 16) ? LATAO : LATAO_SOMBRA);
            Component t = open ? Component.translatable("diary.modtek.chapter." + c) : Component.literal((c + 1) + ". ???");
            GuiFx.fit(g, font, t, x + tx + 3, y + 9, 66, on ? TINTA : open ? PAPEL : 0xFFB59A70);
        }
    }

    /** Pagina da esquerda: a cena, o que usar e o carimbo. */
    private void drawing(GuiGraphics g, int x, int y, boolean done, int mx, int my) {
        DiaryArt.draw(g, font, page, x + 6, y + 6, done, hits);
        g.drawString(font, Component.translatable("diary.modtek.needs"), x + 6, y + 110, TINTA, false);
        int at = x + 6;
        for (ItemStack s : page.needs()) {
            boolean has = minecraft != null && minecraft.player != null && minecraft.player.getInventory().contains(s);
            g.fill(at, y + 121, at + 19, y + 140, has ? VERDE : PAPEL_SOMBRA);
            g.fill(at + 1, y + 122, at + 18, y + 139, 0xFFE6DEC9);
            g.renderItem(s, at + 1, y + 122);
            if (has) tick(g, at + 12, y + 133);
            hits.add(new Hit(at + 1, y + 122, 16, s));
            at += 21;
        }
        if (done) stamp(g, x, y, mx, my);
    }

    private static final int STAMP_X = 82, STAMP_Y = 9, STAMP_W = 58, STAMP_H = 24;

    private void stamp(GuiGraphics g, int x, int y, int mx, int my) {
        boolean waiting = Diary.waiting(state, page), over = waiting && in(mx, my, STAMP_X, STAMP_Y, STAMP_W, STAMP_H);
        float hit = Mth.clamp((Util.getMillis() - stamped) / 180f, 0f, 1f), k = (2f - hit) * (waiting ? 1f + .05f * Mth.sin(time() * 5) : 1f);
        int c = waiting ? over ? 0xFFFF6A2A : 0xFFD03A1E : 0xFF3F7D3A;
        Component t = Component.translatable(waiting ? "diary.modtek.stamp.take" : "diary.modtek.stamp.done");
        g.pose().pushPose();
        g.pose().translate(x + STAMP_X + STAMP_W / 2f, y + STAMP_Y + STAMP_H / 2f, 250);
        g.pose().mulPose(Axis.ZP.rotationDegrees(-9));
        g.pose().scale(k, k, 1f);
        int w = STAMP_W / 2, h = 9;
        g.fill(-w, -h, w, h, c);
        g.fill(-w + 1, -h + 1, w - 1, h - 1, waiting ? 0xFFFFE9C2 : 0xE8E3F0DC);
        g.fill(-w + 2, -h + 2, w - 2, -h + 3, c);
        g.fill(-w + 2, h - 3, w - 2, h - 2, c);
        GuiFx.fit(g, font, t, -Math.min(w - 5, font.width(t) / 2), -4, STAMP_W - 10, c);
        g.pose().popPose();
    }

    /** Pagina da direita: poucas palavras, o bilhete dela e o premio. */
    private void words(GuiGraphics g, int x, int y, boolean done) {
        int head = wrap(g, Component.translatable(page.key() + ".title"), x + 9, y + 8, PAGE_W - 16, 2, TITULO) + 2;   // comprido: duas linhas, nunca letra miuda
        g.fill(x + 9, head, x + PAGE_W - 8, head + 1, PAPEL_SOMBRA);
        int yy = wrap(g, Component.translatable(page.key() + ".goal"), x + 9, head + 5, PAGE_W - 17, 7, TINTA) + 5;
        boolean last = Diary.current(state) == null && page == Step.FORM;
        Component note = Component.translatable(last ? "diary.modtek.finished" : page.key() + (page.chapter >= Diary.HER_BODY ? ".why" : ".note")).withStyle(ChatFormatting.ITALIC);
        yy = Math.max(yy, y + 78);
        g.pose().pushPose();                                                       // bilhete torto, com fita
        g.pose().translate(x + 9, yy, 0);
        g.pose().mulPose(Axis.ZP.rotationDegrees(-1.5f));
        int lines = Math.min(Math.max(1, (y + 129 - yy - 7) / 9), font.split(note, PAGE_W - 27).size()), h = lines * 9 + 7;
        g.fill(1, 1, PAGE_W - 16, h + 1, 0x33000000);
        g.fill(0, 0, PAGE_W - 17, h, 0xFFFFF6C9);
        g.fill(48, -3, 74, 3, 0x88D9C58A);
        wrap(g, note, 5, 5, PAGE_W - 27, lines, BILHETE);
        g.pose().popPose();
        if (last) return;
        boolean paid = done && !Diary.waiting(state, page);
        g.drawString(font, Component.translatable("diary.modtek.reward"), x + 9, y + 137, paid ? 0xFF9A917E : TINTA, false);
        int at = x + 14 + font.width(Component.translatable("diary.modtek.reward"));
        for (ItemStack s : page.rewards()) {
            g.renderItem(s, at, y + 132);
            g.renderItemDecorations(font, s, at, y + 132);
            if (paid) tick(g, at + 11, y + 143);
            hits.add(new Hit(at, y + 132, 16, s));
            at += 19;
        }
    }

    /** O caminho do capitulo: feito colorido, o de agora pulando, o resto so sombra. */
    private void path(GuiGraphics g, int x, int y, int mx, int my) {
        List<Step> all = steps(chapter);
        Step now = Diary.current(state);
        for (int k = 0; k + 1 < all.size(); k++) {
            int c = Diary.done(state, all.get(k)) ? LATAO : 0xFF6B5546;
            for (int px = pathX(k, all.size()) + 20; px < pathX(k + 1, all.size()) - 3; px += 4) g.fill(x + px, y + PATH + 15, x + px + 2, y + PATH + 17, c);
        }
        for (int k = 0; k < all.size(); k++) {
            Step s = all.get(k);
            int px = x + pathX(k, all.size()), py = y + PATH + 8;
            boolean done = Diary.done(state, s);
            if (s == page) {
                g.fill(px - 3, py - 3, px + 19, py + 19, AMBAR);
                g.fill(px - 2, py - 2, px + 18, py + 18, 0xFF6B4E22);
            } else {
                g.fill(px - 2, py - 2, px + 18, py + 18, done ? 0xFF4A6B45 : 0xFF2A1E18);
            }
            if (!known(s)) g.setColor(.12f, .09f, .07f, 1f);
            g.renderItem(new ItemStack(Diary.item(s.icon)), px, py - (s == now ? Math.round(Math.abs(Mth.sin(time() * 3)) * 2) : 0));
            g.setColor(1f, 1f, 1f, 1f);
            if (Diary.waiting(state, s)) {
                g.pose().pushPose();
                g.pose().translate(0, 0, 200);
                g.fill(px + 12, py - 4, px + 20, py + 5, 0xFFD03A1E);
                g.drawString(font, "!", px + 15, py - 3, 0xFFFFFFFF, false);
                g.pose().popPose();
            } else if (done) tick(g, px + 11, py + 11);
        }
        boolean over = in(mx, my, W - 76, PATH + 9, 64, 15);
        g.fill(x + W - 76, y + PATH + 9, x + W - 12, y + PATH + 24, over ? AMBAR : LATAO);
        g.fill(x + W - 75, y + PATH + 10, x + W - 13, y + PATH + 23, over ? 0xFF6B4E22 : COURO);
        Component t = Component.translatable("diary.modtek.manual.short");
        GuiFx.fit(g, font, t, x + W - 44 - Math.min(29, font.width(t) / 2), y + PATH + 13, 58, PAPEL);
    }

    private int overPath(double mx, double my) {
        int n = steps(chapter).size();
        for (int k = 0; k < n; k++) if (in(mx, my, pathX(k, n) - 2, PATH + 6, 20, 20)) return k;
        return -1;
    }

    static void tick(GuiGraphics g, int x, int y) {
        g.pose().pushPose();
        g.pose().translate(0, 0, 200);
        for (int pass = 0; pass < 2; pass++) {
            int b = pass == 0 ? 1 : 0, c = pass == 0 ? 0xFF1C3A1A : 0xFF7FE07A;
            for (int k = 0; k < 2; k++) g.fill(x + k - b, y + 2 + k - b, x + k + 1 + b, y + 4 + k + b, c);
            for (int k = 0; k < 4; k++) g.fill(x + 2 + k - b, y + 3 - k - b, x + 3 + k + b, y + 5 - k + b, c);
        }
        g.pose().popPose();
    }

    private int wrap(GuiGraphics g, Component text, int x, int y, int w, int maxLines, int color) {
        for (FormattedCharSequence l : font.split(text, w)) {
            if (maxLines-- <= 0) break;
            g.drawString(font, l, x, y, color, false);
            y += 9;
        }
        return y;
    }

    // ------------------------------------------------------------------ mouse
    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        double mx = mouseX - left(), my = mouseY - top();
        for (int c = 0; c < Diary.CHAPTERS; c++) if (in(mx, my, 12 + c * 73, 4, 70, 16) && open(c)) {
            Step to = steps(c).get(0);
            for (Step s : steps(c)) if (known(s)) to = s;
            turn(to);
            sound(SoundEvents.BOOK_PAGE_TURN);
            return true;
        }
        if (Diary.waiting(state, page) && in(mx, my, LEFT + STAMP_X, TOP + STAMP_Y, STAMP_W, STAMP_H)) {
            ModNetwork.CHANNEL.sendToServer(new ModNetwork.DiaryClaimPacket(page.ordinal()));
            stamped = Util.getMillis();
            sound(SoundEvents.VILLAGER_WORK_CARTOGRAPHER);
            return true;
        }
        int n = overPath(mx, my);
        if (n >= 0 && known(steps(chapter).get(n))) {
            turn(steps(chapter).get(n));
            sound(SoundEvents.BOOK_PAGE_TURN);
            return true;
        }
        if (in(mx, my, W - 76, PATH + 9, 64, 15)) {
            sound(SoundEvents.UI_BUTTON_CLICK.value());
            GuideBookClient.openAbout(page.icon);
            return true;
        }
        for (Hit h : hits) if (in(mouseX, mouseY, h.x, h.y, h.size, h.size)) {
            sound(SoundEvents.UI_BUTTON_CLICK.value());
            RecipeCardScreen.open(this, h.stack.getItem());
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    /** Roda do mouse: folheia as paginas ja abertas. */
    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double by) {
        int to = page.ordinal() - (int) Math.signum(by);
        if (to < 0 || to >= Step.values().length || !known(Step.values()[to])) return true;
        turn(Step.values()[to]);
        sound(SoundEvents.BOOK_PAGE_TURN);
        return true;
    }

    private static void sound(SoundEvent s) { Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(s, 1f)); }
}
