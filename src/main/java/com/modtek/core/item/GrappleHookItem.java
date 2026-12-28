package com.modtek.core.item;

import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Gancho de Cabo: clique num bloco a ate 32 para ser puxado. 500 FE por disparo. */
public class GrappleHookItem extends FeItem {
    public static final int RANGE = 32, FE_PER_SHOT = 500;

    public GrappleHookItem() {
        super(100_000);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack s = player.getItemInHand(hand);
        Vec3 eye = player.getEyePosition();
        BlockHitResult hit = level.clip(new ClipContext(eye, eye.add(player.getLookAngle().scale(RANGE)),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        if (hit.getType() != HitResult.Type.BLOCK || (!player.isCreative() && !use(s, FE_PER_SHOT))) return InteractionResultHolder.fail(s);
        Vec3 to = hit.getLocation().subtract(player.position());
        player.setDeltaMovement(to.normalize().scale(Math.min(2.4, 0.6 + to.length() * 0.07)).add(0, 0.2, 0));
        player.fallDistance = 0;
        player.getCooldowns().addCooldown(this, 20);
        level.playSound(null, player.blockPosition(), SoundEvents.FISHING_BOBBER_RETRIEVE, SoundSource.PLAYERS, 0.8f, 0.6f);
        return InteractionResultHolder.sidedSuccess(s, level.isClientSide);
    }
}
