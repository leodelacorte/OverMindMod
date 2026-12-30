package com.modtek.automation;

import java.util.List;

import com.modtek.core.ModBlockEntities;
import com.modtek.core.ModRecipes;
import com.modtek.core.machine.UpgradeItem;
import com.modtek.core.machine.UtilityMachine;
import com.modtek.machines.workbench.AssemblyRecipe;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Montadora Automatica: monta sozinha uma receita da Bancada de Engenharia. O slot 0 guarda o molde (uma peca pronta,
 * que nao e gasta); os slots 1 a 9 sao as casas da receita, na ordem, e cada um so aceita o que vai ali; o 10 e a saida.
 */
public class AutoAssemblerBlockEntity extends UtilityMachine {
    public static final int MODEL = 0, GRID = 1, OUT = 10, SLOTS = 11;
    public static final int CAPACITY = 64_000, FE_PER_CRAFT = 400, PER_CELL = 8;

    private int timer;
    private Item missing = Items.AIR;
    private Item known = Items.AIR;
    private AssemblyRecipe cached;

    public AutoAssemblerBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.AUTO_ASSEMBLER.get(), pos, state, "auto_assembler", SLOTS, CAPACITY, 4_000);
    }

    /** A receita da Bancada que da o item do molde, ou null. */
    private AssemblyRecipe recipe() {
        if (level == null) return null;
        ItemStack model = items.getStackInSlot(MODEL);
        if (model.isEmpty()) return null;
        if (cached != null && known == model.getItem()) return cached;
        known = model.getItem();
        cached = null;
        for (AssemblyRecipe r : level.getRecipeManager().getAllRecipesFor(ModRecipes.ASSEMBLY_TYPE.get())) {
            if (r.getResultItem(level.registryAccess()).is(known)) {
                cached = r;
                break;
            }
        }
        return cached;
    }

    private static Ingredient cell(AssemblyRecipe r, int i) {
        int x = i % 3, y = i / 3;
        return x < r.getWidth() && y < r.getHeight() ? r.getIngredients().get(x + y * r.getWidth()) : Ingredient.EMPTY;
    }

    @Override
    protected boolean validItem(int slot, ItemStack s) {
        if (slot == MODEL) return true;
        if (slot == OUT) return false;
        AssemblyRecipe r = recipe();
        if (r == null) return false;
        Ingredient in = cell(r, slot - GRID);
        return !in.isEmpty() && in.test(s);
    }

    @Override
    protected int slotLimit(int slot) {
        return slot == MODEL ? 1 : slot == OUT ? 64 : PER_CELL;
    }

    @Override
    protected boolean canInsert(int slot) {
        return slot >= GRID && slot < OUT;
    }

    /** Sai a peca pronta e o que sobrou de um molde antigo nas casas. */
    @Override
    protected boolean canExtract(int slot) {
        if (slot == OUT) return true;
        ItemStack s = items.getStackInSlot(slot);
        return slot != MODEL && !s.isEmpty() && !validItem(slot, s);
    }

    @Override
    public boolean accepts(UpgradeItem.Type t) {
        return t != UpgradeItem.Type.RANGE;
    }

    @Override
    protected List<Direction> ejectSides() {
        return List.of(getBlockState().getValue(AutoAssemblerBlock.FACING).getOpposite());
    }

    @Override
    protected Item statusItem() {
        return missing;
    }

    @Override
    protected Status work(ServerLevel level) {
        missing = Items.AIR;
        AssemblyRecipe r = recipe();
        if (r == null) return Status.NO_TEMPLATE;
        for (int i = 0; i < 9; i++) {
            Ingredient in = cell(r, i);
            ItemStack has = items.getStackInSlot(GRID + i);
            if (in.isEmpty() || in.test(has)) continue;
            if (in.getItems().length > 0) missing = in.getItems()[0].getItem();
            timer = 0;
            return Status.MISSING;
        }
        ItemStack made = r.getResultItem(level.registryAccess()).copy();
        ItemStack out = items.getStackInSlot(OUT);
        if (!out.isEmpty() && (!ItemStack.isSameItemSameTags(out, made) || out.getCount() + made.getCount() > out.getMaxStackSize())) return Status.FULL;
        if (energy.getEnergyStored() < cost(FE_PER_CRAFT)) return Status.NO_POWER;
        if (++timer < interval(40)) return Status.WORKING;
        timer = 0;
        energy.consume(cost(FE_PER_CRAFT));
        for (int i = 0; i < 9; i++) {
            if (cell(r, i).isEmpty()) continue;
            ItemStack used = items.extractItem(GRID + i, 1, false);
            if (used.hasCraftingRemainingItem()) drop(used.getCraftingRemainingItem());
        }
        if (out.isEmpty()) items.setStackInSlot(OUT, made);
        else {
            made.grow(out.getCount());
            items.setStackInSlot(OUT, made);
        }
        level.playSound(null, worldPosition, SoundEvents.ANVIL_USE, SoundSource.BLOCKS, 0.25f, 1.6f);
        return Status.WORKING;
    }
}
