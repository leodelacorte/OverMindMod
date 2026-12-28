package com.modtek.core.logistics;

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
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;

import javax.annotation.Nullable;
import java.util.List;

/** Tambor de Armazenamento. Com item na mao: guarda. Mao vazia: tira uma pilha. Agachado de mao vazia: conta. */
public class ItemDrumBlock extends com.modtek.core.FacingShapeBlock implements EntityBlock {
    public final int stacks;

    public ItemDrumBlock(Properties props, int stacks) {
        super(props, stacks > 64 ? px(0, 0, 0, 16, 16, 16) : px(1, 0, 1, 15, 16, 15));
        this.stacks = stacks;
    }

    @Override
    @SuppressWarnings("deprecation")
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof ItemDrumBlockEntity be)) return InteractionResult.PASS;
        ItemStack held = player.getItemInHand(hand);
        if (held.getItem() instanceof com.modtek.core.item.EngineeringWrenchItem) return InteractionResult.PASS;     // gira, nao guarda a chave
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (!held.isEmpty()) {
            player.setItemInHand(hand, be.insertItem(0, held.copy(), false));
        } else if (!player.isShiftKeyDown()) {
            ItemStack out = be.extractItem(0, 64, false);
            if (!out.isEmpty()) player.getInventory().placeItemBackInInventory(out);
        }
        player.displayClientMessage(be.count() == 0 ? Component.translatable("message.modtek.drum.empty")
                : Component.translatable("message.modtek.drum.count", be.type().getHoverName(), be.count(), be.capacity()), true);
        return InteractionResult.CONSUME;
    }

    @Override
    @SuppressWarnings("deprecation")
    public List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        ItemStack stack = new ItemStack(this);
        if (params.getOptionalParameter(LootContextParams.BLOCK_ENTITY) instanceof ItemDrumBlockEntity be && be.count() > 0) {
            be.saveToItem(stack);
        }
        return List.of(stack);
    }

    /** Manda o conteudo para quem ve o bloco, no maximo a cada 5 ticks (tubos mexem no tambor o tempo todo). */
    @Override
    @SuppressWarnings("deprecation")
    public void tick(BlockState state, net.minecraft.server.level.ServerLevel level, BlockPos pos, net.minecraft.util.RandomSource r) {
        level.sendBlockUpdated(pos, state, state, 2);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ItemDrumBlockEntity(pos, state);
    }

    @Override
    @SuppressWarnings("deprecation")
    public boolean hasAnalogOutputSignal(BlockState state) { return true; }

    @Override
    @SuppressWarnings("deprecation")
    public int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof ItemDrumBlockEntity be ? be.signal() : 0;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable BlockGetter level, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.translatable("tooltip.modtek.drum", stacks).withStyle(ChatFormatting.GRAY));
        var tag = stack.getTagElement("BlockEntityTag");
        if (tag != null) {
            ItemStack type = ItemStack.of(tag.getCompound("Type"));
            if (!type.isEmpty()) tip.add(Component.literal(tag.getInt("Count") + "x ").append(type.getHoverName()).withStyle(ChatFormatting.AQUA));
        }
    }
}
