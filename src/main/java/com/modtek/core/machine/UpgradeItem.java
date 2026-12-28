package com.modtek.core.machine;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.List;
import java.util.Locale;

/** Modulo de melhoria das maquinas utilitarias: ate 4 de cada tipo por maquina. */
public class UpgradeItem extends Item {
    public enum Type { SPEED, EFFICIENCY, RANGE }

    public final Type type;

    public UpgradeItem(Type type) {
        super(new Properties().stacksTo(16));
        this.type = type;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.translatable("tooltip.modtek.upgrade." + type.name().toLowerCase(Locale.ROOT)).withStyle(ChatFormatting.AQUA));
        tip.add(Component.translatable("tooltip.modtek.upgrade.use").withStyle(ChatFormatting.GRAY));
    }
}
