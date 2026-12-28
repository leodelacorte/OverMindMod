package com.modtek.machines.shaping;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.List;

/** Bit de usinagem (Torno) ou eletrodo de sacrificio (Corte a Arco): gasta 1 de durabilidade por peca. */
public class ShapingToolItem extends Item {
    public final ShapingKind kind;
    public final int tier;
    public final float speed;

    public ShapingToolItem(ShapingKind kind, int tier, int durability, float speed) {
        super(new Item.Properties().durability(durability));
        this.kind = kind;
        this.tier = tier;
        this.speed = speed;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.translatable("tooltip.modtek.shaping_tool." + kind.id, tier).withStyle(ChatFormatting.GRAY));
        if (speed > 1f) {
            tip.add(Component.translatable("tooltip.modtek.shaping_tool.speed", Math.round((speed - 1f) * 100)).withStyle(ChatFormatting.AQUA));
        }
    }
}
