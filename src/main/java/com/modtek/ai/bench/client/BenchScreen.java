package com.modtek.ai.bench.client;

import com.modtek.ai.bench.BenchProject;
import com.modtek.ai.bench.BenchQuality;
import com.modtek.ai.bench.BenchStep;
import com.modtek.ai.bench.NeuralBenchBlockEntity;
import com.modtek.core.ModClientConfig;
import com.modtek.core.ModFluids;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

/** Tela da Bancada Neural: escolher o que fazer, o que falta, e a dica curta da etapa. O trabalho em si acontece no mundo. */
@OnlyIn(Dist.CLIENT)
public class BenchScreen extends Screen {
    private static final int CELL = 36, BG = 0xE6101218;
    private final NeuralBenchBlockEntity be;
    private boolean grabbed;
    private double lastX = Double.NaN, lastY;
    private long scrapUntil, speedUntil, askedAt;
    private BenchProject before;
    private int madeQuality;
    private BenchProject made;

    private BenchScreen(NeuralBenchBlockEntity be) {
        super(Component.translatable("block.modtek.neural_bench"));
        this.be = be;
    }

    public static void open(NeuralBenchBlockEntity be) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        if (be.user() != null && !be.user().equals(mc.player.getUUID())) {
            mc.player.displayClientMessage(Component.translatable("message.modtek.bench.busy"), true);
            return;
        }
        BenchView.speed = ModClientConfig.benchHand();
        mc.setScreen(new BenchScreen(be));                                          // primeiro: fechar a tela antiga larga a camera
        BenchView.start(be);
        BenchView.send(NeuralBenchBlockEntity.OPEN, 0);
    }

    private boolean working() { return be.project() != null && be.begun(); }

    @Override
    public boolean isPauseScreen() { return false; }

    @Override
    public void tick() {
        if (before != null && be.project() == null && be.lastQuality() > 0 && scrapUntil >= 0) {
            made = before;
            madeQuality = be.lastQuality();
            BenchView.hero(made);
        }
        before = be.project();
        if (be.project() == null && scrapUntil < 0) scrapUntil = 0;
        grab(working());
        // com o material na mochila a etapa seguinte comeca sozinha
        if (be.project() != null && !be.begun() && be.step() != null && be.ready(minecraft.player, be.project(), be.step()) && System.currentTimeMillis() - askedAt > 600) {
            askedAt = System.currentTimeMillis();
            BenchView.send(NeuralBenchBlockEntity.BEGIN, 0);
        }
    }

    /** Trabalhando, o cursor some e o mouse vira so movimento: a mao nunca bate na borda da janela. */
    private void grab(boolean on) {
        if (on == grabbed) return;
        grabbed = on;
        lastX = Double.NaN;
        GLFW.glfwSetInputMode(minecraft.getWindow().getWindow(), GLFW.GLFW_CURSOR, on ? GLFW.GLFW_CURSOR_DISABLED : GLFW.GLFW_CURSOR_NORMAL);
    }

    @Override
    public void removed() {
        grab(false);
        BenchView.send(NeuralBenchBlockEntity.CLOSE, 0);
        BenchView.stop();
    }

    // ------------------------------------------------------------------ entrada
    @Override
    public void mouseMoved(double x, double y) {
        if (!grabbed) return;
        double s = minecraft.getWindow().getGuiScale();
        if (!Double.isNaN(lastX)) BenchView.move((x - lastX) * s, (y - lastY) * s);
        lastX = x;
        lastY = y;
    }

    @Override
    public boolean mouseClicked(double x, double y, int b) {
        if (grabbed) {
            if (b == 0) BenchView.press(true);
            else if (b == 1) BenchView.slow = true;
            return true;
        }
        if (made != null) {
            made = null;
            BenchView.hero(null);
            return true;
        }
        if (be.project() == null) for (BenchProject p : BenchProject.values()) if (over(p, x, y) && be.ready(minecraft.player, p, BenchStep.CUT)) {
            BenchView.sound("grab", .7f, 1);
            BenchView.send(NeuralBenchBlockEntity.START, p.ordinal());
            return true;
        }
        return true;
    }

    @Override
    public boolean mouseReleased(double x, double y, int b) {
        if (b == 0) BenchView.press(false);
        else if (b == 1) BenchView.slow = false;
        return true;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double d) {
        if (!grabbed) return false;
        BenchView.speed = Mth.clamp(Math.round((BenchView.speed + (d > 0 ? .1f : -.1f)) * 10) / 10f, .3f, 3f);
        ModClientConfig.benchHand(BenchView.speed);
        speedUntil = System.currentTimeMillis() + 1500;
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int mod) {
        if (key == GLFW.GLFW_KEY_LEFT_SHIFT) BenchView.slow = true;
        if (key == GLFW.GLFW_KEY_DELETE && be.project() != null) {
            if (System.currentTimeMillis() < scrapUntil) {
                scrapUntil = -1;                                                    // desmontou: nao e peca pronta
                BenchView.send(NeuralBenchBlockEntity.SCRAP, 0);
            } else scrapUntil = System.currentTimeMillis() + 2500;
            return true;
        }
        if (minecraft.options.keyInventory.matches(key, scan)) {
            onClose();
            return true;
        }
        return super.keyPressed(key, scan, mod);
    }

    @Override
    public boolean keyReleased(int key, int scan, int mod) {
        if (key == GLFW.GLFW_KEY_LEFT_SHIFT) BenchView.slow = false;
        return super.keyReleased(key, scan, mod);
    }

    // ------------------------------------------------------------------ desenho
    /** Uma fileira embaixo, como a barra de itens: a bancada e o mundo ficam a vista. */
    private int left(BenchProject p) { return width / 2 - (BenchProject.values().length * (CELL + 4) - 4) / 2 + p.ordinal() * (CELL + 4); }

    private int top(BenchProject p) { return height - CELL - 14; }

    private boolean over(BenchProject p, double x, double y) { return x >= left(p) && x < left(p) + CELL && y >= top(p) && y < top(p) + CELL; }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        g.flush();
        boolean cine = film = BenchView.cinema(partial);
        BenchGame game = BenchView.game();
        double dark = BenchView.dark;
        if (dark > .02 && !cine) {
            int a = (int) (dark * 150) << 24;                                       // as bordas escurecem; o centro, onde a mao trabalha, continua claro
            g.fillGradient(0, 0, width, height / 3, a, 0);
            g.fillGradient(0, height * 2 / 3, width, height, 0, a);
        }
        if (made != null) result(g);
        else if (be.project() == null) pick(g, mx, my);
        else if (game != null && working() && !(game instanceof BenchGames.Idle)) work(g, game);
        else missing(g);
        if (System.currentTimeMillis() < scrapUntil) center(g, Component.translatable("gui.modtek.bench.scrap"), height / 2 - 40, 0xFF6A5A);
        if (System.currentTimeMillis() < speedUntil) center(g, Component.translatable("gui.modtek.bench.speed", String.format(java.util.Locale.ROOT, "%.1f", BenchView.speed)), height / 2 + 30, 0xFFFFFF);
    }

    private boolean film;

    private void center(GuiGraphics g, Component c, int y, int rgb) {
        int w = font.width(c);
        if (film) {                                                                  // na cena de cinema a legenda fica solta, so com sombra
            g.drawString(font, c, width / 2 - w / 2, y, rgb, true);
            return;
        }
        g.fill(width / 2 - w / 2 - 5, y - 4, width / 2 + w / 2 + 5, y + 12, 0xB0101218);
        g.drawString(font, c, width / 2 - w / 2, y, rgb, false);
    }

    private void pattern(GuiGraphics g, BenchProject p, int cx, int cy, float r, float alpha) {
        int rgb = p.color | (int) (alpha * 255) << 24;
        for (var l : p.lines) for (int i = 1; i < l.size(); i++) {
            float x0 = cx + l.get(i - 1)[0] * r, y0 = cy - l.get(i - 1)[1] * r, dx = cx + l.get(i)[0] * r - x0, dy = cy - l.get(i)[1] * r - y0, len = Mth.sqrt(dx * dx + dy * dy);
            g.pose().pushPose();
            g.pose().translate(x0, y0, 0);
            g.pose().mulPose(com.mojang.math.Axis.ZP.rotation((float) Math.atan2(dy, dx)));
            g.pose().scale(len / 100f, .5f, 1);
            g.fill(-2, -1, 102, 2, rgb);
            g.pose().popPose();
        }
    }

    private void pick(GuiGraphics g, int mx, int my) {
        BenchProject hot = null;
        g.fillGradient(0, height - 96, width, height, 0, 0x90000000);
        for (BenchProject p : BenchProject.values()) {
            int x = left(p), y = top(p);
            boolean ok = be.ready(minecraft.player, p, BenchStep.CUT), on = over(p, mx, my);
            if (on) hot = p;
            g.fill(x, y, x + CELL, y + CELL, on ? 0xB0202632 : 0x70101218);
            g.renderOutline(x, y, CELL, CELL, on ? p.color | 0xFF000000 : 0x50FFFFFF);
            pattern(g, p, x + CELL / 2, y + CELL / 2, on ? 13 : 11, ok ? 1 : .35f);
        }
        int y = top(BenchProject.CORE);
        if (be.stored() < BenchStep.CUT.fe) line(g, Component.translatable("gui.modtek.bench.no_power"), y - 14, 0xFF6A5A);
        else if (hot == null) line(g, Component.translatable("gui.modtek.bench.pick"), y - 14, 0xFFFFFF);
        if (hot == null) return;
        // so o escolhido mostra o nome e o que ele pede
        List<ItemStack> all = needs(hot);
        int step = 20, ix = width / 2 - (step * all.size() - 4) / 2, iy = y - 24;
        if (be.stored() < BenchStep.CUT.fe) iy -= 14;
        for (int i = 0; i < all.size(); i++) {
            ItemStack s = all.get(i);
            g.renderItem(s, ix + i * step, iy);
            boolean has = minecraft.player.getAbilities().instabuild || minecraft.player.getInventory().countItem(s.getItem()) >= s.getCount();
            g.renderItemDecorations(font, s, ix + i * step, iy);
            g.fill(ix + i * step + 2, iy + 17, ix + i * step + 14, iy + 18, has ? 0xFF60CE34 : 0xFFE83A34);
        }
        line(g, Component.translatable(hot.key()), iy - 13, hot.color);
    }

    private void line(GuiGraphics g, Component c, int y, int rgb) { g.drawString(font, c, width / 2 - font.width(c) / 2, y, rgb, true); }

    private List<ItemStack> needs(BenchProject p) {
        List<ItemStack> out = new ArrayList<>();
        for (BenchStep s : p.steps()) {
            out.addAll(p.needs(s));
            if (s == BenchStep.ACID && be.acid() == 0) out.add(new ItemStack(ModFluids.INDUSTRIAL_ACID_BUCKET.get()));
        }
        return out;
    }

    private void head(GuiGraphics g, BenchStep s) {
        int n = be.project().steps().length;
        Component t = Component.literal((be.index() + 1) + "/" + n + "  ").append(Component.translatable(s.key()));
        center(g, t, film ? Math.max(3, (int) (height * .0275) - 5) : 10, be.project().color);
        int bar = film ? (int) (height * .055) + 3 : 25;
        for (int i = 0; i < n; i++) g.fill(width / 2 - n * 7 + i * 14 + 1, bar, width / 2 - n * 7 + i * 14 + 13, bar + (film ? 1 : 2), i < be.index() ? 0xFF60CE34 : i == be.index() ? 0xFFFFFFFF : 0xFF3A404C);
    }

    private void work(GuiGraphics g, BenchGame game) {
        head(g, game.step);
        if (game instanceof BenchGames.Wake w && w.letters() >= 0) {
            String line = Component.translatable("gui.modtek.bench.wake_line").getString();
            String now = line.substring(0, Math.min(line.length(), w.letters()));
            g.pose().pushPose();
            g.pose().translate(width / 2f - font.width(line), height * .16f, 0);
            g.pose().scale(2, 2, 1);
            g.fill(-6, -4, font.width(line) + 6, 12, 0xC80B0E14);                    // faixa escura: a frase passa por cima da capsula clara
            g.drawString(font, now, 0, 0, 0xFF8A50, false);
            g.pose().popPose();
        }
        if (game.done()) {
            Component c = Component.translatable("gui.modtek.bench.step_done", BenchQuality.name(BenchQuality.grade(game.score())));
            center(g, c, height - 44, 0xFFFFFF);
            return;
        }
        double m = game.meter();
        if (m >= 0) {
            int w = 160, x = width / 2 - w / 2, y = height - 62;
            g.fill(x - 2, y - 2, x + w + 2, y + 8, 0xC0101218);
            g.fill(x + (int) (w * game.good()[0]), y, x + (int) (w * game.good()[1]), y + 6, 0xFF2E7A2A);
            int at = x + (int) (w * Mth.clamp(m, 0, 1));
            boolean in = m >= game.good()[0] && m <= game.good()[1];
            g.fill(x, y + 2, at, y + 4, in ? 0xFF9CFF80 : 0xFFD0D6E0);
            g.fill(at - 1, y - 2, at + 1, y + 8, 0xFFFFFFFF);
        }
        center(g, Component.translatable("gui.modtek.bench.tip." + game.tip()), height - 44, 0xFFFFFF);
        int w = 120, x = width / 2 - w / 2;
        g.fill(x, height - 28, x + w, height - 25, 0xFF2A2E38);
        g.fill(x, height - 28, x + (int) (w * Mth.clamp(game.progress(), 0, 1)), height - 25, be.project().color | 0xFF000000);
        Component k = Component.translatable("gui.modtek.bench.keys");
        g.drawString(font, k, width / 2 - font.width(k) / 2, height - (film ? Math.max(10, (int) (height * .0275) + 4) : 14), 0x8A92A0, true);
    }

    private void missing(GuiGraphics g) {
        BenchStep s = be.step();
        if (s == null) return;
        head(g, s);
        Player p = minecraft.player;
        List<ItemStack> l = new ArrayList<>(be.project().needs(s));
        if (s == BenchStep.ACID && be.acid() == 0) l.add(new ItemStack(ModFluids.INDUSTRIAL_ACID_BUCKET.get()));
        if (be.ready(p, be.project(), s)) return;
        int y = height / 2 - 20;
        center(g, Component.translatable("gui.modtek.bench.missing"), y, 0xFFB060);
        for (ItemStack n : l) {
            int have = p.getInventory().countItem(n.getItem());
            y += 20;
            Component c = Component.literal(Math.min(have, n.getCount()) + "/" + n.getCount() + "  ").append(n.getHoverName());
            center(g, c, y, have >= n.getCount() ? 0x7CE060 : 0xFF6A5A);
            g.renderItem(n, width / 2 - font.width(c) / 2 - 24, y - 4);
        }
        if (be.stored() < s.fe) center(g, Component.translatable("gui.modtek.bench.no_power"), y + 20, 0xFF6A5A);
        Component k = Component.translatable("gui.modtek.bench.keep");
        g.drawString(font, k, width / 2 - font.width(k) / 2, height - (film ? Math.max(10, (int) (height * .0275) + 4) : 14), 0x8A92A0, true);
    }

    private void result(GuiGraphics g) {
        Component n = Component.translatable(made.key()), q = BenchQuality.name(madeQuality), u = Component.translatable(made.chip == null ? "gui.modtek.bench.use_core" : "gui.modtek.bench.use_chip");
        int w = Math.max(190, font.width(u) + 24), h = 130, x = width / 2 - w / 2, y = height / 2 - h / 2;
        if (film) {                                                                  // a peca gira na luz; o nome fica embaixo, como titulo de filme
            int base = (int) (height * .945) - 46;
            g.fillGradient(0, base - 40, width, (int) (height * .945), 0, 0xB0000000);
            g.pose().pushPose();
            g.pose().translate(width / 2f - font.width(n), base - 6, 0);
            g.pose().scale(2, 2, 1);
            g.drawString(font, n, 0, 0, 0xFFFFFF, true);
            g.pose().popPose();
            center(g, q, base + 15, 0xFFFFFF);
            center(g, u, base + 29, 0xB8C0CC);
            return;
        }
        g.fill(x, y, x + w, y + h, BG);
        g.renderOutline(x, y, w, h, made.color | 0xFF000000);
        pattern(g, made, width / 2, y + 44, 32, 1);
        g.drawString(font, n, width / 2 - font.width(n) / 2, y + 84, 0xFFFFFF, false);
        g.drawString(font, q, width / 2 - font.width(q) / 2, y + 96, 0xFFFFFF, false);
        g.drawString(font, u, width / 2 - font.width(u) / 2, y + 112, 0x9AA4B4, false);
    }
}
