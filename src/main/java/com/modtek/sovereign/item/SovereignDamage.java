package com.modtek.sovereign.item;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Estado de "armadura danificada" após uma colisão; os nanorreparos limpam o visual com o tempo. */
public final class SovereignDamage {
    public static final String TAG_DAMAGED_UNTIL = "SovereignDamagedUntil";
    public static final long REPAIR_TICKS = 600L;

    private SovereignDamage() {
    }

    public static boolean isDamaged(ItemStack stack, Level level) {
        return stack != null && stack.hasTag()
                && stack.getTag().getLong(TAG_DAMAGED_UNTIL) > level.getGameTime();
    }
}
