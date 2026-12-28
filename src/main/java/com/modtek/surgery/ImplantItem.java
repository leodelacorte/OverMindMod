package com.modtek.surgery;

import java.util.List;

import javax.annotation.Nullable;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/** Item de implante cibernetico: instale na Camara Cirurgica (5.000 FE + IA v3.0+). */
public class ImplantItem extends Item {
    public final ImplantType type;

    public ImplantItem(ImplantType type) {
        super(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC));
        this.type = type;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.translatable("tooltip.modtek.implant." + type.id).withStyle(ChatFormatting.AQUA));
        tip.add(Component.translatable("tooltip.modtek.implant.install").withStyle(ChatFormatting.GRAY));
    }
}
