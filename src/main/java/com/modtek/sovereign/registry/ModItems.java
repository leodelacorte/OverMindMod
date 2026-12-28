package com.modtek.sovereign.registry;

import com.modtek.ModTek;
import com.modtek.sovereign.artillery.ArmWeapon;
import com.modtek.sovereign.item.InjectionItem;
import com.modtek.sovereign.item.SovereignArmorItem;
import com.modtek.sovereign.item.SovereignArmorMaterial;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** Itens da armadura Sovereign e das seringas, registrados no mod ModTek. */
public final class ModItems {
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, ModTek.MOD_ID);

    public static final RegistryObject<Item> INJECTION_ARTILLERY = ITEMS.register("injection_artillery",
            () -> new InjectionItem(ArmWeapon.ARTILLERY));
    public static final RegistryObject<Item> INJECTION_WARRIOR = ITEMS.register("injection_warrior",
            () -> new InjectionItem(ArmWeapon.WARRIOR));

    public static final RegistryObject<Item> SOVEREIGN_HOOD = ITEMS.register("sovereign_hood",
            () -> new SovereignArmorItem(SovereignArmorMaterial.INSTANCE, ArmorItem.Type.HELMET,
                    new Item.Properties().fireResistant().stacksTo(1)));
    public static final RegistryObject<Item> SOVEREIGN_CHESTPLATE = ITEMS.register("sovereign_chestplate",
            () -> new SovereignArmorItem(SovereignArmorMaterial.INSTANCE, ArmorItem.Type.CHESTPLATE,
                    new Item.Properties().fireResistant().stacksTo(1)));
    public static final RegistryObject<Item> SOVEREIGN_LEGGINGS = ITEMS.register("sovereign_leggings",
            () -> new SovereignArmorItem(SovereignArmorMaterial.INSTANCE, ArmorItem.Type.LEGGINGS,
                    new Item.Properties().fireResistant().stacksTo(1)));
    public static final RegistryObject<Item> SOVEREIGN_BOOTS = ITEMS.register("sovereign_boots",
            () -> new SovereignArmorItem(SovereignArmorMaterial.INSTANCE, ArmorItem.Type.BOOTS,
                    new Item.Properties().fireResistant().stacksTo(1)));

    private ModItems() {
    }

    public static void register(IEventBus modBus) {
        ITEMS.register(modBus);
    }
}
