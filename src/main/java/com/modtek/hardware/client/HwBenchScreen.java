package com.modtek.hardware.client;

import java.util.ArrayList;
import java.util.List;

import com.modtek.ai.bench.BenchQuality;
import com.modtek.core.ModNetwork;
import com.modtek.hardware.HwBenchBlockEntity;
import com.modtek.hardware.HwProject;
import com.modtek.hardware.HwStep;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import org.lwjgl.glfw.GLFW;

/** So a legenda por cima da cena: escolher o componente, a dica da etapa e a nota. Fechar no meio guarda a peca. */
public class HwBenchScreen extends Screen {
    private static final int PER_ROW = 11, CELL = 24;
    private final BlockPos pos;
    private boolean hidden;

    private HwBenchScreen(BlockPos pos) {
        super(Component.translatable("block.modtek.hw_bench"));
        this.pos = pos;
    }

    public static void open(BlockPos pos) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || !(mc.level.getBlockEntity(pos) instanceof HwBenchBlockEntity be)) return;
        mc.setScreen(new HwBenchScreen(pos));                                       // primeiro: fechar a tela antiga larga a camera
        HwView.start(be);
    }

    private void send(int op, int arg) { ModNetwork.CHANNEL.sendToServer(new ModNetwork.HwPacket(pos, op, arg)); }

    private int cx(int i) { return width / 2 - PER_ROW * CELL / 2 + i % PER_ROW * CELL; }
    private int cy(int i) { return height - 2 * CELL - 8 + i / PER_ROW * CELL; }

    private static boolean over(double mx, double my, int x, int y, int s) { return mx >= x && my >= y && mx < x + s && my < y + s; }

    /** Jogando, a seta some: quem aparece e a ferramenta em cima da mesa. */
    private void cursor(boolean hide) {
        if (hide == hidden) return;
        hidden = hide;
        GLFW.glfwSetInputMode(minecraft.getWindow().getWindow(), GLFW.GLFW_CURSOR, hide ? GLFW.GLFW_CURSOR_HIDDEN : GLFW.GLFW_CURSOR_NORMAL);
    }

    @Override
    public void removed() {
        cursor(false);
        HwView.stop();
    }

    @Override
    public void tick() {
        if (HwView.bench() == null || minecraft.player.distanceToSqr(pos.getX() + .5, pos.getY() + .5, pos.getZ() + .5) > 64) onClose();
    }

    private void caption(GuiGraphics g, Component c, int y, int rgb) {
        int w = font.width(c);
        g.fill(width / 2 - w / 2 - 5, y - 4, width / 2 + w / 2 + 5, y + 12, 0xB0101218);
        g.drawString(font, c, width / 2 - w / 2, y, rgb, false);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        HwBenchBlockEntity be = HwView.bench();
        if (be == null) return;
        HwProject p = be.project();
        HwGame game = HwView.game;
        cursor(p != null);
        if (p != null) {
            HwStep step = be.step();
            if (step == null || game == null) return;
            caption(g, Component.literal((be.index() + 1) + "/" + p.steps.length + "  ").append(Component.translatable(step.key())), 10, 0xFFFFFF);
            caption(g, game.score < 0 ? Component.translatable(step.key() + ".tip") : Component.translatable("gui.modtek.hw.score", game.score, BenchQuality.name(BenchQuality.grade(game.score))),
                    height - 34, game.score < 0 ? 0xA0E8FF : 0xFFE080);
            g.drawCenteredString(font, Component.translatable("gui.modtek.hw.scrap"), width / 2, height - 14, 0x9098A8);
        } else if (HwView.hero != null) {
            caption(g, HwView.hero.result().getHoverName(), height - 48, 0xFFC040);
            if (HwView.lastGrade > 0) caption(g, BenchQuality.name(HwView.lastGrade), height - 30, 0xFFFFFF);
        } else pick(g, be, mx, my);
    }

    private void pick(GuiGraphics g, HwBenchBlockEntity be, int mx, int my) {
        caption(g, title, 10, 0xFFFFFF);
        HwProject hot = null;
        g.fill(cx(0) - 4, cy(0) - 4, cx(0) + PER_ROW * CELL + 2, height - 6, 0xC0101218);
        for (HwProject p : HwProject.values()) {
            int x = cx(p.ordinal()), y = cy(p.ordinal());
            boolean ok = be.ready(minecraft.player, p), on = over(mx, my, x, y, CELL - 2);
            g.fill(x, y, x + CELL - 2, y + CELL - 2, on ? 0xFF2C3446 : 0xFF20242E);
            g.fill(x, y + CELL - 4, x + CELL - 2, y + CELL - 2, ok ? 0xFF60CE34 : 0xFF3A404C);
            g.renderItem(p.result(), x + 3, y + 2);
            if (on) hot = p;
        }
        int y = cy(0) - 44;
        if (be.stored() < HwBenchBlockEntity.FE) caption(g, Component.translatable("gui.modtek.hw.no_power"), y - 4, 0xFF6A5A);
        else if (hot == null) caption(g, Component.translatable("gui.modtek.hw.pick"), y + 26, 0x9AA4B4);
        if (hot == null) return;
        caption(g, hot.result().getHoverName(), y + 8, 0xFFC040);
        List<Ingredient> kinds = new ArrayList<>();                                    // materiais iguais juntos
        List<Integer> count = new ArrayList<>();
        for (Ingredient in : hot.needs(minecraft.level)) {
            int at = -1;
            for (int i = 0; i < kinds.size() && at < 0; i++) if (kinds.get(i).toJson().equals(in.toJson())) at = i;
            if (at < 0) {
                kinds.add(in);
                count.add(1);
            } else count.set(at, count.get(at) + 1);
        }
        int ix = width / 2 - kinds.size() * 11;
        g.fill(ix - 4, y + 20, ix + kinds.size() * 22, y + 39, 0xB0101218);
        for (int i = 0; i < kinds.size(); i++) {
            ItemStack[] all = kinds.get(i).getItems();
            if (all.length == 0) continue;
            ItemStack s = all[0].copyWithCount(count.get(i));
            int have = 0;
            for (ItemStack in : minecraft.player.getInventory().items) if (kinds.get(i).test(in)) have += in.getCount();
            g.renderItem(s, ix + i * 22, y + 21);
            g.renderItemDecorations(font, s, ix + i * 22, y + 21);
            g.fill(ix + i * 22 + 2, y + 37, ix + i * 22 + 14, y + 39, have >= count.get(i) || minecraft.player.getAbilities().instabuild ? 0xFF60CE34 : 0xFFE83A34);
        }
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        HwBenchBlockEntity be = HwView.bench();
        if (be == null || button != 0) return true;
        if (be.project() != null) HwView.press(true);
        else if (HwView.hero != null) HwView.skipHero();
        else for (HwProject p : HwProject.values())
            if (over(mx, my, cx(p.ordinal()), cy(p.ordinal()), CELL - 2) && be.ready(minecraft.player, p)) send(HwBenchBlockEntity.START, p.ordinal());
        return true;
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        if (button == 0) HwView.press(false);
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int mod) {
        if (key == GLFW.GLFW_KEY_DELETE) {
            send(HwBenchBlockEntity.SCRAP, 0);
            return true;
        }
        if (minecraft.options.keyInventory.matches(key, scan)) {
            onClose();
            return true;
        }
        return super.keyPressed(key, scan, mod);
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
