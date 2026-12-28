package com.modtek.datacenter;

import com.modtek.core.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/** Antena de Uplink: com ceu aberto e 200 FE/t, leva a rede publicada para toda a dimensao (Internet Global). */
public class UplinkAntennaBlockEntity extends PoweredNodeBlockEntity {
    public static final int COST = 200;

    public UplinkAntennaBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.UPLINK_ANTENNA.get(), pos, state, 40_000);
    }

    @Override
    protected int cost() {
        return COST;
    }

    @Override
    protected boolean wantsWork(Level level) {
        return level.canSeeSky(worldPosition.above());
    }

    public boolean hasSky() {
        return level != null && level.canSeeSky(worldPosition.above());
    }
}
