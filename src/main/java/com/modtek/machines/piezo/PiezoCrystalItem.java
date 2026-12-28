package com.modtek.machines.piezo;

import java.util.List;

import javax.annotation.Nullable;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/**
 * Cristal Piezoeletrico. Cada pulso no Gerador de Vibracao gasta 1 de integridade (500 no total). Cristal novo nao
 * tem NBT (empilha); o usado guarda "Integrity" e mostra a barra de durabilidade.
 */
public class PiezoCrystalItem extends Item {
    public static final int MAX_INTEGRITY = 500;
    private static final String TAG = "Integrity";

    public PiezoCrystalItem(Properties properties) {
        super(properties);
    }

    public static int integrity(ItemStack stack) {
        return stack.hasTag() && stack.getTag().contains(TAG) ? stack.getTag().getInt(TAG) : MAX_INTEGRITY;
    }

    public static void setIntegrity(ItemStack stack, int value) {
        stack.getOrCreateTag().putInt(TAG, Mth.clamp(value, 0, MAX_INTEGRITY));
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return integrity(stack) < MAX_INTEGRITY;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        return Math.round(13f * integrity(stack) / MAX_INTEGRITY);
    }

    @Override
    public int getBarColor(ItemStack stack) {
        return 0xFF9F1C;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.modtek.piezo_crystal", integrity(stack) * 100 / MAX_INTEGRITY)
                .withStyle(ChatFormatting.GOLD));
    }
}
