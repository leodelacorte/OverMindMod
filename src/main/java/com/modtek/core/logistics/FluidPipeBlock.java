package com.modtek.core.logistics;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import javax.annotation.Nullable;

import com.modtek.core.ModBlockEntities;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.common.capabilities.ForgeCapabilities;

/**
 * Tubo de Fluido: conecta tanques e portas de fluido (ForgeCapabilities.FLUID_HANDLER).
 * Agache e clique com a mao vazia na face para alternar Normal -> Extrair (ciano) -> Travado.
 */
public class FluidPipeBlock extends Block implements EntityBlock {
    public static final Map<Direction, EnumProperty<PipeMode>> ARMS = new EnumMap<>(Direction.class);
    private static final VoxelShape CORE = Block.box(4.4, 4.4, 4.4, 11.6, 11.6, 11.6);
    private static final Map<Direction, VoxelShape> ARM_SHAPES = new EnumMap<>(Direction.class);

    static {
        for (Direction d : Direction.values()) ARMS.put(d, EnumProperty.create(d.getSerializedName(), PipeMode.class));
        ARM_SHAPES.put(Direction.DOWN, Block.box(5, 0, 5, 11, 4.4, 11));
        ARM_SHAPES.put(Direction.UP, Block.box(5, 11.6, 5, 11, 16, 11));
        ARM_SHAPES.put(Direction.NORTH, Block.box(5, 5, 0, 11, 11, 4.4));
        ARM_SHAPES.put(Direction.SOUTH, Block.box(5, 5, 11.6, 11, 11, 16));
        ARM_SHAPES.put(Direction.WEST, Block.box(0, 5, 5, 4.4, 11, 11));
        ARM_SHAPES.put(Direction.EAST, Block.box(11.6, 5, 5, 16, 11, 11));
    }

    public FluidPipeBlock(Properties props) {
        super(props);
        BlockState s = stateDefinition.any();
        for (EnumProperty<PipeMode> p : ARMS.values()) s = s.setValue(p, PipeMode.NONE);
        registerDefaultState(s);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        ARMS.values().forEach(builder::add);
    }

    private static boolean canConnect(BlockGetter level, BlockPos pos, Direction sideIntoNeighbor) {
        BlockState ns = level.getBlockState(pos);
        if (ns.getBlock() instanceof FluidPipeBlock) return true;
        BlockEntity be = level.getBlockEntity(pos);
        return be != null && be.getCapability(ForgeCapabilities.FLUID_HANDLER, sideIntoNeighbor.getOpposite()).isPresent();
    }

    private BlockState updateArms(BlockGetter level, BlockPos pos, BlockState state) {
        for (Direction d : Direction.values()) {
            PipeMode cur = state.getValue(ARMS.get(d));
            if (cur == PipeMode.LOCKED) continue;
            boolean ok = canConnect(level, pos.relative(d), d);
            state = state.setValue(ARMS.get(d), ok ? (cur == PipeMode.EXTRACT ? PipeMode.EXTRACT : PipeMode.NORMAL) : PipeMode.NONE);
        }
        return state;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return updateArms(ctx.getLevel(), ctx.getClickedPos(), defaultBlockState());
    }

    @Override
    @SuppressWarnings("deprecation")
    public BlockState updateShape(BlockState state, Direction dir, BlockState neighbor, LevelAccessor level, BlockPos pos, BlockPos npos) {
        PipeMode cur = state.getValue(ARMS.get(dir));
        if (cur == PipeMode.LOCKED) return state;
        boolean ok = canConnect(level, npos, dir);
        return state.setValue(ARMS.get(dir), ok ? (cur == PipeMode.EXTRACT ? PipeMode.EXTRACT : PipeMode.NORMAL) : PipeMode.NONE);
    }

    @Override
    @SuppressWarnings("deprecation")
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (player.isShiftKeyDown() && player.getItemInHand(hand).isEmpty()) {
            Direction d = hit.getDirection();
            if (!canConnect(level, pos.relative(d), d)) return InteractionResult.PASS;
            if (!level.isClientSide) {
                PipeMode next = state.getValue(ARMS.get(d)).toggle();
                level.setBlock(pos, state.setValue(ARMS.get(d), next), Block.UPDATE_ALL);
                player.displayClientMessage(Component.translatable("message.modtek.pipe.mode", d.getName(), next.getSerializedName()), true);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        return InteractionResult.PASS;
    }

    @Override
    @SuppressWarnings("deprecation")
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        VoxelShape v = CORE;
        for (Direction d : Direction.values()) {
            if (state.getValue(ARMS.get(d)).connects()) v = Shapes.or(v, ARM_SHAPES.get(d));
        }
        return v;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new FluidPipeBlockEntity(pos, state);
    }

    @Nullable
    @Override
    @SuppressWarnings("unchecked")
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide || type != ModBlockEntities.FLUID_PIPE.get()) return null;
        return (lvl, p, st, be) -> ((FluidPipeBlockEntity) be).serverTick(lvl, p, st);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable BlockGetter level, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.translatable("tooltip.modtek.fluid_pipe").withStyle(ChatFormatting.GRAY));
        tip.add(Component.translatable("tooltip.modtek.pipe.toggle").withStyle(ChatFormatting.AQUA));
    }
}
