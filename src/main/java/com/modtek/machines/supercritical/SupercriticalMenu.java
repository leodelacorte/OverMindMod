package com.modtek.machines.supercritical;

import static com.modtek.machines.supercritical.SupercriticalControllerBlockEntity.*;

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
 * Tela da Camara Supercritica: slot de Capsula de Gas, slot de Catalisador e os 3 botoes (Partida, Alivio de
 * Pressao, Auto-Ciclo; via clickMenuButton). Telemetria por {@link ContainerData}.
 */
public class SupercriticalMenu extends AbstractContainerMenu {
    public static final int GAS_X = 9, CAT_X = 29, SLOT_Y = 95;
    public static final int INV_X = 35, INV_Y = 140;

    private final ContainerLevelAccess access;
    private final ContainerData data;
    private final SupercriticalControllerBlockEntity be;

    public SupercriticalMenu(int id, Inventory inv, FriendlyByteBuf buf) {
        this(id, inv, clientBe(inv, buf), new SimpleContainerData(DATA_COUNT));
    }

    public SupercriticalMenu(int id, Inventory inv, SupercriticalControllerBlockEntity be, ContainerData data) {
        super(ModMenus.SUPERCRITICAL.get(), id);
        this.be = be;
        this.data = data;
        this.access = be.getLevel() != null ? ContainerLevelAccess.create(be.getLevel(), be.getBlockPos()) : ContainerLevelAccess.NULL;
        addSlot(new SlotItemHandler(be.items(), SLOT_GAS, GAS_X, SLOT_Y));
        addSlot(new SlotItemHandler(be.items(), SLOT_CATALYST, CAT_X, SLOT_Y));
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

    private static SupercriticalControllerBlockEntity clientBe(Inventory inv, FriendlyByteBuf buf) {
        if (inv.player.level().getBlockEntity(buf.readBlockPos()) instanceof SupercriticalControllerBlockEntity be) {
            return be;
        }
        throw new IllegalStateException("Terminal da Camara Supercritica nao encontrado no cliente");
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
    public float pressure() { return data.get(3) / 100f; }
    public float temperature() { return (short) data.get(4) / 10f; }
    public float rotor() { return data.get(5) / 1000f; }
    public int stability() { return data.get(6); }
    public int gasMb() { return data.get(7); }
    public SupercriticalGas gas() { return SupercriticalGas.byId(data.get(8)); }
    public int coolant() { return data.get(9); }
    public int coolantKind() { return data.get(10); }
    private boolean flag(int f) { return (data.get(11) & f) != 0; }
    public boolean formed() { return flag(F_FORMED); }
    public boolean running() { return flag(F_RUNNING); }
    public boolean autoCycle() { return flag(F_AUTO); }
    public boolean venting() { return flag(F_VENTING); }
    public boolean supercritical() { return flag(F_SUPER); }
    public boolean connected() { return flag(F_CONNECTED); }
    public boolean noCoolant() { return flag(F_NO_COOLANT); }
    public boolean warning() { return flag(F_WARN); }
    public int ventTicks() { return data.get(12); }
    public int pushed() { return data.get(13); }
    /** 0 = sem catalisador ativo; 1 = quartzo; 2 = cristal sintonizado. */
    public int catalystLevel() { return data.get(14) / 1000; }
    public int catalystPercent() { return data.get(14) % 1000; }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        ItemStack copy = stack.copy();
        if (index < SLOTS) {
            if (!moveItemStackTo(stack, SLOTS, SLOTS + 36, true)) return ItemStack.EMPTY;
        } else if (gasOf(stack) != SupercriticalGas.NONE) {
            if (!moveItemStackTo(stack, SLOT_GAS, SLOT_GAS + 1, false)) return ItemStack.EMPTY;
        } else if (SupercriticalControllerBlockEntity.catalystLevel(stack) > 0) {
            if (!moveItemStackTo(stack, SLOT_CATALYST, SLOT_CATALYST + 1, false)) return ItemStack.EMPTY;
        } else {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        return copy;
    }

    @Override
    public boolean stillValid(Player player) {
        return stillValid(access, player, ModBlocks.SUPERCRITICAL_CONTROLLER.get());
    }
}
