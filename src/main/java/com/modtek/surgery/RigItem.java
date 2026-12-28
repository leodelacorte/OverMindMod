package com.modtek.surgery;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.List;

/** Modulo ou nucleo do corpo robotico. Vai na Estacao de Skin, aba Modulos. */
public class RigItem extends Item {
    private final String id;

    public RigItem(String id, Rarity rarity) {
        super(new Item.Properties().stacksTo(16).rarity(rarity));
        this.id = id;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.translatable("tooltip.modtek.rig." + id).withStyle(ChatFormatting.AQUA));
        tip.add(Component.translatable("tooltip.modtek.rig.install").withStyle(ChatFormatting.GRAY));
    }
}
