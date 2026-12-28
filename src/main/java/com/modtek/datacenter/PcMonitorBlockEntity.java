package com.modtek.datacenter;

import java.util.ArrayList;
import java.util.List;

import javax.annotation.Nullable;

import com.modtek.ai.AiAssistant;
import com.modtek.ai.AiSiteDesign;
import com.modtek.ai.AiTerminalBlockEntity;
import com.modtek.ai.AiVersion;
import com.modtek.ai.ModNetworkSavedData;
import com.modtek.ai.PlantScanner;
import com.modtek.core.ModBlockEntities;
import com.modtek.datacenter.os.OsState;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Monitor do PC. Acha um Gabinete a ate 2 blocos ou, se nao houver, o mais perto ligado por Cabo de Rede/Fibra
 * (ACTIVE = tela acesa) e decide o acesso a IA (CONNECTED):
 * por Fibra Optica direta ate um Terminal online, ou pela "Internet" publicada (Wi-Fi de um Roteador a ate 64
 * blocos, ou Antena = global na dimensao). Monta o estado do Sistema Operacional e executa as acoes do usuario
 * (Assistente, controle remoto das usinas, otimizacao automatica).
 */
public class PcMonitorBlockEntity extends BlockEntity implements MenuProvider {
    private static final int CHAT_MAX = 14;
    private final List<Component> chat = new ArrayList<>();
    private int timer;

    public PcMonitorBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.PC_MONITOR.get(), pos, state);
    }

    @Nullable
    public static PcCaseBlockEntity nearCase(Level level, BlockPos at) {
        PcCaseBlockEntity best = null;
        for (BlockPos p : BlockPos.betweenClosed(at.offset(-2, -2, -2), at.offset(2, 2, 2))) {
            if (level.getBlockEntity(p) instanceof PcCaseBlockEntity c && (best == null || on(c) && !on(best))) best = c;
        }
        return best;
    }

    /** Pelo bloco, que o cliente tambem conhece. */
    private static boolean on(PcCaseBlockEntity c) { return c.getBlockState().getValue(PcCaseBlock.POWERED); }

    @Nullable
    public PcCaseBlockEntity findCase(Level level) {
        PcCaseBlockEntity best = nearCase(level, worldPosition);
        if (best != null) return best;
        // sem gabinete perto: o mais proximo ligado ao monitor pela rede (Cabo de Rede / Fibra), preferindo um ligado
        double bestD = Double.MAX_VALUE;
        for (PcCaseBlockEntity c : DataNetwork.scan(level, worldPosition).cases()) {
            double d = c.getBlockPos().distSqr(worldPosition) - (c.isPowered() ? 1e9 : 0);
            if (d < bestD) {
                bestD = d;
                best = c;
            }
        }
        return best;
    }

    public boolean hasKeyboard(Level level) {
        for (BlockPos p : BlockPos.betweenClosed(worldPosition.offset(-2, -1, -2), worldPosition.offset(2, 1, 2))) {
            if (level.getBlockState(p).getBlock() instanceof KeyboardAndMouseBlock) return true;
        }
        return false;
    }

    /** Ligacao com a IA: terminal + tipo de enlace + distancia. */
    private record Link(@Nullable AiTerminalBlockEntity terminal, @Nullable ModNetworkSavedData.Entry entry, int type, double dist, int tier) {}

    private Link link(ServerLevel level, PcCaseBlockEntity pc) {
        AiTerminalBlockEntity wired = null;
        DataNetwork.Cluster wiredCluster = DataNetwork.scan(level, pc.getBlockPos());
        for (AiTerminalBlockEntity t : wiredCluster.terminals()) {
            if (t.isOnline() && (wired == null || t.effectiveVersion().ordinal() > wired.effectiveVersion().ordinal())) wired = t;
        }
        if (wired != null) return new Link(wired, null, OsState.LINK_FIBER, 0, wiredCluster.linkTier());
        ModNetworkSavedData.Entry e = ModNetworkSavedData.get(level.getServer()).reachable(level, worldPosition);
        if (e == null) return new Link(null, null, OsState.LINK_NONE, 0, 0);
        BlockPos tp = e.blockPos();
        AiTerminalBlockEntity t = e.dimension().equals(level.dimension().location().toString()) && level.isLoaded(tp) && level.getBlockEntity(tp) instanceof AiTerminalBlockEntity at ? at : null;
        double dist = Math.sqrt(tp.distSqr(worldPosition));
        boolean lan = false;
        for (long r : e.routers()) lan |= BlockPos.of(r).distSqr(worldPosition) <= (double) NetworkRouterBlockEntity.RANGE * NetworkRouterBlockEntity.RANGE;
        return new Link(t, e, lan ? OsState.LINK_LAN : OsState.LINK_WAN, dist, 0);
    }

    public void serverTick(Level level) {
        if (++timer < 20 || !(level instanceof ServerLevel sl)) return;
        timer = 0;
        PcCaseBlockEntity pc = findCase(level);
        DataNetwork.updateCables(level, DataNetwork.scan(level, worldPosition));
        boolean active = pc != null && pc.isPowered();
        boolean connected = active && link(sl, pc).type() != OsState.LINK_NONE;
        BlockState s = getBlockState();
        if (s.getValue(PcMonitorBlock.ACTIVE) != active || s.getValue(PcMonitorBlock.CONNECTED) != connected) {
            level.setBlock(worldPosition, s.setValue(PcMonitorBlock.ACTIVE, active).setValue(PcMonitorBlock.CONNECTED, connected), Block.UPDATE_ALL);
        }
    }

    // =============================================================================================
    // Sistema Operacional
    // =============================================================================================
    public OsState buildState(ServerLevel level) {
        PcCaseBlockEntity pc = findCase(level);
        int[] parts = new int[PcCaseBlockEntity.SLOTS];
        java.util.Arrays.fill(parts, -1);
        boolean pcOn = false;
        int pcDraw = 0;
        if (pc != null) {
            for (int i = 0; i < parts.length; i++) {
                HardwarePart p = pc.part(i);
                parts[i] = p == null ? -1 : p.ordinal();
            }
            pcOn = pc.isPowered();
            pcDraw = pc.draw();
        }
        boolean keyboard = hasKeyboard(level);
        boolean pcHasGpu = pc != null && pc.hasGpu();
        String pcNote = pc != null ? pc.note() : "";
        int pcNoteMax = pc != null ? pc.noteMaxLen() : 80;
        if (pc == null || !pcOn) {
            return new OsState(1, "", 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, keyboard, false, 0, List.of(), List.copyOf(chat), parts, pcOn, pcDraw,
                    AiSiteDesign.defaultFor("OVERMIND IA"), List.of(), new int[24], List.of(), pcNote, pcHasGpu, pcNoteMax, 0, 0, 0, 0, List.of(), List.of());
        }
        Link link = link(level, pc);
        if (link.type() == OsState.LINK_NONE) {
            boolean anyOffline = ModNetworkSavedData.get(level.getServer()).all().stream()
                    .anyMatch(e -> !e.online() && e.dimension().equals(level.dimension().location().toString()));
            return new OsState(anyOffline ? 3 : 2, "", 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, keyboard, false, 0, List.of(), List.copyOf(chat), parts, true, pcDraw,
                    AiSiteDesign.defaultFor("OVERMIND IA"), List.of(), new int[24], List.of(), pcNote, pcHasGpu, pcNoteMax, 0, 0, 0, 0, List.of(), List.of());
        }
        ModNetworkSavedData netData = ModNetworkSavedData.get(level.getServer());
        String localDim = level.dimension().location().toString();
        AiTerminalBlockEntity t = link.terminal();
        String activeDim = t != null ? localDim : (link.entry() != null ? link.entry().dimension() : "");
        long activePos = t != null ? t.getBlockPos().asLong() : (link.entry() != null ? link.entry().pos() : 0L);
        int version = t != null ? t.effectiveVersion().ordinal() : link.entry() != null ? link.entry().version() : 0;
        String name = t != null ? t.networkName() : link.entry() != null ? link.entry().name() : "?";
        AiSiteDesign activeSite = t != null ? t.site()
                : (link.entry() != null && link.entry().site() != null ? link.entry().site() : AiSiteDesign.defaultFor(name));
        List<OsState.SiteSummary> sites = new ArrayList<>();
        java.util.Set<String> seenDomains = new java.util.HashSet<>();
        if (seenDomains.add(activeSite.domain())) {
            boolean prot = !activeDim.isEmpty() && netData.isProtected(activeDim, activePos);
            sites.add(new OsState.SiteSummary(activeSite, version, link.type(), prot));
        }
        for (AiTerminalBlockEntity wt : DataNetwork.scan(level, pc.getBlockPos()).terminals()) {
            if (!wt.isOnline()) continue;
            AiSiteDesign ws = wt.site();
            if (seenDomains.add(ws.domain())) {
                sites.add(new OsState.SiteSummary(ws, wt.effectiveVersion().ordinal(), OsState.LINK_FIBER,
                        netData.isProtected(localDim, wt.getBlockPos().asLong())));
            }
        }
        for (ModNetworkSavedData.Entry e : netData.reachableAll(level, worldPosition)) {
            AiSiteDesign es = e.site() != null ? e.site() : AiSiteDesign.defaultFor(e.name());
            if (seenDomains.add(es.domain())) {
                boolean lan = false;
                for (long r : e.routers()) lan |= BlockPos.of(r).distSqr(worldPosition) <= (double) NetworkRouterBlockEntity.RANGE * NetworkRouterBlockEntity.RANGE;
                sites.add(new OsState.SiteSummary(es, e.version(), lan ? OsState.LINK_LAN : OsState.LINK_WAN,
                        netData.isProtected(e.dimension(), e.pos())));
            }
        }
        List<String> guestbook = !activeDim.isEmpty() ? netData.messages(activeDim, activePos, 12) : List.of();
        int latency = switch (link.type()) {
            case OsState.LINK_FIBER -> 1 + DataNetwork.latency(link.tier());
            case OsState.LINK_LAN -> 4 + (int) (link.dist() / 10);
            default -> 30 + (int) (link.dist() / 40);
        } + (5 - Math.max(1, version)) * 4;
        // PC CPU reduces client latency!
        latency = Math.max(1, latency - Math.min(12, pc.cpuScore() / 20));

        DataNetwork.Cluster c = t != null ? DataNetwork.scan(level, t.getBlockPos()) : null;
        List<OsState.Plant> plants = new ArrayList<>();
        int total = 0;
        if (t != null) {
            AiVersion v = AiVersion.byId(version);
            for (PlantScanner.Found f : PlantScanner.scan(level, t.getBlockPos(), PlantScanner.radius(v))) {
                int out = Math.round(f.plant().plantOutput());
                total += out;
                if (plants.size() < 24) {
                    plants.add(new OsState.Plant(f.name(), f.pos().asLong(), out, f.plant().plantRunning(), t.controls(f)));
                }
            }
        }
        boolean auto = t != null && t.autoOptimize();
        int[] history = t != null ? t.powerHistory() : new int[24];
        List<String> logs = t != null ? t.eventLogs() : List.of();
        int visits = t != null ? t.visits() : 0;
        List<OsState.CameraFeed> cameras = new ArrayList<>();
        DataNetwork.Cluster camCluster = c != null ? c : DataNetwork.scan(level, pc.getBlockPos());
        for (SecurityCameraBlock.SecurityCameraBlockEntity cam : camCluster.cameras()) {
            if (cameras.size() >= 6) break;
            List<OsState.CamBlip> blips = new ArrayList<>();
            for (SecurityCameraBlock.SecurityCameraBlockEntity.EntityBlip bl : cam.lastBlips()) {
                blips.add(new OsState.CamBlip(bl.dx(), bl.dz(), bl.kind(), bl.label()));
            }
            cameras.add(new OsState.CameraFeed(cam.getBlockPos().asLong(), cam.hostilesDetected(), cam.intrudersDetected(),
                    cam.isDegraded(), cam.lastSnapshot(), blips));
        }
        return new OsState(0, name, version, latency, link.type(),
                c == null ? 0 : c.ramGb(), c == null ? 0 : c.vramGb(), c == null ? 0 : c.storageGb(), c == null ? 0 : c.cpuScore(),
                c == null ? 0 : c.racks().size(), c == null ? 0 : c.runningRacks(), c == null ? 0 : c.maxTemp(),
                c == null ? 0 : c.feDraw(), c == null ? 0 : c.overheated(),
                keyboard, auto, total, plants, List.copyOf(chat), parts, true, pcDraw, activeSite, sites,
                history, logs, pcNote, pcHasGpu, pcNoteMax, visits,
                t != null ? t.trainingTarget() : 0,
                t != null ? t.trainingPct() : 0,
                t != null ? t.trainingEtaSeconds() : 0,
                guestbook, cameras);
    }

    /** 0=Assistente, 1=liga/desliga usina, 2=auto-pilot, 3=salvar nota SSD, 4=toggle implante, 5=contar visita no site, 6=postar no mural visual. */
    public void handleAction(ServerPlayer player, int action, long arg, String text) {
        if (!(level instanceof ServerLevel sl)) return;
        if (action >= 8 && action <= 10) {                                                       // 8 anunciar, 9 comprar ou retirar, 10 escrever
            PcCaseBlockEntity pc = findCase(sl);
            if (pc == null || !pc.isPowered() || link(sl, pc).type() == OsState.LINK_NONE) return;
            com.modtek.ai.MarketData m = com.modtek.ai.MarketData.get(sl.getServer());
            String r = action == 8 ? m.sell(player) : action == 9 ? m.buy(player, (int) arg) : m.write(player, text);
            player.sendSystemMessage(Component.translatable("market.modtek.msg." + r).withStyle(ChatFormatting.GRAY));
            for (int i = 0; i < player.getInventory().getContainerSize(); i++)                     // o menu do PC nao tem slots: sem isto a tela mostraria o inventario antigo
                player.connection.send(new net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket(-2, 0, i, player.getInventory().getItem(i)));
            return;
        }
        if (action == 6) {
            PcCaseBlockEntity pc = findCase(sl);
            if (pc == null || !pc.isPowered() || text == null || text.isBlank()) return;
            Link lk = link(sl, pc);
            if (lk.type() == OsState.LINK_NONE) return;
            String dim = lk.terminal() != null ? sl.dimension().location().toString() : (lk.entry() != null ? lk.entry().dimension() : "");
            long pos = lk.terminal() != null ? lk.terminal().getBlockPos().asLong() : (lk.entry() != null ? lk.entry().pos() : 0L);
            if (!dim.isEmpty()) {
                ModNetworkSavedData.get(sl.getServer()).postMessage(dim, pos, player.getName().getString(), text);
            }
            return;
        }
        if (action == 3) {
            PcCaseBlockEntity pc = findCase(sl);
            if (pc != null) pc.setNote(text);
            return;
        }
        if (action == 4) {
            int ord = (int) arg;
            if (ord >= 0 && ord < com.modtek.surgery.ImplantType.values().length) {
                com.modtek.surgery.ImplantType t = com.modtek.surgery.ImplantType.values()[ord];
                if (com.modtek.surgery.PlayerImplants.has(player, t)) {
                    boolean next = !com.modtek.surgery.PlayerImplants.isEnabled(player, t);
                    com.modtek.surgery.PlayerImplants.setEnabled(player, t, next);
                    com.modtek.core.ModNetwork.sendTo(player, com.modtek.core.ModNetwork.SyncImplantsPacket.of(player));
                }
            }
            return;
        }
        if (action == 5) {
            AiTerminalBlockEntity t = terminal(sl);
            if (t != null) t.addVisit();
            return;
        }
        OsState s = buildState(sl);
        if (s.status() != 0) return;
        AiTerminalBlockEntity t = terminal(sl);
        if (action == 1) {
            if (s.version() < 3) return;
            if (t != null && !t.allows(player)) {
                player.displayClientMessage(com.modtek.ai.AiCommands.denied(), true);
                return;
            }
            for (OsState.Plant p : s.plants()) {
                if (p.pos() == arg && p.controllable() && sl.getBlockEntity(BlockPos.of(arg)) instanceof com.modtek.machines.MonitoredPlant mp) {
                    mp.plantSetRunning(!mp.plantRunning());
                }
            }
            return;
        }
        if (action == 2) {
            if (s.version() >= 4 && t != null) {
                if (!t.allows(player)) {
                    player.displayClientMessage(com.modtek.ai.AiCommands.denied(), true);
                    return;
                }
                t.toggleAutoOptimize();
            }
            return;
        }
        switch (action) {
            case 0 -> {
                if (!s.keyboard() || text.isBlank()) return;
                say(Component.literal("> " + com.modtek.ai.AiWords.hidePassword(text)).withStyle(ChatFormatting.GRAY));
                com.modtek.ai.AiCommands.handle(sl, worldPosition, s, t, player, text, this::say, false);
            }
            default -> {
            }
        }
        setChanged();
    }

    public static void handleBuildEffect(ServerLevel level, @Nullable AiTerminalBlockEntity t, AiAssistant.Reply r, ServerPlayer player, boolean nearPlayer) {
        if (t == null) {
            player.sendSystemMessage(Component.translatable("text.modtek.ai.terminal_unloaded").withStyle(ChatFormatting.RED));
            return;
        }
        DataNetwork.Cluster c = DataNetwork.scan(level, t.getBlockPos());
        if (r.effect() == AiAssistant.Effect.OVERCLOCK) {
            t.pressButton(3, player);
            return;
        }
        if (r.effect() == AiAssistant.Effect.CAMERA_STATUS) {
            int total = c.cameras().size();
            int threats = c.cameras().stream().mapToInt(com.modtek.datacenter.SecurityCameraBlock.SecurityCameraBlockEntity::hostilesDetected).sum();
            player.sendSystemMessage(Component.translatable("text.modtek.ai.cameras", total, threats)
                    .withStyle(threats > 0 ? ChatFormatting.RED : ChatFormatting.GREEN));
            return;
        }
        if (projectorEffect(level, t.getBlockPos(), c, r, player)) return;
        if (c.docks().isEmpty()) {
            player.sendSystemMessage(Component.translatable("text.modtek.ai.no_dock").withStyle(ChatFormatting.GOLD));
            return;
        }
        com.modtek.robotics.DroneDockBlockEntity dock = c.docks().get(0);
        switch (r.effect()) {
            case BUILD_STRUCTURE -> {
                net.minecraft.core.Direction face = player.getDirection();
                BlockPos origin = nearPlayer
                        ? player.blockPosition().relative(face, 4)
                        : dock.getBlockPos().relative(face, 4);
                boolean free = player.getAbilities().instabuild;
                if (dock.startJob(r.blueprintId(), origin, face, free)) {
                    player.sendSystemMessage(Component.translatable(free ? "text.modtek.drone.started_free" : "text.modtek.drone.started",
                            origin.getX(), origin.getY(), origin.getZ())
                            .withStyle(ChatFormatting.AQUA));
                }
            }
            case PAUSE_BUILD -> dock.setPaused(true);
            case RESUME_BUILD -> dock.setPaused(false);
            case CANCEL_BUILD -> dock.cancelJob();
            case BUILD_STATUS -> {
                if (!dock.hasJob()) {
                    player.sendSystemMessage(Component.translatable("text.modtek.ai.no_build").withStyle(ChatFormatting.GRAY));
                } else {
                    int tot = Math.max(1, dock.jobTotal());
                    int pct = Math.min(100, Math.round(dock.jobIndex() * 100f / tot));
                    var line = Component.translatable("text.modtek.drone.progress", dock.jobBlueprintId(), pct, dock.jobIndex(), tot);
                    if (dock.isPaused()) line.append(" • ").append(Component.translatable("text.modtek.drone.paused"));
                    if (!dock.missingHint().getString().isEmpty()) line.append(" • ").append(dock.missingHint());
                    player.sendSystemMessage(line.withStyle(ChatFormatting.AQUA));
                }
            }
            default -> {}
        }
    }

    /** Ordens de obra que sao do Projetor Holografico (Fase 6). Devolve false se a ordem e para a obra propria do drone. */
    private static boolean projectorEffect(ServerLevel level, BlockPos node, DataNetwork.Cluster c, AiAssistant.Reply r, ServerPlayer player) {
        com.modtek.simulation.HoloProjectorBlockEntity busy = null, idle = null;
        for (BlockPos n : DataNetwork.nodes(level, node)) {
            for (net.minecraft.core.Direction d : net.minecraft.core.Direction.values()) {
                BlockPos q = n.relative(d);
                if (!level.isLoaded(q) || !(level.getBlockEntity(q) instanceof com.modtek.simulation.HoloProjectorBlockEntity p)) continue;
                if (p.builder().active()) busy = p;
                else if (idle == null || q.distSqr(player.blockPosition()) < idle.getBlockPos().distSqr(player.blockPosition())) idle = p;
            }
        }
        if (r.effect() == AiAssistant.Effect.BUILD_SIM) {
            var sim = com.modtek.simulation.SimulationManager.byId(r.blueprintId()).orElse(null);
            if (sim == null) return true;
            if (idle == null) {
                player.sendSystemMessage(Component.translatable(busy == null ? "message.modtek.build.no_projector" : "message.modtek.build.busy").withStyle(ChatFormatting.GOLD));
                return true;
            }
            int limit = DataNetwork.gpuLimit(c);
            if (Math.max(sim.size().getX(), Math.max(sim.size().getY(), sim.size().getZ())) > limit) {
                player.sendSystemMessage(Component.translatable("message.modtek.sim.too_big", limit).withStyle(ChatFormatting.RED));
                return true;
            }
            idle.select(sim.id(), idle.rotation());
            idle.toggleBuild(player);
            BlockPos p = idle.getBlockPos();
            player.sendSystemMessage(Component.translatable("message.modtek.build.started", sim.name(), p.getX(), p.getY(), p.getZ()).withStyle(ChatFormatting.AQUA));
            return true;
        }
        if (busy == null) return false;
        var b = busy.builder();
        switch (r.effect()) {
            case PAUSE_BUILD -> b.pause();
            case RESUME_BUILD -> b.resume();
            case CANCEL_BUILD -> b.cancel();
            case BUILD_STATUS -> {
                Component hint = b.status() == com.modtek.simulation.AutoBuilder.Status.MISSING ? Component.translatable(b.hint()) : Component.literal(b.hint());
                player.sendSystemMessage(Component.translatable("message.modtek.build.status", b.placed(), b.total(),
                        Component.translatable("gui.modtek.build." + b.status().name().toLowerCase(java.util.Locale.ROOT), hint)).withStyle(ChatFormatting.AQUA));
            }
            default -> {
                return false;
            }
        }
        return true;
    }

    @Nullable
    private AiTerminalBlockEntity terminal(ServerLevel level) {
        PcCaseBlockEntity pc = findCase(level);
        return pc == null ? null : link(level, pc).terminal();
    }

    private void say(Component line) {
        chat.add(line);
        while (chat.size() > CHAT_MAX) chat.remove(0);
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("gui.modtek.os.title");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inv, Player player) {
        return new PcMonitorMenu(id, this, player);
    }
}
