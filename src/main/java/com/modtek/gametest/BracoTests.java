package com.modtek.gametest;

import com.modtek.ModTek;
import com.modtek.core.ModBlocks;
import com.modtek.core.logistics.ConveyorBlock;
import com.modtek.core.logistics.ConveyorBlockEntity;
import com.modtek.factory.LineRecipes;
import com.modtek.factory.RobotArmBlock;
import com.modtek.factory.RobotArmBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** Bracos roboticos numa linha de esteiras. */
@GameTestHolder(ModTek.MOD_ID)
@PrefixGameTestTemplate(false)
public final class BracoTests {
    private static final String BOX = "caixa_teste";

    private BracoTests() {}

    private static Item mod(String id) { return BuiltInRegistries.ITEM.get(ModTek.id(id)); }

    private static Direction dir(GameTestHelper h, int dx, int dz) {
        BlockPos a = h.absolutePos(BlockPos.ZERO), b = h.absolutePos(new BlockPos(dx, 0, dz));
        return Direction.fromDelta(b.getX() - a.getX(), 0, b.getZ() - a.getZ());
    }

    private static ChestBlockEntity chest(GameTestHelper h, BlockPos at, ItemStack... in) {
        h.setBlock(at, Blocks.CHEST);
        ChestBlockEntity c = (ChestBlockEntity) h.getBlockEntity(at);
        for (int i = 0; i < in.length; i++) c.setItem(i, in[i]);
        return c;
    }

    private static void belt(GameTestHelper h, BlockPos at, Direction d) {
        h.getLevel().setBlock(h.absolutePos(at), ModBlocks.CONVEYOR.get().defaultBlockState().setValue(ConveyorBlock.FACING, d), 3);
        h.onEachTick(() -> ((ConveyorBlockEntity) h.getBlockEntity(at)).charge(200));
    }

    private static RobotArmBlockEntity arm(GameTestHelper h, BlockPos at, Direction d) {
        h.getLevel().setBlock(h.absolutePos(at), ModBlocks.ROBOT_ARM.get().defaultBlockState().setValue(RobotArmBlock.FACING, d), 3);
        return (RobotArmBlockEntity) h.getBlockEntity(at);
    }

    /** Tres bracos, um cabo so (a energia vem das esteiras): chapa entra, motor sai. */
    @GameTest(template = BOX, timeoutTicks = 1200)
    public static void linhaDeBracosFazOMotor(GameTestHelper h) {
        Direction east = dir(h, 1, 0), south = dir(h, 0, 1);
        chest(h, new BlockPos(2, 2, 4), new ItemStack(mod("steel_plate"), 2));
        String[] parts = {"coil_magnet", "precision_shaft", "bearing_ring"};
        for (int i = 0; i < 3; i++) {
            belt(h, new BlockPos(3 + i, 2, 4), east);
            chest(h, new BlockPos(3 + i, 2, 2), new ItemStack(mod(parts[i]), 8));
            arm(h, new BlockPos(3 + i, 2, 3), south).setStep(LineRecipes.ALL.get(i));
        }
        ChestBlockEntity out = chest(h, new BlockPos(6, 2, 4));
        h.succeedWhen(() -> h.assertTrue(out.countItem(mod("drive_motor")) == 2, "motores " + out.countItem(mod("drive_motor"))
                + " " + ((RobotArmBlockEntity) h.getBlockEntity(new BlockPos(3, 2, 3))).report().getString()));
    }

    /** Um braco poe na esteira, outro no fim tira e guarda. */
    @GameTest(template = BOX, timeoutTicks = 800)
    public static void bracoAlimentaEDescarrega(GameTestHelper h) {
        Direction east = dir(h, 1, 0), south = dir(h, 0, 1);
        belt(h, new BlockPos(4, 2, 6), east);
        belt(h, new BlockPos(5, 2, 6), east);
        h.setBlock(new BlockPos(6, 2, 6), Blocks.STONE);
        chest(h, new BlockPos(4, 2, 4), new ItemStack(Items.WHEAT, 3));
        ChestBlockEntity out = chest(h, new BlockPos(5, 2, 4));
        RobotArmBlockEntity in = arm(h, new BlockPos(4, 2, 5), south);
        in.setFilter(new ItemStack(Items.WHEAT));
        RobotArmBlockEntity take = arm(h, new BlockPos(5, 2, 5), south);
        h.onEachTick(() -> {
            in.charge(100);
            take.charge(100);
        });
        h.succeedWhen(() -> h.assertTrue(out.countItem(Items.WHEAT) == 3, "trigo " + out.countItem(Items.WHEAT) + " " + in.report().getString() + " | " + take.report().getString()));
    }

    /** Um braco fabrica uma receita comum; outros dois colocam e tiram de uma fornalha. */
    @GameTest(template = BOX, timeoutTicks = 1200)
    public static void bracoFabricaEUsaFornalha(GameTestHelper h) {
        Direction south = dir(h, 0, 1);
        chest(h, new BlockPos(2, 2, 2), new ItemStack(Items.IRON_INGOT, 6));
        ChestBlockEntity buckets = chest(h, new BlockPos(2, 2, 4));
        RobotArmBlockEntity maker = arm(h, new BlockPos(2, 2, 3), south);
        maker.cycle(new ItemStack(Items.BUCKET));
        chest(h, new BlockPos(5, 2, 2), new ItemStack(Items.RAW_IRON, 2));
        chest(h, new BlockPos(7, 2, 4), new ItemStack(Items.COAL, 4));
        h.setBlock(new BlockPos(5, 2, 4), Blocks.FURNACE);
        RobotArmBlockEntity raw = arm(h, new BlockPos(5, 2, 3), south);
        raw.setFilter(new ItemStack(Items.RAW_IRON));
        RobotArmBlockEntity coal = arm(h, new BlockPos(6, 2, 4), dir(h, -1, 0));
        coal.setFilter(new ItemStack(Items.COAL));
        RobotArmBlockEntity take = arm(h, new BlockPos(5, 2, 5), dir(h, 0, -1));
        ChestBlockEntity ingots = chest(h, new BlockPos(5, 2, 6));
        h.onEachTick(() -> {
            for (RobotArmBlockEntity a : new RobotArmBlockEntity[]{maker, raw, coal, take}) a.charge(100);
        });
        h.succeedWhen(() -> h.assertTrue(buckets.countItem(Items.BUCKET) == 2 && ingots.countItem(Items.IRON_INGOT) >= 2,
                "baldes " + buckets.countItem(Items.BUCKET) + " lingotes " + ingots.countItem(Items.IRON_INGOT) + " " + maker.report().getString() + " | " + take.report().getString()));
    }
}
