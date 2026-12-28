package com.modtek.chemistry;

import com.modtek.core.machine.UpgradeItem;
import com.modtek.core.machine.UtilityMachine;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.fluids.capability.templates.FluidTank;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.function.Predicate;

/** Maquina utilitaria com um tanque de entrada e um de saida (16 baldes cada); empurra a saida para os vizinhos. */
public abstract class FluidMachine extends UtilityMachine {
    protected final FluidTank in, out;
    private final IFluidHandler combined = new IFluidHandler() {
        @Override
        public int getTanks() { return 2; }

        @Nonnull
        @Override
        public FluidStack getFluidInTank(int t) { return t == 0 ? in.getFluid() : out.getFluid(); }

        @Override
        public int getTankCapacity(int t) { return tankCapacity(); }

        @Override
        public boolean isFluidValid(int t, @Nonnull FluidStack s) { return t == 0 && in.isFluidValid(s); }

        @Override
        public int fill(FluidStack r, FluidAction a) { return in.fill(r, a); }

        @Nonnull
        @Override
        public FluidStack drain(FluidStack r, FluidAction a) { return out.drain(r, a); }

        @Nonnull
        @Override
        public FluidStack drain(int max, FluidAction a) { return out.drain(max, a); }
    };
    private LazyOptional<IFluidHandler> fluidCap = LazyOptional.of(() -> combined);

    protected FluidMachine(BlockEntityType<?> type, BlockPos pos, BlockState state, String id, int slots, int capacity, int maxReceive, Predicate<FluidStack> input) {
        super(type, pos, state, id, slots, capacity, maxReceive);
        in = new FluidTank(tankCapacity(), input) {
            @Override
            protected void onContentsChanged() { setChanged(); }
        };
        out = new FluidTank(tankCapacity()) {
            @Override
            protected void onContentsChanged() { setChanged(); }
        };
    }

    @Override
    public boolean accepts(UpgradeItem.Type t) {
        return t != UpgradeItem.Type.RANGE;
    }

    @Override
    public int tanks() {
        return 2;
    }

    @Override
    protected int tank(int i) {
        return i == 0 ? in.getFluidAmount() : out.getFluidAmount();
    }

    @Override
    public int signal() {
        return 15 * out.getFluidAmount() / tankCapacity();
    }

    private final float[] level = new float[2], prevLevel = new float[2], target = new float[2];
    private final int[] color = {0xFFFFFF, 0xFFFFFF};

    /** Nivel do tanque no cliente (0..1), subindo e descendo suave. */
    public float shownLevel(int i, float pt) {
        return prevLevel[i] + (level[i] - prevLevel[i]) * pt;
    }

    public int shownColor(int i) {
        return color[i];
    }

    private static int colorOf(FluidStack f) {
        if (f.getFluid().isSame(com.modtek.core.ModFluids.INDUSTRIAL_ACID.get())) return 0x62E07A;
        if (f.getFluid().isSame(com.modtek.core.ModFluids.SPENT_ACID.get())) return 0xC2B23E;
        if (f.getFluid().isSame(com.modtek.core.ModFluids.CRYO_COOLANT.get())) return 0x5CE6FF;
        return 0x3F7BE0;
    }

    @Override
    protected int visualHash() {                                       // 32 degraus: nao manda pacote a cada mB
        return (super.visualHash() * 40 + in.getFluidAmount() * 32 / tankCapacity()) * 40 + out.getFluidAmount() * 32 / tankCapacity();
    }

    @Override
    protected void writeVisual(CompoundTag t) {
        super.writeVisual(t);
        for (int i = 0; i < 2; i++) {
            FluidTank k = i == 0 ? in : out;
            t.putFloat("L" + i, k.getFluidAmount() / (float) tankCapacity());
            t.putInt("C" + i, colorOf(k.getFluid()));
        }
    }

    @Override
    protected void readVisual(CompoundTag t) {
        super.readVisual(t);
        for (int i = 0; i < 2; i++) {
            target[i] = t.getFloat("L" + i);
            color[i] = t.getInt("C" + i);
        }
    }

    @Override
    public void clientTick() {
        super.clientTick();
        for (int i = 0; i < 2; i++) {
            prevLevel[i] = level[i];
            level[i] += (target[i] - level[i]) * 0.12f;
        }
    }

    @Override
    protected float spinRate() {
        return 11f;
    }

    protected void puff(net.minecraft.world.level.Level lvl, net.minecraft.core.particles.ParticleOptions p, net.minecraft.util.RandomSource r, int oneIn, double spread, double y, double up) {
        if (r.nextInt(oneIn) == 0) lvl.addParticle(p, worldPosition.getX() + .5 + (r.nextDouble() - .5) * spread, worldPosition.getY() + y,
                worldPosition.getZ() + .5 + (r.nextDouble() - .5) * spread, 0, up, 0);
    }

    @Override
    protected void alwaysTick(ServerLevel level) {
        if (out.isEmpty() || level.getGameTime() % 10 != 0) return;
        for (Direction d : Direction.values()) {
            if (!level.isLoaded(worldPosition.relative(d))) continue;
            BlockEntity be = level.getBlockEntity(worldPosition.relative(d));
            if (be == null) continue;
            IFluidHandler dst = be.getCapability(ForgeCapabilities.FLUID_HANDLER, d.getOpposite()).orElse(null);
            if (dst == null) continue;
            int filled = dst.fill(out.drain(1000, IFluidHandler.FluidAction.SIMULATE), IFluidHandler.FluidAction.EXECUTE);
            if (filled > 0) {
                out.drain(filled, IFluidHandler.FluidAction.EXECUTE);
                return;
            }
        }
    }

    @Nonnull
    @Override
    public <T> LazyOptional<T> getCapability(@Nonnull Capability<T> cap, @Nullable Direction side) {
        if (cap == ForgeCapabilities.FLUID_HANDLER) return fluidCap.cast();
        return super.getCapability(cap, side);
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        fluidCap.invalidate();
    }

    @Override
    public void reviveCaps() {
        super.reviveCaps();
        fluidCap = LazyOptional.of(() -> combined);
    }

    @Override
    protected void saveAdditional(@Nonnull CompoundTag tag) {
        super.saveAdditional(tag);
        tag.put("In", in.writeToNBT(new CompoundTag()));
        tag.put("Out", out.writeToNBT(new CompoundTag()));
    }

    @Override
    public void load(@Nonnull CompoundTag tag) {
        super.load(tag);
        in.readFromNBT(tag.getCompound(tag.contains("Water") ? "Water" : "In"));      // nomes antigos da Planta Criogenica
        out.readFromNBT(tag.getCompound(tag.contains("Cryo") ? "Cryo" : "Out"));
    }
}
