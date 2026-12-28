package com.modtek.machines.electrochem;

import static com.modtek.machines.electrochem.ElectrochemControllerBlockEntity.*;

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
 * Tela da Usina Eletroquimica: Anodo e Catodo ativos, 2 slots de reserva (o Alimentador do teto tambem enche
 * estes) e os 2 botoes (Ligar/Desligar, Sobrecarga; via clickMenuButton). Telemetria por {@link ContainerData}.
 */
public class ElectrochemMenu extends AbstractContainerMenu {
    public static final int ANODE_X = 12, CATHODE_X = 12, ANODE_Y = 30, CATHODE_Y = 58, RESERVE_X = 50;
    public static final int INV_X = 43, INV_Y = 140;

    private final ContainerLevelAccess access;
    private final ContainerData data;
    private final ElectrochemControllerBlockEntity be;

    public ElectrochemMenu(int id, Inventory inv, FriendlyByteBuf buf) {
        this(id, inv, clientBe(inv, buf), new SimpleContainerData(DATA_COUNT));
    }

    public ElectrochemMenu(int id, Inventory inv, ElectrochemControllerBlockEntity be, ContainerData data) {
        super(ModMenus.ELECTROCHEM.get(), id);
        this.be = be;
        this.data = data;
        this.access = be.getLevel() != null ? ContainerLevelAccess.create(be.getLevel(), be.getBlockPos()) : ContainerLevelAccess.NULL;
        addSlot(new SlotItemHandler(be.items(), SLOT_ANODE, ANODE_X, ANODE_Y));
        addSlot(new SlotItemHandler(be.items(), SLOT_CATHODE, CATHODE_X, CATHODE_Y));
        addSlot(new SlotItemHandler(be.items(), SLOT_RESERVE_A, RESERVE_X, ANODE_Y));
        addSlot(new SlotItemHandler(be.items(), SLOT_RESERVE_B, RESERVE_X, CATHODE_Y));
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

    private static ElectrochemControllerBlockEntity clientBe(Inventory inv, FriendlyByteBuf buf) {
        if (inv.player.level().getBlockEntity(buf.readBlockPos()) instanceof ElectrochemControllerBlockEntity be) {
            return be;
        }
        throw new IllegalStateException("Terminal Eletroquimico nao encontrado no cliente");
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
    public int bath() { return data.get(3); }
    public float saturation() { return data.get(4) / 1000f; }
    public int clean() { return data.get(5); }
    public int spent() { return data.get(6); }
    private boolean flag(int f) { return (data.get(7) & f) != 0; }
    public boolean formed() { return flag(F_FORMED); }
    public boolean running() { return flag(F_RUNNING); }
    public boolean overloadButton() { return flag(F_OVERLOAD); }
    public boolean heatBelow() { return flag(F_HEAT); }
    public boolean generating() { return flag(F_GENERATING); }
    public boolean connected() { return flag(F_CONNECTED); }
    public boolean spentFull() { return flag(F_SPENT_FULL); }
    public boolean saturated() { return flag(F_SATURATED); }
    public float lifeA() { return data.get(8) / 1000f; }
    public float lifeB() { return data.get(9) / 1000f; }
    public ElectrochemMetal.Pair pair() { return ElectrochemMetal.Pair.values()[Math.floorMod(data.get(10), ElectrochemMetal.Pair.values().length)]; }
    public int pushed() { return data.get(11); }
    public ElectrochemMetal metalA() { return ElectrochemMetal.byId(data.get(12)); }
    public ElectrochemMetal metalB() { return ElectrochemMetal.byId(data.get(13)); }
    /** 0 = vazio, 1 = agua (reserva), 2 = acido. */
    public int cleanKind() { return data.get(14); }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        ItemStack copy = stack.copy();
        if (index < SLOTS) {
            if (!moveItemStackTo(stack, SLOTS, SLOTS + 36, true)) return ItemStack.EMPTY;
        } else if (ElectrochemMetal.of(stack) != ElectrochemMetal.NONE) {
            if (!moveItemStackTo(stack, 0, SLOTS, false)) return ItemStack.EMPTY;
        } else {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        return copy;
    }

    @Override
    public boolean stillValid(Player player) {
        return stillValid(access, player, ModBlocks.ELECTROCHEM_CONTROLLER.get());
    }
}
