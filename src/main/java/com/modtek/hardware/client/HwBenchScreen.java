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

/** Escolher o componente, ver o que ele pede e jogar as etapas. Fechar no meio guarda a peca na bancada. */
public class HwBenchScreen extends Screen {
    private static final int PW = 300, PH = 200, PER_ROW = 8, CELL = 30;
    private final BlockPos pos;
    private HwGame game;
    private int playing = -1, sentAt = -1;
    private long last, doneAt;

    private HwBenchScreen(BlockPos pos) {
        super(Component.translatable("block.modtek.hw_bench"));
        this.pos = pos;
    }

    public static void open(BlockPos pos) { Minecraft.getInstance().setScreen(new HwBenchScreen(pos)); }

    private HwBenchBlockEntity be() { return minecraft.level != null && minecraft.level.getBlockEntity(pos) instanceof HwBenchBlockEntity b ? b : null; }

    private void send(int op, int arg) { ModNetwork.CHANNEL.sendToServer(new ModNetwork.HwPacket(pos, op, arg)); }

    private int px() { return (width - PW) / 2; }
    private int py() { return (height - PH) / 2; }
    private int gx() { return px() + (PW - HwGame.W) / 2; }
    private int gy() { return py() + 40; }
    private int cx(int i) { return px() + (PW - PER_ROW * CELL) / 2 + i % PER_ROW * CELL; }
    private int cy(int i) { return py() + 28 + i / PER_ROW * CELL; }

    @Override
    public void tick() {
        HwBenchBlockEntity be = be();
        if (be == null || minecraft.player.distanceToSqr(pos.getX() + .5, pos.getY() + .5, pos.getZ() + .5) > 64) onClose();
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        HwBenchBlockEntity be = be();
        if (be == null) return;
        long now = System.currentTimeMillis();
        double dt = last == 0 ? 0 : Math.min(.05, (now - last) / 1000.0);
        last = now;
        renderBackground(g);
        int x = px(), y = py();
        g.fill(x, y, x + PW, y + PH, 0xF0181B22);
        g.fill(x, y, x + PW, y + 2, 0xFFF08A1C);
        HwStep step = be.step();
        if (step == null) {
            game = null;
            playing = sentAt = -1;
            pick(g, be, mx, my);
        } else {
            int key = be.project().ordinal() * 16 + be.index();
            if (key != playing) {
                playing = key;
                sentAt = -1;
                doneAt = 0;
                game = HwGame.of(step);
            }
            g.drawCenteredString(font, Component.literal((be.index() + 1) + "/" + be.project().steps.length + "  ").append(Component.translatable(step.key())), width / 2, y + 8, 0xFFFFFF);
            g.renderItem(be.project().result(), x + 6, y + 6);
            game.tick(dt, mx - gx(), my - gy());
            g.fill(gx(), gy(), gx() + HwGame.W, gy() + HwGame.H, 0xFF0E1016);
            g.pose().pushPose();
            g.pose().translate(gx(), gy(), 0);
            game.draw(g, font, mx - gx(), my - gy());
            g.pose().popPose();
            Component tip = game.score < 0 ? Component.translatable(step.key() + ".tip") : Component.translatable("gui.modtek.hw.score", game.score, BenchQuality.name(BenchQuality.grade(game.score)));
            g.drawCenteredString(font, tip, width / 2, y + PH - 24, game.score < 0 ? 0xA0E8FF : 0xFFFFFF);
            g.drawCenteredString(font, Component.translatable("gui.modtek.hw.scrap"), width / 2, y + PH - 12, 0x707888);
            if (game.score >= 0 && doneAt == 0) doneAt = now;
            // mostra a nota um instante; se o servidor nao responder, manda de novo
            if (doneAt > 0 && now - doneAt > 1200 && (sentAt != key || now - doneAt > 3500)) {
                sentAt = key;
                doneAt = now - 1200;
                send(HwBenchBlockEntity.DONE, game.score);
            }
        }
        super.render(g, mx, my, partial);
    }

    private void pick(GuiGraphics g, HwBenchBlockEntity be, int mx, int my) {
        g.drawCenteredString(font, title, width / 2, py() + 10, 0xFFFFFF);
        HwProject hot = null;
        for (HwProject p : HwProject.values()) {
            int x = cx(p.ordinal()), y = cy(p.ordinal());
            boolean ok = be.ready(minecraft.player, p), on = HwGame.over(mx, my, x, y, CELL - 2, CELL - 2);
            g.fill(x, y, x + CELL - 2, y + CELL - 2, on ? 0xFF2C3446 : 0xFF20242E);
            g.fill(x, y + CELL - 4, x + CELL - 2, y + CELL - 2, ok ? 0xFF60CE34 : 0xFF3A404C);
            g.renderItem(p.result(), x + 6, y + 5);
            if (on) hot = p;
        }
        int y = py() + PH - 60;
        if (be.stored() < HwBenchBlockEntity.FE) g.drawCenteredString(font, Component.translatable("gui.modtek.hw.no_power"), width / 2, y, 0xFF6A5A);
        else if (hot == null) g.drawCenteredString(font, Component.translatable("gui.modtek.hw.pick"), width / 2, y, 0x9AA4B4);
        if (hot == null) return;
        g.drawCenteredString(font, hot.result().getHoverName(), width / 2, y + 12, 0xFFC040);
        // materiais iguais juntos, com o numero e uma barra verde ou vermelha
        List<Ingredient> kinds = new ArrayList<>();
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
        for (int i = 0; i < kinds.size(); i++) {
            ItemStack[] all = kinds.get(i).getItems();
            if (all.length == 0) continue;
            ItemStack s = all[0].copyWithCount(count.get(i));
            int have = 0;
            for (ItemStack in : minecraft.player.getInventory().items) if (kinds.get(i).test(in)) have += in.getCount();
            g.renderItem(s, ix + i * 22, y + 24);
            g.renderItemDecorations(font, s, ix + i * 22, y + 24);
            g.fill(ix + i * 22 + 2, y + 41, ix + i * 22 + 14, y + 43, have >= count.get(i) || minecraft.player.getAbilities().instabuild ? 0xFF60CE34 : 0xFFE83A34);
            if (HwGame.over(mx, my, ix + i * 22, y + 24, 16, 16)) g.renderTooltip(font, s.getHoverName(), mx, my);
        }
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        HwBenchBlockEntity be = be();
        if (be == null || button != 0) return false;
        if (be.step() == null) {
            for (HwProject p : HwProject.values())
                if (HwGame.over(mx, my, cx(p.ordinal()), cy(p.ordinal()), CELL - 2, CELL - 2) && be.ready(minecraft.player, p)) send(HwBenchBlockEntity.START, p.ordinal());
        } else if (game != null) game.click(mx - gx(), my - gy());
        return true;
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        if (game != null && button == 0) game.release(mx - gx(), my - gy());
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int mod) {
        if (key == org.lwjgl.glfw.GLFW.GLFW_KEY_DELETE) {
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
