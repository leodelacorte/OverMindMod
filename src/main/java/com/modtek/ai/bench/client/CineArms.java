package com.modtek.ai.bench.client;

import com.modtek.ai.bench.BenchStep;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.joml.Matrix4f;

import java.util.List;

/** Os dois bracos do jogador vistos pelos olhos dele: bracos do Minecraft, retos e com a skin dele, mas que trabalham. */
@OnlyIn(Dist.CLIENT)
final class CineArms {
    /** Lado de um pixel da skin, em pixels da bancada. */
    private static final double S = .66;

    private final int side;
    private Vec3 at, back;
    private double wake, tap;

    CineArms(int side) { this.side = side; }

    void reset() {
        at = back = null;
        wake = 0;
    }

    /** Leva a ponta do punho a {@code goal}. snap = colada no ponto (a mao que trabalha), senao chega macia. */
    void move(double dt, Vec3 goal, Vec3 b, boolean press, boolean snap) {
        wake = Math.min(1, wake + dt * 1.25);
        tap += ((press ? 1 : 0) - tap) * (1 - Math.exp(-16 * dt));
        double in = 1 - Math.pow(1 - wake, 3);
        Vec3 w = goal.add(0, -9 * (1 - in), -9 * (1 - in));                                   // no comeco a mao entra em quadro
        at = at == null || snap ? w : at.lerp(w, 1 - Math.exp(-7 * dt));
        back = back == null ? b : back.lerp(b, 1 - Math.exp(-9 * dt)).normalize();
    }

    void draw(CinePen p, AbstractClientPlayer pl, Vec3 shoulder) {
        if (at == null) return;
        boolean left = side < 0;
        Vec3 d = at.subtract(shoulder);
        double len = d.length();
        p.arm(at, d.scale(1 / len), back.add(0, 0, .12 * tap), S, Math.max(12 * S, len), left, pl.getModelName().equals("slim"), pl.isModelPartShown(left ? PlayerModelPart.LEFT_SLEEVE : PlayerModelPart.RIGHT_SLEEVE));
    }

    // ------------------------------------------------------------------ os dois juntos
    private static final CineArms MAIN = new CineArms(1), LEFT = new CineArms(-1), MAIN_L = new CineArms(-1), OTHER_R = new CineArms(1);
    private static BenchGame seen;

    static void clear() {
        for (CineArms a : new CineArms[]{MAIN, LEFT, MAIN_L, OTHER_R}) a.reset();
        seen = null;
    }

    static void both(CinePen p, AbstractClientPlayer pl, BenchGame game, Hand h, double dt) {
        int side = pl.getMainArm() == HumanoidArm.LEFT ? -1 : 1;
        CineArms main = side > 0 ? MAIN : MAIN_L, off = side > 0 ? LEFT : OTHER_R;
        if (game != seen) {
            if (seen == null || !tool(seen).equals(tool(game))) main.wake = seen == null ? 0 : .25;                       // sai de quadro e volta com a ferramenta nova
            seen = game;
        }
        Vec3 cam = BenchView.cam(), look = BenchView.camForward(), flat = new Vec3(look.x, 0, look.z).normalize(), right = BenchView.camRight();
        double breath = Math.sin(BenchView.clock * 1.5) * .12;
        Vec3 up = new Vec3(0, 1, 0), base = cam.add(0, -11 + breath, 0).subtract(flat.scale(1));
        Vec3 sh = base.add(right.scale(9 * side)), so = base.add(right.scale(-9 * side));

        Vec3 tip = h.tip.add(cam.subtract(h.tip).normalize().scale(game.hover() * (1 - h.depth()))).add(h.tremble()), lag = h.lag();
        Vec3 b = new Vec3(side * (.18 + h.roll() * .012), 1, 0).normalize();
        String tool = tool(game);
        if (game instanceof BenchGames.Idle) main.move(dt, new Vec3(16 + side * 9, 15.7 + breath * .1, 1.6), up, false, false);
        else if (tool.equals("garrafa")) {
            double a = Math.toRadians(158 - 100 * ((BenchGames.Pour) game).flow());
            Vec3 d = new Vec3(side * Math.sin(a), Math.cos(a), -.12).normalize();
            axis(p, tool, tip, d);
            main.move(dt, tip.add(d.scale(4)).add(side * 1.5, .2, -1.0), b, false, true);
        } else if (!tool.isEmpty()) {
            // a ferramenta atravessa o punho, deitada para o lado de quem trabalha: a ponta fica sempre a vista. Na pinca, em pe, por causa do vidro
            Vec3 d = tool.equals("pinca") ? new Vec3(side * .34, .90, -.28).normalize() : new Vec3(side * .60 + h.roll() * .006, .52, -.60).normalize();
            axis(p, tool, tip, d);
            main.move(dt, tip.add(d.scale(tool.equals("pinca") ? 6.4 : 5.2)).add(0, 0, 1.2), b, h.pressed, true);
            if (main.wake < 1) lift(p, main);
        } else main.move(dt, tip.add(side * .9, game instanceof BenchGames.Wake ? -.4 : .9, -.5), b, h.pressed, true);
        support(p, off, -side, game, h, dt, breath);
        if (BenchView.hero != null) return;                                                  // na hora da peca pronta as maos saem de cena
        main.draw(p, pl, sh.add(lag.scale(.5)));
        off.draw(p, pl, so);
    }

    private static String tool(BenchGame g) { return g instanceof BenchGames.Idle ? "" : g.tool(); }

    private static void axis(CinePen p, String tool, Vec3 tip, Vec3 d) {
        Vec3 x = d.cross(new Vec3(0, 0, 1)).normalize(), z = x.cross(d).normalize();
        p.put(tool, CinePen.frame(tip, x, d, z), 0, 0, 0, 1, null);
    }

    private static void lift(CinePen p, CineArms a) {
        // enquanto a mao entra em quadro, a ferramenta vem com ela
        Cine.Draw t = p.c.solid.remove(p.c.solid.size() - 1);
        double k = Math.pow(1 - a.wake, 3) * -9;
        p.c.solid.add(new Cine.Draw(t.mesh(), t.first(), t.count(), new Matrix4f().translate(0, (float) k, (float) k).mul(t.at()), t.rgb(), t.tint(), t.glow(), t.alpha(), t.pin()));
    }

    /** A outra mao: firma o prato, segura o fio de solda, apoia no Nucleo, se assusta quando o olho abre. */
    private static void support(CinePen p, CineArms a, int s, BenchGame game, Hand h, double dt, double breath) {
        BenchStep st = game.step;
        double live = Math.sin(BenchView.clock * .9) * .06, y = 15.7;
        Vec3 up = new Vec3(s * .12, 1, 0).normalize(), at = new Vec3(16 + s * 9, y, 1.6);
        if (st == BenchStep.CUT || st == BenchStep.DRAW) at = new Vec3(3 + s * 5.6, y, 3.4);
        else if (st == BenchStep.ACID) at = new Vec3(s < 0 ? -11.5 : 4, y, .4);
        else if (st == BenchStep.SOLDER) {
            Vec3 t = h.tip.add(s * .4, .3, .1);
            at = t.add(s * 4.2, 1.9, -1.4);
            double far = h.touching() ? 0 : 1.1;
            Vec3 end = t.add(s * far, far * .7, -far * .3), e = a.at == null ? at : a.at.add(-s * .4, 0, .2);
            p.tube(List.of(end, end.lerp(e, .5).add(0, .15, 0), e), .16, BenchGames.STEEL);
        } else if (st == BenchStep.BRAIN || st == BenchStep.NERVES || st == BenchStep.COOL) at = new Vec3(16 + s * 9.5, y, .6);
        else if (st == BenchStep.IGNITE) at = new Vec3(s < 0 ? 31 : 30, y, .4);
        else if (st == BenchStep.WAKE && game instanceof BenchGames.Wake w) {
            double k = w.t < 2.3 ? 0 : Math.exp(-(w.t - 2.3) * .9) * Math.min(1, (w.t - 2.3) * 6);
            at = new Vec3(16 + s * (9 + 3 * k), y + 4.5 * k, .4 - 2.5 * k);                 // recua de susto e volta devagar
        }
        a.move(dt, at.add(live, 0, live), up, false, false);
    }
}
