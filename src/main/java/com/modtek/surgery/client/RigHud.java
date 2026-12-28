package com.modtek.surgery.client;

import com.modtek.ModTek;
import com.modtek.core.ModClientConfig;
import com.modtek.robotics.AiAndroidEntity;
import com.modtek.surgery.Rig;
import com.modtek.surgery.Rig.Module;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;

import java.util.HashMap;
import java.util.Map;

/** O visor do corpo robotico: partida do sistema, escudo, nucleo, modulos e radar. E a bolha do escudo em volta de quem apanha. */
@Mod.EventBusSubscriber(modid = ModTek.MOD_ID, value = Dist.CLIENT)
public final class RigHud {
    /** Alcance do radar por Mk, em blocos. */
    private static final int[] RADAR = {0, 16, 24, 36, 48};
    private static final int BOOT = 70, HIT = 9;

    /** {carga, escudo, escudo maximo, tick do ultimo golpe, quebrou} por numero da entidade. */
    private static final Map<Integer, int[]> VITALS = new HashMap<>();
    private static int tick, boot = -1;
    private static boolean robot;
    private static float shown;

    private RigHud() {}

    static void reset() {
        VITALS.clear();
        robot = false;
        boot = -1;
        RigVision.reset();
        BodyVoice.reset();
    }

    static void receive(int id, int fe, int shield, int max) {
        int[] old = VITALS.get(id);
        boolean hit = old != null && shield < old[1] && max == old[2];
        VITALS.put(id, new int[]{fe, shield, max, hit ? tick : old == null ? -99 : old[3], hit ? shield == 0 ? 1 : 0 : old == null ? 0 : old[4]});
    }

    static boolean on() {
        try {
            return ModClientConfig.BODY_HUD.get();
        } catch (IllegalStateException notLoaded) {
            return true;
        }
    }

    /** Liga o sistema de novo (fotos de conferencia). */
    public static void restart() { robot = false; }

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent e) {
        Minecraft mc = Minecraft.getInstance();
        if (e.phase != TickEvent.Phase.END || mc.isPaused()) return;
        tick++;
        if (mc.player == null) return;
        boolean now = PlayerBodyClientCache.isSynthetic(mc.player.getUUID());
        if (!now) robot = false;
        else if (!robot && !SurgeryScenes.running() && mc.screen == null) {                      // espera o filme acabar
            robot = true;
            boot = 0;
            if (on()) mc.player.playSound(com.modtek.sovereign.registry.ModSounds.CHIME.get(), .5f, .7f);
        }
        if (boot >= 0 && ++boot > BOOT) boot = -1;
        if (tick % 200 == 0 && mc.level != null) VITALS.keySet().removeIf(id -> mc.level.getEntity(id) == null);
    }

    // ------------------------------------------------------------------ escudo sobre os coracoes
    @SubscribeEvent
    public static void onHearts(RenderGuiOverlayEvent.Post e) {
        if (!e.getOverlay().id().equals(VanillaGuiOverlay.PLAYER_HEALTH.id())) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui || !PlayerBodyClientCache.isSynthetic(mc.player.getUUID()) || !(mc.gui instanceof ForgeGui gui)) return;
        int[] v = VITALS.get(mc.player.getId());
        if (v == null || v[2] <= 0) return;
        GuiGraphics g = e.getGuiGraphics();
        int x = e.getWindow().getGuiScaledWidth() / 2 - 91, y = e.getWindow().getGuiScaledHeight() - gui.leftHeight + 3, w = 81, c = Rig.of(mc.player).power().color;
        gui.leftHeight += 8;
        shown += (v[1] / (float) v[2] - shown) * .2f;
        boolean down = v[1] == 0, flash = tick - v[3] < 4;
        g.fill(x, y, x + w, y + 6, 0xFF0B1016);
        g.fill(x + 1, y + 1, x + w - 1, y + 5, down && tick / 6 % 2 == 0 ? 0xFF5A1E1A : 0xFF1B232D);
        g.fill(x + 1, y + 1, x + 1 + Math.round((w - 2) * shown), y + 5, 0xFF000000 | (flash ? 0xFFFFFF : c));
        g.fill(x + 1, y + 1, x + 1 + Math.round((w - 2) * shown), y + 2, 0x66FFFFFF);
        for (int i = 1; i < 6; i++) g.fill(x + w * i / 6, y + 1, x + w * i / 6 + 1, y + 5, 0xFF0B1016);
    }

    // ------------------------------------------------------------------ visor
    @SubscribeEvent
    public static void onGui(RenderGuiEvent.Post e) {
        Minecraft mc = Minecraft.getInstance();
        Player p = mc.player;
        if (p == null || mc.options.hideGui || mc.options.renderDebug || !on() || SurgeryScenes.running() || !PlayerBodyClientCache.isSynthetic(p.getUUID())) return;
        GuiGraphics g = e.getGuiGraphics();
        float pt = e.getPartialTick();
        int w = g.guiWidth(), h = g.guiHeight();
        Rig r = Rig.of(p);
        int c = r.power().color;
        int[] v = VITALS.get(p.getId());
        float open = boot < 0 ? 1 : Mth.clamp((boot + pt) / 26, 0, 1);
        open = open * open * (3 - 2 * open);
        corners(g, w, h, open, c);
        if (v != null && tick - v[3] < HIT) {                                                     // golpe no escudo: as bordas acendem
            float k = 1 - (tick + pt - v[3]) / HIT;
            int a = (int) (k * (v[4] == 1 ? 150 : 80)) << 24, rgb = v[4] == 1 ? 0xFF4A3C : c;
            g.fillGradient(0, 0, w, 26, a | rgb, rgb);
            g.fillGradient(0, h - 26, w, h, rgb, a | rgb);
        }
        if (boot >= 0) boot(g, mc.font, w, h, boot + pt, r, c);
        if (boot < 0 || boot > 40) panel(g, mc, p, w, h, r, c, v, pt);
    }

    private static void corners(GuiGraphics g, int w, int h, float open, int c) {
        int m = Math.round(Mth.lerp(open, Math.min(w, h) * .36f, 4)), len = 16, col = (int) (90 + 120 * (1 - open)) << 24 | c;
        for (int sx = 0; sx < 2; sx++) for (int sy = 0; sy < 2; sy++) {
            int x = sx == 0 ? m : w - m, y = sy == 0 ? m : h - m, dx = sx == 0 ? 1 : -1, dy = sy == 0 ? 1 : -1;
            g.fill(Math.min(x, x + dx * len), Math.min(y, y + dy), Math.max(x, x + dx * len), Math.max(y, y + dy), col);
            g.fill(Math.min(x, x + dx), Math.min(y + dy, y + dy * len), Math.max(x, x + dx), Math.max(y + dy, y + dy * len), col);
        }
    }

    /** Partida: uma linha varre a tela e cada sistema se apresenta. */
    private static void boot(GuiGraphics g, Font f, int w, int h, float t, Rig r, int c) {
        float out = Mth.clamp((BOOT - t) / 12, 0, 1);
        if (t < 24) {
            int y = Math.round(h * t / 24);
            g.fillGradient(0, Math.max(0, y - 40), w, y, c, 0x50000000 | c);
            g.fill(0, y, w, y + 1, 0xD0000000 | c);
        }
        int a = (int) (out * 255);
        if (a < 8) return;
        int x = w / 2 - 70, y = h / 2 - 46, n = 0;
        g.drawString(f, Component.translatable("hud.modtek.rig.boot"), x, y, a << 24 | c, true);
        int mods = 0;
        for (Module m : Module.values()) if (r.active(m) > 0) mods++;
        Component[] lines = {Component.translatable("hud.modtek.rig.core", Component.translatable("gui.modtek.rig.core." + r.core())), Component.translatable("hud.modtek.rig.battery", RobotBodyClient.battery),
                Component.translatable("hud.modtek.rig.modules", mods), Component.translatable("hud.modtek.rig.ready")};
        for (Component line : lines) {
            float at = t - 10 - n * 9;
            if (at > 0) {
                String s = line.getString();
                g.drawString(f, s.substring(0, Math.min(s.length(), (int) (at * 4))), x, y + 14 + n * 11, a << 24 | (n == 3 ? 0x7CE0A0 : 0xE8F2F6), true);
            }
            n++;
        }
    }

    public static String fe(int v) {
        return v >= 1_000_000 ? String.format("%.1fM", v / 1e6) : v >= 10_000 ? v / 1000 + "k" : "" + v;
    }

    /** Canto de baixo, a direita: radar (com o Sensor), nucleo e modulos. */
    private static void panel(GuiGraphics g, Minecraft mc, Player p, int w, int h, Rig r, int c, int[] v, float pt) {
        int lv = r.active(Module.SENSOR), edge = w - 10;
        if (lv > 0 && RobotBodyClient.battery > 0) {
            radar(g, mc, p, w - 34, h - 34, 23, RADAR[lv], c, pt);
            edge = w - 64;
        }
        int have = v == null ? 0 : v[0];
        Component core = Component.translatable("gui.modtek.rig.core." + r.core());
        int down = com.modtek.surgery.BodyLink.asleep(r);                                         // o que os servidores da base emprestam, ou o que dormiu sem eles
        if (down > 0) small(g, mc.font, Component.translatable("hud.modtek.rig.asleep", down), edge, h - 41, 0xFFFFB347);
        else if (r.extra() > 0) small(g, mc.font, Component.translatable("hud.modtek.rig.lent", r.extra()), edge, h - 41, 0xFF7CE0A0);
        small(g, mc.font, core, edge, h - 33, 0xFF000000 | c);
        small(g, mc.font, Component.literal(fe(have) + " / " + fe(r.power().capacity) + " FE"), edge, h - 25, 0xFFE8F2F6);
        int n = 0;
        for (Module m : Module.values()) {                                                        // os ligados que agem sozinhos, ate 7
            if (r.active(m) == 0 || m.used) continue;
            int x = edge - 11 - n % 7 * 11, y = h - 17;
            if (n++ >= 7) break;
            icon(g, m, x, y, .6f);
            for (int k = 0; k < r.level(m); k++) g.fill(x + 1 + k * 2, h - 6, x + 2 + k * 2, h - 5, 0xFF000000 | c);
        }
        Module now = RigVision.selected();                                                        // o que a tecla aciona
        if (now == null) return;
        Component name = Component.translatable("gui.modtek.rig.module." + now.id()), key = Component.literal("[" + com.modtek.sovereign.client.ModKeybinds.MODULE.getTranslatedKeyMessage().getString() + "]");
        int y = h - 62;
        icon(g, now, w - 26, y - 4, 1);
        small(g, mc.font, name, w - 30, y - 2, 0xFFE8F2F6);
        small(g, mc.font, key, w - 30, y + 6, 0xFF000000 | c);
    }

    private static void icon(GuiGraphics g, Module m, int x, int y, float k) {
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(k, k, 1);
        g.renderItem(new ItemStack(m.item()), 0, 0);
        g.pose().popPose();
    }

    private static void small(GuiGraphics g, Font f, Component s, int right, int y, int color) {
        g.pose().pushPose();
        g.pose().translate(right - f.width(s) * .75f, y, 0);
        g.pose().scale(.75f, .75f, 1);
        g.drawString(f, s, 0, 0, color, true);
        g.pose().popPose();
    }

    private static void radar(GuiGraphics g, Minecraft mc, Player p, int cx, int cy, int rad, int range, int c, float pt) {
        for (int y = -rad; y <= rad; y++) {
            int half = (int) Math.sqrt(rad * rad - y * y), in = Math.abs(y) >= rad - 1 ? 0 : (int) Math.sqrt((rad - 1) * (rad - 1) - y * y);
            g.fill(cx - half, cy + y, cx + half + 1, cy + y + 1, 0xA00B1218);
            g.fill(cx - half, cy + y, cx - in + 1, cy + y + 1, 0xFF000000 | c);
            g.fill(cx + in, cy + y, cx + half + 1, cy + y + 1, 0xFF000000 | c);
        }
        g.fill(cx - rad + 3, cy, cx + rad - 2, cy + 1, 0x40000000 | c);
        g.fill(cx, cy - rad + 3, cx + 1, cy + rad - 2, 0x40000000 | c);
        float a = (tick + pt) * .09f;                                                             // varredura
        for (int k = 0; k < 10; k++) for (int i = 3; i < rad - 1; i++) {
            int x = cx + Math.round(Mth.sin(a - k * .05f) * i), y = cy - Math.round(Mth.cos(a - k * .05f) * i);
            g.fill(x, y, x + 1, y + 1, (10 - k) * 9 << 24 | c);
        }
        float yaw = p.getViewYRot(pt) * Mth.DEG_TO_RAD, sin = Mth.sin(yaw), cos = Mth.cos(yaw);
        for (var e : mc.level.entitiesForRendering()) {
            if (e == p || !(e instanceof LivingEntity l) || !l.isAlive() || l.isInvisible() || l instanceof net.minecraft.world.entity.decoration.ArmorStand) continue;
            double dx = l.getX() - p.getX(), dz = l.getZ() - p.getZ();
            if (dx * dx + dz * dz > range * range || Math.abs(l.getY() - p.getY()) > 24) continue;
            float k = (rad - 4f) / range;                                                         // para cima = para onde o jogador olha
            int x = cx + Math.round((float) (-dx * cos - dz * sin) * k), y = cy - Math.round((float) (-dx * sin + dz * cos) * k);
            int col = l instanceof Enemy ? 0xFFFF4A3C : l instanceof Player || l instanceof AiAndroidEntity ? 0xFFFFFFFF : l instanceof Animal ? 0xFF6FCF7A : 0xFFFFD06A;
            g.fill(x - 1, y - 1, x + 1, y + 1, col);
        }
        g.fill(cx - 1, cy - 1, cx + 2, cy + 2, 0xFFFFFFFF);
    }

    // ------------------------------------------------------------------ bolha
    @SubscribeEvent
    public static void onBody(RenderLivingEvent.Post<?, ?> e) {
        LivingEntity who = e.getEntity();
        if (who instanceof Player) bubble(who, e.getPoseStack(), e.getMultiBufferSource(), e.getPartialTick());
    }

    /** Casca de placas: acende por um instante a cada golpe; ao quebrar, as placas voam. */
    public static void bubble(LivingEntity who, PoseStack ps, net.minecraft.client.renderer.MultiBufferSource buf, float pt) {
        int[] v = VITALS.get(who.getId());
        if (v == null || tick - v[3] >= HIT) return;
        float t = (tick + pt - v[3]) / HIT, k = 1 - t, size = v[4] == 1 ? 1 + t * .9f : 1 + .04f * k;
        int c = Rig.of(who).power().color;
        VertexConsumer vc = buf.getBuffer(RenderType.lightning());
        Matrix4f m = ps.last().pose();
        int rows = 7, cols = 12;
        for (int i = 0; i < rows; i++) for (int j = 0; j < cols; j++) {
            float a = (.12f + .1f * ((i * 5 + j * 7 + v[3]) % 5)) * k * k;
            for (int q = 0; q < 4; q++) {
                float la = Mth.PI * (i + (q > 1 ? .94f : .06f)) / rows, lo = Mth.TWO_PI * (j + (q == 1 || q == 2 ? .96f : .04f)) / cols + (i & 1) * .26f;
                vc.vertex(m, Mth.sin(la) * Mth.cos(lo) * .85f * size, who.getBbHeight() / 2 + Mth.cos(la) * 1.25f * size, Mth.sin(la) * Mth.sin(lo) * .85f * size).color(c >> 16 & 255, c >> 8 & 255, c & 255, (int) (a * 255)).endVertex();
            }
        }
    }
}
