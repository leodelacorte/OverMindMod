package com.modtek.ai.bench;

import com.modtek.core.ModBlockEntities;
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
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Bancada Neural, 4 de largura por 2 de altura: aqui o jogador faz chips e o Nucleo da IA com a propria mao.
 * Casas: X 0..3 da esquerda para a direita de quem olha a frente; a mestra e X 1. O cabo de FE entra atras dela.
 */
public class NeuralBenchBlock extends MultiCellBlock {
    public static final IntegerProperty X = IntegerProperty.create("x", 0, 3), Y = IntegerProperty.create("y", 0, 1);
    private final Map<BlockState, VoxelShape> shapes = new HashMap<>();

    public NeuralBenchBlock(Properties props) {
        super(props);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(X, 1).setValue(Y, 0));
        VoxelShape low = Shapes.or(Block.box(0, 12, 0, 16, 14, 16), Block.box(0, 0, 8, 16, 12, 16)), high = Block.box(0, 0, 13, 16, 16, 16);
        for (BlockState s : stateDefinition.getPossibleStates()) shapes.put(s, ShapeUtil.rotateFromNorth(s.getValue(Y) == 0 ? low : high, s.getValue(FACING)));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(FACING, X, Y); }

    @Override
    @SuppressWarnings("deprecation")
    public VoxelShape getShape(BlockState s, BlockGetter level, BlockPos pos, CollisionContext c) { return shapes.get(s); }

    @Override
    public boolean isMaster(BlockState s) { return s.getValue(X) == 1 && s.getValue(Y) == 0; }

    private static BlockPos offset(BlockPos from, Direction facing, int x, int y) { return from.relative(facing.getCounterClockWise(), x).above(y); }

    @Override
    public BlockPos masterPos(BlockState s, BlockPos pos) { return offset(pos, s.getValue(FACING), 1 - s.getValue(X), -s.getValue(Y)); }

    @Override
    public Map<BlockPos, BlockState> cells(BlockState s, BlockPos master) {
        Map<BlockPos, BlockState> out = new LinkedHashMap<>();
        for (int y = 0; y < 2; y++) for (int x = 0; x < 4; x++) out.put(offset(master, s.getValue(FACING), x - 1, y), s.setValue(X, x).setValue(Y, y));
        return out;
    }

    @Override
    protected String size() { return "4x2x1"; }

    @Override
    protected BlockEntity newMaster(BlockPos pos, BlockState state) { return new NeuralBenchBlockEntity(pos, state); }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide || type != ModBlockEntities.NEURAL_BENCH.get() ? null : (l, p, s, be) -> ((NeuralBenchBlockEntity) be).serverTick();
    }

    @Override
    @SuppressWarnings("deprecation")
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!(level.getBlockEntity(masterPos(state, pos)) instanceof NeuralBenchBlockEntity be)) return InteractionResult.PASS;
        if (level.isClientSide) DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.modtek.ai.bench.client.BenchScreen.open(be));
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState now, boolean moved) {
        if (!state.is(now.getBlock()) && !level.isClientSide && level.getBlockEntity(pos) instanceof NeuralBenchBlockEntity be) be.refund().forEach(s -> Block.popResource(level, pos, s));
        super.onRemove(state, level, pos, now, moved);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable BlockGetter level, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.translatable("tooltip.modtek.neural_bench").withStyle(ChatFormatting.AQUA));
        tip.add(Component.translatable("tooltip.modtek.neural_bench.power").withStyle(ChatFormatting.GRAY));
    }
}
