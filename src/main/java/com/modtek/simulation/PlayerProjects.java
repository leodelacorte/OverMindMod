package com.modtek.simulation;

import com.modtek.ModTek;
import com.modtek.core.ModNetwork;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Meus Projetos (Fase 3, item 4): construcoes escaneadas pelos jogadores, salvas no mundo e listadas na Biblioteca
 * em meus_projetos/. Servem para ver em 3D, projetar e construir sozinho.
 */
@Mod.EventBusSubscriber(modid = ModTek.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class PlayerProjects extends SavedData {
    public static final String FOLDER = "meus_projetos";
    private static final String NAME = "modtek_projects";
    /** Numeros que sao ajuste do bloco; os outros (idade, mel, camadas, velas...) valem item e voltam ao padrao. */
    private static final Set<Property<?>> KEEP = Set.of(BlockStateProperties.ROTATION_16, BlockStateProperties.DELAY,
            BlockStateProperties.NOTE, BlockStateProperties.MOISTURE, BlockStateProperties.DISTANCE);

    private record Entry(UUID owner, String ownerName, Simulation sim) {}

    private final List<Entry> entries = new ArrayList<>();
    private int next = 1;

    public static PlayerProjects get(MinecraftServer s) {
        return s.overworld().getDataStorage().computeIfAbsent(PlayerProjects::load, PlayerProjects::new, NAME);
    }

    @SubscribeEvent
    public static void onStart(ServerStartedEvent e) {
        SimulationManager.setProjects(get(e.getServer()).sims());
    }

    @SubscribeEvent
    public static void onStop(ServerStoppedEvent e) {
        SimulationManager.setProjects(List.of());
    }

    public List<Simulation> sims() {
        return entries.stream().map(Entry::sim).toList();
    }

    public int size() {
        return entries.size();
    }

    /** Le os blocos da caixa a..b e guarda como projeto novo; null se nao houver bloco. */
    @javax.annotation.Nullable
    public Simulation scan(ServerLevel level, BlockPos min, BlockPos max, UUID owner, String ownerName, String name) {
        List<BlockState> palette = new ArrayList<>();
        Map<BlockState, Integer> idx = new HashMap<>();
        List<Simulation.Block> blocks = new ArrayList<>();
        for (int y = min.getY(); y <= max.getY(); y++) {
            for (int z = min.getZ(); z <= max.getZ(); z++) {
                for (int x = min.getX(); x <= max.getX(); x++) {
                    BlockState s = normalize(level.getBlockState(new BlockPos(x, y, z)));
                    if (s.isAir()) continue;
                    int i = idx.computeIfAbsent(s, k -> {
                        palette.add(k);
                        return palette.size() - 1;
                    });
                    blocks.add(new Simulation.Block(new BlockPos(x - min.getX(), y - min.getY(), z - min.getZ()), i));
                }
            }
        }
        if (blocks.isEmpty()) return null;
        int n = next++;
        Vec3i size = new Vec3i(max.getX() - min.getX() + 1, max.getY() - min.getY() + 1, max.getZ() - min.getZ() + 1);
        Simulation sim = new Simulation(FOLDER + "/" + n, FOLDER, name.isBlank() ? "#" + n : name, ownerName,
                List.of("projeto", "meu", ownerName.toLowerCase()), List.of(), size, palette, blocks);
        entries.add(new Entry(owner, ownerName, sim));
        changed();
        return sim;
    }

    /** Apaga o projeto mais recente do jogador; devolve o nome ou null. */
    @javax.annotation.Nullable
    public String removeLast(UUID owner) {
        for (int i = entries.size() - 1; i >= 0; i--) {
            if (!entries.get(i).owner.equals(owner)) continue;
            String name = entries.remove(i).sim.name();
            changed();
            return name;
        }
        return null;
    }

    private void changed() {
        setDirty();
        SimulationManager.setProjects(sims());
        ModNetwork.CHANNEL.send(PacketDistributor.ALL.noArg(), new ModNetwork.SimLibraryPacket(SimulationManager.all()));
    }

    /** Estado "de fabrica" do bloco: copiar nao pode render mais item do que custa (colheita pronta, caldeirao cheio...). */
    static BlockState normalize(BlockState s) {
        if (s.is(Blocks.WATER_CAULDRON) || s.is(Blocks.LAVA_CAULDRON) || s.is(Blocks.POWDER_SNOW_CAULDRON)) return Blocks.CAULDRON.defaultBlockState();
        if ((s.is(Blocks.WATER) || s.is(Blocks.LAVA)) && !s.getFluidState().isSource()) return Blocks.AIR.defaultBlockState();
        for (Property<?> p : s.getProperties()) {
            if (p instanceof IntegerProperty ip && !KEEP.contains(p) && !s.is(Blocks.WATER) && !s.is(Blocks.LAVA)) {
                s = s.setValue(ip, s.getBlock().defaultBlockState().getValue(ip));
            }
        }
        if (s.getBlock() instanceof PistonBaseBlock) s = s.setValue(PistonBaseBlock.EXTENDED, false);
        if (s.hasProperty(BlockStateProperties.BERRIES)) s = s.setValue(BlockStateProperties.BERRIES, false);
        return s;
    }

    private static PlayerProjects load(CompoundTag tag) {
        PlayerProjects d = new PlayerProjects();
        d.next = Math.max(1, tag.getInt("Next"));
        for (Tag t : tag.getList("Projects", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) t;
            List<BlockState> pal = new ArrayList<>();
            for (Tag p : c.getList("Palette", Tag.TAG_COMPOUND)) pal.add(NbtUtils.readBlockState(BuiltInRegistries.BLOCK.asLookup(), (CompoundTag) p));
            long[] raw = c.getLongArray("Blocks");
            List<Simulation.Block> blocks = new ArrayList<>(raw.length / 2);
            for (int i = 0; i + 1 < raw.length; i += 2) {
                if (raw[i + 1] >= 0 && raw[i + 1] < pal.size()) blocks.add(new Simulation.Block(BlockPos.of(raw[i]), (int) raw[i + 1]));
            }
            String who = c.getString("OwnerName");
            int[] sz = c.getIntArray("Size");
            if (sz.length != 3) continue;
            d.entries.add(new Entry(c.getUUID("Owner"), who, new Simulation(c.getString("Id"), FOLDER, c.getString("Name"), who,
                    List.of("projeto", "meu", who.toLowerCase()), List.of(), new Vec3i(sz[0], sz[1], sz[2]), pal, blocks)));
        }
        return d;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        tag.putInt("Next", next);
        ListTag list = new ListTag();
        for (Entry e : entries) {
            CompoundTag c = new CompoundTag();
            c.putUUID("Owner", e.owner);
            c.putString("OwnerName", e.ownerName);
            c.putString("Id", e.sim.id());
            c.putString("Name", e.sim.name());
            c.putIntArray("Size", new int[]{e.sim.size().getX(), e.sim.size().getY(), e.sim.size().getZ()});
            ListTag pal = new ListTag();
            for (BlockState s : e.sim.palette()) pal.add(NbtUtils.writeBlockState(s));
            c.put("Palette", pal);
            long[] raw = new long[e.sim.blocks().size() * 2];
            int i = 0;
            for (Simulation.Block b : e.sim.blocks()) {
                raw[i++] = b.pos().asLong();
                raw[i++] = b.state();
            }
            c.putLongArray("Blocks", raw);
            list.add(c);
        }
        tag.put("Projects", list);
        return tag;
    }
}
