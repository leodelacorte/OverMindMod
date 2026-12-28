package com.modtek.surgery.client;

import static com.modtek.datacenter.client.Era3Gui.*;

import com.modtek.ai.AiPersonality;
import com.modtek.ai.builder.AiBlueprintLibrary;
import com.modtek.core.ModItems;
import com.modtek.core.ModNetwork;
import com.modtek.core.client.GuiFrames;
import com.modtek.robotics.AiAndroidEntity;
import com.modtek.robotics.BodyTask;
import com.modtek.robotics.MineJob;
import com.modtek.surgery.BodyMind;
import com.modtek.surgery.RobotBody;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Painel do corpo (tecla N): piloto automatico, copiloto, a base pelo visor e a mochila. */
@OnlyIn(Dist.CLIENT)
public class BodyAiScreen extends Screen {
    private static final int W = 270, H = 200, PILOT = 0, COPILOT = 1, BASE = 2, FORMS = 3, PLAN = 4, BAG = 5, TABS = 6, TAB_W = 40, TAB_STEP = 42;
    /** Metas prontas do painel, em FE/t. */
    private static final int[] AIMS = {1_000, 10_000, 50_000, 1_000_000};
    private static final GuiFrames.Family LOOK = GuiFrames.Family.CLINICA;
    private static int tab;
    /** Uma por {@link com.modtek.surgery.Docking.Mark}, na ordem. */
    private static final ItemStack[] MARKS = {new ItemStack(com.modtek.core.ModBlocks.ARC_REACTOR_CONTROLLER.get()), new ItemStack(com.modtek.core.ModBlocks.CRYSTALLIZER_CONTROLLER.get()),
            new ItemStack(com.modtek.core.ModBlocks.SUPERCRITICAL_CONTROLLER.get()), new ItemStack(com.modtek.core.ModBlocks.ELECTROCHEM_CONTROLLER.get()), new ItemStack(com.modtek.core.ModBlocks.ACCELERATOR_CONTROLLER.get())};

    /** Trabalhos da primeira aba: pacote, valor, nome e icone. */
    private record Job(String op, String arg, String name, ItemStack icon) {}

    private final List<Job> jobs = List.of(
            new Job("task", "HOME", "ai.modtek.task.home", new ItemStack(Items.RED_BED)), new Job("task", "FIGHT", "ai.modtek.task.fight", new ItemStack(Items.IRON_SWORD)),
            new Job("task", "FARM", "ai.modtek.task.farm", new ItemStack(Items.WHEAT)), new Job("task", "FACTORY", "ai.modtek.task.factory", new ItemStack(ModItems.ENGINEERING_WRENCH.get())),
            new Job("mode", "" + AiAndroidEntity.MODE_LUMBER, "gui.modtek.android.mode.5", new ItemStack(Items.IRON_AXE)), new Job("mode", "" + AiAndroidEntity.MODE_SENTINEL, "gui.modtek.android.mode.2", new ItemStack(Items.SHIELD)));
    private CompoundTag data;
    private CompoundTag base, plan;
    private EditBox input;
    private int tick;

    private BodyAiScreen(CompoundTag data) {
        super(Component.translatable("gui.modtek.android.my_body"));
        this.data = data;
    }

    public static void send(String op, String arg) { ModNetwork.CHANNEL.sendToServer(new ModNetwork.BodyAiPacket(op, arg.length() > 200 ? arg.substring(0, 200) : arg)); }

    public static void receive(CompoundTag t) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof BodyAiScreen s) {
            s.data = t;
            if (t.contains("Base")) s.base = t.getCompound("Base");
            if (t.contains("Plan")) s.plan = t.getCompound("Plan");
        } else if (t.getBoolean("Open") && mc.screen == null) mc.setScreen(new BodyAiScreen(t));
    }

    /** Aba certa (fotos de conferencia). */
    public void show(int t) {
        tab = t;
        base = null;
        init();
        if (t == BASE) send("base", "");
        if (t == PLAN) send("plan", "");
    }

    private int x0() { return (width - W) / 2; }
    private int y0() { return (height - H) / 2; }

    @Override
    public boolean isPauseScreen() { return false; }

    @Override
    protected void init() {
        clearWidgets();
        String had = input == null ? "" : input.getValue();
        input = new EditBox(font, x0() + 12, y0() + 97, W - 24, 12, Component.empty());
        input.setMaxLength(120);
        input.setBordered(false);
        input.setHint(Component.translatable("gui.modtek.mind.type"));
        input.setValue(had);
        input.setVisible(tab == COPILOT);
        addRenderableWidget(input);
        if (tab == COPILOT) setInitialFocus(input);
    }

    @Override
    public void tick() {
        input.tick();
        if (minecraft.player == null || !PlayerBodyClientCache.isSynthetic(minecraft.player.getUUID()) || minecraft.player.isSpectator()) {      // a IA assumiu
            onClose();
            return;
        }
        if (++tick % 20 == 0) send(tab == BASE && tick % 40 == 0 ? "base" : tab == PLAN ? "plan" : "view", "");
        if (tab == BASE && base == null && tick % 5 == 1) send("base", "");
    }

    // ------------------------------------------------------------------ desenho
    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        renderBackground(g);
        int x = x0(), y = y0();
        AiPersonality chip = AiPersonality.byId(data.getString("Chip"));
        panel(g, x, y, W, H, LOOK);
        text(g, font, Component.literal(data.getString("Name") + " v" + data.getInt("Version") + ".0 · ").append(chip.title()).append(" · ").append(Component.translatable("gui.modtek.android.level", AiAndroidEntity.levelOf(data.getInt("Xp")))), x + 10, y + 8, chip.color, .75f);
        int pct = RobotBody.percent(data.getInt("Fe"), Math.max(1, data.getInt("Cap")));
        text(g, font, Component.literal(RigHud.fe(data.getInt("Fe")) + " FE"), x + W - 88, y + 8, TEXTO, .6f);
        hbar(g, x + W - 50, y + 8, 40, 5, pct / 100f, pct < 15 ? VERMELHO : CIANO);
        for (int i = 0; i < TABS; i++) {
            int bx = x + 10 + i * TAB_STEP;
            button(g, bx, y + 18, TAB_W, 13, i == tab, in(mx, my, bx, y + 18, TAB_W, 13), chip.color);
            Component name = Component.translatable("gui.modtek.mind.tab." + i);
            centered(g, font, name, bx + TAB_W / 2, y + 22, TEXTO, Math.min(.7f, (TAB_W - 4f) / font.width(name)));
        }
        Component tip = switch (tab) {
            case PILOT -> pilot(g, x, y, mx, my, chip.color);
            case COPILOT -> copilot(g, x, y, mx, my, chip);
            case BASE -> base(g, x, y, mx, my, chip.color);
            case FORMS -> forms(g, x, y, mx, my, chip.color);
            case PLAN -> plan(g, x, y, mx, my, chip.color);
            default -> null;
        };
        Component side = marks(g, x - 26, y + 34, mx, my);
        if (side != null) tip = side;
        super.render(g, mx, my, pt);
        if (tip != null) g.renderComponentTooltip(font, List.of(tip), mx, my);
    }

    /** Do lado de fora: o que a base empresta e as marcas que as usinas deixaram. */
    private Component marks(GuiGraphics g, int x, int y, int mx, int my) {
        var r = com.modtek.surgery.Rig.of(minecraft.player);
        Component tip = null;
        for (int i = 0; i <= com.modtek.surgery.Docking.Mark.values().length; i++) {
            var m = i == 0 ? null : com.modtek.surgery.Docking.Mark.values()[i - 1];
            int by = y + i * 24, c = m == null ? 0x7CE0A0 : m.color;
            boolean on = m == null ? r.extra() > 0 : r.has(m), over = in(mx, my, x, by, 22, 22);
            g.fill(x, by, x + 22, by + 22, over ? 0xFF16303A : 0xFF0A141C);
            g.renderOutline(x, by, 22, 22, on ? 0xFF000000 | c : 0xFF2A343E);
            if (m == null) centered(g, font, Component.literal("+" + r.extra()), x + 11, by + 8, on ? 0xFF000000 | c : FRACO, .8f);
            else {
                g.renderItem(MARKS[i - 1], x + 3, by + 3);
                if (!on) g.fill(RenderType.guiGhostRecipeOverlay(), x + 1, by + 1, x + 21, by + 21, 0xC0101820);
            }
            if (over) tip = m == null ? Component.translatable(on ? "gui.modtek.mind.lent" : "gui.modtek.mind.not_lent", r.extra())
                    : Component.translatable(on ? "gui.modtek.mark.has" : "gui.modtek.mark.how", Component.translatable("gui.modtek.mark." + m.id()), Component.translatable("gui.modtek.mark." + m.id() + ".tip"));
        }
        return tip;
    }

    private void label(GuiGraphics g, String key, int x, int y) { put(g, Component.translatable("gui.modtek.mind." + key), x, y, W - 20, FRACO); }

    /** Letra do painel: a maior que cabe, ate .75. */
    private void put(GuiGraphics g, Component t, int x, int y, int maxW, int color) { text(g, font, t, x, y, color, Math.min(.75f, maxW / (float) Math.max(1, font.width(t)))); }

    private Component pilot(GuiGraphics g, int x, int y, int mx, int my, int c) {
        Component tip = null;
        label(g, "pilot", x + 10, y + 36);
        for (int i = 0; i < jobs.size(); i++) {
            int bx = x + 10 + i % 3 * 84, by = y + 43 + i / 3 * 21;
            Job j = jobs.get(i);
            boolean ok = i != 0 || data.getBoolean("Home"), over = in(mx, my, bx, by, 82, 19);
            button(g, bx, by, 82, 19, false, ok && over, c);
            g.renderItem(j.icon, bx + 2, by + 1);
            put(g, Component.translatable(j.name), bx + 21, by + 7, 58, ok ? TEXTO : FRACO);
            if (over) tip = Component.translatable(ok ? "gui.modtek.mind.job." + i : "ai.modtek.task.no_home");
        }
        label(g, "mine", x + 10, y + 89);
        MineJob.Ore[] ores = MineJob.Ore.values();
        for (int i = 0; i < ores.length; i++) {
            int bx = x + 10 + i * 21, by = y + 96;
            boolean ok = minecraft.level.dimension().equals(ores[i].dimension) && data.getInt("Version") >= ores[i].version, over = in(mx, my, bx, by, 19, 19);
            button(g, bx, by, 19, 19, false, ok && over, c);
            g.renderItem(ores[i].icon(), bx + 1, by + 1);
            if (!ok) g.fill(RenderType.guiGhostRecipeOverlay(), bx + 1, by + 1, bx + 18, by + 18, 0xB0101820);
            if (over) tip = Component.translatable("gui.modtek.android.mine_tip", ores[i].amount, ores[i].label());
        }
        label(g, "build", x + 10, y + 120);
        List<AiBlueprintLibrary.Blueprint> plans = AiBlueprintLibrary.all();
        for (int i = 0; i < plans.size(); i++) {
            int bx = x + 10 + i % 2 * 126, by = y + 127 + i / 2 * 14;
            var bp = plans.get(i);
            boolean ok = data.getInt("Version") >= bp.minAiVersion(), over = in(mx, my, bx, by, 124, 12);
            button(g, bx, by, 124, 12, false, ok && over, c);
            put(g, bp.displayName(), bx + 5, by + 3, 115, ok ? TEXTO : FRACO);
            if (over) tip = Component.translatable(ok ? "gui.modtek.mind.build_tip" : "gui.modtek.mind.build_low", bp.sizeLabel(), bp.minAiVersion());
        }
        label(g, "shift", x + 10, y + H - 14);
        return tip;
    }

    private Component copilot(GuiGraphics g, int x, int y, int mx, int my, AiPersonality chip) {
        Component tip = null;
        screen(g, x + 10, y + 35, W - 20, 57);
        List<FormattedCharSequence> lines = new ArrayList<>();
        List<Integer> colors = new ArrayList<>();
        for (BodyVoice.Said s : BodyVoice.log()) for (FormattedCharSequence l : font.split(Component.literal(s.kind() < 0 ? "> " + s.text().getString() : s.text().getString()), (int) ((W - 30) / .75f))) {
            lines.add(l);
            colors.add(s.kind() < 0 ? FRACO : s.kind() == BodyMind.WARN ? AMBAR : chip.color);
        }
        if (lines.isEmpty()) for (FormattedCharSequence l : font.split(Component.translatable("ai.modtek.copilot.help"), (int) ((W - 30) / .75f))) {
            lines.add(l);
            colors.add(FRACO);
        }
        int from = Math.max(0, lines.size() - 6);
        for (int i = from; i < lines.size(); i++) {
            g.pose().pushPose();
            g.pose().translate(x + 14, y + 39 + (i - from) * 8.4f, 0);
            g.pose().scale(.75f, .75f, 1);
            g.drawString(font, lines.get(i), 0, 0, colors.get(i), false);
            g.pose().popPose();
        }
        g.fill(x + 10, y + 94, x + W - 10, y + 107, 0xFF0C1620);
        g.fill(x + 10, y + 106, x + W - 10, y + 107, chip.color);

        boolean offer = data.contains("Offer"), quiet = mind().getBoolean("Quiet"), slow = mind().getBoolean("NoReflex");
        button(g, x + 10, y + 111, 122, 14, offer, offer && in(mx, my, x + 10, y + 111, 122, 14), VERDE);
        Component what = offer ? Component.translatable("gui.modtek.mind.accept", Component.Serializer.fromJson(data.getString("Offer"))) : Component.translatable("gui.modtek.mind.idea");
        put(g, what, x + 15, y + 115, 112, offer ? TEXTO : CIANO_CLARO);
        toggle(g, x + 136, y + 111, "voice", !quiet, mx, my);
        toggle(g, x + 199, y + 111, "reflex", !slow, mx, my);

        label(g, "reflexes", x + 10, y + 130);
        int[] wait = data.getIntArray("Reflex");
        for (BodyMind.Reflex r : BodyMind.Reflex.values()) {
            int ry = y + 137 + r.ordinal() * 13, w = r.ordinal() < wait.length ? wait[r.ordinal()] : -1;
            boolean knows = data.getInt("Version") >= r.version;
            g.fill(x + 10, ry, x + 132, ry + 11, 0x60101820);
            g.fill(x + 10, ry, x + 12, ry + 11, w < 0 ? 0xFF3A4450 : w == 0 ? VERDE : AMBAR);
            put(g, Component.literal("v" + r.version), x + 15, ry + 3, 14, knows ? chip.color : FRACO);
            put(g, Component.translatable("ai.modtek.reflex." + r.id()), x + 29, ry + 3, 76, knows ? TEXTO : FRACO);
            if (w > 0) {
                Component left = Component.literal(w >= 1200 ? w / 1200 + " min" : w / 20 + 1 + " s");
                put(g, left, x + 129 - Math.round(font.width(left) * .75f), ry + 3, 40, AMBAR);
            }
            if (in(mx, my, x + 10, ry, 122, 11)) tip = Component.translatable("ai.modtek.reflex." + r.id() + ".tip");
        }
        label(g, "learned", x + 138, y + 130);
        List<Object[]> known = new ArrayList<>();
        CompoundTag foes = mind().getCompound("Foes"), ores = mind().getCompound("Ores");
        for (String k : foes.getAllKeys()) known.add(new Object[]{BodyMind.foeName(k), foes.getInt(k), BodyMind.foeLevel(foes.getInt(k)), VERMELHO});
        for (MineJob.Ore o : MineJob.Ore.values()) if (ores.getInt(o.name()) > 0) known.add(new Object[]{o.label(), ores.getInt(o.name()), BodyMind.oreLevel(ores.getInt(o.name())), CIANO});
        known.sort(Comparator.comparingInt((Object[] o) -> (int) o[1]).reversed());
        for (int i = 0; i < Math.min(4, known.size()); i++) {
            int ry = y + 137 + i * 13;
            Object[] k = known.get(i);
            g.fill(x + 138, ry, x + W - 10, ry + 11, 0x60101820);
            put(g, Component.literal("").append((Component) k[0]).append(" " + k[1]), x + 141, ry + 3, 88, TEXTO);
            for (int s = 0; s < 5; s++) g.fill(x + W - 38 + s * 5, ry + 4, x + W - 34 + s * 5, ry + 7, s < (int) k[2] ? (int) k[3] : 0xFF2A343E);
        }
        if (known.isEmpty()) label(g, "nothing", x + 138, y + 140);
        if (in(mx, my, x + 138, y + 137, 122, 52)) tip = Component.translatable("gui.modtek.mind.learned_tip");
        return tip;
    }

    private CompoundTag mind() { return data.getCompound("Mind"); }

    private void toggle(GuiGraphics g, int x, int y, String key, boolean on, int mx, int my) {
        button(g, x, y, 61, 14, on, in(mx, my, x, y, 61, 14), VERDE);
        centered(g, font, Component.translatable("gui.modtek.mind." + key + (on ? ".on" : ".off")), x + 30, y + 4, on ? TEXTO : FRACO, .7f);
    }

    private Component base(GuiGraphics g, int x, int y, int mx, int my, int c) {
        if (base == null || !base.contains("Net")) {
            g.pose().pushPose();
            g.pose().translate(x + 14, y + 60, 0);
            g.pose().scale(.75f, .75f, 1);
            g.drawWordWrap(font, Component.translatable(base == null ? "gui.modtek.mind.searching" : "ai.modtek.base.no_signal"), 0, 0, (int) ((W - 28) / .75f), base == null ? FRACO : AMBAR);
            g.pose().popPose();
            return null;
        }
        Component tip = null;
        text(g, font, Component.literal(base.getString("Net")), x + 10, y + 37, c, .7f);
        long gen = base.getLong("Gen");
        int draw = base.getInt("Draw"), temp = base.getInt("Temp");
        put(g, Component.translatable("gui.modtek.mind.base_line", gen, draw, temp), x + 10, y + 46, W - 20, gen < draw || temp >= 80 ? AMBAR : TEXTO);
        label(g, "plants", x + 10, y + 56);
        ListTag plants = base.getList("Plants", Tag.TAG_COMPOUND);
        for (int i = 0; i < Math.min(9, plants.size()); i++) {
            CompoundTag p = plants.getCompound(i);
            int ry = y + 63 + i * 14;
            boolean on = p.getBoolean("On"), can = p.getBoolean("Can") && base.getBoolean("Mine");
            g.fill(x + 10, ry, x + 118, ry + 12, 0x60101820);
            String name = Component.Serializer.fromJson(p.getString("Name")).getString();
            if (font.width(name) > 90) name = font.plainSubstrByWidth(name, 84).stripTrailing() + "…";
            put(g, Component.literal(name), x + 13, ry + 3, 68, TEXTO);
            button(g, x + 84, ry + 1, 33, 10, on, can && in(mx, my, x + 84, ry + 1, 33, 10), on ? VERDE : VERMELHO);
            centered(g, font, on ? Component.literal(p.getInt("Out") + "") : Component.translatable("gui.modtek.mind.off"), x + 100, ry + 3, can ? TEXTO : FRACO, .65f);
            if (in(mx, my, x + 10, ry, 108, 12)) tip = Component.translatable(can ? "gui.modtek.mind.plant_tip" : "gui.modtek.mind.plant_no", p.getInt("Out"));
        }
        if (plants.isEmpty()) label(g, "no_plants", x + 10, y + 66);
        label(g, base.getInt("Docks") == 0 ? "no_dock" : "stock", x + 124, y + 56);
        ListTag items = base.getList("Items", Tag.TAG_COMPOUND);
        for (int i = 0; i < Math.min(42, items.size()); i++) {
            CompoundTag t = items.getCompound(i);
            int bx = x + 124 + i % 7 * 19, by = y + 63 + i / 7 * 20;
            boolean over = in(mx, my, bx, by, 18, 19);
            button(g, bx, by, 18, 19, false, over, c);
            ItemStack s = stack(t);
            g.renderItem(s, bx + 1, by + 1);
            int n = t.getInt("N");
            g.pose().pushPose();
            g.pose().translate(0, 0, 200);
            Component count = Component.literal(n >= 1000 ? n / 1000 + "k" : "" + n);
            text(g, font, count, bx + 17 - Math.round(font.width(count) * .55f), by + 13, TEXTO, .55f);
            g.pose().popPose();
            if (over) tip = Component.translatable("gui.modtek.mind.fetch_tip", s.getHoverName(), Math.min(n, s.getMaxStackSize()));
        }
        return tip;
    }

    // ------------------------------------------------------------------ formas, enxame, reserva e metal
    private Component forms(GuiGraphics g, int x, int y, int mx, int my, int c) {
        Component tip = null;
        label(g, "metal", x + 10, y + 36);
        float metal = data.getInt("Metal") / 1000f;
        boolean off = data.getBoolean("SkinOff");
        var kind = com.modtek.sovereign.energy.ForgedMetal.of(com.modtek.surgery.BodyArmor.part(minecraft.player, net.minecraft.world.entity.EquipmentSlot.CHEST));
        hbar(g, x + 10, y + 44, 140, 9, metal, metal < .2f ? VERMELHO : 0xFF000000 | kind.ramp()[1]);
        put(g, Component.literal(Math.round(metal * 100) + "%"), x + 72, y + 46, 30, 0xFF10161E);
        button(g, x + 156, y + 41, 104, 15, !off, in(mx, my, x + 156, y + 41, 104, 15), c);
        centered(g, font, Component.translatable(off ? "gui.modtek.mind.skin.off" : "gui.modtek.mind.skin.on"), x + 208, y + 46, TEXTO, .7f);
        if (in(mx, my, x + 10, y + 41, 142, 15)) tip = Component.translatable("gui.modtek.mind.metal_tip");
        if (in(mx, my, x + 156, y + 41, 104, 15)) tip = Component.translatable("gui.modtek.mind.skin_tip", Math.round(com.modtek.surgery.SkinLayer.FORM * com.modtek.sovereign.energy.MetalCosts.SCALE / 10));

        label(g, "forms", x + 10, y + 62);
        int[] wait = data.getIntArray("Forms");
        for (var f : com.modtek.surgery.BodyForms.Form.values()) {
            int bx = x + 10 + f.ordinal() * 126, by = y + 69, w = f.ordinal() < wait.length ? wait[f.ordinal()] : 0, tint = f.ordinal() == 0 ? c : 0xFF9A6BFF;
            boolean knows = data.getInt("Version") >= f.version && data.getInt("Core") >= f.core, now = w < 0;
            boolean pays = data.getInt("Fe") >= f.fe && data.getInt("Metal") >= f.metal, over = in(mx, my, bx, by, 124, 44);
            button(g, bx, by, 124, 44, now, over && knows, tint);
            put(g, Component.translatable("gui.modtek.form." + f.id()), bx + 6, by + 5, 110, knows ? tint : FRACO);
            put(g, Component.translatable("gui.modtek.mind.cost", RigHud.fe(f.fe), f.metal / 10), bx + 6, by + 16, 112, pays ? TEXTO : AMBAR);
            Component state = now ? Component.translatable("gui.modtek.mind.form_on", -w / 20) : !knows ? Component.translatable("gui.modtek.mind.form_low", f.version, Component.translatable("gui.modtek.rig.core." + f.core))
                    : w > 0 ? Component.translatable("gui.modtek.mind.form_wait", w / 1200, w / 20 % 60) : Component.translatable(pays ? "gui.modtek.mind.form_ready" : "gui.modtek.mind.form_poor");
            put(g, state, bx + 6, by + 30, 112, now || knows && w == 0 && pays ? VERDE : w > 0 ? AMBAR : FRACO);
            if (over) tip = Component.translatable("gui.modtek.form." + f.id() + ".tip", f.ticks / 20);
        }

        label(g, "swarm", x + 10, y + 119);
        int in = data.getInt("Swarm"), free = data.getInt("Free");
        for (int i = 0; i < com.modtek.surgery.Swarm.MAX; i++) {
            int bx = x + 10 + i * 20;
            g.fill(bx, y + 126, bx + 18, y + 144, 0x60101820);
            if (i >= in) g.setColor(1, 1, 1, i < in + free ? .55f : .18f);
            g.renderItem(new ItemStack(ModItems.ANDROID_CHASSIS.get()), bx + 1, y + 127);
            g.setColor(1, 1, 1, 1);
            if (i < in) g.fill(bx, y + 143, bx + 18, y + 144, VERDE);
        }
        String[] acts = {"call", "attack", "off"};
        for (int i = 0; i < 3; i++) {
            int bx = x + 74 + i * 63;
            boolean can = i == 0 ? free > 0 && in < com.modtek.surgery.Swarm.MAX && data.getInt("Version") >= com.modtek.surgery.Swarm.VERSION : in > 0, over = in(mx, my, bx, y + 127, 60, 15);
            button(g, bx, y + 127, 60, 15, false, can && over, i == 1 ? VERMELHO : c);
            centered(g, font, Component.translatable("gui.modtek.mind.swarm." + acts[i]), bx + 30, y + 132, can ? TEXTO : FRACO, .7f);
            if (over) tip = Component.translatable("gui.modtek.mind.swarm." + acts[i] + ".tip", com.modtek.surgery.Swarm.VERSION);
        }

        label(g, "reserve", x + 10, y + 151);
        CompoundTag r = data.getCompound("Reserve");
        boolean has = !r.isEmpty(), ready = has && r.getInt("Fe") >= com.modtek.surgery.Reserve.FE;
        g.fill(x + 10, y + 158, x + 180, y + 176, 0x60101820);
        g.fill(x + 10, y + 158, x + 12, y + 176, ready ? VERDE : has ? AMBAR : 0xFF3A4450);
        int far = data.getInt("ReserveDist");
        Component line = !has ? Component.translatable("gui.modtek.mind.reserve.none") : far < 0 ? Component.translatable("gui.modtek.mind.reserve.world", r.getString("Name"), RigHud.fe(r.getInt("Fe")))
                : Component.translatable("gui.modtek.mind.reserve.line", r.getString("Name"), RigHud.fe(r.getInt("Fe")), far);
        put(g, line, x + 16, y + 164, 160, has ? TEXTO : FRACO);
        button(g, x + 184, y + 158, 76, 18, false, in(mx, my, x + 184, y + 158, 76, 18), c);
        centered(g, font, Component.translatable("gui.modtek.mind.reserve.set"), x + 222, y + 164, TEXTO, .7f);
        if (in(mx, my, x + 10, y + 158, 250, 18)) tip = Component.translatable("gui.modtek.mind.reserve.tip", com.modtek.surgery.Reserve.FE / 1000);
        label(g, "form_key", x + 10, y + H - 14);
        return tip;
    }

    // ------------------------------------------------------------------ metas, previsao e lembrancas
    private void lines(GuiGraphics g, ListTag l, int x, int y, int w, int max, int color) {
        int n = 0;
        for (Tag t : l) for (FormattedCharSequence s : font.split(Component.Serializer.fromJson(t.getAsString()), (int) (w / .7f))) {
            if (n >= max) return;
            g.pose().pushPose();
            g.pose().translate(x, y + n++ * 8f, 0);
            g.pose().scale(.7f, .7f, 1);
            g.drawString(font, s, 0, 0, color, false);
            g.pose().popPose();
        }
    }

    private Component plan(GuiGraphics g, int x, int y, int mx, int my, int c) {
        Component tip = null;
        if (plan == null || !plan.contains("Version")) {
            ListTag l = new ListTag();
            l.add(net.minecraft.nbt.StringTag.valueOf(Component.Serializer.toJson(Component.translatable(plan == null ? "gui.modtek.mind.searching" : "ai.modtek.base.no_signal"))));
            lines(g, l, x + 14, y + 60, W - 28, 4, plan == null ? FRACO : AMBAR);
            return null;
        }
        int v = plan.getInt("Version");
        CompoundTag goal = plan.getCompound("Goal");
        label(g, v < 4 ? "goal_low" : goal.isEmpty() ? "goal_pick" : "goal", x + 10, y + 36);
        if (goal.isEmpty()) {
            for (int i = 0; i < AIMS.length; i++) {
                int bx = x + 10 + i * 63;
                button(g, bx, y + 44, 61, 16, false, v >= 4 && in(mx, my, bx, y + 44, 61, 16), c);
                centered(g, font, Component.literal(RigHud.fe(AIMS[i]) + " FE/t"), bx + 30, y + 49, v >= 4 ? TEXTO : FRACO, .7f);
            }
            label(g, "goal_talk", x + 10, y + 66);
        } else {
            ListTag steps = goal.getList("Steps", Tag.TAG_COMPOUND);
            put(g, Component.Serializer.fromJson(goal.getString("Title")), x + 10, y + 45, W - 80, c);
            button(g, x + W - 62, y + 42, 52, 12, false, in(mx, my, x + W - 62, y + 42, 52, 12), VERMELHO);
            centered(g, font, Component.translatable("gui.modtek.mind.goal_drop"), x + W - 36, y + 45, TEXTO, .65f);
            boolean next = true;
            int skip = 0;                                                                          // sempre cabe a etapa de agora
            while (steps.size() - skip > 6 && steps.getCompound(skip).getBoolean("Done")) skip++;
            for (int i = 0; i < Math.min(6, steps.size() - skip); i++) {
                CompoundTag s = steps.getCompound(skip + i);
                boolean done = s.getBoolean("Done"), now = !done && next;
                next &= done;
                int ry = y + 56 + i * 10;
                g.fill(x + 10, ry, x + 16, ry + 6, done ? VERDE : now ? AMBAR : 0xFF2A343E);
                put(g, Component.Serializer.fromJson(s.getString("Text")), x + 20, ry, W - 32, done ? VERDE : now ? TEXTO : FRACO);
            }
        }
        label(g, v < 4 ? "soon_low" : "soon", x + 10, y + 118);
        ListTag soon = plan.getList("Soon", Tag.TAG_STRING), past = plan.getList("Past", Tag.TAG_STRING);
        if (soon.isEmpty() && v >= 4) label(g, "soon_none", x + 10, y + 127);
        lines(g, soon, x + 10, y + 127, 120, 8, AMBAR);
        label(g, v < 2 ? "past_low" : "past", x + 138, y + 118);
        lines(g, past, x + 138, y + 127, 124, 8, TEXTO);
        return tip;
    }

    private static ItemStack stack(CompoundTag t) { return new ItemStack(BuiltInRegistries.ITEM.get(new ResourceLocation(t.getString("Id")))); }

    // ------------------------------------------------------------------ cliques
    @Override
    public boolean mouseClicked(double mxd, double myd, int b) {
        if (b == 0 && click((int) mxd, (int) myd)) {
            minecraft.getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK, 1));
            return true;
        }
        return super.mouseClicked(mxd, myd, b);
    }

    private boolean click(int mx, int my) {
        int x = x0(), y = y0();
        for (int i = 0; i < TABS; i++) if (in(mx, my, x + 10 + i * TAB_STEP, y + 18, TAB_W, 13)) {
            if (i == BAG) {
                onClose();
                ModNetwork.CHANNEL.sendToServer(new ModNetwork.OpenBodyPacket());
            } else show(i);
            return true;
        }
        if (tab == PILOT) {
            for (int i = 0; i < jobs.size(); i++) if (in(mx, my, x + 10 + i % 3 * 84, y + 43 + i / 3 * 21, 82, 19)) return go(jobs.get(i).op, jobs.get(i).arg);
            for (int i = 0; i < MineJob.Ore.values().length; i++) if (in(mx, my, x + 10 + i * 21, y + 96, 19, 19)) return go("mine", MineJob.Ore.values()[i].name());
            for (int i = 0; i < AiBlueprintLibrary.all().size(); i++) if (in(mx, my, x + 10 + i % 2 * 126, y + 127 + i / 2 * 14, 124, 12)) return go("build", AiBlueprintLibrary.all().get(i).id());
        } else if (tab == COPILOT) {
            if (in(mx, my, x + 10, y + 111, 122, 14)) {
                if (data.contains("Offer")) return go("accept", "");
                send("say", "ideia");
                return true;
            }
            if (in(mx, my, x + 136, y + 111, 61, 14)) return go("quiet", "");
            if (in(mx, my, x + 199, y + 111, 61, 14)) return go("reflex", "");
        } else if (tab == FORMS) {
            if (in(mx, my, x + 156, y + 41, 104, 15)) return go("skin", "");
            for (var f : com.modtek.surgery.BodyForms.Form.values()) if (in(mx, my, x + 10 + f.ordinal() * 126, y + 69, 124, 44)) return go("form", f.name());
            String[] acts = {"call", "attack", "off"};
            for (int i = 0; i < 3; i++) if (in(mx, my, x + 74 + i * 63, y + 127, 60, 15)) return go("swarm", acts[i]);
            if (in(mx, my, x + 184, y + 158, 76, 18)) return go("reserve", "");
        } else if (tab == PLAN && plan != null && plan.getInt("Version") >= 4) {
            if (!plan.contains("Goal")) {
                for (int i = 0; i < AIMS.length; i++) if (in(mx, my, x + 10 + i * 63, y + 44, 61, 16)) return go("goal", "" + AIMS[i]);
            } else if (in(mx, my, x + W - 62, y + 42, 52, 12)) return go("goal", "0");
        } else if (tab == BASE && base != null) {
            ListTag plants = base.getList("Plants", Tag.TAG_COMPOUND), items = base.getList("Items", Tag.TAG_COMPOUND);
            for (int i = 0; i < Math.min(9, plants.size()); i++) if (in(mx, my, x + 84, y + 64 + i * 14, 33, 10)) return go("plant", "" + plants.getCompound(i).getLong("Pos"));
            for (int i = 0; i < Math.min(42, items.size()); i++) if (in(mx, my, x + 124 + i % 7 * 19, y + 63 + i / 7 * 20, 18, 19))
                return go("fetch", (hasShiftDown() ? 1 : 64) + " " + items.getCompound(i).getString("Id"));
        }
        return false;
    }

    private static boolean go(String op, String arg) {
        send(op, arg);
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (tab == COPILOT && (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER)) {
            String s = input.getValue().trim();
            if (!s.isEmpty()) {
                BodyVoice.mine(s);
                send("say", s);
                input.setValue("");
            }
            return true;
        }
        if (tab != COPILOT && com.modtek.sovereign.client.ModKeybinds.BODY_PANEL.matches(key, scan)) {
            onClose();
            return true;
        }
        return super.keyPressed(key, scan, mods);
    }
}
