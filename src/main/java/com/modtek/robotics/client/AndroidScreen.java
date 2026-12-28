package com.modtek.robotics.client;

import static com.modtek.datacenter.client.Era3Gui.*;

import com.modtek.ai.AiPersonality;
import com.modtek.robotics.AiAndroidEntity;
import com.modtek.robotics.AndroidMenu;
import com.modtek.robotics.MineJob;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/**
 * GUI propria do Androide Robotico:
 * - Cabecalho com nome, versao, chip de personalidade e perk ativo
 * - Barras de Vida e Bateria FE (%)
 * - 5 botoes de modo clicaveis (Seguir, Guardar, Sentinela, Fazenda, Operario)
 * - 9 slots reais da mochila interna
 */
@OnlyIn(Dist.CLIENT)
public class AndroidScreen extends AbstractContainerScreen<AndroidMenu> {
    private static final int W = 176, H = 178;
    private static final String[] MODES = {"Seguir", "Guard.", "Sent.", "Faz.", "Oper.", "Lenh."};

    public AndroidScreen(AndroidMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        imageWidth = W;
        imageHeight = H;
        inventoryLabelY = 85;
    }

    /** A coluna de minerios fica fora da janela: clicar nela nao larga o item da mao. */
    /** Dentro do corpo sobram quatro modos, que ocupam a linha toda. */
    private int modeX(int i) { return menu.wearing() ? 7 + (i - AiAndroidEntity.MODE_SENTINEL) * 41 : 7 + i * 28; }
    private int modeW() { return menu.wearing() ? 39 : 26; }

    @Override
    protected boolean hasClickedOutside(double mx, double my, int x, int y, int button) {
        return super.hasClickedOutside(mx, my, x, y, button) && !(mx >= x + W && mx < x + W + 48 && my >= y && my < y + 138);
    }

    @Override
    protected void renderBg(GuiGraphics g, float pt, int mouseX, int mouseY) {
        int x = leftPos, y = topPos;
        int mx = mouseX - x, my = mouseY - y;
        panel(g, x, y, W, H, com.modtek.core.client.GuiFrames.Family.CLINICA);

        AiAndroidEntity bot = menu.android;
        AiPersonality chip = bot != null ? bot.personality() : AiPersonality.ANALYST;
        int mode = bot != null ? bot.mode() : 0;
        float hpPct = bot != null ? Math.min(1f, bot.getHealth() / Math.max(1f, bot.getMaxHealth())) : 1f;
        float fePct = bot != null ? Math.min(1f, bot.energy() / (float) bot.maxEnergy()) : 0f;

        g.fill(x + 8, y + 14, x + W - 8, y + 15, 0xFF0C1620);                                 // experiencia ate o proximo nivel
        if (bot != null) g.fill(x + 8, y + 14, x + 8 + Math.round((W - 16) * bot.levelProgress()), y + 15, VERDE);
        // Status screen strip
        screen(g, x + 7, y + 16, W - 14, 24);
        text(g, font, chip.perkSummary(), x + 11, y + 19, chip.color, .5f);
        text(g, font, Component.literal("HP"), x + 11, y + 29, TEXTO, .5f);
        hbar(g, x + 23, y + 29, 54, 5, hpPct, hpPct < 0.3f ? VERMELHO : VERDE);
        text(g, font, Component.literal("FE " + Math.round(fePct * 100) + "%"), x + 84, y + 29, fePct < 0.15f ? VERMELHO : CIANO_CLARO, .5f);
        hbar(g, x + 116, y + 29, 48, 5, fePct, fePct < 0.15f ? VERMELHO : CIANO);

        // 6 clickable mode buttons
        for (int i = 0; i < AiAndroidEntity.MODES; i++) {
            if (menu.wearing() && i < AiAndroidEntity.MODE_SENTINEL) continue;                    // seguir e guardar sao de quem esta fora dele
            int bx = modeX(i), bw = modeW();
            int col = i == 2 ? VERMELHO : (i >= 3 ? AMBAR : CIANO);
            button(g, x + bx, y + 44, bw, 13, mode == i && !menu.wearing(), in(mx, my, bx, 44, bw, 13), col);
            centered(g, font, Component.literal(MODES[i]), x + bx + bw / 2, y + 48, TEXTO, .6f);
        }

        // o que minerar: dentro do corpo, a IA assume e voce assiste
        MineJob.Ore[] ores = MineJob.Ore.values();
        panel(g, x + W + 2, y, 46, 138, com.modtek.core.client.GuiFrames.Family.CLINICA);
        centered(g, font, Component.translatable("gui.modtek.android.mine"), x + W + 25, y + 6, TEXTO, .5f);
        for (int i = 0; i < ores.length; i++) {
            int bx = W + 6 + i % 2 * 20, by = 14 + i / 2 * 18;
            boolean ok = minecraft.level.dimension().equals(ores[i].dimension);
            button(g, x + bx, y + by, 18, 17, false, ok && in(mx, my, bx, by, 18, 17), ok ? AMBAR : 0xFF3A4450);
            g.renderItem(ores[i].icon(), x + bx + 1, y + by);
            if (!ok) g.fill(RenderType.guiGhostRecipeOverlay(), x + bx + 1, y + by + 1, x + bx + 17, y + by + 16, 0xB0101820);
        }
        button(g, x + W + 6, y + 123, 38, 11, false, in(mx, my, W + 6, 123, 38, 11), VERMELHO);
        centered(g, font, Component.translatable("gui.modtek.android.stop"), x + W + 25, y + 126, TEXTO, .5f);

        // Backpack slot backgrounds (9 slots at y=66)
        for (int i = 0; i < 9; i++) {
            int sx = x + 7 + i * 18, sy = y + 65;
            g.fill(sx, sy, sx + 18, sy + 18, 0xFF0C1620);
            g.fill(sx, sy, sx + 18, sy + 1, 0xFF284252);
            g.fill(sx, sy + 17, sx + 18, sy + 18, 0xFF284252);
        }
        // Player inventory slot backgrounds
        for (int r = 0; r < 3; r++) {
            for (int c = 0; c < 9; c++) {
                int sx = x + 7 + c * 18, sy = y + 95 + r * 18;
                g.fill(sx, sy, sx + 18, sy + 18, 0xFF101820);
            }
        }
        for (int c = 0; c < 9; c++) {
            int sx = x + 7 + c * 18, sy = y + 153;
            g.fill(sx, sy, sx + 18, sy + 18, 0xFF101820);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        AiAndroidEntity bot = menu.android;
        Component head = bot != null
                ? Component.literal(bot.aiName() + " v" + bot.aiVersion() + ".0 · ").append(bot.personality().title()).append(" · ").append(Component.translatable("gui.modtek.android.level", bot.skillLevel()))
                : title;
        com.modtek.core.client.GuiFx.fit(g, font, head, 8, 5, W - 16, TEXTO);
    }

    @Override
    public boolean mouseClicked(double mxd, double myd, int button) {
        if (button == 0 && minecraft != null && minecraft.gameMode != null) {
            int mx = (int) mxd - leftPos, my = (int) myd - topPos;
            for (int i = 0; i < MineJob.Ore.values().length; i++) if (in(mx, my, W + 6 + i % 2 * 20, 14 + i / 2 * 18, 18, 17)) {
                minecraft.gameMode.handleInventoryButtonClick(menu.containerId, AndroidMenu.MINE + i);
                return true;
            }
            if (in(mx, my, W + 6, 123, 38, 11)) {
                minecraft.gameMode.handleInventoryButtonClick(menu.containerId, AndroidMenu.STOP);
                return true;
            }
            for (int i = menu.wearing() ? AiAndroidEntity.MODE_SENTINEL : 0; i < AiAndroidEntity.MODES; i++) {
                if (in(mx, my, modeX(i), 44, modeW(), 13)) {
                    minecraft.gameMode.handleInventoryButtonClick(menu.containerId, i);
                    return true;
                }
            }
        }
        return super.mouseClicked(mxd, myd, button);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float pt) {
        renderBackground(g);
        super.render(g, mouseX, mouseY, pt);
        renderTooltip(g, mouseX, mouseY);
        for (int i = 0; i < MineJob.Ore.values().length; i++) if (in(mouseX - leftPos, mouseY - topPos, W + 6 + i % 2 * 20, 14 + i / 2 * 18, 18, 17)) {
            MineJob.Ore o = MineJob.Ore.values()[i];
            g.renderComponentTooltip(font, java.util.List.of(Component.translatable("gui.modtek.android.mine_tip", o.amount, o.label()),
                    Component.translatable(menu.wearing() ? "gui.modtek.android.mine_body" : "gui.modtek.android.mine_alone").withStyle(net.minecraft.ChatFormatting.GRAY)), mouseX, mouseY);
        }
        for (int i = menu.wearing() ? AiAndroidEntity.MODE_SENTINEL : 0; i < AiAndroidEntity.MODES && menu.android != null; i++) {
            if (!in(mouseX - leftPos, mouseY - topPos, modeX(i), 44, modeW(), 13)) continue;
            boolean has = menu.android.skilled();
            g.renderComponentTooltip(font, java.util.List.of(Component.translatable("gui.modtek.android.mode." + i),
                    Component.translatable("gui.modtek.android.skill." + i).withStyle(has ? net.minecraft.ChatFormatting.GREEN : net.minecraft.ChatFormatting.DARK_GRAY),
                    Component.translatable(has ? "gui.modtek.android.skill_on" : "gui.modtek.android.skill_off", AiAndroidEntity.SKILL_LEVEL).withStyle(net.minecraft.ChatFormatting.GRAY)), mouseX, mouseY);
        }
    }
}
