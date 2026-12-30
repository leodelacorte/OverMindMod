package com.modtek.colony;

import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/** Uma formiga guardada: clique no Formigueiro para ela entrar na colonia. */
public class AntItem extends Item {
    public final AntRole role;

    public AntItem(AntRole role) {
        super(new Properties().stacksTo(16));
        this.role = role;
    }

    @Override
    public void appendHoverText(ItemStack s, @Nullable Level level, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.translatable("tooltip.modtek." + role.id).withStyle(ChatFormatting.AQUA));
    }
}
