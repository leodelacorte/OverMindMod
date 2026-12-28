package com.modtek.surgery;

import com.modtek.core.ModItems;
import com.modtek.core.ModMenus;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * Painel da Camara Cirurgica. Botao {@code id} = ordinal do chip (instalar) ou {@link #REMOVE} + ordinal (remover).
 * Dados (ver {@code SurgicalChamberBlockEntity.dataFor}): 0-1 energia, 2 formada, 3 IA, 4 CPU, 5 resfriadores,
 * 6 temperatura x10, 7 paciente dentro, 8 etapa, 9 progresso x1000, 10 chip em operacao, 11 pausada.
 */
public class SurgicalChamberMenu extends AbstractContainerMenu {
    public static final int DATA_COUNT = 12, REMOVE = 100;
    private final ContainerData data;
    private final SurgicalChamberBlockEntity be;

    public SurgicalChamberMenu(int id, Inventory inv, FriendlyByteBuf buf) {
        this(id, clientBe(inv, buf), new SimpleContainerData(DATA_COUNT));
    }

    public SurgicalChamberMenu(int id, SurgicalChamberBlockEntity be, ContainerData data) {
        super(ModMenus.SURGICAL_CHAMBER.get(), id);
        this.be = be;
        this.data = data;
        addDataSlots(data);
    }

    private static SurgicalChamberBlockEntity clientBe(Inventory inv, FriendlyByteBuf buf) {
        if (inv.player.level().getBlockEntity(buf.readBlockPos()) instanceof SurgicalChamberBlockEntity s) return s;
        throw new IllegalStateException("Camara Cirurgica nao encontrada no cliente");
    }

    public int energy() { return (data.get(0) & 0xFFFF) | ((data.get(1) & 0xFFFF) << 16); }
    public boolean formed() { return data.get(2) != 0; }
    public boolean aiOk() { return data.get(3) != 0; }
    public int cpu() { return data.get(4); }
    public int coolers() { return data.get(5); }
    public float maxTemp() { return data.get(6) / 10f; }
    public boolean inside() { return data.get(7) != 0; }
    public int stage() { return data.get(8); }
    public float progress() { return data.get(9) / 1000f; }
    public int operating() { return data.get(10); }
    public boolean paused() { return data.get(11) != 0; }

    public static Item implantItem(ImplantType t) {
        return switch (t) {
            case NEURAL_LINK -> ModItems.NEURAL_LINK_IMPLANT.get();
            case EXO_SERVO -> ModItems.EXO_SERVO_IMPLANT.get();
            case THERMAL_CORE -> ModItems.THERMAL_CORE_IMPLANT.get();
            case OPTIC_HUD -> ModItems.OPTIC_HUD_IMPLANT.get();
            case KINETIC_SHIELD -> ModItems.KINETIC_SHIELD_IMPLANT.get();
            case PHOTONIC -> ModItems.PHOTONIC_CHIP.get();
            case CYMATIC -> ModItems.CYMATIC_CHIP.get();
            case ECHO -> ModItems.ECHO_CHIP.get();
        };
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (!(player instanceof ServerPlayer sp)) return false;
        boolean remove = id >= REMOVE;
        int ord = remove ? id - REMOVE : id;
        if (ord < 0 || ord >= ImplantType.values().length) return false;
        be.start(sp, ImplantType.values()[ord], remove);
        return true;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        return !be.isRemoved() && player.distanceToSqr(be.getBlockPos().getCenter()) <= 100;
    }
}
