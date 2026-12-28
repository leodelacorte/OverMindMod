package com.modtek.sovereign.item;

import com.modtek.sovereign.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.Consumer;

/**
 * Armadura Tecnomágica do Soberano (Capuz, Peitoral com Manto e encaixe central, Grevas e Botas).
 *
 * <p>Bônus do Set Completo:
 * <ul>
 *   <li>Voo criativo habilitado ({@code mayfly = true})</li>
 *   <li>Imunidade a dano de queda e fogo/lava</li>
 * </ul>
 */
public class SovereignArmorItem extends ArmorItem {
    public static final String TAG_MASK_OPEN = "MaskOpen";
    public static final String TAG_CAPE_RETRACTED = "CapeRetracted";
    /** Peça escondida pela tecla B: continua vestida e funcionando, só não aparece. */
    public static final String TAG_HIDDEN = "ArmorHidden";


    public SovereignArmorItem(ArmorMaterial material, Type type, Properties properties) {
        super(material, type, properties);
    }

    @Override
    public @Nullable String getArmorTexture(ItemStack stack, Entity entity, EquipmentSlot slot, String type) {
        return "modtek:textures/armor/sovereign_armor_none.png";
    }

    @Override
    public void initializeClient(Consumer<IClientItemExtensions> consumer) {
        consumer.accept(new IClientItemExtensions() {
            @Override
            public @NotNull HumanoidModel<?> getHumanoidArmorModel(
                    LivingEntity livingEntity, ItemStack itemStack, EquipmentSlot equipmentSlot, HumanoidModel<?> original) {
                return com.modtek.sovereign.client.armor.SovereignArmorModel.prepare(livingEntity, itemStack, equipmentSlot);
            }
        });
    }

    /** Verifica se o jogador veste todas as 4 peças do Set do Soberano. */
    public static boolean hasFullSet(Player player) {
        ItemStack head = com.modtek.surgery.BodyArmor.part(player, EquipmentSlot.HEAD);
        boolean validHead = head.is(ModItems.SOVEREIGN_HOOD.get());
        return validHead
                && com.modtek.surgery.BodyArmor.part(player, EquipmentSlot.CHEST).is(ModItems.SOVEREIGN_CHESTPLATE.get())
                && com.modtek.surgery.BodyArmor.part(player, EquipmentSlot.LEGS).is(ModItems.SOVEREIGN_LEGGINGS.get())
                && com.modtek.surgery.BodyArmor.part(player, EquipmentSlot.FEET).is(ModItems.SOVEREIGN_BOOTS.get());
    }

    /**
     * Set completo e ligado: com a armadura escondida pela tecla B, o voo e o turbo ficam desligados.
     * As proteções (inclusive contra queda, para quem desativar no ar) continuam em {@link #hasFullSet}.
     */
    public static boolean canArmorFly(Player player) {
        ItemStack chest = com.modtek.surgery.BodyArmor.part(player, EquipmentSlot.CHEST);
        return hasFullSet(player) && !(chest.hasTag() && chest.getTag().getBoolean(TAG_HIDDEN))
                && com.modtek.sovereign.energy.MetalReserve.fraction(player) > 0.0F
                && com.modtek.surgery.RobotBody.powered(player);
    }

    // ---- peca do corpo cibernetico: presa ao corpo, some fora dele e nao gasta
    @Override
    public int getEnchantmentLevel(ItemStack stack, net.minecraft.world.item.enchantment.Enchantment ench) {
        if ((ench == net.minecraft.world.item.enchantment.Enchantments.BINDING_CURSE || ench == net.minecraft.world.item.enchantment.Enchantments.VANISHING_CURSE)
                && com.modtek.surgery.BodyArmor.isPart(stack)) return 1;
        return super.getEnchantmentLevel(stack, ench);
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
        super.inventoryTick(stack, level, entity, slot, selected);
        if (!level.isClientSide && entity instanceof Player p && com.modtek.surgery.BodyArmor.isPart(stack)
                && !com.modtek.surgery.BodyArmor.inPlace(stack, p)) stack.setCount(0);
    }

    @Override
    public boolean onEntityItemUpdate(ItemStack stack, net.minecraft.world.entity.item.ItemEntity entity) {
        if (entity.level().isClientSide || !com.modtek.surgery.BodyArmor.isPart(stack)) return false;
        entity.discard();
        return true;
    }

    @Override
    public <T extends LivingEntity> int damageItem(ItemStack stack, int amount, T entity, Consumer<T> onBroken) {
        return com.modtek.surgery.BodyArmor.isPart(stack) ? 0 : super.damageItem(stack, amount, entity, onBroken);
    }

    @Override
    public void onArmorTick(ItemStack stack, Level level, Player player) {
        if (this.type == Type.CHESTPLATE && !level.isClientSide) powers(player);
    }

    /** Voo e protecao contra fogo de quem veste o conjunto ou e o corpo robotico. No servidor, uma vez por tick. */
    public static void powers(Player player) {
        // Bônus do Set Completo: Voo criativo + Imunidade a fogo/lava (queda tratada no evento)
        boolean fullSet = hasFullSet(player);
        if (fullSet && player.getRemainingFireTicks() > 0 && player instanceof net.minecraft.server.level.ServerPlayer burning
                && com.modtek.sovereign.energy.MetalReserve.fraction(player) > 0.0F) {
            player.clearFire();
            com.modtek.sovereign.energy.MetalReserve.drain(burning, com.modtek.sovereign.energy.MetalCosts.EXTINGUISH);
        }
        if (canArmorFly(player)) {
            if (!player.getAbilities().mayfly && !player.isCreative() && !player.isSpectator()) {
                player.getAbilities().mayfly = true;
                player.onUpdateAbilities();
            }
        } else if (player.getAbilities().mayfly && !player.isCreative() && !player.isSpectator()) {
            player.getAbilities().mayfly = false;
            player.getAbilities().flying = false;
            player.onUpdateAbilities();
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        if (this.type == Type.CHESTPLATE) {
            if (com.modtek.sovereign.artillery.ArmWeapon.isInjected(stack)) {
                tooltip.add(Component.translatable(com.modtek.sovereign.artillery.ArmWeapon.WARRIOR.equals(
                        com.modtek.sovereign.artillery.ArmWeapon.injection(stack)) ? "text.modtek.armor.warrior" : "text.modtek.armor.artillery")
                        .withStyle(ChatFormatting.RED));
            }
        }
        if (this.type == Type.CHESTPLATE) {
            tooltip.add(Component.translatable("text.modtek.armor.metal", Math.round(com.modtek.sovereign.energy.MetalReserve.get(stack)
                    / com.modtek.sovereign.energy.MetalReserve.MAX * 100.0F),
                    com.modtek.sovereign.energy.ForgedMetal.of(stack).refill().displayName())
                    .withStyle(ChatFormatting.GRAY));
        }
        tooltip.add(Component.translatable("text.modtek.sovereign_armor_item.1", com.modtek.sovereign.energy.ForgedMetal.of(stack).displayName())
                .withStyle(ChatFormatting.AQUA));
        int thirst = Math.round((com.modtek.sovereign.energy.ForgedMetal.of(stack).thirst() - 1.0F) * 100.0F);
        tooltip.add(Component.translatable(thirst == 0 ? "text.modtek.armor.purity" : thirst > 0 ? "text.modtek.armor.purity_more"
                        : "text.modtek.armor.purity_less", Math.abs(thirst))
                .withStyle(thirst > 0 ? ChatFormatting.GOLD : thirst < 0 ? ChatFormatting.GREEN : ChatFormatting.GRAY));
        com.modtek.sovereign.energy.ForgedMetal detail = com.modtek.sovereign.energy.ForgedMetal.detail(stack);
        if (detail != null) {
            tooltip.add(Component.translatable("text.modtek.sovereign_armor_item.2", detail.displayName()).withStyle(ChatFormatting.LIGHT_PURPLE));
        }
        if (com.modtek.sovereign.argos.Argos.installed(stack)) {
            tooltip.add(Component.translatable("text.modtek.sovereign_armor_item.3").withStyle(ChatFormatting.AQUA));
        }
        tooltip.add(Component.translatable("tooltip.modtek.armor.wheel", Component.keybind("key.modtek.action_wheel")).withStyle(ChatFormatting.DARK_AQUA));
        tooltip.add(Component.translatable("text.modtek.sovereign_armor_item.4")
                .withStyle(ChatFormatting.DARK_AQUA));
        tooltip.add(Component.translatable("text.modtek.sovereign_armor_item.5")
                .withStyle(ChatFormatting.GOLD));
    }
}
