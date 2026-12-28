package com.modtek.core.energy;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.energy.IEnergyStorage;

/**
 * Rede de Cabos de Energia: todos os cabos encostados uns nos outros dividem um objeto desta classe. Nao guarda
 * energia: o FE que entra (gerador empurrando num cabo) ou que a rede puxa (uma vez por tick, de quem deixa extrair)
 * vai direto para as maquinas nas pontas, dividido por igual. Limite por fonte = o do cabo mais fraco ({@link EnergyCableBlock#TRANSFER}).
 * Um cabo colocado ou quebrado, ou um bloco trocado ao lado, invalida a rede; o proximo tick de um cabo a remonta.
 */
public final class EnergyCableNetwork {
    private static final int MAX_CABLES = 8192;

    /** Maquina na ponta: posicao dela e a face dela que encosta no cabo. */
    private record Endpoint(BlockPos pos, Direction side) {}

    private final List<Endpoint> endpoints = new ArrayList<>();
    private boolean valid = true;
    /** FE/t por fonte = o do cabo mais fraco da rede. */
    private int transfer = Integer.MAX_VALUE;
    private int minTier = 4, maxTier = 0;
    @Nullable
    private BlockPos bottleneckPos;
    private long lastTick = Long.MIN_VALUE;
    private long movedLastTick, movedThisTick;

    /** Cabos da rede e a ordem de distancia ate a primeira fonte (para o pulso de luz). */
    private final List<BlockPos> cables = new ArrayList<>();
    private static final int SHOWN = 512;

    private EnergyCableNetwork() {}

    public boolean isValid() {
        return valid;
    }

    public void invalidate() {
        valid = false;
    }

    /** FE movidos no ultimo tick completo (para a dica do cabo). */
    public long movedLastTick() {
        return movedLastTick;
    }

    /** Varre os cabos ligados a {@code start} e da a rede nova a todos eles. */
    public static EnergyCableNetwork build(Level level, BlockPos start) {
        EnergyCableNetwork net = new EnergyCableNetwork();
        Set<BlockPos> seen = new HashSet<>();
        Set<BlockPos> ends = new HashSet<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        queue.add(start.immutable());
        seen.add(start.immutable());
        while (!queue.isEmpty() && seen.size() < MAX_CABLES) {
            BlockPos p = queue.poll();
            if (level.getBlockEntity(p) instanceof EnergyCableBlockEntity cable) cable.setNetwork(net);
            if (net.cables.size() < SHOWN) net.cables.add(p);
            if (level.getBlockState(p).getBlock() instanceof EnergyCableBlock b) {
                if (b.transfer() < net.transfer) {
                    net.transfer = b.transfer();
                    net.minTier = b.tier();
                    net.bottleneckPos = p.immutable();
                }
                if (b.tier() > net.maxTier) net.maxTier = b.tier();
            }
            for (Direction d : Direction.values()) {
                BlockPos n = p.relative(d);
                if (!level.isLoaded(n)) continue;
                if (level.getBlockState(n).getBlock() instanceof EnergyCableBlock) {
                    if (seen.add(n.immutable())) queue.add(n.immutable());
                } else if (hasEnergy(level, n, d.getOpposite())) {
                    BlockPos host = hostPos(level, n);
                    if (host != null && ends.add(host)) net.endpoints.add(new Endpoint(host, d.getOpposite()));
                }
            }
        }
        if (net.transfer == Integer.MAX_VALUE) {
            net.transfer = EnergyCableBlock.TRANSFER[1];
            net.minTier = 1;
            net.maxTier = 1;
        }
        return net;
    }

    public int transfer() {
        return transfer;
    }

    /** Verdadeiro se existe algum cabo de tier menor limitando cabos mais fortes na mesma rede. */
    public boolean hasBottleneck() {
        return maxTier > minTier && bottleneckPos != null;
    }

    public int minTier() { return minTier; }
    public int maxTier() { return maxTier; }
    @Nullable public BlockPos bottleneckPos() { return bottleneckPos; }

    /** Onde fica a energia do bloco em {@code pos}: ele mesmo, ou o mestre se for {@link EnergyProxyBlock}. */
    @Nullable
    public static BlockPos hostPos(net.minecraft.world.level.BlockGetter level, BlockPos pos) {
        net.minecraft.world.level.block.state.BlockState st = level.getBlockState(pos);
        if (st.getBlock() instanceof EnergyProxyBlock p) {
            BlockPos h = p.energyHost(st, pos);
            return h == null ? null : h.immutable();
        }
        return pos.immutable();
    }

    /** BlockEntity com a energia do bloco em {@code pos} (resolve partes de maquinas altas). */
    @Nullable
    public static BlockEntity energyEntity(net.minecraft.world.level.BlockGetter level, BlockPos pos) {
        BlockPos h = hostPos(level, pos);
        return h == null ? null : level.getBlockEntity(h);
    }

    /** Quem recebe FE encostado na face {@code dir} de {@code pos}, ou null. Para geradores que empurram. */
    @Nullable
    public static IEnergyStorage findSink(Level level, BlockPos pos, Direction dir) {
        BlockEntity be = energyEntity(level, pos.relative(dir));
        if (be == null || be.getBlockPos().equals(pos)) return null;
        IEnergyStorage s = be.getCapability(ForgeCapabilities.ENERGY, dir.getOpposite()).orElse(null);
        return s != null && s.canReceive() ? s : null;
    }

    static boolean hasEnergy(Level level, BlockPos pos, Direction side) {
        BlockEntity be = energyEntity(level, pos);
        return be != null && !(be instanceof EnergyCableBlockEntity) && be.getCapability(ForgeCapabilities.ENERGY, side).isPresent();
    }

    @Nullable
    private static IEnergyStorage storage(Level level, Endpoint e) {
        if (!level.isLoaded(e.pos())) return null;
        BlockEntity be = level.getBlockEntity(e.pos());
        return be == null ? null : be.getCapability(ForgeCapabilities.ENERGY, e.side()).resolve().orElse(null);
    }

    /** Uma vez por tick (o primeiro cabo da rede que tickar): puxa das fontes que deixam extrair. */
    public void tick(Level level) {
        long now = level.getGameTime();
        if (now == lastTick) return;
        movedLastTick = lastTick == now - 1 ? movedThisTick : 0;
        movedThisTick = 0;
        lastTick = now;
        if (now % 20 == 0 && movedLastTick > 0) pulse(level);
        for (Endpoint src : endpoints) {
            IEnergyStorage s = storage(level, src);
            if (s == null || !s.canExtract()) continue;
            int avail = s.extractEnergy(transfer, true);
            if (avail <= 0) continue;
            int can = distribute(level, avail, true, src.pos());
            if (can <= 0) continue;
            int real = s.extractEnergy(can, false);
            distribute(level, real, false, src.pos());
        }
    }

    /** De onde veio o ultimo FE: o pulso corre para longe dela. */
    @Nullable
    private BlockPos lastSource;

    private void pulse(Level level) {
        if (cables.isEmpty()) return;
        BlockPos near = cables.get(0);
        if (lastSource != null) for (BlockPos c : cables) if (c.distSqr(lastSource) < near.distSqr(lastSource)) near = c;
        Set<BlockPos> left = new HashSet<>(cables);
        ArrayDeque<BlockPos> q = new ArrayDeque<>();
        Map<BlockPos, Integer> dist = new java.util.LinkedHashMap<>();
        q.add(near);
        dist.put(near, 0);
        while (!q.isEmpty()) {
            BlockPos p = q.poll();
            for (Direction d : Direction.values()) {
                BlockPos n = p.relative(d);
                if (left.contains(n) && !dist.containsKey(n)) {
                    dist.put(n, dist.get(p) + 1);
                    q.add(n);
                }
            }
        }
        long[] pos = new long[dist.size()];
        byte[] far = new byte[dist.size()];
        int i = 0;
        for (var e : dist.entrySet()) {
            pos[i] = e.getKey().asLong();
            far[i++] = (byte) (e.getValue() % 120);
        }
        float power = (float) Math.min(1.0, Math.sqrt(movedLastTick / (double) Math.max(1, transfer)));
        com.modtek.core.ModNetwork.near(level, near, 48, new com.modtek.core.ModNetwork.CableFlowPacket(pos, far, power));
    }

    /**
     * Entrega ate {@code amount} FE nas maquinas da rede (menos a de {@code except}, de onde o FE veio), dividindo
     * por igual entre as que aceitam. Devolve quanto foi aceito.
     */
    public int distribute(Level level, int amount, boolean simulate, @Nullable BlockPos except) {
        if (amount <= 0) return 0;
        List<IEnergyStorage> sinks = new ArrayList<>();
        for (Endpoint e : endpoints) {
            if (e.pos().equals(except)) continue;
            IEnergyStorage s = storage(level, e);
            if (s != null && s.canReceive()) sinks.add(s);
        }
        int left = amount;
        // ate 3 passadas: quem encheu sai da divisao e a sobra vai para os outros
        for (int pass = 0; pass < 3 && left > 0 && !sinks.isEmpty(); pass++) {
            int share = Math.max(1, left / sinks.size());
            List<IEnergyStorage> still = new ArrayList<>();
            for (IEnergyStorage s : sinks) {
                if (left <= 0) break;
                int want = Math.min(share, left);
                int got = s.receiveEnergy(want, simulate);
                left -= got;
                if (got >= want) still.add(s);
            }
            sinks = still;
        }
        int moved = amount - left;
        if (!simulate && moved > 0) {
            movedThisTick += moved;
            if (except != null) lastSource = except;
        }
        return moved;
    }
}
