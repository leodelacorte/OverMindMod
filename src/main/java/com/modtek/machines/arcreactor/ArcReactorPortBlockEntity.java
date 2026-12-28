package com.modtek.machines.arcreactor;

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

/** Liga a porta ao terminal (o terminal avisa ao formar) e repassa gas, refrigerante ou energia dele. */
public class ArcReactorPortBlockEntity extends BlockEntity {
    @Nullable
    private BlockPos controllerPos;

    public ArcReactorPortBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.ARC_REACTOR_PORT.get(), pos, state);
    }

    void setController(@Nullable BlockPos pos) {
        controllerPos = pos;
    }

    @Nullable
    public ArcReactorControllerBlockEntity controller() {
        if (level == null) return null;
        if (controllerPos != null && level.getBlockEntity(controllerPos) instanceof ArcReactorControllerBlockEntity c) {
            return c;
        }
        for (BlockPos p : BlockPos.betweenClosed(worldPosition.offset(-2, 0, -2), worldPosition.offset(2, 0, 2))) {
            if (level.getBlockEntity(p) instanceof ArcReactorControllerBlockEntity c && c.isFormed()) {
                controllerPos = p.immutable();
                return c;
            }
        }
        return null;
    }

    @Nonnull
    @Override
    public <T> LazyOptional<T> getCapability(@Nonnull Capability<T> cap, @Nullable Direction side) {
        ArcReactorPortBlock.Kind kind = getBlockState().getBlock() instanceof ArcReactorPortBlock b ? b.kind() : ArcReactorPortBlock.Kind.ENERGY;
        boolean match = switch (kind) {
            case GAS -> cap == ForgeCapabilities.FLUID_HANDLER || cap == ForgeCapabilities.ITEM_HANDLER;
            case COOLANT -> cap == ForgeCapabilities.FLUID_HANDLER;
            case ENERGY -> cap == ForgeCapabilities.ENERGY;
        };
        if (match) {
            ArcReactorControllerBlockEntity c = controller();
            if (c != null) return c.portCap(kind, cap == ForgeCapabilities.ITEM_HANDLER).cast();
        }
        return super.getCapability(cap, side);
    }
}
