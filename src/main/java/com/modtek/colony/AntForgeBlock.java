package com.modtek.colony;

import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import org.jetbrains.annotations.Nullable;

/** A Forja de Formigas: escolhe classe, material e tamanho numa tela e paga com os itens da mochila. */
public class AntForgeBlock extends Block {
    public AntForgeBlock(Properties p) { super(p); }

    @Override
    @SuppressWarnings("deprecation")
    public InteractionResult use(BlockState s, Level l, BlockPos pos, Player p, InteractionHand hand, BlockHitResult hit) {
        if (l.isClientSide) DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.modtek.colony.client.AntForgeScreen.open(pos));
        return InteractionResult.sidedSuccess(l.isClientSide);
    }

    /** O preco: lingotes do material conforme o tamanho, 1 redstone, e 1 ouro para a montadora. */
    public static List<Cost> cost(AntSpec a) {
        List<Cost> out = new java.util.ArrayList<>();
        out.add(new Cost(a.material().ingot, a.size().ingots));
        out.add(new Cost("forge:dusts/redstone", 1));
        if (a.role() == AntRole.ASSEMBLER) out.add(new Cost("forge:ingots/gold", 1));
        if (a.role() == AntRole.SOLDIER) out.add(new Cost("forge:gems/amethyst", 1));
        return out;
    }

    public record Cost(String tag, int count) {
        public boolean matches(ItemStack s) { return s.is(ItemTags.create(new net.minecraft.resources.ResourceLocation(tag))); }

        public int have(Player p) {
            int n = 0;
            for (ItemStack s : p.getInventory().items) if (matches(s)) n += s.getCount();
            return n;
        }

        public Component label() { return Component.translatable("gui.modtek.ant.cost." + tag.substring(tag.lastIndexOf('/') + 1), count); }
    }

    /** No servidor: confere tudo, cobra e entrega. */
    public static boolean forge(ServerPlayer p, AntSpec a) {
        List<Cost> cost = cost(a);
        boolean free = p.getAbilities().instabuild;
        if (!free && cost.stream().anyMatch(c -> c.have(p) < c.count())) return false;
        if (!free) for (Cost c : cost) {
            int left = c.count();
            for (ItemStack s : p.getInventory().items) {
                if (left == 0) break;
                if (!c.matches(s)) continue;
                int n = Math.min(left, s.getCount());
                s.shrink(n);
                left -= n;
            }
        }
        ItemStack made = AntItem.stack(a, 1);
        if (!p.getInventory().add(made)) p.drop(made, false);
        p.level().playSound(null, p.blockPosition(), SoundEvents.ANVIL_USE, SoundSource.BLOCKS, .5f, 1.4f);
        return true;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable BlockGetter level, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.translatable("tooltip.modtek.ant_forge").withStyle(ChatFormatting.AQUA));
    }
}
