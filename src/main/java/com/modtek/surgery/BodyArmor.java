package com.modtek.surgery;

import com.modtek.ModTek;
import com.modtek.core.ModNetwork;
import com.modtek.sovereign.energy.ForgedMetal;
import com.modtek.sovereign.energy.MetalReserve;
import com.modtek.sovereign.item.SovereignArmorItem;
import com.modtek.sovereign.registry.ModItems;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingEquipmentChangeEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;

/**
 * O corpo robotico nao veste armadura: ele E a maquina. Metal liquido, voo, armas e protecao ficam em 4 pecas internas
 * (cabeca, peito, pernas, pes) guardadas no jogador, fora dos espacos de armadura. Todo o sistema Soberano pergunta a
 * {@link #part} qual peca vale: a interna, para quem e robo; a vestida, para quem usa a armadura Soberano de verdade.
 */
@Mod.EventBusSubscriber(modid = ModTek.MOD_ID)
public final class BodyArmor {
    private static final String TAG_PART = "ModTekBodyPart";
    /** A armadura do corpo humano, guardada enquanto a mente esta no corpo robotico. */
    static final String KEY_HUMAN = "ModTekHumanArmor";
    /** As pecas internas (metal, injecao, avarias): sair e entrar de novo nao recarrega nada. */
    static final String KEY_BODY = "ModTekBodyArmor";

    /** Na ordem de {@link EquipmentSlot#getIndex()}. */
    private static final EquipmentSlot[] SLOTS = {EquipmentSlot.FEET, EquipmentSlot.LEGS, EquipmentSlot.CHEST, EquipmentSlot.HEAD};

    private static final Map<Player, ItemStack[]> LIVE = Collections.synchronizedMap(new WeakHashMap<>());
    /** So no cliente: as pecas internas de cada robo a vista, enviadas pelo servidor. */
    private static final Map<UUID, ItemStack[]> SEEN = new ConcurrentHashMap<>();
    private static final Map<UUID, CompoundTag> SENT = new ConcurrentHashMap<>();

    private BodyArmor() {}

    // ------------------------------------------------------------------ qual peca vale
    /** Este jogador e um corpo robotico? */
    public static boolean isBody(Player p) {
        return p.level().isClientSide ? SEEN.containsKey(p.getUUID()) : PlayerBodyState.isSynthetic(p);
    }

    /** A peca que vale para voo, metal e armas: a interna do corpo robotico ou a que esta vestida. */
    public static ItemStack part(LivingEntity e, EquipmentSlot s) {
        if (e instanceof Player p && s.isArmor()) {
            if (!p.level().isClientSide) {
                if (PlayerBodyState.isSynthetic(p)) return live(p)[s.getIndex()];
            } else {
                ItemStack[] a = SEEN.get(p.getUUID());
                if (a != null) return a[s.getIndex()];
            }
        }
        return e.getItemBySlot(s);
    }

    public static Iterable<ItemStack> parts(LivingEntity e) {
        return e instanceof Player p && isBody(p) ? List.of(part(p, SLOTS[0]), part(p, SLOTS[1]), part(p, SLOTS[2]), part(p, SLOTS[3])) : e.getArmorSlots();
    }

    /** As pecas do servidor usam os mesmos dados salvos no jogador: gastar metal ja fica gravado. */
    private static ItemStack[] live(Player p) {
        CompoundTag pd = p.getPersistentData();
        if (!pd.contains(KEY_BODY)) pd.put(KEY_BODY, new CompoundTag());
        CompoundTag body = pd.getCompound(KEY_BODY);
        ItemStack[] a = LIVE.computeIfAbsent(p, k -> new ItemStack[4]);
        for (EquipmentSlot s : SLOTS) {
            if (!body.contains(s.getName())) body.put(s.getName(), new CompoundTag());
            CompoundTag one = body.getCompound(s.getName());
            if (!one.contains("tag", Tag.TAG_COMPOUND)) one.put("tag", new CompoundTag());
            CompoundTag tag = one.getCompound("tag");
            int i = s.getIndex();
            if (a[i] != null && a[i].getTag() == tag) continue;
            tag.putBoolean(TAG_PART, true);
            tag.remove(SovereignArmorItem.TAG_HIDDEN);                                  // "esconder a armadura" nao existe para um corpo
            tag.remove(SovereignArmorItem.TAG_MASK_OPEN);
            a[i] = stack(s, tag);
        }
        return a;
    }

    private static ItemStack stack(EquipmentSlot s, CompoundTag tag) {
        ItemStack st = new ItemStack(switch (s) {
            case HEAD -> ModItems.SOVEREIGN_HOOD.get();
            case CHEST -> ModItems.SOVEREIGN_CHESTPLATE.get();
            case LEGS -> ModItems.SOVEREIGN_LEGGINGS.get();
            default -> ModItems.SOVEREIGN_BOOTS.get();
        });
        st.setTag(tag);
        return st;
    }

    /** O peito de um corpo fora do jogador, ligado aos dados dele: gastar metal ja fica gravado. */
    public static ItemStack chestOf(CompoundTag body) {
        String k = EquipmentSlot.CHEST.getName();
        if (!body.contains(k)) body.put(k, new CompoundTag());
        CompoundTag one = body.getCompound(k);
        if (!one.contains("tag", Tag.TAG_COMPOUND)) one.put("tag", new CompoundTag());
        CompoundTag tag = one.getCompound("tag");
        tag.putBoolean(TAG_PART, true);
        return stack(EquipmentSlot.CHEST, tag);
    }

    public static boolean isPart(ItemStack stack) {
        return stack.getItem() instanceof SovereignArmorItem && stack.getTag() != null && stack.getTag().getBoolean(TAG_PART);
    }

    /** Peca vestida de um mundo antigo, ainda por recolher: nao pode sumir antes de {@link #ensure} guardar o metal dela. */
    public static boolean inPlace(ItemStack stack, Player p) {
        return PlayerBodyState.isSynthetic(p) && stack.getItem() instanceof SovereignArmorItem a && p.getItemBySlot(a.getType().getSlot()) == stack;
    }

    // ------------------------------------------------------------------ entrar e sair
    /** A armadura que o corpo humano vestia fica guardada com ele. */
    public static void wear(Player p) {
        CompoundTag pd = p.getPersistentData();
        ensure(p);
        if (pd.contains(KEY_HUMAN)) return;
        CompoundTag human = new CompoundTag();
        for (EquipmentSlot s : SLOTS) {
            ItemStack worn = p.getItemBySlot(s);
            if (worn.isEmpty()) continue;
            human.put(s.getName(), worn.save(new CompoundTag()));
            p.setItemSlot(s, ItemStack.EMPTY);
        }
        pd.put(KEY_HUMAN, human);
    }

    /** Volta ao humano: a armadura dele volta ao lugar, e a que o robo vestia vai para o inventario. */
    public static void remove(Player p) {
        ensure(p);
        stopFlying(p);
        CompoundTag pd = p.getPersistentData(), human = pd.getCompound(KEY_HUMAN);
        pd.remove(KEY_HUMAN);
        for (EquipmentSlot s : SLOTS) {
            if (!human.contains(s.getName())) continue;
            ItemStack worn = p.getItemBySlot(s);
            p.setItemSlot(s, ItemStack.of(human.getCompound(s.getName())));
            if (!worn.isEmpty()) give(p, worn);
        }
    }

    /** Mundo antigo, em que o corpo vestia a armadura: as pecas saem dos espacos e o metal delas fica no corpo. */
    public static void ensure(Player p) {
        CompoundTag pd = p.getPersistentData();
        for (EquipmentSlot s : SLOTS) {
            ItemStack worn = p.getItemBySlot(s);
            if (!isPart(worn)) continue;
            CompoundTag body = pd.getCompound(KEY_BODY);
            body.put(s.getName(), worn.save(new CompoundTag()));
            pd.put(KEY_BODY, body);
            p.setItemSlot(s, ItemStack.EMPTY);
        }
    }

    private static void give(Player p, ItemStack stack) {
        if (!p.getInventory().add(stack)) p.drop(stack, false);
    }

    private static void stopFlying(Player p) {
        if (p.isCreative() || p.isSpectator() || !p.getAbilities().mayfly) return;
        p.getAbilities().mayfly = false;
        p.getAbilities().flying = false;
        p.onUpdateAbilities();
    }

    /** Repoe metal liquido com o lingote da liga. Devolve quanto por cento ficou, ou -1 se o item nao serve ou ja esta cheio. */
    public static int refill(Player p, ItemStack held) {
        ItemStack chest = part(p, EquipmentSlot.CHEST);
        ForgedMetal.Melt melt = ForgedMetal.melt(held.getItem());
        if (!isPart(chest) || melt == null || melt.metal() != ForgedMetal.of(chest).refill() || MetalReserve.get(chest) >= MetalReserve.MAX) return -1;
        MetalReserve.set(chest, MetalReserve.get(chest) + melt.units());
        if (!p.getAbilities().instabuild) held.shrink(1);
        return Math.round(MetalReserve.get(chest) / MetalReserve.MAX * 100f);
    }

    // ------------------------------------------------------------------ quem esta a vista precisa saber do metal e das armas
    private static CompoundTag state(Player p) {
        if (!PlayerBodyState.isSynthetic(p)) return new CompoundTag();
        live(p);
        return p.getPersistentData().getCompound(KEY_BODY).copy();
    }

    /** Manda se algo mudou. */
    public static void tickSync(ServerPlayer p) {
        CompoundTag now = state(p);
        if (now.equals(SENT.getOrDefault(p.getUUID(), new CompoundTag()))) return;
        sync(p);
    }

    static void sync(ServerPlayer p) {
        CompoundTag now = state(p);
        SENT.put(p.getUUID(), now);
        ModNetwork.CHANNEL.send(net.minecraftforge.network.PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> p), new ModNetwork.BodyPartsPacket(p.getUUID(), now));
    }

    static void syncTo(Player target, ServerPlayer viewer) {
        ModNetwork.sendTo(viewer, new ModNetwork.BodyPartsPacket(target.getUUID(), state(target)));
    }

    /** Cliente: chegou o estado do corpo de alguem. Vazio = nao e robo. */
    public static void receive(UUID id, CompoundTag body) {
        if (body.isEmpty()) {
            SEEN.remove(id);
            return;
        }
        ItemStack[] a = new ItemStack[4];
        for (EquipmentSlot s : SLOTS) a[s.getIndex()] = stack(s, body.getCompound(s.getName()).getCompound("tag"));
        SEEN.put(id, a);
    }

    /** Cliente: saiu do mundo. */
    public static void forget() { SEEN.clear(); }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent e) { SENT.remove(e.getEntity().getUUID()); }

    /** Mundo antigo: antes de a peca vestida sumir com a morte, guarda o estado dela. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onDeath(LivingDeathEvent e) {
        if (e.getEntity() instanceof Player p && !p.level().isClientSide && PlayerBodyState.isSynthetic(p)) ensure(p);
    }

    /** Tirou o peitoral Soberano: o voo vai junto (antes ficava para sempre). O corpo robotico voa sem armadura. */
    @SubscribeEvent
    public static void onEquipment(LivingEquipmentChangeEvent e) {
        if (e.getSlot() == EquipmentSlot.CHEST && e.getEntity() instanceof Player p && !PlayerBodyState.isSynthetic(p)
                && e.getFrom().getItem() instanceof SovereignArmorItem && !(e.getTo().getItem() instanceof SovereignArmorItem)) stopFlying(p);
    }
}
