package com.modtek.colony.client;

import com.modtek.colony.AntForgeBlock;
import com.modtek.colony.AntRole;
import com.modtek.colony.AntSpec;
import com.modtek.core.ModNetwork;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

/** Tres linhas de escolha (classe, material, tamanho), o peso, a carga, o preco e o botao Forjar. */
public class AntForgeScreen extends Screen {
    private static final int W = 260, H = 190;
    private final BlockPos pos;
    private static AntSpec pick = AntSpec.basic(AntRole.CARRIER);

    private AntForgeScreen(BlockPos pos) {
        super(Component.translatable("block.modtek.ant_forge"));
        this.pos = pos;
    }

    public static void open(BlockPos pos) { Minecraft.getInstance().setScreen(new AntForgeScreen(pos)); }

    @Override
    protected void init() {
        int x = (width - W) / 2, y = (height - H) / 2;
        row(x, y + 22, AntRole.values(), pick.role(), r -> new AntSpec(r, pick.material(), pick.size()));
        row(x, y + 46, AntSpec.Material.values(), pick.material(), m -> new AntSpec(pick.role(), m, pick.size()));
        row(x, y + 70, AntSpec.Size.values(), pick.size(), z -> new AntSpec(pick.role(), pick.material(), z));
        addRenderableWidget(Button.builder(Component.translatable("gui.modtek.ant.forge"),
                b -> ModNetwork.CHANNEL.sendToServer(new ModNetwork.ForgeAntPacket(pos, pick.code()))).bounds(x + 80, y + H - 26, 100, 20).build());
    }

    private <T extends Enum<T>> void row(int x, int y, T[] all, T now, java.util.function.Function<T, AntSpec> set) {
        int w = (W - 16) / all.length;
        for (int i = 0; i < all.length; i++) {
            T v = all[i];
            Button b = Button.builder(AntSpec.name(v), k -> {
                pick = set.apply(v);
                rebuildWidgets();
            }).bounds(x + 8 + i * w, y, w - 2, 20).build();
            b.active = v != now;
            addRenderableWidget(b);
        }
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        renderBackground(g);
        int x = (width - W) / 2, y = (height - H) / 2;
        g.fill(x, y, x + W, y + H, 0xF0181B22);
        g.fill(x, y, x + W, y + 2, 0xFF35D6F0);
        g.drawCenteredString(font, title, width / 2, y + 8, 0xFFFFFF);
        g.drawCenteredString(font, Component.translatable("tooltip.modtek.ant.weight", AntSpec.kg(pick.weight()), AntSpec.kg(pick.capacity())), width / 2, y + 98, 0xFFC040);
        g.drawCenteredString(font, Component.translatable("gui.modtek.ant.stats", Math.round(pick.speed() * 100), pick.fe()), width / 2, y + 110, 0xA0E8FF);
        int line = y + 126;
        for (AntForgeBlock.Cost c : AntForgeBlock.cost(pick)) {
            boolean ok = minecraft.player != null && (minecraft.player.getAbilities().instabuild || c.have(minecraft.player) >= c.count());
            g.drawCenteredString(font, c.label(), width / 2, line, ok ? 0x80FF90 : 0xFF6060);
            line += 11;
        }
        super.render(g, mx, my, pt);
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
