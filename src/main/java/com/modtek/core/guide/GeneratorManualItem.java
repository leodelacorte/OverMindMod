package com.modtek.core.guide;

import com.modtek.core.guide.client.GuideBookClient;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;

/**
 * Manual dos Geradores: Peltier, Darrieus, Vibracao e os 5 multiblocos (com ilustracoes). Clique direito abre a
 * GuideBookScreen. Paginas nas chaves de idioma book.modtek.generators.1..PAGES (geradas por tools/livro/gerar_livro.py).
 */
public class GeneratorManualItem extends Item {
    public static final String PAGE_KEY = "book.modtek.generators.";
    public static final int PAGES = 113;

    public GeneratorManualItem() {
        super(new Item.Properties().stacksTo(1));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> GuideBookClient.open(PAGE_KEY, PAGES));
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }
}
