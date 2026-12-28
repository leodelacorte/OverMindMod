package com.modtek.machines.electrochem;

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

/** Liga a porta ao terminal (o terminal avisa ao formar) e repassa energia, fluido ou itens dele. */
public class ElectrochemPortBlockEntity extends BlockEntity {
    @Nullable
    private BlockPos controllerPos;

    public ElectrochemPortBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.ELECTROCHEM_PORT.get(), pos, state);
    }

    void setController(@Nullable BlockPos pos) {
        controllerPos = pos;
    }

    @Nullable
    public ElectrochemControllerBlockEntity controller() {
        if (level == null) return null;
        if (controllerPos != null && level.getBlockEntity(controllerPos) instanceof ElectrochemControllerBlockEntity c) {
            return c;
        }
        // depois de recarregar o mundo: o terminal fica na base, ate 4 blocos para o lado e 3 para baixo
        for (BlockPos p : BlockPos.betweenClosed(worldPosition.offset(-4, -3, -4), worldPosition.offset(4, 0, 4))) {
            if (level.getBlockEntity(p) instanceof ElectrochemControllerBlockEntity c && c.isFormed()) {
                controllerPos = p.immutable();
                return c;
            }
        }
        return null;
    }

    private ElectrochemPortBlock.Kind kind() {
        return getBlockState().getBlock() instanceof ElectrochemPortBlock b ? b.kind() : ElectrochemPortBlock.Kind.ENERGY;
    }

    @Nonnull
    @Override
    public <T> LazyOptional<T> getCapability(@Nonnull Capability<T> cap, @Nullable Direction side) {
        ElectrochemPortBlock.Kind kind = kind();
        Capability<?> wanted = switch (kind) {
            case FLUID_IN, FLUID_OUT -> ForgeCapabilities.FLUID_HANDLER;
            case ENERGY -> ForgeCapabilities.ENERGY;
            case FEEDER -> ForgeCapabilities.ITEM_HANDLER;
        };
        if (cap == wanted) {
            ElectrochemControllerBlockEntity c = controller();
            if (c != null) return c.portCap(kind).cast();
        }
        return super.getCapability(cap, side);
    }
}
