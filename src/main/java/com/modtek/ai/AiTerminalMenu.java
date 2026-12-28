package com.modtek.ai;

import static com.modtek.ai.AiTerminalBlockEntity.*;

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

/** Console do Terminal de IA: so telemetria do cluster e os 3 botoes (Boot, Treinar, Publicar; clickMenuButton). */
public class AiTerminalMenu extends AbstractContainerMenu {
    private final ContainerLevelAccess access;
    private final ContainerData data;
    private final AiTerminalBlockEntity be;

    public AiTerminalMenu(int id, Inventory inv, FriendlyByteBuf buf) {
        this(id, clientBe(inv, buf), new SimpleContainerData(DATA_COUNT));
    }

    public AiTerminalMenu(int id, AiTerminalBlockEntity be, ContainerData data) {
        super(ModMenus.AI_TERMINAL.get(), id);
        this.be = be;
        this.data = data;
        this.access = be.getLevel() != null ? ContainerLevelAccess.create(be.getLevel(), be.getBlockPos()) : ContainerLevelAccess.NULL;
        addDataSlots(data);
    }

    private static AiTerminalBlockEntity clientBe(Inventory inv, FriendlyByteBuf buf) {
        if (inv.player.level().getBlockEntity(buf.readBlockPos()) instanceof AiTerminalBlockEntity be) return be;
        throw new IllegalStateException("Terminal de IA nao encontrado no cliente");
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (!be.allows(player)) {
            player.displayClientMessage(AiCommands.denied(), true);
            return true;
        }
        be.pressButton(id, player);
        return true;
    }

    /** Positivo = segundos de overclock; negativo = descanso; 0 = pronto. */
    public int overclock() { return data.get(17); }
    public float focus() { return data.get(21) / (float) AiPower.FULL; }
    /** null = sem chip encaixado. */
    @javax.annotation.Nullable
    public AiPersonality chip() { return data.get(22) == 0 ? null : AiPersonality.byOrdinal(data.get(22) - 1); }
    public int routines() { return data.get(18); }
    public int echoes() { return data.get(19); }
    public int projects() { return data.get(20); }

    private boolean flag(int f) { return (data.get(0) & f) != 0; }
    public boolean booted() { return flag(F_BOOTED); }
    public boolean online() { return flag(F_ONLINE); }
    public boolean training() { return flag(F_TRAINING); }
    public boolean published() { return flag(F_PUBLISHED); }
    public boolean router() { return flag(F_ROUTER); }
    public boolean antenna() { return flag(F_ANTENNA); }
    public boolean hot() { return flag(F_HOT); }
    public AiVersion trained() { return AiVersion.byId(data.get(1)); }
    public AiVersion effective() { return AiVersion.byId(data.get(2)); }
    public AiVersion target() { return AiVersion.byId(data.get(3)); }
    public float progress() { return data.get(4) / 1000f; }
    public long ram() { return data.get(5); }
    public long vram() { return data.get(6); }
    public long storage() { return (data.get(7) & 0xFFFF) | ((long) (data.get(8) & 0xFFFF) << 16); }
    public int cpu() { return data.get(9); }
    public int racks() { return data.get(10); }
    public int runningRacks() { return data.get(11); }
    public int hotRacks() { return data.get(12); }
    public int draw() { return data.get(13); }
    public float maxTemp() { return data.get(14) / 10f; }
    public float speed() { return data.get(15) / 10f; }
    public int hint() { return data.get(16); }
    public String networkName() { return be.networkName(); }
    public net.minecraft.core.BlockPos pos() { return be.getBlockPos(); }
    public AiSiteDesign site() { return be.site(); }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        return stillValid(access, player, ModBlocks.AI_TERMINAL.get());
    }
}
