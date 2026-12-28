package com.modtek.powers.echo;

import com.modtek.ModTek;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerContainerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.*;

/**
 * Grava no Disco de Cristal: quadros (posicao/direcao a cada 4 ticks), recipientes (diferenca do inventario ao abrir e
 * fechar, como o Disco de Rotina), blocos quebrados e colocados. Para sozinho em 30 s.
 */
@Mod.EventBusSubscriber(modid = ModTek.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class EchoRecorder {
    private static final Map<UUID, BlockPos> LAST = new HashMap<>(), OPEN = new HashMap<>();
    private static final Map<UUID, Map<Item, Integer>> SNAP = new HashMap<>();

    private EchoRecorder() {}

    static ItemStack disc(Player p) {
        Inventory inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) if (EchoDiscItem.recording(inv.getItem(i))) return inv.getItem(i);
        return ItemStack.EMPTY;
    }

    private static void add(ItemStack disc, EchoRecording.Type type, BlockPos pos, Item item, int count) {
        EchoRecording r = EchoDiscItem.recordingOf(disc);
        r.actions.add(new EchoRecording.Action(Math.max(0, r.frames.size() - 1), type, pos.immutable(), item, count));
        EchoDiscItem.store(disc, r);
    }

    @SubscribeEvent
    public static void onTick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.player instanceof ServerPlayer p) || p.tickCount % EchoRecording.STEP != 0) return;
        ItemStack d = disc(p);
        if (d.isEmpty()) return;
        EchoRecording r = EchoDiscItem.recordingOf(d);
        if (r.frames.size() >= EchoRecording.MAX_FRAMES) {
            d.getTag().putBoolean("Rec", false);
            p.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.modtek.echo.full"), true);
            return;
        }
        r.frames.add(new EchoRecording.Frame((float) p.getX(), (float) p.getY(), (float) p.getZ(), p.getYRot()));
        EchoDiscItem.store(d, r);
    }

    private static Map<Item, Integer> counts(Player p) {
        Map<Item, Integer> m = new HashMap<>();
        for (ItemStack s : p.getInventory().items) if (!s.isEmpty() && !(s.getItem() instanceof EchoDiscItem)) m.merge(s.getItem(), s.getCount(), Integer::sum);
        ItemStack c = p.containerMenu.getCarried();
        if (!c.isEmpty()) m.merge(c.getItem(), c.getCount(), Integer::sum);
        return m;
    }

    @SubscribeEvent
    public static void onClick(PlayerInteractEvent.RightClickBlock e) {
        if (e.getEntity() instanceof ServerPlayer p && !disc(p).isEmpty()) {
            BlockEntity be = p.level().getBlockEntity(e.getPos());
            if (be != null && be.getCapability(ForgeCapabilities.ITEM_HANDLER).isPresent()) LAST.put(p.getUUID(), e.getPos().immutable());
        }
    }

    @SubscribeEvent
    public static void onOpen(PlayerContainerEvent.Open e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || disc(p).isEmpty()) return;
        BlockPos pos = LAST.remove(p.getUUID());
        if (pos == null) return;
        OPEN.put(p.getUUID(), pos);
        SNAP.put(p.getUUID(), counts(p));
    }

    @SubscribeEvent
    public static void onClose(PlayerContainerEvent.Close e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        BlockPos pos = OPEN.remove(p.getUUID());
        Map<Item, Integer> before = SNAP.remove(p.getUUID());
        ItemStack d = disc(p);
        if (pos == null || before == null || d.isEmpty()) return;
        Map<Item, Integer> after = counts(p);
        Set<Item> all = new LinkedHashSet<>(before.keySet());
        all.addAll(after.keySet());
        for (Item it : all) {
            int delta = after.getOrDefault(it, 0) - before.getOrDefault(it, 0);
            if (delta < 0) add(d, EchoRecording.Type.PUT, pos, it, -delta);
        }
        for (Item it : all) {
            int delta = after.getOrDefault(it, 0) - before.getOrDefault(it, 0);
            if (delta > 0) add(d, EchoRecording.Type.TAKE, pos, it, delta);
        }
    }

    @SubscribeEvent
    public static void onBreak(BlockEvent.BreakEvent e) {
        if (e.getPlayer() instanceof ServerPlayer p && !disc(p).isEmpty()) add(disc(p), EchoRecording.Type.BREAK, e.getPos(), e.getState().getBlock().asItem(), 1);
    }

    @SubscribeEvent
    public static void onPlace(BlockEvent.EntityPlaceEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && !disc(p).isEmpty()) add(disc(p), EchoRecording.Type.PLACE, e.getPos(), e.getPlacedBlock().getBlock().asItem(), 1);
    }
}
