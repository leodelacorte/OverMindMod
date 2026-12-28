package com.modtek.machines.arcreactor;

import static com.modtek.machines.arcreactor.ArcReactorControllerBlockEntity.*;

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
 * Tela do Reator de Arco: slot de capsula de gas nobre e os 2 botoes (Ignicao/Desligar e Alta Tensao; via
 * clickMenuButton). Telemetria por {@link ContainerData}.
 */
public class ArcReactorMenu extends AbstractContainerMenu {
    public static final int GAS_SLOT_X = 33, GAS_SLOT_Y = 46;
    public static final int INV_X = 43, INV_Y = 140;

    private final ContainerLevelAccess access;
    private final ContainerData data;
    private final ArcReactorControllerBlockEntity be;

    public ArcReactorMenu(int id, Inventory inv, FriendlyByteBuf buf) {
        this(id, inv, clientBe(inv, buf), new SimpleContainerData(DATA_COUNT));
    }

    public ArcReactorMenu(int id, Inventory inv, ArcReactorControllerBlockEntity be, ContainerData data) {
        super(ModMenus.ARC_REACTOR.get(), id);
        this.be = be;
        this.data = data;
        this.access = be.getLevel() != null ? ContainerLevelAccess.create(be.getLevel(), be.getBlockPos()) : ContainerLevelAccess.NULL;
        addSlot(new SlotItemHandler(be.items(), SLOT_GAS, GAS_SLOT_X, GAS_SLOT_Y));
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

    private static ArcReactorControllerBlockEntity clientBe(Inventory inv, FriendlyByteBuf buf) {
        if (inv.player.level().getBlockEntity(buf.readBlockPos()) instanceof ArcReactorControllerBlockEntity be) {
            return be;
        }
        throw new IllegalStateException("Terminal do Reator de Arco nao encontrado no cliente");
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        be.pressButton(id);
        return true;
    }

    // ------------------------------------------------------------------ dados para a tela
    private int u16(int i) { return data.get(i) & 0xFFFF; }
    public int energy() { return u16(0) | (u16(1) << 16); }
    public int output() { return data.get(2); }
    public float temperature() { return data.get(3) / 10f; }
    public int gasMb() { return data.get(4); }
    public ArcGas gas() { return ArcGas.byId(data.get(5)); }
    public int coolant() { return data.get(6); }
    public int coolantKind() { return data.get(7); }
    private boolean flag(int f) { return (data.get(8) & f) != 0; }
    public boolean formed() { return flag(F_FORMED); }
    public boolean running() { return flag(F_RUNNING); }
    public boolean overclock() { return flag(F_OVERCLOCK); }
    public boolean tripped() { return flag(F_TRIPPED); }
    public boolean connected() { return flag(F_CONNECTED); }
    public boolean noCoolant() { return flag(F_NO_COOLANT); }
    public boolean danger() { return flag(F_DANGER); }
    public boolean arcLit() { return flag(F_ARC); }
    public int stability() { return data.get(9); }
    public float kv() { return data.get(10) / 10f; }
    public int pushed() { return data.get(11); }
    public float arc() { return data.get(12) / 100f; }

    @Override
    public ItemStack quickMoveStack(net.minecraft.world.entity.player.Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        ItemStack copy = stack.copy();
        if (index < SLOTS) {
            if (!moveItemStackTo(stack, SLOTS, SLOTS + 36, true)) return ItemStack.EMPTY;
        } else if (ArcGas.of(stack) != ArcGas.NONE) {
            if (!moveItemStackTo(stack, SLOT_GAS, SLOT_GAS + 1, false)) return ItemStack.EMPTY;
        } else {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        return copy;
    }

    @Override
    public boolean stillValid(Player player) {
        return stillValid(access, player, ModBlocks.ARC_REACTOR_CONTROLLER.get());
    }
}
