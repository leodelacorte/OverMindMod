package com.modtek.ai.bench;

import com.modtek.ai.AiCommands;
import com.modtek.ai.AiTerminalBlockEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.List;

/** Nucleo de IA feito a mao: posto num Terminal, a mente acorda na v1. Volta para a mochila (com o treino) se o Terminal quebrar. */
public class AiCoreItem extends Item {
    public static final String TRAINED = "Trained";

    public AiCoreItem() { super(new Properties().stacksTo(1).rarity(Rarity.RARE)); }

    @Override
    public InteractionResult useOn(UseOnContext c) {
        if (!(c.getLevel().getBlockEntity(c.getClickedPos()) instanceof AiTerminalBlockEntity be) || c.getPlayer() == null) return InteractionResult.PASS;
        if (!c.getLevel().isClientSide) {
            if (!be.allows(c.getPlayer())) c.getPlayer().displayClientMessage(AiCommands.denied(), true);
            else if (be.installCore(c.getItemInHand())) {
                if (!c.getPlayer().getAbilities().instabuild) c.getItemInHand().shrink(1);
                com.modtek.core.ModSounds.play(c.getLevel(), c.getClickedPos(), "bench.snap", .9f, .8f);
                com.modtek.core.ModSounds.play(c.getLevel(), c.getClickedPos(), "bench.wake", .7f, 1.1f);
                c.getPlayer().displayClientMessage(Component.translatable("message.modtek.ai.core_in").withStyle(ChatFormatting.GOLD), false);
            } else c.getPlayer().displayClientMessage(Component.translatable("message.modtek.ai.core_has").withStyle(ChatFormatting.GOLD), true);
        }
        return InteractionResult.sidedSuccess(c.getLevel().isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack s, @Nullable Level level, List<Component> tip, TooltipFlag flag) {
        tip.add(BenchQuality.line(s));
        if (s.hasTag() && s.getTag().getInt(TRAINED) > 1) tip.add(Component.translatable("tooltip.modtek.ai_core.trained", com.modtek.ai.AiVersion.byId(s.getTag().getInt(TRAINED)).label()).withStyle(ChatFormatting.AQUA));
        tip.add(Component.translatable("tooltip.modtek.ai_core").withStyle(ChatFormatting.GRAY));
    }
}
