package com.modtek.surgery.client;

import com.modtek.ModTek;
import com.modtek.core.ModNetwork;
import com.modtek.sovereign.client.ModKeybinds;
import com.modtek.sovereign.registry.ModSounds;
import com.modtek.surgery.BodyMind;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.List;

/** A voz da IA do corpo: cartoes no alto, a direita do visor. O painel do corpo guarda as ultimas falas. */
@Mod.EventBusSubscriber(modid = ModTek.MOD_ID, value = Dist.CLIENT)
public final class BodyVoice {
    private static final int W = 150, SHOWN = 3, KEEP = 24;

    public record Said(int kind, int color, String who, Component text, int at) {}

    private static final List<Said> LOG = new ArrayList<>();
    private static int tick;

    private BodyVoice() {}

    public static List<Said> log() { return LOG; }

    static void reset() { LOG.clear(); }

    public static void hear(ModNetwork.BodyVoicePacket p) {
        int cut = p.who().lastIndexOf('|');
        String who = cut < 0 ? p.who() : p.who().substring(0, cut) + " · " + com.modtek.ai.AiPersonality.byId(p.who().substring(cut + 1)).title().getString();
        add(new Said(p.kind(), p.color(), who, p.text(), tick));
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        mc.player.playSound(ModSounds.CHIME.get(), .25f, p.kind() == BodyMind.WARN ? .8f : p.kind() == BodyMind.IDEA ? 1.5f : 1.2f);
        if (!RigHud.on() && !(mc.screen instanceof BodyAiScreen)) mc.gui.getChat().addMessage(Component.literal("[" + who + "] ").append(p.text()));
    }

    /** O que o jogador escreveu, para a conversa ficar completa no painel. */
    static void mine(String text) { add(new Said(-1, 0xFFDCE6EE, "", Component.literal(text), -9999)); }

    private static void add(Said s) {
        LOG.add(s);
        if (LOG.size() > KEEP) LOG.remove(0);
    }

    private static int life(Said s) { return s.kind == BodyMind.IDEA ? 400 : 140; }

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent e) { if (e.phase == TickEvent.Phase.END && !Minecraft.getInstance().isPaused()) tick++; }

    @SubscribeEvent
    public static void onGui(RenderGuiEvent.Post e) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui || mc.options.renderDebug || !RigHud.on() || SurgeryScenes.running() || mc.screen instanceof BodyAiScreen || !PlayerBodyClientCache.isSynthetic(mc.player.getUUID())) return;
        GuiGraphics g = e.getGuiGraphics();
        int y = 26, n = 0;
        for (int i = LOG.size() - 1; i >= 0 && n < SHOWN; i--) {
            Said s = LOG.get(i);
            float age = tick + e.getPartialTick() - s.at, in = Mth.clamp(age / 6, 0, 1), out = Mth.clamp((life(s) - age) / 10, 0, 1);
            if (out <= 0) continue;
            n++;
            y += card(g, mc, s, g.guiWidth() - 10 - Math.round(W * in * in * (3 - 2 * in)), y, (int) (age * 2.5f), out) + 3;
        }
    }

    private static int card(GuiGraphics g, Minecraft mc, Said s, int x, int y, int letters, float alpha) {
        int c = s.kind == BodyMind.WARN ? 0xFFB347 : s.color & 0xFFFFFF, a = (int) (alpha * 255) << 24;
        if (alpha * 255 < 8) return 0;
        String full = s.text.getString();
        List<FormattedCharSequence> all = mc.font.split(Component.literal(full), (int) ((W - 16) / .75f)), now = mc.font.split(Component.literal(full.substring(0, Math.min(full.length(), letters))), (int) ((W - 16) / .75f));
        boolean ask = s.kind == BodyMind.IDEA && letters > full.length();
        int h = 14 + all.size() * 8 + (s.kind == BodyMind.IDEA ? 9 : 0);
        g.fill(x, y, x + W, y + h, (int) (alpha * 190) << 24 | 0x0B1218);
        g.fill(x, y, x + 2, y + h, a | c);
        boolean talking = letters < full.length();
        for (int i = 0; i < 4; i++) {                                                             // a voz oscila enquanto fala
            int k = talking ? 1 + (int) (3 * Math.abs(Mth.sin(tick * .7f + i * 1.7f))) : 1;
            g.fill(x + 6 + i * 2, y + 6 - k, x + 7 + i * 2, y + 6 + k, a | c);
        }
        line(g, mc, Component.literal(s.who).getVisualOrderText(), x + 17, y + 3, a | c);
        for (int i = 0; i < now.size(); i++) line(g, mc, now.get(i), x + 7, y + 11 + i * 8, a | 0xE8F2F6);
        if (ask) line(g, mc, Component.translatable("hud.modtek.voice.accept", ModKeybinds.BODY_ACCEPT.getTranslatedKeyMessage()).getVisualOrderText(), x + 7, y + 12 + all.size() * 8, a | c);
        return h;
    }

    private static void line(GuiGraphics g, Minecraft mc, FormattedCharSequence s, int x, int y, int color) {
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(.75f, .75f, 1);
        g.drawString(mc.font, s, 0, 0, color, false);
        g.pose().popPose();
    }
}
