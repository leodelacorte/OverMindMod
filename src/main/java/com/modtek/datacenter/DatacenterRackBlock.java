package com.modtek.datacenter;

import javax.annotation.Nullable;

import com.modtek.core.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.network.NetworkHooks;

/** Rack de Servidor 1x1 empilhavel: FACING + POWERED (ligado) + POPULATED (tem alguma peca). Porta de vidro na frente. */
public class DatacenterRackBlock extends HorizontalDirectionalBlock implements EntityBlock, DataLinkBlock {

    /** Pixels de dados subindo enquanto liga (so cliente; a opcao "particulas" reduz). */
    @Override
    public void animateTick(net.minecraft.world.level.block.state.BlockState state, net.minecraft.world.level.Level level,
                            net.minecraft.core.BlockPos pos, net.minecraft.util.RandomSource r) {
        if (!(state.getValue(POWERED)) || r.nextInt(3) != 0) return;
        level.addParticle(com.modtek.core.ModParticles.DATA_PIXEL.get(), pos.getX() + .2 + r.nextDouble() * .6, pos.getY() + .9,
                pos.getZ() + .2 + r.nextDouble() * .6, 0, .02, 0);
    }

    /** Colisao gerada do proprio modelo (tools/gerar_formas.py). */
    @Override
    public net.minecraft.world.phys.shapes.VoxelShape getShape(BlockState state, net.minecraft.world.level.BlockGetter level,
            net.minecraft.core.BlockPos pos, net.minecraft.world.phys.shapes.CollisionContext ctx) {
        return com.modtek.core.ModelShapes.get(net.minecraftforge.registries.ForgeRegistries.BLOCKS.getKey(this).getPath(), state);
    }
    public static final BooleanProperty POWERED = BooleanProperty.create("powered");
    public static final BooleanProperty POPULATED = BooleanProperty.create("populated");

    public DatacenterRackBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(POWERED, false).setValue(POPULATED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, POWERED, POPULATED);
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new DatacenterRackBlockEntity(pos, state);
    }

    @Nullable
    @Override
    @SuppressWarnings("unchecked")
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide || type != ModBlockEntities.DATACENTER_RACK.get()) return null;
        return (lvl, p, st, be) -> ((DatacenterRackBlockEntity) be).serverTick(lvl);
    }

    @Override
    @SuppressWarnings("deprecation")
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!level.isClientSide && player instanceof ServerPlayer sp && level.getBlockEntity(pos) instanceof DatacenterRackBlockEntity be) {
            NetworkHooks.openScreen(sp, be, pos);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moving) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof DatacenterRackBlockEntity be) be.dropContents(level);
        super.onRemove(state, level, pos, newState, moving);
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    public void appendHoverText(net.minecraft.world.item.ItemStack stack, @Nullable net.minecraft.world.level.BlockGetter level,
                                java.util.List<net.minecraft.network.chat.Component> tip, net.minecraft.world.item.TooltipFlag flag) {
        tip.add(net.minecraft.network.chat.Component.translatable("tooltip.modtek.rack.req").withStyle(net.minecraft.ChatFormatting.GRAY));
        tip.add(net.minecraft.network.chat.Component.translatable("tooltip.modtek.rack.cool").withStyle(net.minecraft.ChatFormatting.AQUA));
    }

    @Override
    public BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }
}
