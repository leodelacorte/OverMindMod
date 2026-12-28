package com.modtek.datacenter;

import javax.annotation.Nullable;

import com.modtek.core.ModBlocks;
import com.modtek.core.ModMenus;
import com.modtek.core.ModNetwork;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.ItemStack;

/** Tela do Monitor (OS da IA): sem slots; o servidor manda o estado a cada 10 ticks pelo ModNetwork. */
public class PcMonitorMenu extends AbstractContainerMenu {
    private final ContainerLevelAccess access;
    @Nullable
    private final PcMonitorBlockEntity monitor;
    @Nullable
    private final Player player;
    public final BlockPos pos;
    private int timer;
    /** O jogador esta na pagina do mercado ou do correio. */
    private boolean market;

    public PcMonitorMenu(int id, Inventory inv, FriendlyByteBuf buf) {
        super(ModMenus.PC_MONITOR.get(), id);
        this.pos = buf.readBlockPos();
        this.monitor = null;
        this.player = null;
        this.access = ContainerLevelAccess.NULL;
    }

    public PcMonitorMenu(int id, PcMonitorBlockEntity monitor, Player player) {
        super(ModMenus.PC_MONITOR.get(), id);
        this.monitor = monitor;
        this.player = player;
        this.pos = monitor.getBlockPos();
        this.access = monitor.getLevel() != null ? ContainerLevelAccess.create(monitor.getLevel(), pos) : ContainerLevelAccess.NULL;
    }

    @Override
    public void broadcastChanges() {
        super.broadcastChanges();
        if (monitor != null && player instanceof ServerPlayer sp && monitor.getLevel() instanceof ServerLevel sl && timer-- <= 0) {
            timer = 10;
            ModNetwork.sendTo(sp, new ModNetwork.OsStatePacket(monitor.buildState(sl)));
            if (market) ModNetwork.sendTo(sp, com.modtek.ai.MarketData.get(sl.getServer()).view(sp));
        }
    }

    public void handleAction(ServerPlayer sp, int action, long arg, String text) {
        if (monitor != null && stillValid(sp)) {
            if (action == 7) market = arg == 1;
            else monitor.handleAction(sp, action, arg, text);
            timer = 0;
        }
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        return stillValid(access, player, ModBlocks.PC_MONITOR.get());
    }
}
