package com.modtek.datacenter;

import java.util.*;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.modtek.ai.AiTerminalBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Varredura do cluster (BFS) pela Fibra Optica e pelos blocos de rede encostados (racks empilhados, mesas...).
 * Soma o hardware dos racks e lista terminais, roteadores, antenas e gabinetes ligados.
 */
public final class DataNetwork {
    public static final int MAX_NODES = 4096;

    private DataNetwork() {}

    public record Cluster(List<DatacenterRackBlockEntity> racks, List<AiTerminalBlockEntity> terminals,
                          List<NetworkRouterBlockEntity> routers, List<UplinkAntennaBlockEntity> antennas,
                          List<PcCaseBlockEntity> cases, List<BlockPos> cables, int completeRacks, int linkTier,
                          long ramGb, long vramGb, long storageGb, int cpuScore, int runningRacks, int overheated, int feDraw,
                          float maxTemp, List<com.modtek.robotics.DroneDockBlockEntity> docks,
                          List<DatacenterUpsBlockEntity> upsUnits,
                          List<SecurityCameraBlock.SecurityCameraBlockEntity> cameras) {

        public boolean hasBackupUps() {
            return upsUnits.stream().anyMatch(DatacenterUpsBlockEntity::hasBackupPower);
        }

        /** Maior percentual de carga (0..100) entre os UPS conectados na rede. */
        public int upsPct() {
            int best = 0;
            for (DatacenterUpsBlockEntity u : upsUnits) best = Math.max(best, u.pct());
            return best;
        }

        public boolean hasLocalRouter() {
            return routers.stream().anyMatch(NetworkRouterBlockEntity::isActive);
        }

        public boolean hasGlobalAntenna() {
            return antennas.stream().anyMatch(UplinkAntennaBlockEntity::isActive);
        }

        public boolean isOnline() {
            return terminals.stream().anyMatch(AiTerminalBlockEntity::isOnline);
        }

        /** Tem dado passando: rack rodando, PC ligado ou IA online. Acende os Cabos de Rede. */
        public boolean hasTraffic() {
            return runningRacks > 0 || isOnline() || cases.stream().anyMatch(PcCaseBlockEntity::isPowered);
        }

        public int usedGbps() { return DataNetwork.usedGbps(this); }
        public int capacityGbps() { return DataNetwork.linkGbps(linkTier); }
        public boolean isSaturated() { return DataNetwork.isSaturated(this); }
        public int effectiveLatency() { return DataNetwork.effectiveLatency(this); }
    }

    // ---- niveis dos cabos de dados (Cabo de Rede e Fibra): o cabo mais fraco do cluster manda; 0 = sem cabo
    private static final int[] CAT_GBPS = {0, 1, 10, 40, 100};
    private static final int[] FIBER_GBPS = {0, 10, 100, 400, 1600};
    private static final float[] TRAIN_BONUS = {1f, 1f, 1.25f, 1.5f, 2f};
    private static final int[] LATENCY = {1, 4, 3, 2, 1};
    private static long scanCount = 0L;
    private static long totalScanNs = 0L;

    public static long scanCount() { return scanCount; }
    public static double avgScanMicros() { return scanCount == 0 ? 0.0 : (totalScanNs / 1000.0) / scanCount; }

    /** Capacidade nominal (Gbps) do link pelo cabo mais fraco (0 = conexao direta sem cabo). */
    public static int linkGbps(int linkTier) {
        return linkTier <= 0 ? 10 : FIBER_GBPS[Math.max(1, Math.min(4, linkTier))];
    }

    /** Banda real consumida (Gbps) pelos dispositivos ativos do cluster. */
    public static int usedGbps(Cluster c) {
        if (c == null) return 0;
        return c.runningRacks() * 8
                + c.terminals().size() * 12
                + c.cameras().size() * 4
                + c.docks().size() * 10
                + c.cases().size() * 6
                + c.routers().size() * 4;
    }

    /** Verdadeiro se a demanda real excede a capacidade do cabo mais fraco da rede. */
    public static boolean isSaturated(Cluster c) {
        return c != null && usedGbps(c) > linkGbps(c.linkTier());
    }

    /** Latencia efetiva (ms), somando penalidade de congestionamento se a rede saturar. */
    public static int effectiveLatency(Cluster c) {
        if (c == null) return 999;
        int base = latency(c.linkTier());
        int cap = Math.max(1, linkGbps(c.linkTier()));
        int used = usedGbps(c);
        if (used <= cap) return base;
        int excess = Math.min(25, Math.round((used - cap) * 10f / cap));
        return base + Math.max(1, excess);
    }

    /** Velocidade de treino reduzida suavemente quando algum rack entra em thermal throttling (80 C+). */
    public static void recordScanTiming(long nanos) {
        scanCount++;
        totalScanNs += Math.max(0L, nanos);
    }

    /** Multiplicador da velocidade de treino da IA pelo nivel do link. */
    public static float trainBonus(int linkTier) {
        return TRAIN_BONUS[Math.max(0, Math.min(4, linkTier))];
    }

    /** Latencia (ms) do PC ligado por cabo ao Terminal. */
    public static int latency(int linkTier) {
        return LATENCY[Math.max(0, Math.min(4, linkTier))];
    }

    public static void tooltip(java.util.List<net.minecraft.network.chat.Component> tip, int tier, boolean fiber) {
        tip.add(net.minecraft.network.chat.Component.translatable("tooltip.modtek.cable.tier", tier).withStyle(net.minecraft.ChatFormatting.GOLD));
        tip.add(net.minecraft.network.chat.Component.translatable("tooltip.modtek.cable.data", (fiber ? FIBER_GBPS : CAT_GBPS)[tier],
                String.format("%.2f", trainBonus(tier)).replaceAll("0$", ""), latency(tier)).withStyle(net.minecraft.ChatFormatting.GRAY));
        tip.add(net.minecraft.network.chat.Component.translatable("tooltip.modtek.cable.weakest").withStyle(net.minecraft.ChatFormatting.DARK_GRAY));
        tip.add(net.minecraft.network.chat.Component.translatable("tooltip.modtek.cable.upgrade").withStyle(net.minecraft.ChatFormatting.DARK_GRAY));
    }

    public static boolean isNode(Level level, BlockPos pos) {
        return level.getBlockState(pos).getBlock() instanceof DataLinkBlock;
    }

    /** Acende ou apaga os Cabos de Rede do cluster conforme o trafego (so muda o que estiver diferente). */
    public static void updateCables(Level level, Cluster c) {
        boolean on = c.hasTraffic();
        for (BlockPos p : c.cables()) {
            BlockState s = level.getBlockState(p);
            if (s.getBlock() instanceof NetworkCableBlock && s.getValue(NetworkCableBlock.ACTIVE) != on) {
                level.setBlock(p, s.setValue(NetworkCableBlock.ACTIVE, on), Block.UPDATE_CLIENTS);
            }
        }
    }

    // =============================================================================================
    // Cache (Fase 3, item 1): a TOPOLOGIA (quais blocos formam a rede) fica guardada e so e refeita quando um bloco
    // de rede e colocado/quebrado (invalidate) ou a cada REFRESH ticks (explosao, pistao); os VALORES do cluster
    // (RAM dos racks ligados, temperatura...) sao recalculados no maximo 1x por tick por rede.
    // =============================================================================================
    private static final int REFRESH = 200;
    private static int version;
    private static final Map<Level, Map<BlockPos, Topo>> TOPO = new WeakHashMap<>();
    private static final Map<Level, Integer> TOPO_VERSION = new WeakHashMap<>();

    /** Topologia de uma rede + o cluster ja calculado neste tick. */
    public static final class Topo {
        final List<BlockPos> nodes;
        final long built;
        long tick = Long.MIN_VALUE;
        Cluster cluster;

        Topo(List<BlockPos> nodes, long built) {
            this.nodes = nodes;
            this.built = built;
        }
    }

    /** Posicoes dos nos da rede que contem {@code pos} (blocos de rede, cabos, maquinas ligadas). */
    public static List<BlockPos> nodes(Level level, BlockPos pos) {
        Topo t = topology(level, pos);
        return t == null ? List.of() : t.nodes;
    }

    /** Cluster de um bloco que NAO e no (projetor, braco...): o de um no encostado em qualquer face, ou null. */
    @javax.annotation.Nullable
    public static Cluster adjacent(Level level, BlockPos pos) {
        if (isNode(level, pos)) return scan(level, pos);
        for (Direction d : Direction.values()) {
            BlockPos n = pos.relative(d);
            if (level.isLoaded(n) && isNode(level, n)) return scan(level, n);
        }
        return null;
    }

    /** Cluster da rede publicada ao alcance de um jogador (Roteador 64 blocos / Antena global interdimensional), ou null. */
    @javax.annotation.Nullable
    public static Cluster reachable(net.minecraft.server.level.ServerLevel level, BlockPos at) {
        var e = com.modtek.ai.ModNetworkSavedData.get(level.getServer()).reachable(level, at);
        if (e == null || !e.online()) return null;
        net.minecraft.resources.ResourceLocation dimId = net.minecraft.resources.ResourceLocation.tryParse(e.dimension());
        net.minecraft.server.level.ServerLevel target = dimId == null ? level
                : level.getServer().getLevel(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION, dimId));
        if (target == null) return null;
        BlockPos term = BlockPos.of(e.pos());
        return target.isLoaded(term) ? scan(target, term) : null;
    }

    /**
     * Fase 3 item 3 / Fase 5: maior dimensao (blocos) de uma projecao de Luz Solida ou holograma pela VRAM ligada.
     * Sem rede 9; 16 GB 16; 64 GB 32; 256 GB+ 64.
     */
    public static int gpuLimit(@javax.annotation.Nullable Cluster c) {
        long v = c == null ? 0 : c.vramGb();
        return v >= 256 ? 64 : v >= 64 ? 32 : v >= 16 ? 16 : 9;
    }

    // ---- Fase 3, item 2: vagas por RAM (ex.: Ecos). Cada maquina "bate o ponto" a cada segundo; quem parou de
    // bater ha mais de 3 s perde a vaga. Vagas em ordem de posicao (estavel: sempre os mesmos ficam de fora).
    private static final Map<Topo, Map<String, Map<BlockPos, Long>>> CLAIMS = new WeakHashMap<>();

    /**
     * Pede uma vaga no pool {@code pool} da rede do no {@code node}. {@code slots} = vagas totais (ex.: RAM/16).
     * @return true se {@code who} esta dentro das vagas
     */
    public static boolean claim(Level level, BlockPos node, String pool, BlockPos who, int slots) {
        Topo t = topology(level, node);
        if (t == null || slots <= 0) return false;
        Map<BlockPos, Long> m = CLAIMS.computeIfAbsent(t, k -> new HashMap<>()).computeIfAbsent(pool, k -> new HashMap<>());
        long now = level.getGameTime();
        m.put(who.immutable(), now);
        m.values().removeIf(at -> now - at > 60);
        List<BlockPos> order = new ArrayList<>(m.keySet());
        order.sort(Comparator.comparingLong(BlockPos::asLong));
        return order.indexOf(who) < slots;
    }

    /** Quantos estao usando o pool agora. */
    public static int claimed(Level level, BlockPos node, String pool) {
        Topo t = topology(level, node);
        Map<BlockPos, Long> m = t == null ? null : CLAIMS.getOrDefault(t, Map.of()).get(pool);
        return m == null ? 0 : m.size();
    }

    /** Chamar quando um bloco de rede entra ou sai do mundo (DataNetworkEvents). */
    public static void invalidate() {
        version++;
    }

    /** Identidade da rede que contem {@code pos} (mesmo objeto para todos os nos da mesma rede), ou null. */
    @javax.annotation.Nullable
    public static Topo topology(Level level, BlockPos pos) {
        scan(level, pos);
        Map<BlockPos, Topo> m = TOPO.get(level);
        return m == null ? null : m.get(pos);
    }

    public static Cluster scan(Level level, BlockPos start) {
        Map<BlockPos, Topo> map = TOPO.computeIfAbsent(level, k -> new HashMap<>());
        if (!Objects.equals(TOPO_VERSION.get(level), version)) {
            map.clear();
            TOPO_VERSION.put(level, version);
        }
        long now = level.getGameTime();
        Topo t = map.get(start);
        if (t == null || now - t.built > REFRESH) {
            t = new Topo(bfs(level, start), now);
            for (BlockPos p : t.nodes) map.put(p, t);
            map.put(start.immutable(), t);
        }
        if (t.tick != now || t.cluster == null) {
            t.cluster = build(level, t.nodes);
            t.tick = now;
        }
        return t.cluster;
    }

    private static List<BlockPos> bfs(Level level, BlockPos start) {
        List<BlockPos> out = new ArrayList<>();
        Set<BlockPos> seen = new HashSet<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        queue.add(start.immutable());
        seen.add(start.immutable());
        while (!queue.isEmpty() && seen.size() < MAX_NODES) {
            BlockPos p = queue.poll();
            out.add(p);
            for (Direction d : Direction.values()) {
                BlockPos n = p.relative(d);
                if (!seen.contains(n) && level.isLoaded(n) && isNode(level, n)) {
                    seen.add(n.immutable());
                    queue.add(n.immutable());
                }
            }
        }
        return out;
    }

    private static Cluster build(Level level, List<BlockPos> nodes) {
        List<DatacenterRackBlockEntity> racks = new ArrayList<>();
        List<AiTerminalBlockEntity> terminals = new ArrayList<>();
        List<NetworkRouterBlockEntity> routers = new ArrayList<>();
        List<UplinkAntennaBlockEntity> antennas = new ArrayList<>();
        List<PcCaseBlockEntity> cases = new ArrayList<>();
        List<BlockPos> cables = new ArrayList<>();
        List<com.modtek.robotics.DroneDockBlockEntity> docks = new ArrayList<>();
        List<DatacenterUpsBlockEntity> upsUnits = new ArrayList<>();
        List<SecurityCameraBlock.SecurityCameraBlockEntity> cameras = new ArrayList<>();
        int linkTier = Integer.MAX_VALUE;
        for (BlockPos p : nodes) {
            if (!level.isLoaded(p)) continue;
            BlockEntity be = level.getBlockEntity(p);
            if (be instanceof DatacenterRackBlockEntity r) racks.add(r);
            else if (be instanceof AiTerminalBlockEntity t) terminals.add(t);
            else if (be instanceof NetworkRouterBlockEntity r) routers.add(r);
            else if (be instanceof UplinkAntennaBlockEntity a) antennas.add(a);
            else if (be instanceof PcCaseBlockEntity c) cases.add(c);
            else if (be instanceof com.modtek.robotics.DroneDockBlockEntity dk) docks.add(dk);
            else if (be instanceof DatacenterUpsBlockEntity u) upsUnits.add(u);
            else if (be instanceof SecurityCameraBlock.SecurityCameraBlockEntity cam) cameras.add(cam);
            else if (be == null) {
                net.minecraft.world.level.block.Block b = level.getBlockState(p).getBlock();
                if (b instanceof NetworkCableBlock) cables.add(p);
                if (b instanceof com.modtek.core.TieredCable tc) linkTier = Math.min(linkTier, tc.tier());
            }
        }
        long ram = 0, vram = 0, storage = 0;
        int cpu = 0, running = 0, hot = 0, draw = 0, complete = 0;
        float maxT = 0;
        for (DatacenterRackBlockEntity r : racks) {
            maxT = Math.max(maxT, r.temperature());
            if (r.isOverheated()) hot++;
            if (r.hasMinimum()) complete++;
            if (!r.isRunning()) continue;
            running++;
            ram += r.total(HardwarePart.Type.RAM);
            vram += r.total(HardwarePart.Type.GPU);
            storage += r.total(HardwarePart.Type.DRIVE);
            cpu += r.total(HardwarePart.Type.CPU);
            draw += r.draw();
        }
        return new Cluster(racks, terminals, routers, antennas, cases, cables, complete, linkTier == Integer.MAX_VALUE ? 0 : linkTier, ram, vram, storage, cpu, running, hot, draw, maxT, docks, upsUnits, cameras);
    }
}
