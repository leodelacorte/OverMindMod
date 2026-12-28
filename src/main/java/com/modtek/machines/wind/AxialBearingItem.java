package com.modtek.machines.wind;

import java.util.List;

import javax.annotation.Nullable;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/**
 * Rolamento Axial (slot do mancal da Turbina Eolica). Sem rolamento o rotor gira solto e gera 0 FE/t.
 * <ul>
 *   <li>{@code limit}: vento maximo seguro, na mesma escala do "indice de vento" da turbina (FE/t equivalentes ao
 *   Tier 1 desobstruido). Acima disso e sobregiro. {@link Float#MAX_VALUE} = ilimitado.</li>
 *   <li>{@code efficiency}: multiplicador de conversao.</li>
 *   <li>{@code wear}: desgaste por segundo girando em regime normal (o sobregiro gasta {@link #OVERSPEED_WEAR}).</li>
 * </ul>
 * A durabilidade do item e a integridade; com 0% de integridade o eixo trava ate trocar o rolamento.
 */
public class AxialBearingItem extends Item {
    /** Desgaste por segundo em sobregiro sem freio (o mancal magnetico ignora). */
    public static final int OVERSPEED_WEAR = 20;

    private final int tier;
    private final float limit, efficiency;
    private final int wear;

    public AxialBearingItem(int tier, float limit, float efficiency, int wear, int durability) {
        super(new Item.Properties().durability(durability));
        this.tier = tier;
        this.limit = limit;
        this.efficiency = efficiency;
        this.wear = wear;
    }

    public int tier() {
        return tier;
    }

    public float limit() {
        return limit;
    }

    public boolean unlimited() {
        return limit >= Float.MAX_VALUE;
    }

    public float efficiency() {
        return efficiency;
    }

    public int wear() {
        return wear;
    }

    /** Integridade 0..1 da pilha. */
    public static float integrity(ItemStack stack) {
        if (!stack.isDamageableItem()) return 1f;
        return 1f - stack.getDamageValue() / (float) stack.getMaxDamage();
    }

    /** Gasto ate o fim: trava o eixo. */
    public static boolean worn(ItemStack stack) {
        return stack.isDamageableItem() && stack.getDamageValue() >= stack.getMaxDamage() - 1;
    }

    @Override
    public boolean isEnchantable(ItemStack stack) {
        return false;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        Component lim = unlimited() ? Component.translatable("tooltip.modtek.bearing.unlimited")
                : Component.literal(String.valueOf(Math.round(limit)));
        tooltip.add(Component.translatable("tooltip.modtek.bearing", lim, String.format("%.2f", efficiency))
                .withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.modtek.bearing.integrity", Math.round(integrity(stack) * 100))
                .withStyle(ChatFormatting.DARK_GRAY));
    }
}
