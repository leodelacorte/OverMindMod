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
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/** Clique com a peca de encaixe (bobina, eixo ou rolamento) para escolher a etapa. Agachado de mao vazia limpa. */
public class AntBenchBlock extends Block implements EntityBlock {
    private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 12, 16);

    public AntBenchBlock(Properties p) { super(p); }

    @Override
    @SuppressWarnings("deprecation")
    public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) { return SHAPE; }

    @Override
    @SuppressWarnings("deprecation")
    public InteractionResult use(BlockState s, Level l, BlockPos pos, Player p, InteractionHand hand, BlockHitResult hit) {
        if (hand != InteractionHand.MAIN_HAND || !(l.getBlockEntity(pos) instanceof AntBenchBlockEntity bench)) return InteractionResult.PASS;
        ItemStack held = p.getItemInHand(hand);
        LineRecipes.Step pick = LineRecipes.byPart(held, bench.step());
        if (!held.isEmpty() && pick == null) return InteractionResult.PASS;
        if (!l.isClientSide) {
            if (pick != null) bench.setStep(pick);
            else if (p.isShiftKeyDown()) bench.setStep(null);
            LineRecipes.Step r = bench.step();
            p.displayClientMessage(r == null ? Component.translatable("message.modtek.bench.empty")
                    : Component.translatable("message.modtek.bench.state", r.baseItem().getDescription(), r.count(), r.partItem().getDescription(), r.resultItem().getDescription()), true);
        }
        return InteractionResult.sidedSuccess(l.isClientSide);
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onRemove(BlockState s, Level l, BlockPos pos, BlockState now, boolean moved) {
        if (!s.is(now.getBlock()) && l.getBlockEntity(pos) instanceof AntBenchBlockEntity bench) bench.dropInside();
        super.onRemove(s, l, pos, now, moved);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable BlockGetter level, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.translatable("tooltip.modtek.ant_bench").withStyle(ChatFormatting.AQUA));
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState s) { return new AntBenchBlockEntity(pos, s); }
}
