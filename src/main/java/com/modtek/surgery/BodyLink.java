package com.modtek.surgery;

import com.modtek.ai.AiMemorySavedData;
import com.modtek.ai.AiTerminalBlockEntity;
import com.modtek.ai.ModNetworkSavedData;
import com.modtek.datacenter.DataNetwork;
import com.modtek.robotics.AiAndroidEntity;
import com.modtek.surgery.Rig.Module;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

import javax.annotation.Nullable;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * A IA da base e a do corpo sao a mesma. Com sinal da rede do dono, os servidores emprestam processamento ao corpo, o que um
 * aprende o outro sabe e a versao treinada no Terminal vale nos dois. Sem sinal o corpo segue com o que tem dentro.
 */
public final class BodyLink {
    public static final String NEW_BODY = "Unidade-01", SHARED = "Body";
    /** Processamento que o implante Link Neural soma. */
    public static final int NEURAL = 2;
    private static final int LEND = 12, UNSEEN = 4;
    private static final String[] LESSONS = {"Foes", "Ores"};
    /** O ultimo emprestimo visto de cada rede: de longe a base pode estar dormindo. */
    private static final Map<String, Integer> LENT = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> SAID = new ConcurrentHashMap<>();

    private BodyLink() {}

    // ------------------------------------------------------------------ a rede do dono
    /** A rede deste dono que alcanca este lugar e empresta mais, ou null. */
    @Nullable
    public static ModNetworkSavedData.Entry net(ServerLevel l, BlockPos at, @Nullable UUID owner) {
        if (owner == null) return null;
        ModNetworkSavedData d = ModNetworkSavedData.get(l.getServer());
        ModNetworkSavedData.Entry best = null;
        for (var e : d.reachableAll(l, at)) if (owner.toString().equals(d.owner(e.dimension(), e.pos())) && (best == null || lend(l.getServer(), e) > lend(l.getServer(), best))) best = e;
        return best;
    }

    /** Pontos de processamento que os servidores desta rede emprestam. */
    public static int lend(MinecraftServer s, ModNetworkSavedData.Entry e) {
        String key = e.dimension() + e.pos();
        ResourceLocation id = ResourceLocation.tryParse(e.dimension());
        ServerLevel l = id == null ? null : s.getLevel(ResourceKey.create(Registries.DIMENSION, id));
        if (l == null || !l.isLoaded(e.blockPos())) return LENT.getOrDefault(key, UNSEEN);
        if (!(l.getBlockEntity(e.blockPos()) instanceof AiTerminalBlockEntity)) return 0;
        DataNetwork.Cluster c = DataNetwork.scan(l, e.blockPos());
        int n = lend(c.runningRacks(), c.cpuScore());
        LENT.put(key, n);
        return n;
    }

    public static int lend(int racks, int cpu) { return racks == 0 ? 0 : Math.min(LEND, 2 + cpu / 20); }

    // ------------------------------------------------------------------ implantes
    /** O modulo que faz no corpo robotico o que este implante faz na carne; null = Link Neural, que soma processamento. */
    @Nullable
    public static Module module(ImplantType t) {
        return switch (t) {
            case NEURAL_LINK -> null;
            case OPTIC_HUD -> Module.SENSOR;
            case EXO_SERVO -> Module.LEGS;
            case THERMAL_CORE -> Module.SUIT;
            case KINETIC_SHIELD -> Module.SHIELD;
            case PHOTONIC -> Module.LIGHT;
            case CYMATIC -> Module.WAVE;
            case ECHO -> Module.ECHO;
        };
    }

    private static int nerve(ServerPlayer p) {
        int n = 0;
        for (ImplantType t : ImplantType.values()) if (module(t) != null && PlayerImplants.isEnabled(p, t)) n |= 1 << module(t).ordinal();
        return n;
    }

    // ------------------------------------------------------------------ uma vez por segundo
    static void second(LivingEntity e) {
        if (!(e.level() instanceof ServerLevel l)) return;
        ServerPlayer p = e instanceof ServerPlayer x ? x : null;
        if (p != null) Docking.second(p);
        var net = net(l, e.blockPosition(), p != null ? p.getUUID() : e instanceof AiAndroidEntity b ? b.ownerUuid() : null);
        int extra = net == null ? 0 : lend(l.getServer(), net);
        if (p != null && PlayerImplants.isEnabled(p, ImplantType.NEURAL_LINK)) extra += NEURAL;
        Rig old = Rig.of(e), now = old.linked(Math.min(Rig.MAX_EXTRA, extra), p == null ? 0 : nerve(p));
        if (now != old) {
            write(e, now);
            if (p != null) tell(p, old, now);
        }
        if (net != null && (l.getGameTime() + e.getId()) % 100 < 20) share(e, net);
    }

    private static void write(LivingEntity e, Rig r) {
        if (e instanceof AiAndroidEntity b) b.setRig(r);
        else if (e instanceof ServerPlayer p) {
            BodyUnit.of(p).putString(Rig.KEY, r.save());
            PlayerBodyState.sync(p);
        }
    }

    public static int asleep(Rig r) {
        int n = 0;
        for (Module m : Module.values()) if (r.asleep(m)) n++;
        return n;
    }

    /** So avisa o que muda alguma coisa, no maximo uma vez a cada 30 s. */
    private static void tell(ServerPlayer p, Rig old, Rig now) {
        long t = p.level().getGameTime(), last = SAID.getOrDefault(p.getUUID(), -9999L);
        int was = asleep(old), is = asleep(now);
        String key = is > was ? "lost" : was > 0 && is == 0 ? "back" : old.extra() == 0 && now.extra() > NEURAL && (t < last || t - last > 6_000) ? "on" : null;
        if (key == null || t >= last && t - last < 600 && !key.equals("lost")) return;
        SAID.put(p.getUUID(), t);
        BodyMind.say(p, is > was ? BodyMind.WARN : BodyMind.INFO, Component.translatable("ai.modtek.link." + key, is > was ? is : now.extra()));
    }

    // ------------------------------------------------------------------ uma mente so
    /** Corpo e base trocam o que aprenderam; o corpo ganha a versao treinada no Terminal e, se ainda nao tem, o nome. */
    public static void share(LivingEntity e, ModNetworkSavedData.Entry net) {
        CompoundTag mind = BodyMind.mind(e);
        if (mind == null || net.version() < 1) return;
        AiMemorySavedData d = AiMemorySavedData.get(e.level().getServer());
        CompoundTag past = d.past(net.name()), base = past.getCompound(SHARED);
        boolean changed = false;
        for (String k : LESSONS) changed |= both(mind, base, k);
        if (changed) {
            past.put(SHARED, base);
            d.setDirty();
        }
        if (e instanceof AiAndroidEntity b) {
            if (net.version() > b.aiVersion() || b.aiName().equals(NEW_BODY) && !net.name().isBlank()) b.sameMind(net.name(), net.version());
            return;
        }
        ServerPlayer p = (ServerPlayer) e;
        CompoundTag u = BodyUnit.of(p);
        if (u.getString("AiName").equals(NEW_BODY) && !net.name().isBlank()) u.putString("AiName", net.name());
        if (net.version() <= u.getInt("AiVersion")) return;
        u.putInt("AiVersion", Math.min(4, net.version()));
        PlayerBodyState.sync(p);
        BodyMind.say(p, BodyMind.INFO, Component.translatable("ai.modtek.link.version", u.getInt("AiVersion")));
    }

    /** Cada licao fica com o maior dos dois lados. Verdadeiro se a base aprendeu algo. */
    private static boolean both(CompoundTag body, CompoundTag base, String group) {
        CompoundTag a = body.getCompound(group), b = base.getCompound(group);
        boolean learned = false;
        for (String k : a.getAllKeys()) if (a.getInt(k) > b.getInt(k)) {
            b.putInt(k, a.getInt(k));
            learned = true;
        }
        for (String k : b.getAllKeys()) if (b.getInt(k) > a.getInt(k)) a.putInt(k, b.getInt(k));
        if (!a.isEmpty()) body.put(group, a);
        if (!b.isEmpty()) base.put(group, b);
        return learned;
    }
}
