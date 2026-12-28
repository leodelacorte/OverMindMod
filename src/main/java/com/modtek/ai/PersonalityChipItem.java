package com.modtek.ai;

import java.util.List;
import javax.annotation.Nullable;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/**
 * Chip fisico de personalidade instalavel no Terminal de IA ou em um Androide Robotico.
 */
public class PersonalityChipItem extends Item {
    private final AiPersonality personality;

    public PersonalityChipItem(AiPersonality personality) {
        super(new Properties().stacksTo(16));
        this.personality = personality;
    }

    public AiPersonality personality() {
        return personality;
    }

    /** Dentro do corpo robotico, o chip encaixa no proprio corpo. */
    @Override
    public net.minecraft.world.InteractionResultHolder<ItemStack> use(Level level, net.minecraft.world.entity.player.Player p, net.minecraft.world.InteractionHand hand) {
        ItemStack stack = p.getItemInHand(hand);
        if (level.isClientSide || !com.modtek.surgery.PlayerBodyState.isSynthetic(p) || p.isSpectator()) return net.minecraft.world.InteractionResultHolder.pass(stack);
        ItemStack old = com.modtek.surgery.BodyUnit.install(p, this, com.modtek.ai.bench.BenchQuality.of(stack));
        if (!p.getAbilities().instabuild) {
            stack.shrink(1);
            if (!old.isEmpty() && !p.getInventory().add(old)) p.drop(old, false);
        }
        com.modtek.core.ModSounds.play(level, p.blockPosition(), "surgery.done", 0.7f, 1.2f);
        p.displayClientMessage(personality.prefix().append(Component.translatable("ai.modtek.chip.body." + personality.id)).withStyle(personality.chatColor), false);
        return net.minecraft.world.InteractionResultHolder.consume(p.getItemInHand(hand));
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.translatable("ai.modtek.chip.tip", personality.title()).withStyle(personality.chatColor));
        tip.add(com.modtek.ai.bench.BenchQuality.line(stack));
        tip.add(personality.perkSummary().copy().withStyle(ChatFormatting.YELLOW));
        tip.add(Component.translatable("tooltip.modtek.personality_chip." + personality.id).withStyle(ChatFormatting.GRAY));
        tip.add(Component.translatable("ai.modtek.power.item", Component.translatable("ai.modtek.power." + personality.id)).withStyle(personality.chatColor));
        tip.add(Component.translatable("ai.modtek.power." + personality.id + ".tip").withStyle(ChatFormatting.GRAY));
        tip.add(Component.translatable("tooltip.modtek.personality_chip.use").withStyle(ChatFormatting.DARK_GRAY));
    }
}
