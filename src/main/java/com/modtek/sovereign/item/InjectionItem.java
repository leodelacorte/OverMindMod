package com.modtek.sovereign.item;

import com.modtek.sovereign.artillery.ArmWeapon;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Seringa de modificação do metal líquido: segurando o botão direito com o Peitoral do Soberano
 * vestido, ela é aplicada pelo encaixe do peito e a armadura se reconfigura.
 */
public class InjectionItem extends Item {
    /** Quanto leva a aplicação; a animação anda nesse tempo. */
    public static final int APPLY_TICKS = 34;

    private final String kind;

    public InjectionItem(String kind) {
        super(new Item.Properties().stacksTo(8).fireResistant());
        this.kind = kind;
    }

    public boolean warrior() {
        return ArmWeapon.WARRIOR.equals(kind);
    }

    /** Cores da injeção: 0 artilharia, 1 guerreiro (2 é o Núcleo do Mecha). */
    public int palette() {
        return warrior() ? 1 : 0;
    }

    private String title() {
        return ArmWeapon.WARRIOR.equals(kind) ? "do Guerreiro" : "de Artilharia";
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        ItemStack chest = com.modtek.surgery.BodyArmor.part(player, EquipmentSlot.CHEST);
        if (Mecha.active(player)) {
            if (!level.isClientSide) {
                player.displayClientMessage(Component.translatable("text.modtek.injection_item.1"), true);
            }
            return InteractionResultHolder.fail(stack);
        }
        if (!(chest.getItem() instanceof SovereignArmorItem)) {
            if (!level.isClientSide) {
                player.displayClientMessage(Component.translatable("text.modtek.injection_item.2"), true);
            }
            return InteractionResultHolder.fail(stack);
        }
        if (kind.equals(ArmWeapon.injection(chest))) {
            if (!level.isClientSide) {
                player.displayClientMessage(Component.translatable("text.modtek.injection_item.3", title()), true);
            }
            return InteractionResultHolder.fail(stack);
        }
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity user) {
        if (!level.isClientSide && user instanceof Player player) {
            ItemStack chest = com.modtek.surgery.BodyArmor.part(player, EquipmentSlot.CHEST);
            if (chest.getItem() instanceof SovereignArmorItem && !kind.equals(ArmWeapon.injection(chest))) {
                // O encaixe recebe uma por vez: a nova substitui a anterior
                chest.getOrCreateTag().putString(ArmWeapon.TAG_INJECTION, kind);
                chest.getTag().remove(ArmWeapon.TAG_WEAPON);
                chest.getTag().remove(ArmWeapon.TAG_LAST);
                level.playSound(null, player.blockPosition(), com.modtek.sovereign.registry.ModSounds.INJECT_POWER.get(),
                        SoundSource.PLAYERS, 1.0F, 1.0F);
                player.displayClientMessage(Component.translatable("text.modtek.injection_item.4", title()).withStyle(ChatFormatting.RED), true);
                if (!player.getAbilities().instabuild) {
                    stack.shrink(1);
                }
            }
        }
        return stack;
    }

    @Override
    public int getUseDuration(ItemStack stack) {
        return APPLY_TICKS;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        // A pose é a da animação própria, não a do arco
        return UseAnim.NONE;
    }

    @Override
    public void onUseTick(Level level, LivingEntity user, ItemStack stack, int remaining) {
        if (level.isClientSide) {
            return;
        }
        int elapsed = APPLY_TICKS - remaining;
        // Os sons acompanham a animação: a cravada e o êmbolo descendo
        if (elapsed == 15) {
            level.playSound(null, user.blockPosition(), com.modtek.sovereign.registry.ModSounds.INJECT_STAB.get(), SoundSource.PLAYERS, 0.9F, 1.0F);
        } else if (elapsed == 20) {
            level.playSound(null, user.blockPosition(), com.modtek.sovereign.registry.ModSounds.INJECT_FLOW.get(), SoundSource.PLAYERS, 0.8F, 1.0F);
        }
    }

    @Override
    public void initializeClient(java.util.function.Consumer<net.minecraftforge.client.extensions.common.IClientItemExtensions> consumer) {
        consumer.accept(new net.minecraftforge.client.extensions.common.IClientItemExtensions() {
            @Override
            public net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer getCustomRenderer() {
                return com.modtek.sovereign.client.renderer.SyringeItemRenderer.instance();
            }
        });
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("text.modtek.injection_item.5")
                .withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("text.modtek.injection_item.6", net.minecraft.network.chat.ComponentUtils.formatList(
                        java.util.Arrays.stream(ArmWeapon.arsenal(kind)).map(ArmWeapon::displayName).toList(), Component.literal(", ")))
                .withStyle(ArmWeapon.WARRIOR.equals(kind) ? ChatFormatting.GOLD : ChatFormatting.RED));
        tooltip.add(Component.translatable("text.modtek.injection_item.7")
                .withStyle(ChatFormatting.DARK_AQUA));
    }
}
