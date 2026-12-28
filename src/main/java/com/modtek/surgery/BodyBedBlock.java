package com.modtek.surgery;

import com.modtek.core.MultiCellBlock;
import com.modtek.machines.PairPart;
import com.modtek.machines.furnace.InductionFurnaceBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.Map;

/** Mesa onde um corpo inteiro deita: 2 blocos de largura. LEFT (cabeceira) e a casa mestra; RIGHT fica a direita de quem olha. */
public abstract class BodyBedBlock extends MultiCellBlock {
    public static final EnumProperty<PairPart> PART = InductionFurnaceBlock.PART;
    private final VoxelShape alongX, alongZ;

    /** @param inset recuo na frente e atras; {@code top} altura; ambos em pixels. */
    protected BodyBedBlock(Properties props, double inset, double top) {
        super(props);
        alongX = Block.box(0, 0, inset, 16, top, 16 - inset);
        alongZ = Block.box(inset, 0, 0, 16 - inset, top, 16);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(PART, PairPart.LEFT));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(FACING, PART); }

    @Override
    public boolean isMaster(BlockState s) { return s.getValue(PART) == PairPart.LEFT; }

    @Override
    public BlockPos masterPos(BlockState s, BlockPos pos) { return isMaster(s) ? pos : pos.relative(s.getValue(FACING).getClockWise()); }

    @Override
    public Map<BlockPos, BlockState> cells(BlockState s, BlockPos master) {
        return Map.of(master, s.setValue(PART, PairPart.LEFT), master.relative(s.getValue(FACING).getCounterClockWise()), s.setValue(PART, PairPart.RIGHT));
    }

    @Override
    protected String size() { return "2x1"; }

    @Override
    @SuppressWarnings("deprecation")
    public VoxelShape getShape(BlockState s, BlockGetter level, BlockPos pos, CollisionContext c) { return s.getValue(FACING).getAxis() == Direction.Axis.Z ? alongX : alongZ; }

    /** As duas casas, a partir da mestra. */
    public static AABB area(BlockState s, BlockPos master) {
        return new AABB(master).minmax(new AABB(master.relative(s.getValue(FACING).getCounterClockWise())));
    }
}
