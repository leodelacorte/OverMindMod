package com.modtek.machines.shaping;

import com.modtek.core.ModMenus;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.SlotItemHandler;

import static com.modtek.machines.shaping.ShapingMachineBlockEntity.*;

/** Painel do Torno CNC / Corte a Arco. Botao id = indice do perfil (clickMenuButton, sem pacote proprio). */
public class ShapingMenu extends AbstractContainerMenu {
    public static final int[][] SLOT_XY = {{26, 34}, {26, 66}, {138, 42}, {138, 66}};
    public static final int INV_Y = 124;

    private final ShapingMachineBlockEntity be;
    private final ContainerData data;

    public ShapingMenu(int id, Inventory inv, FriendlyByteBuf buf) {
        this(id, inv, clientBe(inv, buf), new SimpleContainerData(DATA_COUNT));
    }

    public ShapingMenu(int id, Inventory inv, ShapingMachineBlockEntity be, ContainerData data) {
        super(ModMenus.SHAPING_MACHINE.get(), id);
        this.be = be;
        this.data = data;
        IItemHandler items = be.items();
        for (int i = 0; i < SLOTS; i++) {
            boolean output = i == OUT || i == SIDE;
            addSlot(new SlotItemHandler(items, i, SLOT_XY[i][0], SLOT_XY[i][1]) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return !output && super.mayPlace(stack);
                }
            });
        }
        for (int row = 0; row < 3; row++)
            for (int col = 0; col < 9; col++) addSlot(new Slot(inv, col + row * 9 + 9, 8 + col * 18, INV_Y + row * 18));
        for (int col = 0; col < 9; col++) addSlot(new Slot(inv, col, 8 + col * 18, INV_Y + 58));
        addDataSlots(data);
    }

    private static ShapingMachineBlockEntity clientBe(Inventory inv, FriendlyByteBuf buf) {
        if (inv.player.level().getBlockEntity(buf.readBlockPos()) instanceof ShapingMachineBlockEntity be) return be;
        throw new IllegalStateException("Maquina de conformacao nao encontrada no cliente");
    }

    public ShapingKind kind() {
        return ShapingKind.values()[Math.floorMod(data.get(6), ShapingKind.values().length)];
    }

    public float progress() {
        int max = data.get(1);
        return max <= 0 ? 0f : Math.min(1f, data.get(0) / (float) max);
    }

    public int energy() {
        return (data.get(2) & 0xFFFF) | ((data.get(3) & 0xFFFF) << 16);
    }

    public int status() {
        return data.get(4);
    }

    public int profile() {
        return data.get(5);
    }

    public int mode() {
        return data.get(7);
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id == MODE_BUTTON) {
            be.setMode(be.mode() + 1);
            return be.hasModes();
        }
        if (id < 0 || id >= be.kind().profiles.length) return false;
        be.setProfile(id);
        return true;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem(), copy = stack.copy();
        if (index < SLOTS) {
            if (!moveItemStackTo(stack, SLOTS, SLOTS + 36, true)) return ItemStack.EMPTY;
        } else if (stack.getItem() instanceof ShapingToolItem) {
            if (!moveItemStackTo(stack, TOOL, TOOL + 1, false)) return ItemStack.EMPTY;
        } else if (!moveItemStackTo(stack, IN, IN + 1, false)) {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        return copy;
    }

    @Override
    public boolean stillValid(Player player) {
        return !be.isRemoved() && player.distanceToSqr(be.getBlockPos().getCenter()) <= 64;
    }
}
