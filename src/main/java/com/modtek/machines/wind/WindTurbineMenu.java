package com.modtek.machines.wind;

import static com.modtek.machines.wind.WindTurbineBlockEntity.*;

import javax.annotation.Nonnull;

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

/**
 * Tela da Turbina Eolica: slot do Rolamento Axial (nao sai com o rotor girando), slot de Graxa e os 3 controles
 * (freio manual, Auto-Freio, modo redstone). A telemetria vem por {@link ContainerData} (inteiros curtos).
 */
public class WindTurbineMenu extends AbstractContainerMenu {
    public static final int BEARING_X = 84, LUBE_X = 116, SLOT_Y = 54;
    public static final int INV_X = 26, INV_Y = 120;

    private final ContainerLevelAccess access;
    private final ContainerData data;
    private final WindTurbineBlockEntity be;

    public WindTurbineMenu(int id, Inventory inv, FriendlyByteBuf buf) {
        this(id, inv, clientBe(inv, buf), new SimpleContainerData(DATA_COUNT));
    }

    public WindTurbineMenu(int id, Inventory inv, WindTurbineBlockEntity be, ContainerData data) {
        super(ModMenus.WIND_TURBINE.get(), id);
        this.be = be;
        this.data = data;
        this.access = be.getLevel() != null ? ContainerLevelAccess.create(be.getLevel(), be.getBlockPos()) : ContainerLevelAccess.NULL;
        addSlot(new SlotItemHandler(be.items(), SLOT_BEARING, BEARING_X, SLOT_Y) {
            @Override
            public boolean mayPickup(Player player) {
                return !spinning() && super.mayPickup(player);
            }

            @Override
            public boolean mayPlace(@Nonnull ItemStack stack) {
                return !spinning() && super.mayPlace(stack);
            }
        });
        addSlot(new SlotItemHandler(be.items(), SLOT_LUBE, LUBE_X, SLOT_Y));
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

    private static WindTurbineBlockEntity clientBe(Inventory inv, FriendlyByteBuf buf) {
        if (inv.player.level().getBlockEntity(buf.readBlockPos()) instanceof WindTurbineBlockEntity be) {
            return be;
        }
        throw new IllegalStateException("Turbina Eolica nao encontrada no cliente");
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        be.pressButton(id);
        return true;
    }

    // ------------------------------------------------------------------ dados para a tela
    private int u16(int i) { return data.get(i) & 0xFFFF; }
    public int energy() { return u16(0); }
    public float output() { return data.get(1) / 10f; }
    public int pushed() { return data.get(2); }
    public int altitude() { return (short) data.get(3); }
    public float altitudeFactor() { return data.get(4) / 100f; }
    public float windSpeed() { return data.get(5) / 10f; }
    public int obstruction() { return data.get(6); }
    public int weather() { return data.get(7); }
    public boolean skyOpen() { return data.get(8) != 0; }
    public int blockedMask() { return u16(9) | (u16(10) << 16); }
    public int turbulenceMask() { return u16(11) | (u16(12) << 16); }
    public int neighbours() { return data.get(13); }
    public int lube() { return data.get(14); }
    private boolean flag(int f) { return (data.get(15) & f) != 0; }
    public boolean brake() { return flag(F_BRAKE); }
    public boolean autoBrake() { return flag(F_AUTO); }
    public boolean overspeed() { return flag(F_OVERSPEED); }
    public boolean autoBraking() { return flag(F_AUTO_BRAKING); }
    public boolean jammed() { return flag(F_JAMMED); }
    public boolean spinning() { return flag(F_SPINNING); }
    public boolean connected() { return flag(F_CONNECTED); }
    public boolean redstonePowered() { return flag(F_REDSTONE); }
    public int redstoneMode() { return data.get(16); }
    public float load() { return data.get(17) / 1000f; }
    /** Teto seguro em FE/t; -1 = ilimitado (Mancal Magnetico). */
    public int ceiling() { return data.get(18); }
    public float rawOutput() { return data.get(19) / 10f; }

    public ItemStack bearing() {
        return slots.get(SLOT_BEARING).getItem();
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem() || !slot.mayPickup(player)) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        ItemStack copy = stack.copy();
        if (index < SLOTS) {
            if (!moveItemStackTo(stack, SLOTS, SLOTS + 36, true)) return ItemStack.EMPTY;
        } else if (stack.getItem() instanceof AxialBearingItem) {
            if (spinning() || !moveItemStackTo(stack, SLOT_BEARING, SLOT_BEARING + 1, false)) return ItemStack.EMPTY;
        } else if (stack.is(ModItems.INDUSTRIAL_GREASE.get())) {
            if (!moveItemStackTo(stack, SLOT_LUBE, SLOT_LUBE + 1, false)) return ItemStack.EMPTY;
        } else {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        return copy;
    }

    @Override
    public boolean stillValid(Player player) {
        return stillValid(access, player, ModBlocks.WIND_TURBINE.get());
    }
}
