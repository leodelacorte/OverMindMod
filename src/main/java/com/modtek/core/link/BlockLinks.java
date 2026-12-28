package com.modtek.core.link;

import com.modtek.ModTek;
import com.modtek.chemistry.FluidMachine;
import com.modtek.core.energy.EnergyCubeBlock;
import com.modtek.core.energy.EnergyCubeBlockEntity;
import com.modtek.datacenter.DataLinkBlock;
import com.modtek.datacenter.DatacenterRackBlockEntity;
import com.modtek.datacenter.DatacenterUpsBlockEntity;
import com.modtek.datacenter.KeyboardAndMouseBlock;
import com.modtek.datacenter.PcCaseBlockEntity;
import com.modtek.datacenter.PcMonitorBlock;
import com.modtek.datacenter.PcMonitorBlockEntity;
import com.modtek.datacenter.RackCoolerBlockEntity;
import com.modtek.robotics.DroneDockBlockEntity;
import com.modtek.surgery.SurgicalChamberBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.common.capabilities.ForgeCapabilities;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Cabos e mangueiras curtos que aparecem sozinhos entre blocos que JA trabalham juntos (teclado e monitor, monitor e
 * gabinete, racks vizinhos, nobreak e rack, cubo de energia e maquina...). So desenho: nada aqui passa energia ou dados;
 * cada regra copia a condicao que a maquina de verdade usa. Quem desenha e {@code client.LinkCables}.
 */
public final class BlockLinks {
    /** Tipo de cabo: grossura (raio, em blocos) e cor. */
    public enum Kind {
        USB(.02f, 0x3A3F49, 0x7FE8FF), VIDEO(.03f, 0x2C3038, 0x7FE8FF), NET(.03f, 0x3F7FC4, 0x9FD8FF), POWER(.045f, 0xD07A2E, 0xFFD27A),
        COLD(.05f, 0xA9D3DF, 0xD8F8FF), FLUID(.055f, 0x7E8A5A, 0xC8FF8A), ITEMS(.06f, 0xB08D54, 0xFFE2A0);

        public final float radius;
        public final int color, pulse;

        Kind(float radius, int color, int pulse) {
            this.radius = radius;
            this.color = color;
            this.pulse = pulse;
        }
    }

    /** Um cabo de {@code a} ate {@code b}: o caminho em coordenadas do mundo. {@code on}: tem algo passando. {@code lane}: qual fio do par. */
    public record Link(BlockPos a, BlockPos b, Kind kind, int lane, List<Vec3> path, boolean on) {
        public String key() { return a.asLong() + "/" + b.asLong() + "/" + kind.ordinal() + "/" + lane; }
    }

    private static final double PX = 1 / 16.0;

    private BlockLinks() {}

    /** Os cabos que saem desta maquina. Cada par de blocos aparece uma vez so. */
    public static void of(Level level, BlockEntity be, Consumer<Link> out) {
        BlockState s = be.getBlockState();
        BlockPos p = be.getBlockPos();
        if (be instanceof PcMonitorBlockEntity) {
            monitor(level, p, s, out);
            return;
        }
        if (be instanceof EnergyCubeBlockEntity cube) {
            Direction d = s.getValue(EnergyCubeBlock.FACING);
            BlockEntity to = level.getBlockEntity(p.relative(d));
            if (to != null && !isCable(to.getBlockState()) && to.getCapability(ForgeCapabilities.ENERGY, d.getOpposite()).map(e -> e.canReceive()).orElse(false))
                jumper(level, p, d, Kind.POWER, cube.energy() > 0, false, out);
            return;
        }
        if (be instanceof FluidMachine m) {
            for (Direction d : Direction.values()) {
                BlockEntity to = level.getBlockEntity(p.relative(d));
                if (to == null || isCable(to.getBlockState()) || !to.getCapability(ForgeCapabilities.FLUID_HANDLER, d.getOpposite()).isPresent()) continue;
                if (to instanceof FluidMachine && d.getAxisDirection() == Direction.AxisDirection.NEGATIVE) continue;      // o par ja saiu do outro
                jumper(level, p, d, Kind.FLUID, m.shownLevel(1, 1) > 0, false, out);
            }
            return;
        }
        if (be instanceof DroneDockBlockEntity) for (Direction d : Direction.values()) {
            BlockEntity to = level.getBlockEntity(p.relative(d));
            if (to != null && !(to.getBlockState().getBlock() instanceof DataLinkBlock) && !isCable(to.getBlockState())
                    && to.getCapability(ForgeCapabilities.ITEM_HANDLER, d.getOpposite()).isPresent()) jumper(level, p, d, Kind.ITEMS, false, false, out);
        }
        if (!data(be)) return;
        for (Direction d : new Direction[]{Direction.EAST, Direction.SOUTH, Direction.UP}) {
            BlockEntity to = level.getBlockEntity(p.relative(d));
            if (to == null || !data(to)) continue;
            boolean on = lit(s) || lit(to.getBlockState()), rack = be instanceof DatacenterRackBlockEntity || to instanceof DatacenterRackBlockEntity;
            if (rack && (be instanceof RackCoolerBlockEntity || to instanceof RackCoolerBlockEntity)) jumper(level, p, d, Kind.COLD, on, true, out);
            else {
                jumper(level, p, d, Kind.NET, on, false, out);
                DatacenterUpsBlockEntity ups = be instanceof DatacenterUpsBlockEntity u ? u : to instanceof DatacenterUpsBlockEntity u ? u : null;
                if (rack && ups != null) jumper(level, p, d, Kind.POWER, ups.pct() > 0, false, out);
            }
        }
    }

    private static boolean data(BlockEntity be) {
        return be.getBlockState().getBlock() instanceof DataLinkBlock && !(be instanceof PcMonitorBlockEntity) && !(be instanceof SurgicalChamberBlockEntity) && !isCable(be.getBlockState());
    }

    /** Cabo e tubo de verdade ja mostram a propria ligacao. */
    private static boolean isCable(BlockState s) {
        var id = net.minecraftforge.registries.ForgeRegistries.BLOCKS.getKey(s.getBlock());
        return id == null || id.getPath().contains("cable") || id.getPath().contains("pipe") || !id.getNamespace().equals(ModTek.MOD_ID) && !id.getNamespace().equals("minecraft");
    }

    /** Ligado, online ou ativo, pelo que o proprio bloco mostra. */
    private static boolean lit(BlockState s) {
        for (var p : s.getProperties())
            if (p instanceof BooleanProperty b && (p.getName().equals("powered") || p.getName().equals("active") || p.getName().equals("online")) && s.getValue(b)) return true;
        return false;
    }

    // ------------------------------------------------------------------ mesa do computador
    private static void monitor(Level level, BlockPos p, BlockState s, Consumer<Link> out) {
        boolean on = s.getValue(PcMonitorBlock.ACTIVE);
        for (BlockPos q : BlockPos.betweenClosed(p.offset(-2, -1, -2), p.offset(2, 1, 2))) {
            BlockState k = level.getBlockState(q);
            if (!(k.getBlock() instanceof KeyboardAndMouseBlock) || !p.equals(monitorOf(level, q))) continue;
            BlockPos kb = q.immutable();
            boolean front = local(s, p, Vec3.atCenterOf(kb)).z < 0;
            Direction kBack = k.getValue(HorizontalDirectionalBlock.FACING).getOpposite(), mf = s.getValue(HorizontalDirectionalBlock.FACING), side = front ? mf : mf.getOpposite();
            double[] keys = {9.75, 2.25};
            // cada fio entra do seu lado do pe: o do teclado e o do mouse nao se cruzam
            boolean flip = local(s, p, at(k, kb, keys[0], 0, 14)).x < local(s, p, at(k, kb, keys[1], 0, 14)).x;
            for (int i = 0; i < 2; i++) {
                Vec3 a = at(k, kb, keys[i], .3, 13.6), b = at(s, p, (i == 0) == flip ? 6 : 10, .3, front ? 6.2 : 10.8);
                out.accept(new Link(kb, p, Kind.USB, i, climb(a, kBack, b, side), on));
            }
        }
        PcCaseBlockEntity pc = PcMonitorBlockEntity.nearCase(level, p);
        if (pc == null) return;
        BlockPos c = pc.getBlockPos();
        Direction back = s.getValue(HorizontalDirectionalBlock.FACING).getOpposite();
        Vec3 from = at(s, p, 8, .5, 10.8), d = Vec3.atBottomCenterOf(c).subtract(Vec3.atBottomCenterOf(p));
        Direction toward = d.x == 0 && d.z == 0 ? back : Direction.getNearest(-d.x, 0, -d.z);
        List<Vec3> path;
        if (c.getY() < p.getY() && open(level, c.above()) && (d.x != 0 || d.z != 0)) {                          // gabinete mais baixo: entra por cima
            Vec3 top = new Vec3(c.getX() + .5 + back.getStepX() * .3, c.getY() + height(level, c, .5 + back.getStepX() * .3, .5 + back.getStepZ() * .3) - .02, c.getZ() + .5 + back.getStepZ() * .3);
            Vec3 over = new Vec3(top.x, Math.max(from.y, top.y) + .14, top.z);
            path = new ArrayList<>(curve(from, dir(back).scale(.45), over, dir(toward).scale(.5).add(0, .1, 0), 14));
            path.addAll(curve(over, dir(toward).scale(-.12), top, new Vec3(0, .1, 0), 6).subList(1, 7));
        } else path = climb(from, back, Vec3.atBottomCenterOf(c).add(dir(toward).scale(.48)).add(0, 2.5 * PX, 0), toward);
        out.accept(new Link(p, c, Kind.VIDEO, 0, path, on));
    }

    /** O monitor que este teclado usa: o mais perto dele, no mesmo alcance de {@link PcMonitorBlockEntity#hasKeyboard}. */
    public static BlockPos monitorOf(Level level, BlockPos keyboard) {
        BlockPos best = null;
        for (BlockPos q : BlockPos.betweenClosed(keyboard.offset(-2, -1, -2), keyboard.offset(2, 1, 2)))
            if (level.getBlockState(q).getBlock() instanceof PcMonitorBlock && (best == null || q.distSqr(keyboard) < best.distSqr(keyboard))) best = q.immutable();
        return best;
    }

    // ------------------------------------------------------------------ blocos encostados
    private static void jumper(Level level, BlockPos a, Direction d, Kind kind, boolean on, boolean pair, Consumer<Link> out) {
        BlockPos b = a.relative(d);
        for (int i = 0; i < (pair ? 2 : 1); i++) {
            double off = pair ? i * .2 - .1 : kind == Kind.POWER ? .16 : kind == Kind.NET ? -.16 : 0;            // dois cabos do mesmo par nao se atravessam
            List<Vec3> path = null;
            if (d.getAxis().isHorizontal() && open(level, a.above()) && open(level, b.above())) {
                Vec3 side = new Vec3(Math.abs(d.getStepZ()) * off, 0, Math.abs(d.getStepX()) * off);
                Vec3 p0 = top(level, a, side.add(dir(d).scale(.26))), p1 = top(level, b, side.add(dir(d).scale(-.26)));
                double up = .3 + Math.abs(p0.y - p1.y) * .4;
                path = curve(p0, new Vec3(0, up, 0), p1, new Vec3(0, up, 0), 12);
            } else {                                                                                              // sem espaco em cima: passa por tras
                BlockState s = level.getBlockState(a);
                if (!s.hasProperty(HorizontalDirectionalBlock.FACING)) s = level.getBlockState(b);
                if (!s.hasProperty(HorizontalDirectionalBlock.FACING)) return;
                Direction back = s.getValue(HorizontalDirectionalBlock.FACING).getOpposite();
                if (back.getAxis() == d.getAxis() || !open(level, a.relative(back)) || !open(level, b.relative(back))) return;
                Vec3 side = d.getAxis().isVertical() ? dir(back.getClockWise()).scale(off) : new Vec3(0, off + .15, 0);
                Vec3 out3 = dir(back), p0 = Vec3.atCenterOf(a).add(out3.scale(.46)).add(side).add(dir(d).scale(.26)), p1 = Vec3.atCenterOf(b).add(out3.scale(.46)).add(side).add(dir(d).scale(-.26));
                path = curve(p0, out3.scale(.26), p1, out3.scale(.26), 12);
            }
            out.accept(new Link(a, b, kind, i, path, on));
        }
    }

    private static boolean open(Level level, BlockPos p) { return level.getBlockState(p).getCollisionShape(level, p).isEmpty(); }

    private static Vec3 top(Level level, BlockPos p, Vec3 off) { return new Vec3(p.getX() + .5 + off.x, p.getY() + height(level, p, .5 + off.x, .5 + off.z) - .02, p.getZ() + .5 + off.z); }

    /** Altura do bloco neste ponto dele, pela forma. */
    private static double height(Level level, BlockPos p, double x, double z) {
        VoxelShape s = level.getBlockState(p).getShape(level, p);
        if (s.isEmpty()) return 1;
        double y = s.max(Direction.Axis.Y, Mth.clamp(z, .01, .99), Mth.clamp(x, .01, .99));
        return Double.isFinite(y) ? y : s.max(Direction.Axis.Y);
    }

    // ------------------------------------------------------------------ caminhos
    private static Vec3 dir(Direction d) { return Vec3.atLowerCornerOf(d.getNormal()); }

    /** Ponto do modelo (pixels, frente no norte) no mundo. */
    private static Vec3 at(BlockState s, BlockPos p, double x, double y, double z) {
        Direction f = s.getValue(HorizontalDirectionalBlock.FACING);
        return Vec3.atBottomCenterOf(p).add(dir(f.getClockWise()).scale(x * PX - .5)).add(0, y * PX, 0).add(dir(f.getOpposite()).scale(z * PX - .5));
    }

    /** O contrario: quanto {@code w} esta para o lado e para tras do meio do bloco. */
    private static Vec3 local(BlockState s, BlockPos p, Vec3 w) {
        Direction f = s.getValue(HorizontalDirectionalBlock.FACING);
        Vec3 d = w.subtract(Vec3.atBottomCenterOf(p));
        return new Vec3(d.dot(dir(f.getClockWise())), d.y, d.dot(dir(f.getOpposite())));
    }

    /** Curva suave que sai de a na direcao {@code oa} e chega em b vindo de {@code ob}. */
    private static List<Vec3> curve(Vec3 a, Vec3 oa, Vec3 b, Vec3 ob, int n) {
        Vec3 c0 = a.add(oa.scale(4 / 3.0)), c1 = b.add(ob.scale(4 / 3.0));
        List<Vec3> out = new ArrayList<>(n + 1);
        for (int i = 0; i <= n; i++) {
            double t = i / (double) n, u = 1 - t;
            out.add(a.scale(u * u * u).add(c0.scale(3 * u * u * t)).add(c1.scale(3 * u * t * t)).add(b.scale(t * t * t)));
        }
        return out;
    }

    /** Pelo chao ou pela mesa; se um esta mais alto, o cabo sobe (ou desce) pela borda do bloco de chegada. */
    private static List<Vec3> climb(Vec3 a, Direction oa, Vec3 b, Direction ob) {
        double flat = Math.hypot(a.x - b.x, a.z - b.z), k = Math.min(.4, flat * .3);
        if (Math.abs(a.y - b.y) < .3) return curve(a, dir(oa).scale(k), b, dir(ob).scale(k), 14);
        Vec3 edge = b.add(dir(ob).scale(.42)), foot = new Vec3(edge.x, a.y, edge.z);
        List<Vec3> out = new ArrayList<>(curve(a, dir(oa).scale(k), foot, dir(ob).scale(k * .6), 12));
        double s = Math.signum(b.y - a.y);
        out.add(foot.add(0, s * .06, 0));
        out.add(edge.add(0, -s * .06, 0));
        out.addAll(curve(edge, new Vec3(0, 0, 0), b, dir(ob).scale(.1), 4));
        return out;
    }
}
