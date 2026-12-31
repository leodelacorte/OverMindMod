package com.modtek.core.guide.client;

import java.util.ArrayList;
import java.util.List;

import com.modtek.ModTek;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.registries.ForgeRegistries;
import org.lwjgl.glfw.GLFW;

/**
 * Manual Tecnico Proprio do ModTek (Codex de Engenharia em 2 paginas abertas):
 * - Visual industrial proprio (aco escuro, cantos de latao, papel tecnico marfim, lombada central).
 * - Sumario lateral interativo com os capitulos e icones 3D reais.
 * - Exibe 2 paginas lado a lado com ilustracoes @img emolduradas e vitrines de itens reais com tooltip.
 * - Barra de progresso clicavel, scroll do mouse, setas do teclado e memoria da ultima pagina.
 */
@OnlyIn(Dist.CLIENT)
public class GuideBookScreen extends Screen {
    // Dimensoes do Codex aberto
    private static final int BOOK_W = 368;
    private static final int BOOK_H = 226;
    private static final int SIDEBAR_W = 90;
    private static final int SPREAD_X = SIDEBAR_W + 8;
    private static final int SPREAD_Y = 18;
    private static final int PAGE_COL_W = 122;
    private static final int SPREAD_H = 182;
    private static final int RIGHT_PAGE_OFFSET = PAGE_COL_W + 16;

    private static final int IMG_W = 114;
    private static final int LINE_H = 9;
    private static final int MAX_LINES = 15;
    private static final int TEX_SCALE = 3;

    // Paleta industrial do Manual
    private static final int COVER_OUTER = 0xFF141B24;
    private static final int COVER_INNER = 0xFF1E2836;
    private static final int BRASS = 0xFFC99B3B;
    private static final int BRASS_DARK = 0xFF7D5D1E;
    private static final int CYAN = 0xFF38BDF8;
    private static final int PAPER = 0xFFF4EFE2;
    private static final int PAPER_SHADE = 0xFFE6DEC9;
    private static final int PAPER_EDGE = 0xFFC4B696;
    private static final int INK = 0xFF1F242B;
    private static final int INK_MUTED = 0xFF6B6352;

    /** Lembra a ultima pagina aberta durante a sessao. */
    private static int savedSpread = 0;

    private record Chapter(int index, int startPage, String iconId, String[] showcaseItems) {
        Component label() { return Component.translatable("book.modtek.chapter." + index); }
    }

    /** Altura de cada capitulo na barra lateral. */
    private static final int ROW = 9;

    private static final List<Chapter> CHAPTERS = List.of(
            new Chapter(0, 1, "modtek:generator_manual",
                    new String[]{"modtek:generator_manual", "modtek:engineering_workbench", "modtek:ai_terminal"}),
            new Chapter(1, 2, "modtek:peltier_generator",
                    new String[]{"modtek:peltier_generator", "minecraft:lava_bucket", "minecraft:blue_ice", "modtek:energy_cable"}),
            new Chapter(2, 7, "modtek:wind_turbine",
                    new String[]{"modtek:wind_turbine", "modtek:axial_bearing_t1", "modtek:axial_bearing_t3", "modtek:industrial_grease"}),
            new Chapter(3, 14, "modtek:piezo_generator",
                    new String[]{"modtek:piezo_generator", "modtek:piezo_cluster", "modtek:budding_piezo_block"}),
            new Chapter(4, 19, "modtek:supercritical_controller",
                    new String[]{"modtek:supercritical_controller", "modtek:supercritical_rotor_core", "modtek:co2_canister", "modtek:noble_gas_canister"}),
            new Chapter(5, 23, "modtek:electrochem_controller",
                    new String[]{"modtek:electrochem_controller", "modtek:electrochem_electrode_rack", "modtek:zinc_ingot", "modtek:titanium_ingot"}),
            new Chapter(6, 27, "modtek:arc_reactor_controller",
                    new String[]{"modtek:arc_reactor_controller", "modtek:arc_reactor_electrode", "modtek:argon_canister", "modtek:neon_canister"}),
            new Chapter(7, 31, "modtek:crystallizer_controller",
                    new String[]{"modtek:crystallizer_controller", "modtek:crystallizer_thermal_core", "modtek:precipitated_crystal"}),
            new Chapter(8, 35, "modtek:accelerator_controller",
                    new String[]{"modtek:accelerator_controller", "modtek:accelerator_supermagnet", "modtek:exotic_isotope"}),
            new Chapter(9, 39, "modtek:induction_furnace",
                    new String[]{"modtek:zinc_ore", "modtek:tin_ore", "modtek:deepslate_titanium_ore", "modtek:silicon", "modtek:item_pipe", "modtek:fluid_pipe"}),
            new Chapter(10, 42, "modtek:ai_terminal",
                    new String[]{"modtek:datacenter_rack", "modtek:rack_cooler", "modtek:ai_terminal", "modtek:pc_monitor", "modtek:gpu_512gb"}),
            new Chapter(11, 47, "modtek:engineer_diary",
                    new String[]{"modtek:engineer_diary", "modtek:peltier_generator", "modtek:induction_furnace", "modtek:engineering_workbench"}),
            new Chapter(12, 49, "modtek:engineering_workbench",
                    new String[]{"modtek:engineering_workbench", "modtek:engineering_wrench"}),
            new Chapter(13, 51, "modtek:mechanical_arm",
                    new String[]{"modtek:mechanical_arm", "modtek:mechanical_drill", "modtek:mechanical_saw", "modtek:mechanical_harvester", "modtek:farm_station", "modtek:mega_press", "modtek:speed_upgrade", "modtek:efficiency_upgrade"}),
            new Chapter(14, 59, "modtek:cnc_lathe",
                    new String[]{"modtek:cnc_lathe", "modtek:arc_cutter", "modtek:resonant_hammer", "modtek:lathe_bit_steel", "modtek:resonator_crystal"}),
            new Chapter(15, 63, "modtek:leaching_vat",
                    new String[]{"modtek:leaching_vat", "modtek:acid_recycler", "modtek:cryo_plant"}),
            new Chapter(16, 67, "modtek:ai_terminal",
                    new String[]{"modtek:neural_bench", "modtek:ai_core", "modtek:ai_terminal", "modtek:datacenter_ups", "modtek:chip_analyst", "modtek:chip_engineer", "modtek:chip_sentinel", "modtek:chip_companion"}),
            new Chapter(17, 71, "modtek:pc_monitor",
                    new String[]{"modtek:pc_monitor", "modtek:network_router", "modtek:uplink_antenna"}),
            new Chapter(18, 75, "modtek:surgical_chamber",
                    new String[]{"modtek:surgical_chamber", "modtek:neural_link_implant", "modtek:optic_hud_implant", "modtek:exo_servo_implant", "modtek:thermal_core_implant", "modtek:kinetic_shield_implant"}),
            new Chapter(19, 76, "modtek:android_chassis",
                    new String[]{"modtek:worker_robot", "modtek:android_chassis", "modtek:neural_drive", "modtek:drone_dock", "modtek:blueprint_scanner", "modtek:holo_projector"}),
            new Chapter(20, 80, "modtek:advanced_surgery_station",
                    new String[]{"modtek:advanced_surgery_station", "modtek:cryo_chamber", "modtek:sovereign_chestplate"}),
            new Chapter(21, 94, "modtek:robot_arm",
                    new String[]{"modtek:robot_arm", "modtek:factory_brain", "modtek:conveyor", "modtek:warehouse", "modtek:quarry", "modtek:animal_pen", "modtek:hw_bench"})
    );

    /** Laranja e azul puros do jogo somem no papel claro: troca por tinta de caneta com contraste. */
    private static FormattedCharSequence onPaper(FormattedCharSequence t) {
        if (t == null) return null;
        return sink -> t.accept((i, style, cp) -> {
            var c = style.getColor();
            int rgb = c == null ? -1 : c.getValue();
            int ink = switch (rgb) { case 0xFFAA00 -> 0x8F5A10; case 0x0000AA -> 0x1F5588; case 0x55FFFF -> 0x0F6E80; case 0xFF5555 -> 0xA8322A; case 0x555555 -> 0x5C5648; case 0xFF55FF -> 0x7A3A96; case 0x00AA00 -> 0x2E6B2C; default -> rgb; };
            return sink.accept(i, ink == rgb ? style : style.withColor(ink), cp);
        });
    }

    private record Row(FormattedCharSequence text, ResourceLocation image, int imageH, int lines) {}
    private record HoverSlot(int x, int y, ItemStack stack) {}

    private final String pageKey;
    private final int pageCount;
    /** Indice do par de paginas (0 = paginas 1-2, 1 = paginas 3-4, ...). */
    private int spread;
    private int cachedSpread = -1;
    private final List<Row> leftRows = new ArrayList<>();
    private final List<Row> rightRows = new ArrayList<>();
    private final List<HoverSlot> hoverSlots = new ArrayList<>();

    public GuideBookScreen(String pageKey, int pageCount) {
        super(Component.translatable("item.modtek.generator_manual"));
        this.pageKey = pageKey;
        this.pageCount = Math.max(1, pageCount);
        this.spread = Math.max(0, Math.min(maxSpread(), savedSpread));
    }

    private int maxSpread() {
        return Math.max(0, (pageCount - 1) / 2);
    }

    private int leftPos() {
        return (width - BOOK_W) / 2;
    }

    private int topPos() {
        return (height - BOOK_H) / 2;
    }

    /** Tela que estava aberta quando o manual foi chamado por cima dela. */
    @javax.annotation.Nullable
    private Screen back;

    @Override
    public void onClose() {
        if (minecraft != null) minecraft.setScreen(back);
    }

    /** Pagina inicial, antes de abrir a tela (sem som). */
    void show(int oneBasedPage, @javax.annotation.Nullable Screen back) {
        this.back = back;
        spread = (Math.max(1, Math.min(pageCount, oneBasedPage)) - 1) / 2;
        savedSpread = spread;
    }

    private void goToPage(int oneBasedPage) {
        int clamped = Math.max(1, Math.min(pageCount, oneBasedPage));
        spread = (clamped - 1) / 2;
        savedSpread = spread;
        cachedSpread = -1;
        playClick();
    }

    private void turn(int delta) {
        int next = Math.max(0, Math.min(maxSpread(), spread + delta));
        if (next != spread) {
            spread = next;
            savedSpread = spread;
            cachedSpread = -1;
            playClick();
        }
    }

    private void playClick() {
        if (minecraft != null && minecraft.player != null) {
            minecraft.player.playSound(SoundEvents.BOOK_PAGE_TURN, 0.75f, 1.05f);
        }
    }

    private static ItemStack resolveStack(String id) {
        ResourceLocation rl = ResourceLocation.tryParse(id);
        if (rl != null) {
            Item item = ForgeRegistries.ITEMS.getValue(rl);
            if (item != null && item != Items.AIR) return new ItemStack(item);
        }
        return ItemStack.EMPTY;
    }

    private Chapter chapterForPage(int oneBasedPage) {
        Chapter best = CHAPTERS.get(0);
        for (Chapter ch : CHAPTERS) {
            if (ch.startPage() <= oneBasedPage) best = ch;
        }
        return best;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (key == GLFW.GLFW_KEY_RIGHT || key == GLFW.GLFW_KEY_PAGE_DOWN || key == GLFW.GLFW_KEY_D) {
            turn(1);
            return true;
        }
        if (key == GLFW.GLFW_KEY_LEFT || key == GLFW.GLFW_KEY_PAGE_UP || key == GLFW.GLFW_KEY_A) {
            turn(-1);
            return true;
        }
        return super.keyPressed(key, scan, mods);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double delta) {
        if (delta < 0) turn(1);
        else if (delta > 0) turn(-1);
        return true;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button != 0) return super.mouseClicked(mouseX, mouseY, button);
        int bx = leftPos();
        int by = topPos();
        int mx = (int) mouseX - bx;
        int my = (int) mouseY - by;

        // Clique nos capitulos da barra lateral
        for (int i = 0; i < CHAPTERS.size(); i++) {
            int cy = 22 + i * ROW;
            if (mx >= 6 && mx < SIDEBAR_W - 2 && my >= cy && my < cy + ROW) {
                goToPage(CHAPTERS.get(i).startPage());
                return true;
            }
        }

        // Botoes de navegacao no rodape
        int navY = BOOK_H - 20;
        if (mx >= SPREAD_X && mx < SPREAD_X + 58 && my >= navY && my < navY + 14) {
            turn(-1);
            return true;
        }
        if (mx >= BOOK_W - 68 && mx < BOOK_W - 10 && my >= navY && my < navY + 14) {
            turn(1);
            return true;
        }

        // Barra de progresso clicavel entre os botoes
        int barX = SPREAD_X + 66;
        int barW = BOOK_W - 76 - barX;
        if (mx >= barX && mx <= barX + barW && my >= navY + 2 && my <= navY + 12) {
            float ratio = Math.max(0f, Math.min(1f, (mx - barX) / (float) Math.max(1, barW)));
            goToPage(1 + Math.round(ratio * (pageCount - 1)));
            return true;
        }

        // Botao fechar (X no canto superior direito)
        if (mx >= BOOK_W - 18 && mx < BOOK_W - 5 && my >= 4 && my < 16) {
            onClose();
            return true;
        }

        return super.mouseClicked(mouseX, mouseY, button);
    }

    private void layoutPage(int oneBasedPage, List<Row> dest) {
        dest.clear();
        if (oneBasedPage < 1 || oneBasedPage > pageCount) return;
        String raw = Component.translatable(pageKey + oneBasedPage).getString();
        StringBuilder text = new StringBuilder();
        for (String line : raw.split("\n", -1)) {
            if (line.startsWith("@img ")) {
                flush(text, dest);
                String[] p = line.trim().split("\\s+");
                int h = p.length > 2 ? parse(p[2]) : 60;
                ResourceLocation tex = new ResourceLocation(ModTek.MOD_ID, "textures/gui/manual/" + p[1] + ".png");
                dest.add(new Row(null, tex, h, (h + LINE_H - 1) / LINE_H));
            } else {
                if (!text.isEmpty()) text.append('\n');
                text.append(line);
            }
        }
        flush(text, dest);
    }

    private void flush(StringBuilder text, List<Row> dest) {
        if (text.isEmpty()) return;
        for (FormattedCharSequence seq : font.split(styled(text), PAGE_COL_W - 4)) {
            dest.add(new Row(seq, null, 0, 1));
        }
        text.setLength(0);
    }

    /** Codigos § viram estilo de verdade: cru, o §r nao desligava o negrito que atravessa a quebra de linha. */
    private static Component styled(CharSequence raw) {
        var out = Component.empty();
        var style = net.minecraft.network.chat.Style.EMPTY;
        StringBuilder run = new StringBuilder();
        for (int i = 0; i <= raw.length(); i++) {
            var code = i + 1 < raw.length() && raw.charAt(i) == '\u00a7' ? net.minecraft.ChatFormatting.getByCode(raw.charAt(i + 1)) : null;
            if (i < raw.length() && code == null) {
                run.append(raw.charAt(i));
                continue;
            }
            if (!run.isEmpty()) out.append(Component.literal(run.toString()).withStyle(style));
            run.setLength(0);
            if (code != null) {
                style = style.applyLegacyFormat(code);
                i++;
            }
        }
        return out;
    }

    private static int parse(String s) {
        try {
            return Math.max(1, Math.min(126, Integer.parseInt(s)));
        } catch (NumberFormatException e) {
            return 60;
        }
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderBackground(g);
        hoverSlots.clear();

        if (cachedSpread != spread) {
            layoutPage(spread * 2 + 1, leftRows);
            layoutPage(spread * 2 + 2, rightRows);
            cachedSpread = spread;
        }

        int bx = leftPos();
        int by = topPos();
        int mx = mouseX - bx;
        int my = mouseY - by;
        int leftPageNum = spread * 2 + 1;
        int rightPageNum = spread * 2 + 2;
        Chapter activeChap = chapterForPage(leftPageNum);

        // 1. Capa industrial do Codex
        g.fill(bx - 2, by - 2, bx + BOOK_W + 2, by + BOOK_H + 2, 0xFF0A0E14);
        g.fill(bx, by, bx + BOOK_W, by + BOOK_H, COVER_OUTER);
        g.fill(bx + 2, by + 2, bx + BOOK_W - 2, by + BOOK_H - 2, COVER_INNER);
        // Cantos em latao
        drawCorner(g, bx, by);
        drawCorner(g, bx + BOOK_W - 8, by);
        drawCorner(g, bx, by + BOOK_H - 8);
        drawCorner(g, bx + BOOK_W - 8, by + BOOK_H - 8);
        // Linha LED ciano superior
        g.fill(bx + 10, by + 15, bx + BOOK_W - 10, by + 16, CYAN);

        // Titulo do Codex no topo
        g.drawString(font, "OVERMIND CODEX  •  " + activeChap.label().getString().toUpperCase(), bx + 10, by + 5, 0xFFEAF2F8, false);
        String pageCounter = Component.translatable("gui.modtek.book.page", leftPageNum + (rightPageNum <= pageCount ? "-" + rightPageNum : ""), pageCount).getString();
        g.drawString(font, pageCounter, bx + BOOK_W - 24 - font.width(pageCounter), by + 5, 0xFF94A3B8, false);

        // Botao X de fechar
        boolean closeHov = mx >= BOOK_W - 18 && mx < BOOK_W - 5 && my >= 4 && my < 16;
        g.fill(bx + BOOK_W - 18, by + 4, bx + BOOK_W - 5, by + 15, closeHov ? 0xFFCC3344 : 0xFF2B3646);
        g.drawString(font, "×", bx + BOOK_W - 14, by + 6, 0xFFFFFFFF, false);

        // 2. Barra lateral de Capitulos (12 capitulos clicaveis com icones 3D)
        g.fill(bx + 4, by + 18, bx + SIDEBAR_W, by + BOOK_H - 6, 0xFF121821);
        g.fill(bx + SIDEBAR_W, by + 18, bx + SIDEBAR_W + 1, by + BOOK_H - 6, 0xFF2A3646);
        for (int i = 0; i < CHAPTERS.size(); i++) {
            Chapter ch = CHAPTERS.get(i);
            int cy = by + 22 + i * ROW;
            boolean sel = ch == activeChap;
            boolean hov = mx >= 6 && mx < SIDEBAR_W - 2 && my >= 22 + i * ROW && my < 22 + (i + 1) * ROW;
            int bg = sel ? 0xFF1F3B4D : hov ? 0xFF1B2736 : 0xFF161E29;
            g.fill(bx + 6, cy, bx + SIDEBAR_W - 2, cy + ROW, bg);
            if (sel) g.fill(bx + 6, cy, bx + 8, cy + ROW, CYAN);

            // Icone 3D reduzido (0.75x)
            ItemStack icon = resolveStack(ch.iconId());
            if (!icon.isEmpty()) {
                g.pose().pushPose();
                g.pose().translate(bx + 10, cy + .5f, 0);
                g.pose().scale(0.5f, 0.5f, 1f);
                g.renderItem(icon, 0, 0);
                g.pose().popPose();
            }
            com.modtek.core.client.GuiFx.clip(g, font, ch.label(), bx + 21, cy + 1, SIDEBAR_W - 25, sel ? 0xFFFFFFFF : hov ? 0xFFD0E2F2 : 0xFF9AAABB);
        }

        // 3. Folha dupla aberta (papel tecnico marfim com lombada central)
        int sx = bx + SPREAD_X;
        int sy = by + SPREAD_Y;
        int sw = BOOK_W - SPREAD_X - 8;
        int midX = sx + sw / 2;

        // Sombra externa das paginas
        g.fill(sx - 1, sy - 1, sx + sw + 1, sy + SPREAD_H + 1, BRASS_DARK);
        g.fill(sx, sy, sx + sw, sy + SPREAD_H, PAPER);
        // Borda interna das paginas
        g.fill(sx, sy, sx + sw, sy + 1, PAPER_EDGE);
        g.fill(sx, sy + SPREAD_H - 1, sx + sw, sy + SPREAD_H, PAPER_EDGE);
        // Lombada central sombreada
        g.fill(midX - 5, sy, midX + 5, sy + SPREAD_H, PAPER_SHADE);
        g.fill(midX - 1, sy, midX + 1, sy + SPREAD_H, PAPER_EDGE);

        // Renderiza pagina esquerda e pagina direita
        renderPageContent(g, leftRows, sx + 6, sy + 8, leftPageNum, true);
        if (rightPageNum <= pageCount) {
            renderPageContent(g, rightRows, sx + RIGHT_PAGE_OFFSET, sy + 8, rightPageNum, false);
        }

        // Faixa interativa de itens do capitulo no rodape da pagina direita (quando sobra espaco e nao tem @img gigante)
        boolean rightHasTallImg = rightRows.stream().anyMatch(r -> r.image() != null && r.imageH() > 80);
        if (!rightHasTallImg && activeChap.showcaseItems().length > 0) {
            int stripX = sx + RIGHT_PAGE_OFFSET;
            int stripY = sy + SPREAD_H - 42;                                // acima do numero da pagina
            g.fill(stripX - 2, stripY - 2, stripX + PAGE_COL_W, stripY + 22, PAPER_SHADE);
            g.fill(stripX - 2, stripY - 2, stripX + PAGE_COL_W, stripY - 1, PAPER_EDGE);
            g.pose().pushPose();
            g.pose().translate(stripX + 1, stripY, 0);
            g.pose().scale(0.65f, 0.65f, 1f);
            g.drawString(font, Component.translatable("gui.modtek.book.items"), 0, 0, INK_MUTED, false);
            g.pose().popPose();

            int count = Math.min(6, activeChap.showcaseItems().length);
            for (int i = 0; i < count; i++) {
                ItemStack st = resolveStack(activeChap.showcaseItems()[i]);
                if (st.isEmpty()) continue;
                int ix = stripX + 1 + i * 20;
                int iy = stripY + 6;
                boolean ihov = mouseX >= ix && mouseX < ix + 16 && mouseY >= iy && mouseY < iy + 16;
                g.fill(ix - 1, iy - 1, ix + 17, iy + 17, ihov ? CYAN : PAPER_EDGE);
                g.fill(ix, iy, ix + 16, iy + 16, ihov ? 0xFFFFFFFF : PAPER);
                g.renderItem(st, ix, iy);
                hoverSlots.add(new HoverSlot(ix, iy, st));
            }
        }

        // 4. Rodape de navegacao + Barra de progresso clicavel
        int navY = by + BOOK_H - 20;
        boolean prevEn = spread > 0;
        boolean nextEn = spread < maxSpread();
        boolean prevHov = prevEn && mx >= SPREAD_X && mx < SPREAD_X + 58 && my >= navY - by && my < navY - by + 14;
        boolean nextHov = nextEn && mx >= BOOK_W - 68 && mx < BOOK_W - 10 && my >= navY - by && my < navY - by + 14;

        drawNavButton(g, bx + SPREAD_X, navY, 58, 14, Component.translatable("gui.modtek.book.prev").getString(), prevEn, prevHov);
        drawNavButton(g, bx + BOOK_W - 68, navY, 58, 14, Component.translatable("gui.modtek.book.next").getString(), nextEn, nextHov);

        int barX = bx + SPREAD_X + 66;
        int barW = (bx + BOOK_W - 76) - barX;
        g.fill(barX, navY + 5, barX + barW, navY + 9, 0xFF0E141C);
        float pct = maxSpread() == 0 ? 1f : spread / (float) maxSpread();
        int fillW = Math.max(4, Math.round(barW * pct));
        g.fill(barX, navY + 5, barX + fillW, navY + 9, CYAN);
        g.fill(barX + fillW - 2, navY + 3, barX + fillW + 2, navY + 11, BRASS);

        // 5. Tooltip real dos itens da vitrine ao passar o mouse
        for (HoverSlot hs : hoverSlots) {
            if (mouseX >= hs.x() && mouseX < hs.x() + 16 && mouseY >= hs.y() && mouseY < hs.y() + 16) {
                g.renderTooltip(font, hs.stack(), mouseX, mouseY);
                break;
            }
        }

        super.render(g, mouseX, mouseY, partialTick);
    }

    /** Figura "vista 3D" do multibloco -> simulacao da Biblioteca que mostra a mesma maquina montando e funcionando. */
    private static final java.util.Map<String, String> LIVE = java.util.Map.of(
            "crystallizer_iso", "maquinas_do_mod/torre_cristalizacao", "supercritical_iso", "maquinas_do_mod/camara_supercritica",
            "arc_reactor_iso", "maquinas_do_mod/reator_arco", "electrochem_iso", "maquinas_do_mod/usina_eletroquimica");
    private final java.util.Map<String, com.modtek.simulation.client.SimPlayback> playbacks = new java.util.HashMap<>();

    /** Desenha a figura como simulacao 3D girando devagar; false se nao houver simulacao para ela. */
    private boolean live(GuiGraphics g, Row row, int x, int ry) {
        String path = row.image().getPath();
        String name = path.substring(path.lastIndexOf('/') + 1).replace(".png", "");
        String id = LIVE.get(name);
        if (id == null) return false;
        var sim = com.modtek.simulation.client.SimulationClient.byId(id).orElse(null);
        if (sim == null) return false;
        var pb = playbacks.computeIfAbsent(id, k -> new com.modtek.simulation.client.SimPlayback());
        pb.tick();
        int h = row.imageH();
        g.fill(x - 1, ry - 1, x + IMG_W + 1, ry + h + 1, PAPER_EDGE);
        g.fill(x, ry, x + IMG_W, ry + h, 0xFF1A2028);
        for (int gx = x; gx < x + IMG_W; gx += 8) g.fill(gx, ry, gx + 1, ry + h, 0x2235D6F0);
        for (int gy = ry; gy < ry + h; gy += 8) g.fill(x, gy, x + IMG_W, gy + 1, 0x2235D6F0);
        float yaw = 210f + (net.minecraft.Util.getMillis() % 36000L) / 100f;       // uma volta a cada 36 s
        g.enableScissor(x, ry, x + IMG_W, ry + h);
        com.modtek.simulation.client.SimulationScreen.render3d(g, sim, pb, x + IMG_W / 2f, ry + h / 2f + 2, Math.min(IMG_W, h) + 10,
                yaw, 28f, 1f, Integer.MAX_VALUE);
        g.disableScissor();
        return true;
    }

    private void renderPageContent(GuiGraphics g, List<Row> rows, int x, int y, int pageNum, boolean isLeft) {
        int line = 0;
        for (Row row : rows) {
            if (line + row.lines() > MAX_LINES) break;
            int ry = y + line * LINE_H;
            if (row.image() != null && live(g, row, x, ry)) {
                // ilustracao trocada pela simulacao 3D ao vivo (lista nova, area 5)
            } else if (row.image() != null) {
                // Moldura tecnica ao redor da ilustracao
                g.fill(x - 1, ry - 1, x + IMG_W + 1, ry + row.imageH() + 1, PAPER_EDGE);
                g.fill(x, ry, x + IMG_W, ry + row.imageH(), 0xFFFFFFFF);
                g.blit(row.image(), x, ry, IMG_W, row.imageH(), 0, 0,
                        IMG_W * TEX_SCALE, row.imageH() * TEX_SCALE, IMG_W * TEX_SCALE, row.imageH() * TEX_SCALE);
            } else {
                g.drawString(font, onPaper(row.text()), x, ry, INK, false);
            }
            line += row.lines();
        }
        // Numero discreto da pagina no canto inferior
        String num = String.valueOf(pageNum);
        int nx = isLeft ? x : (x + PAGE_COL_W - 6 - font.width(num));
        g.drawString(font, num, nx, y + SPREAD_H - 18, INK_MUTED, false);
    }

    private void drawCorner(GuiGraphics g, int x, int y) {
        g.fill(x, y, x + 8, y + 2, BRASS);
        g.fill(x, y, x + 2, y + 8, BRASS);
        g.fill(x + 2, y + 2, x + 4, y + 4, BRASS_DARK);
    }

    private void drawNavButton(GuiGraphics g, int x, int y, int w, int h, String label, boolean enabled, boolean hovered) {
        int border = !enabled ? 0xFF28313D : hovered ? CYAN : BRASS;
        int fill = !enabled ? 0xFF141A22 : hovered ? 0xFF23384D : 0xFF1C2736;
        g.fill(x, y, x + w, y + h, border);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, fill);
        int tw = font.width(label);
        g.drawString(font, label, x + (w - tw) / 2, y + 3, enabled ? 0xFFEAF2F8 : 0xFF556272, false);
    }
}
