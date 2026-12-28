package com.modtek.robotics.client;

import com.modtek.ModTek;
import com.modtek.robotics.BodySkin;
import com.modtek.robotics.RobotTraits;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.Map;

/**
 * O robo por baixo da skin. Tudo e pintado na propria textura 64x64, ponto a ponto, entao acompanha o corpo em qualquer pose:
 * uma copia da skin com a pele rasgada e o metal a mostra, e por cima camadas que brilham no escuro (olhos, LED, luzes do
 * metal, veias de metal liquido).
 */
@OnlyIn(Dist.CLIENT)
public final class RobotSkin {
    public static final int BLUE = 0x5BB8FF, YELLOW = 0xFFC83A, RED = 0xFF3B30;

    /**
     * Como o corpo esta agora. {@code wear}: 0 inteiro a 5 so o robo; {@code led}: cor da tempora; {@code metal}: quanto as
     * veias brilham; {@code open}: arma armada; {@code fly}: propulsores ligados; {@code weak}: bateria no fim.
     */
    public record State(int wear, int led, float metal, boolean open, boolean fly, boolean weak, float time, com.modtek.surgery.Rig rig) {
        public State(int wear, int led, float metal, boolean open, boolean fly, boolean weak, float time) { this(wear, led, metal, open, fly, weak, time, com.modtek.surgery.Rig.NONE); }

        public static final State CALM = new State(0, BLUE, 0, false, false, false, 20);
    }

    /** Pedaco do corpo na textura: canto da camada de baixo, canto da de cima, medidas. */
    private record Box(String part, int u, int v, int hu, int hv, int w, int h, int d) {}

    private static final Box[] WIDE = boxes(4), THIN = boxes(3);
    private static final Map<String, ResourceLocation> MADE = new HashMap<>();

    private RobotSkin() {}

    private static Box[] boxes(int arm) {
        return new Box[]{new Box("head", 0, 0, 32, 0, 8, 8, 8), new Box("body", 16, 16, 16, 32, 8, 12, 4), new Box("rarm", 40, 16, 40, 32, arm, 12, 4),
                new Box("larm", 32, 48, 48, 48, arm, 12, 4), new Box("rleg", 0, 16, 0, 32, 4, 12, 4), new Box("lleg", 16, 48, 0, 48, 4, 12, 4)};
    }

    /** Estagio do estrago pela vida, de 0 a 1. */
    public static final int BARE = 5;

    /** Quanto da camada de metal liquido ja se foi: 0 inteira, 5 = so o robo de metal. */
    public static int coat(float metal) { return metal > .8f ? 0 : metal > .6f ? 1 : metal > .4f ? 2 : metal > .2f ? 3 : metal > .01f ? 4 : BARE; }

    /** Corpo pintado: sem a camada de fora, as cores somem no aco. */
    public static AndroidModel.Look bare(AndroidModel.Look k, State s) {
        if (s.wear == 0) return k;
        float t = s.wear / (float) BARE;
        return new AndroidModel.Look(steel(k.body(), 0x6A7480, t), steel(k.trim(), 0x48515B, t), s.wear >= 4 ? 0xFFFF3B30 : k.primary(), s.wear >= 4 ? 0xFFFF8A80 : k.accent(), k.style());
    }

    private static int steel(int c, int to, float t) { return 0xFF000000 | com.modtek.core.client.Fx.mix(c & 0xFFFFFF, to, t) & 0xFFFFFF; }

    public static int wear(float hp) { return hp > .8f ? 0 : hp > .6f ? 1 : hp > .4f ? 2 : hp > .2f ? 3 : 4; }

    public static void clear() {
        for (ResourceLocation r : MADE.values()) Minecraft.getInstance().getTextureManager().release(r);
        MADE.clear();
    }

    // ------------------------------------------------------------------ desenho
    /** Desenha o corpo com o modelo ja na pose certa. */
    public static void draw(PoseStack ps, MultiBufferSource buf, PlayerModel<?> m, String id, RobotTraits t, State s, int light, int overlay) {
        ResourceLocation skin = body(id, t, s);
        if (skin == null) return;
        if (s.weak) {                                                                          // sem bateria a cabeca da uns trancos
            float k = s.time % 74;
            if (k < 7) {
                m.head.zRot += Mth.sin(k * 2.6f) * .16f;
                m.head.yRot += Mth.sin(k * 3.7f) * .12f;
                m.hat.copyFrom(m.head);
            }
        }
        m.setAllVisible(true);
        m.renderToBuffer(ps, buf.getBuffer(RenderType.entityTranslucent(skin)), light, overlay, 1f, 1f, 1f, 1f);
        if (s.open) flaps(ps, buf, m.rightArm, id, light);
        glow(ps, buf, m, id, t, s);
        RigParts.all(ps, buf, m, s.rig, false, light);
    }

    /** O braco sozinho, em primeira pessoa. */
    public static void arm(PoseStack ps, MultiBufferSource buf, ModelPart arm, ModelPart sleeve, String id, RobotTraits t, State s, int light) {
        ResourceLocation skin = body(id, t, s);
        if (skin == null) return;
        VertexConsumer vc = buf.getBuffer(RenderType.entityTranslucent(skin));
        arm.render(ps, vc, light, OverlayTexture.NO_OVERLAY);
        sleeve.render(ps, vc, light, OverlayTexture.NO_OVERLAY);
        VertexConsumer lights = buf.getBuffer(RenderType.entityTranslucentEmissive(mask("lights", id, t, s)));
        lit(ps, lights, arm, sleeve, t.glow(), 1f);
        if (s.metal > .02f) lit(ps, buf.getBuffer(RenderType.entityTranslucentEmissive(veins(id, s.time))), arm, sleeve, 0xE6F2FA, s.metal);
    }

    private static void lit(PoseStack ps, VertexConsumer vc, ModelPart a, ModelPart b, int rgb, float alpha) {
        for (ModelPart p : new ModelPart[]{a, b}) p.render(ps, vc, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, (rgb >> 16 & 255) / 255f, (rgb >> 8 & 255) / 255f, (rgb & 255) / 255f, alpha);
    }

    private static void glow(PoseStack ps, MultiBufferSource buf, PlayerModel<?> m, String id, RobotTraits t, State s) {
        boolean eyes = s.time % 170 >= 4 && !(s.weak && Mth.sin(s.time * .9f) + Mth.sin(s.time * 2.3f) > .5f);      // piscam como uma tela; sem bateria, falham
        if (eyes) {
            lit(ps, buf.getBuffer(RenderType.entityTranslucentEmissive(mask("eyes", id, t, s))), m.head, m.hat, 0xFFFFFF, 1f);
            lit(ps, buf.getBuffer(RenderType.eyes(mask("halo", id, t, s))), m.head, m.hat, 0xFFFFFF, 1f);
        }
        int c = t.glow();
        m.renderToBuffer(ps, buf.getBuffer(RenderType.entityTranslucentEmissive(mask("lights", id, t, s))), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY,
                (c >> 16 & 255) / 255f, (c >> 8 & 255) / 255f, (c & 255) / 255f, 1f);
        if (t.level() >= RobotTraits.ANDROID) {
            float p = s.led == BLUE ? 1f : .55f + .45f * Mth.sin(s.time * (s.led == RED ? .5f : .25f));
            lit(ps, buf.getBuffer(RenderType.entityTranslucentEmissive(mask("led", id, t, s))), m.head, m.hat, s.led == BLUE && t.light() != 0 ? t.light() : s.led, Math.max(.15f, p));
        }
        if (s.metal > .02f) {
            VertexConsumer v = buf.getBuffer(RenderType.entityTranslucentEmissive(veins(id, s.time)));
            lit(ps, v, m.rightArm, m.rightSleeve, 0xE6F2FA, s.metal);
            lit(ps, v, m.leftArm, m.leftSleeve, 0xE6F2FA, s.metal);
        }
    }

    /** Duas placas de pele do antebraco direito, abertas para a arma sair. */
    private static void flaps(PoseStack ps, MultiBufferSource buf, ModelPart arm, String id, int light) {
        ResourceLocation skin = BodySkins.get(id);
        if (skin == null) return;
        int w = BodySkin.slim(id) ? 3 : 4;
        VertexConsumer vc = buf.getBuffer(RenderType.entityCutoutNoCull(skin));
        ps.pushPose();
        arm.translateAndRotate(ps);
        for (int side = 0; side < 2; side++) {
            ps.pushPose();
            if (side == 0) {                                                                   // face de fora
                ps.translate((1 - w) / 16f, 3 / 16f, 0);
                ps.mulPose(Axis.ZP.rotationDegrees(48));
                quad(ps, vc, light, 0, 0, -2 / 16f, 0, 0, 4 / 16f, 5 / 16f, 40, 25, 4, 5);
            } else {                                                                           // face de tras
                ps.translate((1 - w) / 16f, 3 / 16f, 2 / 16f);
                ps.mulPose(Axis.XP.rotationDegrees(48));
                quad(ps, vc, light, 0, 0, 0, w / 16f, 0, 0, 5 / 16f, 40 + 8 + w, 25, w, 5);
            }
            ps.popPose();
        }
        ps.popPose();
    }

    private static void quad(PoseStack ps, VertexConsumer vc, int light, float x, float y, float z, float dx, float dy, float dz, float h, float u, float v, float uw, float vh) {
        Matrix4f p = ps.last().pose();
        Matrix3f n = ps.last().normal();
        float[][] c = {{0, 0}, {1, 0}, {1, 1}, {0, 1}};
        for (float[] k : c) vc.vertex(p, x + dx * k[0], y + dy * k[0] + h * k[1], z + dz * k[0]).color(255, 255, 255, 255).uv((u + uw * k[0]) / 64f, (v + vh * k[1]) / 64f)
                .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(n, 0, 1, 0).endVertex();
    }

    // ------------------------------------------------------------------ texturas
    private interface Dot { void at(Box b, int x, int y, int z, char face, int u, int v, int hu, int hv); }

    /** Passa por todos os pontos da superficie. x: da direita do corpo para a esquerda; y: para baixo; z: da frente para tras. */
    private static void each(boolean slim, Dot f) {
        for (Box b : slim ? THIN : WIDE) {
            for (int j = 0; j < b.h; j++) {
                for (int i = 0; i < b.w; i++) {
                    put(f, b, i, j, 0, 'F', b.d + i, b.d + j);
                    put(f, b, b.w - 1 - i, j, b.d - 1, 'B', 2 * b.d + b.w + i, b.d + j);
                }
                for (int k = 0; k < b.d; k++) {
                    put(f, b, 0, j, b.d - 1 - k, 'R', k, b.d + j);
                    put(f, b, b.w - 1, j, k, 'L', b.d + b.w + k, b.d + j);
                }
            }
            for (int k = 0; k < b.d; k++) for (int i = 0; i < b.w; i++) {
                put(f, b, i, 0, b.d - 1 - k, 'T', b.d + i, k);
                put(f, b, i, b.h - 1, b.d - 1 - k, 'D', b.d + b.w + i, k);
            }
        }
    }

    private static void put(Dot f, Box b, int x, int y, int z, char face, int du, int dv) { f.at(b, x, y, z, face, b.u + du, b.v + dv, b.hu + du, b.hv + dv); }

    /** Onde a pele rasga: pedaco, centro, e o raio em cada estagio. */
    private record Tear(String part, float x, float y, float z, float... r) {}

    private static final Tear[] TEARS = {
            new Tear("head", 7.6f, 5.4f, .4f, 1.5f, 2.6f, 4.1f, 5.4f), new Tear("rarm", .2f, 7f, 1f, 1.6f, 2.5f, 3.6f, 5.4f), new Tear("larm", 3.6f, 3f, 1f, 0, 1.9f, 3f, 4.8f),
            new Tear("body", 2f, 3f, 0f, 0, 1.8f, 2.7f, 3.8f), new Tear("body", 6.4f, 9f, 0f, 0, 0, 1.8f, 3f), new Tear("body", 4f, 6f, 4f, 0, 0, 2f, 3.6f),
            new Tear("rleg", 1f, 3f, 0f, 0, 1.6f, 2.7f, 4.2f), new Tear("lleg", 3f, 8f, 0f, 1.3f, 1.9f, 2.9f, 4.4f)};

    /** Menor que 0: metal a mostra. De 0 a .8: beirada queimada. */
    private static float tear(Box b, int x, int y, int z, RobotTraits t, int wear, boolean open, boolean fly) {
        float jag = ((x * 7 + y * 13 + z * 5) % 5) * .2f - .4f, best = 9;
        if (wear >= BARE) return -1;
        if (wear > 0) for (Tear k : TEARS) {
            float r = k.r[wear - 1];
            if (r <= 0 || !k.part.equals(b.part)) continue;
            float dx = x + .5f - k.x, dy = y + .5f - k.y, dz = z + .5f - k.z;
            best = Math.min(best, Mth.sqrt(dx * dx + dy * dy + dz * dz) - r + jag);
        }
        if (t.level() >= RobotTraits.ARM && b.part.equals("larm")) best = Math.min(best, 2.6f - y + jag);
        if (t.level() >= RobotTraits.FACE && b.part.equals("head")) best = Math.min(best, Math.max(Math.max(4 - x + ((y & 3) == 1 ? 1 : 0), z - 4f), 2 - y) - (x >= 4 && z < 5 && y >= 2 ? .5f : 0));
        if (open && b.part.equals("rarm")) best = Math.min(best, y >= 5 && y <= 9 ? -1 : 9);
        if (fly && b.part.equals("body") && z == b.d - 1 && x >= 1 && x <= 6 && y >= 2 && y <= 8) best = -1;
        if (fly && b.part.endsWith("leg") && y >= 10) best = -1;
        return best;
    }

    private static boolean nape(Box b, int x, int y, char face) { return b.part.equals("head") && face == 'B' && x >= 2 && x <= 5 && y >= 5; }

    private static boolean ledSpot(Box b, int y, int z, char face) { return b.part.equals("head") && face == 'R' && z == 2 && y == 3; }

    /** Luz do metal neste ponto? So conta onde a pele abriu. */
    private static boolean lamp(Box b, int x, int y, int z, char face, long eyes, RobotTraits t) {
        if (nape(b, x, y, face)) return y == 6 && x >= 3 && x <= 4;
        return switch (b.part) {
            case "head" -> false;
            case "body" -> face == 'F' && x >= 1 && x <= 2 && y >= 2 && y <= 4 || face == 'B' && (x == 2 || x == 5) && y >= 3 && y <= 7;
            case "rarm" -> face == 'R' && z == 1 && y >= 5 && y <= 8 || face == 'F' && y == 7;
            case "larm" -> face == 'L' && z == 1 && y >= 4 && y <= 8 || face == 'F' && y == 8 && x > 0;
            default -> face == 'F' && x == 1 && y >= 2 && y <= 4 || face == 'F' && y == 8 && x > 0 || face == 'D' && x > 0 && z > 0 && x < 3 && z < 3;
        };
    }

    private static int metal(Box b, int x, int y, int z, char face) {
        int c = switch (face) { case 'T' -> 0x8C98A4; case 'D' -> 0x3F474F; case 'F', 'B' -> 0x727E8A; default -> 0x66717C; };
        if (b.part.equals("head") && face == 'F') {                                           // caveira: orbita funda e dentes
            if (y == 6) return (x & 1) == 0 ? 0xB9C4CE : 0x2A3036;
            if (y == 7) return 0x55606A;
            if (y == 3) return 0x8C98A4;
        }
        return switch (y & 3) { case 0 -> shade(c, 1.18f); case 3 -> shade(c, .62f); default -> c; };
    }

    private static int shade(int rgb, float k) {
        return Math.min(255, (int) ((rgb >> 16 & 255) * k)) << 16 | Math.min(255, (int) ((rgb >> 8 & 255) * k)) << 8 | Math.min(255, (int) ((rgb & 255) * k));
    }

    /** Encaixes das placas da pele: pescoco, ombro, cotovelo, joelho. */
    private static boolean seam(Box b, int x, int y, char face) {
        if (face == 'T' || face == 'D') return false;
        return switch (b.part) {
            case "head" -> false;
            case "body" -> y == 0 && x >= 2 && x <= 5;
            case "rarm", "larm" -> y == 2 || y == 6;
            default -> y == 6;
        };
    }

    public static long eyes(String id, RobotTraits t) {
        if (t.eyes() != RobotTraits.AUTO) return t.eyes();
        byte[] px = BodySkins.pixels(id);
        return px == null ? 0 : RobotTraits.findEyes(px);
    }

    @Nullable
    private static ResourceLocation body(String id, RobotTraits t, State s) {
        byte[] src = BodySkins.pixels(id);
        if (src == null) return null;
        String key = "body_" + id + "_" + t.level() + s.wear + (s.open ? "o" : "") + (s.fly ? "f" : "");
        ResourceLocation have = MADE.get(key);
        if (have != null) return have;
        byte[] px = src.clone();
        each(BodySkin.slim(id), (b, x, y, z, face, u, v, hu, hv) -> {
            float k = tear(b, x, y, z, t, s.wear, s.open, s.fly);
            boolean hat = alpha(px, hu, hv) >= 128;
            if (k < 0 || nape(b, x, y, face)) {
                set(px, u, v, metal(b, x, y, z, face));
                px[(hv * 64 + hu) * 4 + 3] = 0;
            } else if (k < .8f && (s.wear > 0 || t.level() >= RobotTraits.ARM) || t.level() >= RobotTraits.ANDROID && seam(b, x, y, face)) {
                float dark = k < .8f ? .45f : .68f;
                set(px, u, v, shade(get(src, u, v), dark));
                if (hat) set(px, hu, hv, shade(get(src, hu, hv), dark));
            } else if (ledSpot(b, y, z, face) && t.level() >= RobotTraits.ANDROID) set(px, hat ? hu : u, hat ? hv : v, 0x20262C);
        });
        return bake(key, px);
    }

    private static ResourceLocation mask(String kind, String id, RobotTraits t, State s) {
        boolean worn = kind.equals("lights") || kind.equals("eyes") || kind.equals("halo");
        String key = kind + "_" + id + "_" + t.level() + (worn ? s.wear + (s.open ? "o" : "") + (s.fly ? "f" : "") : "") + (kind.equals("eyes") || kind.equals("halo") ? "_" + Long.toHexString(t.eyes()) + "_" + Integer.toHexString(t.light()) : "");
        ResourceLocation have = MADE.get(key);
        if (have != null) return have;
        byte[] src = BodySkins.pixels(id), px = new byte[BodySkin.BYTES];
        long eyes = eyes(id, t);
        each(BodySkin.slim(id), (b, x, y, z, face, u, v, hu, hv) -> {
            boolean bare = tear(b, x, y, z, t, s.wear, s.open, s.fly) < 0, hat = !bare && !nape(b, x, y, face) && alpha(src, hu, hv) >= 128;
            int pu = hat ? hu : u, pv = hat ? hv : v;
            switch (kind) {
                case "lights" -> { if ((bare || nape(b, x, y, face)) && lamp(b, x, y, z, face, eyes, t)) set(px, pu, pv, 0xFFFFFF); }
                case "led" -> { if (ledSpot(b, y, z, face)) set(px, pu, pv, 0xFFFFFF); }
                default -> {
                    if (!b.part.equals("head") || face != 'F') return;
                    boolean on = (eyes >> y * 8 + x & 1) != 0;
                    if (kind.equals("eyes")) {
                        if (on) set(px, pu, pv, bare ? RED : t.light() != 0 ? t.light() : lively(get(src, pu, pv)));    // no metal a mostra o olho e vermelho
                        return;
                    }
                    if (on) return;
                    float near = 0;
                    int c = 0;
                    for (int j = -1; j <= 1; j++) for (int i = -1; i <= 1; i++) {
                        int ex = x + i, ey = y + j;
                        if (ex < 0 || ey < 0 || ex > 7 || ey > 7 || (eyes >> ey * 8 + ex & 1) == 0) continue;
                        float w = i == 0 || j == 0 ? .2f : .07f;
                        if (w <= near) continue;
                        near = w;
                        c = tear(b, ex, ey, 0, t, s.wear, s.open, s.fly) < 0 ? RED : t.light() != 0 ? t.light() : lively(RobotTraits.face(src)[ey * 8 + ex]);
                    }
                    if (near > 0) set(px, pu, pv, shade(c, near));
                }
            }
        });
        return bake(key, px);
    }

    /** Fios de metal liquido descendo pelos bracos, em 6 quadros. */
    private static ResourceLocation veins(String id, float time) {
        int frame = Math.floorMod((int) (time / 2.5f), 6);
        String key = "veins_" + id + "_" + frame;
        ResourceLocation have = MADE.get(key);
        if (have != null) return have;
        byte[] src = BodySkins.pixels(id), px = new byte[BodySkin.BYTES];
        each(BodySkin.slim(id), (b, x, y, z, face, u, v, hu, hv) -> {
            if (!b.part.endsWith("arm") || face == 'T' || face == 'D') return;
            int across = face == 'F' || face == 'B' ? x : z;
            if (across != 1 + (y / 3 & 1)) return;
            boolean hat = alpha(src, hu, hv) >= 128;
            int k = Math.floorMod(y - frame * 2, 12);
            set(px, hat ? hu : u, hat ? hv : v, 0xFFFFFF);
            px[((hat ? hv : v) * 64 + (hat ? hu : u)) * 4 + 3] = (byte) (k < 4 ? 255 : k < 6 ? 150 : 70);
        });
        return bake(key, px);
    }

    /** Olho preto nao acende: cor escura sobe ate brilhar; sem cor nenhuma vira a luz padrao. */
    private static int lively(int rgb) {
        int r = rgb >> 16 & 255, g = rgb >> 8 & 255, b = rgb & 255, max = Math.max(r, Math.max(g, b)), min = Math.min(r, Math.min(g, b));
        if (max < 36 || max - min < 14 && max < 170) return RobotTraits.DEFAULT_LIGHT;
        return shade(rgb, 255f / max);
    }

    private static int alpha(byte[] px, int u, int v) { return px[(v * 64 + u) * 4 + 3] & 255; }

    private static int get(byte[] px, int u, int v) {
        int i = (v * 64 + u) * 4;
        return (px[i] & 255) << 16 | (px[i + 1] & 255) << 8 | px[i + 2] & 255;
    }

    private static void set(byte[] px, int u, int v, int rgb) {
        int i = (v * 64 + u) * 4;
        px[i] = (byte) (rgb >> 16);
        px[i + 1] = (byte) (rgb >> 8);
        px[i + 2] = (byte) rgb;
        px[i + 3] = (byte) 255;
    }

    private static ResourceLocation bake(String key, byte[] px) {
        if (MADE.size() > 600) clear();                                                        // muitas skins vistas: recomeca
        ResourceLocation at = ModTek.id("robot_skin/" + key);
        Minecraft.getInstance().getTextureManager().register(at, new DynamicTexture(image(px)));
        MADE.put(key, at);
        return at;
    }

    static NativeImage image(byte[] rgba) {
        NativeImage im = new NativeImage(BodySkin.SIZE, BodySkin.SIZE, false);
        for (int i = 0; i < BodySkin.SIZE * BodySkin.SIZE; i++)
            im.setPixelRGBA(i % 64, i / 64, (rgba[i * 4 + 3] & 255) << 24 | (rgba[i * 4 + 2] & 255) << 16 | (rgba[i * 4 + 1] & 255) << 8 | rgba[i * 4] & 255);
        return im;
    }
}
