package com.modtek.datacenter.os;

import java.util.ArrayList;
import java.util.List;

import com.modtek.ai.AiSiteDesign;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;

/**
 * Tudo o que a tela do Monitor (Sistema Operacional da IA) mostra, montado no servidor e enviado ao cliente a cada
 * meio segundo enquanto a tela esta aberta.
 * status: 0 conectado; 1 sem gabinete ligado/montado; 2 sem sinal (sem fibra, roteador ou antena); 3 servidor
 * offline (Data Center desligado ou superaquecido).
 */
public record OsState(int status, String network, int version, int latency, int link,
                      long ram, long vram, long storage, int cpu, int racks, int runningRacks, float temp, int draw, int hotRacks,
                      boolean keyboard, boolean autoOpt, int totalOutput,
                      List<Plant> plants, List<Component> chat,
                      int[] pcParts, boolean pcPowered, int pcDraw,
                      AiSiteDesign site, List<SiteSummary> sites,
                      int[] powerHistory, List<String> eventLogs,
                      String pcNote, boolean pcHasGpu, int pcNoteMax, int siteVisits,
                      int trainingTarget, int trainingPct, int trainingEtaSec,
                      List<String> guestbook, List<CameraFeed> cameras) {

    public static final int LINK_NONE = 0, LINK_FIBER = 1, LINK_LAN = 2, LINK_WAN = 3;

    public record Plant(Component name, long pos, int output, boolean running, boolean controllable) {}
    public record CamBlip(byte dx, byte dz, byte kind, String label) {}
    public record CameraFeed(long pos, int hostiles, int intruders, boolean degraded, String snapshot, List<CamBlip> blips) {}
    public record SiteSummary(AiSiteDesign design, int version, int linkType, boolean isProtected) {
        public SiteSummary(AiSiteDesign design, int version, int linkType) {
            this(design, version, linkType, false);
        }
        public String domain() { return design.domain(); }
        public String title() { return design.title(); }
        public int logo() { return design.logo(); }
        public int primaryColor() { return design.primaryColor(); }
        public int accentColor() { return design.accentColor(); }
    }

    public static OsState empty() {
        return new OsState(1, "", 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, false, false, 0, List.of(), List.of(), new int[8], false, 0,
                AiSiteDesign.defaultFor("OVERMIND IA"), List.of(), new int[24], List.of(), "", false, 80, 0, 0, 0, 0, List.of(), List.of());
    }

    public void write(FriendlyByteBuf b) {
        b.writeVarInt(status);
        b.writeUtf(network);
        b.writeVarInt(version);
        b.writeVarInt(latency);
        b.writeVarInt(link);
        b.writeVarLong(ram);
        b.writeVarLong(vram);
        b.writeVarLong(storage);
        b.writeVarInt(cpu);
        b.writeVarInt(racks);
        b.writeVarInt(runningRacks);
        b.writeFloat(temp);
        b.writeVarInt(draw);
        b.writeVarInt(hotRacks);
        b.writeBoolean(keyboard);
        b.writeBoolean(autoOpt);
        b.writeVarInt(totalOutput);
        b.writeVarInt(plants.size());
        for (Plant p : plants) {
            b.writeComponent(p.name());
            b.writeLong(p.pos());
            b.writeVarInt(p.output());
            b.writeBoolean(p.running());
            b.writeBoolean(p.controllable());
        }
        b.writeVarInt(chat.size());
        for (Component c : chat) b.writeComponent(c);
        b.writeVarIntArray(pcParts);
        b.writeBoolean(pcPowered);
        b.writeVarInt(pcDraw);
        (site != null ? site : AiSiteDesign.defaultFor(network)).write(b);
        b.writeVarInt(sites.size());
        for (SiteSummary s : sites) {
            s.design().write(b);
            b.writeVarInt(s.version());
            b.writeVarInt(s.linkType());
            b.writeBoolean(s.isProtected());
        }
        b.writeVarIntArray(powerHistory != null ? powerHistory : new int[0]);
        b.writeVarInt(eventLogs.size());
        for (String l : eventLogs) b.writeUtf(l, 4096);
        b.writeUtf(pcNote != null ? pcNote : "", 256);
        b.writeBoolean(pcHasGpu);
        b.writeVarInt(pcNoteMax);
        b.writeVarInt(siteVisits);
        b.writeVarInt(trainingTarget);
        b.writeVarInt(trainingPct);
        b.writeVarInt(trainingEtaSec);
        b.writeVarInt(guestbook != null ? guestbook.size() : 0);
        if (guestbook != null) {
            for (String m : guestbook) b.writeUtf(m, 140);
        }
        b.writeVarInt(cameras != null ? cameras.size() : 0);
        if (cameras != null) {
            for (CameraFeed cam : cameras) {
                b.writeLong(cam.pos());
                b.writeVarInt(cam.hostiles());
                b.writeVarInt(cam.intruders());
                b.writeBoolean(cam.degraded());
                b.writeUtf(cam.snapshot() != null ? cam.snapshot() : "0|0|0", 64);
                b.writeVarInt(cam.blips() != null ? cam.blips().size() : 0);
                if (cam.blips() != null) {
                    for (CamBlip bl : cam.blips()) {
                        b.writeByte(bl.dx());
                        b.writeByte(bl.dz());
                        b.writeByte(bl.kind());
                        b.writeUtf(bl.label() != null ? bl.label() : "", 16);
                    }
                }
            }
        }
    }

    public static OsState read(FriendlyByteBuf b) {
        int status = b.readVarInt();
        String network = b.readUtf();
        int version = b.readVarInt(), latency = b.readVarInt(), link = b.readVarInt();
        long ram = b.readVarLong(), vram = b.readVarLong(), storage = b.readVarLong();
        int cpu = b.readVarInt(), racks = b.readVarInt(), running = b.readVarInt();
        float temp = b.readFloat();
        int draw = b.readVarInt(), hot = b.readVarInt();
        boolean keyboard = b.readBoolean(), auto = b.readBoolean();
        int total = b.readVarInt();
        int n = b.readVarInt();
        List<Plant> plants = new ArrayList<>();
        for (int i = 0; i < n; i++) plants.add(new Plant(b.readComponent(), b.readLong(), b.readVarInt(), b.readBoolean(), b.readBoolean()));
        int m = b.readVarInt();
        List<Component> chat = new ArrayList<>();
        for (int i = 0; i < m; i++) chat.add(b.readComponent());
        int[] parts = b.readVarIntArray();
        boolean pcPowered = b.readBoolean();
        int pcDraw = b.readVarInt();
        AiSiteDesign site = AiSiteDesign.read(b);
        int sc = b.readVarInt();
        List<SiteSummary> sites = new ArrayList<>();
        for (int i = 0; i < sc; i++) {
            sites.add(new SiteSummary(AiSiteDesign.read(b), b.readVarInt(), b.readVarInt(), b.readBoolean()));
        }
        int[] history = b.readVarIntArray();
        int lc = b.readVarInt();
        List<String> logs = new ArrayList<>();
        for (int i = 0; i < lc; i++) logs.add(b.readUtf(4096));
        String pcNote = b.readUtf(256);
        boolean pcHasGpu = b.readBoolean();
        int pcNoteMax = b.readVarInt();
        int siteVisits = b.readVarInt();
        int trainingTarget = b.readVarInt();
        int trainingPct = b.readVarInt();
        int trainingEtaSec = b.readVarInt();
        int gc = b.readVarInt();
        List<String> guestbook = new ArrayList<>();
        for (int i = 0; i < gc; i++) guestbook.add(b.readUtf(140));
        int cc = b.readVarInt();
        List<CameraFeed> cameras = new ArrayList<>();
        for (int i = 0; i < cc; i++) {
            long pos = b.readLong();
            int host = b.readVarInt();
            int intr = b.readVarInt();
            boolean deg = b.readBoolean();
            String snap = b.readUtf(64);
            int bc = b.readVarInt();
            List<CamBlip> blips = new ArrayList<>();
            for (int j = 0; j < bc; j++) {
                blips.add(new CamBlip(b.readByte(), b.readByte(), b.readByte(), b.readUtf(16)));
            }
            cameras.add(new CameraFeed(pos, host, intr, deg, snap, blips));
        }
        return new OsState(status, network, version, latency, link, ram, vram, storage, cpu, racks, running, temp, draw, hot,
                keyboard, auto, total, plants, chat, parts, pcPowered, pcDraw, site, sites, history, logs, pcNote, pcHasGpu, pcNoteMax, siteVisits,
                trainingTarget, trainingPct, trainingEtaSec, guestbook, cameras);
    }
}
