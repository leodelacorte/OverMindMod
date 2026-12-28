package com.modtek.core.logistics;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;

import com.modtek.core.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;

/** Move ate 1000 mB a cada 10 ticks das pontas EXTRACT para qualquer tanque conectado na rede de tubos. */
public class FluidPipeBlockEntity extends BlockEntity {
    private static final int MAX_SCAN = 256, TRANSFER_MB = 1_000;
    private int timer;

    public FluidPipeBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.FLUID_PIPE.get(), pos, state);
    }

    public void serverTick(Level level, BlockPos pos, BlockState state) {
        if (++timer < 10) return;
        timer = 0;

        for (Direction outDir : Direction.values()) {
            if (state.getValue(FluidPipeBlock.ARMS.get(outDir)) != PipeMode.EXTRACT) continue;
            BlockEntity srcBe = level.getBlockEntity(pos.relative(outDir));
            if (srcBe == null) continue;
            IFluidHandler src = srcBe.getCapability(ForgeCapabilities.FLUID_HANDLER, outDir.getOpposite()).orElse(null);
            if (src == null) continue;
            FluidStack sim = src.drain(TRANSFER_MB, IFluidHandler.FluidAction.SIMULATE);
            if (sim.isEmpty()) continue;
            int moved = pushIntoNetwork(level, pos, pos.relative(outDir), sim);
            if (moved > 0) src.drain(moved, IFluidHandler.FluidAction.EXECUTE);
        }
    }

    private int pushIntoNetwork(Level level, BlockPos start, BlockPos srcPos, FluidStack fluid) {
        Set<BlockPos> seen = new HashSet<>();
        java.util.Map<BlockPos, BlockPos> from = new java.util.HashMap<>();   // para refazer o caminho (so visual)
        ArrayDeque<BlockPos> q = new ArrayDeque<>();
        seen.add(start);
        q.add(start);
        while (!q.isEmpty() && seen.size() < MAX_SCAN) {
            BlockPos p = q.poll();
            BlockState ps = level.getBlockState(p);
            if (!(ps.getBlock() instanceof FluidPipeBlock)) continue;
            for (Direction d : Direction.values()) {
                PipeMode mode = ps.getValue(FluidPipeBlock.ARMS.get(d));
                if (!mode.connects()) continue;
                BlockPos n = p.relative(d);
                if (n.equals(srcPos) || !level.isLoaded(n)) continue;
                BlockState ns = level.getBlockState(n);
                if (ns.getBlock() instanceof FluidPipeBlock) {
                    if (seen.add(n)) {
                        from.put(n, p);
                        q.add(n);
                    }
                } else if (mode == PipeMode.NORMAL) {
                    BlockEntity dstBe = level.getBlockEntity(n);
                    if (dstBe == null) continue;
                    IFluidHandler dst = dstBe.getCapability(ForgeCapabilities.FLUID_HANDLER, d.getOpposite()).orElse(null);
                    if (dst == null) continue;
                    int accepted = dst.fill(fluid, IFluidHandler.FluidAction.EXECUTE);
                    if (accepted > 0) {
                        java.util.LinkedList<BlockPos> path = new java.util.LinkedList<>();
                        path.add(n);
                        for (BlockPos c = p; c != null; c = from.get(c)) path.addFirst(c);
                        path.addFirst(srcPos);
                        com.modtek.core.ModNetwork.near(level, start, 32, new com.modtek.core.ModNetwork.FluidFlowPacket(fluid.copy(), path));
                        return accepted;
                    }
                }
            }
        }
        return 0;
    }
}
