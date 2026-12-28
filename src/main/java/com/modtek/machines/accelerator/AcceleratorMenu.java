package com.modtek.machines.accelerator;

import static com.modtek.machines.accelerator.AcceleratorControllerBlockEntity.*;

import javax.annotation.Nonnull;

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
import net.minecraftforge.items.SlotItemHandler;

/**
 * Console do Acelerador: slot de Materia-Alvo, slot de saida do Isotopo Exotico (so retirar) e os 3 botoes
 * (Acelerar/Parar, Colisao Continua, Drenagem de Emergencia; via clickMenuButton). Telemetria por ContainerData.
 */
public class AcceleratorMenu extends AbstractContainerMenu {
    public static final int TARGET_X = 9, ISOTOPE_X = 57, SLOT_Y = 95;
    public static final int INV_X = 43, INV_Y = 140;

    private final ContainerLevelAccess access;
    private final ContainerData data;
    private final AcceleratorControllerBlockEntity be;

    public AcceleratorMenu(int id, Inventory inv, FriendlyByteBuf buf) {
        this(id, inv, clientBe(inv, buf), new SimpleContainerData(DATA_COUNT));
    }

    public AcceleratorMenu(int id, Inventory inv, AcceleratorControllerBlockEntity be, ContainerData data) {
        super(ModMenus.ACCELERATOR.get(), id);
        this.be = be;
        this.data = data;
        this.access = be.getLevel() != null ? ContainerLevelAccess.create(be.getLevel(), be.getBlockPos()) : ContainerLevelAccess.NULL;
        addSlot(new SlotItemHandler(be.items(), SLOT_TARGET, TARGET_X, SLOT_Y));
        addSlot(new SlotItemHandler(be.items(), SLOT_ISOTOPE, ISOTOPE_X, SLOT_Y) {
            @Override
            public boolean mayPlace(@Nonnull ItemStack stack) {
                return false;
            }
        });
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

    private static AcceleratorControllerBlockEntity clientBe(Inventory inv, FriendlyByteBuf buf) {
        if (inv.player.level().getBlockEntity(buf.readBlockPos()) instanceof AcceleratorControllerBlockEntity be) {
            return be;
        }
        throw new IllegalStateException("Terminal do Acelerador nao encontrado no cliente");
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        be.pressButton(id);
        return true;
    }

    // ------------------------------------------------------------------ dados para a tela
    private int u16(int i) { return data.get(i) & 0xFFFF; }
    public int energyOut() { return u16(0) | (u16(1) << 16); }
    public int energyIn() { return u16(2) | (u16(3) << 16); }
    public float speed() { return data.get(4) / 1000f; }
    public float temperature() { return u16(5) / 10f; }
    public int coolant() { return data.get(6); }
    public int coolantKind() { return data.get(7); }
    private boolean flag(int f) { return (data.get(8) & f) != 0; }
    public boolean formed() { return flag(F_FORMED); }
    public boolean running() { return flag(F_RUNNING); }
    public boolean collideMode() { return flag(F_COLLIDE); }
    public boolean colliding() { return flag(F_COLLIDING); }
    public boolean quenched() { return flag(F_QUENCHED); }
    public boolean connected() { return flag(F_CONNECTED); }
    public boolean noCoolant() { return flag(F_NO_COOLANT); }
    public boolean dumping() { return flag(F_DUMPING); }
    public boolean noPower() { return flag(F_NO_POWER); }
    public int generated() { return u16(9) | (u16(14) << 16); }
    public int consumed() { return u16(10); }
    public float progress() { return data.get(11) / 1000f; }
    public int pushed() { return u16(12) | (u16(15) << 16); }
    public int targetTier() { return data.get(13); }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        ItemStack copy = stack.copy();
        if (index < SLOTS) {
            if (!moveItemStackTo(stack, SLOTS, SLOTS + 36, true)) return ItemStack.EMPTY;
        } else if (AcceleratorControllerBlockEntity.targetTier(stack) > 0) {
            if (!moveItemStackTo(stack, SLOT_TARGET, SLOT_TARGET + 1, false)) return ItemStack.EMPTY;
        } else {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        return copy;
    }

    @Override
    public boolean stillValid(Player player) {
        return stillValid(access, player, ModBlocks.ACCELERATOR_CONTROLLER.get());
    }
}
