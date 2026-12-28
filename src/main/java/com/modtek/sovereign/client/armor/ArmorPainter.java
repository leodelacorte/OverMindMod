package com.modtek.sovereign.client.armor;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.modtek.sovereign.client.fx.LiquidMetalMath;
import com.modtek.sovereign.energy.ForgedMetal;
import net.minecraft.client.renderer.LightTexture;
import org.joml.Vector3f;

import java.util.IdentityHashMap;
import java.util.Map;
import java.util.function.Predicate;

/**
 * Desenha os ossos do modelo da armadura. Quando ela está inteira, as faces saem direto; durante a
 * montagem, o autorreparo ou a falta de metal, cada face é dividida em células que podem estar sólidas,
 * avariadas, escorrendo ou sumidas.
 */
public final class ArmorPainter {
    /** O que esta passada desenha. */
    public enum Pass { CLEAN, DAMAGED, LIQUID }

    /**
     * @param piece    índice da peça para a montagem: capacete, peitoral, calças, botas
     * @param progress montagem, 0 a 1
     * @param repaired autorreparo, 0 a 1
     * @param reserve  reserva de metal, 0 a 1
     */
    public record State(int piece, float progress, float repaired, float reserve, float time, ForgedMetal metal) {
        public boolean whole() {
            return progress >= 1.0F && repaired >= 1.0F && reserve >= LiquidMetalMath.WHOLE;
        }
    }

    /** As malhas em células de cada face, montadas uma vez só. */
    private static final Map<ArmorMesh.Quad, Grid> GRIDS = new IdentityHashMap<>();

    /**
     * A face dividida em células: cantos, o que só depende da posição (calculado uma vez) e o estado de cada
     * célula, que as três passadas do mesmo quadro dividem.
     */
    private static final class Grid {
        final int across, down;
        /** Cantos em blocos e em pixels do modelo, e meio de cada célula em pixels. */
        final float[] corner, mid;
        /** Reserva abaixo da qual a célula some. */
        final float[] vanish;
        /** Quando a montagem chega a cada célula, para a peça {@code piece}. */
        float[] arrival;
        int arrivalPiece = -1;
        final byte[] state;
        final boolean[] draining;
        final int[] count = new int[5];
        float progress = Float.NaN, repaired, reserve;
        int piece;
        /** Cor e relevo do metal líquido em cada canto, válidos para o quadro de número {@code stamp}. */
        int[] color, stamp;
        float[] lift;

        Grid(ArmorMesh.Quad quad, int part) {
            ArmorMesh.Vertex[] v = quad.vertices();
            across = count(v[0].position(), v[1].position());
            down = count(v[1].position(), v[2].position());
            corner = new float[(across + 1) * (down + 1) * 3];
            Vector3f p = new Vector3f();
            for (int j = 0; j <= down; j++) {
                for (int i = 0; i <= across; i++) {
                    point(v, i / (float) across, j / (float) down, p);
                    int at = (j * (across + 1) + i) * 3;
                    corner[at] = p.x;
                    corner[at + 1] = p.y;
                    corner[at + 2] = p.z;
                }
            }
            mid = new float[across * down * 3];
            vanish = new float[across * down];
            state = new byte[across * down];
            draining = new boolean[across * down];
            for (int i = 0; i < across; i++) {
                for (int j = 0; j < down; j++) {
                    point(v, (i + 0.5F) / across, (j + 0.5F) / down, p);
                    int cell = i * down + j;
                    mid[cell * 3] = p.x * 16.0F;
                    mid[cell * 3 + 1] = p.y * 16.0F;
                    mid[cell * 3 + 2] = p.z * 16.0F;
                    vanish[cell] = LiquidMetalMath.vanishPoint(part, mid[cell * 3], mid[cell * 3 + 1], mid[cell * 3 + 2]);
                }
            }
        }

        void update(State s) {
            if (s.progress == progress && s.repaired == repaired && s.reserve == reserve && s.piece == piece) {
                return;
            }
            progress = s.progress;
            repaired = s.repaired;
            reserve = s.reserve;
            piece = s.piece;
            if (progress < 1.0F && arrivalPiece != piece) {
                arrivalPiece = piece;
                arrival = new float[across * down];
                for (int cell = 0; cell < arrival.length; cell++) {
                    arrival[cell] = LiquidMetalMath.arrival(piece, mid[cell * 3], mid[cell * 3 + 1], mid[cell * 3 + 2]);
                }
            }
            java.util.Arrays.fill(count, 0);
            for (int cell = 0; cell < state.length; cell++) {
                int now = progress < 1.0F ? LiquidMetalMath.assemblyState(arrival[cell], progress)
                        : LiquidMetalMath.state(piece, mid[cell * 3], mid[cell * 3 + 1], mid[cell * 3 + 2], progress, repaired);
                // Falta de metal: o pedaço escorre e depois some
                int fuel = LiquidMetalMath.reserveState(vanish[cell], reserve);
                boolean drains = now != LiquidMetalMath.HIDDEN && fuel == LiquidMetalMath.MOLTEN;
                if (fuel == LiquidMetalMath.HIDDEN) {
                    now = LiquidMetalMath.HIDDEN;
                } else if (drains) {
                    now = LiquidMetalMath.MOLTEN;
                }
                state[cell] = (byte) now;
                draining[cell] = drains;
                count[now]++;
            }
        }
    }

    /** Onde os vértices vão parar; a matriz e a normal já ficam prontas para a face inteira. */
    private static final class Target {
        final PoseStack pose;
        final VertexConsumer buffer;
        final ArmorMesh.Bone bone;
        final int light, overlay;
        final Predicate<ArmorMesh.Quad> shows;
        final Vector3f at = new Vector3f(), normal = new Vector3f();

        Target(PoseStack pose, VertexConsumer buffer, ArmorMesh.Bone bone, int light, int overlay,
               Predicate<ArmorMesh.Quad> shows) {
            this.pose = pose;
            this.buffer = buffer;
            this.bone = bone;
            this.light = light;
            this.overlay = overlay;
            this.shows = shows;
        }

        void face(Vector3f n) {
            pose.last().normal().transform(normal.set(-n.x, -n.y, n.z));
        }
    }

    /** Número do desenho em curso: os cantos do metal líquido calculados num valem só para ele. */
    private static int frame;

    private ArmorPainter() {
    }

    /** Esquece as malhas, quando o modelo é recarregado. */
    public static void forget() {
        GRIDS.clear();
    }

    /**
     * Desenha um osso e os filhos dele. A pose deve estar na articulação da parte do corpo
     * correspondente ({@code bone.pivot()}).
     */
    public static void draw(PoseStack pose, VertexConsumer buffer, ArmorMesh.Bone bone, State state, Pass pass,
                            int light, int overlay) {
        draw(pose, buffer, bone, state, pass, light, overlay, null);
    }

    /** @param shows quando não é nulo, só as faces aceitas (as que têm algo para acender) */
    public static void draw(PoseStack pose, VertexConsumer buffer, ArmorMesh.Bone bone, State state, Pass pass,
                            int light, int overlay, Predicate<ArmorMesh.Quad> shows) {
        draw(new Target(pose, buffer, bone, light, overlay, shows), bone, state, pass);
    }

    private static void draw(Target target, ArmorMesh.Bone current, State state, Pass pass) {
        int part = LiquidMetalMath.part(current.name());
        // Parte que ainda não perdeu nada, numa armadura montada e consertada: as faces saem inteiras
        boolean solid = state.progress >= 1.0F && state.repaired >= 1.0F && LiquidMetalMath.intact(part, state.reserve);
        if (!solid || pass == Pass.CLEAN) {
            for (var cube : current.cubes()) {
                for (ArmorMesh.Quad quad : cube) {
                    if (isInvisible(quad) || target.shows != null && !target.shows.test(quad)) {
                        continue;
                    }
                    if (solid) {
                        whole(target, quad);
                    } else {
                        cells(target, quad, part, state, pass);
                    }
                }
            }
        }
        for (ArmorMesh.Bone child : current.children()) {
            draw(target, child, state, pass);
        }
    }

    private static void whole(Target target, ArmorMesh.Quad quad) {
        target.face(quad.normal());
        for (ArmorMesh.Vertex v : quad.vertices()) {
            Vector3f p = v.position();
            put(target, p.x, p.y, p.z, v.u(), v.v(), target.light, 0xFFFFFF);
        }
    }

    private static void cells(Target target, ArmorMesh.Quad quad, int part, State s, Pass pass) {
        Grid grid = GRIDS.computeIfAbsent(quad, q -> new Grid(q, part));
        grid.update(s);
        int all = grid.state.length;
        if (pass == Pass.CLEAN && grid.count[LiquidMetalMath.SOLID] == all) {
            // Todas as células sólidas desenham exatamente a face inteira
            whole(target, quad);
            return;
        }
        int wanted = switch (pass) {
            case CLEAN -> grid.count[LiquidMetalMath.SOLID];
            case DAMAGED -> grid.count[LiquidMetalMath.DAMAGED];
            case LIQUID -> grid.count[LiquidMetalMath.MOLTEN] + grid.count[LiquidMetalMath.HOLE];
        };
        ArmorMesh.Vertex[] v = quad.vertices();
        Vector3f n = quad.normal();
        target.face(n);
        if (wanted > 0) {
            if (pass == Pass.LIQUID && grid.color == null) {
                int corners = (grid.across + 1) * (grid.down + 1);
                grid.color = new int[corners];
                grid.stamp = new int[corners];
                grid.lift = new float[corners];
            }
            frame++;
            for (int i = 0; i < grid.across; i++) {
                for (int j = 0; j < grid.down; j++) {
                    int cell = i * grid.down + j;
                    int state = grid.state[cell];
                    boolean take = switch (pass) {
                        case CLEAN -> state == LiquidMetalMath.SOLID;
                        case DAMAGED -> state == LiquidMetalMath.DAMAGED;
                        case LIQUID -> state == LiquidMetalMath.MOLTEN || state == LiquidMetalMath.HOLE;
                    };
                    if (!take) {
                        continue;
                    }
                    for (int corner = 0; corner < 4; corner++) {
                        int ci = i + (corner == 1 || corner == 2 ? 1 : 0), cj = j + (corner >= 2 ? 1 : 0);
                        int index = cj * (grid.across + 1) + ci;
                        float x = grid.corner[index * 3], y = grid.corner[index * 3 + 1], z = grid.corner[index * 3 + 2];
                        if (pass != Pass.LIQUID) {
                            float across = ci / (float) grid.across, down = cj / (float) grid.down;
                            put(target, x, y, z, mix(v[0].u(), v[1].u(), v[3].u(), v[2].u(), across, down),
                                    mix(v[0].v(), v[1].v(), v[3].v(), v[2].v(), across, down), target.light, 0xFFFFFF);
                            continue;
                        }
                        boolean draining = grid.draining[cell];
                        boolean hole = state == LiquidMetalMath.HOLE;
                        // O mesmo canto serve às células vizinhas, salvo onde a cor depende da célula
                        boolean shared = !hole && !draining;
                        int color;
                        float lift;
                        if (shared && grid.stamp[index] == frame) {
                            color = grid.color[index];
                            lift = grid.lift[index];
                        } else {
                            float px = x * 16.0F, py = y * 16.0F, pz = z * 16.0F;
                            lift = 0.0F;
                            if (hole) {
                                color = LiquidMetalMath.interior(px, py, pz, s.time);
                            } else {
                                float phase = draining ? LiquidMetalMath.reservePhase(part, grid.mid[cell * 3],
                                        grid.mid[cell * 3 + 1], grid.mid[cell * 3 + 2], s.reserve)
                                        : LiquidMetalMath.moltenPhase(s.piece, px, py, pz, s.progress, s.repaired);
                                lift = (s.progress < 1.0F || draining ? LiquidMetalMath.bulge(px, py, pz, phase, s.time)
                                        : LiquidMetalMath.patchBulge(px, py, pz, s.time)) / 16.0F;
                                color = s.metal.tint(LiquidMetalMath.chrome(px, py, pz, n.x, n.y, n.z, phase, s.time, s.metal.glow()));
                            }
                            if (shared) {
                                grid.stamp[index] = frame;
                                grid.color[index] = color;
                                grid.lift[index] = lift;
                            }
                        }
                        put(target, x + n.x * lift, y + n.y * lift, z + n.z * lift, 0.5F, 0.5F, LightTexture.FULL_BRIGHT, color);
                    }
                }
            }
        }
        if (pass == Pass.LIQUID && s.progress >= 1.0F && s.repaired < 1.0F) {
            strands(target, v, n, s);
        }
    }

    /** Filamentos prateados esticados sobre os buracos de uma face. */
    private static void strands(Target target, ArmorMesh.Vertex[] v, Vector3f n, State s) {
        float width = v[0].position().distance(v[1].position()) * 16.0F;
        float height = v[1].position().distance(v[2].position()) * 16.0F;
        if (width < 0.5F || height < 0.5F) {
            return;
        }
        target.face(n);
        Vector3f center = point(v, 0.5F, 0.5F);
        float seed = Math.abs(center.x * 91.0F + center.y * 57.0F + center.z * 33.0F);
        int count = Math.max(1, (int) (height / LiquidMetalMath.STRAND_SPACING));
        int steps = (int) Math.ceil(width / LiquidMetalMath.STRAND_STEP);
        float step = width / steps;
        for (int k = 0; k < count; k++) {
            for (int i = 0; i < steps; i++) {
                float u0 = i * step, u1 = u0 + step;
                float v0 = LiquidMetalMath.strandPath(k, count, u0, width, height, seed, s.time);
                float v1 = LiquidMetalMath.strandPath(k, count, u1, width, height, seed, s.time);
                if (Math.min(v0, v1) < 0.1F || Math.max(v0, v1) > height - 0.1F) {
                    continue;
                }
                Vector3f mid = point(v, (u0 + u1) * 0.5F / width, (v0 + v1) * 0.5F / height);
                float px = mid.x * 16.0F, py = mid.y * 16.0F, pz = mid.z * 16.0F;
                float half = LiquidMetalMath.strandWidth(k, px, py, pz, s.repaired, s.time);
                if (half <= 0.0F) {
                    continue;
                }
                // Ponta solta: o segmento seguinte está rompido, mas ainda dentro do buraco
                Vector3f next = point(v, Math.min(1.0F, (u1 + step * 0.5F) / width), v1 / height);
                boolean tip = LiquidMetalMath.isHole(next.x * 16.0F, next.y * 16.0F, next.z * 16.0F)
                        && LiquidMetalMath.strandWidth(k, next.x * 16.0F, next.y * 16.0F, next.z * 16.0F,
                        s.repaired, s.time) <= 0.0F;
                int color = LiquidMetalMath.strandColor(px, py, pz, s.time, tip, s.metal.glow());
                float lift = 0.14F / 16.0F;
                float[][] corners = {{u0, v0 - half}, {u1, v1 - half}, {u1, v1 + half}, {u0, v0 + half}};
                for (float[] corner : corners) {
                    Vector3f p = point(v, corner[0] / width, corner[1] / height).add(n.x * lift, n.y * lift, n.z * lift);
                    put(target, p.x, p.y, p.z, 0.5F, 0.5F, LightTexture.FULL_BRIGHT, color);
                }
            }
        }
    }

    /** Faces que apontam para a área vazia do atlas não desenham nada nem viram metal. */
    private static boolean isInvisible(ArmorMesh.Quad quad) {
        float u = 0.0F, v = 0.0F;
        for (ArmorMesh.Vertex vertex : quad.vertices()) {
            u += vertex.u() / 4.0F;
            v += vertex.v() / 4.0F;
        }
        return u > 495.0F / 512.0F && v > 235.0F / 512.0F && v < 253.0F / 512.0F;
    }

    private static int count(Vector3f from, Vector3f to) {
        int cells = (int) Math.ceil(from.distance(to) * 16.0F / LiquidMetalMath.CELL);
        return Math.max(1, Math.min(LiquidMetalMath.MAX_CELLS, cells));
    }

    private static Vector3f point(ArmorMesh.Vertex[] v, float s, float t) {
        return point(v, s, t, new Vector3f());
    }

    private static Vector3f point(ArmorMesh.Vertex[] v, float s, float t, Vector3f out) {
        Vector3f a = v[0].position(), b = v[1].position(), c = v[2].position(), d = v[3].position();
        float x = a.x + (b.x - a.x) * s, y = a.y + (b.y - a.y) * s, z = a.z + (b.z - a.z) * s;
        float u = d.x + (c.x - d.x) * s, w = d.y + (c.y - d.y) * s, k = d.z + (c.z - d.z) * s;
        return out.set(x + (u - x) * t, y + (w - y) * t, z + (k - z) * t);
    }

    private static float mix(float a, float b, float c, float d, float s, float t) {
        float top = a + (b - a) * s;
        float bottom = c + (d - c) * s;
        return top + (bottom - top) * t;
    }

    /** Converte do espaço do modelo (x espelhado, y a partir dos pés) para o espaço da parte do corpo. */
    private static void put(Target target, float x, float y, float z, float u, float v, int light, int rgb) {
        Vector3f pivot = target.bone.pivot();
        Vector3f at = target.pose.last().pose().transformPosition(
                target.at.set(-x - pivot.x / 16.0F, pivot.y / 16.0F - y, z - pivot.z / 16.0F));
        Vector3f n = target.normal;
        // A escrita de uma vez só é o caminho rápido do jogo para este formato
        target.buffer.vertex(at.x, at.y, at.z, ((rgb >> 16) & 0xFF) / 255.0F, ((rgb >> 8) & 0xFF) / 255.0F,
                (rgb & 0xFF) / 255.0F, 1.0F, u, v, target.overlay, light, n.x, n.y, n.z);
    }
}
