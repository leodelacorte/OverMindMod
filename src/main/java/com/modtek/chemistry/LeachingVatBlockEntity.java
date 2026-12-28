package com.modtek.chemistry;

import com.modtek.core.ModBlockEntities;
import com.modtek.core.ModFluids;
import com.modtek.core.ModParticles;
import com.modtek.core.ModRecipes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler.FluidAction;
import net.minecraftforge.items.ItemHandlerHelper;

import javax.annotation.Nullable;
import java.util.List;

/**
 * Lixiviadora Acida: minerio + acido industrial = 2 concentrados (cada um vira 2 pos no Martelo: 4x no total). O acido
 * sai gasto e volta 90% limpo numa Recicladora encostada.
 */
public class LeachingVatBlockEntity extends FluidMachine {
    public static final int CAPACITY = 200_000, FE_PER_TICK = 160, TICKS = 100;
    public static final int IN = 0, OUT = 1;
    private int progress;
    @Nullable private LeachingRecipe last;

    public LeachingVatBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.LEACHING_VAT.get(), pos, state, "leaching_vat", 2, CAPACITY, 8_000,
                fs -> fs.getFluid().isSame(ModFluids.INDUSTRIAL_ACID.get()));
    }

    @Override
    protected boolean validItem(int slot, ItemStack s) {
        return slot == IN;
    }

    @Override
    protected boolean canExtract(int slot) {
        return slot == OUT;
    }

    @Override
    protected boolean canInsert(int slot) {
        return slot == IN;
    }

    @Override
    protected List<Direction> ejectSides() {
        return List.of(Direction.values());
    }

    @Override
    public boolean hasInfo() {
        return true;
    }

    @Override
    public int info(int i) {
        return Math.min(100, progress * 100 / Math.max(1, interval(TICKS)));
    }

    @Nullable
    private LeachingRecipe find(ServerLevel level, ItemStack s) {
        if (last != null && last.input().test(s)) return last;
        for (LeachingRecipe r : level.getRecipeManager().getAllRecipesFor(ModRecipes.LEACHING_TYPE.get())) {
            if (r.input().test(s)) return last = r;
        }
        return null;
    }

    @Override
    protected Status work(ServerLevel level) {
        ItemStack s = items.getStackInSlot(IN);
        LeachingRecipe r = s.isEmpty() ? null : find(level, s);
        if (r == null) {
            progress = 0;
            return s.isEmpty() ? Status.IDLE : Status.NO_INPUT;
        }
        if (in.getFluidAmount() < r.acid()) return Status.NO_INPUT;
        ItemStack cur = items.getStackInSlot(OUT);
        boolean room = cur.isEmpty() || ItemHandlerHelper.canItemStacksStack(cur, r.result()) && cur.getCount() + r.result().getCount() <= cur.getMaxStackSize();
        if (!room || out.getSpace() < r.acid()) return Status.FULL;
        if (!energy.consume(cost(FE_PER_TICK))) return Status.NO_POWER;
        progress++;
        if (progress >= interval(TICKS)) {
            progress = 0;
            items.extractItem(IN, 1, false);
            items.setStackInSlot(OUT, r.result().copyWithCount(cur.getCount() + r.result().getCount()));
            in.drain(r.acid(), FluidAction.EXECUTE);
            out.fill(new FluidStack(ModFluids.SPENT_ACID.get(), r.acid()), FluidAction.EXECUTE);
            com.modtek.core.ModSounds.play(level, worldPosition, "leaching_vat.done", 0.45f, 1f);
        }
        return Status.WORKING;
    }

    @Override
    protected void particles(net.minecraft.world.level.Level lvl, net.minecraft.util.RandomSource r) {
        puff(lvl, com.modtek.core.ModParticles.BUBBLE.get(), r, 3, .55, 1.0, .02);
        if (r.nextInt(6) == 0) puff(lvl, com.modtek.core.ModParticles.DRIP.get(), r, 1, .45, .2, 0);
    }

    @Override
    protected String workEvent() { return "leach"; }
}
