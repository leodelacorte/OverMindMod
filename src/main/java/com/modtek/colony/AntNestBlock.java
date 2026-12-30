package com.modtek.colony;

import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

/** Clique com uma formiga para ela entrar; de mao vazia ve a colonia; agachado de mao vazia tira uma. */
public class AntNestBlock extends Block implements EntityBlock {
    public AntNestBlock(Properties p) { super(p); }

    @Override
    @SuppressWarnings("deprecation")
    public InteractionResult use(BlockState s, Level l, BlockPos pos, Player p, InteractionHand hand, BlockHitResult hit) {
        if (hand != InteractionHand.MAIN_HAND || !(l.getBlockEntity(pos) instanceof AntNestBlockEntity nest)) return InteractionResult.PASS;
        ItemStack held = p.getItemInHand(hand);
        boolean motor = held.is(com.modtek.core.ModItems.DRIVE_MOTOR.get());
        if (!held.isEmpty() && !motor && !(held.getItem() instanceof AntItem)) return InteractionResult.PASS;
        if (!l.isClientSide) {
            if (held.getItem() instanceof AntItem ant) {
                if (nest.addAnt(ant.spec(held)) && !p.getAbilities().instabuild) held.shrink(1);
            } else if (motor) {
                if (nest.expand() && !p.getAbilities().instabuild) held.shrink(1);
            } else if (p.isShiftKeyDown()) {
                ItemStack back = nest.removeAnt();
                if (!back.isEmpty() && !p.getInventory().add(back)) p.drop(back, false);
            }
            p.displayClientMessage(nest.report(), true);
        }
        return InteractionResult.sidedSuccess(l.isClientSide);
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onRemove(BlockState s, Level l, BlockPos pos, BlockState now, boolean moved) {
        if (!s.is(now.getBlock()) && l.getBlockEntity(pos) instanceof AntNestBlockEntity nest) nest.dismiss();
        super.onRemove(s, l, pos, now, moved);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable BlockGetter level, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.translatable("tooltip.modtek.ant_nest").withStyle(ChatFormatting.AQUA));
    }

    @Nullable
    @Override
    public <T extends BlockEntity> net.minecraft.world.level.block.entity.BlockEntityTicker<T> getTicker(Level l, BlockState s,
            net.minecraft.world.level.block.entity.BlockEntityType<T> t) {
        return l.isClientSide || t != com.modtek.core.ModBlockEntities.ANT_NEST.get() ? null : (lv, p, st, be) -> ((AntNestBlockEntity) be).tick();
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState s) { return new AntNestBlockEntity(pos, s); }
}
