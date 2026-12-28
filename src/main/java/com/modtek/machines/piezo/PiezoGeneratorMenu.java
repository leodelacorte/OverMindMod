package com.modtek.machines.piezo;

import static com.modtek.machines.piezo.PiezoGeneratorBlockEntity.*;

import com.modtek.core.ModBlocks;
import com.modtek.core.ModItems;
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
import net.minecraftforge.items.SlotItemHandler;

/** Tela do Gerador de Vibracao: slot do cristal + telemetria (integridade, ultimo pulso, osciloscopio). */
public class PiezoGeneratorMenu extends AbstractContainerMenu {
    public static final int CRYSTAL_X = 22, CRYSTAL_Y = 36;
    public static final int INV_X = 8, INV_Y = 84;

    private final ContainerLevelAccess access;
    private final ContainerData data;

    public PiezoGeneratorMenu(int id, Inventory inv, FriendlyByteBuf buf) {
        this(id, inv, clientBe(inv, buf), new SimpleContainerData(DATA_COUNT));
    }

    public PiezoGeneratorMenu(int id, Inventory inv, PiezoGeneratorBlockEntity be, ContainerData data) {
        super(ModMenus.PIEZO_GENERATOR.get(), id);
        this.data = data;
        this.access = be.getLevel() != null ? ContainerLevelAccess.create(be.getLevel(), be.getBlockPos()) : ContainerLevelAccess.NULL;
        addSlot(new SlotItemHandler(be.items(), 0, CRYSTAL_X, CRYSTAL_Y));
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(inv, col + row * 9 + 9, INV_X + col * 18, INV_Y + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            addSlot(new Slot(inv, col, INV_X + col * 18, INV_Y + 58));
        }
        addDataSlots(data);
    }

    private static PiezoGeneratorBlockEntity clientBe(Inventory inv, FriendlyByteBuf buf) {
        if (inv.player.level().getBlockEntity(buf.readBlockPos()) instanceof PiezoGeneratorBlockEntity be) {
            return be;
        }
        throw new IllegalStateException("Gerador de Vibracao nao encontrado no cliente");
    }

    // ------------------------------------------------------------------ dados para a tela
    public int energy() { return data.get(0); }
    public int integrity() { return data.get(1); }
    public int lastFe() { return data.get(2); }
    public int lastClass() { return data.get(3); }
    public int pushed() { return data.get(4); }
    public boolean connected() { return data.get(5) != 0; }
    public int sinceLast() { return data.get(6); }
    public boolean hasCrystal() { return data.get(7) != 0; }

    /** Coluna k (0 = mais antiga) do osciloscopio, 0..100. */
    public int history(int k) {
        int v = data.get(8 + k / 2);
        return k % 2 == 0 ? v & 0x7F : (v >> 7) & 0x7F;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        ItemStack copy = stack.copy();
        if (index == 0) {
            if (!moveItemStackTo(stack, 1, 37, true)) return ItemStack.EMPTY;
        } else if (stack.is(ModItems.PIEZO_CRYSTAL.get())) {
            if (!moveItemStackTo(stack, 0, 1, false)) return ItemStack.EMPTY;
        } else {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        return copy;
    }

    @Override
    public boolean stillValid(Player player) {
        return stillValid(access, player, ModBlocks.PIEZO_GENERATOR.get());
    }
}
