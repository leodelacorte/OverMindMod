package com.modtek.automation;

import com.modtek.ModTek;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.event.entity.player.PlayerContainerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.*;

/**
 * Grava a demonstracao no Disco de Rotina: guarda o ultimo recipiente clicado; ao abrir a tela tira uma foto do
 * inventario do jogador e, ao fechar, a diferenca vira passos (sumiu do inventario = "por"; apareceu = "pegar").
 * Funciona com qualquer bloco que tenha inventario (bau, funil, maquinas do mod).
 */
@Mod.EventBusSubscriber(modid = ModTek.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class RoutineRecorder {
    private static final Map<UUID, BlockPos> LAST_CLICK = new HashMap<>();
    private static final Map<UUID, BlockPos> OPEN_POS = new HashMap<>();
    private static final Map<UUID, Map<Item, Integer>> SNAPSHOT = new HashMap<>();

    private RoutineRecorder() {}

    private static ItemStack disc(Player p) {
        Inventory inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) if (RoutineDiscItem.recording(inv.getItem(i))) return inv.getItem(i);
        return ItemStack.EMPTY;
    }

    private static Map<Item, Integer> counts(Player p) {
        Map<Item, Integer> m = new HashMap<>();
        Inventory inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (!s.isEmpty() && !(s.getItem() instanceof RoutineDiscItem)) m.merge(s.getItem(), s.getCount(), Integer::sum);
        }
        ItemStack carried = p.containerMenu.getCarried();
        if (!carried.isEmpty()) m.merge(carried.getItem(), carried.getCount(), Integer::sum);
        return m;
    }

    @SubscribeEvent
    public static void onRightClick(PlayerInteractEvent.RightClickBlock e) {
        if (e.getEntity() instanceof ServerPlayer p && !disc(p).isEmpty()) {
            BlockEntity be = p.level().getBlockEntity(e.getPos());
            if (be != null && be.getCapability(ForgeCapabilities.ITEM_HANDLER).isPresent()) LAST_CLICK.put(p.getUUID(), e.getPos().immutable());
        }
    }

    @SubscribeEvent
    public static void onOpen(PlayerContainerEvent.Open e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || disc(p).isEmpty()) return;
        BlockPos pos = LAST_CLICK.remove(p.getUUID());
        if (pos == null || pos.distSqr(p.blockPosition()) > 64) return;
        OPEN_POS.put(p.getUUID(), pos);
        SNAPSHOT.put(p.getUUID(), counts(p));
    }

    @SubscribeEvent
    public static void onClose(PlayerContainerEvent.Close e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        BlockPos pos = OPEN_POS.remove(p.getUUID());
        Map<Item, Integer> before = SNAPSHOT.remove(p.getUUID());
        ItemStack disc = disc(p);
        if (pos == null || before == null || disc.isEmpty()) return;
        Map<Item, Integer> after = counts(p);
        Set<Item> all = new LinkedHashSet<>(before.keySet());
        all.addAll(after.keySet());
        List<RoutineDiscItem.Step> takes = new ArrayList<>(), puts = new ArrayList<>();
        for (Item it : all) {
            int d = after.getOrDefault(it, 0) - before.getOrDefault(it, 0);
            if (d > 0) takes.add(new RoutineDiscItem.Step(true, pos, it, d));
            else if (d < 0) puts.add(new RoutineDiscItem.Step(false, pos, it, -d));
        }
        for (var st : puts) record(p, disc, st);                 // primeiro o que foi colocado, depois o que foi tirado
        for (var st : takes) record(p, disc, st);
    }

    private static void record(ServerPlayer p, ItemStack disc, RoutineDiscItem.Step st) {
        boolean ok = RoutineDiscItem.addStep(disc, st);
        p.displayClientMessage(ok ? Component.translatable("message.modtek.routine.recorded").append(st.describe()).withStyle(ChatFormatting.AQUA)
                : Component.translatable("message.modtek.routine.full", RoutineDiscItem.MAX_STEPS).withStyle(ChatFormatting.RED), true);
    }
}
