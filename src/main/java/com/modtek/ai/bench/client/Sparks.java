package com.modtek.ai.bench.client;

import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.ArrayList;
import java.util.List;

/** Faiscas, pingos, bolhas e fumaca em cima da bancada, em pixels dela. Caem, quicam na mesa e somem. */
@OnlyIn(Dist.CLIENT)
final class Sparks {
    private static final int MAX = 260;

    private static final class One {
        Vec3 at, vel;
        double life, all, size, fall;
        int rgb;
        boolean lit;
    }

    private final List<One> list = new ArrayList<>();

    void clear() { list.clear(); }

    void add(Vec3 at, Vec3 vel, double life, double size, double fall, int rgb, boolean lit) {
        if (list.size() >= MAX || com.modtek.core.ModClientConfig.particleChance() < BenchView.RND.nextFloat()) return;
        One o = new One();
        o.at = at;
        o.vel = vel;
        o.life = o.all = life;
        o.size = size;
        o.fall = fall;
        o.rgb = rgb;
        o.lit = lit;
        list.add(o);
    }

    /** Punhado para todos os lados. */
    void burst(Vec3 at, int n, double force, int rgb) {
        var r = BenchView.RND;
        for (int i = 0; i < n; i++) add(at, new Vec3(r.nextGaussian(), Math.abs(r.nextGaussian()) * 1.2 + .3, r.nextGaussian()).scale(force * (.4 + r.nextDouble())), .25 + r.nextDouble() * .45, .1 + r.nextDouble() * .14, 46, rgb, true);
    }

    void smoke(Vec3 at, int rgb) {
        var r = BenchView.RND;
        add(at, new Vec3(r.nextGaussian() * .5, 2.4 + r.nextDouble() * 2, r.nextGaussian() * .5), .7 + r.nextDouble() * .6, .22 + r.nextDouble() * .2, -.5, rgb, false);
    }

    void tick(double dt) {
        for (One o : list) {
            o.life -= dt;
            o.vel = new Vec3(o.vel.x, o.vel.y - o.fall * dt, o.vel.z);
            o.at = o.at.add(o.vel.scale(dt));
            if (o.fall > 10 && o.at.y < 14.2 && o.vel.y < 0) {
                o.at = new Vec3(o.at.x, 14.2, o.at.z);
                o.vel = new Vec3(o.vel.x * .5, -o.vel.y * .35, o.vel.z * .5);
            }
        }
        list.removeIf(o -> o.life <= 0);
    }

    void draw(Pen p) {
        for (One o : list) {
            double s = o.size * Math.min(1, o.life / o.all * 1.6);
            p.spark(o.at, o.vel, s, o.rgb, o.lit);
        }
    }
}
