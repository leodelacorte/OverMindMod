package com.modtek.machines.supercritical;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

import com.modtek.core.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;

/** Liga a porta ao terminal (o terminal avisa ao formar) e repassa energia ou fluido dele. */
public class SupercriticalPortBlockEntity extends BlockEntity {
    @Nullable
    private BlockPos controllerPos;

    public SupercriticalPortBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.SUPERCRITICAL_PORT.get(), pos, state);
    }

    void setController(@Nullable BlockPos pos) {
        controllerPos = pos;
    }

    @Nullable
    public SupercriticalControllerBlockEntity controller() {
        if (level == null) return null;
        if (controllerPos != null && level.getBlockEntity(controllerPos) instanceof SupercriticalControllerBlockEntity c) {
            return c;
        }
        // depois de recarregar o mundo: o terminal fica na mesma camada, a ate 2 blocos
        for (BlockPos p : BlockPos.betweenClosed(worldPosition.offset(-2, 0, -2), worldPosition.offset(2, 0, 2))) {
            if (level.getBlockEntity(p) instanceof SupercriticalControllerBlockEntity c && c.isFormed()) {
                controllerPos = p.immutable();
                return c;
            }
        }
        return null;
    }

    @Nonnull
    @Override
    public <T> LazyOptional<T> getCapability(@Nonnull Capability<T> cap, @Nullable Direction side) {
        boolean fluid = getBlockState().getBlock() instanceof SupercriticalPortBlock b && b.isFluid();
        if (fluid ? cap == ForgeCapabilities.FLUID_HANDLER : cap == ForgeCapabilities.ENERGY) {
            SupercriticalControllerBlockEntity c = controller();
            if (c != null) {
                return fluid ? c.fluidCap().cast() : c.energyCap().cast();
            }
        }
        return super.getCapability(cap, side);
    }
}
