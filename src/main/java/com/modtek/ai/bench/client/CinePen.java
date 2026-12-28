package com.modtek.ai.bench.client;

import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.List;

/** O mesmo lapis da bancada, mas desenhando na cena de cinema: cada pedido vira peca de alta definicao, luz de verdade ou brilho. */
@OnlyIn(Dist.CLIENT)
final class CinePen extends Pen {
    final Cine c;
    /** Move um grupo inteiro (a peca pronta girando no final). */
    Matrix4f base = new Matrix4f();
    private double lit = 1;

    CinePen(Cine c, float time) {
        super(null, null, null, 0xF000F0, 0, time);
        this.c = c;
    }

    private static float g(double v) { return (float) v; }

    private Matrix4f at(double x, double y, double z) { return new Matrix4f(base).translate(g(x), g(y), g(z)); }

    void put(String mesh, Matrix4f m, int rgb, float tint, float glow, float alpha, float[] pin) { c.solid.add(new Cine.Draw(mesh, 0, 0, m, rgb, tint, glow, alpha, pin)); }

    @Override void part(String n, double dx, double dy, double dz) { put(n, at(dx, dy, dz), 0, 0, 0, 1, null); }

    @Override void part(String n) { part(n, 0, 0, 0); }

    @Override void glass(String n) { c.clear.add(new Cine.Draw(n, 0, 0, at(0, 0, 0), 0, 0, 0, 1, null)); }

    @Override
    void liquid(String n, double y0, double y, double height) {
        if (height > .02) c.clear.add(new Cine.Draw(n, 0, 0, at(0, y, 0).scale(1, g(height), 1).translate(0, g(-y0), 0), 0, 0, 0, 1, null));
    }

    @Override
    void loose(String n, Vec3 p, float pitch, float roll, float size, int rgb, boolean bright) {
        Matrix4f m = at(p.x, p.y, p.z);
        if (pitch != 0) m.rotateX((float) Math.toRadians(pitch));
        if (roll != 0) m.rotateZ((float) Math.toRadians(-roll));
        put(n, m.scale(size), rgb, rgb == 0xFFFFFF ? 0 : 1, bright ? .6f : 0, 1, null);
    }

    /** Peca com os tres eixos dados (y = cabo da ferramenta). */
    static Matrix4f frame(Vec3 o, Vec3 x, Vec3 y, Vec3 z) {
        return new Matrix4f(g(x.x), g(x.y), g(x.z), 0, g(y.x), g(y.y), g(y.z), 0, g(z.x), g(z.y), g(z.z), 0, g(o.x), g(o.y), g(o.z), 1);
    }

    private static boolean gold(int rgb) { return rgb == BenchGames.GOLD || rgb == BenchGames.STEEL || rgb == 0x8A93A6; }

    @Override
    void box(Vec3 p, double sx, double sy, double sz, float yaw, int rgb, boolean bright) {
        boolean metal = gold(rgb);
        Matrix4f m = at(p.x, p.y, p.z);
        if (yaw != 0) m.rotateY(-yaw);
        String mesh = metal && yaw > .77 && yaw < .79 ? "gota" : sx == sz && sy < sx * .5 ? "disco" : "ponto";
        put(mesh, m.scale(g(sx), g(sy), g(sz)), rgb, 1, metal ? rgb == BenchGames.GOLD ? .12f : 0 : bright ? 1.5f : 0, metal ? 2 : 1, null);
    }

    @Override
    void glow(Vec3 p, double r, int rgb, double a) {
        if (a <= .01 || r <= 0) return;
        Vec3 q = moved(p), x = BenchView.camRight().scale(r * 1.7), y = BenchView.camUp().scale(r * 1.7);
        quad(q.subtract(x).subtract(y), q.add(x).subtract(y), q.add(x).add(y), q.subtract(x).add(y), 0, 1, rgb, a * .9);
        light(q.add(BenchView.cam().subtract(q).normalize().scale(.6)), r * 5 + 4, rgb, a * Math.min(3, r) * 2.6);
    }

    void light(Vec3 p, double reach, int rgb, double power) {
        c.lights.add(new Cine.Light(p, g(reach), g(Math.pow((rgb >> 16 & 255) / 255.0, 2.2)), g(Math.pow((rgb >> 8 & 255) / 255.0, 2.2)), g(Math.pow((rgb & 255) / 255.0, 2.2)), power * lit));
    }

    private Vec3 moved(Vec3 p) {
        Vector3f v = base.transformPosition(new Vector3f(g(p.x), g(p.y), g(p.z)));
        return new Vec3(v.x, v.y, v.z);
    }

    private void corner(Vec3 p, double u, double v, double kind, double gain, int rgb, double a) {
        if (c.glow.remaining() < 11) return;
        c.glow.put(g(p.x)).put(g(p.y)).put(g(p.z)).put(g(u)).put(g(v)).put(g(kind)).put(g(gain)).put((rgb >> 16 & 255) / 255f).put((rgb >> 8 & 255) / 255f).put((rgb & 255) / 255f).put(g(a));
    }

    private void quad(Vec3 a, Vec3 b, Vec3 d, Vec3 e, int kind, double gain, int rgb, double alpha) {
        Vec3[] p = {a, b, d, a, d, e};
        int[][] uv = {{-1, -1}, {1, -1}, {1, 1}, {-1, -1}, {1, 1}, {-1, 1}};
        for (int i = 0; i < 6; i++) corner(p[i], uv[i][0], uv[i][1], kind, gain, rgb, alpha);
    }

    /** Faixa de a ate b virada para a camera; kind 1 raio, 2 traco de tela. */
    private void strip(Vec3 a, Vec3 b, double w, int kind, double gain, int rgb, double alpha) {
        Vec3 s = b.subtract(a).cross(BenchView.cam().subtract(a)).normalize().scale(w);
        quad(a.subtract(s), a.add(s), b.add(s), b.subtract(s), kind, gain, rgb, alpha);
    }

    @Override void ray(Vec3 a, Vec3 b, double w, int rgb, double alpha) { strip(moved(a), moved(b), w * 4.5, 1, 1.6, rgb, alpha); }

    @Override void wall(Vec3 a, Vec3 b, double w, int rgb, double alpha) { strip(moved(a), moved(b), w * .75, 2, 1.7, rgb, alpha); }

    @Override
    void spark(Vec3 at, Vec3 vel, double size, int rgb, boolean bright) {
        if (!bright) {
            double r = size * 5;
            Vec3 x = BenchView.camRight().scale(r), y = BenchView.camUp().scale(r);
            quad(at.subtract(x).subtract(y), at.add(x).subtract(y), at.add(x).add(y), at.subtract(x).add(y), 3, 1, 0x8890A0, .10);
        } else strip(at, at.add(vel.scale(.028)).add(0, .02, 0), size * .75, 1, 1.5, rgb, 1);
    }

    @Override void lamp(double on) { put("lampada", at(0, 0, 0), 0xFFF0D8, 1, (float) (on * 3.2), 1, null); }

    @Override void lever(Vec3 at, float pitch) { put("alavanca", at(at.x, at.y, at.z).rotateX((float) Math.toRadians(pitch)), 0, 0, 0, 1, null); }

    /** O olho: tela de pixels, com duas palpebras de aco que se recolhem para a borda. */
    @Override
    void eye(Vec3 off, double lid, Vec3 look, double power, double near) {
        Vec3 e = new Vec3(16, 23, -.3).add(off);
        part("olho_aro", e.x, e.y, e.z);
        part("olho", e.x, e.y, e.z);
        c.eyePower = Math.max(0, power);
        c.gaze = new Vec3(Math.round(look.x * 2.4) / 2.0, Math.round(look.y * 2.4) / 2.0, 0);           // anda de meio em meio pixel
        float open = (float) Math.max(.14, 1 - .86 * lid);
        put("palpebra", at(e.x, e.y - 3.5, e.z).scale(1, open, 1).translate(0, 3.5f, 0), 0, 0, 0, 1, null);
        put("palpebra", at(e.x, e.y + 3.5, e.z).rotateZ((float) Math.PI).scale(1, open, 1).translate(0, 3.5f, 0), 0, 0, 0, 1, null);
        if (power <= .02) return;
        double q = power * (.2 + .8 * lid);
        light(moved(e.add(look.x * .6, look.y * .6, -7)), 34, 0xFF5A18, q * 9);
        if (lid < .5) ray(e.add(-3, 0, -3.3), e.add(3, 0, -3.3), .05, 0xFF5A18, power * .8 * (1 - lid * 2));
    }

    // ------------------------------------------------------------------ formas livres
    /** Fio de secao quadrada, um cubinho comprido por trecho. */
    @Override
    void tube(List<Vec3> pts, double r, int rgb) {
        int first = c.free.position() / 20;
        r = Math.max(r * .9, .14);
        for (int i = 0; i + 1 < pts.size(); i++) {
            Vec3 a = pts.get(i), b = pts.get(i + 1), t = b.subtract(a);
            if (t.lengthSqr() < 1e-6) continue;
            t = t.normalize();
            Vec3 x = t.cross(new Vec3(.2, .3, 1)).normalize().scale(r), y = x.cross(t).normalize().scale(r);
            block(a.subtract(t.scale(r * .4)), b.add(t.scale(r * .4)), x, y, 14, null);
        }
        c.solid.add(new Cine.Draw(null, first, c.free.position() / 20 - first, new Matrix4f(base), rgb, 1, 0, 1, null));
    }

    /** Caixa de a ate b com meias larguras x, y. skin: {u, v} do canto da textura do braco (largura {@code skin[2]}), do ombro (a) a mao (b). */
    private void block(Vec3 a, Vec3 b, Vec3 x, Vec3 y, int mat, double[] skin) {
        Vec3[] s = {x.scale(-1), y.scale(-1), x, y};                                          // lados na ordem da skin: fora, frente, dentro, costas
        Vec3 t = b.subtract(a).normalize();
        double u = skin == null ? 0 : skin[0];
        for (int i = 0; i < 4; i++) {
            Vec3 n = s[i], w = s[(i + 1) % 4];
            double wide = skin == null ? 0 : i % 2 == 0 ? 4 : skin[2];
            face(a.add(n).subtract(w), a.add(n).add(w), b.add(n).add(w), b.add(n).subtract(w), n.normalize(), mat, u, skin == null ? 0 : skin[1], u + wide, skin == null ? 0 : skin[3]);
            u += wide;
        }
        double q = skin == null ? 0 : skin[0] + 4 + skin[2], v = skin == null ? 0 : skin[4];
        face(b.subtract(x).subtract(y), b.add(x).subtract(y), b.add(x).add(y), b.subtract(x).add(y), t, mat, q, v, q + (skin == null ? 0 : skin[2]), v + (skin == null ? 0 : 4));
        face(a.subtract(x).subtract(y), a.add(x).subtract(y), a.add(x).add(y), a.subtract(x).add(y), t.scale(-1), mat, q, v, q + (skin == null ? 0 : skin[2]), v + (skin == null ? 0 : 4));
    }

    private void face(Vec3 a, Vec3 b, Vec3 d, Vec3 e, Vec3 n, int mat, double u0, double v0, double u1, double v1) {
        vertex(a, n, mat, u0, v0); vertex(b, n, mat, u1, v0); vertex(d, n, mat, u1, v1);
        vertex(a, n, mat, u0, v0); vertex(d, n, mat, u1, v1); vertex(e, n, mat, u0, v1);
    }

    /**
     * Braco do Minecraft: uma caixa so, com a skin do jogador. fist = meio da ponta da mao; dir = do ombro para a mao; back = costas da mao.
     * O pixel nunca estica: passando dos 12 da skin, a manga do ombro continua ate sair da tela.
     */
    void arm(Vec3 fist, Vec3 dir, Vec3 back, double size, double length, boolean left, boolean slim, boolean sleeve) {
        int first = c.free.position() / 20;
        Vec3 y = back.subtract(dir.scale(back.dot(dir))).normalize(), x = y.cross(dir).normalize().scale(left ? -1 : 1);
        double thin = slim ? 3 : 4, row = size;
        for (int layer = 0; layer < (sleeve ? 2 : 1); layer++) {
            double grow = layer * .25 * size, u = left ? layer == 0 ? 32 : 48 : 40, v = (left ? 48 : layer == 0 ? 16 : 32);
            Vec3 hx = x.scale(thin * size / 2 + grow), hy = y.scale(2 * size + grow);
            // na skin o lado "fora" vem primeiro; aqui x aponta para fora
            Vec3 end = fist.add(dir.scale(grow)), mid = fist.subtract(dir.scale(12 * row));
            block(mid, end, y.scale(0).subtract(hx), hy.scale(-1), 18, new double[]{u, v + 4, thin, v + 16, v});
            for (double at = 12 * row; at < length; at += 3 * row) {
                Vec3 q = fist.subtract(dir.scale(at));
                block(q.subtract(dir.scale(3 * row)), q, y.scale(0).subtract(hx), hy.scale(-1), 18, new double[]{u, v + 4, thin, v + 7, v});
            }
        }
        c.solid.add(new Cine.Draw(null, first, c.free.position() / 20 - first, new Matrix4f(base), 0, 0, 0, 1, null));
    }

    private void vertex(Vec3 p, Vec3 n, int mat, double u, double v) {
        if (c.free.remaining() < 20) return;
        c.free.putFloat(g(p.x)).putFloat(g(p.y)).putFloat(g(p.z)).put((byte) (n.x * 127)).put((byte) (n.y * 127)).put((byte) (n.z * 127)).put((byte) mat).put((byte) 128).put((byte) (int) Math.round(u * 3)).put((byte) (int) Math.round(v * 3)).put((byte) 0);
    }
}
