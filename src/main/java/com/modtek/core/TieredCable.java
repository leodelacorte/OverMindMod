package com.modtek.core;

import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;

/**
 * Cabo com nivel (1 a 4): Cabo de Energia, Cabo de Rede e Fibra Optica. Niveis da mesma familia (mesma classe) se
 * emendam; a rede anda no ritmo do nivel mais fraco. Clicar num cabo colocado com um cabo de nivel MAIOR da mesma
 * familia troca na hora (mantem as ligacoes) e devolve o antigo.
 */
public interface TieredCable {
    int tier();

    /** Upgrade no mundo; chamado pelo use() de cada bloco de cabo. */
    static InteractionResult tryUpgrade(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        if (!(held.getItem() instanceof BlockItem bi) || !(state.getBlock() instanceof TieredCable cur)) return InteractionResult.PASS;
        Block nb = bi.getBlock();
        if (nb.getClass() != state.getBlock().getClass() || !(nb instanceof TieredCable next) || next.tier() <= cur.tier()) {
            return InteractionResult.PASS;
        }
        if (level.isClientSide) return InteractionResult.SUCCESS;
        BlockState ns = nb.defaultBlockState();
        for (Property<?> p : state.getProperties()) ns = copy(state, ns, p);
        level.setBlock(pos, ns, Block.UPDATE_ALL);
        if (!player.getAbilities().instabuild) {
            held.shrink(1);
            ItemStack old = new ItemStack(state.getBlock().asItem());
            if (!player.getInventory().add(old)) player.drop(old, false);
        }
        level.playSound(null, pos, SoundEvents.ITEM_FRAME_ADD_ITEM, SoundSource.BLOCKS, 0.8f, 0.8f + 0.15f * next.tier());
        return InteractionResult.CONSUME;
    }

    private static <T extends Comparable<T>> BlockState copy(BlockState from, BlockState to, Property<T> p) {
        return to.hasProperty(p) ? to.setValue(p, from.getValue(p)) : to;
    }
}
