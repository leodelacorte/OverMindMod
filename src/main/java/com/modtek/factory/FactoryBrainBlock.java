package com.modtek.factory;

import java.util.List;

import com.modtek.core.ModBlockEntities;
import com.modtek.datacenter.DataLinkBlock;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import org.jetbrains.annotations.Nullable;

/** Cerebro da Fabrica. Entra na rede de dados (fibra ou encostado no rack) e leva o que aprendeu quando e quebrado. */
public class FactoryBrainBlock extends BaseEntityBlock implements DataLinkBlock {
    private static final VoxelShape SHAPE = Shapes.or(box(0, 0, 0, 16, 9, 16), box(2, 9, 2, 14, 12, 14), box(3, 12, 3, 13, 28, 13));

    public FactoryBrainBlock(Properties p) { super(p); }

    @Override
    public RenderShape getRenderShape(BlockState s) { return RenderShape.MODEL; }

    @Override
    @SuppressWarnings("deprecation")
    public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) { return SHAPE; }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState s) { return new FactoryBrainBlockEntity(pos, s); }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level l, BlockState s, BlockEntityType<T> type) {
        return createTickerHelper(type, ModBlockEntities.FACTORY_BRAIN.get(), l.isClientSide ? (a, b, c, be) -> be.clientTick() : (a, b, c, be) -> be.tick());
    }

    @Override
    @SuppressWarnings("deprecation")
    public boolean triggerEvent(BlockState s, Level l, BlockPos pos, int id, int v) {
        BlockEntity be = l.getBlockEntity(pos);
        return be != null && be.triggerEvent(id, v);
    }

    @Override
    @SuppressWarnings("deprecation")
    public InteractionResult use(BlockState s, Level l, BlockPos pos, Player p, InteractionHand hand, BlockHitResult hit) {
        if (l.isClientSide) DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.modtek.factory.client.FactoryBrainScreen.open(pos));
        return InteractionResult.sidedSuccess(l.isClientSide);
    }

    /** O item guarda a pratica: mudar a fabrica de lugar nao apaga nada. */
    private static ItemStack withMind(ItemStack s, @Nullable BlockEntity be) {
        if (!(be instanceof FactoryBrainBlockEntity b) || b.known().isEmpty()) return s;
        CompoundTag t = new CompoundTag();
        t.put("Learned", b.knowledge());
        s.getOrCreateTag().put(BlockItem.BLOCK_ENTITY_TAG, t);
        return s;
    }

    @Override
    @SuppressWarnings("deprecation")
    public List<ItemStack> getDrops(BlockState s, LootParams.Builder b) {
        List<ItemStack> out = super.getDrops(s, b);
        out.stream().filter(i -> i.is(asItem())).forEach(i -> withMind(i, b.getOptionalParameter(LootContextParams.BLOCK_ENTITY)));
        return out;
    }

    /** No criativo nada cai: solta o item so se ele ja sabe alguma coisa. */
    @Override
    public void playerWillDestroy(Level l, BlockPos pos, BlockState s, Player p) {
        if (!l.isClientSide && p.isCreative() && l.getBlockEntity(pos) instanceof FactoryBrainBlockEntity b && !b.known().isEmpty())
            l.addFreshEntity(new ItemEntity(l, pos.getX() + .5, pos.getY() + .5, pos.getZ() + .5, withMind(new ItemStack(this), b)));
        super.playerWillDestroy(l, pos, s, p);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable BlockGetter level, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.translatable("tooltip.modtek.factory_brain").withStyle(ChatFormatting.LIGHT_PURPLE));
        CompoundTag t = BlockItem.getBlockEntityData(stack);
        if (t == null) return;
        CompoundTag l = t.getCompound("Learned");
        long master = l.getAllKeys().stream().filter(k -> FactoryBrainBlockEntity.levelOf(l.getInt(k)) == FactoryBrainBlockEntity.MASTER).count();
        tip.add(Component.translatable("tooltip.modtek.factory_brain.knows", l.size(), master).withStyle(ChatFormatting.GRAY));
    }
}
