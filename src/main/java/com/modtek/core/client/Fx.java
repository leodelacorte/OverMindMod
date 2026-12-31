package com.modtek.core.client;

import com.modtek.ModTek;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.model.data.ModelData;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import net.minecraft.util.Mth;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraftforge.client.extensions.common.IClientFluidTypeExtensions;
import net.minecraftforge.fluids.FluidStack;

import java.util.HashMap;
import java.util.Map;

/** Ajudantes de desenho das maquinas: pecas em malha (com cor), rotacao do bloco, feixes de luz e cor media de itens. */
@OnlyIn(Dist.CLIENT)
public final class Fx {
    private static final Map<Item, Integer> TINT = new HashMap<>();

    private Fx() {}

    public static ResourceLocation id(String part) {
        return ModTek.id("block/" + part);
    }

    /** Peca opaca na cor da textura. */
    public static void part(PoseStack pose, MultiBufferSource buf, BlockState state, String name, int light, int overlay) {
        part(pose, buf, state, name, light, overlay, 0xFFFFFF, 1f, RenderType.cutout());
    }

    /** Peca branca do modelo recebendo a cor {@code rgb}, com brilho {@code b} (0..1). */
    public static void part(PoseStack pose, MultiBufferSource buf, BlockState state, String name, int light, int overlay, int rgb, float b, RenderType type) {
        Minecraft mc = Minecraft.getInstance();
        shaded = light != FULL && !name.startsWith("neural_bench");                   // a Bancada tem luz propria no cinema
        mesh(pose.last(), buf.getBuffer(type), state, mc.getModelManager().getModel(id(name)),
                (rgb >> 16 & 255) / 255f * b, (rgb >> 8 & 255) / 255f * b, (rgb & 255) / 255f * b, light, overlay, type);
        shaded = false;
    }

    /** Peca solta recebe a mesma sombra por lado que o jogo poe nos blocos parados. So no desenho de {@link #part}: os multiblocos nao usam. */
    private static boolean shaded;
    private static final org.joml.Vector3f NORMAL = new org.joml.Vector3f();

    /** Sombra do mundo para uma face: cima 1, baixo 0,5, norte/sul 0,8, leste/oeste 0,6, misturadas quando a peca esta girada. */
    private static float shade(PoseStack.Pose pose, Direction d) {
        pose.normal().transform(NORMAL.set(d.getStepX(), d.getStepY(), d.getStepZ()));
        com.mojang.blaze3d.systems.RenderSystem.getInverseViewRotationMatrix().transform(NORMAL).normalize();   // tira o giro da camera
        float x = NORMAL.x * NORMAL.x, y = NORMAL.y * NORMAL.y, z = NORMAL.z * NORMAL.z;
        return Math.min(1f, x * 0.6f + y * (NORMAL.y > 0 ? 1f : 0.5f) + z * 0.8f);
    }

    /** As luzes de uma peca tek ({@code nome_on} gelo = trabalhando, {@code nome_erro} vermelha = problema), com brilho cheio. */
    public static void shine(PoseStack pose, MultiBufferSource buf, BlockState state, String name, boolean ok, int overlay, float glow) {
        shine(pose, buf, state, name + (ok ? "_on" : "_erro"), overlay, glow);
    }

    /** A mesma luz com o nome completo da casca: {@code _ia} (roxa) e a IA no comando. */
    public static void shine(PoseStack pose, MultiBufferSource buf, BlockState state, String shell, int overlay, float glow) {
        part(pose, buf, state, shell, FULL, overlay, 0xFFFFFF, glow, RenderType.cutout());
    }

    private static final net.minecraft.util.RandomSource RANDOM = net.minecraft.util.RandomSource.create();
    private static final Direction[] SIDES = {Direction.DOWN, Direction.UP, Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST, null};

    /** Como o renderModel do jogo, mas respeitando a luz gravada nos vertices (tools/acabamento/luz.py), que ele ignora. */
    public static void mesh(PoseStack.Pose pose, VertexConsumer out, BlockState state, net.minecraft.client.resources.model.BakedModel model,
                            float r, float g, float b, int light, int overlay, RenderType type) {
        r = Mth.clamp(r, 0f, 1f);
        g = Mth.clamp(g, 0f, 1f);
        b = Mth.clamp(b, 0f, 1f);
        for (Direction d : SIDES) {
            RANDOM.setSeed(42L);
            for (var q : model.getQuads(state, d, RANDOM, ModelData.EMPTY, type)) {
                boolean t = q.isTinted();
                float s = shaded && q.isShade() ? shade(pose, q.getDirection()) : 1f;
                out.putBulkData(pose, q, t ? r * s : s, t ? g * s : s, t ? b * s : s, 1f, light, overlay, true);
            }
        }
    }

    /** Mesma rotacao que o blockstate aplica (norte = 0; cima = x 270; baixo = x 90). */
    public static void face(PoseStack pose, Direction d) {
        pose.translate(0.5, 0.5, 0.5);
        if (d.getAxis().isVertical()) pose.mulPose(Axis.XP.rotationDegrees(d == Direction.UP ? 90f : -90f));
        else pose.mulPose(Axis.YP.rotationDegrees(-((d.get2DDataValue() + 2) % 4) * 90f));
        pose.translate(-0.5, -0.5, -0.5);
    }

    /** Gira em volta de um eixo que passa por (x, y, z), em pixels do modelo. */
    public static void spin(PoseStack pose, Axis axis, float deg, float x, float y, float z) {
        pose.translate(x / 16f, y / 16f, z / 16f);
        pose.mulPose(axis.rotationDegrees(deg));
        pose.translate(-x / 16f, -y / 16f, -z / 16f);
    }

    /** Escala so na altura, com a base parada em y (pixels): nivel de liquido. */
    public static void fill(PoseStack pose, float level, float y) {
        pose.translate(0, y / 16f, 0);
        pose.scale(1f, Math.max(0.01f, level), 1f);
        pose.translate(0, -y / 16f, 0);
    }

    /** Feixe vertical aceso (duas laminas cruzadas, miolo claro e halo). Medidas em blocos. */
    public static void beam(PoseStack pose, MultiBufferSource buf, float x, float y0, float y1, float z, float w, int rgb, float a) {
        VertexConsumer vc = buf.getBuffer(RenderType.lightning());
        Matrix4f m = pose.last().pose();
        int layers = com.modtek.core.ModClientConfig.fxLevel() >= 2 ? 2 : 1;
        for (int k = 0; k < layers; k++) {
            float r = k == 0 ? w : w * 0.35f, al = k == 0 ? a * (layers == 1 ? 0.65f : 0.35f) : a;
            quad(vc, m, x - r, y0, z, x + r, y0, z, x + r, y1, z, x - r, y1, z, rgb, al);
            quad(vc, m, x, y0, z - r, x, y0, z + r, x, y1, z + r, x, y1, z - r, rgb, al);
        }
    }

    /** Quadrilatero aceso, visivel dos dois lados. */
    public static void quad(VertexConsumer vc, Matrix4f m, float x0, float y0, float z0, float x1, float y1, float z1,
                            float x2, float y2, float z2, float x3, float y3, float z3, int rgb, float a) {
        int r = rgb >> 16 & 255, g = rgb >> 8 & 255, b = rgb & 255, al = (int) (Math.max(0f, Math.min(1f, a)) * 255);
        vc.vertex(m, x0, y0, z0).color(r, g, b, al).endVertex();
        vc.vertex(m, x1, y1, z1).color(r, g, b, al).endVertex();
        vc.vertex(m, x2, y2, z2).color(r, g, b, al).endVertex();
        vc.vertex(m, x3, y3, z3).color(r, g, b, al).endVertex();
        vc.vertex(m, x3, y3, z3).color(r, g, b, al).endVertex();
        vc.vertex(m, x2, y2, z2).color(r, g, b, al).endVertex();
        vc.vertex(m, x1, y1, z1).color(r, g, b, al).endVertex();
        vc.vertex(m, x0, y0, z0).color(r, g, b, al).endVertex();
    }

    /**
     * Brilho de verdade: halo suave virado para a camera, somando luz (fica claro no escuro, sem shader).
     * Centro em (x, y, z) blocos, raio r. Desfaz a rotacao atual da pilha (bloco + camera) para o disco olhar o jogador.
     */
    public static void glow(PoseStack pose, MultiBufferSource buf, float x, float y, float z, float r, int rgb, float a) {
        if (a <= 0.01f || r <= 0f) return;
        pose.pushPose();
        pose.translate(x, y, z);
        Matrix4f now = pose.last().pose();
        if (now.determinant3x3() < 0) {                       // desenho dentro de uma tela (y espelhado): o disco ja nasce de frente
            float s = now.getScale(new org.joml.Vector3f()).x;
            org.joml.Vector3f c = now.getTranslation(new org.joml.Vector3f());
            now.identity().translate(c).scale(s);
        } else pose.mulPose(pose.last().normal().getNormalizedRotation(new Quaternionf()).conjugate());
        VertexConsumer vc = buf.getBuffer(RenderType.lightning());
        Matrix4f m = pose.last().pose();
        // disco redondo: centro claro e borda que some (degrade por vertice). 12 fatias em ALTO, 8 em MEDIO, 6 em BAIXO.
        int lvl = com.modtek.core.ModClientConfig.fxLevel(), n = lvl >= 2 ? 12 : lvl == 1 ? 8 : 6;
        disc(vc, m, r, n, rgb, a * 0.42f);
        disc(vc, m, r * 0.42f, n, mix(rgb, 0xFFFFFF, 0.5f), a * 0.7f);
        pose.popPose();
    }

    private static void disc(VertexConsumer vc, Matrix4f m, float r, int n, int rgb, float a) {
        int cr = rgb >> 16 & 255, cg = rgb >> 8 & 255, cb = rgb & 255, al = (int) (Math.max(0f, Math.min(1f, a)) * 255), mid = (int) (al * 0.3f);
        for (int i = 0; i < n; i++) {
            float t0 = (float) (Math.PI * 2 * i / n), t1 = (float) (Math.PI * 2 * (i + 1) / n);
            float c0 = (float) Math.cos(t0) * r, s0 = (float) Math.sin(t0) * r, c1 = (float) Math.cos(t1) * r, s1 = (float) Math.sin(t1) * r;
            vc.vertex(m, 0, 0, 0).color(cr, cg, cb, al).endVertex();
            vc.vertex(m, 0, 0, 0).color(cr, cg, cb, al).endVertex();
            vc.vertex(m, c0 * .5f, s0 * .5f, 0).color(cr, cg, cb, mid).endVertex();
            vc.vertex(m, c1 * .5f, s1 * .5f, 0).color(cr, cg, cb, mid).endVertex();
            vc.vertex(m, c1 * .5f, s1 * .5f, 0).color(cr, cg, cb, mid).endVertex();
            vc.vertex(m, c0 * .5f, s0 * .5f, 0).color(cr, cg, cb, mid).endVertex();
            vc.vertex(m, c0, s0, 0).color(cr, cg, cb, 0).endVertex();
            vc.vertex(m, c1, s1, 0).color(cr, cg, cb, 0).endVertex();
        }
    }

    /** Anel de onda deitado (aceso, somando luz): centro (x, y, z) em blocos, raio r, espessura w. */
    public static void ring(PoseStack pose, MultiBufferSource buf, float x, float y, float z, float r, float w, int rgb, float a) {
        if (a <= 0.01f || r <= 0f) return;
        VertexConsumer vc = buf.getBuffer(RenderType.lightning());
        Matrix4f m = pose.last().pose();
        int lvl = com.modtek.core.ModClientConfig.fxLevel();
        int n = lvl >= 2 ? 32 : lvl == 1 ? 16 : 10;
        for (int i = 0; i < n; i++) {
            float a0 = i * Mth.TWO_PI / n, a1 = (i + 1) * Mth.TWO_PI / n, ri = Math.max(0f, r - w), c0 = Mth.cos(a0), s0 = Mth.sin(a0), c1 = Mth.cos(a1), s1 = Mth.sin(a1);
            quad(vc, m, x + c0 * ri, y, z + s0 * ri, x + c1 * ri, y, z + s1 * ri, x + c1 * r, y, z + s1 * r, x + c0 * r, y, z + s0 * r, rgb, a);
        }
    }

    /** Mistura duas cores RGB. */
    public static int mix(int a, int b, float t) {
        int r = (int) Mth.lerp(t, a >> 16 & 255, b >> 16 & 255), g = (int) Mth.lerp(t, a >> 8 & 255, b >> 8 & 255), bl = (int) Mth.lerp(t, a & 255, b & 255);
        return r << 16 | g << 8 | bl;
    }

    /** Retangulo aceso na frente (z = 0) do modelo, em pixels; um pouco para fora para nao piscar. */
    public static void panel(PoseStack pose, MultiBufferSource buf, float x0, float y0, float x1, float y1, float z, int rgb, float a) {
        VertexConsumer vc = buf.getBuffer(RenderType.lightning());
        float s = 1 / 16f;
        quad(vc, pose.last().pose(), x0 * s, y0 * s, z * s, x1 * s, y0 * s, z * s, x1 * s, y1 * s, z * s, x0 * s, y1 * s, z * s, rgb, a);
    }

    /** Caixa de liquido com a textura parada do fluido (pixels do modelo), na cor do fluido. */
    public static void fluidBox(PoseStack pose, MultiBufferSource buf, FluidStack fs, float x0, float y0, float z0, float x1, float y1, float z1, int light) {
        if (fs.isEmpty()) return;
        IClientFluidTypeExtensions ext = IClientFluidTypeExtensions.of(fs.getFluid());
        TextureAtlasSprite sp = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(ext.getStillTexture(fs));
        int c = ext.getTintColor(fs);
        int lum = fs.getFluid().getFluidType().getLightLevel(fs);
        if (lum > 0) light = LightTexture.pack(Math.max(LightTexture.block(light), lum), LightTexture.sky(light));
        VertexConsumer vc = buf.getBuffer(RenderType.translucent());
        Matrix4f m = pose.last().pose();
        float s = 1 / 16f;
        float ax = x0 * s, ay = y0 * s, az = z0 * s, bx = x1 * s, by = y1 * s, bz = z1 * s;
        float u0 = sp.getU(x0), u1 = sp.getU(x1), v0 = sp.getV(16 - y1), v1 = sp.getV(16 - y0), w0 = sp.getV(z0), w1 = sp.getV(z1);
        int r = c >> 16 & 255, g = c >> 8 & 255, b = c & 255, al = Math.max(160, c >>> 24);
        // topo, laterais (fundo fica escondido na tampa)
        fv(vc, m, ax, by, az, u0, w0, r, g, b, al, light, 0, 1, 0); fv(vc, m, ax, by, bz, u0, w1, r, g, b, al, light, 0, 1, 0);
        fv(vc, m, bx, by, bz, u1, w1, r, g, b, al, light, 0, 1, 0); fv(vc, m, bx, by, az, u1, w0, r, g, b, al, light, 0, 1, 0);
        fv(vc, m, ax, ay, az, u0, v1, r, g, b, al, light, 0, 0, -1); fv(vc, m, ax, by, az, u0, v0, r, g, b, al, light, 0, 0, -1);
        fv(vc, m, bx, by, az, u1, v0, r, g, b, al, light, 0, 0, -1); fv(vc, m, bx, ay, az, u1, v1, r, g, b, al, light, 0, 0, -1);
        fv(vc, m, bx, ay, bz, u0, v1, r, g, b, al, light, 0, 0, 1); fv(vc, m, bx, by, bz, u0, v0, r, g, b, al, light, 0, 0, 1);
        fv(vc, m, ax, by, bz, u1, v0, r, g, b, al, light, 0, 0, 1); fv(vc, m, ax, ay, bz, u1, v1, r, g, b, al, light, 0, 0, 1);
        fv(vc, m, ax, ay, bz, u0, v1, r, g, b, al, light, -1, 0, 0); fv(vc, m, ax, by, bz, u0, v0, r, g, b, al, light, -1, 0, 0);
        fv(vc, m, ax, by, az, u1, v0, r, g, b, al, light, -1, 0, 0); fv(vc, m, ax, ay, az, u1, v1, r, g, b, al, light, -1, 0, 0);
        fv(vc, m, bx, ay, az, u0, v1, r, g, b, al, light, 1, 0, 0); fv(vc, m, bx, by, az, u0, v0, r, g, b, al, light, 1, 0, 0);
        fv(vc, m, bx, by, bz, u1, v0, r, g, b, al, light, 1, 0, 0); fv(vc, m, bx, ay, bz, u1, v1, r, g, b, al, light, 1, 0, 0);
    }

    /** O liquido, sem transparencia (o vidro vai por cima), num tanque de oito lados: centro (x, z) e raio ate o meio da face, em pixels. */
    public static void fluidPrism(PoseStack pose, MultiBufferSource buf, FluidStack fs, float x, float z, float r, float y0, float y1, int light) {
        if (fs.isEmpty()) return;
        IClientFluidTypeExtensions ext = IClientFluidTypeExtensions.of(fs.getFluid());
        TextureAtlasSprite sp = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(ext.getStillTexture(fs));
        int c = ext.getTintColor(fs), lum = fs.getFluid().getFluidType().getLightLevel(fs);
        if (lum > 0) light = LightTexture.pack(Math.max(LightTexture.block(light), lum), LightTexture.sky(light));
        VertexConsumer vc = buf.getBuffer(RenderType.solid());
        Matrix4f m = pose.last().pose();
        int cr = c >> 16 & 255, cg = c >> 8 & 255, cb = c & 255, al = 255;
        float[] px = new float[8], pz = new float[8];
        float corner = r / Mth.cos(Mth.PI / 8);
        for (int i = 0; i < 8; i++) {
            float a = (i + 0.5f) * Mth.PI / 4;
            px[i] = x + Mth.cos(a) * corner;
            pz[i] = z + Mth.sin(a) * corner;
        }
        float s = 1 / 16f, w = 2 * r * 0.4142f, u0 = sp.getU(8 - w / 2), u1 = sp.getU(8 + w / 2), v0 = sp.getV(16 - y1), v1 = sp.getV(16 - y0);
        for (int i = 0; i < 8; i++) {
            int k = (i + 1) % 8;
            float a = (i + 1) * Mth.PI / 4, nx = Mth.cos(a), nz = Mth.sin(a), s8 = nx * nx * 0.6f + nz * nz * 0.8f;
            if (lum > 0) s8 = 1f;
            int sr = (int) (cr * s8), sg = (int) (cg * s8), sb = (int) (cb * s8);
            fv(vc, m, px[i] * s, y0 * s, pz[i] * s, u0, v1, sr, sg, sb, al, light, nx, 0, nz);
            fv(vc, m, px[i] * s, y1 * s, pz[i] * s, u0, v0, sr, sg, sb, al, light, nx, 0, nz);
            fv(vc, m, px[k] * s, y1 * s, pz[k] * s, u1, v0, sr, sg, sb, al, light, nx, 0, nz);
            fv(vc, m, px[k] * s, y0 * s, pz[k] * s, u1, v1, sr, sg, sb, al, light, nx, 0, nz);
        }
        for (int i = 0; i < 3; i++) {                                                // a tampa: o octogono em tres faixas
            for (int k : new int[]{7 - i, 6 - i, 1 + i, i})
                fv(vc, m, px[k] * s, y1 * s, pz[k] * s, sp.getU(Mth.clamp(px[k], 0, 16)), sp.getV(Mth.clamp(pz[k], 0, 16)), cr, cg, cb, al, light, 0, 1, 0);
        }
    }

    private static void fv(VertexConsumer vc, Matrix4f m, float x, float y, float z, float u, float v, int r, int g, int b, int a, int light, float nx, float ny, float nz) {
        vc.vertex(m, x, y, z).color(r, g, b, a).uv(u, v).uv2(light).normal(nx, ny, nz).endVertex();
    }

    /** Cor media do icone do item: pinta a barra no Torno e a chapa no Corte com a cor do metal de verdade. */
    public static int tint(ItemStack s) {
        return s.isEmpty() ? 0xC8CED6 : TINT.computeIfAbsent(s.getItem(), i -> average(s));
    }

    private static int average(ItemStack s) {
        TextureAtlasSprite sp = Minecraft.getInstance().getItemRenderer().getModel(s, null, null, 0).getParticleIcon();
        long r = 0, g = 0, b = 0, n = 0;
        for (int y = 0; y < sp.contents().height(); y++) {
            for (int x = 0; x < sp.contents().width(); x++) {
                int c = sp.getPixelRGBA(0, x, y);                         // ABGR
                if ((c >>> 24) < 128) continue;
                r += c & 255;
                g += c >> 8 & 255;
                b += c >> 16 & 255;
                n++;
            }
        }
        if (n == 0) return 0xC8CED6;
        // clareia um pouco: a media do icone inclui o contorno escuro
        return lift(r / n) << 16 | lift(g / n) << 8 | lift(b / n);
    }

    private static int lift(long c) {
        return (int) Math.min(255, c * 1.15 + 18);
    }

    /** Ao recarregar texturas. */
    public static void clear() {
        TINT.clear();
    }

    public static final int FULL = LightTexture.FULL_BRIGHT;

    /**
     * Area 9 (FPS): efeito so decorativo (halo, ar tremendo...) so e desenhado ate {@code blocks} da camera.
     * As pecas e a luz de status continuam visiveis de longe; so o enfeite some.
     */
    public static boolean near(net.minecraft.core.BlockPos pos, double blocks) {
        var cam = net.minecraft.client.Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        return cam.distanceToSqr(pos.getX() + .5, pos.getY() + .5, pos.getZ() + .5) < blocks * blocks;
    }

    /** Estado de giro por bloco: [velocidade 0..1, angulo, ultimo tempo]. */
    private static final java.util.Map<net.minecraft.world.level.block.entity.BlockEntity, float[]> RAMP = new java.util.WeakHashMap<>();

    /**
     * Angulo de uma peca que gira so com o bloco ligado, acelerando ao ligar (~1,5 s) e freando devagar ao desligar
     * (~3 s), sem pular de volta para o zero. {@code degPerTick} = velocidade cheia.
     */
    public static float ramp(net.minecraft.world.level.block.entity.BlockEntity be, boolean on, float degPerTick, float time) {
        float[] s = RAMP.computeIfAbsent(be, k -> new float[]{0f, 0f, time});
        float dt = Math.max(0f, Math.min(5f, time - s[2]));
        s[2] = time;
        s[0] = Math.max(0f, Math.min(1f, s[0] + (on ? 0.035f : -0.017f) * dt));
        float e = s[0] * s[0] * (3 - 2 * s[0]);                       // curva suave nas duas pontas
        s[1] = (s[1] + degPerTick * e * dt) % 360f;
        return s[1];
    }

    /**
     * Flange de conexao (modelo machine_connector) em cada lado do bloco onde ha cabo ou tubo encostado.
     * Chamar com a pose ainda SEM a rotacao do bloco (coordenadas do mundo).
     */
    public static void connectors(net.minecraft.world.level.block.entity.BlockEntity be, PoseStack pose, MultiBufferSource buf, int light, int overlay) {
        if (be.getLevel() == null) return;
        for (Direction d : Direction.values()) {
            BlockState n = be.getLevel().getBlockState(be.getBlockPos().relative(d));
            if (n.isAir()) continue;
            ResourceLocation key = net.minecraftforge.registries.ForgeRegistries.BLOCKS.getKey(n.getBlock());
            if (key == null || !key.getNamespace().equals("modtek")) continue;
            String p = key.getPath();
            if (!p.contains("cable") && !p.contains("pipe")) continue;
            pose.pushPose();
            face(pose, d);
            part(pose, buf, be.getBlockState(), "machine_connector", light, overlay);
            pose.popPose();
        }
    }
}
