package com.modtek.sovereign.event;

import com.modtek.ModTek;
import com.modtek.sovereign.energy.MetalReserve;
import com.modtek.sovereign.item.SovereignArmorItem;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.UUID;

/**
 * A armadura é o metal: quanto menos metal líquido na reserva, menos dela sobra e menos ela defende. A defesa e a
 * resistência das peças do Soberano caem em proporção à reserva (até um mínimo de 10%).
 */
@Mod.EventBusSubscriber(modid = ModTek.MOD_ID)
public final class MetalDefense {
    private static final UUID ARMOR_ID = UUID.fromString("5b0e7d2a-71c4-4f6e-9a3d-0c1f6a2b7e01");
    private static final UUID TOUGH_ID = UUID.fromString("5b0e7d2a-71c4-4f6e-9a3d-0c1f6a2b7e02");
    private static final UUID KNOCK_ID = UUID.fromString("5b0e7d2a-71c4-4f6e-9a3d-0c1f6a2b7e03");
    private static final String NAME = "technocosmos_metal_wear";
    public static final float FLOOR = 0.10F;

    private MetalDefense() {
    }

    @SubscribeEvent
    public static void onTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player) || player.tickCount % 10 != 0) {
            return;
        }
        float defense = 0.0F, toughness = 0.0F, hold = 0.0F;
        boolean body = com.modtek.surgery.BodyArmor.isBody(player);
        for (ItemStack piece : com.modtek.surgery.BodyArmor.parts(player)) {
            if (piece.getItem() instanceof SovereignArmorItem item) {
                defense += item.getDefense();
                toughness += item.getToughness();
                hold += item.getMaterial().getKnockbackResistance();
            }
        }
        float keep = Math.max(FLOOR, MetalReserve.fraction(player));
        // vestida, a armadura ja soma a defesa cheia e aqui sai o que falta de metal; o corpo robotico soma so o que tem
        float share = body ? keep : keep - 1.0F;
        apply(player.getAttribute(Attributes.ARMOR), ARMOR_ID, defense * share);
        apply(player.getAttribute(Attributes.ARMOR_TOUGHNESS), TOUGH_ID, toughness * share);
        ItemStack chest = com.modtek.surgery.BodyArmor.part(player, net.minecraft.world.entity.EquipmentSlot.CHEST);
        apply(player.getAttribute(Attributes.KNOCKBACK_RESISTANCE), KNOCK_ID,
                chest.getItem() instanceof SovereignArmorItem ? com.modtek.sovereign.energy.MetalPerks.knockback(chest) + (body ? hold : 0.0F) : 0.0D);
    }

    private static void apply(AttributeInstance attribute, UUID id, double amount) {
        if (attribute == null) {
            return;
        }
        AttributeModifier old = attribute.getModifier(id);
        if (Math.abs(amount) < 0.01D) {
            if (old != null) {
                attribute.removeModifier(id);
            }
            return;
        }
        if (old != null && Math.abs(old.getAmount() - amount) < 0.05D) {
            return;
        }
        attribute.removeModifier(id);
        attribute.addTransientModifier(new AttributeModifier(id, NAME, amount, AttributeModifier.Operation.ADDITION));
    }
}
