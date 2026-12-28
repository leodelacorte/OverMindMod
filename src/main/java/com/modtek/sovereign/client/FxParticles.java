package com.modtek.sovereign.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.modtek.ModTek;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/**
 * Partículas próprias do mod: nada do sistema de partículas do jogo. Cada uma é uma pequena forma desenhada aqui:
 * poeira (quadrado macio que cresce e some), lasca de metal (losango que gira e cai) e anel de choque no chão.
 */
@Mod.EventBusSubscriber(modid = ModTek.MOD_ID, value = Dist.CLIENT)
public final class FxParticles {
    private enum Kind {
        DUST, SHARD, RING, MOTE, SPARK, DRIP, BEAM
    }

    private static final class Particle {
        Kind kind;
        double x, y, z, vx, vy, vz, x2, y2, z2;
        boolean travel;
        int age, life;
        float size, spin, spinSpeed, gravity, drag;
        int rgb;
    }

    private static final int MAX = 800;
    private static final List<Particle> ALL = new ArrayList<>();
    /** Ações que esperam alguns ticks (o impacto de um míssil só acontece quando ele chega). */
    private static final List<Object[]> LATER = new ArrayList<>();

    public static void later(int ticks, Runnable action) {
        LATER.add(new Object[]{ticks, action});
    }

    private FxParticles() {
    }

    private static Particle add(Kind kind, double x, double y, double z, int rgb, float size, int life) {
        if (ALL.size() >= MAX) {
            ALL.remove(0);
        }
        Particle p = new Particle();
        p.kind = kind;
        p.x = x;
        p.y = y;
        p.z = z;
        p.rgb = rgb;
        p.size = size;
        p.life = life;
        p.drag = 0.92F;
        ALL.add(p);
        return p;
    }

    /** Nuvem de poeira que sobe devagar, cresce e some. */
    public static void dust(double x, double y, double z, double vx, double vy, double vz, int rgb, float size, int life) {
        Particle p = add(Kind.DUST, x, y, z, rgb, size, life);
        p.vx = vx;
        p.vy = vy;
        p.vz = vz;
        p.drag = 0.88F;
        p.gravity = -0.0015F;
    }

    /** Lasca de metal que sai com força, gira e cai. */
    public static void shard(double x, double y, double z, double vx, double vy, double vz, int rgb, float size, int life) {
        Particle p = add(Kind.SHARD, x, y, z, rgb, size, life);
        p.vx = vx;
        p.vy = vy;
        p.vz = vz;
        p.gravity = 0.03F;
        p.drag = 0.96F;
        p.spin = (float) (Math.random() * Math.PI * 2);
        p.spinSpeed = (float) ((Math.random() - 0.5) * 0.7);
    }

    /** Ponto de luz com halo, que sobe devagar e some (no lugar do brilho de haste de end). */
    public static void mote(double x, double y, double z, double vx, double vy, double vz, int rgb, float size, int life) {
        Particle p = add(Kind.MOTE, x, y, z, rgb, size, life);
        p.vx = vx;
        p.vy = vy;
        p.vz = vz;
        p.drag = 0.96F;
    }

    /** Faísca: um risco de luz alinhado com o movimento. */
    public static void spark(double x, double y, double z, double vx, double vy, double vz, int rgb, float size, int life) {
        Particle p = add(Kind.SPARK, x, y, z, rgb, size, life);
        p.vx = vx;
        p.vy = vy;
        p.vz = vz;
        p.gravity = 0.012F;
        p.drag = 0.93F;
    }

    /** Gota de metal que cai. */
    public static void drip(double x, double y, double z, int rgb, float size, int life) {
        Particle p = add(Kind.DRIP, x, y, z, rgb, size, life);
        p.vy = -0.02;
        p.gravity = 0.02F;
        p.drag = 0.98F;
    }

    /**
     * Feixe de luz de um ponto a outro. Com {@code travel}, é um risco que corre do começo ao fim (míssil); sem,
     * o feixe inteiro aparece de uma vez e some (disparo de plasma).
     */
    public static void beam(double x, double y, double z, double x2, double y2, double z2, int rgb, float width, int life, boolean travel) {
        Particle p = add(Kind.BEAM, x, y, z, rgb, width, life);
        p.x2 = x2;
        p.y2 = y2;
        p.z2 = z2;
        p.travel = travel;
    }

    /** Anel de choque rente ao chão, que se abre até {@code radius} e some. */
    public static void ring(double x, double y, double z, int rgb, float radius, int life) {
        add(Kind.RING, x, y, z, rgb, radius, life);
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (event.phase != TickEvent.Phase.END || mc.isPaused()) {
            return;
        }
        if (mc.level == null) {
            ALL.clear();
            LATER.clear();
            return;
        }
        for (int i = LATER.size() - 1; i >= 0; i--) {
            Object[] item = LATER.get(i);
            int left = (Integer) item[0] - 1;
            if (left <= 0) {
                LATER.remove(i);
                ((Runnable) item[1]).run();
            } else {
                item[0] = left;
            }
        }
        ALL.removeIf(p -> {
            p.age++;
            p.x += p.vx;
            p.y += p.vy;
            p.z += p.vz;
            p.vx *= p.drag;
            p.vz *= p.drag;
            p.vy = p.vy * p.drag - p.gravity;
            p.spin += p.spinSpeed;
            return p.age >= p.life;
        });
    }

    @SubscribeEvent
    public static void onRender(RenderLevelStageEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS || mc.level == null || ALL.isEmpty()) {
            return;
        }
        float partial = event.getPartialTick();
        Camera camera = event.getCamera();
        Vec3 at = camera.getPosition();
        Matrix4f matrix = event.getPoseStack().last().pose();
        Vector3f left = camera.getLeftVector(), up = camera.getUpVector();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.depthMask(false);
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        Tesselator tess = Tesselator.getInstance();
        BufferBuilder buf = tess.getBuilder();
        buf.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        for (Particle p : ALL) {
            float t = Mth.clamp((p.age + partial) / p.life, 0.0F, 1.0F);
            double x = p.x + p.vx * partial - at.x, y = p.y + p.vy * partial - at.y, z = p.z + p.vz * partial - at.z;
            switch (p.kind) {
                case DUST -> dust(buf, matrix, left, up, p, x, y, z, t);
                case SHARD -> shard(buf, matrix, left, up, p, x, y, z, t);
                case RING -> ring(buf, matrix, p, x, y, z, t);
                case MOTE -> mote(buf, matrix, left, up, p, x, y, z, t);
                case SPARK -> spark(buf, matrix, camera.getLookVector(), p, x, y, z, t);
                case DRIP -> drip(buf, matrix, left, up, p, x, y, z, t);
                case BEAM -> beam(buf, matrix, p, p.x - at.x, p.y - at.y, p.z - at.z, p.x2 - at.x, p.y2 - at.y, p.z2 - at.z, t);
            }
        }
        tess.end();
        RenderSystem.depthMask(true);
        RenderSystem.enableCull();
        RenderSystem.disableBlend();
    }

    private static void quad(BufferBuilder buf, Matrix4f m, float[][] c, int rgb, float alpha) {
        int r = (rgb >> 16) & 0xFF, g = (rgb >> 8) & 0xFF, b = rgb & 0xFF, a = (int) (Mth.clamp(alpha, 0.0F, 1.0F) * 255.0F);
        for (float[] v : c) {
            buf.vertex(m, v[0], v[1], v[2]).color(r, g, b, a).endVertex();
        }
    }

    private static void dust(BufferBuilder buf, Matrix4f m, Vector3f left, Vector3f up, Particle p, double x, double y, double z, float t) {
        float s = p.size * (0.5F + 0.9F * (1.0F - (1.0F - t) * (1.0F - t)));
        float c = Mth.cos(p.spin * 0.2F), sn = Mth.sin(p.spin * 0.2F);
        float lx = left.x * c + up.x * sn, ly = left.y * c + up.y * sn, lz = left.z * c + up.z * sn;
        float ux = -left.x * sn + up.x * c, uy = -left.y * sn + up.y * c, uz = -left.z * sn + up.z * c;
        float[][] corners = {
                {(float) x + (lx + ux) * s, (float) y + (ly + uy) * s, (float) z + (lz + uz) * s},
                {(float) x + (-lx + ux) * s, (float) y + (-ly + uy) * s, (float) z + (-lz + uz) * s},
                {(float) x + (-lx - ux) * s, (float) y + (-ly - uy) * s, (float) z + (-lz - uz) * s},
                {(float) x + (lx - ux) * s, (float) y + (ly - uy) * s, (float) z + (lz - uz) * s}};
        quad(buf, m, corners, p.rgb, 0.55F * (1.0F - t) * Math.min(1.0F, t * 8.0F));
    }

    private static void shard(BufferBuilder buf, Matrix4f m, Vector3f left, Vector3f up, Particle p, double x, double y, double z, float t) {
        float s = p.size * (1.0F - 0.6F * t);
        float c = Mth.cos(p.spin), sn = Mth.sin(p.spin);
        // losango alongado: a ponta de cima e a de baixo são o dobro das laterais
        float lx = left.x * c + up.x * sn, ly = left.y * c + up.y * sn, lz = left.z * c + up.z * sn;
        float ux = -left.x * sn + up.x * c, uy = -left.y * sn + up.y * c, uz = -left.z * sn + up.z * c;
        float[][] corners = {
                {(float) x + ux * s * 1.8F, (float) y + uy * s * 1.8F, (float) z + uz * s * 1.8F},
                {(float) x + lx * s * 0.7F, (float) y + ly * s * 0.7F, (float) z + lz * s * 0.7F},
                {(float) x - ux * s * 1.8F, (float) y - uy * s * 1.8F, (float) z - uz * s * 1.8F},
                {(float) x - lx * s * 0.7F, (float) y - ly * s * 0.7F, (float) z - lz * s * 0.7F}};
        quad(buf, m, corners, p.rgb, 1.0F - t * t);
    }

    private static void mote(BufferBuilder buf, Matrix4f m, Vector3f left, Vector3f up, Particle p, double x, double y, double z, float t) {
        float core = p.size * (1.0F - 0.45F * t), halo = core * 2.8F, fade = (1.0F - t * t) * Math.min(1.0F, t * 10.0F + 0.2F);
        // halo suave e, por cima, um losango claro
        float[][] h = {{(float) x + up.x * halo, (float) y + up.y * halo, (float) z + up.z * halo},
                {(float) x + left.x * halo, (float) y + left.y * halo, (float) z + left.z * halo},
                {(float) x - up.x * halo, (float) y - up.y * halo, (float) z - up.z * halo},
                {(float) x - left.x * halo, (float) y - left.y * halo, (float) z - left.z * halo}};
        quad(buf, m, h, p.rgb, 0.22F * fade);
        float[][] c = {{(float) x + up.x * core, (float) y + up.y * core, (float) z + up.z * core},
                {(float) x + left.x * core, (float) y + left.y * core, (float) z + left.z * core},
                {(float) x - up.x * core, (float) y - up.y * core, (float) z - up.z * core},
                {(float) x - left.x * core, (float) y - left.y * core, (float) z - left.z * core}};
        quad(buf, m, c, mixWhite(p.rgb), fade);
    }

    private static void spark(BufferBuilder buf, Matrix4f m, Vector3f look, Particle p, double x, double y, double z, float t) {
        double speed = Math.sqrt(p.vx * p.vx + p.vy * p.vy + p.vz * p.vz);
        if (speed < 1.0E-4) {
            return;
        }
        // O risco vai do ponto até um pouco atrás dele, com a largura virada para a câmera
        float dx = (float) (p.vx / speed), dy = (float) (p.vy / speed), dz = (float) (p.vz / speed);
        float px = dy * look.z - dz * look.y, py = dz * look.x - dx * look.z, pz = dx * look.y - dy * look.x;
        float pl = (float) Math.sqrt(px * px + py * py + pz * pz) + 1.0E-4F;
        float w = p.size * (1.0F - 0.6F * t) / pl, tail = (float) Math.min(1.4, speed * 5.0) * (1.0F - 0.5F * t);
        float tx = (float) x - dx * tail, ty = (float) y - dy * tail, tz = (float) z - dz * tail;
        float[][] c = {{(float) x + px * w, (float) y + py * w, (float) z + pz * w}, {(float) x - px * w, (float) y - py * w, (float) z - pz * w},
                {tx - px * w * 0.2F, ty - py * w * 0.2F, tz - pz * w * 0.2F}, {tx + px * w * 0.2F, ty + py * w * 0.2F, tz + pz * w * 0.2F}};
        quad(buf, m, c, mixWhite(p.rgb), 1.0F - t * t);
    }

    private static void drip(BufferBuilder buf, Matrix4f m, Vector3f left, Vector3f up, Particle p, double x, double y, double z, float t) {
        float s = p.size * (1.0F - 0.3F * t);
        float[][] c = {{(float) x + up.x * s * 1.7F, (float) y + up.y * s * 1.7F, (float) z + up.z * s * 1.7F},
                {(float) x + left.x * s * 0.7F, (float) y + left.y * s * 0.7F, (float) z + left.z * s * 0.7F},
                {(float) x - up.x * s, (float) y - up.y * s, (float) z - up.z * s},
                {(float) x - left.x * s * 0.7F, (float) y - left.y * s * 0.7F, (float) z - left.z * s * 0.7F}};
        quad(buf, m, c, p.rgb, 1.0F - t * t * 0.7F);
    }

    private static void beam(BufferBuilder buf, Matrix4f m, Particle p, double sx, double sy, double sz, double ex, double ey, double ez, float t) {
        double ax = sx, ay = sy, az = sz, bx = ex, by = ey, bz = ez;
        float alpha = 1.0F - t * t, width = p.size * (1.0F - 0.5F * t);
        if (p.travel) {
            // Um risco que corre até o fim: a cabeça sai na frente e a cauda vem atrás
            double head = Math.min(1.0, t / 0.6), tail = Math.max(0.0, head - 0.28);
            ax = sx + (ex - sx) * tail;
            ay = sy + (ey - sy) * tail;
            az = sz + (ez - sz) * tail;
            bx = sx + (ex - sx) * head;
            by = sy + (ey - sy) * head;
            bz = sz + (ez - sz) * head;
            alpha = 1.0F - Math.max(0.0F, (t - 0.65F) / 0.35F);
            width = p.size;
        }
        double dx = bx - ax, dy = by - ay, dz = bz - az;
        double mx = (ax + bx) / 2, my = (ay + by) / 2, mz = (az + bz) / 2;
        // Largura virada para a câmera: perpendicular ao feixe e ao olhar até o meio dele
        double px = dy * mz - dz * my, py = dz * mx - dx * mz, pz = dx * my - dy * mx;
        double pl = Math.sqrt(px * px + py * py + pz * pz);
        if (pl < 1.0E-6) {
            return;
        }
        for (int layer = 0; layer < 2; layer++) {
            float w = (float) (width * (layer == 0 ? 2.8F : 1.0F) / pl);
            float[][] c = {{(float) (ax + px * w), (float) (ay + py * w), (float) (az + pz * w)}, {(float) (ax - px * w), (float) (ay - py * w), (float) (az - pz * w)},
                    {(float) (bx - px * w), (float) (by - py * w), (float) (bz - pz * w)}, {(float) (bx + px * w), (float) (by + py * w), (float) (bz + pz * w)}};
            quad(buf, m, c, layer == 0 ? p.rgb : mixWhite(p.rgb), (layer == 0 ? 0.3F : 1.0F) * alpha);
        }
    }

    private static int mixWhite(int rgb) {
        int r = ((rgb >> 16) & 0xFF) + (255 - ((rgb >> 16) & 0xFF)) / 2, g = ((rgb >> 8) & 0xFF) + (255 - ((rgb >> 8) & 0xFF)) / 2,
                b = (rgb & 0xFF) + (255 - (rgb & 0xFF)) / 2;
        return r << 16 | g << 8 | b;
    }

    private static void ring(BufferBuilder buf, Matrix4f m, Particle p, double x, double y, double z, float t) {
        float radius = p.size * (1.0F - (1.0F - t) * (1.0F - t) * (1.0F - t));
        float width = 0.04F + 0.28F * (1.0F - t);
        int sides = 28;
        for (int i = 0; i < sides; i++) {
            float a0 = i * Mth.TWO_PI / sides, a1 = (i + 1) * Mth.TWO_PI / sides;
            float inner = Math.max(0.0F, radius - width);
            float[][] corners = {
                    {(float) x + Mth.cos(a0) * radius, (float) y, (float) z + Mth.sin(a0) * radius},
                    {(float) x + Mth.cos(a1) * radius, (float) y, (float) z + Mth.sin(a1) * radius},
                    {(float) x + Mth.cos(a1) * inner, (float) y, (float) z + Mth.sin(a1) * inner},
                    {(float) x + Mth.cos(a0) * inner, (float) y, (float) z + Mth.sin(a0) * inner}};
            quad(buf, m, corners, p.rgb, 0.85F * (1.0F - t));
        }
    }
}
