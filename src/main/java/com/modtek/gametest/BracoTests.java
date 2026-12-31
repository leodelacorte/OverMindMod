package com.modtek.gametest;

import com.modtek.ModTek;
import com.modtek.core.ModBlocks;
import com.modtek.core.logistics.ConveyorBlock;
import com.modtek.core.logistics.ConveyorBlockEntity;
import com.modtek.factory.FactoryBrainBlockEntity;
import com.modtek.factory.FactoryOrders;
import com.modtek.factory.LineRecipes;
import com.modtek.factory.PenBlock;
import com.modtek.factory.PenBlockEntity;
import com.modtek.factory.RobotArmBlock;
import com.modtek.factory.QuarryBlock;
import com.modtek.factory.QuarryBlockEntity;
import com.modtek.factory.RobotArmBlockEntity;
import com.modtek.factory.ShelfBlockEntity;
import com.modtek.factory.WarehouseBlockEntity;
import net.minecraftforge.items.ItemHandlerHelper;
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

    /** O PC divide o pedido entre os bracos livres, que param ao completar. */
    @GameTest(template = BOX, timeoutTicks = 1200, batch = "pedido")
    public static void pcDivideOPedido(GameTestHelper h) {
        Direction south = dir(h, 0, 1);
        ChestBlockEntity[] out = new ChestBlockEntity[2];
        RobotArmBlockEntity[] arms = new RobotArmBlockEntity[2];
        for (int i = 0; i < 2; i++) {
            chest(h, new BlockPos(2 + i * 3, 2, 2), new ItemStack(Items.IRON_INGOT, 32));
            arms[i] = arm(h, new BlockPos(2 + i * 3, 2, 3), south);
            out[i] = chest(h, new BlockPos(2 + i * 3, 2, 4));
            arms[i].cycle(new ItemStack(mod("control_board")));
        }
        h.onEachTick(() -> {
            for (RobotArmBlockEntity a : arms) a.charge(100);
        });
        var said = FactoryOrders.hear(h.getLevel(), h.absolutePos(new BlockPos(3, 2, 3)), "faz 4 baldes", 4);
        h.assertTrue(said != null && arms[0].quota() == 2 && arms[1].quota() == 2, "pedido: " + (said == null ? "nada" : said.get(0).getString()) + " " + arms[0].quota());
        h.runAfterDelay(600, () -> {
            int n = out[0].countItem(Items.BUCKET) + out[1].countItem(Items.BUCKET);
            h.assertTrue(n == 4 && arms[0].quota() == 0 && arms[1].quota() == 0, "baldes " + n + " " + arms[0].report().getString());
            h.succeed();
        });
    }

    /** Curral: tosa a ovelha e abate o porco que passa do limite. */
    @GameTest(template = BOX, timeoutTicks = 800, batch = "curral")
    public static void curralTosaEAbate(GameTestHelper h) {
        for (int x = 0; x < 12; x++) for (int z = 0; z < 10; z++) h.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
        BlockPos at = new BlockPos(1, 2, 4);
        h.getLevel().setBlock(h.absolutePos(at), ModBlocks.ANIMAL_PEN.get().defaultBlockState().setValue(PenBlock.FACING, dir(h, 1, 0)), 3);
        PenBlockEntity pen = (PenBlockEntity) h.getBlockEntity(at);
        ChestBlockEntity box = chest(h, new BlockPos(1, 2, 3));
        h.onEachTick(() -> pen.charge(500));
        h.spawnWithNoFreeWill(net.minecraft.world.entity.EntityType.SHEEP, new BlockPos(3, 2, 2));
        for (int i = 0; i < 9; i++) h.spawnWithNoFreeWill(net.minecraft.world.entity.EntityType.PIG, new BlockPos(4 + i % 3, 2, 3 + i / 3));
        h.succeedWhen(() -> {
            int wool = 0, meat = box.countItem(Items.PORKCHOP);
            for (int i = 0; i < box.getContainerSize(); i++) if (box.getItem(i).is(net.minecraft.tags.ItemTags.WOOL)) wool += box.getItem(i).getCount();
            h.assertTrue(wool > 0 && meat > 0, "la " + wool + " carne " + meat + " " + pen.report().getString());
        });
    }

    @GameTest(template = BOX, timeoutTicks = 600, batch = "moedor")
    public static void moedorMataOMonstro(GameTestHelper h) {
        for (int x = 0; x < 12; x++) for (int z = 0; z < 10; z++) h.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
        BlockPos at = new BlockPos(1, 2, 4);
        h.getLevel().setBlock(h.absolutePos(at), ModBlocks.MOB_GRINDER.get().defaultBlockState().setValue(PenBlock.FACING, dir(h, 1, 0)), 3);
        PenBlockEntity pen = (PenBlockEntity) h.getBlockEntity(at);
        h.onEachTick(() -> pen.charge(500));
        var husk = h.spawnWithNoFreeWill(net.minecraft.world.entity.EntityType.HUSK, new BlockPos(5, 2, 4));
        h.succeedWhen(() -> h.assertTrue(!husk.isAlive(), "vida " + husk.getHealth()));
    }

    /** A pedreira cava na frente e guarda o que saiu no bau. */
    @GameTest(template = BOX, timeoutTicks = 800, batch = "pedreira")
    public static void pedreiraCavaEGuarda(GameTestHelper h) {
        BlockPos at = new BlockPos(1, 3, 5);
        for (int x = 2; x <= 10; x++) for (int z = 1; z <= 9; z++) h.setBlock(new BlockPos(x, 2, z), x < 4 ? Blocks.IRON_ORE : Blocks.GLASS);
        h.getLevel().setBlock(h.absolutePos(at), ModBlocks.QUARRY.get().defaultBlockState().setValue(QuarryBlock.FACING, dir(h, 1, 0)), 3);
        QuarryBlockEntity quarry = (QuarryBlockEntity) h.getBlockEntity(at);
        ChestBlockEntity box = chest(h, new BlockPos(0, 3, 5));
        quarry.toggleOres();
        h.onEachTick(() -> {
            if (h.getBlockState(at).is(ModBlocks.QUARRY.get())) quarry.charge(1000);
        });
        h.succeedWhen(() -> {
            h.assertTrue(box.countItem(Items.RAW_IRON) >= 6, "ferro " + box.countItem(Items.RAW_IRON) + " " + quarry.report().getString());
            h.setBlock(at, Blocks.AIR);
        });
    }

    /** O armazem soma estantes e baus, entrega ao jogador e serve ao braco. */
    @GameTest(template = BOX, timeoutTicks = 800, batch = "armazem")
    public static void armazemSomaEEntrega(GameTestHelper h) {
        BlockPos at = new BlockPos(3, 2, 2);
        h.setBlock(at, ModBlocks.WAREHOUSE.get());
        h.setBlock(new BlockPos(2, 2, 2), ModBlocks.WAREHOUSE_SHELF.get());
        h.setBlock(new BlockPos(1, 2, 2), ModBlocks.WAREHOUSE_SHELF.get());
        chest(h, new BlockPos(4, 2, 2), new ItemStack(Items.IRON_INGOT, 10));
        WarehouseBlockEntity house = (WarehouseBlockEntity) h.getBlockEntity(at);
        ItemHandlerHelper.insertItemStacked(((ShelfBlockEntity) h.getBlockEntity(new BlockPos(1, 2, 2))).items, new ItemStack(Items.IRON_INGOT, 20), false);
        h.assertTrue(house.inventories() == 3 && house.stock().size() == 1 && house.stock().get(0).count() == 30, "estoque " + house.inventories());
        var p = h.makeMockPlayer();
        h.assertTrue(house.withdraw(p, new ItemStack(Items.IRON_INGOT), 12) == 12 && house.stock().get(0).count() == 18, "retirada");
        RobotArmBlockEntity maker = arm(h, new BlockPos(3, 2, 3), dir(h, 0, 1));
        ChestBlockEntity out = chest(h, new BlockPos(3, 2, 4));
        maker.cycle(new ItemStack(Items.BUCKET));
        h.onEachTick(() -> maker.charge(100));
        h.succeedWhen(() -> h.assertTrue(out.countItem(Items.BUCKET) >= 2, "baldes " + out.countItem(Items.BUCKET) + " " + maker.report().getString()));
    }

    /** Peca avancada na linha, braco com melhoria e a IA contando a peca que tambem vem da linha. */
    @GameTest(template = BOX, timeoutTicks = 800, batch = "avancada")
    public static void linhaFazMembroRobotico(GameTestHelper h) {
        Direction south = dir(h, 0, 1);
        chest(h, new BlockPos(2, 2, 2), new ItemStack(mod("servo_motor"), 2));
        RobotArmBlockEntity arm = arm(h, new BlockPos(2, 2, 3), south);
        h.setBlock(new BlockPos(2, 2, 4), ModBlocks.CONVEYOR.get());
        arm.cycle(new ItemStack(mod("servo_motor")));
        h.assertTrue(arm.step() != null && arm.step().result().equals("robotic_limb"), "etapa " + arm.report().getString());
        h.assertTrue(arm.install(com.modtek.core.machine.UpgradeItem.Type.SPEED) && arm.speed() == 1, "melhoria");
        ConveyorBlockEntity belt = (ConveyorBlockEntity) h.getBlockEntity(new BlockPos(2, 2, 4));
        belt.offer(new ItemStack(mod("titanium_plate")), .3f, 0, false);
        h.onEachTick(() -> arm.charge(100));
        h.succeedWhen(() -> h.assertTrue(belt.loads().stream().anyMatch(a2 -> a2.stack.is(mod("robotic_limb"))), "nao montou " + arm.report().getString()));
    }

    /** O Cerebro aprende o que o braco fabrica, sobe de nivel, acelera o braco, conta no PC e nao esquece ao ser quebrado. */
    @GameTest(template = BOX, timeoutTicks = 1200, batch = "cerebro")
    public static void cerebroAprendeEAcelera(GameTestHelper h) {
        BlockPos at = new BlockPos(6, 2, 2);
        h.setBlock(at, ModBlocks.FACTORY_BRAIN.get());
        FactoryBrainBlockEntity brain = (FactoryBrainBlockEntity) h.getBlockEntity(at);
        chest(h, new BlockPos(3, 2, 2), new ItemStack(Items.IRON_INGOT, 64));
        RobotArmBlockEntity maker = arm(h, new BlockPos(3, 2, 3), dir(h, 0, 1));
        ChestBlockEntity out = chest(h, new BlockPos(3, 2, 4));
        maker.setCraft(new ItemStack(Items.BUCKET));
        h.assertTrue(maker.cost() == RobotArmBlockEntity.FE && maker.mind() == -1, "sem cerebro o braco nao muda");
        h.assertTrue(FactoryBrainBlockEntity.levelOf(1_999) == 0 && FactoryBrainBlockEntity.levelOf(2_000) == 1 && FactoryBrainBlockEntity.levelOf(200_000) == 4, "niveis");
        h.onEachTick(() -> {
            maker.charge(100);
            if (h.getBlockState(at).is(ModBlocks.FACTORY_BRAIN.get())) brain.charge(200);
        });
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(brain.points(Items.BUCKET) >= 2 * FactoryBrainBlockEntity.POINT && maker.mind() == 0, "nao aprendeu: " + brain.points(Items.BUCKET) + " " + maker.report().getString()))
                .thenExecute(() -> {
                    h.assertTrue(brain.linked() >= 1 && brain.thinking() >= 1, "braco nao ligou");
                    for (int i = 0; i < 100; i++) brain.learn(Items.BUCKET, java.util.List.of());
                })
                .thenWaitUntil(() -> h.assertTrue(maker.mind() == 2 && maker.cost() == 18, "nivel " + maker.mind() + " custo " + maker.cost()))
                .thenExecute(() -> {
                    var said = FactoryOrders.hear(h.getLevel(), h.absolutePos(at), "o que a fabrica ja aprendeu?", 4);
                    h.assertTrue(said != null && said.size() >= 2, "o PC nao contou");
                    var p = h.absolutePos(at);
                    var drops = net.minecraft.world.level.block.Block.getDrops(h.getBlockState(at), h.getLevel(), p, brain);
                    var tag = drops.isEmpty() ? null : net.minecraft.world.item.BlockItem.getBlockEntityData(drops.get(0));
                    h.assertTrue(tag != null && tag.getCompound("Learned").getInt("minecraft:bucket") >= 10_000, "esqueceu ao quebrar " + tag);
                    h.setBlock(at, Blocks.AIR);
                })
                .thenWaitUntil(() -> h.assertTrue(maker.mind() == -1 && maker.cost() == RobotArmBlockEntity.FE, "continuou ligado"))
                .thenExecute(() -> h.assertTrue(out.countItem(Items.BUCKET) >= 2, "baldes"))
                .thenSucceed();
    }
}
