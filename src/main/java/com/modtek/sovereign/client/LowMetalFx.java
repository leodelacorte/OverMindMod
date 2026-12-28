package com.modtek.sovereign.client;

import com.modtek.ModTek;
import com.modtek.sovereign.energy.MetalReserve;
import com.modtek.sovereign.item.SovereignArmorItem;
import com.modtek.sovereign.registry.ModItems;
import net.minecraft.client.Minecraft;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Com pouco metal a armadura dá sinais de desgaste: faíscas soltas, fumaça e fios de metal pingando das peças. */
@Mod.EventBusSubscriber(modid = ModTek.MOD_ID, value = Dist.CLIENT)
public final class LowMetalFx {
    private LowMetalFx() {
    }

    /** Falta de metal de 0 (cheio ou até 35%) a 1 (vazio). */
    public static float wear(Player player) {
        ItemStack chest = com.modtek.surgery.BodyArmor.part(player, EquipmentSlot.CHEST);
        if (!chest.is(ModItems.SOVEREIGN_CHESTPLATE.get()) || chest.hasTag() && chest.getTag().getBoolean(SovereignArmorItem.TAG_HIDDEN)) {
            return 0.0F;
        }
        float f = MetalReserve.get(chest) / MetalReserve.MAX;
        return f >= 0.35F ? 0.0F : 1.0F - f / 0.35F;
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (event.phase != TickEvent.Phase.END || mc.level == null || mc.isPaused()) {
            return;
        }
        RandomSource random = mc.level.random;
        for (Player player : mc.level.players()) {
            float wear = wear(player);
            if (wear <= 0.0F || player.isInvisible() || random.nextFloat() > 0.15F + wear * 0.55F) {
                continue;
            }
            double yaw = Math.toRadians(player.yBodyRot);
            double side = random.nextBoolean() ? 1.0D : -1.0D;
            double along = (random.nextDouble() - 0.5D) * 0.5D;
            double x = player.getX() + Math.cos(yaw) * side * (0.2D + random.nextDouble() * 0.25D) - Math.sin(yaw) * along;
            double z = player.getZ() + Math.sin(yaw) * side * (0.2D + random.nextDouble() * 0.25D) + Math.cos(yaw) * along;
            double y = player.getY() + 0.3D + random.nextDouble() * 1.4D;
            if (random.nextFloat() < 0.55F) {
                FxParticles.spark(x, y, z, (random.nextDouble() - 0.5D) * 0.14D, 0.03D, (random.nextDouble() - 0.5D) * 0.14D, 0x9FD8FF, 0.035F, 10);
            } else if (random.nextFloat() < 0.6F + wear * 0.4F) {
                FxParticles.drip(x, y, z, 0x3A2A55, 0.04F, 20);
            } else {
                FxParticles.dust(x, y, z, 0.0D, 0.03D, 0.0D, 0x555560, 0.22F, 26);
            }
        }
    }
}
