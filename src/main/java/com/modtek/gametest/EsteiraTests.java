package com.modtek.gametest;

import com.modtek.ModTek;
import com.modtek.core.ModBlocks;
import com.modtek.core.ModItems;
import com.modtek.core.logistics.ConveyorBlock;
import com.modtek.core.logistics.ConveyorBlockEntity;
import com.modtek.machines.shaping.ShapingMachineBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** Esteira: leva, faz curva, alimenta maquina, espera quando a saida enche e nunca cria nem some com item. */
@GameTestHolder(ModTek.MOD_ID)
@PrefixGameTestTemplate(false)
public final class EsteiraTests {
    private static final String BOX = "caixa_teste";

    private EsteiraTests() {}

    private static ConveyorBlockEntity belt(GameTestHelper h, int x, int z, Direction worldDir, int fe) {
        BlockPos at = new BlockPos(x, 2, z);
        h.setBlock(at, ModBlocks.CONVEYOR.get());
        h.getLevel().setBlock(h.absolutePos(at), ModBlocks.CONVEYOR.get().defaultBlockState().setValue(ConveyorBlock.FACING, worldDir), 3);
        ConveyorBlockEntity be = (ConveyorBlockEntity) h.getBlockEntity(at);
        for (int i = 0; i < 5; i++) be.charge(fe);
        return be;
    }

    /** Direcao no mundo de um passo (dx, dz) na estrutura, que o teste pode girar. */
    private static Direction dir(GameTestHelper h, int dx, int dz) {
        BlockPos a = h.absolutePos(BlockPos.ZERO), b = h.absolutePos(new BlockPos(dx, 0, dz));
        return Direction.fromDelta(b.getX() - a.getX(), 0, b.getZ() - a.getZ());
    }

    private static Item plate() { return net.minecraft.core.registries.BuiltInRegistries.ITEM.get(new net.minecraft.resources.ResourceLocation("modtek:iron_plate")); }

    private static int count(GameTestHelper h, BlockPos chest, Item item) { return ((ChestBlockEntity) h.getBlockEntity(chest)).countItem(item); }

    @GameTest(template = BOX, timeoutTicks = 400)
    public static void esteiraLevaEFazCurva(GameTestHelper h) {
        BlockPos from = new BlockPos(2, 2, 4), to = new BlockPos(6, 2, 8);
        h.setBlock(from, Blocks.CHEST);
        h.setBlock(to, Blocks.CHEST);
        ((ChestBlockEntity) h.getBlockEntity(from)).setItem(0, new ItemStack(Items.DIAMOND, 64));
        for (int x = 3; x <= 5; x++) belt(h, x, 4, dir(h, 1, 0), 200);
        for (int z = 4; z <= 7; z++) belt(h, 6, z, dir(h, 0, 1), 200);
        h.succeedWhen(() -> h.assertTrue(count(h, to, Items.DIAMOND) == 64 && count(h, from, Items.DIAMOND) == 0, "chegaram " + count(h, to, Items.DIAMOND)));
    }

    @GameTest(template = BOX, timeoutTicks = 200)
    public static void esteiraParaSemEnergiaEEsperaSaidaCheia(GameTestHelper h) {
        BlockPos to = new BlockPos(5, 2, 4);
        h.setBlock(to, Blocks.CHEST);
        ChestBlockEntity c = (ChestBlockEntity) h.getBlockEntity(to);
        for (int i = 0; i < 27; i++) c.setItem(i, new ItemStack(Items.DIRT, 64));
        ConveyorBlockEntity full = belt(h, 4, 4, dir(h, 1, 0), 200), dry = belt(h, 4, 8, dir(h, 1, 0), 0);
        full.offer(new ItemStack(Items.EMERALD, 7), 0, 0, false);
        dry.offer(new ItemStack(Items.EMERALD, 7), 0, 0, false);
        h.runAtTickTime(60, () -> {
            h.assertTrue(full.loads().size() == 1 && full.loads().get(0).stack.getCount() == 7 && full.loads().get(0).pos == 1f, "com o bau cheio o item devia esperar na ponta");
            h.assertTrue(dry.loads().get(0).pos == 0f, "sem energia a esteira andou");
            c.setItem(0, ItemStack.EMPTY);
        });
        h.runAtTickTime(80, () -> {
            h.assertTrue(full.loads().isEmpty() && c.countItem(Items.EMERALD) == 7, "nao entregou quando abriu espaco: na lona " + full.loads().size() + ", esmeraldas " + c.countItem(Items.EMERALD) + ", vaga com " + c.getItem(0)
                    + ", carga " + full.stored() + ", bau vivo " + !c.isRemoved() + ", esteira viva " + !full.isRemoved());
            h.succeed();
        });
    }

    /** Lingote no bau -> esteira -> martelo -> esteira -> chapa no bau: 1 por 1, sem perder a materia-prima pela saida. */
    @GameTest(template = BOX, timeoutTicks = 1600)
    public static void linhaDeChapas(GameTestHelper h) {
        BlockPos from = new BlockPos(2, 2, 4), ham = new BlockPos(5, 2, 4), to = new BlockPos(8, 2, 4);
        h.setBlock(from, Blocks.CHEST);
        h.setBlock(ham, ModBlocks.RESONANT_HAMMER.get());
        h.setBlock(to, Blocks.CHEST);
        ((ChestBlockEntity) h.getBlockEntity(from)).setItem(0, new ItemStack(Items.IRON_INGOT, 6));
        for (int x : new int[]{3, 4, 6, 7}) belt(h, x, 4, dir(h, 1, 0), 200);
        ShapingMachineBlockEntity m = (ShapingMachineBlockEntity) h.getBlockEntity(ham);
        m.items().setStackInSlot(ShapingMachineBlockEntity.TOOL, new ItemStack(ModItems.RESONATOR_CRYSTAL.get()));
        for (int i = 0; i < 32; i++) m.getCapability(ForgeCapabilities.ENERGY, null).ifPresent(e -> e.receiveEnergy(1024, false));
        h.succeedWhen(() -> h.assertTrue(count(h, to, plate()) == 6 && count(h, to, Items.IRON_INGOT) == 0, "chapas " + count(h, to, plate())));
    }

    @GameTest(template = BOX, timeoutTicks = 100)
    public static void esteiraPegaDoChaoSalvaEDerruba(GameTestHelper h) {
        ConveyorBlockEntity be = belt(h, 4, 4, dir(h, 1, 0), 0);
        BlockPos at = h.absolutePos(new BlockPos(4, 2, 4));
        ItemEntity e = new ItemEntity(h.getLevel(), at.getX() + .5, at.getY() + 1, at.getZ() + .5, new ItemStack(Items.GOLD_INGOT, 9), 0, 0, 0);
        h.getLevel().addFreshEntity(e);
        h.runAtTickTime(40, () -> {
            h.assertTrue(!e.isAlive() && be.loads().size() == 1, "nao pegou o item do chao");
            CompoundTag t = be.saveWithoutMetadata();
            ConveyorBlockEntity copy = new ConveyorBlockEntity(at, be.getBlockState());
            copy.load(t);
            h.assertTrue(copy.loads().get(0).stack.getCount() == 9 && copy.stored() == be.stored(), "nao salvou");
            h.getLevel().removeBlock(at, false);
            int n = h.getLevel().getEntities(EntityType.ITEM, new net.minecraft.world.phys.AABB(at).inflate(2), x -> x.getItem().is(Items.GOLD_INGOT)).stream().mapToInt(x -> x.getItem().getCount()).sum();
            h.assertTrue(n == 9, "ao quebrar cairam " + n);
            h.succeed();
        });
    }
}
