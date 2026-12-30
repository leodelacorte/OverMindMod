package com.modtek.factory;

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
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import org.jetbrains.annotations.Nullable;

/** O Armazem Central e a Estante. */
public class StorageBlock extends BaseEntityBlock {
    private final boolean shelf;

    public StorageBlock(Properties p, boolean shelf) {
        super(p);
        this.shelf = shelf;
    }

    @Override
    @Nullable
    public <T extends BlockEntity> net.minecraft.world.level.block.entity.BlockEntityTicker<T> getTicker(Level l, BlockState s,
            net.minecraft.world.level.block.entity.BlockEntityType<T> type) {
        if (l.isClientSide || shelf) return null;
        return createTickerHelper(type, com.modtek.core.ModBlockEntities.WAREHOUSE.get(), (lv, p, st, be) -> be.tick());
    }

    @Override
    public RenderShape getRenderShape(BlockState s) { return RenderShape.MODEL; }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState s) { return shelf ? new ShelfBlockEntity(pos, s) : new WarehouseBlockEntity(pos, s); }

    @Override
    @SuppressWarnings("deprecation")
    public InteractionResult use(BlockState s, Level l, BlockPos pos, Player p, InteractionHand hand, BlockHitResult hit) {
        if (shelf) {
            if (!l.isClientSide && l.getBlockEntity(pos) instanceof ShelfBlockEntity be) {
                int used = 0;
                for (int i = 0; i < be.items.getSlots(); i++) if (!be.items.getStackInSlot(i).isEmpty()) used++;
                p.displayClientMessage(Component.translatable("message.modtek.shelf", used, ShelfBlockEntity.SLOTS), true);
            }
        } else if (l.isClientSide) DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.modtek.factory.client.WarehouseScreen.open(pos));
        return InteractionResult.sidedSuccess(l.isClientSide);
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onRemove(BlockState s, Level l, BlockPos pos, BlockState now, boolean moving) {
        if (!s.is(now.getBlock()) && l.getBlockEntity(pos) instanceof ShelfBlockEntity be)
            for (int i = 0; i < be.items.getSlots(); i++) Block.popResource(l, pos, be.items.getStackInSlot(i));
        super.onRemove(s, l, pos, now, moving);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable BlockGetter level, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.translatable(shelf ? "tooltip.modtek.shelf" : "tooltip.modtek.warehouse").withStyle(ChatFormatting.AQUA));
    }
}
