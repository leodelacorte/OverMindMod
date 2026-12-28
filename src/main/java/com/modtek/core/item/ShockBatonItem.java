package com.modtek.core.item;

import com.modtek.core.ModParticles;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** Bastao de Choque: cada golpe carregado da 6 de dano extra e atordoa. 800 FE por golpe. */
public class ShockBatonItem extends FeItem {
    public static final int FE_PER_HIT = 800;
    public static final float DAMAGE = 6f;

    public ShockBatonItem() {
        super(200_000);
    }

    @Override
    public boolean hurtEnemy(ItemStack s, LivingEntity target, LivingEntity attacker) {
        if (attacker.level() instanceof ServerLevel level && use(s, FE_PER_HIT)) {
            target.invulnerableTime = 0;
            target.hurt(attacker instanceof Player p ? level.damageSources().playerAttack(p) : level.damageSources().mobAttack(attacker), DAMAGE);
            target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 2));
            level.sendParticles(ModParticles.ARC_SPARK.get(), target.getX(), target.getY() + 1, target.getZ(), 12, 0.3, 0.4, 0.3, 0.05);
        }
        return true;
    }
}
