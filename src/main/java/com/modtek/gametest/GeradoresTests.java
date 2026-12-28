package com.modtek.gametest;

import com.modtek.ModTek;
import com.modtek.core.ModBlocks;
import com.modtek.core.ModItems;
import com.modtek.machines.peltier.PeltierGeneratorBlock;
import com.modtek.machines.piezo.PiezoGeneratorBlockEntity;
import com.modtek.machines.wind.WindTurbineBlock;
import com.modtek.machines.wind.WindTurbineBlockEntity;
import com.modtek.machines.TallPart;
import com.modtek.machines.MonitoredPlant;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** Geradores pequenos: rendem o que o manual e as telas dizem. */
@GameTestHolder(ModTek.MOD_ID)
@PrefixGameTestTemplate(false)
public final class GeradoresTests {
    private static final String BOX = "caixa_teste";

    private GeradoresTests() {}

    private static void near(GameTestHelper h, String what, float got, float want, float tolerance) {
        h.assertTrue(Math.abs(got - want) <= want * tolerance, what + ": rendeu " + got + ", o manual diz " + want);
    }

    /** Peltier nas tres montagens que o manual ensina. */
    @GameTest(template = BOX)
    public static void peltierRendeOQueOManualDiz(GameTestHelper h) {
        BlockState flow = Blocks.WATER.defaultBlockState().setValue(net.minecraft.world.level.block.LiquidBlock.LEVEL, 1);
        float[] want = {37, 85, 130};
        BlockState[][] use = {{Blocks.MAGMA_BLOCK.defaultBlockState(), flow}, {Blocks.LAVA.defaultBlockState(), flow}, {Blocks.LAVA.defaultBlockState(), Blocks.BLUE_ICE.defaultBlockState()}};
        for (int i = 0; i < 3; i++) {
            BlockPos p = new BlockPos(5, 3, 5);
            for (int x = 3; x < 8; x++) for (int z = 3; z < 8; z++) h.setBlock(new BlockPos(x, 2, z), Blocks.STONE);
            h.setBlock(p, ModBlocks.PELTIER_GENERATOR.get().defaultBlockState().setValue(PeltierGeneratorBlock.FACING, Direction.NORTH));
            h.setBlock(p.north(), use[i][0]);
            h.setBlock(p.south(), use[i][1]);
            BlockEntity be = h.getBlockEntity(p);
            CompoundTag t = be.saveWithoutMetadata();
            t.putBoolean("Fan", i == 1);
            t.putInt("Energy", 1000);
            be.load(t);
            for (int k = 0; k < 600; k++) PoderesTests.tick(h, be);
            near(h, "Peltier montagem " + i, ((MonitoredPlant) be).plantOutput(), want[i], 0.12f);
            for (BlockPos q : new BlockPos[]{p, p.north(), p.south()}) h.setBlock(q, Blocks.AIR);
        }
        h.succeed();
    }

    /** Eolica: a curva de altitude, o rolamento e o teto; coberta por um bloco ela para. */
    @GameTest(template = BOX)
    public static void eolicaSegueAAltitude(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos base = h.absolutePos(new BlockPos(10, 2, 10));
        // o mundo de teste tem relevo aleatorio: um morro nesta coluna enterrava a torre de Y 64 (era o teste que falhava as vezes)
        for (BlockPos q : BlockPos.betweenClosed(new BlockPos(base.getX() - 5, 60, base.getZ() - 5), new BlockPos(base.getX() + 5, 140, base.getZ() + 5)))
            if (!level.getBlockState(q).isAir()) level.setBlock(q, Blocks.AIR.defaultBlockState(), 18);
        for (int y : new int[]{64, 110, 160, 220}) for (int tier = 1; tier <= 3; tier++) {
            BlockPos p = new BlockPos(base.getX(), y, base.getZ());
            BlockState s = ModBlocks.WIND_TURBINE.get().defaultBlockState();
            for (TallPart part : TallPart.values()) level.setBlock(p.above(part.index()), s.setValue(WindTurbineBlock.PART, part), 18);
            var be = (WindTurbineBlockEntity) level.getBlockEntity(p);
            var item = (tier == 1 ? ModItems.AXIAL_BEARING_T1 : tier == 2 ? ModItems.AXIAL_BEARING_T2 : ModItems.AXIAL_BEARING_T3).get();
            be.items().setStackInSlot(0, new ItemStack(item));
            for (int k = 0; k < 50; k++) PoderesTests.tick(h, be);
            float want = Math.min(WindTurbineBlockEntity.altitudeBase(y), item.unlimited() ? 9999 : item.limit()) * item.efficiency();
            near(h, "Eolica Y" + y + " T" + tier + " (topo da coluna " + level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, p.getX(), p.getZ()) + ")", be.plantOutput(), want, 0.09f);
            level.setBlock(p.above(5), Blocks.GLASS.defaultBlockState(), 18);
            for (int k = 0; k < 50; k++) PoderesTests.tick(h, be);
            h.assertTrue(be.plantOutput() == 0, "Eolica coberta ainda gera");
            level.setBlock(p.above(5), Blocks.AIR.defaultBlockState(), 18);
            for (int k = 2; k >= 0; k--) level.setBlock(p.above(k), Blocks.AIR.defaultBlockState(), 18);
        }
        h.succeed();
    }

    /** Piezo: as faixas de FE por pancada, a recarga de 5 ticks e o cristal que racha em 500 pulsos. */
    @GameTest(template = BOX)
    public static void piezoCumpreAsFaixas(GameTestHelper h) {
        BlockPos p = new BlockPos(5, 3, 5);
        h.setBlock(p, ModBlocks.PIEZO_GENERATOR.get());
        var be = (PiezoGeneratorBlockEntity) h.getBlockEntity(p);
        be.impactFromFall(null, 5);
        PoderesTests.tick(h, be);
        h.assertTrue(be.saveWithoutMetadata().getInt("Energy") == 0, "sem cristal gerou energia");
        be.items().setStackInSlot(0, new ItemStack(ModItems.PIEZO_CRYSTAL.get()));
        float[][] cases = {{0.2f, 40, 80}, {1.25f, 150, 250}, {3f, 400, 800}, {30f, 800, 800}};
        for (float[] c : cases) {
            int before = be.saveWithoutMetadata().getInt("Energy");
            be.impactFromFall(null, c[0]);
            be.impactFromFall(null, c[0]);                                       // duas pancadas juntas contam uma vez
            for (int k = 0; k < 6; k++) PoderesTests.tick(h, be);
            int got = be.saveWithoutMetadata().getInt("Energy") - before;
            h.assertTrue(got >= c[1] && got <= c[2], "queda de " + c[0] + " deu " + got + " FE");
        }
        for (int i = 4; i < 500; i++) {
            h.assertTrue(be.hasCrystal(), "o cristal rachou cedo, no pulso " + i);
            be.impactFromPiston();
            for (int k = 0; k < 6; k++) PoderesTests.tick(h, be);
        }
        h.assertTrue(!be.hasCrystal(), "o cristal passou de 500 pulsos");
        h.succeed();
    }
}
