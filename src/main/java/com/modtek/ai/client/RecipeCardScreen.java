package com.modtek.ai.client;

import com.modtek.ai.brain.AiRecipes;
import com.modtek.ai.brain.AiRecipes.Need;
import com.modtek.ai.brain.AiRecipes.Way;
import com.modtek.core.ModItems;
import com.modtek.core.ModNetwork;
import com.modtek.core.client.GuiFx;
import com.modtek.core.machine.MultiblockPlans;
import com.modtek.datacenter.client.PcMonitorScreen;
import com.modtek.machines.furnace.InductionRecipe;
import com.modtek.simulation.Simulation;
import com.modtek.simulation.client.SimPlayback;
import com.modtek.simulation.client.SimulationClient;
import com.modtek.simulation.client.SimulationScreen;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.registries.ForgeRegistries;

import javax.annotation.Nullable;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Map;

/**
 * Cartao que a IA mostra ao responder uma receita: a grade (ou a maquina) com as pecas caindo no lugar, o que voce ja
 * tem e o que falta. Clicar numa peca mostra como ela e feita. Multibloco tem a aba da montagem animada em 3D.
 */
@OnlyIn(Dist.CLIENT)
public final class RecipeCardScreen extends Screen {
    private static final int GRAFITE = 0xFF2B2E33, CORPO = 0xFF4A5059, CORPO_LUZ = 0xFF636A74, CORPO_SOMBRA = 0xFF363A41;
    private static final int LATAO = 0xFFC89B54, LATAO_SOMBRA = 0xFF8A6630, PAPEL = 0xFFF2E6CF, PAPEL_SOMBRA = 0xFFD9C9A8, TINTA = 0x559DB3C8;
    private static final int TEM = 0xFF9FE07A, FALTA = 0xFFFF9A8A, CLARO = 0xFFFFFFFF, FRACO = 0xFFC3CAD3;
    private static final int H = 210, PAPER_W = 170, PAPER_Y = 28, PAPER_H = 118;

    private record Page(Item item, int quantity, boolean build) {}

    /** Item desenhado que reage ao mouse. */
    private record Hit(int x, int y, ItemStack stack) {}

    @Nullable
    private static Page last;

    @Nullable
    private final Screen parent;
    private final Deque<Page> history = new ArrayDeque<>();
    private final List<Hit> hits = new ArrayList<>();
    private Page page;
    private List<Way> ways = List.of();
    private Map<Item, Integer> structure = Map.of();
    private int way, w, left, top, scroll;
    private int[] have = new int[0];
    private long born;
    // 3D
    @Nullable
    private Simulation sim;
    private final SimPlayback playback = new SimPlayback();
    private float yaw = 30, pitch = 25, zoom = 1;
    private long lastFrame, touched = -100_000;

    private RecipeCardScreen(@Nullable Screen parent, Page page) {
        super(Component.translatable("gui.modtek.card.title"));
        this.parent = parent;
        this.page = page;
    }

    // ------------------------------------------------------------------ abrir
    /** Resposta da IA. So abre por cima do chat, do PC ou do jogo livre: nunca fecha outra tela do jogador. */
    public static void show(ModNetwork.RecipeCardPacket p) {
        Item item = ForgeRegistries.ITEMS.getValue(p.item());
        Screen now = Minecraft.getInstance().screen;
        if (item == null || item == Items.AIR) return;
        last = new Page(item, p.quantity(), p.build());
        if (now == null || now instanceof ChatScreen || now instanceof PcMonitorScreen || now instanceof RecipeCardScreen) again();
    }

    /** Do Diario: a receita de um item, voltando para {@code back} ao fechar. */
    public static void open(@Nullable Screen back, Item item) {
        Minecraft.getInstance().setScreen(new RecipeCardScreen(back, new Page(item, 1, false)));
    }

    public static boolean hasLast() { return last != null; }

    public static void again() {
        Minecraft mc = Minecraft.getInstance();
        Screen behind = mc.screen instanceof RecipeCardScreen r ? r.parent : mc.screen instanceof PcMonitorScreen ? mc.screen : null;
        if (last != null) mc.setScreen(new RecipeCardScreen(behind, last));
    }

    @Override
    protected void init() {
        w = Math.min(400, width - 8);
        left = (width - w) / 2;
        top = Math.max(2, (height - H) / 2);
        load();
    }

    private void load() {
        if (minecraft == null || minecraft.player == null) return;
        ways = AiRecipes.ways(minecraft.player, page.item);
        structure = AiRecipes.structure(page.item);
        way = Mth.clamp(way, 0, Math.max(0, ways.size() - 1));
        sim = simulation(page.item, structure.isEmpty());
        if (page.build && sim == null || ways.isEmpty() && sim != null && !page.build) page = new Page(page.item, page.quantity, sim != null);
        count();
    }

    /** Da biblioteca (portas ja viradas certo) ou, se nao houver, do plano da propria maquina. */
    @Nullable
    private static Simulation simulation(Item item, boolean small) {
        if (!(item instanceof BlockItem b)) return null;
        Block block = b.getBlock();
        for (Simulation s : SimulationClient.all())
            if (s.id().startsWith(small ? "maquinas_simples/" : "maquinas_do_mod/") && s.palette().stream().anyMatch(x -> x.is(block))) return s;
        return MultiblockPlans.simulation(block);
    }

    private void go(Page to, boolean remember) {
        if (remember) history.push(page);
        page = to;
        way = 0;
        scroll = 0;
        born = Util.getMillis();
        playback.restart();
        zoom = 1;
        touched = -100_000;
        load();
        click();
    }

    private void click() { minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.1f)); }

    @Nullable
    private Way current() { return ways.isEmpty() ? null : ways.get(way); }

    private int runs() {
        Way c = current();
        return c == null ? 1 : (page.quantity + c.makes() - 1) / c.makes();
    }

    /** O que o jogador tem agora: atualiza sozinho enquanto o cartao esta aberto. */
    private void count() {
        Way c = current();
        have = c == null || minecraft.player == null ? new int[0] : AiRecipes.have(c, minecraft.player.getInventory(), runs());
    }

    @Override
    public void tick() { count(); }

    @Override
    public boolean isPauseScreen() { return false; }

    @Override
    public void onClose() { minecraft.setScreen(parent); }

    // ------------------------------------------------------------------ desenho
    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        renderBackground(g);
        if (born == 0) born = Util.getMillis();
        hits.clear();
        int x = left, y = top;
        g.fill(x, y, x + w, y + H, GRAFITE);
        g.fill(x + 1, y + 1, x + w - 1, y + H - 1, LATAO_SOMBRA);
        g.fill(x + 1, y + 1, x + w - 2, y + 2, LATAO);
        g.fill(x + 2, y + 2, x + w - 2, y + H - 2, CORPO);
        g.fill(x + 2, y + 2, x + w - 2, y + 3, CORPO_LUZ);
        g.fill(x + 2, y + 23, x + w - 2, y + 24, CORPO_SOMBRA);
        g.renderItem(new ItemStack(page.item), x + 6, y + 4);
        boolean both = sim != null && !ways.isEmpty();
        GuiFx.clip(g, font, Component.empty().append(page.item.getDescription()).append(page.quantity > 1 ? "  ×" + page.quantity : ""), x + 26, y + 9, w - 50 - (both ? 134 : 0), PAPEL);
        if (both) {
            button(g, x + w - 154, y + 5, 52, 14, Component.translatable("gui.modtek.card.recipe"), !page.build, mx, my);
            button(g, x + w - 100, y + 5, 76, 14, Component.translatable("gui.modtek.card.build"), page.build, mx, my);
        }
        button(g, x + w - 20, y + 5, 14, 14, Component.literal("x"), false, mx, my);
        if (page.build && sim != null) build(g, mx, my);
        else recipe(g, mx, my);
        if (!history.isEmpty()) button(g, x + 8, y + H - 20, 54, 14, Component.translatable("gui.modtek.card.back"), false, mx, my);
        for (Hit h : hits) if (over(mx, my, h.x, h.y, 16, 16)) {
            List<Component> tip = new ArrayList<>(getTooltipFromItem(minecraft, h.stack));
            if (h.stack.getItem() != page.item) tip.add(Component.translatable("gui.modtek.card.click").withStyle(net.minecraft.ChatFormatting.AQUA));
            g.pose().pushPose();
            g.pose().translate(0, 0, 1_000);
            g.renderComponentTooltip(font, tip, mx, my);
            g.pose().popPose();
            break;
        }
    }

    private static boolean over(double mx, double my, int x, int y, int w, int h) { return mx >= x && mx < x + w && my >= y && my < y + h; }

    private void button(GuiGraphics g, int x, int y, int bw, int bh, Component text, boolean on, int mx, int my) {
        g.fill(x, y, x + bw, y + bh, GRAFITE);
        g.fill(x + 1, y + 1, x + bw - 1, y + bh - 1, on ? LATAO : over(mx, my, x, y, bw, bh) ? CORPO_LUZ : CORPO_SOMBRA);
        int tw = Math.min(font.width(text), bw - 6);
        GuiFx.fit(g, font, text, x + (bw - tw) / 2, y + (bh - 8) / 2, bw - 6, on ? 0xFF2A2116 : CLARO);
    }

    private static void slot(GuiGraphics g, int x, int y, boolean missing) {
        g.fill(x - 1, y - 1, x + 17, y + 17, 0xFFAEB6C0);
        g.fill(x - 1, y - 1, x + 16, y + 16, missing ? 0xFF8E2F26 : GRAFITE);
        g.fill(x, y, x + 16, y + 16, missing ? 0xFF6B3A36 : CORPO_SOMBRA);
    }

    /** A versao do ingrediente que o jogador tem; senao vai mostrando todas as que servem. */
    private ItemStack shown(Ingredient in) {
        for (int i = 0; i < 36; i++) if (in.test(minecraft.player.getInventory().getItem(i))) return minecraft.player.getInventory().getItem(i).copyWithCount(1);
        ItemStack[] all = in.getItems();
        return all.length == 0 ? ItemStack.EMPTY : all[(int) (Util.getMillis() / 1_200 % all.length)].copyWithCount(1);
    }

    /** Peca caindo no slot. {@code order} = vez dela. */
    private void drop(GuiGraphics g, ItemStack s, int x, int y, int order, int count) {
        float k = Mth.clamp(((Util.getMillis() - born) / 1000f - .15f - order * .13f) / .28f, 0, 1);
        hits.add(new Hit(x, y, s));
        if (k <= 0 || s.isEmpty()) return;
        float up = (1 - k) * (1 - k) * 26;
        g.pose().pushPose();
        g.pose().translate(0, -up, 0);
        g.renderItem(s, x, y);
        if (count > 1) g.renderItemDecorations(font, s, x, y, String.valueOf(count));
        g.pose().popPose();
    }

    private boolean lacks(Ingredient in) {
        Way c = current();
        if (c != null) for (int i = 0; i < c.needs().size() && i < have.length; i++) if (c.needs().get(i).what().toJson().equals(in.toJson())) return have[i] < c.needs().get(i).count() * runs();
        return false;
    }

    private void recipe(GuiGraphics g, int mx, int my) {
        int px = left + 8, py = top + PAPER_Y;
        g.fill(px, py, px + PAPER_W, py + PAPER_H, PAPEL_SOMBRA);
        g.fill(px, py, px + PAPER_W - 1, py + PAPER_H - 1, PAPEL);
        for (int i = 6; i < PAPER_W; i += 6) g.fill(px + i, py, px + i + 1, py + PAPER_H - 1, TINTA);
        for (int i = 6; i < PAPER_H; i += 6) g.fill(px, py + i, px + PAPER_W - 1, py + i + 1, TINTA);
        Way c = current();
        if (c == null) {
            var lines = font.split(Component.translatable("gui.modtek.card.none"), PAPER_W - 20);
            for (int i = 0; i < lines.size(); i++) g.drawString(font, lines.get(i), px + 10, py + 40 + i * 10, 0xFF4A3B22, false);
            return;
        }
        float t = (Util.getMillis() - born) / 1000f;
        int mid = py + PAPER_H / 2 + 5, parts;
        ItemStack station = new ItemStack(station(c));
        g.renderItem(station, px + 5, py + 4);
        hits.add(new Hit(px + 5, py + 4, station));
        var where = font.split(c.station(), PAPER_W - 28);
        for (int i = 0; i < Math.min(2, where.size()); i++) g.drawString(font, where.get(i), px + 24, py + (where.size() > 1 ? 4 : 8) + i * 10, 0xFF4A3B22, false);
        if (c.recipe() instanceof CraftingRecipe) parts = grid(g, c, px + 14, mid - 27);
        else parts = machine(g, c, px, mid, t, station);

        // seta e resultado: entram depois da ultima peca
        float done = .3f + parts * .13f, k = Mth.clamp((t - done) / .5f, 0, 1);
        int ax = px + (c.recipe() instanceof CraftingRecipe ? 78 : 104), len = c.recipe() instanceof CraftingRecipe ? 34 : 20, fill = Math.round(len * k);
        g.fill(ax, mid - 1, ax + len, mid + 1, PAPEL_SOMBRA);
        g.fill(ax, mid - 1, ax + fill, mid + 1, LATAO_SOMBRA);
        if (k >= 1) for (int i = 0; i < 5; i++) g.fill(ax + len - 1 + i, mid - 5 + i, ax + len + i, mid + 5 - i, LATAO_SOMBRA);
        int rx = px + PAPER_W - 34, ry = mid - 8;
        g.fill(rx - 6, ry - 6, rx + 22, ry + 22, LATAO_SOMBRA);
        g.fill(rx - 5, ry - 5, rx + 21, ry + 21, LATAO);
        slot(g, rx, ry, false);
        ItemStack out = new ItemStack(page.item, Math.max(1, c.makes()));
        hits.add(new Hit(rx, ry, out));
        float pop = Mth.clamp((t - done - .45f) / .3f, 0, 1);
        if (pop > 0) {
            float s = pop < 1 ? .4f + .9f * pop - .3f * pop * pop : 1 + .04f * Mth.sin(t * 3);
            g.pose().pushPose();
            g.pose().translate(rx + 8, ry + 8, 0);
            g.pose().scale(s, s, 1);
            g.pose().translate(-rx - 8, -ry - 8, 0);
            g.renderItem(out, rx, ry);
            g.renderItemDecorations(font, out, rx, ry);
            g.pose().popPose();
        }
        needs(g, c, mx, my);
    }

    /** Grade 3x3 com cada peca na casa certa. Devolve quantas pecas cairam. */
    private int grid(GuiGraphics g, Way c, int gx, int gy) {
        var in = c.recipe().getIngredients();
        int cols = c.recipe() instanceof ShapedRecipe s ? s.getWidth() : in.size() == 1 ? 1 : Math.min(3, in.size() <= 4 ? 2 : 3), n = 0;
        int rows = c.recipe() instanceof ShapedRecipe s ? s.getHeight() : (in.size() + cols - 1) / cols;
        int dx = cols == 1 ? 1 : 0, dy = rows == 1 ? 1 : 0;                                      // sozinha, fica no meio
        for (int k = 0; k < 9; k++) {
            int col = k % 3 - dx, row = k / 3 - dy, at = row * cols + col, x = gx + k % 3 * 18 + 1, y = gy + k / 3 * 18 + 1;
            Ingredient i = col >= 0 && col < cols && row >= 0 && at < in.size() ? in.get(at) : Ingredient.EMPTY;
            slot(g, x, y, !i.isEmpty() && lacks(i));
            if (!i.isEmpty()) drop(g, shown(i), x, y, n++, 1);
        }
        return n;
    }

    /** Receita de maquina: as pecas entram pela esquerda, a maquina trabalha no meio. */
    private int machine(GuiGraphics g, Way c, int px, int mid, float t, ItemStack station) {
        List<Need> needs = c.needs();
        int n = needs.size(), y0 = mid - n * 11 + 2;
        for (int i = 0; i < n; i++) {
            slot(g, px + 12, y0 + i * 22, lacks(needs.get(i).what()));
            drop(g, shown(needs.get(i).what()), px + 12, y0 + i * 22, i, needs.get(i).count());
        }
        float on = Mth.clamp((t - .2f - n * .13f) * 2, 0, 1);
        int cx = px + 72;
        boolean hot = c.recipe() instanceof InductionRecipe || c.recipe() instanceof net.minecraft.world.item.crafting.AbstractCookingRecipe;
        for (int i = 0; i < 3; i++) if ((t * 1.6f + i / 3f) % 1 < on) {                              // pontinhos levando a peca para dentro
            int x = px + 32 + Math.round((t * 1.6f + i / 3f) % 1 * 18);
            g.fill(x, mid - 1, x + 2, mid + 1, LATAO_SOMBRA);
        }
        float shake = on * Mth.sin(t * 38) * .5f;
        g.pose().pushPose();
        g.pose().translate(cx + shake, mid, 0);
        g.pose().scale(2.4f, 2.4f, 1);
        g.renderItem(station, -8, -8);
        g.pose().popPose();
        g.pose().pushPose();
        g.pose().translate(0, 0, 250);
        for (int i = 0; i < 14; i++) {                                                             // brasas subindo ou faiscas voando
            float life = (t * (hot ? .8f : 1.7f) + i * .37f) % 1, a = on * (1 - life);
            float spread = Mth.sin(i * 12.9f) * 18;
            float x = hot ? cx + spread * .8f + Mth.sin(t * 4 + i) * 2 : cx + spread * life * 1.6f, y = hot ? mid + 14 - life * 40 : mid + 6 - life * 22 + life * life * 34;
            int col = (int) (a * 255) << 24 | (hot ? life < .4f ? 0xFFC040 : 0xFF6A20 : i % 2 == 0 ? 0xFFE9A8 : 0xFFFFFF);
            if ((col >>> 24) > 8) g.fill(Math.round(x), Math.round(y), Math.round(x) + 2, Math.round(y) + 2, col);
        }
        g.pose().popPose();
        if (c.recipe() instanceof InductionRecipe r) {                                             // termometro subindo ate a temperatura da liga
            int bx = px + 95, h = 60, up = Math.round(h * Math.min(1, r.temperature() / 1800f) * on);
            g.fill(bx - 1, mid - 31, bx + 5, mid + 31, GRAFITE);
            g.fill(bx, mid + 30 - h, bx + 4, mid + 30, CORPO_SOMBRA);
            g.fillGradient(bx, mid + 30 - up, bx + 4, mid + 30, 0xFFFFD060, 0xFFE04A20);
            if (r.needsMold()) {
                ItemStack mold = new ItemStack(ModItems.INGOT_MOLD.get());
                slot(g, px + 64, mid + 28, false);
                g.renderItem(mold, px + 64, mid + 28);
                hits.add(new Hit(px + 64, mid + 28, mold));
            }
        }
        return n;
    }

    private static Item station(Way c) {
        String key = c.station().getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents t
                ? t.getArgs().length > 0 && t.getArgs()[0] instanceof Component in && in.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents x ? x.getKey() : t.getKey() : "";
        String[] p = key.split("\\.");
        Item i = p.length == 3 ? ForgeRegistries.ITEMS.getValue(new net.minecraft.resources.ResourceLocation(p[1], p[2])) : null;
        return i == null ? Items.CRAFTING_TABLE : i;
    }

    /** Linha "tenho / preciso", verde ou vermelha. */
    private void row(GuiGraphics g, ItemStack s, int got, int want, int x, int y, int rw) {
        boolean ok = got >= want;
        g.fill(x, y, x + rw, y + 18, GRAFITE);
        g.fill(x + 1, y + 1, x + rw - 1, y + 17, ok ? 0xFF3C4A3A : 0xFF4F3A39);
        g.renderItem(s, x + 2, y + 1);
        hits.add(new Hit(x + 2, y + 1, s));
        String n = Math.min(got, 999) + "/" + want;
        int nw = font.width(n);
        GuiFx.clip(g, font, s.getHoverName(), x + 21, y + 5, rw - 28 - nw, CLARO);
        g.drawString(font, n, x + rw - nw - 4, y + 5, ok ? TEM : FALTA, false);
    }

    private void needs(GuiGraphics g, Way c, int mx, int my) {
        int x = left + PAPER_W + 14, y = top + PAPER_Y, rw = left + w - 8 - x;
        GuiFx.fit(g, font, Component.translatable("gui.modtek.card.have"), x, y, rw, PAPEL);
        List<Need> list = c.needs();
        scroll = Mth.clamp(scroll, 0, Math.max(0, list.size() - 5));
        boolean all = true;
        for (int i = 0; i < list.size(); i++) {
            int want = list.get(i).count() * runs(), got = i < have.length ? have[i] : 0;
            all &= got >= want;
            if (i >= scroll && i < scroll + 5) row(g, shown(list.get(i).what()), got, want, x, y + 12 + (i - scroll) * 20, rw);
        }
        int fy = top + PAPER_Y + PAPER_H + 5;
        g.drawString(font, Component.translatable(all ? "gui.modtek.card.ready" : "gui.modtek.card.missing"), left + 8, fy, all ? TEM : FALTA, false);
        GuiFx.fit(g, font, Component.translatable("gui.modtek.card.hint"), left + 8, fy + 12, w - 16, FRACO);
        // quantidade e outros jeitos
        int by = top + H - 20, bx = left + w - 84;
        button(g, bx, by, 14, 14, Component.literal("-"), false, mx, my);
        String q = runs() * c.makes() + "x";
        g.drawString(font, q, bx + 38 - font.width(q) / 2, by + 3, CLARO, false);
        button(g, bx + 62, by, 14, 14, Component.literal("+"), false, mx, my);
        if (ways.size() > 1) button(g, bx - 100, by, 92, 14, Component.translatable("gui.modtek.card.other", way + 1, ways.size()), false, mx, my);
    }

    // ------------------------------------------------------------------ montagem em 3D
    private int viewX1() { return left + w - 156; }

    private int viewY1() { return top + H - 26; }

    private void build(GuiGraphics g, int mx, int my) {
        int x0 = left + 8, y0 = top + PAPER_Y, x1 = viewX1(), y1 = viewY1();
        g.fill(x0, y0, x1, y1, 0xFF0B0F13);
        for (int gx = x0; gx < x1; gx += 12) g.fill(gx, y0, gx + 1, y1, 0x2235D6F0);
        for (int gy = y0; gy < y1; gy += 12) g.fill(x0, gy, x1, gy + 1, 0x2235D6F0);
        g.renderOutline(x0, y0, x1 - x0, y1 - y0, LATAO_SOMBRA);
        playback.tick();
        camera();
        g.enableScissor(x0 + 1, y0 + 1, x1 - 1, y1 - 1);
        SimulationScreen.render3d(g, sim, playback, (x0 + x1) / 2f, (y0 + y1) / 2f + 8, Math.min(x1 - x0, y1 - y0) + 14, yaw, pitch, zoom, 99);
        g.disableScissor();
        SimulationScreen.playControls(g, font, playback, sim, x0, y0, x1, mx, my);
        SimulationScreen.caption(g, font, playback, sim, x0, y0, x1, y1);
        // blocos: quantos voce tem de cada
        int x = x1 + 6, rw = left + w - 8 - x, y = y0;
        GuiFx.fit(g, font, Component.translatable(structure.isEmpty() ? "gui.modtek.card.scene" : "gui.modtek.card.blocks"), x, y, rw, PAPEL);
        List<Map.Entry<Item, Integer>> list = structure.isEmpty() ? sim.materials() : new ArrayList<>(structure.entrySet());
        int fit = (y1 - y - 12) / 20;
        scroll = Mth.clamp(scroll, 0, Math.max(0, list.size() - fit));
        for (int i = scroll; i < Math.min(list.size(), scroll + fit); i++)
            row(g, new ItemStack(list.get(i).getKey()), minecraft.player.getInventory().countItem(list.get(i).getKey()), list.get(i).getValue() * page.quantity, x, y + 12 + (i - scroll) * 20, rw);
        int tx = history.isEmpty() ? left + 8 : left + 68;
        var tip = font.split(Component.translatable(structure.isEmpty() ? "gui.modtek.card.turn" : "gui.modtek.card.oneclick"), left + w - 8 - tx);
        for (int i = 0; i < Math.min(2, tip.size()); i++) g.drawString(font, tip.get(i), tx, top + H - 23 + i * 10, FRACO, false);
    }

    /** Vai ate a peca explicada; com a maquina pronta, da a volta devagar. Para quando o jogador mexe. */
    private void camera() {
        long now = Util.getMillis();
        float dt = Math.min(.1f, (now - lastFrame) / 1000f);
        lastFrame = now;
        if (now - touched < 5_000 || !playback.playing()) return;
        SimPlayback.Step st = playback.step(sim);
        if (st != null) {
            float dx = st.pos().getX() + .5f - sim.size().getX() / 2f, dz = st.pos().getZ() + .5f - sim.size().getZ() / 2f;
            float to = dx * dx + dz * dz < .3f ? yaw : (float) Math.toDegrees(Math.atan2(-dx, dz)) + 30;
            yaw += Mth.wrapDegrees(to - yaw) * Math.min(1, dt * 3);
        } else yaw += dt * 12;
    }

    // ------------------------------------------------------------------ mouse
    @Override
    public boolean mouseClicked(double mx, double my, int b) {
        int x = left, y = top;
        if (over(mx, my, x + w - 20, y + 5, 14, 14)) {
            onClose();
            return true;
        }
        if (sim != null && !ways.isEmpty()) for (int i = 0; i < 2; i++) if (over(mx, my, x + w - (i == 0 ? 154 : 100), y + 5, i == 0 ? 52 : 76, 14)) {
            go(new Page(page.item, page.quantity, i == 1), false);
            return true;
        }
        if (!history.isEmpty() && (b == 1 || over(mx, my, x + 8, y + H - 20, 54, 14))) {
            go(history.pop(), false);
            return true;
        }
        for (Hit h : hits) if (over(mx, my, h.x, h.y, 16, 16) && h.stack.getItem() != page.item) {
            Item i = h.stack.getItem();
            if (!AiRecipes.ways(minecraft.player, i).isEmpty() || !AiRecipes.structure(i).isEmpty()) go(new Page(i, 1, false), true);
            return true;
        }
        if (page.build && sim != null) {
            int cx = left + 11, cy = top + PAPER_Y + 3;
            if (over(mx, my, cx, cy, 14, 12)) playback.toggle();
            else if (over(mx, my, cx + 16, cy, 14, 12)) playback.restart();
            else return super.mouseClicked(mx, my, b);
            click();
            return true;
        }
        Way c = current();
        if (c != null) {
            int by = top + H - 20, bx = left + w - 84, step = c.makes() * (hasShiftDown() ? 8 : 1), made = runs() * c.makes();
            if (over(mx, my, bx, by, 14, 14) || over(mx, my, bx + 62, by, 14, 14)) {
                page = new Page(page.item, Mth.clamp(made + (mx < bx + 20 ? -step : step), c.makes(), 64 * c.makes()), false);
                count();
                click();
                return true;
            }
            if (ways.size() > 1 && over(mx, my, bx - 100, by, 92, 14)) {
                way = (way + 1) % ways.size();
                scroll = 0;
                born = Util.getMillis();
                count();
                click();
                return true;
            }
        }
        return super.mouseClicked(mx, my, b);
    }

    @Override
    public boolean mouseDragged(double mx, double my, int b, double dx, double dy) {
        if (page.build && sim != null && over(mx, my, left + 8, top + PAPER_Y, viewX1() - left - 8, viewY1() - top - PAPER_Y)) {
            yaw += (float) dx;
            pitch = Mth.clamp(pitch + (float) dy, -80, 80);
            touched = Util.getMillis();
            return true;
        }
        return super.mouseDragged(mx, my, b, dx, dy);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double d) {
        if (page.build && mx < viewX1()) {
            zoom = Mth.clamp(zoom + (float) d * .1f, .5f, 3);
            touched = Util.getMillis();
        } else scroll -= (int) Math.signum(d);
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (minecraft.options.keyInventory.matches(key, scan)) {
            onClose();
            return true;
        }
        return super.keyPressed(key, scan, mods);
    }

    /** So para as fotos de conferencia. */
    public void photo(float seconds) {
        playback.seek(seconds);
        born = Util.getMillis() - (long) (seconds * 1000);
    }
}
