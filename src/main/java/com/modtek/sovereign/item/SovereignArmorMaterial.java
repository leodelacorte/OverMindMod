package com.modtek.sovereign.item;

import com.modtek.ModTek;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;

import java.util.EnumMap;
import java.util.Map;

public enum SovereignArmorMaterial implements ArmorMaterial {
    INSTANCE("sovereign", 45, new int[]{5, 10, 8, 5}, 25,
            () -> com.modtek.sovereign.registry.ModSounds.IMPACT_METAL.get(), 4.0F, 0.25F);

    private static final Map<ArmorItem.Type, Integer> HEALTH_PER_SLOT = new EnumMap<>(ArmorItem.Type.class);
    static {
        HEALTH_PER_SLOT.put(ArmorItem.Type.BOOTS, 13);
        HEALTH_PER_SLOT.put(ArmorItem.Type.LEGGINGS, 15);
        HEALTH_PER_SLOT.put(ArmorItem.Type.CHESTPLATE, 16);
        HEALTH_PER_SLOT.put(ArmorItem.Type.HELMET, 11);
    }

    private final String name;
    private final int durabilityMultiplier;
    private final int[] slotProtections;
    private final int enchantmentValue;
    private final java.util.function.Supplier<SoundEvent> sound;
    private final float toughness;
    private final float knockbackResistance;

    SovereignArmorMaterial(String name, int durabilityMultiplier, int[] slotProtections, int enchantmentValue,
                           java.util.function.Supplier<SoundEvent> sound, float toughness, float knockbackResistance) {
        this.name = name;
        this.durabilityMultiplier = durabilityMultiplier;
        this.slotProtections = slotProtections;
        this.enchantmentValue = enchantmentValue;
        this.sound = sound;
        this.toughness = toughness;
        this.knockbackResistance = knockbackResistance;
    }

    @Override
    public int getDurabilityForType(ArmorItem.Type type) {
        return HEALTH_PER_SLOT.getOrDefault(type, 13) * durabilityMultiplier;
    }

    @Override
    public int getDefenseForType(ArmorItem.Type type) {
        return switch (type) {
            case HELMET -> slotProtections[0];
            case CHESTPLATE -> slotProtections[1];
            case LEGGINGS -> slotProtections[2];
            case BOOTS -> slotProtections[3];
        };
    }

    @Override
    public int getEnchantmentValue() {
        return enchantmentValue;
    }

    @Override
    public SoundEvent getEquipSound() {
        return sound.get();
    }

    @Override
    public Ingredient getRepairIngredient() {
        return Ingredient.of(Items.NETHERITE_INGOT);
    }

    @Override
    public String getName() {
        return ModTek.MOD_ID + ":" + name;
    }

    @Override
    public float getToughness() {
        return toughness;
    }

    @Override
    public float getKnockbackResistance() {
        return knockbackResistance;
    }
}
