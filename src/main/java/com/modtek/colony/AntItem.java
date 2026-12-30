package com.modtek.colony;

import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/** Uma formiga guardada: clique no Formigueiro para ela entrar na colonia. Material e tamanho vao gravados no item. */
public class AntItem extends Item {
    public final AntRole role;

    public AntItem(AntRole role) {
        super(new Properties().stacksTo(16));
        this.role = role;
    }

    public AntSpec spec(ItemStack s) {
        if (s.getTag() == null || !s.getTag().contains("Ant")) return AntSpec.basic(role);
        AntSpec a = AntSpec.of(s.getTag().getInt("Ant"));
        return new AntSpec(role, a.material(), a.size());
    }

    public static ItemStack stack(AntSpec a, int count) {
        Item item = switch (a.role()) {
            case CARRIER -> com.modtek.core.ModItems.ANT_CARRIER.get();
            case ASSEMBLER -> com.modtek.core.ModItems.ANT_ASSEMBLER.get();
            case SOLDIER -> com.modtek.core.ModItems.ANT_SOLDIER.get();
        };
        ItemStack s = new ItemStack(item, count);
        s.getOrCreateTag().putInt("Ant", a.code());
        return s;
    }

    @Override
    public void appendHoverText(ItemStack s, @Nullable Level level, List<Component> tip, TooltipFlag flag) {
        AntSpec a = spec(s);
        tip.add(Component.translatable("tooltip.modtek.ant.spec", AntSpec.name(a.material()), AntSpec.name(a.size())).withStyle(ChatFormatting.AQUA));
        tip.add(Component.translatable("tooltip.modtek.ant.weight", AntSpec.kg(a.weight()), AntSpec.kg(a.capacity())).withStyle(ChatFormatting.GOLD));
        tip.add(Component.translatable("tooltip.modtek." + role.id).withStyle(ChatFormatting.GRAY));
    }
}
