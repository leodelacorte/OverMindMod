package com.modtek.simulation;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.modtek.ModTek;
import com.modtek.ai.builder.AiBlueprintLibrary;
import com.modtek.core.ModNetwork;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.event.AddReloadListenerEvent;
import net.minecraftforge.event.OnDatapackSyncEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.*;

/**
 * Le a biblioteca de simulacao dos data packs ({@code data/<ns>/simulations/**}.json + .nbt) a cada /reload e
 * manda para os jogadores (login e reload). Tambem expoe as construcoes procedurais da IA (pasta Construcoes_da_IA).
 * JSON: {"name": "...", "description": "...", "tags": [...], "notes": [...], "structure": "nome.nbt" (opcional:
 * padrao = mesmo nome do json)}.
 */
@Mod.EventBusSubscriber(modid = ModTek.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class SimulationManager extends SimplePreparableReloadListener<List<Simulation>> {
    private static List<Simulation> server = List.of();

    /** Construcoes escaneadas pelos jogadores (PlayerProjects), junto com as dos data packs. */
    private static List<Simulation> projects = List.of();

    public static int projectCount() {
        return projects.size();
    }

    static void setProjects(List<Simulation> list) {
        projects = List.copyOf(list);
    }

    public static List<Simulation> all() {
        if (projects.isEmpty()) return server;
        List<Simulation> l = new ArrayList<>(server);
        l.addAll(projects);
        return l;
    }

    public static Optional<Simulation> byId(String id) {
        return all().stream().filter(s -> s.id().equals(id)).findFirst();
    }

    @SubscribeEvent
    public static void onReload(AddReloadListenerEvent e) {
        e.addListener(new SimulationManager());
    }

    @SubscribeEvent
    public static void onSync(OnDatapackSyncEvent e) {
        var pkt = new ModNetwork.SimLibraryPacket(all());
        if (e.getPlayer() != null) ModNetwork.sendTo(e.getPlayer(), pkt);
        else ModNetwork.CHANNEL.send(PacketDistributor.ALL.noArg(), pkt);
    }

    @Override
    protected List<Simulation> prepare(ResourceManager rm, ProfilerFiller p) {
        List<Simulation> out = new ArrayList<>();
        Map<ResourceLocation, Resource> jsons = rm.listResources("simulations", rl -> rl.getPath().endsWith(".json"));
        for (var entry : jsons.entrySet()) {
            ResourceLocation rl = entry.getKey();
            try (var reader = new InputStreamReader(entry.getValue().open(), StandardCharsets.UTF_8)) {
                JsonObject json = JsonParser.parseReader(reader).getAsJsonObject();
                String rel = rl.getPath().substring("simulations/".length(), rl.getPath().length() - 5);   // pasta/nome
                int slash = rel.lastIndexOf('/');
                String folder = slash < 0 ? "" : rel.substring(0, slash), base = rel.substring(slash + 1);
                String nbtName = GsonHelper.getAsString(json, "structure", base + ".nbt");
                ResourceLocation nbtRl = new ResourceLocation(rl.getNamespace(), "simulations/" + (folder.isEmpty() ? "" : folder + "/") + nbtName);
                Optional<Resource> nbt = rm.getResource(nbtRl);
                if (nbt.isEmpty()) {
                    ModTek.LOGGER.warn("Simulacao {} sem estrutura {}", rl, nbtRl);
                    continue;
                }
                CompoundTag tag;
                try (InputStream in = nbt.get().open()) {
                    tag = NbtIo.readCompressed(in);
                }
                out.add(fromStructure(rel, folder, json, tag));
            } catch (Exception ex) {
                ModTek.LOGGER.error("Simulacao invalida {}: {}", rl, ex.toString());
            }
        }
        for (AiBlueprintLibrary.Blueprint bp : AiBlueprintLibrary.all()) out.add(fromBlueprint(bp));
        out.sort(Comparator.comparing(Simulation::id));
        return out;
    }

    @Override
    protected void apply(List<Simulation> sims, ResourceManager rm, ProfilerFiller p) {
        server = List.copyOf(sims);
        ModTek.LOGGER.info("Biblioteca de simulacao: {} projetos", server.size());
    }

    private static List<String> strings(JsonObject json, String key) {
        List<String> l = new ArrayList<>();
        if (json.has(key)) for (JsonElement e : json.getAsJsonArray(key)) l.add(e.getAsString());
        return l;
    }

    static Simulation fromStructure(String id, String folder, JsonObject json, CompoundTag tag) {
        ListTag sizeT = tag.getList("size", Tag.TAG_INT);
        Vec3i size = new Vec3i(sizeT.getInt(0), sizeT.getInt(1), sizeT.getInt(2));
        ListTag palT = tag.getList("palette", Tag.TAG_COMPOUND);
        List<BlockState> palette = new ArrayList<>();
        for (int i = 0; i < palT.size(); i++) palette.add(NbtUtils.readBlockState(BuiltInRegistries.BLOCK.asLookup(), palT.getCompound(i)));
        List<Simulation.Block> blocks = new ArrayList<>();
        ListTag bl = tag.getList("blocks", Tag.TAG_COMPOUND);
        for (int i = 0; i < bl.size(); i++) {
            CompoundTag b = bl.getCompound(i);
            int st = b.getInt("state");
            BlockState s = palette.get(st);
            if (s.isAir() || s.is(Blocks.STRUCTURE_VOID)) continue;
            ListTag pos = b.getList("pos", Tag.TAG_INT);
            blocks.add(new Simulation.Block(new BlockPos(pos.getInt(0), pos.getInt(1), pos.getInt(2)), st));
        }
        blocks.sort(Comparator.comparingInt((Simulation.Block b) -> b.pos().getY()).thenComparingInt(b -> b.pos().getZ()).thenComparingInt(b -> b.pos().getX()));
        return new Simulation(id, folder, GsonHelper.getAsString(json, "name", id), GsonHelper.getAsString(json, "description", ""),
                strings(json, "tags"), strings(json, "notes"), size, palette, blocks);
    }

    static Simulation fromBlueprint(AiBlueprintLibrary.Blueprint bp) {
        List<BlockState> palette = new ArrayList<>();
        Map<BlockState, Integer> idx = new HashMap<>();
        List<Simulation.Block> blocks = new ArrayList<>();
        int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE, maxY = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
        for (var pl : bp.blocks()) {
            BlockPos o = pl.offset();
            minX = Math.min(minX, o.getX()); minY = Math.min(minY, o.getY()); minZ = Math.min(minZ, o.getZ());
            maxX = Math.max(maxX, o.getX()); maxY = Math.max(maxY, o.getY()); maxZ = Math.max(maxZ, o.getZ());
        }
        for (var pl : bp.blocks()) {
            if (pl.state().isAir()) continue;
            int i = idx.computeIfAbsent(pl.state(), s -> { palette.add(s); return palette.size() - 1; });
            blocks.add(new Simulation.Block(pl.offset().offset(-minX, -minY, -minZ), i));
        }
        Vec3i size = bp.blocks().isEmpty() ? Vec3i.ZERO : new Vec3i(maxX - minX + 1, maxY - minY + 1, maxZ - minZ + 1);
        return new Simulation("construcoes_da_ia/" + bp.id(), "Construcoes_da_IA", bp.displayName().getString(),
                "Construcao procedural da IA (" + bp.sizeLabel() + "); o Drone Construtor tambem monta.",
                List.of("ia", "drone", "casa", "farm"), List.of(), size, palette, blocks);
    }

    /** Sincroniza um jogador (login). */
    public static void sendTo(ServerPlayer p) {
        ModNetwork.sendTo(p, new ModNetwork.SimLibraryPacket(all()));
    }
}
