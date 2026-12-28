package com.modtek.machines.peltier;

import static com.modtek.machines.peltier.PeltierGeneratorBlockEntity.DATA_COUNT;

import com.modtek.core.ModBlocks;
import com.modtek.core.ModMenus;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.ItemStack;

/**
 * Telemetria da Celula Peltier: so leitura e os 2 seletores (ventoinha traseira, modo dos capacitores).
 * Sem slots: a conversao termoeletrica ja vem no bloco.
 */
public class PeltierGeneratorMenu extends AbstractContainerMenu {
    private final ContainerLevelAccess access;
    private final ContainerData data;
    private final PeltierGeneratorBlockEntity be;

    public PeltierGeneratorMenu(int id, Inventory inv, FriendlyByteBuf buf) {
        this(id, inv, clientBe(inv, buf), new SimpleContainerData(DATA_COUNT));
    }

    public PeltierGeneratorMenu(int id, Inventory inv, PeltierGeneratorBlockEntity be, ContainerData data) {
        super(ModMenus.PELTIER_GENERATOR.get(), id);
        this.be = be;
        this.data = data;
        this.access = be.getLevel() != null ? ContainerLevelAccess.create(be.getLevel(), be.getBlockPos()) : ContainerLevelAccess.NULL;
        addDataSlots(data);
    }

    private static PeltierGeneratorBlockEntity clientBe(Inventory inv, FriendlyByteBuf buf) {
        if (inv.player.level().getBlockEntity(buf.readBlockPos()) instanceof PeltierGeneratorBlockEntity be) {
            return be;
        }
        throw new IllegalStateException("Celula Peltier nao encontrada no cliente");
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        be.pressButton(id);
        return true;
    }

    // ------------------------------------------------------------------ dados para a tela
    public int tHot() { return data.get(0); }
    public int tCold() { return data.get(1); }
    public float output() { return data.get(2) / 10f; }
    public int energy() { return (data.get(3) & 0xFFFF) | ((data.get(4) & 0xFFFF) << 16); }
    /** 0 = desligada, 1 = ligada sem energia para girar, 2 = girando. */
    public int fan() { return data.get(5); }
    public int capMode() { return data.get(6); }
    public int coldStatus() { return data.get(7); }
    public PeltierSources.Hot hotSource() { return PeltierSources.Hot.values()[Math.floorMod(data.get(8), PeltierSources.Hot.values().length)]; }
    public PeltierSources.Cold coldSource() { return PeltierSources.Cold.values()[Math.floorMod(data.get(9), PeltierSources.Cold.values().length)]; }
    public int pushed() { return data.get(10); }
    public int coldSeconds() { return data.get(11); }
    public boolean connected() { return data.get(12) != 0; }
    public int coldBase() { return (short) data.get(13); }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        return stillValid(access, player, ModBlocks.PELTIER_GENERATOR.get());
    }
}
