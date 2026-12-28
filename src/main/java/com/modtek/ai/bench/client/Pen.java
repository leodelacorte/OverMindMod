package com.modtek.ai.bench.client;

import com.modtek.core.client.Fx;
import com.modtek.core.link.client.Tube;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.ArrayList;
import java.util.List;

/** Desenha em pixels da bancada: x para a direita de quem olha, y para cima, z para o fundo. */
@OnlyIn(Dist.CLIENT)
class Pen {
    private final PoseStack ps;
    private final MultiBufferSource buf;
    private final BlockState st;
    private final int light, ov;
    private final float time;

    Pen(PoseStack ps, MultiBufferSource buf, BlockState st, int light, int ov, float time) {
        this.ps = ps;
        this.buf = buf;
        this.st = st;
        this.light = light;
        this.ov = ov;
        this.time = time;
    }

    PoseStack ps() { return ps; }

    MultiBufferSource buf() { return buf; }

    int light() { return light; }

    float time() { return time; }

    void spark(Vec3 at, Vec3 vel, double size, int rgb, boolean lit) { box(at, size, size, size, 0, rgb, lit); }

    void lamp(double on) { Fx.part(ps, buf, st, "neural_bench_lampada", on > .1 ? Fx.FULL : light, ov, Fx.mix(0x3A3E46, 0xFFF4DC, (float) on), 1f, RenderType.cutout()); }

    void lever(Vec3 at, float pitch) { loose("alavanca", at, pitch, 0, 1, 0xFFFFFF, false); }

    /** Traco em pe, virado para quem trabalha. */
    void wall(Vec3 a, Vec3 b, double w, int rgb, double alpha) {
        double dx = b.x - a.x, dy = b.y - a.y, len = Math.max(1e-4, Math.hypot(dx, dy)), nx = -dy / len * w / 2, ny = dx / len * w / 2;
        Fx.quad(buf.getBuffer(RenderType.lightning()), ps.last().pose(), X(a.x - nx), U(a.y - ny), U(a.z), X(a.x + nx), U(a.y + ny), U(a.z), X(b.x + nx), U(b.y + ny), U(b.z), X(b.x - nx), U(b.y - ny), U(b.z), rgb, (float) alpha);
    }

    /** O olho: placa preta, iris que segue a mao e duas palpebras de aco. */
    void eye(Vec3 off, double lid, Vec3 look, double power, double near) {
        double z = -1.9 + off.z, y = off.y;
        part("olho_fundo", off.x, y, z);
        if (power > .02) {
            part("olho_aro", off.x, y, z);
            if (lid > .03) part("olho_iris", off.x + look.x, y + look.y, z);
            Vec3 c = BenchGame.CORE.add(off).add(look.x * lid, look.y * lid, -8.6);
            glow(c, (2.4 + 3.4 * lid + near) * power, 0xFF5A20, .3 + .5 * lid * power);
            if (lid < .5) wall(BenchGame.CORE.add(-3.4, y, -9.75 + off.z), BenchGame.CORE.add(3.4, y, -9.75 + off.z), .12 + .3 * power, 0xFF6A28, power * (1 - lid));      // fresta acesa
        }
        double h = (3.8 - 3.1 * lid) / 3.8;
        for (int s = 0; s < 2; s++) {
            ps.pushPose();
            ps.translate(0, U(23 + y), U(z));
            if (s == 1) Fx.spin(ps, Axis.ZP, 180, 0, 0, 0);
            ps.translate(0, U(3.1 * lid), 0);
            ps.scale(1, (float) h, 1);
            Fx.part(ps, buf, st, "neural_bench_palpebra", light, ov);
            ps.popPose();
        }
    }

    static float X(double bx) { return (float) (16 - bx) / 16f; }

    static float U(double v) { return (float) v / 16f; }

    /** Peca modelada no lugar dela, deslocada. */
    void part(String name, double dx, double dy, double dz) {
        ps.pushPose();
        ps.translate(-dx / 16, dy / 16, dz / 16);
        Fx.part(ps, buf, st, "neural_bench_" + name, light, ov);
        ps.popPose();
    }

    void part(String name) { Fx.part(ps, buf, st, "neural_bench_" + name, light, ov); }

    void glass(String name) { Fx.part(ps, buf, st, "neural_bench_" + name, light, ov, 0xFFFFFF, 1f, RenderType.translucent()); }

    /** Peca de vidro ou liquido esticada na altura, com a base em {@code y0} do modelo indo para {@code y}. */
    void liquid(String name, double y0, double y, double height) {
        if (height <= .02) return;
        ps.pushPose();
        ps.translate(0, y / 16, 0);
        ps.scale(1, (float) height, 1);
        ps.translate(0, -y0 / 16, 0);
        Fx.part(ps, buf, st, "neural_bench_" + name, Fx.FULL, ov, 0xFFFFFF, 1f, RenderType.translucent());
        ps.popPose();
    }

    /** Peca feita em volta de (8, 0, 8), posta com a base em {@code at}. */
    void loose(String name, Vec3 at, float pitch, float roll, float size, int rgb, boolean lit) {
        ps.pushPose();
        ps.translate(X(at.x), U(at.y), U(at.z));
        if (pitch != 0) ps.mulPose(Axis.XP.rotationDegrees(pitch));
        if (roll != 0) ps.mulPose(Axis.ZP.rotationDegrees(roll));
        ps.scale(size, size, size);
        ps.translate(-.5, 0, -.5);
        Fx.part(ps, buf, st, "neural_bench_" + name, lit ? Fx.FULL : light, ov, rgb, 1f, RenderType.cutout());
        ps.popPose();
    }

    /** Caixinha de cor lisa: sx, sy, sz em pixels, base centrada em {@code at}. */
    void box(Vec3 at, double sx, double sy, double sz, float yaw, int rgb, boolean lit) {
        ps.pushPose();
        ps.translate(X(at.x), U(at.y), U(at.z));
        if (yaw != 0) ps.mulPose(Axis.YP.rotation(yaw));
        ps.scale((float) sx, (float) sy, (float) sz);
        ps.translate(-.5, 0, -.5);
        Fx.part(ps, buf, st, "neural_bench_ponto", lit ? Fx.FULL : light, ov, rgb, 1f, RenderType.cutout());
        ps.popPose();
    }

    /** Traco deitado de a ate b. */
    void line(Vec3 a, Vec3 b, double w, double h, int rgb, boolean lit) {
        double dx = b.x - a.x, dz = b.z - a.z, len = Math.hypot(dx, dz);
        if (len < 1e-3) return;
        box(a.lerp(b, .5), len + w * .6, h, w, (float) Math.atan2(dz, dx), rgb, lit);
    }

    void glow(Vec3 at, double r, int rgb, double a) { Fx.glow(ps, buf, X(at.x), U(at.y), U(at.z), U(r), rgb, (float) a); }

    void tube(List<Vec3> pts, double r, int rgb) {
        List<Vec3> l = new ArrayList<>(pts.size());
        for (Vec3 p : pts) l.add(new Vec3(X(p.x), U(p.y), U(p.z)));
        Tube.smooth(buf.getBuffer(Tube.TYPE), ps.last(), l, U(r), 6, rgb, q -> light);
    }

    /** Raio de luz fino entre dois pontos. */
    void ray(Vec3 a, Vec3 b, double w, int rgb, double alpha) {
        var vc = buf.getBuffer(RenderType.lightning());
        var m = ps.last().pose();
        Vec3 d = b.subtract(a).normalize(), s = Math.abs(d.y) > .9 ? new Vec3(1, 0, 0) : d.cross(new Vec3(0, 1, 0)).normalize(), t = d.cross(s).normalize();
        for (int k = 0; k < 2; k++) for (Vec3 side : new Vec3[]{s, t}) {
            Vec3 o = side.scale(k == 0 ? w : w * .35);
            Fx.quad(vc, m, X(a.x - o.x), U(a.y - o.y), U(a.z - o.z), X(a.x + o.x), U(a.y + o.y), U(a.z + o.z), X(b.x + o.x), U(b.y + o.y), U(b.z + o.z), X(b.x - o.x), U(b.y - o.y), U(b.z - o.z),
                    k == 0 ? rgb : Fx.mix(rgb, 0xFFFFFF, .7f), (float) (k == 0 ? alpha * .4 : alpha));
        }
    }
}
