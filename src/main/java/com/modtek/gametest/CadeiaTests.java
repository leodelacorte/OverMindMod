package com.modtek.gametest;

import com.modtek.ModTek;
import com.modtek.ai.brain.AiProduction;
import com.modtek.automation.AutoAssemblerBlock;
import com.modtek.automation.FarmStationBlock;
import com.modtek.automation.FarmStationBlockEntity;
import com.modtek.automation.AutoAssemblerBlockEntity;
import com.modtek.automation.MechanicalDrillBlock;
import com.modtek.automation.MegaMachineBlock;
import com.modtek.automation.MegaMachineBlockEntity;
import com.modtek.automation.MechanicalHarvesterBlock;
import com.modtek.core.ModBlocks;
import com.modtek.core.ModItems;
import com.modtek.core.machine.ProductionMeter;
import com.modtek.core.logistics.ConveyorBlock;
import com.modtek.core.logistics.ConveyorBlockEntity;
import com.modtek.core.logistics.ItemPipeBlock;
import com.modtek.core.logistics.PipeMode;
import com.modtek.core.machine.UtilityMachine;
import com.modtek.machines.PairPart;
import com.modtek.machines.furnace.InductionFurnaceBlock;
import com.modtek.machines.furnace.InductionFurnaceBlockEntity;
import com.modtek.machines.shaping.ShapingMachineBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** Fase A1: cada elo da linha de producao, sem ninguem mexer. Um teste que falha mostra onde a linha trava. */
@GameTestHolder(ModTek.MOD_ID)
@PrefixGameTestTemplate(false)
public final class CadeiaTests {
    private static final String BOX = "caixa_teste";

    private CadeiaTests() {}

    private static Direction dir(GameTestHelper h, int dx, int dz) {
        BlockPos a = h.absolutePos(BlockPos.ZERO), b = h.absolutePos(new BlockPos(dx, 0, dz));
        return Direction.fromDelta(b.getX() - a.getX(), 0, b.getZ() - a.getZ());
    }

    private static void set(GameTestHelper h, BlockPos at, BlockState state) {
        h.getLevel().setBlock(h.absolutePos(at), state, 3);
    }

    /** Esteira sempre carregada: aqui o que se testa e o caminho do item, nao a energia. */
    private static void belt(GameTestHelper h, BlockPos at, Direction d) {
        set(h, at, ModBlocks.CONVEYOR.get().defaultBlockState().setValue(ConveyorBlock.FACING, d));
        h.onEachTick(() -> ((ConveyorBlockEntity) h.getBlockEntity(at)).charge(200));
    }

    private static void power(GameTestHelper h, BlockPos at) {
        h.onEachTick(() -> h.getBlockEntity(at).getCapability(ForgeCapabilities.ENERGY, null)
                .ifPresent(e -> e.receiveEnergy(1024, false)));
    }

    private static ChestBlockEntity chest(GameTestHelper h, BlockPos at) {
        h.setBlock(at, Blocks.CHEST);
        return (ChestBlockEntity) h.getBlockEntity(at);
    }

    private static Item item(String id) {
        return BuiltInRegistries.ITEM.get(new ResourceLocation("modtek", id));
    }

    @GameTest(template = BOX, timeoutTicks = 600)
    public static void brocaAlimentaEsteira(GameTestHelper h) {
        BlockPos drill = new BlockPos(5, 2, 3), end = new BlockPos(5, 2, 6);
        set(h, drill, ModBlocks.MECHANICAL_DRILL.get().defaultBlockState().setValue(MechanicalDrillBlock.FACING, dir(h, 0, -1)));
        ChestBlockEntity out = chest(h, end);
        belt(h, drill.south(), dir(h, 0, 1));
        belt(h, drill.south(2), dir(h, 0, 1));
        power(h, drill);
        BlockPos rock = h.absolutePos(drill).relative(dir(h, 0, -1));
        h.onEachTick(() -> {
            if (h.getLevel().getBlockState(rock).isAir()) h.getLevel().setBlock(rock, Blocks.COBBLESTONE.defaultBlockState(), 3);
        });
        h.succeedWhen(() -> h.assertTrue(out.countItem(Items.COBBLESTONE) >= 4, "pedras no bau: " + out.countItem(Items.COBBLESTONE)));
    }

    @GameTest(template = BOX, timeoutTicks = 1600)
    public static void esteiraAlimentaTorno(GameTestHelper h) {
        BlockPos from = new BlockPos(2, 2, 4), lathe = new BlockPos(4, 2, 4), to = new BlockPos(6, 2, 4);
        chest(h, from).setItem(0, new ItemStack(Items.IRON_INGOT, 4));
        h.setBlock(lathe, ModBlocks.CNC_LATHE.get());
        ChestBlockEntity out = chest(h, to);
        ((ShapingMachineBlockEntity) h.getBlockEntity(lathe)).items()
                .setStackInSlot(ShapingMachineBlockEntity.TOOL, new ItemStack(ModItems.LATHE_BIT_STEEL.get()));
        belt(h, new BlockPos(3, 2, 4), dir(h, 1, 0));
        belt(h, new BlockPos(5, 2, 4), dir(h, 1, 0));
        power(h, lathe);
        h.succeedWhen(() -> h.assertTrue(out.countItem(item("precision_shaft")) == 4, "eixos: " + out.countItem(item("precision_shaft"))));
    }

    /** Po do Martelo ate o lingote: a esteira entrega por cima o que assa. */
    @GameTest(template = BOX, timeoutTicks = 800)
    public static void esteiraAlimentaFornalha(GameTestHelper h) {
        BlockPos from = new BlockPos(2, 2, 4), oven = new BlockPos(4, 2, 4), to = new BlockPos(6, 2, 4);
        chest(h, from).setItem(0, new ItemStack(item("iron_dust"), 2));
        h.setBlock(oven, Blocks.FURNACE);
        ((AbstractFurnaceBlockEntity) h.getBlockEntity(oven)).setItem(1, new ItemStack(Items.COAL, 4));
        ChestBlockEntity out = chest(h, to);
        belt(h, new BlockPos(3, 2, 4), dir(h, 1, 0));
        belt(h, new BlockPos(5, 2, 4), dir(h, 1, 0));
        h.succeedWhen(() -> h.assertTrue(out.countItem(Items.IRON_INGOT) == 2, "lingotes: " + out.countItem(Items.IRON_INGOT)));
    }

    @GameTest(template = BOX, timeoutTicks = 1600)
    public static void esteiraAlimentaFornoDeInducao(GameTestHelper h) {
        BlockPos from = new BlockPos(2, 2, 4), oven = new BlockPos(4, 2, 4), to = new BlockPos(6, 2, 4);
        ChestBlockEntity in = chest(h, from);
        in.setItem(0, new ItemStack(Items.IRON_INGOT, 4));
        in.setItem(1, new ItemStack(Items.CHARCOAL, 2));
        Direction facing = dir(h, 1, 0);
        BlockState left = ModBlocks.INDUCTION_FURNACE.get().defaultBlockState().setValue(InductionFurnaceBlock.FACING, facing);
        set(h, oven, left);
        h.getLevel().setBlock(h.absolutePos(oven).relative(InductionFurnaceBlock.partnerDirection(left)),
                left.setValue(InductionFurnaceBlock.PART, PairPart.RIGHT), 3);
        ((InductionFurnaceBlockEntity) h.getBlockEntity(oven)).items()
                .setStackInSlot(InductionFurnaceBlockEntity.SLOT_MOLD, new ItemStack(ModItems.INGOT_MOLD.get()));
        ChestBlockEntity out = chest(h, to);
        belt(h, new BlockPos(3, 2, 4), dir(h, 1, 0));
        belt(h, new BlockPos(5, 2, 4), dir(h, 1, 0));
        power(h, oven);
        h.succeedWhen(() -> h.assertTrue(out.countItem(item("carbon_steel_ingot")) == 4, "aco: " + out.countItem(item("carbon_steel_ingot"))));
    }

    @GameTest(template = BOX, timeoutTicks = 100)
    public static void subprodutoVaiParaOBauDoLado(GameTestHelper h) {
        BlockPos lathe = new BlockPos(4, 2, 4);
        h.setBlock(lathe, ModBlocks.CNC_LATHE.get());
        ChestBlockEntity side = chest(h, lathe.north());
        ((ShapingMachineBlockEntity) h.getBlockEntity(lathe)).items()
                .setStackInSlot(ShapingMachineBlockEntity.SIDE, new ItemStack(item("metal_shavings"), 3));
        h.succeedWhen(() -> h.assertTrue(side.countItem(item("metal_shavings")) == 3, "limalha no bau: " + side.countItem(item("metal_shavings"))));
    }

    /** Bau -> tubo -> Montadora -> bau: a Ceifadeira sai montada sem ninguem mexer. */
    @GameTest(template = BOX, timeoutTicks = 800)
    public static void montadoraMontaSozinha(GameTestHelper h) {
        BlockPos from = new BlockPos(3, 2, 4), pipe = new BlockPos(4, 2, 4), at = new BlockPos(5, 2, 4);
        set(h, at, ModBlocks.AUTO_ASSEMBLER.get().defaultBlockState().setValue(AutoAssemblerBlock.FACING, dir(h, 0, -1)));
        ((UtilityMachine) h.getBlockEntity(at)).items().setStackInSlot(AutoAssemblerBlockEntity.MODEL, new ItemStack(ModItems.MECHANICAL_HARVESTER.get()));
        ChestBlockEntity out = chest(h, at.south());
        ChestBlockEntity in = chest(h, from);
        in.setItem(0, new ItemStack(item("iron_plate"), 2));
        in.setItem(1, new ItemStack(item("precision_shaft"), 1));
        in.setItem(2, new ItemStack(item("bearing_ring"), 2));
        in.setItem(3, new ItemStack(Items.WHEAT, 1));
        in.setItem(4, new ItemStack(item("thin_structural_beam"), 2));
        in.setItem(5, new ItemStack(Items.REDSTONE, 1));
        set(h, pipe, ModBlocks.ITEM_PIPE.get().defaultBlockState()
                .setValue(ItemPipeBlock.ARMS.get(dir(h, -1, 0)), PipeMode.EXTRACT)
                .setValue(ItemPipeBlock.ARMS.get(dir(h, 1, 0)), PipeMode.NORMAL));
        power(h, at);
        h.succeedWhen(() -> h.assertTrue(out.countItem(ModItems.MECHANICAL_HARVESTER.get()) == 1, "nao montou: "
                + ((UtilityMachine) h.getBlockEntity(at)).status()));
    }

    /** O "por minuto" soma os ultimos 60 s e esquece o que passou. */
    @GameTest(template = BOX, timeoutTicks = 20)
    public static void medidorContaOUltimoMinuto(GameTestHelper h) {
        ProductionMeter m = new ProductionMeter();
        m.add(20_000, 3);
        m.add(20_400, 2);
        h.assertTrue(m.perMinute(20_400) == 5 && m.perMinute(21_200) == 2 && m.perMinute(22_000) == 0,
                "medidor: " + m.perMinute(20_400) + " " + m.perMinute(21_200) + " " + m.perMinute(22_000));
        h.succeed();
    }

    /** Trilhos, carro com Lamina e Coletora: o trigo maduro vai parar na saida da Estacao. */
    @GameTest(template = BOX, timeoutTicks = 400)
    public static void farmColheComOCarro(GameTestHelper h) {
        BlockPos at = new BlockPos(2, 2, 6);
        Direction f = dir(h, 0, -1), r = f.getClockWise();
        set(h, at, ModBlocks.FARM_STATION.get().defaultBlockState().setValue(FarmStationBlock.FACING, f.getOpposite()));
        BlockPos abs = h.absolutePos(at);
        for (int i = 1; i <= 2; i++) {
            h.getLevel().setBlock(abs.relative(f, i), ModBlocks.FARM_RAIL.get().defaultBlockState(), 3);
            for (int c = 1; c <= 3; c++) {
                BlockPos crop = abs.relative(f, i).relative(r, c);
                h.getLevel().setBlock(crop.above(2), Blocks.GLOWSTONE.defaultBlockState(), 2);       // sem luz a planta se solta
                h.getLevel().setBlock(crop.below(), Blocks.FARMLAND.defaultBlockState(), 2);
                h.getLevel().setBlock(crop, ((CropBlock) Blocks.WHEAT).getStateForAge(7), 2 | 16);
            }
        }
        UtilityMachine m = (UtilityMachine) h.getBlockEntity(at);
        m.items().setStackInSlot(FarmStationBlockEntity.HEAD_A, new ItemStack(ModItems.FARM_HEAD_BLADE.get()));
        m.items().setStackInSlot(FarmStationBlockEntity.HEAD_B, new ItemStack(ModItems.FARM_HEAD_COLLECTOR.get()));
        power(h, at);
        h.succeedWhen(() -> {
            int wheat = 0;
            for (int s = FarmStationBlockEntity.OUT; s < FarmStationBlockEntity.SLOTS; s++)
                if (m.items().getStackInSlot(s).is(Items.WHEAT)) wheat += m.items().getStackInSlot(s).getCount();
            StringBuilder cells = new StringBuilder();
            for (int i = 1; i <= 2; i++) {
                for (int c = 1; c <= 3; c++) {
                    BlockPos p = abs.relative(f, i).relative(r, c);
                    cells.append(" [").append(i).append(',').append(c).append(' ').append(h.getLevel().getBlockState(p))
                            .append(" sobre ").append(h.getLevel().getBlockState(p.below()).getBlock()).append(']');
                }
            }
            h.assertTrue(wheat == 6, "trigo colhido: " + wheat + ", " + m.status() + ", trilhos " + m.info(0) + cells);
        });
    }

    /** Sem as carcacas a Prensa nao anda; montada, faz um lote de chapas. */
    @GameTest(template = BOX, timeoutTicks = 400)
    public static void prensaGrandeFazChapas(GameTestHelper h) {
        BlockPos at = new BlockPos(4, 2, 5);
        Direction in = dir(h, 0, -1);
        set(h, at, ModBlocks.MEGA_PRESS.get().defaultBlockState().setValue(MegaMachineBlock.FACING, in.getOpposite()));
        UtilityMachine m = (UtilityMachine) h.getBlockEntity(at);
        m.items().setStackInSlot(MegaMachineBlockEntity.IN, new ItemStack(Items.IRON_INGOT, 16));
        power(h, at);
        h.runAtTickTime(30, () -> {
            h.assertTrue(m.status() == UtilityMachine.Status.NO_STRUCTURE, "sem carcaca: " + m.status());
            for (BlockPos p : MegaMachineBlockEntity.casings(h.absolutePos(at), in))
                h.getLevel().setBlock(p, ModBlocks.INDUSTRIAL_CASING.get().defaultBlockState(), 3);
        });
        h.succeedWhen(() -> {
            h.assertTrue(m.items().getStackInSlot(MegaMachineBlockEntity.OUT).getCount() == 16, "chapas: " + m.status());
            for (BlockPos p : MegaMachineBlockEntity.casings(h.absolutePos(at), in))
                h.assertTrue(h.getLevel().getBlockState(p).getValue(com.modtek.automation.IndustrialCasingBlock.FORMED), "carcaca ainda a vista");
        });
    }

    /** Quebrou uma carcaca, ou o controlador: as outras voltam a aparecer. */
    @GameTest(template = BOX, timeoutTicks = 200)
    public static void carcacasVoltamAAparecer(GameTestHelper h) {
        BlockPos at = new BlockPos(4, 2, 5);
        Direction in = dir(h, 0, -1);
        set(h, at, ModBlocks.MEGA_PRESS.get().defaultBlockState().setValue(MegaMachineBlock.FACING, in.getOpposite()));
        var casings = MegaMachineBlockEntity.casings(h.absolutePos(at), in);
        for (BlockPos p : casings) h.getLevel().setBlock(p, ModBlocks.INDUSTRIAL_CASING.get().defaultBlockState(), 3);
        java.util.function.Predicate<BlockPos> hidden = p -> h.getLevel().getBlockState(p).getValue(com.modtek.automation.IndustrialCasingBlock.FORMED);
        h.runAtTickTime(40, () -> {
            h.assertTrue(casings.stream().allMatch(hidden), "montada, deviam sumir");
            h.getLevel().removeBlock(casings.get(0), false);
        });
        h.runAtTickTime(80, () -> {
            h.assertTrue(casings.stream().skip(1).noneMatch(hidden), "faltando uma, deviam voltar");
            h.getLevel().setBlock(casings.get(0), ModBlocks.INDUSTRIAL_CASING.get().defaultBlockState(), 3);
        });
        h.runAtTickTime(120, () -> {
            h.assertTrue(casings.stream().allMatch(hidden), "montada de novo");
            h.getLevel().removeBlock(h.absolutePos(at), false);
            h.assertTrue(casings.stream().noneMatch(hidden), "sem controlador, deviam voltar");
            h.succeed();
        });
    }

    /** 60 chapas por minuto: a Prensa grande, e o lingote entra de fora. */
    @GameTest(template = BOX, timeoutTicks = 20)
    public static void gerenteMontaACadeia(GameTestHelper h) {
        AiProduction.Plan plan = AiProduction.plan(h.getLevel(), item("iron_plate"), 60);
        h.assertTrue(plan.nodes().size() == 1 && plan.nodes().get(0).big() == ModBlocks.MEGA_PRESS.get()
                && plan.supply().getOrDefault(Items.IRON_INGOT, 0) == 60, "cadeia: " + plan);
        h.succeed();
    }

    @GameTest(template = BOX, timeoutTicks = 800)
    public static void ceifadeiraTuboBau(GameTestHelper h) {
        BlockPos harvester = new BlockPos(5, 2, 5), pipe = harvester.south(), to = pipe.south();
        set(h, harvester, ModBlocks.MECHANICAL_HARVESTER.get().defaultBlockState().setValue(MechanicalHarvesterBlock.FACING, dir(h, 0, -1)));
        BlockPos crop = h.absolutePos(harvester).relative(dir(h, 0, -1));
        h.getLevel().setBlock(crop.below(), Blocks.FARMLAND.defaultBlockState(), 2);
        h.getLevel().setBlock(crop, ((CropBlock) Blocks.WHEAT).getStateForAge(7), 2);
        ChestBlockEntity out = chest(h, to);
        Direction back = dir(h, 0, -1), front = back.getOpposite();
        set(h, pipe, ModBlocks.ITEM_PIPE.get().defaultBlockState()
                .setValue(ItemPipeBlock.ARMS.get(back), PipeMode.EXTRACT)
                .setValue(ItemPipeBlock.ARMS.get(front), PipeMode.NORMAL));
        power(h, harvester);
        h.succeedWhen(() -> h.assertTrue(out.countItem(Items.WHEAT) >= 1, "trigo no bau: " + out.countItem(Items.WHEAT)
                + ", guardado na maquina: " + ((UtilityMachine) h.getBlockEntity(harvester)).items().getStackInSlot(0)));
    }
}
