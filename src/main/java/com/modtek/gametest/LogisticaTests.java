package com.modtek.gametest;

import com.modtek.ModTek;
import com.modtek.core.ModBlocks;
import com.modtek.core.logistics.ConveyorBlock;
import com.modtek.core.logistics.ConveyorBlockEntity;
import com.modtek.core.logistics.LogisticsBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** Fase de logistica: cada peca, do bau de origem ao de destino. */
@GameTestHolder(ModTek.MOD_ID)
@PrefixGameTestTemplate(false)
public final class LogisticaTests {
    private static final String BOX = "caixa_teste";

    private LogisticaTests() {}

    private static Direction dir(GameTestHelper h, int dx, int dz) {
        BlockPos a = h.absolutePos(BlockPos.ZERO), b = h.absolutePos(new BlockPos(dx, 0, dz));
        return Direction.fromDelta(b.getX() - a.getX(), 0, b.getZ() - a.getZ());
    }

    private static void belt(GameTestHelper h, Block block, BlockPos at, Direction d) {
        h.getLevel().setBlock(h.absolutePos(at), block.defaultBlockState().setValue(ConveyorBlock.FACING, d), 3);
        h.onEachTick(() -> ((ConveyorBlockEntity) h.getBlockEntity(at)).charge(200));
    }

    private static ChestBlockEntity chest(GameTestHelper h, BlockPos at) {
        h.setBlock(at, Blocks.CHEST);
        return (ChestBlockEntity) h.getBlockEntity(at);
    }

    @GameTest(template = BOX, timeoutTicks = 600)
    public static void divisorReparte(GameTestHelper h) {
        Direction east = dir(h, 1, 0);
        ChestBlockEntity in = chest(h, new BlockPos(2, 2, 4));
        for (int i = 0; i < 3; i++) in.setItem(i, new ItemStack(Items.COBBLESTONE, 16));
        belt(h, ModBlocks.CONVEYOR.get(), new BlockPos(3, 2, 4), east);
        belt(h, ModBlocks.BELT_SPLITTER.get(), new BlockPos(4, 2, 4), east);
        ChestBlockEntity front = chest(h, new BlockPos(5, 2, 4)), a = chest(h, new BlockPos(4, 2, 3)), b = chest(h, new BlockPos(4, 2, 5));
        h.succeedWhen(() -> {
            int f = front.countItem(Items.COBBLESTONE), x = a.countItem(Items.COBBLESTONE), y = b.countItem(Items.COBBLESTONE);
            h.assertTrue(f == 16 && x == 16 && y == 16, "frente " + f + " lados " + x + " " + y);
        });
    }

    @GameTest(template = BOX, timeoutTicks = 600)
    public static void filtroSeparaOMarcado(GameTestHelper h) {
        Direction east = dir(h, 1, 0), right = east.getClockWise();
        ChestBlockEntity in = chest(h, new BlockPos(2, 2, 4));
        in.setItem(0, new ItemStack(Items.COBBLESTONE, 8));
        in.setItem(1, new ItemStack(Items.WHEAT, 8));
        belt(h, ModBlocks.CONVEYOR.get(), new BlockPos(3, 2, 4), east);
        BlockPos at = new BlockPos(4, 2, 4);
        belt(h, ModBlocks.BELT_FILTER.get(), at, east);
        ((LogisticsBlockEntity) h.getBlockEntity(at)).mark(new ItemStack(Items.WHEAT));
        ChestBlockEntity front = chest(h, new BlockPos(5, 2, 4));
        h.setBlock(new BlockPos(4, 2, 3), Blocks.AIR);
        h.getLevel().setBlock(h.absolutePos(at).relative(right), Blocks.CHEST.defaultBlockState(), 3);
        ChestBlockEntity side = (ChestBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(at).relative(right));
        h.succeedWhen(() -> h.assertTrue(front.countItem(Items.COBBLESTONE) == 8 && side.countItem(Items.WHEAT) == 8,
                "frente " + front.countItem(Items.COBBLESTONE) + " lado " + side.countItem(Items.WHEAT)));
    }

    @GameTest(template = BOX, timeoutTicks = 600)
    public static void elevadorSobe(GameTestHelper h) {
        Direction east = dir(h, 1, 0);
        chest(h, new BlockPos(2, 2, 4)).setItem(0, new ItemStack(Items.COBBLESTONE, 8));
        belt(h, ModBlocks.CONVEYOR.get(), new BlockPos(3, 2, 4), east);
        for (int y = 2; y <= 4; y++) belt(h, ModBlocks.BELT_LIFT.get(), new BlockPos(4, y, 4), east);
        ChestBlockEntity out = chest(h, new BlockPos(5, 4, 4));
        h.succeedWhen(() -> h.assertTrue(out.countItem(Items.COBBLESTONE) == 8, "em cima: " + out.countItem(Items.COBBLESTONE)));
    }

    @GameTest(template = BOX, timeoutTicks = 600)
    public static void ponteCruza(GameTestHelper h) {
        Direction east = dir(h, 1, 0);
        chest(h, new BlockPos(1, 2, 4)).setItem(0, new ItemStack(Items.COBBLESTONE, 8));
        belt(h, ModBlocks.CONVEYOR.get(), new BlockPos(2, 2, 4), east);
        belt(h, ModBlocks.BELT_BRIDGE.get(), new BlockPos(3, 2, 4), east);
        belt(h, ModBlocks.CONVEYOR.get(), new BlockPos(4, 2, 4), dir(h, 0, 1));           // a linha que passa por baixo
        belt(h, ModBlocks.BELT_BRIDGE.get(), new BlockPos(5, 2, 4), east);
        ChestBlockEntity out = chest(h, new BlockPos(6, 2, 4));
        h.succeedWhen(() -> h.assertTrue(out.countItem(Items.COBBLESTONE) == 8, "do outro lado: " + out.countItem(Items.COBBLESTONE)));
    }

    @GameTest(template = BOX, timeoutTicks = 800)
    public static void prensaDeEsteiraFazChapas(GameTestHelper h) {
        Direction east = dir(h, 1, 0);
        chest(h, new BlockPos(2, 2, 4)).setItem(0, new ItemStack(Items.IRON_INGOT, 4));
        belt(h, ModBlocks.CONVEYOR.get(), new BlockPos(3, 2, 4), east);
        belt(h, ModBlocks.BELT_PRESS.get(), new BlockPos(4, 2, 4), east);
        belt(h, ModBlocks.CONVEYOR.get(), new BlockPos(5, 2, 4), east);
        ChestBlockEntity out = chest(h, new BlockPos(6, 2, 4));
        var plate = BuiltInRegistries.ITEM.get(new ResourceLocation("modtek", "iron_plate"));
        h.succeedWhen(() -> h.assertTrue(out.countItem(plate) == 4, "chapas: " + out.countItem(plate)));
    }

    @GameTest(template = BOX, timeoutTicks = 1200)
    public static void linhaDeDronesMontaMotores(GameTestHelper h) {
        Direction east = dir(h, 1, 0);
        var mod = (java.util.function.Function<String, net.minecraft.world.item.Item>) id -> BuiltInRegistries.ITEM.get(new ResourceLocation("modtek", id));
        chest(h, new BlockPos(1, 2, 4)).setItem(0, new ItemStack(mod.apply("steel_plate"), 3));
        belt(h, ModBlocks.CONVEYOR.get(), new BlockPos(2, 2, 4), east);
        String[] parts = {"coil_magnet", "precision_shaft", "bearing_ring"};
        for (int i = 0; i < 3; i++) {
            chest(h, new BlockPos(3 + i, 2, 3)).setItem(0, new ItemStack(mod.apply(parts[i]), 16));
            belt(h, ModBlocks.DRONE_BENCH.get(), new BlockPos(3 + i, 2, 4), east);
        }
        ((LogisticsBlockEntity) h.getBlockEntity(new BlockPos(3, 2, 4))).addDrone();
        ChestBlockEntity out = chest(h, new BlockPos(6, 2, 4));
        h.succeedWhen(() -> h.assertTrue(out.countItem(mod.apply("drive_motor")) == 3, "motores: " + out.countItem(mod.apply("drive_motor"))));
    }
}
