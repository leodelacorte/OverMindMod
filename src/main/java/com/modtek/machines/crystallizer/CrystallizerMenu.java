package com.modtek.machines.crystallizer;

import static com.modtek.machines.crystallizer.CrystallizerControllerBlockEntity.*;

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
 * Tela da Torre de Cristalizacao: slot de Reagente Solido, slot de saida dos Cristais Precipitados (so retirar; e o
 * acumulo do fundo) e os 2 botoes (Ligar/Desligar, Pulso Termico; via clickMenuButton). Telemetria por ContainerData.
 */
public class CrystallizerMenu extends AbstractContainerMenu {
    public static final int REAGENT_X = 36, REAGENT_Y = 30, OUTPUT_X = 36, OUTPUT_Y = 63;
    public static final int INV_X = 43, INV_Y = 140;

    private final ContainerLevelAccess access;
    private final ContainerData data;
    private final CrystallizerControllerBlockEntity be;

    public CrystallizerMenu(int id, Inventory inv, FriendlyByteBuf buf) {
        this(id, inv, clientBe(inv, buf), new SimpleContainerData(DATA_COUNT));
    }

    public CrystallizerMenu(int id, Inventory inv, CrystallizerControllerBlockEntity be, ContainerData data) {
        super(ModMenus.CRYSTALLIZER.get(), id);
        this.be = be;
        this.data = data;
        this.access = be.getLevel() != null ? ContainerLevelAccess.create(be.getLevel(), be.getBlockPos()) : ContainerLevelAccess.NULL;
        addSlot(new SlotItemHandler(be.items(), SLOT_REAGENT, REAGENT_X, REAGENT_Y));
        addSlot(new SlotItemHandler(be.items(), SLOT_OUTPUT, OUTPUT_X, OUTPUT_Y) {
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

    private static CrystallizerControllerBlockEntity clientBe(Inventory inv, FriendlyByteBuf buf) {
        if (inv.player.level().getBlockEntity(buf.readBlockPos()) instanceof CrystallizerControllerBlockEntity be) {
            return be;
        }
        throw new IllegalStateException("Terminal da Torre de Cristalizacao nao encontrado no cliente");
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
    public int solution() { return data.get(3); }
    public float temperature() { return (short) data.get(4) / 10f; }
    public int pile() { return data.get(5); }
    private boolean flag(int f) { return (data.get(6) & f) != 0; }
    public boolean formed() { return flag(F_FORMED); }
    public boolean running() { return flag(F_RUNNING); }
    public boolean clogged() { return flag(F_CLOGGED); }
    public boolean pulse() { return flag(F_PULSE); }
    public boolean connected() { return flag(F_CONNECTED); }
    public boolean noSolution() { return flag(F_NO_SOLUTION); }
    public boolean noReagent() { return flag(F_NO_REAGENT); }
    public boolean generating() { return flag(F_GENERATING); }
    public int reagentPercent() { return data.get(7); }
    public int reagentTier() { return data.get(8); }
    public int pulseTicks() { return data.get(9); }
    public int cooldown() { return data.get(10); }
    public int pushed() { return data.get(11); }
    /** 0 = vazio, 1 = agua (teste), 2 = solucao quimica. */
    public int solutionKind() { return data.get(12); }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        ItemStack copy = stack.copy();
        if (index < SLOTS) {
            if (!moveItemStackTo(stack, SLOTS, SLOTS + 36, true)) return ItemStack.EMPTY;
        } else if (CrystallizerControllerBlockEntity.reagentTier(stack) > 0) {
            if (!moveItemStackTo(stack, SLOT_REAGENT, SLOT_REAGENT + 1, false)) return ItemStack.EMPTY;
        } else {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        return copy;
    }

    @Override
    public boolean stillValid(Player player) {
        return stillValid(access, player, ModBlocks.CRYSTALLIZER_CONTROLLER.get());
    }
}
