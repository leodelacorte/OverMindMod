package com.modtek.chemistry;

import com.modtek.core.ModBlockEntities;
import com.modtek.core.ModFluids;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler.FluidAction;

/**
 * Reciclador Quimico:
 * - Ciclo fechado (Acido Gasto): 1.000 mB -> 950 mB de acido limpo em 15 ticks por 15.000 FE (rapido e barato).
 * - Sintese primaria (Agua): 1.000 mB -> 250 mB de acido limpo em 40 ticks por 60.000 FE (para partida e reposicao).
 */
public class AcidRecyclerBlockEntity extends FluidMachine {
    public static final int CAPACITY = 2_000_000;
    public static final int FE_RECYCLE = 15_000;
    public static final int FE_SYNTHESIS = 60_000;
    private int timer = 0;

    public AcidRecyclerBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.ACID_RECYCLER.get(), pos, state, "acid_recycler", 0, CAPACITY, 250_000,
                fs -> fs.getFluid().is(FluidTags.WATER) || fs.getFluid().isSame(ModFluids.SPENT_ACID.get()));
    }

    @Override
    protected Status work(ServerLevel level) {
        if (in.getFluidAmount() < 1000) return Status.NO_INPUT;
        boolean recycling = in.getFluid().getFluid().isSame(ModFluids.SPENT_ACID.get());
        int amount = recycling ? 950 : 250;
        int feCost = cost(recycling ? FE_RECYCLE : FE_SYNTHESIS);
        int ticks = recycling ? 15 : 40;
        if (out.getSpace() < amount) return Status.FULL;
        if (energy.getEnergyStored() < feCost) return Status.NO_POWER;
        if (++timer < interval(ticks)) return Status.WORKING;
        timer = 0;
        energy.consume(feCost);
        in.drain(1000, FluidAction.EXECUTE);
        out.fill(new FluidStack(ModFluids.INDUSTRIAL_ACID.get(), amount), FluidAction.EXECUTE);
        return Status.WORKING;
    }

    /** Posicao (x, z) da chamine no bloco, girada para a frente da maquina (mesma rotacao do Fx.face). */
    private static double[] chimney(net.minecraft.core.Direction front) {
        double x = 13 / 16.0, z = 13 / 16.0;
        return switch (front) {
            case SOUTH -> new double[]{1 - x, 1 - z};
            case EAST -> new double[]{1 - z, x};
            case WEST -> new double[]{z, 1 - x};
            default -> new double[]{x, z};
        };
    }

    @Override
    protected void particles(net.minecraft.world.level.Level lvl, net.minecraft.util.RandomSource r) {
        if (r.nextInt(4) == 0) {                                              // vapor sai pela chamine (canto de tras, x 13 z 13, topo y 24.6)
            double[] at = chimney(getBlockState().hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING)
                    ? getBlockState().getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING)
                    : net.minecraft.core.Direction.NORTH);
            lvl.addParticle(com.modtek.core.ModParticles.STEAM.get(), worldPosition.getX() + at[0], worldPosition.getY() + 24.8 / 16,
                    worldPosition.getZ() + at[1], (r.nextDouble() - .5) * .01, .035, (r.nextDouble() - .5) * .01);
        }
        if (r.nextInt(5) == 0) puff(lvl, com.modtek.core.ModParticles.BUBBLE.get(), r, 1, .3, .7, .01);
    }
}
