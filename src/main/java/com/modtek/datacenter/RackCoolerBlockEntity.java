package com.modtek.datacenter;

import com.modtek.core.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Unidade de Resfriamento: liga (40 FE/t) quando algum rack encostado passa de 30 C e tira calor dele
 * (cada unidade ativa encostada multiplica a dissipacao do rack).
 */
public class RackCoolerBlockEntity extends PoweredNodeBlockEntity {
    public static final int COST = 40;

    public RackCoolerBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.RACK_COOLER.get(), pos, state, 16_000);
    }

    @Override
    protected int cost() {
        return COST;
    }

    @Override
    protected boolean wantsWork(Level level) {
        for (Direction d : Direction.values()) {
            if (level.getBlockEntity(worldPosition.relative(d)) instanceof DatacenterRackBlockEntity r && r.temperature() > 30f) return true;
        }
        return false;
    }

    public boolean isCooling() {
        return active;
    }
}
