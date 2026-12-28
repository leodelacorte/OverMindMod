package com.modtek.datacenter;

import java.util.List;

import javax.annotation.Nullable;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/** Peca de hardware: tooltip com tier, capacidade, consumo (FE/t) e calor. */
public class HardwareItem extends Item {
    private final HardwarePart part;

    public HardwareItem(HardwarePart part) {
        super(new Item.Properties().stacksTo(part.type == HardwarePart.Type.WAFER ? 64 : 16)
                .rarity(part.tier >= 5 ? Rarity.EPIC : part.tier >= 3 ? Rarity.RARE : part.tier == 2 ? Rarity.UNCOMMON : Rarity.COMMON));
        this.part = part;
    }

    public HardwarePart part() {
        return part;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tip, TooltipFlag flag) {
        if (part.type == HardwarePart.Type.WAFER) {
            tip.add(Component.translatable("tooltip.modtek.hw.wafer").withStyle(ChatFormatting.GRAY));
            return;
        }
        tip.add(Component.translatable("tooltip.modtek.hw.type." + part.type.name().toLowerCase(), part.tier)
                .withStyle(ChatFormatting.AQUA));
        switch (part.type) {
            case CPU -> tip.add(Component.translatable("tooltip.modtek.hw.cpu", part.capacity, part.label).withStyle(ChatFormatting.WHITE));
            case RAM -> tip.add(Component.translatable("tooltip.modtek.hw.ram", HardwarePart.gb(part.capacity)).withStyle(ChatFormatting.WHITE));
            case GPU -> tip.add(Component.translatable("tooltip.modtek.hw.gpu", HardwarePart.gb(part.capacity), part.capacity * 2).withStyle(ChatFormatting.WHITE));
            case DRIVE -> tip.add(Component.translatable("tooltip.modtek.hw.drive", HardwarePart.gb(part.capacity)).withStyle(ChatFormatting.WHITE));
            case MOTHERBOARD -> tip.add(Component.translatable("tooltip.modtek.hw.motherboard").withStyle(ChatFormatting.WHITE));
            case CPU_COOLER -> tip.add(Component.translatable("tooltip.modtek.hw.cooler").withStyle(ChatFormatting.WHITE));
            case PSU -> tip.add(Component.translatable("tooltip.modtek.hw.psu").withStyle(ChatFormatting.WHITE));
            default -> {
            }
        }
        if (part.label != null && part.type != HardwarePart.Type.CPU) {
            tip.add(Component.literal(part.label).withStyle(ChatFormatting.DARK_AQUA));
        }
        if (part.fe > 0) {
            tip.add(Component.translatable("tooltip.modtek.hw.power", part.fe, String.format("%.1f", part.heat))
                    .withStyle(ChatFormatting.GRAY));
        }
    }
}
