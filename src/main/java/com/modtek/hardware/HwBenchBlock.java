package com.modtek.hardware;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.modtek.core.MultiCellBlock;
import com.modtek.core.ShapeUtil;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import org.jetbrains.annotations.Nullable;

/** Bancada de Hardware, 3 de largura por 2 de altura: monte os componentes do computador com as proprias maos. */
public class HwBenchBlock extends MultiCellBlock {
    public static final IntegerProperty X = IntegerProperty.create("x", 0, 2), Y = IntegerProperty.create("y", 0, 1);
    private final Map<BlockState, VoxelShape> shapes = new HashMap<>();

    public HwBenchBlock(Properties p) {
        super(p);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(X, 1).setValue(Y, 0));
        VoxelShape low = Block.box(0, 0, 0, 16, 14, 16), high = Block.box(0, 0, 12, 16, 14, 16);
        for (BlockState s : stateDefinition.getPossibleStates()) shapes.put(s, ShapeUtil.rotateFromNorth(s.getValue(Y) == 0 ? low : high, s.getValue(FACING)));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(FACING, X, Y); }

    @Override
    public RenderShape getRenderShape(BlockState s) { return RenderShape.MODEL; }

    @Override
    @SuppressWarnings("deprecation")
    public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) { return shapes.get(s); }

    @Override
    public boolean isMaster(BlockState s) { return s.getValue(X) == 1 && s.getValue(Y) == 0; }

    private static BlockPos offset(BlockPos from, Direction facing, int x, int y) { return from.relative(facing.getCounterClockWise(), x).above(y); }

    @Override
    public BlockPos masterPos(BlockState s, BlockPos pos) { return offset(pos, s.getValue(FACING), 1 - s.getValue(X), -s.getValue(Y)); }

    @Override
    public Map<BlockPos, BlockState> cells(BlockState s, BlockPos master) {
        Map<BlockPos, BlockState> out = new LinkedHashMap<>();
        for (int y = 0; y < 2; y++) for (int x = 0; x < 3; x++) out.put(offset(master, s.getValue(FACING), x - 1, y), s.setValue(X, x).setValue(Y, y));
        return out;
    }

    @Override
    protected String size() { return "3x2x1"; }

    @Override
    protected BlockEntity newMaster(BlockPos pos, BlockState s) { return new HwBenchBlockEntity(pos, s); }

    @Override
    @SuppressWarnings("deprecation")
    public InteractionResult use(BlockState s, Level l, BlockPos pos, Player p, InteractionHand hand, BlockHitResult hit) {
        BlockPos master = masterPos(s, pos);
        if (!(l.getBlockEntity(master) instanceof HwBenchBlockEntity)) return InteractionResult.PASS;
        if (l.isClientSide) DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.modtek.hardware.client.HwBenchScreen.open(master));
        return InteractionResult.sidedSuccess(l.isClientSide);
    }

    @Override
    public void onRemove(BlockState s, Level l, BlockPos pos, BlockState now, boolean moving) {
        if (!s.is(now.getBlock()) && !l.isClientSide && l.getBlockEntity(pos) instanceof HwBenchBlockEntity be) be.refund().forEach(x -> Block.popResource(l, pos, x));
        super.onRemove(s, l, pos, now, moving);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable BlockGetter level, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.translatable("tooltip.modtek.hw_bench").withStyle(ChatFormatting.AQUA));
    }
}
