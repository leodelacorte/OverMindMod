package com.modtek.colony;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/**
 * Os rastros de feromonio de um Formigueiro. Quem traz algo deixa o caminho (da fonte ate o destino); as outras o
 * seguem. Entre dois caminhos para o mesmo lugar fica o mais curto, e o que ninguem refresca evapora.
 */
public final class Scents {
    public static final int LIFE = 1200, MAX = 24, LENGTH = 64;

    private static final class Scent {
        List<BlockPos> path;
        int life = LIFE;

        Scent(List<BlockPos> path) { this.path = path; }
    }

    private final List<Scent> all = new ArrayList<>();

    public int size() { return all.size(); }

    /** {@code path} vai da fonte (inicio) ao destino (fim). */
    public void lay(List<BlockPos> path) {
        if (path.size() < 3) return;
        List<BlockPos> copy = new ArrayList<>(path.subList(0, Math.min(LENGTH, path.size())));
        for (Scent s : all) {
            if (!close(s.path.get(0), copy.get(0)) || !close(last(s.path), last(copy))) continue;
            if (copy.size() < s.path.size()) s.path = copy;
            s.life = LIFE;
            return;
        }
        if (all.size() >= MAX) all.remove(0);
        all.add(new Scent(copy));
    }

    /**
     * O proximo ponto do rastro para quem esta em {@code here} e vai ate {@code goal}: rumo a fonte (volta pelo
     * caminho) ou rumo ao destino. null = nao ha rastro por perto, va direto.
     */
    @Nullable
    public BlockPos step(BlockPos here, BlockPos goal) {
        for (Scent s : all) {
            boolean toSource = close(s.path.get(0), goal), toEnd = close(last(s.path), goal);
            if (!toSource && !toEnd) continue;
            int near = -1;
            double best = 9;
            for (int i = 0; i < s.path.size(); i++) {
                double d = s.path.get(i).distSqr(here);
                if (d < best) {
                    best = d;
                    near = i;
                }
            }
            if (near < 0) continue;
            int next = toSource ? near - 2 : near + 2;
            if (next < 0 || next >= s.path.size()) return null;
            return s.path.get(next);
        }
        return null;
    }

    /** Ha rastro saindo de perto daqui? */
    public boolean marks(BlockPos source) { return all.stream().anyMatch(s -> close(s.path.get(0), source)); }

    public void tick(ServerLevel level) {
        all.removeIf(s -> --s.life <= 0);
        if (level.getGameTime() % 10 != 0) return;
        for (Scent s : all)
            for (BlockPos p : s.path)
                if (level.random.nextInt(LIFE) < s.life / 3)
                    level.sendParticles(new DustParticleOptions(new Vector3f(.4f, 1f, .35f), .45f), p.getX() + .5, p.getY() + .12, p.getZ() + .5, 1, .12, 0, .12, 0);
    }

    private static BlockPos last(List<BlockPos> l) { return l.get(l.size() - 1); }

    private static boolean close(BlockPos a, BlockPos b) { return a.distSqr(b) <= 9; }
}
