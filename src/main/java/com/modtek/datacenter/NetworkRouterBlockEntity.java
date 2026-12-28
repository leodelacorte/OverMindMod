package com.modtek.datacenter;

import com.modtek.core.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/** Roteador / Switch: rede local (LAN/Wi-Fi) num raio de 64 blocos enquanto tem 20 FE/t. */
public class NetworkRouterBlockEntity extends PoweredNodeBlockEntity {
    public static final int COST = 20, RANGE = 64;

    public NetworkRouterBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.NETWORK_ROUTER.get(), pos, state, 8_000);
    }

    @Override
    protected int cost() {
        return COST;
    }

    @Override
    protected boolean wantsWork(Level level) {
        return true;
    }
}
