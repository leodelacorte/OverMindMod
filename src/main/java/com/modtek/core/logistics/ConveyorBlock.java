package com.modtek.core.logistics;

import com.modtek.core.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/** Esteira a FE: leva os itens a vista, na direcao em que o jogador olhava. FACING = para onde anda. */
public class ConveyorBlock extends HorizontalDirectionalBlock implements EntityBlock {
    public static final BooleanProperty RUNNING = BooleanProperty.create("running");
    /** Altura da lona, em blocos. */
    public static final double TOP = 7 / 16.0;
    private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 7, 16);

    public ConveyorBlock(Properties p) {
        super(p);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(RUNNING, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(FACING, RUNNING); }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext c) { return defaultBlockState().setValue(FACING, c.getHorizontalDirection()); }

    @Override
    @SuppressWarnings("deprecation")
    public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) { return SHAPE; }

    @Override
    public RenderShape getRenderShape(BlockState s) { return RenderShape.MODEL; }

    @Override
    public BlockState rotate(BlockState s, Rotation r) { return s.setValue(FACING, r.rotate(s.getValue(FACING))); }

    @Override
    @SuppressWarnings("deprecation")
    public BlockState mirror(BlockState s, Mirror m) { return s.rotate(m.getRotation(s.getValue(FACING))); }

    /** Mao cheia: poe o item na lona. Mao vazia: pega o item que esta passando. */
    @Override
    @SuppressWarnings("deprecation")
    public InteractionResult use(BlockState s, Level l, BlockPos pos, Player p, InteractionHand hand, BlockHitResult hit) {
        if (hand != InteractionHand.MAIN_HAND || !(l.getBlockEntity(pos) instanceof ConveyorBlockEntity be)) return InteractionResult.PASS;
        ItemStack held = p.getItemInHand(hand);
        if (held.getItem() instanceof net.minecraft.world.item.BlockItem bi && bi.getBlock() instanceof ConveyorBlock) return InteractionResult.PASS;   // continuar a linha
        if (l.isClientSide) return InteractionResult.SUCCESS;
        if (held.isEmpty()) {
            ItemStack got = be.takeLast();
            if (got.isEmpty()) return InteractionResult.PASS;
            p.getInventory().placeItemBackInInventory(got);
        } else {
            ItemStack left = be.offer(held.copy(), .5f, 0f, false);
            if (left.getCount() == held.getCount()) return InteractionResult.PASS;
            if (!p.getAbilities().instabuild) p.setItemInHand(hand, left);
        }
        return InteractionResult.CONSUME;
    }

    /** Item caido em cima entra na linha; gente e bicho sao levados. */
    @Override
    public void stepOn(Level l, BlockPos pos, BlockState s, Entity e) {
        if (!(l.getBlockEntity(pos) instanceof ConveyorBlockEntity be)) return;
        if (e instanceof ItemEntity it) {
            if (l.isClientSide || !it.isAlive() || it.tickCount < 5) return;
            ItemStack left = be.offer(it.getItem().copy(), .5f, 0f, false);
            if (left.isEmpty()) it.discard();
            else it.setItem(left);
        } else if (s.getValue(RUNNING) && !e.isShiftKeyDown()) {
            Direction d = s.getValue(FACING);
            e.setDeltaMovement(e.getDeltaMovement().add(d.getStepX() * .035, 0, d.getStepZ() * .035));
        }
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onRemove(BlockState s, Level l, BlockPos pos, BlockState now, boolean moved) {
        if (!s.is(now.getBlock()) && l.getBlockEntity(pos) instanceof ConveyorBlockEntity be) be.dropAll();
        super.onRemove(s, l, pos, now, moved);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable BlockGetter level, java.util.List<net.minecraft.network.chat.Component> tip, net.minecraft.world.item.TooltipFlag flag) {
        tip.add(net.minecraft.network.chat.Component.translatable("tooltip.modtek.conveyor").withStyle(net.minecraft.ChatFormatting.GRAY));
        tip.add(net.minecraft.network.chat.Component.translatable("tooltip.modtek.conveyor.power").withStyle(net.minecraft.ChatFormatting.GOLD));
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState s) { return new ConveyorBlockEntity(pos, s); }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level l, BlockState s, BlockEntityType<T> t) {
        return t != ModBlockEntities.CONVEYOR.get() ? null : (lv, p, st, be) -> ((ConveyorBlockEntity) be).tick();
    }
}
