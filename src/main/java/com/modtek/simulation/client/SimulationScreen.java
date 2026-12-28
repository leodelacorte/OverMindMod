package com.modtek.simulation.client;

import com.modtek.core.ModNetwork;
import com.modtek.simulation.AutoBuilder;
import com.modtek.simulation.HoloProjectorBlockEntity;
import com.modtek.simulation.Simulation;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import javax.annotation.Nullable;
import java.util.*;

/**
 * Biblioteca de Simulacao (Fase 1, estilo sistema operacional + Ponder):
 * esquerda = busca tolerante a erros + arvore de pastas; direita = janela 3D (arrastar gira, roda aproxima),
 * fatiador de camadas Y, descricao/notas e lista de materiais. Aberta pelo Projetor Holografico (botao
 * "Projetar aqui") ou pelo Terminal de IA (so consulta).
 */
@OnlyIn(Dist.CLIENT)
public class SimulationScreen extends Screen {
    private static final int W = 420, H = 250, LIST_W = 132, ROW = 11;
    private static final int BG = 0xF0101418, PANEL = 0xFF1A2028, EDGE = 0xFF35D6F0, TEXT = 0xFFE6F6FA, DIM = 0xFF8AA0AA,
            FOLDER = 0xFFFFC46B, SEL = 0xFF234452;

    @Nullable
    private final BlockPos projector;
    private EditBox search;
    private final Set<String> closed = new HashSet<>();
    private final List<Object> rows = new ArrayList<>();          // String = pasta, Simulation = projeto
    private int scroll, matScroll;
    @Nullable
    private Simulation selected;
    private int layer = Integer.MAX_VALUE;
    private float yaw = 225f, pitch = 30f, zoom = 1f;
    private int left, top;
    @Nullable
    private Button buildButton;
    private boolean dragging;
    private final SimPlayback playback = new SimPlayback();
    /** Ultimo arrastar/zoom do jogador: a camera automatica so volta 5 s depois. */
    private long lastUser = -100_000L, lastFrame = net.minecraft.Util.getMillis();

    private SimulationScreen(@Nullable BlockPos projector) {
        super(Component.translatable("gui.modtek.sim.title"));
        this.projector = projector;
    }

    public static void open(@Nullable BlockPos projector) {
        SimulationScreen s = new SimulationScreen(projector);
        Minecraft mc = Minecraft.getInstance();
        if (projector != null && mc.level != null && mc.level.getBlockEntity(projector) instanceof HoloProjectorBlockEntity be) {
            SimulationClient.byId(be.simId()).ifPresent(sim -> s.selected = sim);
            s.playback.restart();
        }
        mc.setScreen(s);
    }

    @Override
    protected void init() {
        left = (width - W) / 2;
        top = (height - H) / 2;
        search = new EditBox(font, left + 6, top + 18, LIST_W - 6, 12, Component.translatable("gui.modtek.sim.search"));
        search.setHint(Component.translatable("gui.modtek.sim.search"));
        search.setResponder(v -> {
            scroll = 0;
            rebuild();
        });
        addRenderableWidget(search);
        int bx = left + LIST_W + 8, by = top + H - 20;
        if (projector != null) {
            if (projectorEntity() != null) {                           // o Tear de Luz usa a mesma tela, mas nao constroi
                buildButton = addRenderableWidget(Button.builder(Component.translatable("gui.modtek.sim.build"),
                        b -> ModNetwork.CHANNEL.sendToServer(new ModNetwork.BuildSimPacket(projector))).bounds(left + W - 118, top + 3, 114, 13).build());
            }
            addRenderableWidget(Button.builder(Component.translatable("gui.modtek.sim.project"), b -> project(0)).bounds(bx, by, 86, 14).build());
            addRenderableWidget(Button.builder(Component.translatable("gui.modtek.sim.rotate"), b -> project(1)).bounds(bx + 90, by, 60, 14).build());
            addRenderableWidget(Button.builder(Component.translatable("gui.modtek.sim.off"), b -> send("", 0)).bounds(bx + 154, by, 70, 14).build());
        }
        addRenderableWidget(Button.builder(Component.translatable("gui.modtek.sim.close"), b -> onClose()).bounds(left + W - 56, by, 50, 14).build());
        rebuild();
    }

    @Nullable
    private HoloProjectorBlockEntity projectorEntity() {
        return projector != null && minecraft != null && minecraft.level != null
                && minecraft.level.getBlockEntity(projector) instanceof HoloProjectorBlockEntity be ? be : null;
    }

    @Override
    public void tick() {
        super.tick();
        search.tick();
        HoloProjectorBlockEntity be = projectorEntity();
        if (buildButton == null || be == null) return;
        buildButton.active = !be.simId().isEmpty();                    // primeiro projeta, depois constroi
        AutoBuilder b = be.builder();
        buildButton.setMessage(Component.translatable(!b.active() ? "gui.modtek.sim.build"
                : b.status() == AutoBuilder.Status.PAUSED ? "gui.modtek.sim.resume" : "gui.modtek.sim.pause"));
    }

    /** Faixa no rodape da janela 3D: barra de progresso + o que a obra esta fazendo ou esperando. */
    private void buildStatus(GuiGraphics g, int x0, int x1, int y1) {
        HoloProjectorBlockEntity be = projectorEntity();
        if (be == null || be.builder().status() == AutoBuilder.Status.OFF) return;
        AutoBuilder b = be.builder();
        int pct = b.total() == 0 ? 0 : b.placed() * 100 / b.total();
        boolean ok = b.status() == AutoBuilder.Status.BUILDING || b.status() == AutoBuilder.Status.DONE;
        Component hint = b.status() == AutoBuilder.Status.MISSING ? Component.translatable(b.hint()) : Component.literal(b.hint());
        Component text = Component.translatable("gui.modtek.build." + b.status().name().toLowerCase(java.util.Locale.ROOT), hint);
        List<FormattedCharSequence> lines = font.split(text, x1 - x0 - 8);
        int h = 16 + lines.size() * 9;
        g.pose().pushPose();
        g.pose().translate(0, 0, 900);                                 // na frente do modelo 3D
        g.fill(x0 + 1, y1 - h, x1 - 1, y1 - 1, 0xD0101820);
        for (int i = 0; i < lines.size(); i++) g.drawString(font, lines.get(i), x0 + 4, y1 - h + 3 + i * 9, ok ? TEXT : FOLDER, false);
        int bx1 = x1 - 34;
        g.fill(x0 + 4, y1 - 9, bx1, y1 - 5, 0xFF0B0F13);
        g.fill(x0 + 4, y1 - 9, x0 + 4 + (bx1 - x0 - 4) * pct / 100, y1 - 5, ok ? EDGE : FOLDER);
        g.drawString(font, pct + "%", bx1 + 5, y1 - 11, TEXT, false);
        g.pose().popPose();
    }

    private void project(int extraRot) {
        if (selected == null || projector == null || minecraft == null || minecraft.level == null) return;
        int rot = 0;
        if (minecraft.level.getBlockEntity(projector) instanceof HoloProjectorBlockEntity be && be.simId().equals(selected.id())) {
            rot = be.rotation() + extraRot;
        }
        send(selected.id(), rot);
    }

    private void send(String id, int rot) {
        if (projector != null) ModNetwork.CHANNEL.sendToServer(new ModNetwork.SelectSimPacket(projector, id, rot));
    }

    private void rebuild() {
        rows.clear();
        String q = search == null ? "" : search.getValue();
        Map<String, List<Simulation>> byFolder = new TreeMap<>();
        for (Simulation s : SimulationClient.all()) if (s.matches(q)) byFolder.computeIfAbsent(s.folder(), k -> new ArrayList<>()).add(s);
        for (var e : byFolder.entrySet()) {
            rows.add(e.getKey());
            if (!closed.contains(e.getKey()) || !q.isBlank()) rows.addAll(e.getValue());
        }
    }

    private int viewX0() { return left + LIST_W + 8; }
    private int viewY0() { return top + 18; }
    private int viewX1() { return left + W - 120; }
    private int viewY1() { return top + H - 46; }

    // ------------------------------------------------------------------ desenho
    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        renderBackground(g);
        g.fill(left, top, left + W, top + H, BG);
        g.renderOutline(left, top, W, H, EDGE);
        g.drawString(font, title, left + 6, top + 5, EDGE, false);
        g.fill(left + 4, top + 34, left + LIST_W + 2, top + H - 6, PANEL);

        // lista (pastas + projetos)
        int maxRows = (H - 44) / ROW;
        scroll = Mth.clamp(scroll, 0, Math.max(0, rows.size() - maxRows));
        for (int i = 0; i < maxRows && i + scroll < rows.size(); i++) {
            Object r = rows.get(i + scroll);
            int y = top + 37 + i * ROW;
            if (r instanceof String folder) {
                String arrow = closed.contains(folder) ? "▶ " : "▼ ";
                String shown = folder.isEmpty() ? "" : Character.toUpperCase(folder.charAt(0)) + folder.substring(1);
                g.drawString(font, arrow + shown.replace('_', ' ') + "/", left + 7, y, FOLDER, false);
            } else if (r instanceof Simulation s) {
                if (s == selected) g.fill(left + 5, y - 1, left + LIST_W + 1, y + ROW - 1, SEL);
                g.drawString(font, font.plainSubstrByWidth(s.name(), LIST_W - 18), left + 16, y, s == selected ? TEXT : DIM, false);
            }
        }
        if (rows.isEmpty()) g.drawString(font, Component.translatable("gui.modtek.sim.empty"), left + 8, top + 38, DIM, false);

        // janela 3D
        int x0 = viewX0(), y0 = viewY0(), x1 = viewX1(), y1 = viewY1();
        g.fill(x0, y0, x1, y1, 0xFF0B0F13);
        for (int gx = x0; gx < x1; gx += 12) g.fill(gx, y0, gx + 1, y1, 0x2235D6F0);
        for (int gy = y0; gy < y1; gy += 12) g.fill(x0, gy, x1, gy + 1, 0x2235D6F0);
        g.renderOutline(x0, y0, x1 - x0, y1 - y0, 0x8835D6F0);
        if (selected != null) {
            g.enableScissor(x0 + 1, y0 + 1, x1 - 1, y1 - 1);
            playback.tick();
            autoCamera(selected);
            render3d(g, selected, (x0 + x1) / 2f, (y0 + y1) / 2f, Math.min(x1 - x0, y1 - y0));
            g.disableScissor();
            playControls(g, font, playback, selected, x0, y0, x1, mx, my);
            caption(g, font, playback, selected, x0, y0, x1, y1);
            int maxY = selected.size().getY();
            int shown = Math.min(layer, maxY);
            Component lay = layer >= maxY ? Component.translatable("gui.modtek.sim.layer_all", maxY)
                    : Component.translatable("gui.modtek.sim.layer", shown, maxY);
            g.drawString(font, lay, x0 + 4, y1 + 4, TEXT, false);
            g.drawString(font, Component.translatable("gui.modtek.sim.layer_hint"), x0 + 4, y1 + 14, DIM, false);
            sidePanel(g, selected, mx, my);
        } else {
            g.drawCenteredString(font, Component.translatable("gui.modtek.sim.pick"), (x0 + x1) / 2, (y0 + y1) / 2, DIM);
        }
        buildStatus(g, x0, x1, y1);
        super.render(g, mx, my, pt);
    }

    private void render3d(GuiGraphics g, Simulation sim, float cx, float cy, int box) {
        render3d(g, sim, playback, cx, cy, box, yaw, pitch, zoom, layer);
    }

    /** Desenho 3D de uma simulacao (tambem usado pelo Manual): centro (cx, cy), caixa de {@code box} px. */
    public static void render3d(GuiGraphics g, Simulation sim, SimPlayback playback, float cx, float cy, int box,
                                float yaw, float pitch, float zoom, int layer) {
        Minecraft mc = Minecraft.getInstance();
        BlockRenderDispatcher brd = mc.getBlockRenderer();
        float maxDim = Math.max(1, Math.max(sim.size().getX(), Math.max(sim.size().getY(), sim.size().getZ())));
        float scale = box / (maxDim * 1.75f) * zoom;
        PoseStack ps = g.pose();
        ps.pushPose();
        ps.translate(cx, cy, 400);
        ps.scale(scale, -scale, scale);
        ps.mulPose(Axis.XP.rotationDegrees(pitch));
        ps.mulPose(Axis.YP.rotationDegrees(yaw));
        ps.translate(-sim.size().getX() / 2f, -sim.size().getY() / 2f, -sim.size().getZ() / 2f);
        Lighting.setupFor3DItems();
        MultiBufferSource.BufferSource buf = mc.renderBuffers().bufferSource();
        int maxLayer = layer - 1;
        playback.render(sim, ps, buf, maxLayer, (state, p) -> {
            if (!state.getFluidState().isEmpty() && state.getRenderShape() != net.minecraft.world.level.block.RenderShape.MODEL) {
                fluidCube(p, buf, state);
            } else {
                brd.renderSingleBlock(state, p, buf, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
            }
        });
        buf.endBatch();
        ps.popPose();
        Lighting.setupFor3DItems();
    }

    /** Botoes tocar/pausar e recomecar no canto da janela 3D + a etapa atual (Montando, Formando, Funcionando). */
    public static void playControls(GuiGraphics g, net.minecraft.client.gui.Font font, SimPlayback playback, Simulation sim, int x0, int y0, int x1, int mx, int my) {
        g.pose().pushPose();
        g.pose().translate(0, 0, 900);
        int bx = x0 + 3, by = y0 + 3;
        String[] icons = {playback.playing() ? "⏸" : "▶", "↺"};
        for (int i = 0; i < 2; i++) {
            int x = bx + i * 16;
            boolean hover = mx >= x && mx < x + 14 && my >= by && my < by + 12;
            g.fill(x, by, x + 14, by + 12, hover ? SEL : 0xC0101820);
            g.renderOutline(x, by, 14, 12, EDGE);
            g.drawCenteredString(font, icons[i], x + 7, by + 2, TEXT);
        }
        SimPlayback.Phase ph = playback.phase(sim);
        Component label = switch (ph) {
            case BUILD -> Component.translatable("gui.modtek.sim.phase.build", playback.buildingLayer(sim), sim.size().getY());
            case FORM -> Component.translatable("gui.modtek.sim.phase.form");
            case WORK -> Component.translatable("gui.modtek.sim.phase.work");
            case DONE -> Component.translatable("gui.modtek.sim.phase.done");
        };
        int w = font.width(label);
        g.fill(x1 - w - 8, by, x1 - 3, by + 12, 0xC0101820);
        g.drawString(font, label, x1 - w - 5, by + 2, ph == SimPlayback.Phase.WORK ? 0xFF9CFF8A : EDGE, false);
        g.pose().popPose();
    }

    /**
     * Camera automatica (area 6): durante a explicacao de uma peca, gira ate ela ficar de frente (de leve na
     * diagonal) e aproxima; com a maquina funcionando, da a volta devagar. Parada enquanto o jogador mexe.
     */
    private void autoCamera(Simulation sim) {
        long now = net.minecraft.Util.getMillis();
        float dt = Math.min(0.1f, (now - lastFrame) / 1000f);
        lastFrame = now;
        if (now - lastUser < 5000 || !playback.playing()) return;
        SimPlayback.Step st = playback.step(sim);
        if (st != null) {
            float dx = st.pos().getX() + .5f - sim.size().getX() / 2f, dz = st.pos().getZ() + .5f - sim.size().getZ() / 2f;
            float target = (dx * dx + dz * dz < 0.3f) ? yaw : (float) Math.toDegrees(Math.atan2(-dx, dz)) + 30f;
            yaw += Mth.wrapDegrees(target - yaw) * Math.min(1f, dt * 3f);
            zoom += (1.3f - zoom) * Math.min(1f, dt * 2f);
        } else {
            if (playback.phase(sim) == SimPlayback.Phase.WORK) yaw += dt * 12f;      // volta lenta mostrando tudo
            zoom += (1f - zoom) * Math.min(1f, dt * 2f);
        }
    }

    /** Texto do passo (nome da peca + explicacao) no alto da janela 3D, com seta apontando para a peca. */
    public static void caption(GuiGraphics g, net.minecraft.client.gui.Font font, SimPlayback playback, Simulation sim, int x0, int y0, int x1, int y1) {
        SimPlayback.Step st = playback.step(sim);
        if (st == null) return;
        int w = x1 - x0 - 12;
        List<FormattedCharSequence> lines = font.split(Component.translatable("gui.modtek.sim.step." + st.key()), w - 8);
        int bx = x0 + 6, by = y0 + 18, bh = 13 + lines.size() * 9;
        g.pose().pushPose();
        g.pose().translate(0, 0, 950);
        g.fill(bx, by, bx + w, by + bh, 0xE0101820);
        g.renderOutline(bx, by, w, bh, 0xFFFFD45A);
        g.drawString(font, st.name(), bx + 4, by + 3, 0xFFFFD45A, false);
        for (int i = 0; i < lines.size(); i++) g.drawString(font, lines.get(i), bx + 4, by + 13 + i * 9, TEXT, false);
        float[] a = playback.arrow();
        if (a != null) {                                                      // linha pontilhada ate a peca + ponta
            float ax = Mth.clamp(a[0], x0 + 3, x1 - 3), ay = Mth.clamp(a[1], by + bh + 4, y1 - 3);
            float sx = Mth.clamp(ax, bx + 6, bx + w - 6), sy = by + bh;
            int n = (int) (Math.hypot(ax - sx, ay - sy) / 3);
            for (int k = 0; k < n; k += 2) {
                float t = k / (float) Math.max(1, n);
                int px = Math.round(Mth.lerp(t, sx, ax)), py = Math.round(Mth.lerp(t, sy, ay));
                g.fill(px, py, px + 2, py + 2, 0xFFFFD45A);
            }
            int px = Math.round(ax), py = Math.round(ay);
            g.fill(px - 3, py - 4, px + 4, py - 3, 0xFFFFD45A);
            g.fill(px - 2, py - 3, px + 3, py - 2, 0xFFFFD45A);
            g.fill(px - 1, py - 2, px + 2, py - 1, 0xFFFFD45A);
            g.fill(px, py - 1, px + 1, py, 0xFFFFD45A);
        }
        g.pose().popPose();
    }

    /** Agua/lava nao tem modelo de bloco: desenha um cubo translucido da cor do fluido. */
    private static void fluidCube(PoseStack ps, MultiBufferSource buf, net.minecraft.world.level.block.state.BlockState state) {
        boolean lava = state.is(net.minecraft.world.level.block.Blocks.LAVA);
        int r = lava ? 255 : 60, gr = lava ? 120 : 110, b = lava ? 30 : 230, a = lava ? 230 : 150;
        var vc = buf.getBuffer(net.minecraft.client.renderer.RenderType.debugQuads());
        var m = ps.last().pose();
        float[][] f = {{0, .9f, 0, 1, .9f, 0, 1, .9f, 1, 0, .9f, 1}, {0, 0, 0, 0, .9f, 0, 1, .9f, 0, 1, 0, 0},
                {1, 0, 1, 1, .9f, 1, 0, .9f, 1, 0, 0, 1}, {0, 0, 1, 0, .9f, 1, 0, .9f, 0, 0, 0, 0}, {1, 0, 0, 1, .9f, 0, 1, .9f, 1, 1, 0, 1}};
        for (float[] q : f) for (int v = 0; v < 4; v++) vc.vertex(m, q[v * 3], q[v * 3 + 1], q[v * 3 + 2]).color(r, gr, b, a).endVertex();
    }

    private void sidePanel(GuiGraphics g, Simulation sim, int mx, int my) {
        int x = viewX1() + 6, y = viewY0(), w = left + W - 6 - x;
        g.fill(x - 2, y, left + W - 4, viewY1(), PANEL);
        g.drawString(font, font.plainSubstrByWidth(sim.name(), w - 2), x, y + 3, TEXT, false);
        g.drawString(font, sim.size().getX() + "×" + sim.size().getY() + "×" + sim.size().getZ() + " · " + sim.blocks().size()
                + " " + Component.translatable("gui.modtek.sim.blocks").getString(), x, y + 13, DIM, false);
        int ty = y + 25;
        List<FormattedCharSequence> lines = new ArrayList<>(font.split(Component.literal(sim.description()), w - 2));
        for (String n : sim.notes()) lines.addAll(font.split(Component.literal("• " + n), w - 2));
        for (int i = 0; i < Math.min(lines.size(), 6); i++) {
            g.drawString(font, lines.get(i), x, ty, 0xFFB8D0D8, false);
            ty += 9;
        }
        ty += 4;
        g.drawString(font, Component.translatable("gui.modtek.sim.materials"), x, ty, EDGE, false);
        ty += 11;
        List<Map.Entry<Item, Integer>> mats = sim.materials();
        int perRow = Math.max(1, w / 18), rowsFit = Math.max(1, (viewY1() - ty - 2) / 18);
        matScroll = Mth.clamp(matScroll, 0, Math.max(0, (mats.size() + perRow - 1) / perRow - rowsFit));
        ItemStack hover = null;
        int hoverCount = 0;
        for (int i = matScroll * perRow; i < mats.size(); i++) {
            int k = i - matScroll * perRow, ix = x + (k % perRow) * 18, iy = ty + (k / perRow) * 18;
            if (k / perRow >= rowsFit) break;
            ItemStack st = new ItemStack(mats.get(i).getKey());
            g.renderItem(st, ix, iy);
            g.renderItemDecorations(font, st, ix, iy, String.valueOf(mats.get(i).getValue()));
            if (mx >= ix && mx < ix + 16 && my >= iy && my < iy + 16) {
                hover = st;
                hoverCount = mats.get(i).getValue();
            }
        }
        if (hover != null) {
            g.renderComponentTooltip(font, List.of(hover.getHoverName(), Component.literal("× " + hoverCount)), mx, my);
        }
    }

    // ------------------------------------------------------------------ entrada
    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (mx >= left + 4 && mx < left + LIST_W + 2 && my >= top + 36 && my < top + H - 6) {
            int i = (int) ((my - top - 37) / ROW) + scroll;
            if (i >= 0 && i < rows.size()) {
                Object r = rows.get(i);
                if (r instanceof String folder) {
                    if (!closed.remove(folder)) closed.add(folder);
                    rebuild();
                } else if (r instanceof Simulation s) {
                    selected = s;
                    playback.restart();
                    lastUser = -100_000L;
                    layer = Integer.MAX_VALUE;
                    zoom = 1f;
                    matScroll = 0;
                }
                return true;
            }
        }
        if (selected != null && my >= viewY0() + 3 && my < viewY0() + 15) {
            int bx = viewX0() + 3;
            if (mx >= bx && mx < bx + 14) {
                playback.toggle();
                return true;
            }
            if (mx >= bx + 16 && mx < bx + 30) {
                playback.restart();
                return true;
            }
        }
        if (in3d(mx, my)) {
            dragging = true;
            return true;
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        dragging = false;
        return super.mouseReleased(mx, my, button);
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (dragging) {
            lastUser = net.minecraft.Util.getMillis();
            yaw += (float) dx * 1.2f;
            pitch = Mth.clamp(pitch + (float) dy * 1.2f, -89f, 89f);
            return true;
        }
        return super.mouseDragged(mx, my, button, dx, dy);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double delta) {
        if (in3d(mx, my) && selected != null) {
            lastUser = net.minecraft.Util.getMillis();
            if (hasShiftDown()) {                                        // Shift + roda = camadas
                int maxY = selected.size().getY();
                layer = Mth.clamp(Math.min(layer, maxY) + (delta > 0 ? 1 : -1), 1, maxY);
            } else {
                zoom = Mth.clamp(zoom * (delta > 0 ? 1.12f : 1 / 1.12f), 0.3f, 6f);
            }
            return true;
        }
        if (mx < left + LIST_W + 4) {
            scroll -= (int) Math.signum(delta);
            return true;
        }
        if (mx > viewX1()) {
            matScroll -= (int) Math.signum(delta);
            return true;
        }
        return super.mouseScrolled(mx, my, delta);
    }

    private boolean in3d(double mx, double my) {
        return mx >= viewX0() && mx < viewX1() && my >= viewY0() && my < viewY1();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
