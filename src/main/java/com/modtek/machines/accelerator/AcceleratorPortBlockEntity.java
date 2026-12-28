package com.modtek.machines.accelerator;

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

/** Liga a porta ao terminal (o terminal avisa ao formar) e repassa energia, refrigerante ou itens dele. */
public class AcceleratorPortBlockEntity extends BlockEntity {
    @Nullable
    private BlockPos controllerPos;

    public AcceleratorPortBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.ACCELERATOR_PORT.get(), pos, state);
    }

    void setController(@Nullable BlockPos pos) {
        controllerPos = pos;
    }

    @Nullable
    public AcceleratorControllerBlockEntity controller() {
        if (level == null) return null;
        if (controllerPos != null && level.getBlockEntity(controllerPos) instanceof AcceleratorControllerBlockEntity c) {
            return c;
        }
        // depois de recarregar o mundo: o terminal fica na mesma camada, ate 6 blocos (anel 7x7)
        for (BlockPos p : BlockPos.betweenClosed(worldPosition.offset(-6, 0, -6), worldPosition.offset(6, 0, 6))) {
            if (level.getBlockEntity(p) instanceof AcceleratorControllerBlockEntity c && c.isFormed()) {
                controllerPos = p.immutable();
                return c;
            }
        }
        return null;
    }

    @Nonnull
    @Override
    public <T> LazyOptional<T> getCapability(@Nonnull Capability<T> cap, @Nullable Direction side) {
        AcceleratorPortBlock.Kind kind = getBlockState().getBlock() instanceof AcceleratorPortBlock b ? b.kind() : AcceleratorPortBlock.Kind.ENERGY_OUT;
        Capability<?> wanted = switch (kind) {
            case ENERGY_IN, ENERGY_OUT -> ForgeCapabilities.ENERGY;
            case COOLANT -> ForgeCapabilities.FLUID_HANDLER;
            case ITEM -> ForgeCapabilities.ITEM_HANDLER;
        };
        if (cap == wanted) {
            AcceleratorControllerBlockEntity c = controller();
            if (c != null) return c.portCap(kind).cast();
        }
        return super.getCapability(cap, side);
    }
}
