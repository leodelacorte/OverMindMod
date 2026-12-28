package com.modtek.datacenter;

import static com.modtek.datacenter.PcCaseBlockEntity.*;

import com.modtek.core.ModMenus;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.items.SlotItemHandler;

/** Montagem do Gabinete: 8 baias filtradas na posicao de um gabinete de verdade + estado (energia, o que falta). */
public class PcCaseMenu extends HardwareMenu {
    public static final int[][] POS = {
            {30, 24},                // placa-mae
            {56, 24}, {74, 24},      // CPU, cooler
            {100, 24}, {118, 24},    // RAMs
            {56, 52},                // GPU
            {100, 52},               // disco
            {30, 52}};               // fonte ATX
    public static final int INV_X = 8, INV_Y = 96;

    private final ContainerLevelAccess access;
    private final ContainerData data;
    private final Block block;

    public PcCaseMenu(int id, Inventory inv, FriendlyByteBuf buf) {
        this(id, inv, clientBe(inv, buf), new SimpleContainerData(DATA_COUNT));
    }

    public PcCaseMenu(int id, Inventory inv, PcCaseBlockEntity be, ContainerData data) {
        super(ModMenus.PC_CASE.get(), id);
        this.data = data;
        this.block = be.getBlockState().getBlock();
        this.access = be.getLevel() != null ? ContainerLevelAccess.create(be.getLevel(), be.getBlockPos()) : ContainerLevelAccess.NULL;
        for (int i = 0; i < SLOTS; i++) addSlot(new SlotItemHandler(be.items(), i, POS[i][0], POS[i][1]));
        addPlayerInventory(inv, INV_X, INV_Y);
        addDataSlots(data);
    }

    private static PcCaseBlockEntity clientBe(Inventory inv, FriendlyByteBuf buf) {
        if (inv.player.level().getBlockEntity(buf.readBlockPos()) instanceof PcCaseBlockEntity be) return be;
        throw new IllegalStateException("Gabinete nao encontrado no cliente");
    }

    private int u16(int i) { return data.get(i) & 0xFFFF; }
    public int energy() { return u16(0) | (u16(1) << 16); }
    public int draw() { return data.get(2); }
    public boolean powered() { return (data.get(3) & 1) != 0; }
    public boolean complete() { return (data.get(3) & 2) != 0; }
    public int deskSources() { return data.get(4); }
    public int missing() { return data.get(5); }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return quickMoveHardware(index, SLOTS, PcCaseBlockEntity::slotType);
    }

    @Override
    public boolean stillValid(Player player) {
        return stillValid(access, player, block);
    }
}
