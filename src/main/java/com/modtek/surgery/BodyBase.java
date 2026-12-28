package com.modtek.surgery;

import com.modtek.ai.AiTerminalBlockEntity;
import com.modtek.ai.AiVersion;
import com.modtek.ai.MarketData;
import com.modtek.ai.ModNetworkSavedData;
import com.modtek.ai.PlantScanner;
import com.modtek.datacenter.DataNetwork;
import com.modtek.robotics.DroneDockBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.items.IItemHandler;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** A base do jogador pelo visor: usinas, consumo e o estoque das Estacoes de Drone, que mandam itens voando ate ele. */
public final class BodyBase {
    public static final int DELIVERY_FE = 5_000;
    private static final int PLANTS = 12, ITEMS = 45;

    private BodyBase() {}

    /** Terminal da rede do proprio jogador, se o sinal chega ate aqui (Roteador perto ou Antena). */
    @Nullable
    public static AiTerminalBlockEntity terminal(ServerPlayer p) {
        ModNetworkSavedData d = ModNetworkSavedData.get(p.server);
        for (var e : d.reachableAll(p.serverLevel(), p.blockPosition()).stream().sorted(Comparator.comparingInt(ModNetworkSavedData.Entry::version).reversed()).toList()) {
            if (!p.getUUID().toString().equals(d.owner(e.dimension(), e.pos()))) continue;
            ResourceLocation id = ResourceLocation.tryParse(e.dimension());
            ServerLevel l = id == null ? null : p.server.getLevel(ResourceKey.create(Registries.DIMENSION, id));
            if (l == null) continue;
            int cx = e.blockPos().getX() >> 4, cz = e.blockPos().getZ() >> 4;
            for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) l.getChunk(cx + x, cz + z);   // de longe, a base pode estar dormindo
            if (l.getBlockEntity(e.blockPos()) instanceof AiTerminalBlockEntity t) return t;
        }
        return null;
    }

    private static List<PlantScanner.Found> plants(AiTerminalBlockEntity t) { return PlantScanner.scan((ServerLevel) t.getLevel(), t.getBlockPos(), PlantScanner.radius(AiVersion.V1)); }

    /** Estoque de uma estacao: ela mesma e os baus encostados. */
    private static List<IItemHandler> stores(DroneDockBlockEntity dock, Set<BlockPos> seen) {
        List<IItemHandler> out = new ArrayList<>();
        if (seen.add(dock.getBlockPos())) dock.getCapability(ForgeCapabilities.ITEM_HANDLER).ifPresent(out::add);
        for (Direction d : Direction.values()) {
            BlockPos q = dock.getBlockPos().relative(d);
            BlockEntity be = dock.getLevel().getBlockEntity(q);
            if (be == null || be instanceof DroneDockBlockEntity || !seen.add(q)) continue;
            be.getCapability(ForgeCapabilities.ITEM_HANDLER, d.getOpposite()).ifPresent(out::add);
        }
        return out;
    }

    public static CompoundTag view(ServerPlayer p) {
        CompoundTag t = new CompoundTag();
        AiTerminalBlockEntity term = terminal(p);
        if (term == null) return t;
        DataNetwork.Cluster c = DataNetwork.scan(term.getLevel(), term.getBlockPos());
        t.putString("Net", term.networkName());
        t.putBoolean("Mine", term.allows(p));
        t.putInt("Draw", c.feDraw());
        t.putInt("Temp", Math.round(c.maxTemp()));
        t.putInt("Docks", c.docks().size());
        long gen = 0;
        ListTag list = new ListTag();
        for (PlantScanner.Found f : plants(term)) {
            gen += Math.round(f.plant().plantOutput());
            if (list.size() >= PLANTS) continue;
            CompoundTag x = new CompoundTag();
            x.putLong("Pos", f.pos().asLong());
            x.putString("Name", Component.Serializer.toJson(f.name()));
            x.putInt("Out", Math.round(f.plant().plantOutput()));
            x.putBoolean("On", f.plant().plantRunning());
            x.putBoolean("Can", term.controls(f));
            list.add(x);
        }
        t.putLong("Gen", gen);
        t.put("Plants", list);
        Map<Item, Integer> stock = new LinkedHashMap<>();
        Set<BlockPos> seen = new HashSet<>();
        for (DroneDockBlockEntity dock : c.docks()) for (IItemHandler h : stores(dock, seen)) for (int i = 0; i < h.getSlots(); i++) {
            ItemStack s = h.getStackInSlot(i);
            if (!s.isEmpty() && !s.hasTag()) stock.merge(s.getItem(), s.getCount(), Integer::sum);
        }
        ListTag items = new ListTag();
        stock.entrySet().stream().sorted(Map.Entry.<Item, Integer>comparingByValue().reversed()).limit(ITEMS).forEach(e -> {
            CompoundTag x = new CompoundTag();
            x.putString("Id", BuiltInRegistries.ITEM.getKey(e.getKey()).toString());
            x.putInt("N", e.getValue());
            items.add(x);
        });
        t.put("Items", items);
        return t;
    }

    /** Aba Metas: o plano, o que vai acabar e o que a IA da base lembra. */
    public static CompoundTag plan(ServerPlayer p) {
        CompoundTag t = new CompoundTag();
        AiTerminalBlockEntity term = terminal(p);
        if (term == null) return t;
        int v = term.effectiveVersion().ordinal();
        t.putInt("Version", v);
        if (term.goal() != null) t.put("Goal", term.goal().save());
        ListTag soon = new ListTag(), past = new ListTag();
        if (v >= 4) term.forecast().all().stream().limit(4).forEach(s -> soon.add(net.minecraft.nbt.StringTag.valueOf(Component.Serializer.toJson(s.text()))));
        if (v >= com.modtek.ai.AiPast.VERSION) for (Component c : com.modtek.ai.AiPast.tell(com.modtek.ai.AiMemorySavedData.get(p.server).past(term.networkName()), com.modtek.ai.AiPast.day(term.getLevel())))
            past.add(net.minecraft.nbt.StringTag.valueOf(Component.Serializer.toJson(c)));
        t.put("Soon", soon);
        t.put("Past", past);
        return t;
    }

    /** Comeca uma meta de geracao pelo painel; 0 desiste da atual. */
    public static void goal(ServerPlayer p, long fe, java.util.function.Consumer<Component> say) {
        AiTerminalBlockEntity t = terminal(p);
        if (t == null || !t.allows(p) || t.effectiveVersion().ordinal() < com.modtek.ai.AiGoals.VERSION) {
            say.accept(Component.translatable(t == null ? "ai.modtek.base.no_signal" : !t.allows(p) ? "ai.modtek.base.denied" : "ai.modtek.goal.version"));
            return;
        }
        if (fe <= 0) {
            say.accept(Component.translatable(t.goal() == null ? "ai.modtek.goal.none" : "ai.modtek.goal.dropped"));
            t.dropGoal();
            return;
        }
        t.setGoal(new com.modtek.ai.AiGoals.Ask(com.modtek.ai.AiGoals.Type.POWER, fe, ""), p);
        say.accept(t.goal() == null ? Component.translatable("ai.modtek.goal.already") : Component.translatable("ai.modtek.goal.set", t.goal().ask.title(), t.goal().steps.size(), t.goal().next().text()));
    }

    /** Liga ou desliga uma usina da base. */
    public static boolean toggle(ServerPlayer p, long pos) {
        AiTerminalBlockEntity t = terminal(p);
        if (t == null || !t.allows(p)) return false;
        for (PlantScanner.Found f : plants(t)) if (f.pos().asLong() == pos && t.controls(f)) {
            f.plant().plantSetRunning(!f.plant().plantRunning());
            return true;
        }
        return false;
    }

    /** Tira do estoque e manda um drone. Devolve a chave do aviso, ou null se ja esta a caminho. */
    @Nullable
    public static String fetch(ServerPlayer p, String id, int count) {
        AiTerminalBlockEntity t = terminal(p);
        if (t == null) return "no_signal";
        if (!t.allows(p)) return "denied";
        ResourceLocation key = ResourceLocation.tryParse(id);
        Item item = key == null ? Items.AIR : BuiltInRegistries.ITEM.get(key);
        if (item == Items.AIR) return "gone";
        List<DroneDockBlockEntity> docks = DataNetwork.scan(t.getLevel(), t.getBlockPos()).docks();
        if (docks.isEmpty()) return "no_dock";
        DroneDockBlockEntity power = docks.stream().filter(d -> d.energy().getEnergyStored() >= DELIVERY_FE).findFirst().orElse(null);
        if (power == null) return "dock_power";
        int left = Math.max(1, Math.min(count, item.getMaxStackSize(new ItemStack(item)))), want = left;
        Set<BlockPos> seen = new HashSet<>();
        for (DroneDockBlockEntity dock : docks) for (IItemHandler h : stores(dock, seen)) for (int i = 0; i < h.getSlots() && left > 0; i++) {
            ItemStack s = h.getStackInSlot(i);
            if (s.is(item) && !s.hasTag()) left -= h.extractItem(i, left, false).getCount();
        }
        if (left == want) return "gone";
        power.energy().consume(DELIVERY_FE);
        MarketData.get(p.server).send(p.getUUID(), new ItemStack(item, want - left));
        return null;
    }
}
