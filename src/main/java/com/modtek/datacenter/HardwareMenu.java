package com.modtek.datacenter;

import java.util.function.IntFunction;

import javax.annotation.Nullable;

import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** Base das telas com baias de hardware (Rack e Gabinetes): inventario do jogador e shift-clique por tipo de peca. */
public abstract class HardwareMenu extends AbstractContainerMenu {
    protected HardwareMenu(@Nullable MenuType<?> type, int id) {
        super(type, id);
    }

    protected void addPlayerInventory(Inventory inv, int x, int y) {
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) addSlot(new Slot(inv, col + row * 9 + 9, x + col * 18, y + row * 18));
        }
        for (int col = 0; col < 9; col++) addSlot(new Slot(inv, col, x + col * 18, y + 58));
    }

    /** Shift-clique: da maquina para o inventario; do inventario para a primeira baia livre do tipo certo. */
    protected ItemStack quickMoveHardware(int index, int machineSlots, IntFunction<HardwarePart.Type> slotType) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        ItemStack copy = stack.copy();
        if (index < machineSlots) {
            if (!moveItemStackTo(stack, machineSlots, machineSlots + 36, true)) return ItemStack.EMPTY;
        } else {
            HardwarePart part = HardwarePart.of(stack);
            if (part == null) return ItemStack.EMPTY;
            boolean moved = false;
            for (int i = 0; i < machineSlots && !stack.isEmpty(); i++) {
                if (slotType.apply(i) == part.type && moveItemStackTo(stack, i, i + 1, false)) moved = true;
            }
            if (!moved) return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        return copy;
    }

    @Override
    public abstract boolean stillValid(Player player);
}
