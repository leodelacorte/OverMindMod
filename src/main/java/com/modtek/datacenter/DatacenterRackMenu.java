package com.modtek.datacenter;

import static com.modtek.datacenter.DatacenterRackBlockEntity.*;

import com.modtek.core.ModBlocks;
import com.modtek.core.ModMenus;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.items.SlotItemHandler;

/** Tela do Rack: as 11 baias filtradas (como o rack de verdade, de cima para baixo) + telemetria. */
public class DatacenterRackMenu extends HardwareMenu {
    /** Posicao de cada slot (x, y) na tela. */
    public static final int[][] POS = {
            {14, 24},                                   // placa-mae
            {40, 24}, {58, 24},                         // CPUs
            {14, 50}, {32, 50}, {50, 50}, {68, 50},     // RAMs
            {14, 76}, {32, 76},                         // GPUs
            {58, 76}, {76, 76}};                        // discos
    public static final int INV_X = 23, INV_Y = 118;

    private final ContainerLevelAccess access;
    private final ContainerData data;

    public DatacenterRackMenu(int id, Inventory inv, FriendlyByteBuf buf) {
        this(id, inv, clientBe(inv, buf), new SimpleContainerData(DATA_COUNT));
    }

    public DatacenterRackMenu(int id, Inventory inv, DatacenterRackBlockEntity be, ContainerData data) {
        super(ModMenus.DATACENTER_RACK.get(), id);
        this.data = data;
        this.access = be.getLevel() != null ? ContainerLevelAccess.create(be.getLevel(), be.getBlockPos()) : ContainerLevelAccess.NULL;
        for (int i = 0; i < SLOTS; i++) addSlot(new SlotItemHandler(be.items(), i, POS[i][0], POS[i][1]));
        addPlayerInventory(inv, INV_X, INV_Y);
        addDataSlots(data);
    }

    private static DatacenterRackBlockEntity clientBe(Inventory inv, FriendlyByteBuf buf) {
        if (inv.player.level().getBlockEntity(buf.readBlockPos()) instanceof DatacenterRackBlockEntity be) return be;
        throw new IllegalStateException("Rack nao encontrado no cliente");
    }

    private int u16(int i) { return data.get(i) & 0xFFFF; }
    public int energy() { return u16(0) | (u16(1) << 16); }
    public float temperature() { return (short) data.get(2) / 10f; }
    public int draw() { return data.get(3); }
    public boolean running() { return (data.get(4) & 1) != 0; }
    public boolean overheated() { return (data.get(4) & 2) != 0; }
    public boolean training() { return (data.get(4) & 4) != 0; }
    public boolean hasMinimum() { return (data.get(4) & 8) != 0; }
    public int coolers() { return data.get(5); }
    public int ram() { return data.get(6); }
    public int vram() { return data.get(7); }
    public long storage() { return u16(8) | ((long) u16(9) << 16); }
    public int cpu() { return data.get(10); }
    public int rawDraw() { return data.get(11); }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return quickMoveHardware(index, SLOTS, DatacenterRackBlockEntity::slotType);
    }

    @Override
    public boolean stillValid(Player player) {
        return stillValid(access, player, ModBlocks.DATACENTER_RACK.get());
    }
}
