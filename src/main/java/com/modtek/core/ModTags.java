package com.modtek.core;

import com.modtek.ModTek;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;

/** Tags de itens do ModTek (data/modtek/tags/items/). */
public final class ModTags {
    private ModTags() {}

    /** Fundente do Forno de Inducao: quartzo ou po de vidro (-20% no tempo de fusao). */
    public static final TagKey<Item> INDUCTION_FLUX = ItemTags.create(ModTek.id("induction_flux"));
}
