package com.modtek.powers.echo;

import com.modtek.datacenter.DataLinkBlock;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import javax.annotation.Nullable;

/**
 * Bobina de Eco (Pilar 3, fabrica): clique com um Disco de Cristal gravado poe o disco; o Eco toca em ciclo. Agachar
 * com a mao vazia tira o disco; clique com a mao vazia mostra o estado. E no da rede de dados (RAM = vagas de Eco).
 */
public class EchoCoilBlock extends Block implements EntityBlock, DataLinkBlock {
    private static final VoxelShape SHAPE = Block.box(1, 0, 1, 15, 14, 15);

    public EchoCoilBlock(Properties p) {
        super(p);
    }

    @Override
    @SuppressWarnings("deprecation")
    public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
        return SHAPE;
    }

    @Override
    @SuppressWarnings("deprecation")
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (level.isClientSide || !(level.getBlockEntity(pos) instanceof EchoCoilBlockEntity be)) return InteractionResult.sidedSuccess(level.isClientSide);
        ItemStack held = player.getItemInHand(hand);
        if (held.getItem() instanceof EchoDiscItem) {
            if (be.insert(held)) held.shrink(1);
            else player.displayClientMessage(Component.translatable("message.modtek.coil.cant").withStyle(ChatFormatting.RED), true);
        } else if (held.isEmpty() && player.isShiftKeyDown()) {
            ItemStack d = be.eject();
            if (!d.isEmpty()) player.getInventory().placeItemBackInInventory(d);
        } else {
            player.displayClientMessage(be.statusLine(), true);
        }
        return InteractionResult.CONSUME;
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState ns, boolean moved) {
        if (!state.is(ns.getBlock()) && level.getBlockEntity(pos) instanceof EchoCoilBlockEntity be) be.dropAll();
        super.onRemove(state, level, pos, ns, moved);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new EchoCoilBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return (l, p, s, be) -> {
            if (be instanceof EchoCoilBlockEntity c) {
                if (l.isClientSide) c.clientTick();
                else c.serverTick(l);
            }
        };
    }
}
