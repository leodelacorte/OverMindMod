package com.modtek.ai;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import javax.annotation.Nullable;

import com.modtek.datacenter.NetworkRouterBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongArrayTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * "Internet" do mod: as redes de IA publicadas pelo Terminal (botao Publicar). Cada entrada guarda nome, versao,
 * dimensao, posicao do terminal, se esta online, se tem Antena (alcance global na dimensao) e os roteadores (Wi-Fi
 * de 64 blocos). Salvo no mundo (data/modtek_networks.dat).
 */
public class ModNetworkSavedData extends SavedData {
    private static final String NAME = "modtek_networks";

    public record Entry(String name, int version, String dimension, long pos, boolean online, boolean global, long[] routers, AiSiteDesign site) {
        public Entry(String name, int version, String dimension, long pos, boolean online, boolean global, long[] routers) {
            this(name, version, dimension, pos, online, global, routers, AiSiteDesign.defaultFor(name));
        }

        public BlockPos blockPos() {
            return BlockPos.of(pos);
        }
    }

    private final Map<String, Entry> entries = new LinkedHashMap<>();
    /** Dono (UUID), hash SHA-256 da senha e mural de recados por rede (100% compativel com saves antigos). */
    private final Map<String, String> owners = new LinkedHashMap<>();
    private final Map<String, String> passwordHashes = new LinkedHashMap<>();
    private final Map<String, List<String>> guestbooks = new LinkedHashMap<>();
    /** Quem entrou com a senha, por rede. */
    private final Map<String, java.util.Set<String>> guests = new LinkedHashMap<>();
    private static final int MAX_GUESTBOOK = 30;
    /** Nucleos de Rede Infinitos carregados (nao vai para o disco: cada nucleo se marca de novo a cada segundo). */
    private final java.util.Set<String> infiniteCores = new java.util.LinkedHashSet<>();

    public void setOwner(String dim, long pos, java.util.UUID owner) {
        if (owner == null) return;
        String k = key(dim, pos);
        if (!owner.toString().equals(owners.get(k))) {
            owners.put(k, owner.toString());
            setDirty();
        }
    }

    @Nullable
    public String owner(String dim, long pos) {
        return owners.get(key(dim, pos));
    }

    public void setPassword(String dim, long pos, String plain) {
        String k = key(dim, pos);
        if (plain == null || plain.isBlank()) {
            if (passwordHashes.remove(k) != null) setDirty();
        } else {
            passwordHashes.put(k, NetworkSecurity.hash(plain));
            setDirty();
        }
        if (guests.remove(k) != null) setDirty();          // senha nova: quem tinha entrado com a antiga perde o acesso
    }

    public boolean isProtected(String dim, long pos) {
        String h = passwordHashes.get(key(dim, pos));
        return h != null && !h.isEmpty();
    }

    public boolean canControl(String dim, long pos, @Nullable java.util.UUID player) {
        if (!isProtected(dim, pos)) return true;
        String o = owners.get(key(dim, pos));
        return o == null || player != null && (o.equals(player.toString())
                || guests.getOrDefault(key(dim, pos), java.util.Set.of()).contains(player.toString()));
    }

    /** Rede sem dono (de antes desta regra) aceita qualquer um, que vira o dono ao criar a senha. */
    public boolean isOwner(String dim, long pos, @Nullable java.util.UUID player) {
        String o = owners.get(key(dim, pos));
        return o == null || player != null && o.equals(player.toString());
    }

    /**
     * A usina e de outra rede? Vale para a rede com senha, de outro dono, cujo Terminal esta mais perto da usina do que
     * este: um Terminal novo ao lado da base alheia nao manda nas usinas dela.
     */
    public boolean guardedByOther(String dim, BlockPos plant, BlockPos terminal) {
        String own = key(dim, terminal.asLong()), owner = owners.get(own);
        double mine = plant.distSqr(terminal);
        for (Map.Entry<String, String> e : passwordHashes.entrySet()) {
            String k = e.getKey();
            if (k.equals(own) || !k.startsWith(dim + "|")) continue;
            String other = owners.get(k);
            if (other == null || other.equals(owner) || owner != null && guests.getOrDefault(k, java.util.Set.of()).contains(owner)) continue;
            if (BlockPos.of(Long.parseLong(k.substring(dim.length() + 1))).distSqr(plant) < mine) return true;
        }
        return false;
    }

    public enum Login { OPEN, OK, WRONG, WAIT }

    private static final int MAX_TRIES = 3;
    private static final long LOCK_TICKS = 600;
    /** Jogador + rede -> {erros, tick em que pode tentar de novo}. So na memoria. */
    private final Map<String, long[]> tries = new java.util.HashMap<>();

    /** Entrar com a senha: acertou, controla a rede ate a senha mudar. Tres erros travam as tentativas por 30 s. */
    public Login login(String dim, long pos, java.util.UUID player, String plain, long now) {
        if (canControl(dim, pos, player)) return Login.OPEN;
        String k = key(dim, pos);
        long[] t = tries.computeIfAbsent(player + "|" + k, x -> new long[2]);
        if (now < t[1]) return Login.WAIT;
        if (!verifyPassword(dim, pos, plain)) {
            if (++t[0] >= MAX_TRIES) {
                t[0] = 0;
                t[1] = now + LOCK_TICKS;
            }
            return Login.WRONG;
        }
        tries.remove(player + "|" + k);
        guests.computeIfAbsent(k, x -> new java.util.LinkedHashSet<>()).add(player.toString());
        setDirty();
        return Login.OK;
    }

    /** O dominio pedido, ou "nome-2.tek" se ja e de outra rede ou de um portal do mod. Quem publicou primeiro fica com ele. */
    public String uniqueDomain(String dim, long pos, String wanted) {
        String own = key(dim, pos);
        String base = wanted, end = "";
        int dot = wanted.lastIndexOf('.');
        if (dot > 0) {
            base = wanted.substring(0, dot);
            end = wanted.substring(dot);
        }
        String d = wanted;
        for (int n = 2; taken(own, d); n++) {
            String tail = "-" + n + end;
            d = base.substring(0, Math.min(base.length(), Math.max(1, 28 - tail.length()))) + tail;
        }
        return d;
    }

    private boolean taken(String own, String domain) {
        if (TekPortalRegistry.find(domain) != null) return true;
        Entry mine = entries.get(own);
        boolean had = mine != null && mine.site() != null && mine.site().domain().equals(domain);
        for (Map.Entry<String, Entry> e : entries.entrySet()) {
            if (e.getKey().equals(own)) {
                if (had) return false;                    // eu ja usava antes dos que vem depois na lista
                continue;
            }
            if (e.getValue().site() != null && e.getValue().site().domain().equals(domain)) return true;
        }
        return false;
    }

    /** Terminal quebrado: some tudo da rede, para o proximo Terminal no mesmo lugar nao herdar dono, senha e recados. */
    public void forget(String dim, long pos) {
        String k = key(dim, pos);
        entries.remove(k);
        owners.remove(k);
        passwordHashes.remove(k);
        guestbooks.remove(k);
        guests.remove(k);
        setDirty();
    }

    public boolean verifyPassword(String dim, long pos, String plain) {
        return NetworkSecurity.verify(passwordHashes.get(key(dim, pos)), plain);
    }

    public void postMessage(String dim, long pos, String author, String text) {
        String clean = NetworkSecurity.sanitizeMessage(text);
        if (clean.isEmpty()) return;
        String who = (author == null || author.isBlank()) ? "Anonimo" : author.trim();
        List<String> list = guestbooks.computeIfAbsent(key(dim, pos), k -> new ArrayList<>());
        list.add(who + ": " + clean);
        while (list.size() > MAX_GUESTBOOK) list.remove(0);
        setDirty();
    }

    public List<String> messages(String dim, long pos, int max) {
        List<String> list = guestbooks.get(key(dim, pos));
        if (list == null || list.isEmpty()) return List.of();
        int from = Math.max(0, list.size() - Math.max(1, max));
        return new ArrayList<>(list.subList(from, list.size()));
    }

    /** Mecanismo de busca global (tek://busca): procura por dominio, titulo, subtitulo ou nome da rede. */
    public List<Entry> search(ServerLevel level, BlockPos at, String query) {
        String q = query == null ? "" : query.trim().toLowerCase(java.util.Locale.ROOT);
        List<Entry> out = new ArrayList<>();
        for (Entry e : reachableAll(level, at)) {
            if (q.isEmpty()) {
                out.add(e);
                continue;
            }
            String dom = e.site() != null ? e.site().domain().toLowerCase(java.util.Locale.ROOT) : "";
            String title = e.site() != null ? e.site().title().toLowerCase(java.util.Locale.ROOT) : "";
            String sub = e.site() != null ? e.site().subtitle().toLowerCase(java.util.Locale.ROOT) : "";
            String name = e.name().toLowerCase(java.util.Locale.ROOT);
            if (dom.contains(q) || title.contains(q) || sub.contains(q) || name.contains(q)) out.add(e);
        }
        return out;
    }

    public void markInfiniteCore(ServerLevel level, BlockPos pos, boolean present) {
        String k = key(level.dimension().location().toString(), pos.asLong());
        if (present) infiniteCores.add(k);
        else infiniteCores.remove(k);
    }

    public static ModNetworkSavedData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(ModNetworkSavedData::load, ModNetworkSavedData::new, NAME);
    }

    private static String key(String dim, long pos) {
        return dim + "|" + pos;
    }

    public void put(Entry e) {
        Entry old = entries.put(key(e.dimension(), e.pos()), e);
        if (old == null || !old.equals(e)) setDirty();
    }

    public void remove(String dim, long pos) {
        if (entries.remove(key(dim, pos)) != null) setDirty();
    }

    public Collection<Entry> all() {
        return entries.values();
    }

    /** Melhor rede online que alcanca a posicao: Antena (global entre dimensoes) ou roteador ativo a ate 64 blocos na mesma dimensao. */
    @Nullable
    public Entry reachable(ServerLevel level, BlockPos at) {
        String dim = level.dimension().location().toString();
        Entry best = null;
        for (Entry e : entries.values()) {
            if (!e.online()) continue;
            boolean sameDim = e.dimension().equals(dim);
            boolean ok = e.global(); // Antena de Uplink alcanca todas as dimensoes (Overworld / Nether / End)
            if (!ok && sameDim) {
                for (long r : e.routers()) {
                    BlockPos rp = BlockPos.of(r);
                    if (rp.distSqr(at) <= (double) NetworkRouterBlockEntity.RANGE * NetworkRouterBlockEntity.RANGE) {
                        ok = true;
                        break;
                    }
                }
            }
            if (ok && (best == null || e.version() > best.version()
                    || (e.version() == best.version() && sameDim && !best.dimension().equals(dim)))) {
                best = e;
            }
        }
        if (best != null && best.version() >= com.modtek.datacenter.InfiniteNetworkCoreBlockEntity.version()) return best;
        double r2 = (double) com.modtek.datacenter.InfiniteNetworkCoreBlockEntity.RANGE * com.modtek.datacenter.InfiniteNetworkCoreBlockEntity.RANGE;
        for (String k : infiniteCores) {
            int bar = k.lastIndexOf('|');
            if (!k.substring(0, bar).equals(dim)) continue;
            long pos = Long.parseLong(k.substring(bar + 1));
            if (BlockPos.of(pos).distSqr(at) <= r2) {
                return new Entry(com.modtek.datacenter.InfiniteNetworkCoreBlockEntity.NETWORK_NAME,
                        com.modtek.datacenter.InfiniteNetworkCoreBlockEntity.version(), dim, pos, true, false, new long[]{pos},
                        AiSiteDesign.defaultFor(com.modtek.datacenter.InfiniteNetworkCoreBlockEntity.NETWORK_NAME));
            }
        }
        return best;
    }

    /** Lista todas as redes online alcancaveis desta posicao (inclui Antenas globais de outras dimensoes). */
    public List<Entry> reachableAll(ServerLevel level, BlockPos at) {
        String dim = level.dimension().location().toString();
        List<Entry> out = new ArrayList<>();
        for (Entry e : entries.values()) {
            if (!e.online()) continue;
            boolean sameDim = e.dimension().equals(dim);
            boolean ok = e.global();
            if (!ok && sameDim) {
                for (long r : e.routers()) {
                    BlockPos rp = BlockPos.of(r);
                    if (rp.distSqr(at) <= (double) NetworkRouterBlockEntity.RANGE * NetworkRouterBlockEntity.RANGE) {
                        ok = true;
                        break;
                    }
                }
            }
            if (ok) out.add(e);
        }
        double r2 = (double) com.modtek.datacenter.InfiniteNetworkCoreBlockEntity.RANGE * com.modtek.datacenter.InfiniteNetworkCoreBlockEntity.RANGE;
        for (String k : infiniteCores) {
            int bar = k.lastIndexOf('|');
            if (!k.substring(0, bar).equals(dim)) continue;
            long pos = Long.parseLong(k.substring(bar + 1));
            if (BlockPos.of(pos).distSqr(at) <= r2) {
                String n = com.modtek.datacenter.InfiniteNetworkCoreBlockEntity.NETWORK_NAME;
                out.add(new Entry(n, com.modtek.datacenter.InfiniteNetworkCoreBlockEntity.version(), dim, pos, true, false, new long[]{pos}, AiSiteDesign.defaultFor(n)));
            }
        }
        return out;
    }

    @Nullable
    public Entry at(String dim, long pos) {
        return entries.get(key(dim, pos));
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        ListTag list = new ListTag();
        for (Entry e : entries.values()) {
            CompoundTag t = new CompoundTag();
            t.putString("Name", e.name());
            t.putInt("Version", e.version());
            t.putString("Dim", e.dimension());
            t.putLong("Pos", e.pos());
            t.putBoolean("Online", e.online());
            t.putBoolean("Global", e.global());
            t.put("Routers", new LongArrayTag(e.routers()));
            t.put("Site", (e.site() != null ? e.site() : AiSiteDesign.defaultFor(e.name())).save());
            list.add(t);
        }
        tag.put("Networks", list);
        CompoundTag ownTag = new CompoundTag();
        owners.forEach(ownTag::putString);
        tag.put("Owners", ownTag);
        CompoundTag pwTag = new CompoundTag();
        passwordHashes.forEach(pwTag::putString);
        tag.put("Passwords", pwTag);
        CompoundTag guestTag = new CompoundTag();
        guests.forEach((k, v) -> guestTag.putString(k, String.join(",", v)));
        tag.put("Guests", guestTag);
        CompoundTag gbTag = new CompoundTag();
        for (Map.Entry<String, List<String>> e : guestbooks.entrySet()) {
            ListTag ml = new ListTag();
            for (String msg : e.getValue()) ml.add(net.minecraft.nbt.StringTag.valueOf(msg));
            gbTag.put(e.getKey(), ml);
        }
        tag.put("Guestbooks", gbTag);
        return tag;
    }

    public static ModNetworkSavedData load(CompoundTag tag) {
        ModNetworkSavedData d = new ModNetworkSavedData();
        for (Tag raw : tag.getList("Networks", Tag.TAG_COMPOUND)) {
            CompoundTag t = (CompoundTag) raw;
            String name = t.getString("Name");
            AiSiteDesign site = t.contains("Site") ? AiSiteDesign.load(t.getCompound("Site"), name) : AiSiteDesign.defaultFor(name);
            Entry e = new Entry(name, t.getInt("Version"), t.getString("Dim"), t.getLong("Pos"),
                    t.getBoolean("Online"), t.getBoolean("Global"), t.getLongArray("Routers"), site);
            d.entries.put(key(e.dimension(), e.pos()), e);
        }
        CompoundTag ownTag = tag.getCompound("Owners");
        for (String k : ownTag.getAllKeys()) d.owners.put(k, ownTag.getString(k));
        CompoundTag pwTag = tag.getCompound("Passwords");
        for (String k : pwTag.getAllKeys()) d.passwordHashes.put(k, pwTag.getString(k));
        CompoundTag guestTag = tag.getCompound("Guests");
        for (String k : guestTag.getAllKeys()) d.guests.put(k, new java.util.LinkedHashSet<>(List.of(guestTag.getString(k).split(","))));
        CompoundTag gbTag = tag.getCompound("Guestbooks");
        for (String k : gbTag.getAllKeys()) {
            List<String> ml = new ArrayList<>();
            for (Tag raw : gbTag.getList(k, Tag.TAG_STRING)) ml.add(raw.getAsString());
            d.guestbooks.put(k, ml);
        }
        return d;
    }

    public static long[] routers(List<NetworkRouterBlockEntity> list) {
        List<Long> out = new ArrayList<>();
        for (NetworkRouterBlockEntity r : list) if (r.isActive()) out.add(r.getBlockPos().asLong());
        return out.stream().mapToLong(Long::longValue).toArray();
    }
}
