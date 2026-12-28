package com.modtek.core.machine;

import com.modtek.core.ModMenus;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.items.SlotItemHandler;

/** Menu unico das maquinas utilitarias: slots da maquina, 3 de melhoria e o inventario do jogador. */
public class UtilityMenu extends AbstractContainerMenu {
    public static final int GRID_X = 26, GRID_Y = 42, UP_X = 194, INV_Y = 124;

    public final UtilityMachine be;
    private final ContainerData data;
    private final int own;

    public UtilityMenu(int id, Inventory inv, FriendlyByteBuf buf) {
        this(id, inv, (UtilityMachine) inv.player.level().getBlockEntity(buf.readBlockPos()), new SimpleContainerData(UtilityMachine.DATA));
    }

    public UtilityMenu(int id, Inventory inv, UtilityMachine be, ContainerData data) {
        super(ModMenus.UTILITY.get(), id);
        this.be = be;
        this.data = data;
        for (int i = 0; i < be.slots(); i++) addSlot(new SlotItemHandler(be.items(), i, GRID_X + i % 9 * 18, GRID_Y + i / 9 * 18));
        for (int i = 0; i < be.upgradeItems().getSlots(); i++) addSlot(new SlotItemHandler(be.upgradeItems(), i, UP_X, GRID_Y + i * 18));
        own = slots.size();
        for (int r = 0; r < 3; r++) for (int c = 0; c < 9; c++) addSlot(new Slot(inv, 9 + r * 9 + c, GRID_X + c * 18, INV_Y + r * 18));
        for (int c = 0; c < 9; c++) addSlot(new Slot(inv, c, GRID_X + c * 18, INV_Y + 58));
        addDataSlots(data);
    }

    private int u16(int i) { return data.get(i) & 0xFFFF; }
    private int i32(int i) { return u16(i) | data.get(i + 1) << 16; }

    public int energy() { return i32(0); }
    public UtilityMachine.Status status() { return UtilityMachine.Status.values()[Math.floorMod(data.get(2), UtilityMachine.Status.values().length)]; }
    public int redstone() { return data.get(3); }
    public int mode() { return data.get(4); }
    public int info(int i) { return i32(5 + i * 2); }
    public int side(int d) { return data.get(9 + d); }
    public int tank(int i) { return u16(15 + i); }
    public Item statusItem() { return Item.byId(u16(17)); }
    public int boost() { return u16(18); }

    @Override
    public boolean clickMenuButton(Player player, int button) {
        return be.press(button);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack s = slot.getItem(), before = s.copy();
        boolean moved = index < own ? moveItemStackTo(s, own, slots.size(), true) : intoMachine(s);
        if (!moved) return ItemStack.EMPTY;
        if (s.isEmpty()) slot.set(ItemStack.EMPTY);
        else slot.setChanged();
        return before;
    }

    /** Modulos vao primeiro para os slots de melhoria. */
    private boolean intoMachine(ItemStack s) {
        if (s.getItem() instanceof UpgradeItem && moveItemStackTo(s, be.slots(), own, false)) return true;
        return be.slots() > 0 && moveItemStackTo(s, 0, be.slots(), false);
    }

    @Override
    public boolean stillValid(Player player) {
        return !be.isRemoved() && player.distanceToSqr(be.getBlockPos().getCenter()) <= 64;
    }
}
