package com.modtek.gametest;

import com.modtek.ModTek;
import com.modtek.colony.AntBenchBlockEntity;
import com.modtek.colony.AntItem;
import com.modtek.colony.AntSpec;
import com.modtek.colony.Weights;
import com.modtek.colony.AntNestBlockEntity;
import com.modtek.colony.AntQueen;
import com.modtek.colony.AntRole;
import com.modtek.colony.LineRecipes;
import com.modtek.core.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** A colonia faz o motor inteiro: carregadoras abastecem, montadoras trabalham nas tres bancadas. */
@GameTestHolder(ModTek.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ColoniaTests {
    private static final String BOX = "caixa_teste";

    private ColoniaTests() {}

    private static Item mod(String id) { return BuiltInRegistries.ITEM.get(new ResourceLocation("modtek", id)); }

    @GameTest(template = BOX, timeoutTicks = 3000)
    public static void colmeiaFazMotores(GameTestHelper h) {
        for (int x = 0; x < 12; x++) for (int z = 0; z < 10; z++) h.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
        String[] stock = {"steel_plate", "coil_magnet", "precision_shaft", "bearing_ring"};
        int[] count = {2, 4, 2, 4};
        ChestBlockEntity[] chests = new ChestBlockEntity[4];
        for (int i = 0; i < 4; i++) {
            BlockPos at = new BlockPos(2 + i * 2, 2, 2);
            h.setBlock(at, Blocks.CHEST);
            chests[i] = (ChestBlockEntity) h.getBlockEntity(at);
            chests[i].setItem(0, new ItemStack(mod(stock[i]), count[i]));
        }
        for (int i = 0; i < 3; i++) {
            BlockPos at = new BlockPos(2 + i * 2, 2, 6);
            h.setBlock(at, ModBlocks.ANT_BENCH.get());
            ((AntBenchBlockEntity) h.getBlockEntity(at)).setStep(LineRecipes.ALL.get(i));
        }
        BlockPos at = new BlockPos(9, 2, 4);
        h.setBlock(at, ModBlocks.ANT_NEST.get());
        AntNestBlockEntity nest = (AntNestBlockEntity) h.getBlockEntity(at);
        h.onEachTick(() -> nest.charge(500));
        for (int i = 0; i < 2; i++) h.assertTrue(nest.addAnt(AntRole.CARRIER) && nest.addAnt(AntRole.ASSEMBLER), "formiga nao nasceu");
        h.succeedWhen(() -> {
            int motors = 0;
            for (ChestBlockEntity c : chests) motors += c.countItem(mod("drive_motor"));
            h.assertTrue(motors == 2, "motores guardados: " + motors);
        });
    }

    /** A rainha distribui as etapas sozinha, fecha o pedido e usa um motor para criar formiga. */
    @GameTest(template = BOX, timeoutTicks = 3600, batch = "rainha")
    public static void rainhaComandaAColonia(GameTestHelper h) {
        for (int x = 0; x < 12; x++) for (int z = 0; z < 10; z++) h.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
        BlockPos store = new BlockPos(3, 2, 2);
        h.setBlock(store, Blocks.CHEST);
        ChestBlockEntity chest = (ChestBlockEntity) h.getBlockEntity(store);
        String[] stock = {"steel_plate", "coil_magnet", "precision_shaft", "bearing_ring"};
        int[] count = {2, 4, 2, 4};
        for (int i = 0; i < 4; i++) chest.setItem(i, new ItemStack(mod(stock[i]), count[i]));
        for (int i = 0; i < 2; i++) h.setBlock(new BlockPos(3 + i * 2, 2, 6), ModBlocks.ANT_BENCH.get());
        BlockPos at = new BlockPos(8, 2, 4);
        h.setBlock(at, ModBlocks.ANT_NEST.get());
        AntNestBlockEntity nest = (AntNestBlockEntity) h.getBlockEntity(at);
        h.onEachTick(() -> nest.charge(500));
        for (int i = 0; i < 2; i++) h.assertTrue(nest.addAnt(AntRole.CARRIER) && nest.addAnt(AntRole.ASSEMBLER), "formiga nao nasceu");
        h.assertTrue(AntQueen.hear(h.getLevel(), h.absolutePos(at), "bom dia") == null, "a rainha se meteu numa conversa qualquer");
        h.assertTrue(AntQueen.hear(h.getLevel(), h.absolutePos(at), "Faz 2 motores") != null && nest.order() == 2, "pedido: " + nest.order());
        boolean[] asked = {false};
        h.succeedWhen(() -> {
            h.assertTrue(asked[0] || nest.order() == 0 && chest.countItem(mod("drive_motor")) == 2, "faltam " + nest.order() + ", guardados " + chest.countItem(mod("drive_motor")) + estado(h, nest, chest));
            if (!asked[0]) {
                asked[0] = true;
                AntQueen.hear(h.getLevel(), h.absolutePos(at), "cria 1 formiga carregadora");
                h.assertTrue(nest.eggs() == 1 && nest.count(AntRole.CARRIER) == 2 && chest.countItem(mod("drive_motor")) == 1, "ovo: " + nest.eggs());
            }
            h.assertTrue(nest.eggs() == 0 && nest.count(AntRole.CARRIER) == 3, "ainda no ovo: " + nest.eggs() + " " + nest.count(AntRole.CARRIER));
        });
    }

    /** Outro produto, em duas etapas, e as formigas deixam trilha por onde passam. */
    @GameTest(template = BOX, timeoutTicks = 3600, batch = "modulo")
    public static void rainhaFazModuloEAbreTrilha(GameTestHelper h) {
        for (int x = 0; x < 12; x++) for (int z = 0; z < 10; z++) h.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
        BlockPos store = new BlockPos(3, 2, 2);
        h.setBlock(store, Blocks.CHEST);
        ChestBlockEntity chest = (ChestBlockEntity) h.getBlockEntity(store);
        chest.setItem(0, new ItemStack(mod("brass_plate")));
        chest.setItem(1, new ItemStack(mod("circuit_die"), 2));
        chest.setItem(2, new ItemStack(net.minecraft.world.item.Items.SUGAR, 2));
        for (int i = 0; i < 2; i++) h.setBlock(new BlockPos(3 + i * 2, 2, 6), ModBlocks.ANT_BENCH.get());
        BlockPos at = new BlockPos(8, 2, 4);
        h.setBlock(at, ModBlocks.ANT_NEST.get());
        AntNestBlockEntity nest = (AntNestBlockEntity) h.getBlockEntity(at);
        h.onEachTick(() -> nest.charge(500));
        for (int i = 0; i < 2; i++) h.assertTrue(nest.addAnt(AntRole.CARRIER) && nest.addAnt(AntRole.ASSEMBLER), "formiga nao nasceu");
        h.assertTrue(AntQueen.hear(h.getLevel(), h.absolutePos(at), "faz 1 modulo de velocidade") != null && nest.order() == 1, "pedido: " + nest.order());
        h.succeedWhen(() -> {
            boolean done = nest.order() == 0 && chest.countItem(mod("speed_upgrade")) == 1;
            if (!done) h.assertTrue(false, "faltam " + nest.order() + estado(h, nest, chest));
            int best = 0;
            for (BlockPos p : BlockPos.betweenClosed(h.absolutePos(new BlockPos(0, 2, 0)), h.absolutePos(new BlockPos(11, 3, 9)))) best = Math.max(best, nest.wear(p));
            h.assertTrue(best > 0 && nest.pace(h.absolutePos(at.above(20))) == 1.0, "sem trilha: " + best);
        });
    }

    /** Peso: pequena de cobre nao levanta o motor; a grande de aco leva quatro. O item forjado guarda o que e. */
    @GameTest(template = BOX, batch = "peso")
    public static void pesoETamanhoDecidemACarga(GameTestHelper h) {
        AntSpec small = new AntSpec(AntRole.CARRIER, AntSpec.Material.COPPER, AntSpec.Size.SMALL);
        AntSpec big = new AntSpec(AntRole.CARRIER, AntSpec.Material.STEEL, AntSpec.Size.LARGE);
        ItemStack motor = new ItemStack(mod("drive_motor"));
        h.assertTrue(Weights.fits(small, motor) == 0 && Weights.fits(big, motor) == 4, "motor: " + Weights.fits(small, motor) + "/" + Weights.fits(big, motor));
        ItemStack item = AntItem.stack(big, 1);
        h.assertTrue(((AntItem) item.getItem()).spec(item).equals(big) && AntSpec.of(small.code()).equals(small), "a forja perdeu o material");
        BlockPos at = new BlockPos(4, 2, 4);
        h.setBlock(at, ModBlocks.ANT_NEST.get());
        AntNestBlockEntity nest = (AntNestBlockEntity) h.getBlockEntity(at);
        h.assertTrue(nest.addAnt(big) && nest.strongest() == 56, "forca: " + nest.strongest());
        h.assertTrue(((AntItem) nest.removeAnt().getItem()).role == AntRole.CARRIER && nest.total() == 0, "a formiga nao voltou");
        h.succeed();
    }

    /** Quatro formigas fracas juntas levam o que nenhuma levaria sozinha. */
    @GameTest(template = BOX, timeoutTicks = 1200, batch = "grupo")
    public static void formigasCarregamJuntas(GameTestHelper h) {
        for (int x = 0; x < 12; x++) for (int z = 0; z < 10; z++) h.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
        BlockPos store = new BlockPos(2, 2, 2);
        h.setBlock(store, Blocks.CHEST);
        ((ChestBlockEntity) h.getBlockEntity(store)).setItem(0, new ItemStack(mod("motor_rotor")));
        BlockPos table = new BlockPos(6, 2, 6);
        h.setBlock(table, ModBlocks.ANT_BENCH.get());
        AntBenchBlockEntity bench = (AntBenchBlockEntity) h.getBlockEntity(table);
        bench.setStep(LineRecipes.ALL.get(2));
        BlockPos at = new BlockPos(9, 2, 3);
        h.setBlock(at, ModBlocks.ANT_NEST.get());
        AntNestBlockEntity nest = (AntNestBlockEntity) h.getBlockEntity(at);
        h.onEachTick(() -> nest.charge(500));
        AntSpec weak = new AntSpec(AntRole.CARRIER, AntSpec.Material.COPPER, AntSpec.Size.SMALL);
        for (int i = 0; i < 4; i++) h.assertTrue(nest.addAnt(weak), "formiga nao nasceu");
        h.assertTrue(Weights.fits(weak, new ItemStack(mod("motor_rotor"))) == 0, "uma so nao devia levar");
        int[] biggest = {1};
        h.onEachTick(() -> h.getLevel().getEntitiesOfClass(com.modtek.colony.AntEntity.class, new net.minecraft.world.phys.AABB(h.absolutePos(at)).inflate(14),
                a -> h.absolutePos(at).equals(a.nest())).forEach(a -> biggest[0] = Math.max(biggest[0], a.team())));
        h.succeedWhen(() -> h.assertTrue(bench.base().is(mod("motor_rotor")) && biggest[0] >= 3, "grupo " + biggest[0] + ", na bancada " + bench.base()));
    }

    /** O que cai no chao e achado, levado ao bau, e o caminho fica marcado. */
    @GameTest(template = BOX, timeoutTicks = 1200, batch = "rastro")
    public static void formigasAchamEMarcamOCaminho(GameTestHelper h) {
        for (int x = 0; x < 12; x++) for (int z = 0; z < 10; z++) h.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
        BlockPos store = new BlockPos(2, 2, 2);
        h.setBlock(store, Blocks.CHEST);
        ChestBlockEntity chest = (ChestBlockEntity) h.getBlockEntity(store);
        BlockPos at = new BlockPos(3, 2, 6);
        h.setBlock(at, ModBlocks.ANT_NEST.get());
        AntNestBlockEntity nest = (AntNestBlockEntity) h.getBlockEntity(at);
        h.onEachTick(() -> nest.charge(500));
        for (int i = 0; i < 2; i++) h.assertTrue(nest.addAnt(AntRole.CARRIER), "formiga nao nasceu");
        for (int i = 0; i < 3; i++) h.spawnItem(net.minecraft.world.item.Items.WHEAT_SEEDS, 9, 2, 3 + i);
        h.succeedWhen(() -> {
            int got = chest.countItem(net.minecraft.world.item.Items.WHEAT_SEEDS);
            StringBuilder d = new StringBuilder("no bau " + got + ", rastros " + nest.scents.size() + ", baus " + nest.stores().size());
            var box = new net.minecraft.world.phys.AABB(h.absolutePos(at)).inflate(16);
            for (var e : h.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, box))
                d.append(" | item ").append(h.relativePos(e.blockPosition()).toShortString()).append(" idade ").append(e.getAge()).append(" espera ").append(e.hasPickUpDelay());
            for (var a : h.getLevel().getEntitiesOfClass(com.modtek.colony.AntEntity.class, box, x -> h.absolutePos(at).equals(x.nest())))
                d.append(" | formiga ").append(h.relativePos(a.blockPosition()).toShortString()).append(" olho ").append(a.state()).append(" leva ").append(a.carried());
            h.assertTrue(got >= 3 && nest.scents.size() > 0, d.toString());
        });
    }

    /** O soldado mata o monstro que chega perto do ninho. */
    @GameTest(template = BOX, timeoutTicks = 1200, batch = "soldado")
    public static void soldadoDefendeONinho(GameTestHelper h) {
        for (int x = 0; x < 12; x++) for (int z = 0; z < 10; z++) h.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
        BlockPos at = new BlockPos(3, 2, 4);
        h.setBlock(at, ModBlocks.ANT_NEST.get());
        AntNestBlockEntity nest = (AntNestBlockEntity) h.getBlockEntity(at);
        h.onEachTick(() -> nest.charge(500));
        for (int i = 0; i < 2; i++) h.assertTrue(nest.addAnt(new AntSpec(AntRole.SOLDIER, AntSpec.Material.STEEL, AntSpec.Size.LARGE)), "soldado nao nasceu");
        var husk = h.spawnWithNoFreeWill(net.minecraft.world.entity.EntityType.HUSK, new BlockPos(8, 2, 4));
        h.succeedWhen(() -> h.assertTrue(!husk.isAlive(), "o monstro ainda tem " + husk.getHealth() + " de vida"));
    }

    /** Bateria vazia: volta ao ninho e enche; duas irmas que se cruzam se cumprimentam. */
    @GameTest(template = BOX, timeoutTicks = 1200, batch = "bateria")
    public static void formigaRecarregaECumprimenta(GameTestHelper h) {
        for (int x = 0; x < 12; x++) for (int z = 0; z < 10; z++) h.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
        BlockPos at = new BlockPos(3, 2, 4);
        h.setBlock(at, ModBlocks.ANT_NEST.get());
        AntNestBlockEntity nest = (AntNestBlockEntity) h.getBlockEntity(at);
        h.onEachTick(() -> nest.charge(500));
        for (int i = 0; i < 2; i++) h.assertTrue(nest.addAnt(AntRole.CARRIER), "formiga nao nasceu");
        var ants = h.getLevel().getEntitiesOfClass(com.modtek.colony.AntEntity.class, new net.minecraft.world.phys.AABB(h.absolutePos(at)).inflate(3),
                a -> h.absolutePos(at).equals(a.nest()));
        h.assertTrue(ants.size() == 2, "achei " + ants.size());
        ants.forEach(a -> a.battery(0));
        boolean[] met = {false};
        h.onEachTick(() -> met[0] |= ants.stream().anyMatch(com.modtek.colony.AntEntity::greeting));
        h.succeedWhen(() -> h.assertTrue(met[0] && ants.stream().allMatch(a -> a.battery() > a.capacity() * 9 / 10),
                "cumprimento " + met[0] + ", baterias " + ants.get(0).battery() + " " + ants.get(1).battery()));
    }

    private static String estado(GameTestHelper h, AntNestBlockEntity nest, ChestBlockEntity chest) {
        StringBuilder s = new StringBuilder(" | demanda " + java.util.Arrays.toString(nest.demand()) + " | bancadas");
        for (var b : nest.benches()) s.append(" [").append(b.getBlockPos().subtract(h.absolutePos(BlockPos.ZERO)).toShortString()).append(" passo ")
                .append(b.step() == null ? "-" : b.step().result()).append(" base ").append(b.base()).append(" peca ").append(b.shownPart()).append(" saida ").append(b.output()).append(']');
        s.append(" | baus ").append(nest.stores().size()).append(" meu:");
        for (int i = 0; i < chest.getContainerSize(); i++) if (!chest.getItem(i).isEmpty()) s.append(' ').append(chest.getItem(i));
        for (var a : h.getLevel().getEntitiesOfClass(com.modtek.colony.AntEntity.class, new net.minecraft.world.phys.AABB(nest.getBlockPos()).inflate(30), x -> nest.getBlockPos().equals(x.nest())))
            s.append(" {").append(a.role()).append(' ').append(a.blockPosition().subtract(h.absolutePos(BlockPos.ZERO)).toShortString()).append(' ').append(a.carried()).append('}');
        return s.toString();
    }
}
