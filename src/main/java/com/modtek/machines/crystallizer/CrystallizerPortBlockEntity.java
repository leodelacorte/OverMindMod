package com.modtek.machines.crystallizer;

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

/** Liga a porta ao terminal (o terminal avisa ao formar) e repassa solucao, cristais ou energia dele. */
public class CrystallizerPortBlockEntity extends BlockEntity {
    @Nullable
    private BlockPos controllerPos;

    public CrystallizerPortBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.CRYSTALLIZER_PORT.get(), pos, state);
    }

    void setController(@Nullable BlockPos pos) {
        controllerPos = pos;
    }

    @Nullable
    public CrystallizerControllerBlockEntity controller() {
        if (level == null) return null;
        if (controllerPos != null && level.getBlockEntity(controllerPos) instanceof CrystallizerControllerBlockEntity c) {
            return c;
        }
        for (BlockPos p : BlockPos.betweenClosed(worldPosition.offset(-2, 0, -2), worldPosition.offset(2, 0, 2))) {
            if (level.getBlockEntity(p) instanceof CrystallizerControllerBlockEntity c && c.isFormed()) {
                controllerPos = p.immutable();
                return c;
            }
        }
        return null;
    }

    @Nonnull
    @Override
    public <T> LazyOptional<T> getCapability(@Nonnull Capability<T> cap, @Nullable Direction side) {
        CrystallizerPortBlock.Kind kind = getBlockState().getBlock() instanceof CrystallizerPortBlock b ? b.kind() : CrystallizerPortBlock.Kind.ENERGY;
        Capability<?> wanted = switch (kind) {
            case FLUID_IN -> ForgeCapabilities.FLUID_HANDLER;
            case ITEM_OUT -> ForgeCapabilities.ITEM_HANDLER;
            case ENERGY -> ForgeCapabilities.ENERGY;
        };
        if (cap == wanted) {
            CrystallizerControllerBlockEntity c = controller();
            if (c != null) return c.portCap(kind).cast();
        }
        return super.getCapability(cap, side);
    }
}
