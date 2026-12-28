package com.modtek.robotics.client;

import static com.modtek.datacenter.client.Era3Gui.*;

import com.modtek.ai.AiSiteDesign;
import com.modtek.core.ModNetwork;
import com.modtek.robotics.AiAndroidEntity;
import com.modtek.robotics.AndroidSkinStationBlockEntity;
import com.modtek.robotics.MetalRepair;
import com.modtek.robotics.RobotTraits;
import com.modtek.sovereign.client.MetalPaint;
import com.modtek.sovereign.energy.ForgedMetal;
import com.modtek.sovereign.item.SovereignArmorItem;
import com.modtek.sovereign.item.SovereignDamage;
import com.modtek.surgery.PlayerBodyState;
import com.modtek.surgery.Rig;
import com.modtek.surgery.RigWork;
import com.modtek.surgery.client.PlayerBodyClientCache;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import javax.annotation.Nullable;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Tela da Estacao de Skin. Aba Skin: qualquer PNG de skin de Minecraft da pasta modtek_skins (ou solto em cima da janela).
 * Aba Pintura: cores das pecas roboticas, silhueta e presets. O corpo aparece em 3D e gira com o mouse.
 */
@OnlyIn(Dist.CLIENT)
public class AndroidSkinScreen extends Screen {
    private static final int W = 300, H = 198, RX = 116, RW = 174, TOP = 40, ROWS = 7, ROW = 13;
    private static final String[] STYLES = {"default", "tactical", "sleek", "stealth"};
    private static final String[] PRESET_NAMES = {"Helium", "Carbon", "Cyber", "Medic"};
    private static final int[][] PRESETS = {
            {0xFF262D38, 0xFF3E4858, 0xFF35D6F0, 0xFFAFF4FF, 0},
            {0xFF1A1E24, 0xFF303640, 0xFFFFB347, 0xFFFFE09A, 1},
            {0xFF141024, 0xFF2C2048, 0xFFFF3E9D, 0xFF44F2FF, 2},
            {0xFFE4E8EC, 0xFF2B6CB0, 0xFF4CE09B, 0xFFB8FFE0, 3},
    };
    private static final int[][] CUSTOM_SLOTS = {PRESETS[0].clone(), PRESETS[1].clone(), PRESETS[2].clone()};
    private static boolean presetsLoaded;

    private final AndroidSkinStationBlockEntity station;
    /** Corpo, armadura, nucleo, visor e silhueta. */
    private final int[] look;
    private String tex;
    /** Skin escolhida agora; null = a que o corpo ja tinha. */
    @Nullable
    private BodySkins.Picked picked;
    @Nullable
    private Path pickedFile;
    private List<Path> files = List.of();
    private final Map<Path, BodySkins.Picked> thumbs = new HashMap<>();
    private int scroll, selectedPart, tick;
    private boolean painting, robot, metal, modules, saveSlotMode, targetSelf;
    private RobotTraits bot;
    /** Estrago mostrado so na previa. */
    private int wear;
    private float turn = 25;
    private boolean dragging;
    private Component note = Component.empty();
    private boolean bad;

    private AndroidSkinScreen(AndroidSkinStationBlockEntity station, PlayerBodyState.Skin s, boolean self) {
        super(Component.translatable("block.modtek.android_skin_station"));
        loadPresets();
        this.station = station;
        look = new int[]{s.body(), s.trim(), s.primary(), s.accent(), Math.floorMod(s.style(), 4)};
        tex = s.tex();
        bot = s.bot();
        targetSelf = self;
        station.findLinks();
    }

    public static void open(AndroidSkinStationBlockEntity be) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return;
        var mine = PlayerBodyClientCache.get(mc.player.getUUID());
        PlayerBodyState.Skin s = PlayerBodyState.DEFAULT_SKIN;
        if (mine != null) s = mine.skin();                                                       // esta dentro do corpo: muda este
        else {
            AiAndroidEntity b = mc.level.getEntitiesOfClass(AiAndroidEntity.class, new AABB(be.getBlockPos()).inflate(8), x -> x.isAlive() && x.isOwner(mc.player))
                    .stream().min(Comparator.comparingDouble(x -> x.distanceToSqr(be.stand()))).orElse(null);
            if (b != null) s = new PlayerBodyState.Skin(b.bodyColor(), b.trimColor(), b.primaryColor(), b.accentColor(), b.skinStyle(), b.skinId(), b.traits());
            else if (be.table() != null && be.table().hasChassis()) s = be.table().look();
        }
        AndroidSkinScreen screen = new AndroidSkinScreen(be, s, mine != null);
        if (meltable(mc.player.getMainHandItem())) screen.onMetal();                             // metal na mao: abre direto no tanque
        mc.setScreen(screen);
    }

    @Override
    protected void init() { files = BodySkins.files(); }

    @Override
    public void tick() {
        if (++tick % 40 == 0) files = BodySkins.files();                                         // um arquivo novo na pasta aparece sozinho
        crucible.tick(station);
    }

    @Override
    public boolean isPauseScreen() { return false; }

    private int x0() { return (width - W) / 2; }
    private int y0() { return (height - H) / 2; }

    private void say(String key, boolean bad, Object... args) {
        note = Component.translatable("gui.modtek.skin." + key, args);
        this.bad = bad;
    }

    // ------------------------------------------------------------------ desenho
    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float pt) {
        renderBackground(g);
        int x = x0(), y = y0(), rx = x + RX;
        panel(g, x, y, W, H, com.modtek.core.client.GuiFrames.Family.CLINICA);
        text(g, font, title, x + 10, y + 7, TEXTO, .75f);
        boolean table = station.table() != null, cryo = station.cryo() != null;
        light(g, rx + 52, y + 7, table, "table");
        light(g, rx + 113, y + 7, cryo, "cryo");

        if (metal) {
            tabs(g, rx, y + 20, 3, mouseX, mouseY);
            metalTab(g, rx, y + TOP, pt, mouseX, mouseY);
            return;
        }
        screen(g, x + 10, y + 20, 96, 150);
        preview(g, x + 58, y + 158, pt);
        centered(g, font, tex.isEmpty() ? Component.translatable("gui.modtek.skin.style." + STYLES[look[4]]) : Component.translatable(com.modtek.robotics.BodySkin.slim(tex) ? "gui.modtek.skin.slim" : "gui.modtek.skin.wide"),
                x + 58, y + 162, FRACO, .5f);

        tabs(g, rx, y + 20, modules ? 4 : robot ? 2 : painting ? 1 : 0, mouseX, mouseY);
        if (modules) {
            modulesTab(g, rx, y + TOP, mouseX, mouseY);
            return;
        }
        if (robot) robotTab(g, rx, y + TOP, mouseX, mouseY);
        else if (painting) paintTab(g, rx, y + TOP, mouseX, mouseY);
        else skinTab(g, rx, y + TOP, mouseX, mouseY);

        int by = y + H - 24;
        button(g, x + 10, by, 96, 16, targetSelf, in(mouseX, mouseY, x + 10, by, 96, 16), CIANO);
        centered(g, font, Component.translatable(targetSelf ? "text.modtek.android_skin_screen.6" : "text.modtek.android_skin_screen.7"), x + 58, by + 5, TEXTO, .55f);
        button(g, rx, by, RW, 16, true, in(mouseX, mouseY, rx, by, RW, 16), VERDE);
        centered(g, font, Component.translatable(targetSelf ? "text.modtek.android_skin_screen.8" : "text.modtek.android_skin_screen.9"), rx + RW / 2, by + 4, TEXTO, .65f);
    }

    /** Luz de ligacao com a maca e com a camara. */
    private void light(GuiGraphics g, int x, int y, boolean on, String key) {
        g.fill(x, y, x + 5, y + 5, on ? VERDE : 0xFF3A444E);
        text(g, font, Component.translatable("gui.modtek.skin.link." + key), x + 8, y, on ? TEXTO : FRACO, .5f);
    }

    private void tabs(GuiGraphics g, int x, int y, int on, int mx, int my) {
        String[] keys = {"skins", "paint", "robot", "metal", "rig"};
        for (int i = 0; i < 5; i++) {
            button(g, x + i * 35, y, 34, 14, i == on, in(mx, my, x + i * 35, y, 34, 14), CIANO);
            centered(g, font, Component.translatable("gui.modtek.skin.tab." + keys[i]), x + i * 35 + 17, y + 5, TEXTO, .5f);
        }
    }

    private PlayerBodyState.Skin skin() { return new PlayerBodyState.Skin(look[0], look[1], look[2], look[3], look[4], tex, bot); }

    private void preview(GuiGraphics g, int cx, int feet, float pt) {
        PoseStack ps = g.pose();
        ps.pushPose();
        ps.translate(cx, feet - 4, 120);
        ps.scale(62, -62, 62);
        ps.mulPose(Axis.XP.rotationDegrees(8));
        ps.mulPose(Axis.YP.rotationDegrees(180 + turn));
        Lighting.setupForEntityInInventory();
        float t = tick + pt;
        BodyDraw.robot(ps, g.bufferSource(), skin(), new BodyDraw.Pose(Mth.sin(t * .1f) * 6, 3, 0, 0, Mth.sin(t * .08f) * .012f, false, false),
                new RobotSkin.State(robot ? wear : 0, robot && wear >= 3 ? RobotSkin.RED : RobotSkin.BLUE, 0, false, false, false, t + 5, rig()), LightTexture.FULL_BRIGHT);
        g.flush();
        Lighting.setupFor3DItems();
        ps.popPose();
    }

    private void skinTab(GuiGraphics g, int x, int y, int mx, int my) {
        g.fill(x, y, x + RW, y + ROWS * ROW + 2, 0xFF0A141C);
        scroll = Mth.clamp(scroll, 0, Math.max(0, files.size() + 1 - ROWS));
        for (int i = 0; i < ROWS && i + scroll <= files.size(); i++) {
            int n = i + scroll, ry = y + 1 + i * ROW;
            Path f = n == 0 ? null : files.get(n - 1);
            boolean on = f == null ? tex.isEmpty() : f.equals(pickedFile);
            if (on || in(mx, my, x, ry, RW, ROW)) g.fill(x + 1, ry, x + RW - 5, ry + ROW, on ? 0xFF1F5A66 : 0xFF16303A);
            if (f == null) {
                text(g, font, Component.translatable("gui.modtek.skin.none"), x + 16, ry + 4, TEXTO, .6f);
                continue;
            }
            BodySkins.Picked p = thumbs.computeIfAbsent(f, k -> BodySkins.read(k, null));
            ResourceLocation at = p == null ? null : BodySkins.get(p.id());
            if (at != null) {                                                                    // rosto da skin
                g.blit(at, x + 4, ry + 2, 9, 9, 8, 8, 8, 8, 64, 64);
                g.blit(at, x + 4, ry + 2, 9, 9, 40, 8, 8, 8, 64, 64);
            }
            String name = f.getFileName().toString();
            text(g, font, Component.literal(font.plainSubstrByWidth(name.substring(0, name.length() - 4), 240)), x + 16, ry + 4, p == null ? 0xFFFF7A6A : TEXTO, .6f);
        }
        if (files.size() + 1 > ROWS) {
            int h = ROWS * ROW * ROWS / (files.size() + 1), top = y + 1 + (ROWS * ROW - h) * scroll / Math.max(1, files.size() + 1 - ROWS);
            g.fill(x + RW - 3, top, x + RW - 1, top + h, 0xFF4C7A88);
        }
        int by = y + ROWS * ROW + 5;
        small(g, x, by, 56, "folder", true, mx, my);
        small(g, x + 59, by, 56, "arm", !tex.isEmpty(), mx, my);
        small(g, x + 118, by, 56, "own", station.cryo() != null, mx, my);
        Component msg = note.getString().isEmpty() ? Component.translatable(files.isEmpty() ? "gui.modtek.skin.hint_empty" : "gui.modtek.skin.hint") : note;
        int ly = by + 17;
        for (var line : font.split(msg, (int) (RW / .55f))) {
            g.pose().pushPose();
            g.pose().translate(x, ly, 0);
            g.pose().scale(.55f, .55f, 1);
            g.drawString(font, line, 0, 0, note.getString().isEmpty() ? FRACO : bad ? 0xFFFF7A6A : 0xFF7CE0A0, false);
            g.pose().popPose();
            ly += 6;
        }
    }

    private void small(GuiGraphics g, int x, int y, int w, String key, boolean on, int mx, int my) {
        button(g, x, y, w, 13, false, on && in(mx, my, x, y, w, 13), CIANO);
        centered(g, font, Component.translatable("gui.modtek.skin." + key), x + w / 2, y + 4, on ? TEXTO : FRACO, .55f);
    }

    private void paintTab(GuiGraphics g, int rx, int ry, int mx, int my) {
        text(g, font, Component.translatable("text.modtek.android_skin_screen.1"), rx, ry, FRACO, .5f);
        for (int i = 0; i < 4; i++) choice(g, rx + i * 44, ry + 7, 42, 12, Component.translatable("gui.modtek.skin.part." + i).getString(), selectedPart == i, CIANO, mx, my);
        for (int i = 0; i < AiSiteDesign.COLOR_SWATCHES.length; i++) {
            int col = AiSiteDesign.COLOR_SWATCHES[i], sx = rx + (i % 8) * 22, sy = ry + 24 + (i / 8) * 14;
            g.fill(sx - 1, sy - 1, sx + 19, sy + 12, col == look[selectedPart] ? 0xFFFFFFFF : 0xFF20303C);
            g.fill(sx, sy, sx + 18, sy + 11, col);
        }
        text(g, font, Component.translatable("text.modtek.android_skin_screen.2"), rx, ry + 55, FRACO, .5f);
        for (int i = 0; i < 4; i++) choice(g, rx + i * 44, ry + 62, 42, 12, STYLES[i], look[4] == i, AMBAR, mx, my);
        text(g, font, Component.translatable("text.modtek.android_skin_screen.3"), rx, ry + 79, FRACO, .5f);
        for (int i = 0; i < 4; i++) choice(g, rx + i * 44, ry + 86, 42, 12, PRESET_NAMES[i], false, PRESETS[i][2], mx, my);
        choice(g, rx, ry + 102, 42, 12, Component.translatable(saveSlotMode ? "text.modtek.android_skin_screen.4" : "text.modtek.android_skin_screen.5").getString(), saveSlotMode, AMBAR, mx, my);
        for (int i = 0; i < 3; i++) choice(g, rx + 44 + i * 44, ry + 102, 42, 12, "S" + (i + 1), false, CUSTOM_SLOTS[i][2], mx, my);
        if (!tex.isEmpty()) text(g, font, Component.translatable("gui.modtek.skin.covers"), rx, ry + 119, AMBAR, .5f);
    }

    // ------------------------------------------------------------------ aba Reparo
    private static final EquipmentSlot[] PIECES = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

    private static final int TRAY_Y = 96, CELLS = 18;
    private final MetalCrucible crucible = new MetalCrucible();
    /** Metal sendo arrastado, e onde o arrasto comecou. */
    private ItemStack carried = ItemStack.EMPTY;
    private int fromX, fromY;
    private Component warn = Component.empty();
    private int warnUntil;

    private static boolean meltable(ItemStack s) {
        ForgedMetal.Melt m = ForgedMetal.melt(s.getItem());
        return m != null && !m.metal().detailOnly();
    }

    /** Os metais da mochila, um quadrinho por tipo, com a soma; o que a armadura pede vem primeiro. */
    private List<ItemStack> tray(@Nullable ForgedMetal want) {
        Map<net.minecraft.world.item.Item, Integer> sum = new java.util.LinkedHashMap<>();
        for (ItemStack s : Minecraft.getInstance().player.getInventory().items) if (meltable(s)) sum.merge(s.getItem(), s.getCount(), Integer::sum);
        return sum.entrySet().stream().map(e -> new ItemStack(e.getKey(), e.getValue())).sorted(Comparator.comparing(s -> ForgedMetal.melt(s.getItem()).metal() != want)).limit(CELLS).toList();
    }

    /** Tanque com funil a esquerda; a direita o estado das pecas e os metais da mochila, que se arrastam para o funil. */
    private void metalTab(GuiGraphics g, int x, int y, float pt, int mx, int my) {
        var p = Minecraft.getInstance().player;
        ForgedMetal want = MetalRepair.wants(p), has = station.metal();
        float units = station.units(), need = MetalRepair.need(p);
        int px = x0() + 10, py = y0() + 20;
        screen(g, px, py, 96, 150);
        crucible.draw(g, px, py, station, tick + pt, pt, !carried.isEmpty(), MetalCrucible.over(mx, my, px, py));
        centered(g, font, Component.translatable(units < 1 ? "gui.modtek.skin.metal.drop" : "gui.modtek.skin.metal.holds", MetalPaint.name(has), Math.round(units), AndroidSkinStationBlockEntity.METAL_MAX), px + 48, py + 127, units < 1 ? FRACO : TEXTO, .5f);
        small(g, px + 20, py + 134, 56, "metal.take", units >= 1, mx, my);

        if (want == null) wrapped(g, Component.translatable("gui.modtek.skin.metal.none"), x, y + 4, RW, FRACO);
        else {
            boolean self = com.modtek.surgery.BodyArmor.isBody(p);
            g.renderItem(want.ingot(), x, y - 3);
            text(g, font, Component.translatable("gui.modtek.skin.metal.wants", MetalPaint.name(want)), x + 20, y + 3, units >= 1 && has != want ? 0xFFFF7A6A : TEXTO, .55f);
            int ry = y + 16;
            for (int i = 0; i < 4; i++) {
                ItemStack s = com.modtek.surgery.BodyArmor.part(p, PIECES[i]);
                boolean there = s.getItem() instanceof SovereignArmorItem, hole = there && SovereignDamage.isDamaged(s, p.level());
                float k = !there ? 0 : 1 - s.getDamageValue() / (float) Math.max(1, s.getMaxDamage());
                row(g, Component.translatable("gui.modtek.skin.metal." + (self ? "body." : "piece.") + i), x, ry + i * 10, RW, k, hole ? 0xFFFF5A4A : MetalPaint.health(k), there ? hole ? "!" : Math.round(k * 100) + "%" : "-");
            }
            float r = com.modtek.sovereign.energy.MetalReserve.fraction(p);
            row(g, Component.translatable("gui.modtek.skin.metal.reserve"), x, ry + 43, RW, r, 0xFF000000 | want.glow(), Math.round(r * 100) + "%");
            if (self) row(g, Component.translatable("gui.modtek.skin.metal.life"), x, ry + 53, RW, p.getHealth() / p.getMaxHealth(), MetalPaint.health(p.getHealth() / p.getMaxHealth()), Math.round(p.getHealth() * 100 / p.getMaxHealth()) + "%");
        }
        boolean warning = tick < warnUntil;
        Component line = warning ? warn : want == null ? Component.empty() : need < 1 ? Component.translatable("gui.modtek.skin.metal.fine") : Component.translatable("gui.modtek.skin.metal.cost", Mth.ceil(need), Mth.ceil(need / want.unitsPerIngot()));
        text(g, font, line, x, y + TRAY_Y - 9, warning ? 0xFFFF7A6A : need < 1 ? VERDE : units < need ? AMBAR : TEXTO, .55f);

        List<ItemStack> tray = tray(want);
        ItemStack hover = ItemStack.EMPTY;
        for (int i = 0; i < CELLS; i++) {
            int cx = x + i % 9 * 19, cy = y + TRAY_Y + i / 9 * 19;
            boolean over = in(mx, my, cx, cy, 18, 18) && i < tray.size();
            ItemStack s = i < tray.size() ? tray.get(i) : ItemStack.EMPTY;
            boolean right = !s.isEmpty() && ForgedMetal.melt(s.getItem()).metal() == want;
            g.fill(cx, cy, cx + 18, cy + 18, right ? 0xFF000000 | want.glow() : over ? CIANO : 0xFF2C4450);
            g.fill(cx + 1, cy + 1, cx + 17, cy + 17, over ? 0xFF1F5A66 : 0xFF0A141C);
            if (s.isEmpty()) continue;
            g.renderItem(s, cx + 1, cy + 1);
            g.renderItemDecorations(font, s, cx + 1, cy + 1);
            if (over) hover = s;
        }
        if (tray.isEmpty()) centered(g, font, Component.translatable("gui.modtek.skin.metal.no_metal"), x + RW / 2, y + TRAY_Y + 16, FRACO, .55f);
        int by = y0() + H - 24;
        button(g, px, by, W - 20, 16, true, in(mx, my, px, by, W - 20, 16), VERDE);
        centered(g, font, Component.translatable("gui.modtek.skin.metal.repair"), x0() + W / 2, by + 4, TEXTO, .65f);
        crucible.drops(g, px, py, station, pt);
        if (!carried.isEmpty()) {
            g.pose().pushPose();
            g.pose().translate(0, 0, 250);
            g.renderItem(carried, mx - 8, my - 8);
            g.pose().popPose();
        } else if (!hover.isEmpty()) g.renderComponentTooltip(font, List.of(hover.getHoverName(), Component.translatable("gui.modtek.skin.metal.tip").withStyle(net.minecraft.ChatFormatting.GRAY)), mx, my);
    }

    /** O metal voa para o funil. Se nao serve, avisa ali mesmo e nada sai da mochila. */
    private void pour(ItemStack s, int x, int y, boolean all) {
        ForgedMetal.Melt m = ForgedMetal.melt(s.getItem());
        float room = AndroidSkinStationBlockEntity.METAL_MAX - station.units() - crucible.falling();
        String bad = station.units() + crucible.falling() >= 1 && m.metal() != crucible.metal(station) ? "metal_other" : room < m.units() ? "metal_full" : null;
        if (bad != null) {
            warn = Component.translatable("message.modtek.skin_station." + bad, MetalPaint.name(crucible.metal(station)));
            warnUntil = tick + 60;
            Minecraft.getInstance().getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(com.modtek.sovereign.registry.ModSounds.UI_CLICK.get(), .6f));
            return;
        }
        int n = all ? Math.min(Math.min(64, s.getCount()), (int) (room / m.units())) : 1;
        crucible.add(s, m, n, x - x0() - 10, y - y0() - 20);
        ModNetwork.CHANNEL.sendToServer(new ModNetwork.StationMetalPacket(station.getBlockPos(), 10 + n, net.minecraft.core.registries.BuiltInRegistries.ITEM.getId(s.getItem())));
    }

    /** Fotos de conferencia: joga o primeiro metal da mochila. */
    public void demo() { pour(tray(null).get(0), x0() + RX + 9, y0() + TOP + TRAY_Y + 9, true); }

    private void row(GuiGraphics g, Component name, int x, int y, int w, float k, int color, String value) {
        text(g, font, name, x, y + 1, FRACO, .5f);
        int bx = x + 44, bw = w - 66;
        g.fill(bx, y, bx + bw, y + 6, 0xFF20303C);
        g.fill(bx + 1, y + 1, bx + 1 + Math.round((bw - 2) * Mth.clamp(k, 0, 1)), y + 5, color);
        text(g, font, Component.literal(value), bx + bw + 4, y + 1, TEXTO, .5f);
    }

    private void wrapped(GuiGraphics g, Component msg, int x, int y, int w, int color) {
        for (var line : font.split(msg, (int) (w / .6f))) {
            g.pose().pushPose();
            g.pose().translate(x, y, 0);
            g.pose().scale(.6f, .6f, 1);
            g.drawString(font, line, 0, 0, color, false);
            g.pose().popPose();
            y += 7;
        }
    }

    private boolean metalClick(int mx, int my, int x, int y) {
        List<ItemStack> tray = tray(MetalRepair.wants(Minecraft.getInstance().player));
        for (int i = 0; i < tray.size(); i++) {
            int cx = x + i % 9 * 19, cy = y + TRAY_Y + i / 9 * 19;
            if (!in(mx, my, cx, cy, 18, 18)) continue;
            if (hasShiftDown()) pour(tray.get(i), cx + 9, cy + 9, true);
            else {
                carried = tray.get(i).copy();
                fromX = mx;
                fromY = my;
            }
            return true;
        }
        int a = station.units() >= 1 && in(mx, my, x0() + 30, y0() + 154, 56, 13) ? 1 : in(mx, my, x0() + 10, y0() + H - 24, W - 20, 16) ? 2 : -1;
        if (a < 0) return false;
        ModNetwork.CHANNEL.sendToServer(new ModNetwork.StationMetalPacket(station.getBlockPos(), a, 0));
        if (a == 2) onClose();                                                                     // o aviso ou o filme aparece no mundo
        return true;
    }

    /** Abre ja nesta aba (fotos de conferencia). */
    public AndroidSkinScreen onMetal() {
        painting = robot = modules = false;
        metal = true;
        return this;
    }

    /** Abre ja nos modulos (fotos de conferencia). */
    public AndroidSkinScreen onModules(int part) {
        this.part = part;
        painting = robot = metal = false;
        modules = true;
        return this;
    }

    // ------------------------------------------------------------------ aba Modulos
    private static final int CORE_Y = 8, PART_Y = 42, ROW_Y = 57, ROW_H = 16;
    /** Parte do corpo aberta na lista. */
    private int part;

    private List<Rig.Module> modulesHere() { return java.util.Arrays.stream(Rig.Module.values()).filter(m -> m.part.ordinal() == part).toList(); }

    /** O corpo que a aba mostra: o seu, ou o seu mais perto da cabine. */
    @Nullable
    private net.minecraft.world.entity.LivingEntity wearer() {
        var p = Minecraft.getInstance().player;
        if (PlayerBodyClientCache.isSynthetic(p.getUUID())) return p;
        return p.level().getEntitiesOfClass(AiAndroidEntity.class, new AABB(station.getBlockPos()).inflate(8), b -> b.isAlive() && b.isOwner(p))
                .stream().min(Comparator.comparingDouble(b -> b.distanceToSqr(station.stand()))).orElse(null);
    }

    private Rig rig() {
        var who = wearer();
        return who == null ? Rig.NONE : Rig.of(who);
    }

    private void modulesTab(GuiGraphics g, int x, int y, int mx, int my) {
        if (wearer() == null) {
            wrapped(g, Component.translatable("gui.modtek.rig.nobody"), x, y + 8, RW, AMBAR);
            return;
        }
        Rig r = rig();
        var p = Minecraft.getInstance().player;
        List<Component> tip = null;
        int c = 0xFF000000 | r.power().color;
        text(g, font, Component.translatable("gui.modtek.rig.core"), x, y, FRACO, .5f);
        for (int i = 0; i < 4; i++) {                                                             // nucleos: o que brilha esta no peito
            int cx = x + i * 23, cy = y + CORE_Y;
            Rig.Core k = Rig.Core.values()[i];
            boolean over = in(mx, my, cx, cy, 20, 20), can = i != r.core() && RigWork.check(p, r, RigWork.CORE, i) == null;
            g.fill(cx, cy, cx + 20, cy + 20, i == r.core() ? 0xFF000000 | k.color : over && can ? VERDE : 0xFF2C4450);
            g.fill(cx + 1, cy + 1, cx + 19, cy + 19, i == r.core() ? 0xFF1F3A44 : 0xFF0A141C);
            if (k.item() != null) g.renderItem(new ItemStack(k.item()), cx + 2, cy + 2);
            else {
                g.fill(cx + 6, cy + 4, cx + 14, cy + 17, 0xFF000000 | k.color);
                g.fill(cx + 8, cy + 2, cx + 12, cy + 4, 0xFFB8C4CE);
                g.fill(cx + 7, cy + 5, cx + 9, cy + 16, 0x70FFFFFF);
            }
            if (i != r.core() && !can) shade(g, cx + 1, cy + 1, 18, 18);
            if (over) tip = List.of(Component.translatable("gui.modtek.rig.core." + i), Component.translatable("gui.modtek.rig.core.holds", com.modtek.surgery.client.RigHud.fe(k.capacity), com.modtek.surgery.client.RigHud.fe(k.rate)).withStyle(net.minecraft.ChatFormatting.AQUA),
                    i == r.core() ? Component.translatable("gui.modtek.rig.using").withStyle(net.minecraft.ChatFormatting.GREEN) : why(RigWork.check(p, r, RigWork.CORE, i), "gui.modtek.rig.click_core"));
        }
        text(g, font, Component.translatable("gui.modtek.rig.core." + r.core()), x + 96, y + 12, c, .6f);
        text(g, font, Component.literal(com.modtek.surgery.client.RigHud.fe(r.power().capacity) + " FE"), x + 96, y + 20, TEXTO, .55f);

        int cpuY = y + 32, cells = r.cpu(), cw = Math.min(8, 106 / cells);                        // um quadrado por ponto de processamento
        text(g, font, Component.translatable("gui.modtek.rig.cpu", r.used(), r.cpu()), x, cpuY + 1, r.used() == r.cpu() ? AMBAR : TEXTO, .55f);
        for (int i = 0; i < cells; i++) g.fill(x + 66 + i * cw, cpuY, x + 65 + (i + 1) * cw, cpuY + 6, i < r.used() ? c : 0xFF20303C);
        if (in(mx, my, x, cpuY - 2, RW, 10)) tip = List.of(Component.translatable("gui.modtek.rig.cpu_tip").withStyle(net.minecraft.ChatFormatting.GRAY));

        for (int i = 0; i < 5; i++) {
            int bx = x + i * 35, at = i, n = 0;
            for (Rig.Module m : Rig.Module.values()) if (m.part.ordinal() == at && r.level(m) > 0) n++;
            button(g, bx, y + PART_Y, 34, 12, i == part, in(mx, my, bx, y + PART_Y, 34, 12), c);
            centered(g, font, Component.literal(Component.translatable("gui.modtek.rig.part." + i).getString() + (n > 0 ? " " + n : "")), bx + 17, y + PART_Y + 4, TEXTO, .5f);
        }
        List<Rig.Module> here = modulesHere();
        for (int row = 0; row < here.size(); row++) {
            Rig.Module m = here.get(row);
            int i = m.ordinal(), ry = y + ROW_Y + row * ROW_H, lv = r.level(m);
            boolean over = in(mx, my, x, ry, 116, ROW_H - 1);
            g.fill(x, ry, x + RW, ry + ROW_H - 1, over ? 0xFF16303A : 0xFF0A141C);
            g.renderItem(new ItemStack(m.item()), x, ry - 1);
            if (lv == 0) shade(g, x, ry, 16, 15);
            text(g, font, Component.translatable("gui.modtek.rig.module." + m.id()), x + 18, ry + 2, lv == 0 ? FRACO : TEXTO, .55f);
            for (int k = 0; k < Rig.MAX_LEVEL; k++) g.fill(x + 18 + k * 11, ry + 9, x + 27 + k * 11, ry + 12, k < lv ? r.on(m) ? c : 0xFF7A8690 : 0xFF20303C);
            if (lv > 0) text(g, font, Component.literal("Mk" + lv + (r.knows(m) && r.on(m) ? " +1" : "")), x + 65, ry + 8, r.asleep(m) ? AMBAR : r.on(m) ? c : FRACO, .5f);
            else if (r.knows(m)) text(g, font, Component.translatable("gui.modtek.rig.implant"), x + 65, ry + 8, VERDE, .5f);
            String up = RigWork.check(p, r, RigWork.INSTALL, i), turn = RigWork.check(p, r, RigWork.TOGGLE, i);
            mini(g, x + 118, ry, 14, "+", up == null, mx, my);
            mini(g, x + 133, ry, 14, "-", lv > 0, mx, my);
            mini(g, x + 148, ry, 25, Component.translatable(lv > 0 && !r.on(m) ? "gui.modtek.rig.off" : "gui.modtek.rig.on").getString(), turn == null, mx, my);
            if (over && (r.knows(m) || r.asleep(m))) tip = List.of(m.item().getDescription(), Component.translatable(r.asleep(m) ? "gui.modtek.rig.asleep_tip" : "gui.modtek.rig.implant_tip").withStyle(r.asleep(m) ? net.minecraft.ChatFormatting.GOLD : net.minecraft.ChatFormatting.GREEN), Component.translatable("tooltip.modtek.rig.module_" + m.id()).withStyle(net.minecraft.ChatFormatting.AQUA));
            else if (over) tip = List.of(m.item().getDescription(), Component.translatable("tooltip.modtek.rig.module_" + m.id()).withStyle(net.minecraft.ChatFormatting.AQUA), Component.translatable("gui.modtek.rig.uses", m.cpu).withStyle(net.minecraft.ChatFormatting.GRAY));
            if (in(mx, my, x + 118, ry, 14, 15)) tip = lv >= Rig.MAX_LEVEL ? List.of(why("max", "")) : List.of(Component.translatable("gui.modtek.rig.up", lv + 1, Rig.copies(lv), p.getInventory().countItem(m.item())), why(up, "gui.modtek.rig.click_up"));
            if (in(mx, my, x + 133, ry, 14, 15) && lv > 0) tip = List.of(Component.translatable("gui.modtek.rig.down", Rig.stored(lv)));
        }
        centered(g, font, Component.translatable("gui.modtek.rig.hint"), x0() + W / 2, y0() + H - 16, FRACO, .55f);
        if (tip != null) g.renderComponentTooltip(font, tip, mx, my);
    }

    private static Component why(@Nullable String no, String yes) {
        return no == null ? Component.translatable(yes).withStyle(net.minecraft.ChatFormatting.GREEN) : Component.translatable("message.modtek.rig." + no).withStyle(net.minecraft.ChatFormatting.GOLD);
    }

    private static void shade(GuiGraphics g, int x, int y, int w, int h) {
        g.pose().pushPose();
        g.pose().translate(0, 0, 200);
        g.fill(x, y, x + w, y + h, 0xA00A141C);
        g.pose().popPose();
    }

    private void mini(GuiGraphics g, int x, int y, int w, String s, boolean can, int mx, int my) {
        button(g, x, y, w, 15, false, can && in(mx, my, x, y, w, 15), CIANO);
        centered(g, font, Component.literal(s), x + w / 2, y + 5, can ? TEXTO : 0xFF56646E, s.length() == 1 ? .8f : .5f);
    }

    private boolean modulesClick(int mx, int my, int x, int y) {
        if (wearer() == null) return false;
        int action = -1, index = 0;
        for (int i = 0; i < 4; i++) if (in(mx, my, x + i * 23, y + CORE_Y, 20, 20)) {
            action = RigWork.CORE;
            index = i;
        }
        for (int i = 0; i < 5; i++) if (in(mx, my, x + i * 35, y + PART_Y, 34, 12)) {
            part = i;
            return true;
        }
        List<Rig.Module> here = modulesHere();
        for (int row = 0; row < here.size(); row++) {
            int ry = y + ROW_Y + row * ROW_H, i = here.get(row).ordinal();
            int a = in(mx, my, x + 118, ry, 14, 15) ? RigWork.INSTALL : in(mx, my, x + 133, ry, 14, 15) ? RigWork.REMOVE : in(mx, my, x + 148, ry, 25, 15) ? RigWork.TOGGLE : -1;
            if (a < 0) continue;
            action = a;
            index = i;
        }
        if (action < 0) return false;
        boolean can = RigWork.check(Minecraft.getInstance().player, rig(), action, index) == null;
        Minecraft.getInstance().getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(com.modtek.sovereign.registry.ModSounds.UI_CLICK.get(), can ? 1.2f : .6f));
        if (!can) return true;                                                                    // o porque ja aparece no balao
        ModNetwork.CHANNEL.sendToServer(new ModNetwork.RigPacket(station.getBlockPos(), action, index));
        if (action != RigWork.TOGGLE) onClose();                                                 // os bracos trabalham no mundo
        return true;
    }

    // ------------------------------------------------------------------ aba Robo
    private static final int CELL = 9;
    /** 0 = a cor da propria skin. */
    private static final int[] LIGHTS = {0, 0x5BE3FF, 0x3F8CFF, 0xB070FF, 0xFF5AC8, 0xFF3B30, 0xFF9A2E, 0xFFE45A, 0x5CFF7A, 0xFFFFFF};

    private void robotTab(GuiGraphics g, int x, int y, int mx, int my) {
        byte[] px = BodySkins.pixels(tex);
        if (px == null) {
            int ly = y + 8;
            for (var line : font.split(Component.translatable("gui.modtek.skin.robot.need"), (int) (RW / .6f))) {
                g.pose().pushPose();
                g.pose().translate(x, ly, 0);
                g.pose().scale(.6f, .6f, 1);
                g.drawString(font, line, 0, 0, AMBAR, false);
                g.pose().popPose();
                ly += 7;
            }
            return;
        }
        text(g, font, Component.translatable("gui.modtek.skin.robot.eyes"), x, y, FRACO, .5f);
        int[] face = RobotTraits.face(px);
        long eyes = RobotSkin.eyes(tex, bot);
        g.fill(x - 1, y + 6, x + 8 * CELL + 1, y + 8 + 8 * CELL, 0xFF4C7A88);
        for (int i = 0; i < 64; i++) {
            int cx = x + i % 8 * CELL, cy = y + 7 + i / 8 * CELL;
            g.fill(cx, cy, cx + CELL, cy + CELL, 0xFF000000 | face[i]);
            if ((eyes >> i & 1) != 0) {
                g.renderOutline(cx, cy, CELL, CELL, 0xFFFFFFFF);
                g.renderOutline(cx + 1, cy + 1, CELL - 2, CELL - 2, 0xFF101820);
                g.fill(cx + 3, cy + 3, cx + CELL - 3, cy + CELL - 3, 0xFF000000 | (bot.light() == 0 ? 0xFFFFFF : bot.light()));
            } else if (in(mx, my, cx, cy, CELL, CELL)) g.renderOutline(cx, cy, CELL, CELL, 0xFFFFE07A);
        }
        int cx = x + 82;
        small(g, cx, y + 7, 44, "robot.find", true, mx, my);
        small(g, cx + 48, y + 7, 44, "robot.none", true, mx, my);
        text(g, font, Component.translatable("gui.modtek.skin.robot.level"), cx, y + 27, FRACO, .5f);
        for (int i = 0; i < 4; i++) choice(g, cx + i % 2 * 48, y + 34 + i / 2 * 15, 44, 12, Component.translatable("gui.modtek.skin.robot.level." + i).getString(), bot.level() == i, AMBAR, mx, my);
        choice(g, cx, y + 67, 92, 12, Component.translatable("gui.modtek.skin.robot.wear", wear * 20).getString(), wear > 0, 0xFFFF7A6A, mx, my);
        text(g, font, Component.translatable("gui.modtek.skin.robot.light"), x, y + 85, FRACO, .5f);
        for (int i = 0; i < LIGHTS.length; i++) {
            int sx = x + i * 17;
            g.fill(sx - 1, y + 91, sx + 15, y + 104, LIGHTS[i] == bot.light() ? 0xFFFFFFFF : 0xFF20303C);
            if (LIGHTS[i] != 0) g.fill(sx, y + 92, sx + 14, y + 103, 0xFF000000 | LIGHTS[i]);
            else {
                g.fill(sx, y + 92, sx + 14, y + 103, 0xFF14202A);
                centered(g, font, Component.translatable("gui.modtek.skin.robot.own"), sx + 7, y + 96, TEXTO, .45f);
            }
        }
        text(g, font, Component.translatable(eyes == 0 ? "gui.modtek.skin.robot.hint_none" : "gui.modtek.skin.robot.hint"), x, y + 111, eyes == 0 ? AMBAR : FRACO, .5f);
    }

    private boolean robotClick(int mx, int my, int x, int y) {
        if (BodySkins.pixels(tex) == null) return false;
        int cx = x + 82;
        if (in(mx, my, x, y + 7, 8 * CELL, 8 * CELL)) {
            int i = (my - y - 7) / CELL * 8 + (mx - x) / CELL;
            bot = new RobotTraits(RobotSkin.eyes(tex, bot) ^ 1L << i, bot.light(), bot.level());
            return true;
        }
        if (in(mx, my, cx, y + 7, 44, 13)) { bot = new RobotTraits(RobotTraits.AUTO, bot.light(), bot.level()); return true; }
        if (in(mx, my, cx + 48, y + 7, 44, 13)) { bot = new RobotTraits(0, bot.light(), bot.level()); return true; }
        for (int i = 0; i < 4; i++) if (in(mx, my, cx + i % 2 * 48, y + 34 + i / 2 * 15, 44, 12)) { bot = new RobotTraits(bot.eyes(), bot.light(), i); return true; }
        if (in(mx, my, cx, y + 67, 92, 12)) { wear = (wear + 1) % 6; return true; }
        for (int i = 0; i < LIGHTS.length; i++) if (in(mx, my, x + i * 17, y + 92, 14, 11)) { bot = new RobotTraits(bot.eyes(), LIGHTS[i], bot.level()); return true; }
        return false;
    }

    private void choice(GuiGraphics g, int x, int y, int w, int h, String s, boolean on, int color, int mx, int my) {
        button(g, x, y, w, h, on, in(mx, my, x, y, w, h), color);
        centered(g, font, Component.literal(s), x + w / 2, y + 4, TEXTO, .5f);
    }

    // ------------------------------------------------------------------ cliques
    private void choose(@Nullable BodySkins.Picked p, @Nullable Path from) {
        if (p == null) {
            say("bad_file", true);
            return;
        }
        picked = p;
        pickedFile = from;
        if (!p.id().equals(tex)) bot = new RobotTraits(RobotTraits.AUTO, bot.light(), bot.level());     // rosto novo: procura os olhos de novo
        tex = p.id();
        say("ready", false);
    }

    @Override
    public void onFilesDrop(List<Path> dropped) {
        painting = robot = metal = modules = false;
        for (Path d : dropped) {
            Path f = BodySkins.adopt(d);
            if (f == null) {
                say("bad_file", true);
                continue;
            }
            thumbs.remove(f);
            files = BodySkins.files();
            choose(BodySkins.read(f, null), f);
        }
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double d) {
        if (!painting && !robot && !metal && !modules) scroll -= (int) Math.signum(d);
        return true;
    }

    @Override
    public boolean mouseDragged(double mx, double my, int b, double dx, double dy) {
        if (dragging) turn += (float) dx * 1.5f;
        return dragging || super.mouseDragged(mx, my, b, dx, dy);
    }

    @Override
    public boolean mouseReleased(double mx, double my, int b) {
        dragging = false;
        if (!carried.isEmpty()) {
            int x = (int) mx, y = (int) my;
            boolean click = Math.abs(x - fromX) + Math.abs(y - fromY) < 5;
            if (click || MetalCrucible.over(x, y, x0() + 10, y0() + 20)) pour(carried, x, y, !click);      // clique: 1; arrastar: a pilha
            carried = ItemStack.EMPTY;
            return true;
        }
        return super.mouseReleased(mx, my, b);
    }

    @Override
    public boolean mouseClicked(double mxd, double myd, int button) {
        if (button != 0) return super.mouseClicked(mxd, myd, button);
        int x = x0(), y = y0(), rx = x + RX, ry = y + TOP, mx = (int) mxd, my = (int) myd, by = y + H - 24;
        if (in(mx, my, x + 10, y + 20, 96, 150)) return dragging = true;
        for (int i = 0; i < 5; i++) if (in(mx, my, rx + i * 35, y + 20, 34, 14)) {
            painting = i == 1;
            robot = i == 2;
            metal = i == 3;
            modules = i == 4;
            return true;
        }
        if (modules) return modulesClick(mx, my, rx, ry) || super.mouseClicked(mxd, myd, button);
        if (metal) return metalClick(mx, my, rx, ry) || super.mouseClicked(mxd, myd, button);
        if (in(mx, my, x + 10, by, 96, 16)) { targetSelf = !targetSelf; return true; }
        if (in(mx, my, rx, by, RW, 16)) {
            if (picked != null && picked.id().equals(tex)) ModNetwork.CHANNEL.sendToServer(new ModNetwork.UploadSkinPacket(picked.rgba(), picked.slim()));
            ModNetwork.CHANNEL.sendToServer(new ModNetwork.ApplyAndroidSkinPacket(station.getBlockPos(), look[0], look[1], look[2], look[3], look[4], targetSelf, tex, bot.save()));
            onClose();
            return true;
        }
        if (robot ? robotClick(mx, my, rx, ry) : painting ? paintClick(mx, my, rx, ry) : skinClick(mx, my, rx, ry)) return true;
        return super.mouseClicked(mxd, myd, button);
    }

    private boolean skinClick(int mx, int my, int x, int y) {
        for (int i = 0; i < ROWS && i + scroll <= files.size(); i++) {
            if (!in(mx, my, x, y + 1 + i * ROW, RW, ROW)) continue;
            if (i + scroll == 0) {
                tex = "";
                picked = null;
                pickedFile = null;
                note = Component.empty();
            } else {
                Path f = files.get(i + scroll - 1);
                choose(BodySkins.read(f, null), f);
            }
            return true;
        }
        int by = y + ROWS * ROW + 5;
        if (in(mx, my, x, by, 56, 13)) {
            try {
                Files.createDirectories(BodySkins.folder());
            } catch (java.io.IOException e) {
                say("bad_file", true);
                return true;
            }
            Util.getPlatform().openFile(BodySkins.folder().toFile());
            return true;
        }
        if (in(mx, my, x + 59, by, 56, 13) && !tex.isEmpty()) {
            if (picked == null) say("arm_first", true);
            else choose(pickedFile != null ? BodySkins.read(pickedFile, !picked.slim()) : new BodySkins.Picked(com.modtek.robotics.BodySkin.id(picked.rgba(), !picked.slim()), picked.rgba(), !picked.slim()), pickedFile);
            return true;
        }
        if (in(mx, my, x + 118, by, 56, 13)) {
            if (station.cryo() == null) say("own_needs", true);
            else {
                BodySkins.Picked p = BodySkins.own(Minecraft.getInstance().player);
                if (p == null) say("own_failed", true);
                else choose(p, null);
            }
            return true;
        }
        return false;
    }

    private boolean paintClick(int mx, int my, int rx, int ry) {
        for (int i = 0; i < 4; i++) {
            if (in(mx, my, rx + i * 44, ry + 7, 42, 12)) { selectedPart = i; return true; }
            if (in(mx, my, rx + i * 44, ry + 62, 42, 12)) { look[4] = i; return true; }
            if (in(mx, my, rx + i * 44, ry + 86, 42, 12)) { System.arraycopy(PRESETS[i], 0, look, 0, 5); return true; }
        }
        for (int i = 0; i < AiSiteDesign.COLOR_SWATCHES.length; i++) {
            if (in(mx, my, rx + (i % 8) * 22, ry + 24 + (i / 8) * 14, 18, 11)) { look[selectedPart] = AiSiteDesign.COLOR_SWATCHES[i]; return true; }
        }
        if (in(mx, my, rx, ry + 102, 42, 12)) { saveSlotMode = !saveSlotMode; return true; }
        for (int i = 0; i < 3; i++) {
            if (!in(mx, my, rx + 44 + i * 44, ry + 102, 42, 12)) continue;
            if (saveSlotMode) {
                System.arraycopy(look, 0, CUSTOM_SLOTS[i], 0, 5);
                savePresets();
                saveSlotMode = false;
            } else System.arraycopy(CUSTOM_SLOTS[i], 0, look, 0, 5);
            return true;
        }
        return false;
    }

    // ------------------------------------------------------------------ presets salvos
    private static Path presetFile() { return net.minecraftforge.fml.loading.FMLPaths.CONFIGDIR.get().resolve("modtek_skin_presets.json"); }

    private static void loadPresets() {
        if (presetsLoaded) return;
        presetsLoaded = true;
        try {
            if (!Files.exists(presetFile())) return;
            var arr = com.google.gson.JsonParser.parseString(Files.readString(presetFile())).getAsJsonArray();
            for (int i = 0; i < Math.min(3, arr.size()); i++) {
                var row = arr.get(i).getAsJsonArray();
                for (int j = 0; j < Math.min(5, row.size()); j++) CUSTOM_SLOTS[i][j] = row.get(j).getAsInt();
            }
        } catch (java.io.IOException | RuntimeException e) {
            com.modtek.ModTek.LOGGER.warn("Presets de pintura ilegiveis: {}", e.toString());
        }
    }

    private static void savePresets() {
        var arr = new com.google.gson.JsonArray();
        for (int[] s : CUSTOM_SLOTS) {
            var row = new com.google.gson.JsonArray();
            for (int v : s) row.add(v);
            arr.add(row);
        }
        try {
            Files.writeString(presetFile(), arr.toString());
        } catch (java.io.IOException e) {
            com.modtek.ModTek.LOGGER.warn("Nao deu para salvar os presets de pintura: {}", e.toString());
        }
    }
}
