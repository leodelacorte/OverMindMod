package com.modtek.surgery;

import com.modtek.ModTek;
import com.modtek.robotics.AiAndroidEntity;
import com.modtek.sovereign.energy.MetalReserve;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * O corpo robotico tem duas camadas. Por dentro, o robo de metal comum: sempre anda, bate e trabalha. Por fora, a skin feita de
 * metal liquido: a mesma reserva que forma as armas e os poderes. Cada golpe arranca um pouco dela, cada cura a refaz, e quanto
 * menos metal sobra, mais do robo aparece.
 */
@Mod.EventBusSubscriber(modid = ModTek.MOD_ID)
public final class SkinLayer {
    private static final String TAG = "SkinOff";
    /** Custos de tabela: formar a skin inteira de novo; por ponto de dano levado; por ponto de vida curado. */
    public static final float FORM = 60, PER_HIT = 3, PER_HEALED = 2;

    private SkinLayer() {}

    static ItemStack chest(LivingEntity e) { return e instanceof AiAndroidEntity b ? BodyArmor.chestOf(b.parts()) : BodyArmor.part(e, EquipmentSlot.CHEST); }

    public static boolean off(ItemStack chest) { return chest.hasTag() && chest.getTag().getBoolean(TAG); }

    /** O jogador recolheu a skin deste corpo? */
    public static boolean off(LivingEntity e) { return e instanceof AiAndroidEntity b ? b.skinOff() : e instanceof Player p && BodyArmor.isBody(p) && off(chest(e)); }

    /** Tira metal pela tabela, sem exigir o total. */
    public static void drain(LivingEntity e, float base) {
        if (e instanceof ServerPlayer p) {
            if (PlayerBodyState.isSynthetic(p)) MetalReserve.drain(p, base);
        } else if (e instanceof AiAndroidEntity b) b.addMetal(-base * com.modtek.sovereign.energy.MetalCosts.SCALE * b.metalKind().thirst());
    }

    /** O metal volta sozinho, em milesimos do total. */
    static void refill(LivingEntity e, float units) {
        if (e instanceof AiAndroidEntity b) b.addMetal(units);
        else if (e instanceof ServerPlayer p && MetalReserve.fraction(p) < 1) {
            MetalReserve.set(chest(p), MetalReserve.get(chest(p)) + units);
            BodyArmor.tickSync(p);
        }
    }

    /** Recolhe a skin (de graca) ou forma de novo (custa metal). Devolve a chave do aviso. */
    public static String toggle(ServerPlayer p) {
        ItemStack chest = chest(p);
        if (!off(chest)) {
            chest.getOrCreateTag().putBoolean(TAG, true);
            BodyArmor.tickSync(p);
            sound(p, .8f);
            return "skin_off";
        }
        if (!MetalReserve.spend(p, FORM)) return "skin_no_metal";
        chest.getOrCreateTag().remove(TAG);
        BodyArmor.tickSync(p);
        sound(p, 1.3f);
        return "skin_on";
    }

    private static void sound(ServerPlayer p, float pitch) {
        p.level().playSound(null, p.blockPosition(), com.modtek.sovereign.registry.ModSounds.LIQUID_HISS.get(), net.minecraft.sounds.SoundSource.PLAYERS, .6f, pitch);
    }

    /** O golpe que passou do escudo rasga a camada de fora. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDamage(LivingDamageEvent e) {
        LivingEntity who = e.getEntity();
        if (!who.level().isClientSide && e.getAmount() > 0 && (who instanceof AiAndroidEntity || who instanceof ServerPlayer p && PlayerBodyState.isSynthetic(p))) drain(who, Math.min(40, e.getAmount()) * PER_HIT);
    }
}
