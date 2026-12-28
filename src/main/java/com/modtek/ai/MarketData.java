package com.modtek.ai;

import com.modtek.ModTek;
import com.modtek.core.ModEntities;
import com.modtek.core.ModNetwork;
import com.modtek.robotics.AiDroneEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.items.ItemHandlerHelper;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * tek://mercado e tek://correio. O anuncio guarda o item na hora (ninguem vende o que nao tem) e a troca e item por item.
 * Compra e pagamento viram encomenda: ficam salvas aqui ate um drone entregar na mao do jogador, entao nada se perde se
 * o drone sumir, o servidor cair ou o jogador estiver fora.
 */
@Mod.EventBusSubscriber(modid = ModTek.MOD_ID)
public final class MarketData extends SavedData {
    private static final String NAME = "modtek_market";
    public static final int PER_PLAYER = 8, MAX_OFFERS = 200, MAX_MAIL = 20, MAX_TAG = 4_096;

    public record Offer(int id, UUID seller, String name, ItemStack item, ItemStack price) {
        public void write(FriendlyByteBuf b) {
            b.writeVarInt(id);
            b.writeUUID(seller);
            b.writeUtf(name);
            b.writeItem(item);
            b.writeItem(price);
        }

        public static Offer read(FriendlyByteBuf b) {
            return new Offer(b.readVarInt(), b.readUUID(), b.readUtf(), b.readItem(), b.readItem());
        }
    }

    private final List<Offer> offers = new ArrayList<>();
    private final Map<UUID, List<ItemStack>> parcels = new LinkedHashMap<>();
    private final Map<UUID, List<String>> mail = new LinkedHashMap<>();
    /** Quem ja entrou no mundo: so para eles da para escrever. */
    private final Map<UUID, String> names = new LinkedHashMap<>();
    private int nextId = 1;
    /** Drone a caminho de cada jogador (so na memoria: se ele sumir, sai outro). */
    private final Map<UUID, AiDroneEntity> couriers = new HashMap<>();

    public static MarketData get(MinecraftServer s) {
        return s.overworld().getDataStorage().computeIfAbsent(MarketData::load, MarketData::new, NAME);
    }

    // ------------------------------------------------------------------ loja
    /** Anuncia o que esta na mao principal pelo que esta na outra mao (que so serve de amostra do preco). Devolve a chave da mensagem. */
    public String sell(ServerPlayer p) {
        ItemStack item = p.getMainHandItem(), price = p.getOffhandItem();
        if (item.isEmpty() || price.isEmpty()) return "hands";
        if (offers.size() >= MAX_OFFERS || offers.stream().filter(o -> o.seller.equals(p.getUUID())).count() >= PER_PLAYER) return "full";
        if (big(item) || big(price)) return "big";
        offers.add(new Offer(nextId++, p.getUUID(), p.getGameProfile().getName(), item.copy(), price.copy()));
        p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        setDirty();
        return "listed";
    }

    /** Item com muito dado dentro (caixa cheia de livros) pesaria na rede de todo mundo. */
    private static boolean big(ItemStack s) {
        return s.hasTag() && s.getTag().toString().length() > MAX_TAG;
    }

    public String buy(ServerPlayer p, int id) {
        Offer o = find(id);
        if (o == null) return "gone";
        if (o.seller.equals(p.getUUID())) {
            offers.remove(o);
            ItemHandlerHelper.giveItemToPlayer(p, o.item.copy());
            setDirty();
            return "canceled";
        }
        if (!pay(p, o.price)) return "poor";
        offers.remove(o);
        send(p.getUUID(), o.item);
        send(o.seller, o.price);
        note(p.getServer(), o.seller, Component.translatable("market.modtek.sold", o.item.getHoverName(), p.getGameProfile().getName()));
        return "bought";
    }

    private Offer find(int id) {
        for (Offer o : offers) if (o.id == id) return o;
        return null;
    }

    /** Tira o preco do inventario, tudo ou nada. */
    private static boolean pay(ServerPlayer p, ItemStack price) {
        Inventory inv = p.getInventory();
        int have = 0;
        for (int i = 0; i < inv.items.size(); i++) if (ItemStack.isSameItemSameTags(inv.items.get(i), price)) have += inv.items.get(i).getCount();
        if (have < price.getCount()) return false;
        int left = price.getCount();
        for (int i = 0; i < inv.items.size() && left > 0; i++) {
            ItemStack s = inv.items.get(i);
            if (!ItemStack.isSameItemSameTags(s, price)) continue;
            int n = Math.min(left, s.getCount());
            s.shrink(n);
            left -= n;
        }
        inv.setChanged();
        return true;
    }

    public List<Offer> offers() { return List.copyOf(offers); }

    // ------------------------------------------------------------------ correio
    /** {@code "Nome: texto"} ou {@code "Nome texto"}. */
    public String write(ServerPlayer from, String raw) {
        String s = NetworkSecurity.sanitizeMessage(raw);
        int cut = s.indexOf(' ');
        if (cut < 1) return "mail_help";
        String name = s.substring(0, cut).replaceAll("[:,]$", ""), text = s.substring(cut + 1).trim();
        if (text.isEmpty()) return "mail_help";
        for (Map.Entry<UUID, String> e : names.entrySet()) {
            if (!e.getValue().equalsIgnoreCase(name)) continue;
            List<String> box = mail.computeIfAbsent(e.getKey(), k -> new ArrayList<>());
            box.add(from.getGameProfile().getName() + ": " + text);
            while (box.size() > MAX_MAIL) box.remove(0);
            setDirty();
            note(from.getServer(), e.getKey(), Component.translatable("market.modtek.new_mail", from.getGameProfile().getName(), text));
            return "mail_sent";
        }
        return "mail_unknown";
    }

    private static void note(MinecraftServer server, UUID to, Component msg) {
        ServerPlayer p = server.getPlayerList().getPlayer(to);
        if (p == null) return;
        p.sendSystemMessage(msg.copy().withStyle(ChatFormatting.AQUA));
        com.modtek.core.ModSounds.play(p.level(), p.blockPosition(), "gui.open", 0.4f, 1.4f);
    }

    public ModNetwork.MarketPacket view(ServerPlayer p) {
        return new ModNetwork.MarketPacket(offers(), List.copyOf(mail.getOrDefault(p.getUUID(), List.of())), List.copyOf(names.values()), waiting(p.getUUID()));
    }

    // ------------------------------------------------------------------ encomendas
    public void send(UUID to, ItemStack s) {
        if (s.isEmpty()) return;
        parcels.computeIfAbsent(to, k -> new ArrayList<>()).add(s.copy());
        setDirty();
    }

    public int waiting(UUID p) { return parcels.getOrDefault(p, List.of()).size(); }

    /** O drone chegou: entrega tudo que espera por este jogador. */
    public void deliver(ServerPlayer p) {
        couriers.remove(p.getUUID());
        List<ItemStack> list = parcels.remove(p.getUUID());
        if (list == null) return;
        setDirty();
        for (ItemStack s : list) ItemHandlerHelper.giveItemToPlayer(p, s);
        p.displayClientMessage(Component.translatable("market.modtek.delivered", list.size()).withStyle(ChatFormatting.GREEN), true);
        com.modtek.core.ModSounds.play(p.level(), p.blockPosition(), "mechanical_arm.drop", 0.6f, 1.1f);
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ServerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || e.getServer().getTickCount() % 20 != 0) return;
        get(e.getServer()).dispatch(e.getServer());
    }

    /** Um drone por jogador com encomenda. */
    private void dispatch(MinecraftServer server) {
        for (Iterator<AiDroneEntity> it = couriers.values().iterator(); it.hasNext(); ) if (!it.next().isAlive()) it.remove();
        for (UUID id : List.copyOf(parcels.keySet())) {
            ServerPlayer p = server.getPlayerList().getPlayer(id);
            if (p == null || !p.isAlive() || p.isSpectator() || couriers.containsKey(id)) continue;
            AiDroneEntity d = ModEntities.AI_DRONE.get().create(p.serverLevel());
            if (d == null) continue;
            double a = p.getRandom().nextDouble() * Math.PI * 2;
            d.setPos(p.getX() + Math.cos(a) * 20, p.getY() + 14, p.getZ() + Math.sin(a) * 20);
            d.courier(id, parcels.get(id).get(0));
            if (p.serverLevel().addFreshEntity(d)) couriers.put(id, d);
        }
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        MarketData d = get(p.getServer());
        if (!p.getGameProfile().getName().equals(d.names.put(p.getUUID(), p.getGameProfile().getName()))) d.setDirty();
    }

    /** Para testes: conhece o jogador sem ele ter entrado pela rede. */
    public void know(ServerPlayer p) { names.put(p.getUUID(), p.getGameProfile().getName()); }

    // ------------------------------------------------------------------ disco
    @Override
    public CompoundTag save(CompoundTag tag) {
        tag.putInt("Next", nextId);
        ListTag of = new ListTag();
        for (Offer o : offers) {
            CompoundTag t = new CompoundTag();
            t.putInt("Id", o.id);
            t.putUUID("Seller", o.seller);
            t.putString("Name", o.name);
            t.put("Item", o.item.save(new CompoundTag()));
            t.put("Price", o.price.save(new CompoundTag()));
            of.add(t);
        }
        tag.put("Offers", of);
        CompoundTag pt = new CompoundTag(), mt = new CompoundTag(), nt = new CompoundTag();
        parcels.forEach((k, v) -> {
            ListTag l = new ListTag();
            v.forEach(s -> l.add(s.save(new CompoundTag())));
            pt.put(k.toString(), l);
        });
        mail.forEach((k, v) -> {
            ListTag l = new ListTag();
            v.forEach(s -> l.add(StringTag.valueOf(s)));
            mt.put(k.toString(), l);
        });
        names.forEach((k, v) -> nt.putString(k.toString(), v));
        tag.put("Parcels", pt);
        tag.put("Mail", mt);
        tag.put("Names", nt);
        return tag;
    }

    public static MarketData load(CompoundTag tag) {
        MarketData d = new MarketData();
        d.nextId = Math.max(1, tag.getInt("Next"));
        for (Tag raw : tag.getList("Offers", Tag.TAG_COMPOUND)) {
            CompoundTag t = (CompoundTag) raw;
            ItemStack item = ItemStack.of(t.getCompound("Item")), price = ItemStack.of(t.getCompound("Price"));
            if (item.isEmpty()) continue;                                                        // mod do item foi removido
            if (price.isEmpty()) d.send(t.getUUID("Seller"), item);
            else d.offers.add(new Offer(t.getInt("Id"), t.getUUID("Seller"), t.getString("Name"), item, price));
        }
        CompoundTag pt = tag.getCompound("Parcels"), mt = tag.getCompound("Mail"), nt = tag.getCompound("Names");
        for (String k : pt.getAllKeys()) for (Tag raw : pt.getList(k, Tag.TAG_COMPOUND)) d.send(UUID.fromString(k), ItemStack.of((CompoundTag) raw));
        for (String k : mt.getAllKeys()) {
            List<String> l = new ArrayList<>();
            for (Tag raw : mt.getList(k, Tag.TAG_STRING)) l.add(raw.getAsString());
            d.mail.put(UUID.fromString(k), l);
        }
        for (String k : nt.getAllKeys()) d.names.put(UUID.fromString(k), nt.getString(k));
        return d;
    }
}
