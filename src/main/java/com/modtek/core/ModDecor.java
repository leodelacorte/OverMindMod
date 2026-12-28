package com.modtek.core;

import com.modtek.ModTek;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.DoubleHighBlockItem;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.GlassBlock;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Blocos de construcao nas cores de cada Era (tools/decoracao/gerar_decoracao.py): painel com escada e laje, piso,
 * grade, viga, vidro, luminaria e corrimao. Aba criativa propria.
 */
public final class ModDecor {
    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, ModTek.MOD_ID);
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, ModTek.MOD_ID);
    private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, ModTek.MOD_ID);

    /** id -> bloco, na ordem da aba criativa. */
    public static final Map<String, RegistryObject<? extends Block>> ALL = new LinkedHashMap<>();

    static {
        era("workshop", MapColor.COLOR_GRAY, SoundType.METAL, 14, "shelf");
        era("ceramic", MapColor.QUARTZ, SoundType.DEEPSLATE_TILES, 15, "cabinet");
        era("titanium", MapColor.COLOR_BLACK, SoundType.NETHERITE_BLOCK, 15, "console");
    }

    private static final RegistryObject<CreativeModeTab> TAB = TABS.register("decor", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.modtek.decor"))
            .icon(() -> new ItemStack(ALL.get("workshop_panel").get()))
            .displayItems((params, out) -> ALL.values().forEach(b -> out.accept(b.get())))
            .build());

    private ModDecor() {}

    private static void era(String e, MapColor color, SoundType sound, int light, String signature) {
        Supplier<BlockBehaviour.Properties> p = () -> BlockBehaviour.Properties.of().mapColor(color).strength(2.5F, 8.0F).requiresCorrectToolForDrops().sound(sound);
        Supplier<BlockBehaviour.Properties> open = () -> p.get().noOcclusion().isValidSpawn((s, l, at, t) -> false).isSuffocating((s, l, at) -> false).isViewBlocking((s, l, at) -> false);
        RegistryObject<Block> panel = add(e + "_panel", () -> new Block(p.get()));
        add(e + "_panel_stairs", () -> new StairBlock(() -> panel.get().defaultBlockState(), p.get()));
        add(e + "_panel_slab", () -> new SlabBlock(p.get()));
        add(e + "_tiles", () -> new Block(p.get()));
        add(e + "_grate", () -> new GlassBlock(open.get()));
        add(e + "_beam", () -> new RotatedPillarBlock(p.get()));
        add(e + "_glass", () -> new GlassBlock(open.get().sound(SoundType.GLASS)));
        add(e + "_lamp", () -> new Block(p.get().lightLevel(s -> light)));
        add(e + "_railing", () -> new IronBarsBlock(p.get().noOcclusion()));
        add(e + "_tread_plate", () -> new Block(p.get()));                                      // area 7: piso industrial
        add(e + "_panel_wall", () -> new WallBlock(p.get().forceSolidOn()));
        add(e + "_glass_pane", () -> new IronBarsBlock(open.get().sound(SoundType.GLASS)));
        add(e + "_hazard", () -> new Block(p.get()));
        add(e + "_panel_smooth", () -> new Block(p.get()));                                // painel liso que se junta
        RegistryObject<Block> door = BLOCKS.register(e + "_door", () -> new DoorBlock(open.get(), BlockSetType.STONE));
        ITEMS.register(e + "_door", () -> new DoubleHighBlockItem(door.get(), new Item.Properties()));
        ALL.put(e + "_door", door);
        add(e + "_trapdoor", () -> new TrapDoorBlock(open.get(), BlockSetType.STONE));
        add(e + "_table", () -> new ShapedDecor.Table(p.get().noOcclusion()));
        add(e + "_duct", () -> new ShapedDecor.Duct(p.get().noOcclusion()));
        add(e + "_" + signature, () -> new ShapedDecor.Front(p.get()));
    }

    private static <T extends Block> RegistryObject<T> add(String id, Supplier<T> block) {
        RegistryObject<T> b = BLOCKS.register(id, block);
        ITEMS.register(id, () -> new BlockItem(b.get(), new Item.Properties()));
        ALL.put(id, b);
        return b;
    }

    public static void register(IEventBus bus) {
        BLOCKS.register(bus);
        ITEMS.register(bus);
        TABS.register(bus);
    }
}
