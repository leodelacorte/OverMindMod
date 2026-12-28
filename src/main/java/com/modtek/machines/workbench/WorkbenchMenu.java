package com.modtek.machines.workbench;

import com.modtek.core.ModMenus;
import com.modtek.core.ModRecipes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.Level;

import java.util.Optional;

/**
 * Bancada de Engenharia: grade 3x3 que so aceita receitas {@code modtek:assembly}. Sem block entity: o que
 * fica na grade volta para o jogador ao fechar (igual a mesa de trabalho).
 */
public class WorkbenchMenu extends AbstractContainerMenu {
    public static final int GRID_X = 30, GRID_Y = 34, RESULT_X = 124, RESULT_Y = 52, INV_Y = 104;

    private final CraftingContainer grid = new TransientCraftingContainer(this, 3, 3);
    private final ResultContainer result = new ResultContainer();
    private final Player player;
    private final BlockPos pos;

    public WorkbenchMenu(int id, Inventory inv, FriendlyByteBuf buf) {
        this(id, inv, buf.readBlockPos());
    }

    public WorkbenchMenu(int id, Inventory inv, BlockPos pos) {
        super(ModMenus.ENGINEERING_WORKBENCH.get(), id);
        this.player = inv.player;
        this.pos = pos;
        addSlot(new Slot(result, 0, RESULT_X, RESULT_Y) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return false;
            }

            @Override
            public void onTake(Player p, ItemStack stack) {
                stack.onCraftedBy(p.level(), p, stack.getCount());
                net.minecraftforge.event.ForgeEventFactory.firePlayerCraftingEvent(p, stack, grid);
                consumeGrid();
                com.modtek.core.diary.Diary.near(p.level(), pos, "assemble");
                p.level().playSound(null, pos, SoundEvents.SMITHING_TABLE_USE, SoundSource.BLOCKS, 0.6f, 1.1f);
                super.onTake(p, stack);
            }
        });
        for (int r = 0; r < 3; r++)
            for (int c = 0; c < 3; c++) addSlot(new Slot(grid, c + r * 3, GRID_X + c * 18, GRID_Y + r * 18));
        for (int r = 0; r < 3; r++)
            for (int c = 0; c < 9; c++) addSlot(new Slot(inv, c + r * 9 + 9, 8 + c * 18, INV_Y + r * 18));
        for (int c = 0; c < 9; c++) addSlot(new Slot(inv, c, 8 + c * 18, INV_Y + 58));
    }

    /** Quantas vezes o inventario da para montar esta receita (ate max). Nao mexe em nada. */
    public static int possible(AssemblyRecipe r, Inventory inv, int max) {
        int[] left = new int[36];
        for (int i = 0; i < 36; i++) left[i] = inv.getItem(i).getCount();
        for (int n = 0; n < max; n++) {
            for (Ingredient in : r.getIngredients()) {
                if (in.isEmpty()) continue;
                int at = find(in, inv, left);
                if (at < 0) return n;
                left[at]--;
            }
        }
        return max;
    }

    /** O que falta para montar uma vez. */
    public static java.util.List<Ingredient> missing(AssemblyRecipe r, Inventory inv) {
        int[] left = new int[36];
        for (int i = 0; i < 36; i++) left[i] = inv.getItem(i).getCount();
        java.util.List<Ingredient> out = new java.util.ArrayList<>();
        for (Ingredient in : r.getIngredients()) {
            if (in.isEmpty()) continue;
            int at = find(in, inv, left);
            if (at < 0) out.add(in);
            else left[at]--;
        }
        return out;
    }

    private static int find(Ingredient in, Inventory inv, int[] left) {
        for (int i = 0; i < 36; i++) if (left[i] > 0 && in.test(inv.getItem(i))) return i;
        return -1;
    }

    /** Pedido da lista de receitas: times 0 = so encher a grade; senao monta ate {@code times} vezes direto para o inventario. */
    public void request(net.minecraft.resources.ResourceLocation id, int times) {
        if (player.level().isClientSide || !(player.level().getRecipeManager().byKey(id).orElse(null) instanceof AssemblyRecipe r)) return;
        Inventory inv = player.getInventory();
        for (int i = 0; i < 9; i++) {
            ItemStack back = grid.removeItemNoUpdate(i);
            if (!back.isEmpty()) inv.placeItemBackInInventory(back);
        }
        int made = 0, want = Math.min(64, times);
        while (fill(r, inv)) {
            if (times <= 0) break;
            ItemStack out = r.assemble(grid, player.level().registryAccess());
            if (made >= want || !hasRoom(inv, out)) {
                for (int i = 0; i < 9; i++) {
                    ItemStack back = grid.removeItemNoUpdate(i);
                    if (!back.isEmpty()) inv.placeItemBackInInventory(back);
                }
                break;
            }
            out.onCraftedBy(player.level(), player, out.getCount());
            net.minecraftforge.event.ForgeEventFactory.firePlayerCraftingEvent(player, out, grid);
            consumeGrid();
            for (int i = 0; i < 9; i++) {                                                    // restos (balde vazio) voltam
                ItemStack back = grid.removeItemNoUpdate(i);
                if (!back.isEmpty()) inv.placeItemBackInInventory(back);
            }
            inv.placeItemBackInInventory(out);
            made++;
        }
        if (made > 0) {
            com.modtek.core.diary.Diary.near(player.level(), pos, "assemble");
            player.level().playSound(null, pos, SoundEvents.SMITHING_TABLE_USE, SoundSource.BLOCKS, 0.6f, 1.1f);
        }
        slotsChanged(grid);
    }

    private static boolean hasRoom(Inventory inv, ItemStack out) {
        return inv.getFreeSlot() >= 0 || inv.getSlotWithRemainingSpace(out) >= 0
                && inv.getItem(inv.getSlotWithRemainingSpace(out)).getCount() + out.getCount() <= out.getMaxStackSize();
    }

    /** Tira 1 de cada ingrediente do inventario para a grade; sem tudo, nao tira nada. */
    private boolean fill(AssemblyRecipe r, Inventory inv) {
        if (possible(r, inv, 1) == 0) return false;
        var need = r.getIngredients();
        for (int i = 0; i < need.size(); i++) {
            if (need.get(i).isEmpty()) continue;
            for (int s = 0; s < 36; s++) {
                if (!inv.getItem(s).isEmpty() && need.get(i).test(inv.getItem(s))) {
                    grid.setItem(i % r.getWidth() + i / r.getWidth() * 3, inv.removeItem(s, 1));
                    break;
                }
            }
        }
        return true;
    }

    private Optional<AssemblyRecipe> match(Level level) {
        return level.getRecipeManager().getRecipeFor(ModRecipes.ASSEMBLY_TYPE.get(), grid, level);
    }

    /** Tira 1 de cada casa da grade e devolve os restos (ex.: balde vazio). */
    private void consumeGrid() {
        NonNullList<ItemStack> rest = match(player.level()).map(r -> r.getRemainingItems(grid))
                .orElse(NonNullList.withSize(9, ItemStack.EMPTY));
        for (int i = 0; i < 9; i++) {
            ItemStack cur = grid.getItem(i);
            if (!cur.isEmpty()) grid.removeItem(i, 1);
            ItemStack r = rest.get(i);
            if (!r.isEmpty()) {
                if (grid.getItem(i).isEmpty()) grid.setItem(i, r);
                else if (!player.getInventory().add(r)) player.drop(r, false);
            }
        }
        slotsChanged(grid);
    }

    @Override
    public void slotsChanged(Container container) {
        Level level = player.level();
        if (level.isClientSide) return;
        result.setItem(0, match(level).map(r -> r.assemble(grid, level.registryAccess())).orElse(ItemStack.EMPTY));
        broadcastChanges();
    }

    @Override
    public ItemStack quickMoveStack(Player p, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem(), copy = stack.copy();
        if (index == 0) {
            if (!moveItemStackTo(stack, 10, 46, true)) return ItemStack.EMPTY;
            slot.onTake(p, copy);
            return ItemStack.EMPTY;                 // uma montagem por shift-clique (sem laco de duplicacao)
        }
        if (index < 10) {
            if (!moveItemStackTo(stack, 10, 46, false)) return ItemStack.EMPTY;
        } else if (!moveItemStackTo(stack, 1, 10, false)) {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        return copy;
    }

    @Override
    public boolean canTakeItemForPickAll(ItemStack stack, Slot slot) {
        return slot.container != result && super.canTakeItemForPickAll(stack, slot);
    }

    @Override
    public void removed(Player p) {
        super.removed(p);
        clearContainer(p, grid);
    }

    @Override
    public boolean stillValid(Player p) {
        return p.level().getBlockState(pos).getBlock() instanceof EngineeringWorkbenchBlock && p.distanceToSqr(pos.getCenter()) <= 64;
    }
}
