package com.modtek.core.item;

import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Ima de Bobina: ligado, puxa os itens soltos num raio de 6 blocos. 2 FE por tick puxando. */
public class CoilMagnetItem extends FeItem {
    public static final int RADIUS = 6, FE_PER_TICK = 2;

    public CoilMagnetItem() {
        super(100_000);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack s = player.getItemInHand(hand);
        if (!level.isClientSide) {
            boolean on = !s.getOrCreateTag().getBoolean("On");
            s.getOrCreateTag().putBoolean("On", on);
            player.displayClientMessage(Component.translatable(on ? "message.modtek.magnet.on" : "message.modtek.magnet.off"), true);
        }
        return InteractionResultHolder.sidedSuccess(s, level.isClientSide);
    }

    @Override
    public boolean isFoil(ItemStack s) {
        return s.hasTag() && s.getTag().getBoolean("On");
    }

    @Override
    public void inventoryTick(ItemStack s, Level level, Entity holder, int slot, boolean selected) {
        if (level.isClientSide || !isFoil(s) || !(holder instanceof Player p) || p.isShiftKeyDown()) return;
        var near = level.getEntitiesOfClass(ItemEntity.class, p.getBoundingBox().inflate(RADIUS), e -> !e.hasPickUpDelay());
        if (near.isEmpty() || !use(s, FE_PER_TICK)) return;
        for (ItemEntity e : near) {
            e.setDeltaMovement(p.position().add(0, 0.5, 0).subtract(e.position()).normalize().scale(0.45));
            e.hurtMarked = true;
        }
    }
}
