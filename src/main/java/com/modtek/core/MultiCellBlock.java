package com.modtek.core;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.PushReaction;

import javax.annotation.Nullable;
import java.util.Map;

/**
 * Bloco que ocupa varias casas e se comporta como um so: e posto e quebrado inteiro, e so a casa mestra tem block entity
 * e modelo (o desenho dela passa por cima das outras). O item cai da casa que foi quebrada, uma vez.
 */
public abstract class MultiCellBlock extends HorizontalDirectionalBlock implements EntityBlock {
    protected MultiCellBlock(Properties props) { super(props); }

    public abstract boolean isMaster(BlockState s);

    /** Onde esta a casa mestra, vista da casa {@code pos}. */
    public abstract BlockPos masterPos(BlockState s, BlockPos pos);

    /** Todas as casas (a mestra tambem), com o estado de cada uma, em volta da mestra. */
    public abstract Map<BlockPos, BlockState> cells(BlockState s, BlockPos master);

    /** A casa mestra quando o jogador clica em {@code clicked} virado para {@code look}. */
    protected BlockPos masterFor(BlockPos clicked, Direction look) { return clicked; }

    @Nullable
    protected abstract BlockEntity newMaster(BlockPos pos, BlockState state);

    @Nullable
    @Override
    public final BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return isMaster(state) ? newMaster(pos, state) : null; }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext c) {
        Direction look = c.getHorizontalDirection();
        BlockPos at = c.getClickedPos();
        Map<BlockPos, BlockState> all = cells(defaultBlockState().setValue(FACING, look.getOpposite()), masterFor(at, look));
        Level level = c.getLevel();
        for (BlockPos p : all.keySet()) {
            if (level.isOutsideBuildHeight(p) || !level.getWorldBorder().isWithinBounds(p) || !level.getBlockState(p).canBeReplaced(c)) {
                if (level.isClientSide && c.getPlayer() != null)
                    c.getPlayer().displayClientMessage(net.minecraft.network.chat.Component.translatable("message.modtek.multicell.space", getName(), size()).withStyle(net.minecraft.ChatFormatting.GOLD), true);
                return null;
            }
        }
        return all.get(at);
    }

    /** Medida que aparece no aviso de falta de espaco. */
    protected abstract String size();

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide) fill(level, state, masterPos(state, pos));
    }

    /** Poe as casas que faltam. Falso (sem mexer em nada) se alguma estiver ocupada. */
    public boolean fill(Level level, BlockState state, BlockPos master) {
        Map<BlockPos, BlockState> all = cells(state, master);
        for (var e : all.entrySet()) {
            BlockState now = level.getBlockState(e.getKey());
            if (now != e.getValue() && !now.canBeReplaced()) return false;
        }
        for (var e : all.entrySet()) if (level.getBlockState(e.getKey()) != e.getValue()) level.setBlock(e.getKey(), e.getValue(), Block.UPDATE_ALL);
        return true;
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState now, boolean moved) {
        if (!state.is(now.getBlock()) && !level.isClientSide) {
            for (var e : cells(state, masterPos(state, pos)).entrySet())
                if (!e.getKey().equals(pos) && level.getBlockState(e.getKey()) == e.getValue()) level.setBlock(e.getKey(), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        }
        super.onRemove(state, level, pos, now, moved);
    }

    @Override
    public PushReaction getPistonPushReaction(BlockState s) { return PushReaction.BLOCK; }

    @Override
    public BlockState rotate(BlockState s, Rotation r) { return s.setValue(FACING, r.rotate(s.getValue(FACING))); }

    @Override
    @SuppressWarnings("deprecation")
    public BlockState mirror(BlockState s, Mirror m) { return s.rotate(m.getRotation(s.getValue(FACING))); }
}
