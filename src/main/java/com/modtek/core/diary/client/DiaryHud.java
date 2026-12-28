package com.modtek.core.diary.client;

import com.modtek.ModTek;
import com.modtek.core.ModClientConfig;
import com.modtek.core.client.GuiFx;
import com.modtek.core.diary.Diary;
import com.modtek.sovereign.client.ModKeybinds;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.List;

/** O objetivo de agora no canto da tela: uma frase e os itens. E o unico aviso quando uma etapa fecha. [K] esconde. */
@OnlyIn(Dist.CLIENT)
@Mod.EventBusSubscriber(modid = ModTek.MOD_ID, value = Dist.CLIENT)
public final class DiaryHud {
    private static final int MIN_W = 138, SHOW = 5_000;
    private static Diary.Step last;
    private static long at = -SHOW;
    private static int W = MIN_W;

    private DiaryHud() {}

    static void finished(Diary.Step s) {
        last = s;
        at = Util.getMillis();
    }

    public static void toggle() {
        boolean on = !ModClientConfig.GOAL_HUD.get();
        ModClientConfig.GOAL_HUD.set(on);
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) mc.player.displayClientMessage(Component.translatable(on ? "hud.modtek.goal.on" : "hud.modtek.goal.off", ModKeybinds.GOAL.getTranslatedKeyMessage()), true);
    }

    @SubscribeEvent
    public static void render(RenderGuiEvent.Post e) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui || mc.options.renderDebug || mc.player.isSpectator() || mc.screen != null && !(mc.screen instanceof ChatScreen)) return;
        GuiGraphics g = e.getGuiGraphics();
        W = MIN_W;
        long age = Util.getMillis() - at;
        if (last != null && age < SHOW) {
            int slide = age < 200 ? (int) ((200 - age) * W / 200) : age > SHOW - 200 ? (int) ((age - SHOW + 200) * W / 200) : 0;
            card(g, 4 - slide, 4, 30, 0xFF7FE07A);
            g.renderItem(new ItemStack(Diary.item(last.icon)), 9 - slide, 11);
            DiaryScreen.tick(g, 21 - slide, 22);
            GuiFx.fit(g, mc.font, Component.translatable("hud.modtek.goal.done", Component.translatable(last.key() + ".short")), 30 - slide, 9, W - 30, 0xFF9FE07A);
            GuiFx.fit(g, mc.font, Component.translatable("hud.modtek.goal.prize"), 30 - slide, 20, W - 30, 0xFFFFD98A);
            return;
        }
        if (!ModClientConfig.GOAL_HUD.get() || !Diary.started(DiaryScreen.state)) return;
        Diary.Step s = Diary.current(DiaryScreen.state);
        if (s == null) return;
        List<ItemStack> needs = s.needs();
        W = Math.max(MIN_W, Math.min(190, mc.font.width(Component.translatable(s.key() + ".title")) + 12));
        card(g, 4, 4, 30, 0xFFFF9F1C);
        GuiFx.fit(g, mc.font, Component.translatable(s.key() + ".title"), 10, 8, W - 10, 0xFFF2E6CF);
        int x = 10;
        for (ItemStack n : needs) {
            g.pose().pushPose();
            g.pose().translate(x, 18, 0);
            g.pose().scale(.75f, .75f, 1f);
            g.renderItem(n, 0, 0);
            g.pose().popPose();
            if (mc.player.getInventory().contains(n)) DiaryScreen.tick(g, x + 7, 24);
            x += 17;
        }
        boolean prize = false;
        for (Diary.Step k : Diary.Step.values()) prize |= Diary.waiting(DiaryScreen.state, k);
        if (prize && Util.getMillis() / 700 % 2 == 0) {                                // premio esperando: o livro pisca no canto
            g.pose().pushPose();
            g.pose().translate(W - 12, 18, 0);
            g.pose().scale(.75f, .75f, 1f);
            g.renderItem(new ItemStack(Diary.item("engineer_diary")), 0, 0);
            g.pose().popPose();
        }
    }

    private static void card(GuiGraphics g, int x, int y, int h, int color) {
        g.fill(x, y, x + W, y + h, 0xB0181411);
        g.fill(x, y, x + 2, y + h, color);
    }
}
