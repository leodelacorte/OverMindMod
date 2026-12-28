package com.modtek.machines.furnace;

import static com.modtek.machines.furnace.InductionFurnaceBlockEntity.*;

import com.modtek.core.ModBlocks;
import com.modtek.core.ModMenus;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.SlotItemHandler;

/** Painel de Inducao: 2 ingredientes + fundente -> cadinho -> saida (com molde). */
public class InductionFurnaceMenu extends AbstractContainerMenu {
    /** Posicoes dos slots na tela (a tela desenha os fundos nos mesmos lugares). */
    public static final int[][] SLOT_XY = {{30, 31}, {30, 53}, {30, 81}, {139, 46}, {139, 81}};
    public static final int INV_Y = 134;

    private final ContainerLevelAccess access;
    private final ContainerData data;

    /** Cliente. */
    public InductionFurnaceMenu(int id, Inventory inv, FriendlyByteBuf buf) {
        this(id, inv, clientBlockEntity(inv, buf), new SimpleContainerData(DATA_COUNT));
    }

    /** Servidor (e cliente, via construtor acima). */
    public InductionFurnaceMenu(int id, Inventory inv, InductionFurnaceBlockEntity be, ContainerData data) {
        super(ModMenus.INDUCTION_FURNACE.get(), id);
        this.data = data;
        this.access = be.getLevel() != null ? ContainerLevelAccess.create(be.getLevel(), be.getBlockPos()) : ContainerLevelAccess.NULL;
        IItemHandler items = be.items();
        for (int i = 0; i < SLOTS; i++) {
            int slot = i;
            if (slot == SLOT_OUT) {
                addSlot(new SlotItemHandler(items, slot, SLOT_XY[i][0], SLOT_XY[i][1]) {
                    @Override
                    public boolean mayPlace(ItemStack stack) {
                        return false;
                    }
                });
            } else {
                addSlot(new SlotItemHandler(items, slot, SLOT_XY[i][0], SLOT_XY[i][1]));
            }
        }
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(inv, col + row * 9 + 9, 8 + col * 18, INV_Y + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            addSlot(new Slot(inv, col, 8 + col * 18, INV_Y + 58));
        }
        addDataSlots(data);
    }

    private static InductionFurnaceBlockEntity clientBlockEntity(Inventory inv, FriendlyByteBuf buf) {
        if (inv.player.level().getBlockEntity(buf.readBlockPos()) instanceof InductionFurnaceBlockEntity be) {
            return be;
        }
        throw new IllegalStateException("Forno de Inducao nao encontrado no cliente");
    }

    // ------------------------------------------------------------------ dados para a tela
    public int temperature() {
        return data.get(0);
    }

    public int target() {
        return data.get(1);
    }

    public float progress() {
        int max = data.get(3);
        return max <= 0 ? 0f : Math.min(1f, data.get(2) / (float) max);
    }

    public int energy() {
        return (data.get(4) & 0xFFFF) | ((data.get(5) & 0xFFFF) << 16);
    }

    public int powerPercent() {
        return data.get(6);
    }

    public int status() {
        return data.get(7);
    }

    // ------------------------------------------------------------------ shift-clique
    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack copy = stack.copy();
        int playerStart = SLOTS, playerEnd = SLOTS + 36;
        if (index < SLOTS) {
            if (!moveItemStackTo(stack, playerStart, playerEnd, true)) {
                return ItemStack.EMPTY;
            }
        } else if (!moveItemStackTo(stack, SLOT_MOLD, SLOT_MOLD + 1, false)
                && !moveItemStackTo(stack, SLOT_FLUX, SLOT_FLUX + 1, false)
                && !moveItemStackTo(stack, SLOT_A, SLOT_B + 1, false)) {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        return copy;
    }

    @Override
    public boolean stillValid(Player player) {
        return stillValid(access, player, ModBlocks.INDUCTION_FURNACE.get());
    }
}
