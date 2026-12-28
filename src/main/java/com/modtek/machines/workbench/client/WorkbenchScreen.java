package com.modtek.machines.workbench.client;

import com.modtek.machines.workbench.AssemblyRecipe;
import com.modtek.machines.workbench.WorkbenchMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import static com.modtek.machines.workbench.WorkbenchMenu.*;

/** Bancada de Engenharia: grade 3x3 sobre a "planta tecnica" de papel, seta de latao e a peca montada. */
@OnlyIn(Dist.CLIENT)
public class WorkbenchScreen extends AbstractContainerScreen<WorkbenchMenu> {
    private static final int GRAFITE = 0xFF2A1C1E, CORPO = 0xFF503936, CORPO_LUZ = 0xFF7A5A4C, CORPO_SOMBRA = 0xFF382629;
    private static final int LATAO = 0xFFC89B54, LATAO_SOMBRA = 0xFF8A6630, PAPEL = 0xFFF2E6CF, PAPEL_SOMBRA = 0xFFD9C9A8, TINTA = 0xFF9DB3C8;

    public WorkbenchScreen(WorkbenchMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        imageWidth = 176;
        imageHeight = 186;
        inventoryLabelY = 10_000;
    }

    // ------------------------------------------------------------------ lista de montagens
    private static final int LIST_W = 138, ROWS = 9, ROW_H = 18, LIST_Y = 20;
    /** montavel agora primeiro, depois em ordem alfabetica. */
    private final java.util.List<AssemblyRecipe> recipes = new java.util.ArrayList<>();
    private final java.util.Map<AssemblyRecipe, Integer> can = new java.util.HashMap<>();
    private int scroll, refresh;

    @Override
    protected void init() {
        super.init();
        leftPos = Math.max(LIST_W + 2, (width - imageWidth + LIST_W) / 2);
        update();
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        if (++refresh % 10 == 0) update();
    }

    private void update() {
        if (minecraft == null || minecraft.level == null || minecraft.player == null) return;
        can.clear();
        recipes.clear();
        recipes.addAll(minecraft.level.getRecipeManager().getAllRecipesFor(com.modtek.core.ModRecipes.ASSEMBLY_TYPE.get()));
        for (AssemblyRecipe r : recipes) can.put(r, WorkbenchMenu.possible(r, minecraft.player.getInventory(), 64));
        recipes.sort(java.util.Comparator.comparing((AssemblyRecipe r) -> can.get(r) == 0).thenComparing(r -> out(r).getHoverName().getString()));
        scroll = Math.max(0, Math.min(scroll, recipes.size() - ROWS));
    }

    private ItemStack out(AssemblyRecipe r) {
        return r.getResultItem(minecraft.level.registryAccess());
    }

    /** Lista a esquerda da tela, para o JEI nao cobrir. */
    public net.minecraft.client.renderer.Rect2i listArea() {
        return new net.minecraft.client.renderer.Rect2i(leftPos - LIST_W, topPos, LIST_W, imageHeight);
    }

    @javax.annotation.Nullable
    private AssemblyRecipe at(double mx, double my) {
        int row = (int) Math.floor((my - topPos - LIST_Y) / ROW_H);
        if (mx < leftPos - LIST_W + 4 || mx >= leftPos - 8 || row < 0 || row >= ROWS || row + scroll >= recipes.size()) return null;
        return recipes.get(row + scroll);
    }

    private void list(GuiGraphics g, int mouseX, int mouseY) {
        int x = leftPos - LIST_W, y = topPos;
        g.fill(x, y, x + LIST_W - 1, y + imageHeight, GRAFITE);
        g.fill(x + 1, y + 1, x + LIST_W - 2, y + imageHeight - 1, LATAO_SOMBRA);
        g.fill(x + 2, y + 2, x + LIST_W - 3, y + imageHeight - 2, CORPO);
        com.modtek.core.client.GuiFx.fit(g, font, Component.translatable("gui.modtek.workbench.list"), x + 6, y + 7, LIST_W - 14, PAPEL);
        AssemblyRecipe over = at(mouseX, mouseY);
        for (int i = 0; i < ROWS && i + scroll < recipes.size(); i++) {
            AssemblyRecipe r = recipes.get(i + scroll);
            int n = can.getOrDefault(r, 0), ry = y + LIST_Y + i * ROW_H;
            g.fill(x + 4, ry, x + LIST_W - 8, ry + ROW_H - 1, r == over ? LATAO : GRAFITE);
            g.fill(x + 5, ry + 1, x + LIST_W - 9, ry + ROW_H - 2, n > 0 ? 0xFF3C4A3A : CORPO_SOMBRA);
            g.renderItem(out(r), x + 6, ry);
            com.modtek.core.client.GuiFx.clip(g, font, out(r).getHoverName(), x + 25, ry + 5, LIST_W - 36 - (n > 0 ? font.width(n + "x") : 0), n > 0 ? 0xFFFFFFFF : 0xFF9AA2AD);
            if (n > 0) com.modtek.core.client.GuiFx.clip(g, font, Component.literal(n + "x"), x + LIST_W - 9 - font.width(n + "x"), ry + 5, 24, 0xFF9FE07A);
        }
        int total = Math.max(ROWS, recipes.size()), h = ROWS * ROW_H, bar = Math.max(8, h * ROWS / total);
        int by = y + LIST_Y + (h - bar) * scroll / Math.max(1, total - ROWS);
        g.fill(x + LIST_W - 7, y + LIST_Y, x + LIST_W - 4, y + LIST_Y + h, GRAFITE);
        g.fill(x + LIST_W - 7, by, x + LIST_W - 4, by + bar, LATAO);
    }

    private void listTip(GuiGraphics g, int mouseX, int mouseY) {
        AssemblyRecipe r = at(mouseX, mouseY);
        if (r == null) return;
        java.util.List<Component> tip = new java.util.ArrayList<>();
        tip.add(out(r).getHoverName());
        java.util.Map<String, Integer> lack = new java.util.LinkedHashMap<>();
        for (var in : WorkbenchMenu.missing(r, minecraft.player.getInventory())) if (in.getItems().length > 0) lack.merge(in.getItems()[0].getHoverName().getString(), 1, Integer::sum);
        if (lack.isEmpty()) {
            tip.add(Component.translatable("gui.modtek.workbench.fill").withStyle(net.minecraft.ChatFormatting.GREEN));
            tip.add(Component.translatable("gui.modtek.workbench.batch", can.get(r)).withStyle(net.minecraft.ChatFormatting.AQUA));
        } else {
            tip.add(Component.translatable("gui.modtek.workbench.missing").withStyle(net.minecraft.ChatFormatting.GOLD));
            lack.forEach((name, n) -> tip.add(Component.literal(" " + n + "x " + name).withStyle(net.minecraft.ChatFormatting.GRAY)));
        }
        g.renderComponentTooltip(font, tip, mouseX, mouseY);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        AssemblyRecipe r = at(mx, my);
        if (r != null) {
            if (can.getOrDefault(r, 0) > 0) {
                com.modtek.core.ModNetwork.CHANNEL.sendToServer(new com.modtek.core.ModNetwork.FillAssemblyPacket(r.getId(), hasShiftDown() ? 64 : 0));
                minecraft.getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK, 1f));
                refresh = 5;
            }
            return true;
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double delta) {
        if (mx >= leftPos - LIST_W && mx < leftPos) {
            scroll = Math.max(0, Math.min(recipes.size() - ROWS, scroll - (int) Math.signum(delta)));
            return true;
        }
        return super.mouseScrolled(mx, my, delta);
    }

    @Override
    protected boolean hasClickedOutside(double mx, double my, int x, int y, int button) {
        return super.hasClickedOutside(mx, my, x, y, button) && !listArea().contains((int) mx, (int) my);
    }

    @Override
    protected void renderBg(GuiGraphics g, float pt, int mouseX, int mouseY) {
        int x = leftPos, y = topPos;
        list(g, mouseX, mouseY);
        com.modtek.core.client.GuiFrames.frame(g, x, y, imageWidth, imageHeight, com.modtek.core.client.GuiFrames.Family.MADEIRA);
        g.fill(x + 2, y + 18, x + imageWidth - 2, y + 19, CORPO_SOMBRA);
        // planta tecnica (papel) sob a grade, com quadriculado azul
        g.fill(x + GRID_X - 8, y + GRID_Y - 8, x + GRID_X + 62, y + GRID_Y + 62, PAPEL_SOMBRA);
        g.fill(x + GRID_X - 8, y + GRID_Y - 8, x + GRID_X + 61, y + GRID_Y + 61, PAPEL);
        for (int i = 0; i < 70; i += 6) {
            g.fill(x + GRID_X - 8 + i, y + GRID_Y - 8, x + GRID_X - 7 + i, y + GRID_Y + 61, TINTA & 0x55FFFFFF);
            g.fill(x + GRID_X - 8, y + GRID_Y - 8 + i, x + GRID_X + 61, y + GRID_Y - 7 + i, TINTA & 0x55FFFFFF);
        }
        for (int r = 0; r < 3; r++)
            for (int c = 0; c < 3; c++) recess(g, x + GRID_X + c * 18 - 1, y + GRID_Y + r * 18 - 1);
        // seta de latao e moldura da saida
        g.fill(x + 96, y + RESULT_Y + 7, x + 114, y + RESULT_Y + 9, LATAO);
        for (int k = 0; k < 4; k++) g.fill(x + 112 + k, y + RESULT_Y + 4 + k, x + 113 + k, y + RESULT_Y + 12 - k, LATAO);
        g.fill(x + RESULT_X - 5, y + RESULT_Y - 5, x + RESULT_X + 21, y + RESULT_Y + 21, LATAO);
        g.fill(x + RESULT_X - 4, y + RESULT_Y - 4, x + RESULT_X + 20, y + RESULT_Y + 20, CORPO_SOMBRA);
        recess(g, x + RESULT_X - 1, y + RESULT_Y - 1);
        for (int r = 0; r < 4; r++)
            for (int c = 0; c < 9; c++) recess(g, x + 7 + c * 18, y + INV_Y + r * 18 + (r == 3 ? 4 : 0) - 1);
    }

    private static void recess(GuiGraphics g, int x, int y) {
        g.fill(x, y, x + 18, y + 18, 0xFFAEB6C0);
        g.fill(x, y, x + 17, y + 17, GRAFITE);
        g.fill(x + 1, y + 1, x + 17, y + 17, CORPO_SOMBRA);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        com.modtek.core.client.GuiFx.fit(g, font, title, 8, 7, imageWidth - 16, PAPEL);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float pt) {
        renderBackground(g);
        super.render(g, mouseX, mouseY, pt);
        renderTooltip(g, mouseX, mouseY);
        listTip(g, mouseX, mouseY);
    }
}
