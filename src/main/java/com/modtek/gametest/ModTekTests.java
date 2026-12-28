package com.modtek.gametest;

import com.modtek.ModTek;
import com.modtek.automation.MechanicalDrillBlock;
import com.modtek.core.ModBlocks;
import com.modtek.core.ModItems;
import com.modtek.core.machine.UtilityMachine;
import com.modtek.endgame.MatterSynthesizerBlockEntity;
import com.modtek.robotics.DroneDockBlockEntity;
import com.modtek.simulation.AutoBuilder;
import com.modtek.simulation.HoloProjectorBlockEntity;
import com.modtek.simulation.PlayerProjects;
import com.modtek.simulation.Simulation;
import com.modtek.simulation.SimulationManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

/** Testes automaticos num servidor sem janela: ./gradlew runGameTestServer (nao abre o jogo). */
@GameTestHolder(ModTek.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ModTekTests {
    private static final String BOX = "caixa_teste";
    private static final UUID TESTER = UUID.fromString("00000000-0000-4000-8000-000000000001");

    private ModTekTests() {}

    private static void fill(UtilityMachine m) {
        m.energy().setStored(m.capacity());
    }

    private static IItemHandler handler(UtilityMachine m, Direction side) {
        return m.getCapability(ForgeCapabilities.ITEM_HANDLER, side).orElseThrow(IllegalStateException::new);
    }

    // ------------------------------------------------------------------ dados
    /** Todo bloco do mod que tem item precisa dropar algo quando minerado com picareta de netherite. */
    @GameTest(template = BOX)
    public static void todosOsBlocosDropam(GameTestHelper h) {
        ItemStack pick = new ItemStack(Items.NETHERITE_PICKAXE);
        pick.enchant(net.minecraft.world.item.enchantment.Enchantments.SILK_TOUCH, 1);    // vidro de borossilicato so com toque suave
        List<String> bad = new ArrayList<>();
        for (Block b : ForgeRegistries.BLOCKS) {
            var key = ForgeRegistries.BLOCKS.getKey(b);
            if (key == null || !key.getNamespace().equals(ModTek.MOD_ID) || b.asItem() == Items.AIR) continue;
            if (b == ModBlocks.SOLID_LIGHT.get() || key.getPath().contains("piezo")) continue;      // casulo natural: drop proprio
            BlockState s = b.defaultBlockState();
            boolean tool = !s.requiresCorrectToolForDrops() || pick.isCorrectToolForDrops(s);
            if (!tool || Block.getDrops(s, h.getLevel(), h.absolutePos(BlockPos.ZERO), null, null, pick).isEmpty()) bad.add(key.getPath());
        }
        if (!bad.isEmpty()) h.fail("blocos que somem ao minerar: " + bad);
        h.succeed();
    }

    /** Nenhum bloco do mod pode quebrar o jogo ao ser colocado, trabalhar 1 s e ser removido. */
    @GameTest(template = BOX, timeoutTicks = 60)
    public static void todosOsBlocosFuncionamNoMundo(GameTestHelper h) {
        List<BlockPos> at = new ArrayList<>();
        int i = 0;
        for (Block b : ForgeRegistries.BLOCKS) {
            var key = ForgeRegistries.BLOCKS.getKey(b);
            if (key == null || !key.getNamespace().equals(ModTek.MOD_ID)) continue;
            BlockPos p = new BlockPos(i % 11 * 2, 2 + i / 121 * 3, i / 11 % 11 * 2);
            h.setBlock(p, b.defaultBlockState());
            at.add(p);
            i++;
        }
        h.runAfterDelay(30, () -> {
            for (BlockPos p : at) {
                var be = h.getLevel().getBlockEntity(h.absolutePos(p));
                if (be != null) be.load(be.saveWithoutMetadata());                 // salvar e carregar nao pode falhar
                h.setBlock(p, Blocks.AIR);
            }
            h.succeed();
        });
    }

    // ------------------------------------------------------------------ maquinas
    @GameTest(template = BOX, timeoutTicks = 100)
    public static void brocaGastaEnergiaEGuarda(GameTestHelper h) {
        BlockPos p = new BlockPos(5, 2, 5);
        h.setBlock(p, ModBlocks.MECHANICAL_DRILL.get().defaultBlockState().setValue(MechanicalDrillBlock.FACING, Direction.NORTH));
        h.setBlock(p.north(), Blocks.COBBLESTONE);
        UtilityMachine m = (UtilityMachine) h.getBlockEntity(p);
        fill(m);
        h.succeedWhen(() -> {
            h.assertBlockPresent(Blocks.AIR, p.north());
            h.assertTrue(m.energy().getEnergyStored() < m.capacity(), "a broca nao gastou FE");
            h.assertTrue(m.items().getStackInSlot(0).is(Items.COBBLESTONE), "a broca nao guardou a pedra");
        });
    }

    @GameTest(template = BOX, timeoutTicks = 100)
    public static void brocaCheiaParaSemJogarNoChao(GameTestHelper h) {
        BlockPos p = new BlockPos(5, 2, 5);
        h.setBlock(p, ModBlocks.MECHANICAL_DRILL.get().defaultBlockState().setValue(MechanicalDrillBlock.FACING, Direction.NORTH));
        UtilityMachine m = (UtilityMachine) h.getBlockEntity(p);
        fill(m);
        for (int i = 0; i < m.slots(); i++) m.items().setStackInSlot(i, new ItemStack(Items.DIRT, 64));
        h.onEachTick(() -> h.setBlock(p.north(), Blocks.COBBLESTONE));
        h.runAfterDelay(80, () -> {
            h.assertTrue(m.status() == UtilityMachine.Status.FULL, "status " + m.status());
            h.assertItemEntityNotPresent(Items.COBBLESTONE, p, 5);
            h.succeed();
        });
    }

    @GameTest(template = BOX, timeoutTicks = 60)
    public static void brocaNaoQuebraMaquinaNemBau(GameTestHelper h) {
        BlockPos p = new BlockPos(5, 2, 5);
        h.setBlock(p, ModBlocks.MECHANICAL_DRILL.get().defaultBlockState().setValue(MechanicalDrillBlock.FACING, Direction.NORTH));
        h.setBlock(p.north(), ModBlocks.SUPERCRITICAL_COMPRESSOR_BASE.get());
        fill((UtilityMachine) h.getBlockEntity(p));
        h.runAfterDelay(40, () -> {
            h.assertBlockPresent(ModBlocks.SUPERCRITICAL_COMPRESSOR_BASE.get(), p.north());
            h.succeed();
        });
    }

    @GameTest(template = BOX, timeoutTicks = 200)
    public static void sintetizadorNaoDaItemDeGraca(GameTestHelper h) {
        BlockPos p = new BlockPos(5, 2, 5);
        h.setBlock(p, ModBlocks.MATTER_SYNTHESIZER.get());
        UtilityMachine m = (UtilityMachine) h.getBlockEntity(p);
        m.items().setStackInSlot(MatterSynthesizerBlockEntity.TEMPLATE, new ItemStack(Items.DIAMOND));
        for (Direction d : Direction.values()) {
            IItemHandler ih = handler(m, d);
            for (int i = 0; i < ih.getSlots(); i++) h.assertTrue(ih.extractItem(i, 64, true).isEmpty(), "automacao tirou o molde");
            h.assertTrue(!ih.insertItem(MatterSynthesizerBlockEntity.TEMPLATE, new ItemStack(Items.DIAMOND), true).isEmpty(), "automacao trocou o molde");
        }
        m.items().setStackInSlot(MatterSynthesizerBlockEntity.CATALYST, new ItemStack(ModItems.EXOTIC_ISOTOPE.get(), 2));
        fill(m);
        h.succeedWhen(() -> {
            ItemStack out = m.items().getStackInSlot(MatterSynthesizerBlockEntity.OUTPUT);
            h.assertTrue(out.is(Items.DIAMOND) && out.getCount() == 1, "ainda sem copia");
            h.assertTrue(m.items().getStackInSlot(MatterSynthesizerBlockEntity.CATALYST).getCount() == 1, "nao gastou isotopo");
            h.assertTrue(m.energy().getEnergyStored() == 0, "copia custou " + (m.capacity() - m.energy().getEnergyStored()) + " FE");
        });
    }

    /** Cadeia 4x: 1 ferro bruto -> Lixiviadora -> Martelo -> 4 pos, gastando acido e devolvendo acido gasto. */
    @GameTest(template = BOX, timeoutTicks = 500)
    public static void cadeiaDeMinerioRendeQuatro(GameTestHelper h) {
        BlockPos p = new BlockPos(5, 2, 5), q = p.east();
        h.setBlock(p, ModBlocks.LEACHING_VAT.get());
        h.setBlock(q, ModBlocks.RESONANT_HAMMER.get());
        var vat = (com.modtek.chemistry.LeachingVatBlockEntity) h.getBlockEntity(p);
        var hammer = (com.modtek.machines.shaping.ShapingMachineBlockEntity) h.getBlockEntity(q);
        fill(vat);
        vat.getCapability(ForgeCapabilities.FLUID_HANDLER).orElseThrow(IllegalStateException::new).fill(
                new net.minecraftforge.fluids.FluidStack(com.modtek.core.ModFluids.INDUSTRIAL_ACID.get(), 1000), net.minecraftforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
        vat.items().setStackInSlot(0, new ItemStack(Items.RAW_IRON));
        hammer.items().setStackInSlot(1, new ItemStack(ModItems.RESONATOR_CRYSTAL.get()));
        h.onEachTick(() -> hammer.getCapability(ForgeCapabilities.ENERGY).ifPresent(e -> e.receiveEnergy(1000, false)));
        h.succeedWhen(() -> {
            ItemStack out = hammer.items().getStackInSlot(2);
            h.assertTrue(out.is(ModItems.DUSTS.get("iron_dust").get()) && out.getCount() == 4, "saiu " + out);
            h.assertTrue(vat.signal() > 0 || vat.info(0) == 0, "sem acido gasto");
        });
    }

    @GameTest(template = BOX, timeoutTicks = 20)
    public static void energiaSobreviveAoSalvar(GameTestHelper h) {
        BlockPos p = new BlockPos(5, 2, 5);
        for (Block b : List.of(ModBlocks.MECHANICAL_ARM.get(), ModBlocks.LASER_QUARRY.get(), ModBlocks.DRONE_DOCK.get(), ModBlocks.CRYO_PLANT.get())) {
            h.setBlock(p, b);
            UtilityMachine m = (UtilityMachine) h.getBlockEntity(p);
            fill(m);
            var tag = m.saveWithoutMetadata();
            m.energy().setStored(0);
            m.load(tag);
            h.assertTrue(m.energy().getEnergyStored() == m.capacity(), b + " perdeu energia ao salvar");
            h.setBlock(p, Blocks.AIR);
        }
        h.succeed();
    }

    // ------------------------------------------------------------------ obra propria do drone
    @GameTest(template = BOX, timeoutTicks = 200)
    public static void droneNaoApagaBauNoCaminho(GameTestHelper h) {
        BlockPos dockAt = new BlockPos(2, 2, 2), origin = new BlockPos(12, 2, 8);
        h.setBlock(dockAt, ModBlocks.DRONE_DOCK.get());
        DroneDockBlockEntity dock = (DroneDockBlockEntity) h.getBlockEntity(dockAt);
        h.setBlock(origin, Blocks.CHEST);
        ((ChestBlockEntity) h.getBlockEntity(origin)).setItem(0, new ItemStack(Items.DIAMOND));
        h.assertTrue(dock.startJob("farm_pedra", h.absolutePos(origin), Direction.NORTH, true), "obra nao comecou");
        h.runAfterDelay(150, () -> {
            h.assertBlockPresent(Blocks.CHEST, origin);
            h.assertTrue(dock.status() == UtilityMachine.Status.BLOCKED, "status " + dock.status());
            h.succeed();
        });
    }

    // ------------------------------------------------------------------ construcao automatica: todas as simulacoes
    private static HoloProjectorBlockEntity site(GameTestHelper h, BlockPos at, int docks, Direction out) {
        h.setBlock(at, ModBlocks.HOLO_PROJECTOR.get());
        BlockPos cable = at.relative(out);                                         // do lado de fora da obra
        for (int i = 0; i < docks; i++) {
            h.setBlock(cable.above(2 * i), ModBlocks.NETWORK_CABLE.get());
            h.setBlock(cable.above(2 * i + 1), ModBlocks.DRONE_DOCK.get());        // a estacao tambem conduz a rede
        }
        return (HoloProjectorBlockEntity) h.getBlockEntity(at);
    }

    private static void build(GameTestHelper h, String id, int rot, Runnable after) {
        BlockPos at = switch (rot) { case 1 -> new BlockPos(22, 1, 1); case 2 -> new BlockPos(22, 1, 22); case 3 -> new BlockPos(1, 1, 22); default -> new BlockPos(1, 1, 1); };
        HoloProjectorBlockEntity be = site(h, at, 6, rot == 1 || rot == 2 ? Direction.EAST : Direction.WEST);
        // o mundo de teste fica no subsolo: teto contra cascalho caindo, e luz para as plantacoes
        for (int x = 0; x < 24; x++) for (int z = 0; z < 24; z++) h.setBlock(new BlockPos(x, 31, z), Blocks.BARRIER);
        Simulation plan = SimulationManager.byId(id).orElseThrow();
        if (plan.palette().stream().anyMatch(b -> b.getBlock() instanceof net.minecraft.world.level.block.CropBlock)) {
            for (int x = 0; x < 24; x += 3) for (int z = 0; z < 24; z += 3) h.setBlock(new BlockPos(x, 8, z), Blocks.LIGHT);
        }
        be.select(id, rot);
        be.builder().start(TESTER, true);
        Simulation sim = SimulationManager.byId(id).orElseThrow();
        boolean[] ok = {false};
        h.onEachTick(() -> {
            if (!ok[0] && h.getTick() == 2000) h.fail(id + " rot" + rot + " parou: " + be.builder().status() + " [" + be.builder().hint() + "] " + be.builder().placed() + "/" + be.builder().total()
                    + stuck(h, be, sim));
            if (ok[0] || be.builder().status() != AutoBuilder.Status.DONE) return;
            ok[0] = true;
            for (Simulation.Block b : sim.blocks()) {
                BlockState want = sim.state(b), got = h.getLevel().getBlockState(be.worldOf(b.pos()));
                if (!got.is(want.getBlock()) && !changes(want, got)) h.fail(id + " rot" + rot + ": em " + b.pos() + " queria " + want + " e tem " + got);
            }
            after.run();
        });
    }

    private static String stuck(GameTestHelper h, HoloProjectorBlockEntity be, Simulation sim) {
        String[] c = be.builder().hint().split(" ");
        if (c.length != 3) return "";
        BlockPos p = new BlockPos(Integer.parseInt(c[0]), Integer.parseInt(c[1]), Integer.parseInt(c[2]));
        String want = "?";
        for (Simulation.Block b : sim.blocks()) if (be.worldOf(b.pos()).equals(p)) want = sim.state(b) + " local " + b.pos().toShortString();
        return " | queria " + want + " | tem " + h.getLevel().getBlockState(p) + " | embaixo " + h.getLevel().getBlockState(p.below())
                + " | luz " + h.getLevel().getRawBrightness(p, 0) + " ceu " + h.getLevel().canSeeSky(p);
    }

    /** Trocas normais do jogo: caule que amadurece, terra arada que seca, plantacao que cresce. */
    private static boolean changes(BlockState want, BlockState got) {
        return want.is(Blocks.FARMLAND) && got.is(Blocks.DIRT) || want.is(Blocks.MELON_STEM) && got.is(Blocks.ATTACHED_MELON_STEM)
                || want.is(Blocks.PUMPKIN_STEM) && got.is(Blocks.ATTACHED_PUMPKIN_STEM) || want.is(Blocks.CAULDRON) && got.is(Blocks.LAVA_CAULDRON);
    }

    private static final String[] BUILDS = {
            "farms/cana", "farms/bambu", "farms/melancia", "farms/abobora", "farms/lava", "farms/fornalha_automatica", "farms/torre_de_mobs",
            "farms/criadouro_de_aldeoes", "farms/horta_ressonante", "farms/ferro", "maquinas_do_mod/camara_cirurgica", "maquinas_do_mod/camara_supercritica",
            "maquinas_do_mod/reator_arco", "maquinas_do_mod/torre_cristalizacao", "maquinas_do_mod/usina_eletroquimica"};

    @GameTestGenerator
    public static Collection<TestFunction> construirTudo() {
        List<TestFunction> l = new ArrayList<>();
        for (int i = 0; i < BUILDS.length; i++) {
            String id = BUILDS[i];
            int rot = id.contains("torre_de_mobs") ? 0 : i % 4;                    // cada uma numa rotacao diferente
            l.add(new TestFunction("obras", "construir_" + id.replace('/', '_') + "_rot" + rot, ModTek.MOD_ID + ":" + BOX, Rotation.NONE, 2400, 0, true,
                    h -> build(h, id, rot, h::succeed)));
        }
        return l;
    }

    // ------------------------------------------------------------------ as farms funcionam?
    private static void expectInChest(GameTestHelper h, HoloProjectorBlockEntity be, BlockPos chest, Item item) {
        h.succeedWhen(() -> {
            var c = h.getLevel().getBlockEntity(be.worldOf(chest));
            h.assertTrue(c instanceof ChestBlockEntity, "sem bau");
            h.assertTrue(((ChestBlockEntity) c).hasAnyMatching(s -> s.is(item)), "o bau ainda nao recebeu " + item);
        });
    }

    private static void farm(GameTestHelper h, String id, List<BlockPos> grownAt, BlockState grown, BlockPos chest, Item item) {
        build(h, id, 0, () -> h.runAfterDelay(60, () -> {                          // espera a agua correr
            HoloProjectorBlockEntity be = (HoloProjectorBlockEntity) h.getBlockEntity(new BlockPos(1, 1, 1));
            for (BlockPos g : grownAt) h.getLevel().setBlock(be.worldOf(g), grown, Block.UPDATE_ALL);   // "cresceu"
            expectInChest(h, be, chest, item);
        }));
    }

    @GameTest(template = BOX, batch = "farms", timeoutTicks = 2400)
    public static void farmDeCanaEntregaNoBau(GameTestHelper h) {
        BlockPos base = new BlockPos(3, 2, 2);
        build(h, "farms/cana", 0, () -> h.runAfterDelay(60, () -> {
            HoloProjectorBlockEntity be = (HoloProjectorBlockEntity) h.getBlockEntity(new BlockPos(1, 1, 1));
            // a cana cresce de novo a cada 10 s: um item so pode cair fora da agua por azar, a farm e julgada pelo conjunto
            for (int k = 0; k < 8; k++) h.runAfterDelay(k * 200 + 1, () -> {
                h.getLevel().setBlock(be.worldOf(base.above()), Blocks.SUGAR_CANE.defaultBlockState(), Block.UPDATE_ALL);
                h.getLevel().setBlock(be.worldOf(base.above(2)), Blocks.SUGAR_CANE.defaultBlockState(), Block.UPDATE_ALL);
            });
            expectInChest(h, be, new BlockPos(9, 0, 1), Items.SUGAR_CANE);
        }));
    }

    @GameTest(template = BOX, batch = "farms", timeoutTicks = 2400)
    public static void farmDeMelanciaEntregaNoBau(GameTestHelper h) {
        farm(h, "farms/melancia", List.of(new BlockPos(1, 2, 2), new BlockPos(3, 2, 2), new BlockPos(5, 2, 2), new BlockPos(7, 2, 2)), Blocks.MELON.defaultBlockState(), new BlockPos(9, 0, 1), Items.MELON_SLICE);
    }

    @GameTest(template = BOX, batch = "farms", timeoutTicks = 2400)
    public static void farmDeAboboraEntregaNoBau(GameTestHelper h) {
        farm(h, "farms/abobora", List.of(new BlockPos(1, 2, 2), new BlockPos(3, 2, 2), new BlockPos(5, 2, 2), new BlockPos(7, 2, 2)), Blocks.PUMPKIN.defaultBlockState(), new BlockPos(9, 0, 1), Items.PUMPKIN);
    }

    @GameTest(template = BOX, batch = "farms", timeoutTicks = 2400)
    public static void fornalhaAutomaticaFunde(GameTestHelper h) {
        build(h, "farms/fornalha_automatica", 0, () -> {
            HoloProjectorBlockEntity be = (HoloProjectorBlockEntity) h.getBlockEntity(new BlockPos(1, 1, 1));
            ((ChestBlockEntity) h.getLevel().getBlockEntity(be.worldOf(new BlockPos(2, 3, 1)))).setItem(0, new ItemStack(Items.RAW_IRON, 2));
            ((ChestBlockEntity) h.getLevel().getBlockEntity(be.worldOf(new BlockPos(2, 2, 2)))).setItem(0, new ItemStack(Items.COAL, 2));
            expectInChest(h, be, new BlockPos(0, 0, 1), Items.IRON_INGOT);
        });
    }

    @GameTest(template = BOX, batch = "farms", timeoutTicks = 2400)
    public static void torreDeMobsLevaAoFundo(GameTestHelper h) {
        build(h, "farms/torre_de_mobs", 0, () -> h.runAfterDelay(60, () -> {
            HoloProjectorBlockEntity be = (HoloProjectorBlockEntity) h.getBlockEntity(new BlockPos(1, 1, 1));
            for (BlockPos c : List.of(new BlockPos(9, 25, 3), new BlockPos(10, 25, 15), new BlockPos(4, 25, 9), new BlockPos(16, 25, 10))) {   // um em cada canal
                BlockPos drop = be.worldOf(c);
                h.getLevel().addFreshEntity(new ItemEntity(h.getLevel(), drop.getX() + 0.5, drop.getY(), drop.getZ() + 0.5, new ItemStack(Items.BONE)));
            }
            expectInChest(h, be, new BlockPos(8, 1, 9), Items.BONE);
        }));
    }

    // ------------------------------------------------------------------ projetos do jogador
    @GameTest(template = BOX, batch = "projetos", timeoutTicks = 2400)
    public static void projetoEscaneadoNaoMultiplicaItem(GameTestHelper h) {
        BlockPos a = new BlockPos(14, 2, 14);
        h.setBlock(a, Blocks.WATER_CAULDRON.defaultBlockState().setValue(net.minecraft.world.level.block.LayeredCauldronBlock.LEVEL, 3));
        h.setBlock(a.east(), Blocks.CHEST);
        ((ChestBlockEntity) h.getBlockEntity(a.east())).setItem(0, new ItemStack(Items.DIAMOND, 64));
        h.setBlock(a.east(2), Blocks.FARMLAND);
        h.setBlock(a.east(2).above(), Blocks.WHEAT.defaultBlockState().setValue(net.minecraft.world.level.block.CropBlock.AGE, 7));
        PlayerProjects pp = PlayerProjects.get(h.getLevel().getServer());
        Simulation sim = pp.scan(h.getLevel(), h.absolutePos(a), h.absolutePos(a.offset(2, 1, 0)), TESTER, "Teste", "Casa");
        h.assertTrue(sim != null && sim.blocks().size() == 4, "projeto errado");
        h.assertTrue(SimulationManager.byId(sim.id()).isPresent(), "projeto nao apareceu na biblioteca");
        build(h, sim.id(), 0, () -> {
            HoloProjectorBlockEntity be = (HoloProjectorBlockEntity) h.getBlockEntity(new BlockPos(1, 1, 1));
            h.assertTrue(h.getLevel().getBlockState(be.worldOf(new BlockPos(0, 0, 0))).is(Blocks.CAULDRON), "copiou caldeirao cheio");
            h.assertTrue(((ChestBlockEntity) h.getLevel().getBlockEntity(be.worldOf(new BlockPos(1, 0, 0)))).isEmpty(), "copiou o conteudo do bau");
            h.assertTrue(h.getLevel().getBlockState(be.worldOf(new BlockPos(2, 1, 0))).getValue(net.minecraft.world.level.block.CropBlock.AGE) < 7, "copiou trigo maduro");
            h.assertTrue("Casa".equals(pp.removeLast(TESTER)), "nao apagou");
            h.succeed();
        });
    }

    @GameTest(template = BOX, timeoutTicks = 40)
    public static void iaNaoDaFalsoPositivoEConheceMod(GameTestHelper h) {
        var st = new com.modtek.datacenter.os.OsState(0, "TestNet", 4, 1, 1,
                128, 128, 1000, 100, 2, 2, 35f, 1000, 0, true, false, 50000,
                List.of(), List.of(), new int[7], true, 100,
                com.modtek.ai.AiSiteDesign.defaultFor("TestNet"), List.of(),
                new int[0], List.of(), "", true, 1000, 0, 0, 0, 0, List.of(), List.of());
        var r1 = com.modtek.ai.AiAssistant.answer("como esta a luz?", 4, st);
        h.assertTrue(r1.effect() == com.modtek.ai.AiAssistant.Effect.NONE, "falso positivo em luz");
        var r2 = com.modtek.ai.AiAssistant.answer("como funciona a camera?", 4, st);
        h.assertTrue(r2.effect() == com.modtek.ai.AiAssistant.Effect.NONE, "falso positivo em camera");
        var r3 = com.modtek.ai.AiAssistant.answer("desliga tudo", 4, st);
        h.assertTrue(r3.effect() == com.modtek.ai.AiAssistant.Effect.STOP_ALL, "desliga tudo falhou");
        var r4 = com.modtek.ai.AiAssistant.answer("como funciona o acelerador?", 4, st);
        h.assertTrue(!r4.lines().isEmpty() && r4.lines().get(0).getString().toLowerCase().contains("accelerator"), "base de conhecimento acelerador falhou");
        h.succeed();
    }

    @GameTest(template = BOX, timeoutTicks = 40)
    public static void sintetizadorTagEConfigFuncionam(GameTestHelper h) {
        h.assertTrue(com.modtek.endgame.MatterSynthesizerBlockEntity.isReplicable(new ItemStack(Items.DIAMOND)), "diamante deveria ser replicavel");
        h.assertTrue(!com.modtek.endgame.MatterSynthesizerBlockEntity.isReplicable(new ItemStack(Items.COBBLESTONE)), "pedregulho nao deveria ser replicavel");
        h.assertTrue(com.modtek.core.ModConfig.scaleGen(1000f) >= 100, "scaleGen invalido");
        h.succeed();
    }

    @GameTest(template = BOX, timeoutTicks = 80)
    public static void cryoPlantDiferenciaGelo(GameTestHelper h) {
        BlockPos p = new BlockPos(2, 2, 2);
        h.setBlock(p, ModBlocks.CRYO_PLANT.get());
        var be = (com.modtek.chemistry.CryoPlantBlockEntity) h.getBlockEntity(p);
        be.getCapability(net.minecraftforge.common.capabilities.ForgeCapabilities.ENERGY, null).ifPresent(e -> e.receiveEnergy(200_000, false));
        be.getCapability(net.minecraftforge.common.capabilities.ForgeCapabilities.FLUID_HANDLER, null).ifPresent(f ->
                f.fill(new net.minecraftforge.fluids.FluidStack(net.minecraft.world.level.material.Fluids.WATER, 2000),
                        net.minecraftforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE));
        be.getCapability(net.minecraftforge.common.capabilities.ForgeCapabilities.ITEM_HANDLER, null).ifPresent(i ->
                i.insertItem(0, new ItemStack(Items.BLUE_ICE, 1), false));
        h.runAfterDelay(25, () -> {
            int cryo = be.getCapability(net.minecraftforge.common.capabilities.ForgeCapabilities.FLUID_HANDLER, null)
                    .map(f -> f.getFluidInTank(1).getAmount()).orElse(0);
            h.assertTrue(cryo == 2000, "BLUE_ICE deveria render 2000 mB, rendeu " + cryo);
            h.succeed();
        });
    }

    @GameTest(template = BOX, timeoutTicks = 80)
    public static void acidRecyclerReciclaMaisQueAgua(GameTestHelper h) {
        BlockPos p = new BlockPos(2, 2, 2);
        h.setBlock(p, ModBlocks.ACID_RECYCLER.get());
        var be = (com.modtek.chemistry.AcidRecyclerBlockEntity) h.getBlockEntity(p);
        be.getCapability(net.minecraftforge.common.capabilities.ForgeCapabilities.ENERGY, null).ifPresent(e -> e.receiveEnergy(100_000, false));
        be.getCapability(net.minecraftforge.common.capabilities.ForgeCapabilities.FLUID_HANDLER, null).ifPresent(f ->
                f.fill(new net.minecraftforge.fluids.FluidStack(com.modtek.core.ModFluids.SPENT_ACID.get(), 1000),
                        net.minecraftforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE));
        h.runAfterDelay(22, () -> {
            int acid = be.getCapability(net.minecraftforge.common.capabilities.ForgeCapabilities.FLUID_HANDLER, null)
                    .map(f -> f.getFluidInTank(1).getAmount()).orElse(0);
            h.assertTrue(acid == 950, "SPENT_ACID deveria render 950 mB, rendeu " + acid);
            h.succeed();
        });
    }

    @GameTest(template = BOX, timeoutTicks = 40)
    public static void caboDetectaGargalo(GameTestHelper h) {
        BlockPos p1 = new BlockPos(2, 2, 2);
        BlockPos p2 = new BlockPos(3, 2, 2);
        h.setBlock(p1, ModBlocks.ENERGY_CABLE_T4.get());
        h.setBlock(p2, ModBlocks.ENERGY_CABLE.get());
        var net = com.modtek.core.energy.EnergyCableNetwork.build(h.getLevel(), h.absolutePos(p1));
        h.assertTrue(net.hasBottleneck(), "deveria detectar gargalo T1 em rede T4");
        h.assertTrue(net.minTier() == 1 && net.maxTier() == 4, "tiers incorretos: " + net.minTier() + "/" + net.maxTier());
        h.assertTrue(h.absolutePos(p2).equals(net.bottleneckPos()), "posicao do gargalo incorreta");
        h.succeed();
    }

    @GameTest(template = BOX, timeoutTicks = 40)
    public static void iaV2FuzzyCompostoERegras(GameTestHelper h) {
        var st = new com.modtek.datacenter.os.OsState(0, "TestNet", 4, 1, 1,
                128, 128, 1000, 100, 2, 2, 35f, 1000, 0, true, false, 50000,
                List.of(), List.of(), new int[7], true, 100,
                com.modtek.ai.AiSiteDesign.defaultFor("TestNet"), List.of(),
                new int[0], List.of(), "", true, 1000, 0, 0, 0, 0, List.of(), List.of());
        // Fuzzy typo tolerance
        var fz = com.modtek.ai.AiAssistant.answer("como funciona o acelerdor?", 4, st);
        h.assertTrue(!fz.lines().isEmpty() && fz.lines().get(0).getString().toLowerCase().contains("accelerator"), "fuzzy acelerador falhou");
        // Compound command
        var cmp = com.modtek.ai.AiAssistant.answerAll("desliga tudo e liga usina 1", 4, st);
        h.assertTrue(cmp.size() == 2, "deveria dividir em 2 comandos, deu " + cmp.size());
        h.assertTrue(cmp.get(0).effect() == com.modtek.ai.AiAssistant.Effect.STOP_ALL, "primeiro efeito deveria ser STOP_ALL");
        h.assertTrue(cmp.get(1).effect() == com.modtek.ai.AiAssistant.Effect.NONE, "segundo comando executado sem crash");
        // Rule parse + evaluate + NBT round-trip
        var r = com.modtek.ai.AiRuleEngine.parse("quando o rack passar de 80 graus desliga todas as usinas");
        h.assertTrue(r != null && r.condition == com.modtek.ai.AiRuleEngine.Condition.TEMP_ABOVE && r.threshold == 80, "parse da regra falhou");
        h.assertTrue(com.modtek.ai.AiRuleEngine.matches(r, 82f, 0, 100, false, true), "regra deveria disparar em 82C");
        h.assertTrue(!com.modtek.ai.AiRuleEngine.matches(r, 70f, 0, 100, false, true), "regra nao deveria disparar em 70C");
        var loaded = com.modtek.ai.AiRuleEngine.Rule.load(r.save());
        h.assertTrue(loaded != null && loaded.describe().equals(r.describe()), "NBT round-trip da regra falhou");
        // Persistent memory
        var mem = com.modtek.ai.AiMemorySavedData.get(h.getLevel().getServer());
        mem.record("TestNet_V2", "Incidente de teste");
        h.assertTrue(!mem.recent("TestNet_V2", 1).isEmpty(), "memoria persistente falhou");
        h.succeed();
    }

    @GameTest(template = BOX, timeoutTicks = 40)
    public static void internetV2BuscaSenhaEMural(GameTestHelper h) {
        var netData = com.modtek.ai.ModNetworkSavedData.get(h.getLevel().getServer());
        String dim = h.getLevel().dimension().location().toString();
        long pos = h.absolutePos(new BlockPos(2, 2, 2)).asLong();
        java.util.UUID owner = java.util.UUID.randomUUID();
        java.util.UUID intruder = java.util.UUID.randomUUID();

        netData.setOwner(dim, pos, owner);
        netData.setPassword(dim, pos, "segredo123");
        h.assertTrue(netData.isProtected(dim, pos), "deveria estar protegida");
        h.assertTrue(netData.verifyPassword(dim, pos, "segredo123"), "senha correta recusada");
        h.assertTrue(!netData.verifyPassword(dim, pos, "errada"), "senha errada aceita");
        h.assertTrue(netData.canControl(dim, pos, owner), "dono bloqueado");
        h.assertTrue(!netData.canControl(dim, pos, intruder), "intruso liberado");

        netData.postMessage(dim, pos, "Tester", "Ola mundo tek!");
        var msgs = netData.messages(dim, pos, 5);
        h.assertTrue(!msgs.isEmpty() && msgs.get(msgs.size() - 1).contains("Ola mundo tek!"), "mural de recados falhou");

        // limpeza
        netData.setPassword(dim, pos, "");
        h.assertTrue(netData.canControl(dim, pos, intruder), "rede publica deveria liberar");
        h.succeed();
    }

    @GameTest(template = BOX, timeoutTicks = 40)
    public static void datacenterV2ThrottlingESaturacao(GameTestHelper h) {
        // Banda em cabo T1 (10 Gbps) com 2 racks (16 Gbps) deve detectar saturacao e elevar latencia
        var saturated = new com.modtek.datacenter.DataNetwork.Cluster(
                List.of(), List.of(), List.of(), List.of(), List.of(), List.of(),
                2, 1, 128, 128, 1000, 50, 2, 0, 1000, 40f,
                List.of(), List.of(), List.of());
        h.assertTrue(saturated.usedGbps() == 16, "usedGbps deveria ser 16, deu " + saturated.usedGbps());
        h.assertTrue(saturated.isSaturated(), "link T1 (10 Gbps) deveria saturar com 16 Gbps");
        h.assertTrue(saturated.effectiveLatency() > com.modtek.datacenter.DataNetwork.latency(1), "latencia deveria subir sob saturacao");

        // Mesmo cluster em fibra T4 (1600 Gbps) nao deve saturar
        var fast = new com.modtek.datacenter.DataNetwork.Cluster(
                List.of(), List.of(), List.of(), List.of(), List.of(), List.of(),
                2, 4, 128, 128, 1000, 50, 2, 0, 1000, 40f,
                List.of(), List.of(), List.of());
        h.assertTrue(!fast.isSaturated(), "link T4 (1600 Gbps) nao deveria saturar");

        // Profiler counters
        com.modtek.datacenter.DataNetwork.recordScanTiming(15000L);
        h.assertTrue(com.modtek.datacenter.DataNetwork.scanCount() > 0, "scanCount deveria incrementar");
        h.succeed();
    }

    @GameTest(template = BOX, timeoutTicks = 40)
    public static void cameraDetectaInvasorERegistraMemoria(GameTestHelper h) {
        BlockPos camPos = new BlockPos(3, 2, 3);
        h.setBlock(camPos, ModBlocks.SECURITY_CAMERA.get());
        var cam = (com.modtek.datacenter.SecurityCameraBlock.SecurityCameraBlockEntity) h.getBlockEntity(camPos);
        h.spawn(net.minecraft.world.entity.EntityType.ZOMBIE, new BlockPos(3, 2, 5));
        cam.scanNow(h.getLevel());
        h.assertTrue(cam.hostilesDetected() >= 1, "camera deveria detectar zumbi");
        h.assertTrue(!com.modtek.ai.AiMemorySavedData.get(h.getLevel().getServer()).recent("default", 1).isEmpty(),
                "camera deveria registrar incidente na memoria da IA");
        h.succeed();
    }

    @GameTest(template = BOX, timeoutTicks = 60)
    public static void upsSocorreRackDaRede(GameTestHelper h) {
        BlockPos upsPos = new BlockPos(2, 2, 2);
        BlockPos cablePos = new BlockPos(3, 2, 2);
        BlockPos rackPos = new BlockPos(4, 2, 2);
        h.setBlock(upsPos, ModBlocks.DATACENTER_UPS.get());
        h.setBlock(cablePos, ModBlocks.NETWORK_CABLE.get());
        h.setBlock(rackPos, ModBlocks.DATACENTER_RACK.get());
        var ups = (com.modtek.datacenter.DatacenterUpsBlockEntity) h.getBlockEntity(upsPos);
        var rack = (com.modtek.datacenter.DatacenterRackBlockEntity) h.getBlockEntity(rackPos);
        ups.getCapability(net.minecraftforge.common.capabilities.ForgeCapabilities.ENERGY, null)
                .ifPresent(e -> e.receiveEnergy(100_000, false));
        h.runAfterDelay(12, () -> {
            int rackFe = rack.getCapability(net.minecraftforge.common.capabilities.ForgeCapabilities.ENERGY, null)
                    .map(net.minecraftforge.energy.IEnergyStorage::getEnergyStored).orElse(0);
            h.assertTrue(rackFe > 0, "UPS deveria alimentar rack distante pela rede de dados, mas rack tem " + rackFe + " FE");
            h.succeed();
        });
    }

    @GameTest(template = BOX, timeoutTicks = 40)
    public static void redeInterdimensionalEBuscaGlobal(GameTestHelper h) {
        var netData = com.modtek.ai.ModNetworkSavedData.get(h.getLevel().getServer());
        String overworld = net.minecraft.world.level.Level.OVERWORLD.location().toString();
        long pos = h.absolutePos(new BlockPos(5, 5, 5)).asLong();
        var site = com.modtek.ai.AiSiteDesign.defaultFor("GlobalTest");
        var entry = new com.modtek.ai.ModNetworkSavedData.Entry("GlobalTest", 4, overworld, pos, true, true, new long[0], site);
        netData.put(entry);
        var nether = h.getLevel().getServer().getLevel(net.minecraft.world.level.Level.NETHER);
        h.assertTrue(nether != null, "nether indisponivel");
        var found = netData.search(nether, BlockPos.ZERO, "globaltest");
        h.assertTrue(!found.isEmpty(), "Antena global no Overworld deveria ser encontrada pelo Nether");
        netData.remove(overworld, pos);
        h.succeed();
    }

    @GameTest(template = BOX, timeoutTicks = 40)
    public static void iaAnalistaECheckpointDeTreino(GameTestHelper h) {
        // Checkpoint 25% / 50% / 75%
        h.assertTrue(com.modtek.ai.AiTerminalBlockEntity.computeCheckpoint(200, 1000) == 0, "abaixo de 25% deveria ser 0");
        h.assertTrue(com.modtek.ai.AiTerminalBlockEntity.computeCheckpoint(300, 1000) == 250, "30% deveria salvar checkpoint em 250");
        h.assertTrue(com.modtek.ai.AiTerminalBlockEntity.computeCheckpoint(600, 1000) == 500, "60% deveria salvar checkpoint em 500");
        h.assertTrue(com.modtek.ai.AiTerminalBlockEntity.computeCheckpoint(800, 1000) == 750, "80% deveria salvar checkpoint em 750");
        // IA Analista detectando thermal throttling (85C) + falta de RAM para v3
        var st = new com.modtek.datacenter.os.OsState(0, "Lab", 2, 3, 1,
                64, 512, 20_000, 80, 2, 2, 85f, 1000, 0, true, false, 5000,
                List.of(), List.of(), new int[7], true, 100,
                com.modtek.ai.AiSiteDesign.defaultFor("Lab"), List.of(),
                new int[0], List.of(), "", true, 1000, 0, 0, 0, 0, List.of(), List.of());
        var rep = com.modtek.ai.AiAssistant.answer("analisa meu rack", 2, st);
        String all = rep.lines().stream().map(net.minecraft.network.chat.Component::getString).reduce("", (a, b) -> a + " " + b).toLowerCase();
        h.assertTrue(all.contains("throttling"), "deveria alertar thermal throttling em 85C: " + all);
        h.assertTrue(all.contains("ram"), "deveria apontar gargalo de RAM para v3: " + all);
        h.succeed();
    }

    @GameTest(template = BOX, timeoutTicks = 40)
    public static void navegadorMuralESegurancaOsState(GameTestHelper h) {
        var design = com.modtek.ai.AiSiteDesign.defaultFor("PortalB");
        var sites = List.of(new com.modtek.datacenter.os.OsState.SiteSummary(design, 4, com.modtek.datacenter.os.OsState.LINK_FIBER, true));
        var msgs = List.of("Leo: bem-vindo ao portal!", "IA: online 100%");
        var orig = new com.modtek.datacenter.os.OsState(0, "PortalB", 4, 2, com.modtek.datacenter.os.OsState.LINK_FIBER,
                128, 512, 50_000, 120, 4, 4, 52f, 2000, 0, true, true, 10_000,
                List.of(), List.of(), new int[8], true, 120, design, sites,
                new int[4], List.of(), "nota", true, 240, 7, 0, 0, 0, msgs, List.of());
        var buf = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
        orig.write(buf);
        var decoded = com.modtek.datacenter.os.OsState.read(buf);
        h.assertTrue(decoded.sites().size() == 1 && decoded.sites().get(0).isProtected(), "flag isProtected deveria sobreviver ao roundtrip");
        h.assertTrue(decoded.guestbook().size() == 2 && decoded.guestbook().get(0).contains("bem-vindo"), "mural deveria sobreviver ao roundtrip");
        h.succeed();
    }

    @GameTest(template = BOX, timeoutTicks = 40)
    public static void cameraFeedCrtRoundtripEBlips(GameTestHelper h) {
        var blips = List.of(
                new com.modtek.datacenter.os.OsState.CamBlip((byte) 3, (byte) -4, (byte) 0, "Zombie"),
                new com.modtek.datacenter.os.OsState.CamBlip((byte) -2, (byte) 5, (byte) 1, "Intruso")
        );
        var cams = List.of(new com.modtek.datacenter.os.OsState.CameraFeed(BlockPos.ZERO.asLong(), 1, 1, true, "1 hostil(is), 1 intruso(s)", blips));
        var st = new com.modtek.datacenter.os.OsState(0, "SecNet", 4, 2, com.modtek.datacenter.os.OsState.LINK_FIBER,
                64, 128, 10_000, 80, 2, 2, 48f, 1000, 0, true, false, 5000,
                List.of(), List.of(), new int[8], true, 80, com.modtek.ai.AiSiteDesign.defaultFor("SecNet"),
                List.of(), new int[4], List.of(), "", true, 120, 1, 0, 0, 0, List.of(), cams);
        var buf = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
        st.write(buf);
        var dec = com.modtek.datacenter.os.OsState.read(buf);
        h.assertTrue(dec.cameras().size() == 1, "deveria preservar 1 camera");
        var cam = dec.cameras().get(0);
        h.assertTrue(cam.degraded() && cam.hostiles() == 1 && cam.intruders() == 1, "status/degraded deveria preservar");
        h.assertTrue(cam.blips().size() == 2 && cam.blips().get(0).label().equals("Zombie"), "blips deveriam preservar");
        h.succeed();
    }

    @GameTest(template = BOX, timeoutTicks = 40)
    public static void chipsPersonalidadeEAndroide(GameTestHelper h) {
        // Chips alteram o tom sem quebrar o comando/efeito real
        var st = new com.modtek.datacenter.os.OsState(0, "Nova", 4, 2, com.modtek.datacenter.os.OsState.LINK_FIBER,
                128, 512, 50_000, 100, 4, 4, 45f, 1000, 0, true, false, 10_000,
                List.of(), List.of(), new int[8], true, 100, com.modtek.ai.AiSiteDesign.defaultFor("Nova"),
                List.of(), new int[4], List.of(), "", true, 120, 1, 0, 0, 0, List.of(), List.of());
        var chaotic = com.modtek.ai.AiAssistant.answerAll("desliga tudo", 4, st, com.modtek.ai.AiPersonality.CHAOTIC);
        h.assertTrue(!chaotic.isEmpty() && chaotic.get(0).effect() == com.modtek.ai.AiAssistant.Effect.STOP_ALL, "chip caotico deve preservar comando");
        h.assertTrue(chaotic.get(0).lines().get(0).getString().contains("Chaotic"), "chip caotico deveria aplicar prefixo");

        // Drive Neural salva e restaura identidade completa
        var drive = new net.minecraft.world.item.ItemStack(com.modtek.core.ModItems.NEURAL_DRIVE.get());
        com.modtek.robotics.NeuralDriveItem.writeAi(drive, "Athena", 4, com.modtek.ai.AiPersonality.SENTINEL, 0xFFFF5A4A, 0xFFFFD0C0);
        h.assertTrue(com.modtek.robotics.NeuralDriveItem.hasAi(drive), "drive deveria ter IA");
        h.assertTrue(com.modtek.robotics.NeuralDriveItem.aiName(drive).equals("Athena"), "nome incorreto no drive");
        h.assertTrue(com.modtek.robotics.NeuralDriveItem.aiPersonality(drive) == com.modtek.ai.AiPersonality.SENTINEL, "chip incorreto no drive");

        // Androide fisico herda identidade, troca chip e cicla modos
        var bot = com.modtek.core.ModEntities.AI_ANDROID.get().create(h.getLevel());
        h.assertTrue(bot != null, "nao criou entidade AiAndroidEntity");
        bot.moveTo(h.absolutePos(new BlockPos(2, 2, 2)), 0f, 0f);
        bot.applyIdentity("Athena", 4, com.modtek.ai.AiPersonality.SENTINEL, 0xFFFF5A4A, 0xFFFFD0C0, null);
        h.getLevel().addFreshEntity(bot);
        h.assertTrue(bot.mode() == com.modtek.robotics.AiAndroidEntity.MODE_FOLLOW, "modo inicial deveria ser SEGUIR");
        h.assertTrue(bot.cycleMode() == com.modtek.robotics.AiAndroidEntity.MODE_GUARD, "deveria ir para GUARDAR");
        h.assertTrue(bot.cycleMode() == com.modtek.robotics.AiAndroidEntity.MODE_SENTINEL, "deveria ir para SENTINELA");
        bot.setPersonality(com.modtek.ai.AiPersonality.COMPANION);
        h.assertTrue(bot.personality() == com.modtek.ai.AiPersonality.COMPANION, "troca de chip no androide falhou");
        bot.discard();
        h.succeed();
    }

    @GameTest(template = BOX, timeoutTicks = 40)
    public static void portaisInternetTekBuiltIn(GameTestHelper h) {
        h.assertTrue(com.modtek.ai.TekPortalRegistry.find("tek://wiki.tek") != null, "wiki.tek deveria existir");
        h.assertTrue(com.modtek.ai.TekPortalRegistry.find("noticias.tek") != null, "noticias.tek deveria existir");
        h.assertTrue(com.modtek.ai.TekPortalRegistry.find("forum.tek") != null, "forum.tek deveria existir");
        h.assertTrue(com.modtek.ai.TekPortalRegistry.find("calc.tek") != null, "calc.tek deveria existir");
        h.assertTrue(com.modtek.ai.TekPortalRegistry.find("arquivos.tek") != null, "arquivos.tek (easter egg) deveria existir");
        h.assertTrue(com.modtek.ai.TekPortalRegistry.search("", false).size() == 6, "listagem padrao deveria mostrar 6 portais publicos");
        h.assertTrue(!com.modtek.ai.TekPortalRegistry.search("arquivos", true).isEmpty(), "busca explicita deveria achar easter egg");
        h.assertTrue(com.modtek.ai.TekPortalRegistry.WIKI.size() >= 6, "wiki deveria ter >= 6 topicos");
        h.assertTrue(com.modtek.ai.TekPortalRegistry.FORUM.size() >= 5, "forum deveria ter >= 5 topicos");
        h.succeed();
    }

    @GameTest(template = BOX, timeoutTicks = 40)
    public static void androideRecarregaEmCuboDeEnergia(GameTestHelper h) {
        BlockPos cubePos = new BlockPos(2, 2, 2);
        h.setBlock(cubePos, ModBlocks.ENERGY_CUBE_T1.get());
        var cube = (com.modtek.core.energy.EnergyCubeBlockEntity) h.getBlockEntity(cubePos);
        cube.getCapability(net.minecraftforge.common.capabilities.ForgeCapabilities.ENERGY, null)
                .ifPresent(e -> e.receiveEnergy(50_000, false));
        var bot = com.modtek.core.ModEntities.AI_ANDROID.get().create(h.getLevel());
        h.assertTrue(bot != null, "nao criou androide");
        bot.moveTo(h.absolutePos(new BlockPos(3, 2, 2)), 0f, 0f);
        bot.setEnergy(1_000);
        h.getLevel().addFreshEntity(bot);
        int gained = bot.rechargeNearby();
        h.assertTrue(gained > 0 && bot.energy() > 1_000, "androide deveria recarregar no Cubo de Energia, ganhou=" + gained);
        bot.discard();
        h.succeed();
    }

    @GameTest(template = BOX, timeoutTicks = 40)
    public static void novosTemasEditorWeb(GameTestHelper h) {
        h.assertTrue(com.modtek.ai.AiSiteDesign.THEME_COLORS.length >= 8, "deveria ter >= 8 temas no Editor Web");
        var base = com.modtek.ai.AiSiteDesign.defaultFor("Cyber");
        var crt = base.withTheme(5);
        var neon = base.withTheme(6);
        var vapor = base.withTheme(7);
        h.assertTrue(crt.theme() == 5 && neon.theme() == 6 && vapor.theme() == 7, "indices de temas 5/6/7 deveriam preservar");
        var loaded = com.modtek.ai.AiSiteDesign.load(neon.save(), "Cyber");
        h.assertTrue(loaded.theme() == 6 && loaded.primaryColor() == neon.primaryColor(), "tema neon deveria sobreviver a NBT");
        h.succeed();
    }

    @GameTest(template = BOX, timeoutTicks = 60)
    public static void androideFazendaOperarioEPerks(GameTestHelper h) {
        // Real chip perks
        h.assertTrue(com.modtek.ai.AiPersonality.ANALYST.feDrainMultiplier() < 1.0f, "analista deve reduzir consumo FE");
        h.assertTrue(com.modtek.ai.AiPersonality.SENTINEL.damageMultiplier() > 1.3f, "sentinela deve dar +40% dano");
        h.assertTrue(com.modtek.ai.AiPersonality.ENGINEER.workIntervalTicks() <= 20, "engenheiro deve trabalhar mais rapido");
        h.assertTrue(com.modtek.ai.AiPersonality.COMPANION.pickupRadius() >= 5.0, "amigavel deve ter raio maior");

        // Real mature wheat harvest + replant + deposit into vanilla Chest
        BlockPos farmPos = new BlockPos(2, 1, 2);
        BlockPos wheatPos = new BlockPos(2, 2, 2);
        BlockPos chestPos = new BlockPos(4, 2, 2);
        h.setBlock(farmPos, net.minecraft.world.level.block.Blocks.FARMLAND);
        h.setBlock(wheatPos, net.minecraft.world.level.block.Blocks.WHEAT.defaultBlockState()
                .setValue(net.minecraft.world.level.block.CropBlock.AGE, 7));
        h.setBlock(chestPos, net.minecraft.world.level.block.Blocks.CHEST);

        var bot = com.modtek.core.ModEntities.AI_ANDROID.get().create(h.getLevel());
        h.assertTrue(bot != null, "nao criou androide");
        bot.moveTo(h.absolutePos(new BlockPos(3, 2, 2)), 0f, 0f);
        bot.applyIdentity("AgroBot", 3, com.modtek.ai.AiPersonality.ENGINEER, 0xFFFFB347, 0xFFFFE09A, null);
        bot.setEnergy(50_000);
        h.getLevel().addFreshEntity(bot);

        h.assertTrue(bot.harvestNearbyCrop(), "androide deveria colher trigo maduro");
        int newAge = h.getBlockState(wheatPos).getValue(net.minecraft.world.level.block.CropBlock.AGE);
        h.assertTrue(newAge == 0, "trigo deveria ter sido replantado em age=0, deu " + newAge);
        int moved = bot.depositToNearbyContainer();
        h.assertTrue(moved > 0, "androide deveria depositar colheita no bau, moveu=" + moved);
        bot.discard();
        h.succeed();
    }

    @GameTest(template = BOX, timeoutTicks = 40)
    public static void estacaoSkinDoAndroide(GameTestHelper h) {
        var bot = com.modtek.core.ModEntities.AI_ANDROID.get().create(h.getLevel());
        h.assertTrue(bot != null, "nao criou androide");
        bot.moveTo(h.absolutePos(new BlockPos(2, 2, 2)), 0f, 0f);
        bot.applySkin(0xFF141024, 0xFF2C2048, 0xFFFF3E9D, 0xFF44F2FF, 2);
        var tag = new net.minecraft.nbt.CompoundTag();
        bot.addAdditionalSaveData(tag);
        var copy = com.modtek.core.ModEntities.AI_ANDROID.get().create(h.getLevel());
        copy.readAdditionalSaveData(tag);
        h.assertTrue(copy.bodyColor() == 0xFF141024 && copy.trimColor() == 0xFF2C2048, "cores da skin deveriam persistir");
        h.assertTrue(copy.primaryColor() == 0xFFFF3E9D && copy.accentColor() == 0xFF44F2FF, "nucleo/visor deveriam persistir");
        h.assertTrue(copy.skinStyle() == 2, "silhueta Sleek (2) deveria persistir");
        bot.discard();
        copy.discard();
        h.succeed();
    }

    @GameTest(template = BOX, timeoutTicks = 40)
    public static void transferenciaDeConscienciaEstacao(GameTestHelper h) {
        BlockPos stPos = new BlockPos(2, 2, 2);
        h.setBlock(stPos, ModBlocks.ADVANCED_SURGERY_STATION.get());
        var be = (com.modtek.surgery.AdvancedSurgeryStationBlockEntity) h.getBlockEntity(stPos);
        h.assertTrue(be != null && !be.hasChassis(), "estacao deveria iniciar vazia");
        be.loadChassis("modtek:android_chassis");
        h.assertTrue(be.hasChassis(), "estacao deveria carregar chassi vazio");
        String out = be.consumeChassis();
        h.assertTrue(out.equals("modtek:android_chassis") && !be.hasChassis(), "consumo deveria devolver bodyId e limpar estacao");

        // Adapter hook test (pluggable for future armor mod!)
        java.util.concurrent.atomic.AtomicBoolean entered = new java.util.concurrent.atomic.AtomicBoolean();
        java.util.concurrent.atomic.AtomicBoolean exited = new java.util.concurrent.atomic.AtomicBoolean();
        com.modtek.surgery.PlayerBodyState.registerBodyAdapter(new com.modtek.surgery.PlayerBodyState.BodyAdapter(
                "test:future_armor", p -> entered.set(true), p -> exited.set(true)));
        var player = h.makeMockPlayer();
        com.modtek.surgery.PlayerBodyState.enterBody(player, "test:future_armor");
        h.assertTrue(com.modtek.surgery.PlayerBodyState.isSynthetic(player) && entered.get(), "deveria ativar estado sintetico e adapter onEnter");
        String prev = com.modtek.surgery.PlayerBodyState.exitBody(player);
        h.assertTrue(!com.modtek.surgery.PlayerBodyState.isSynthetic(player) && prev.equals("test:future_armor") && exited.get(),
                "deveria reverter para humano e acionar adapter onExit");
        h.succeed();
    }

    @GameTest(template = BOX, timeoutTicks = 40)
    public static void camaraCriogenicaECorpoDeCarne(GameTestHelper h) {
        var player = h.makeMockPlayer();
        com.modtek.surgery.PlayerBodyState.enterBody(player, com.modtek.surgery.PlayerBodyState.DEFAULT_BODY_ID);
        h.assertTrue(com.modtek.surgery.PlayerBodyState.remainingSeconds(player) > 800, "timer inicial deveria ser ~15 min (900s)");

        // Custom cybernetic player skin persistence
        com.modtek.surgery.PlayerBodyState.setSkin(player, 0xFF141024, 0xFF2C2048, 0xFFFF3E9D, 0xFF44F2FF, 3);
        var skin = com.modtek.surgery.PlayerBodyState.getSkin(player);
        h.assertTrue(skin.style() == 3 && skin.primary() == 0xFFFF3E9D, "skin customizada do corpo deveria persistir");

        // Store in Cryo Chamber
        BlockPos cryoPos = new BlockPos(2, 2, 2);
        h.setBlock(cryoPos, ModBlocks.CRYO_CHAMBER.get());
        var cryo = (com.modtek.surgery.CryoChamberBlockEntity) h.getBlockEntity(cryoPos);
        cryo.storeBody(player.getUUID(), player.getName().getString());
        com.modtek.surgery.PlayerBodyState.preserveOriginalBody(player);
        h.assertTrue(cryo.hasBody() && com.modtek.surgery.PlayerBodyState.isOriginalPreserved(player), "camara deveria preservar o corpo original");

        // Test lost state flag
        com.modtek.surgery.PlayerBodyState.markOriginalLost(player);
        h.assertTrue(com.modtek.surgery.PlayerBodyState.isOriginalLost(player), "deveria marcar corpo original como perdido");
        com.modtek.surgery.PlayerBodyState.exitBody(player);
        h.assertTrue(!com.modtek.surgery.PlayerBodyState.isSynthetic(player), "retorno com corpo sintetico deveria sair do estado sintetico");
        h.succeed();
    }

    @GameTest(template = BOX, timeoutTicks = 40)
    public static void syncPlayerBodyPacketRoundtrip(GameTestHelper h) {
        java.util.UUID id = java.util.UUID.randomUUID();
        var pkt = new com.modtek.core.ModNetwork.SyncPlayerBodyPacket(id, true, 0xFF141024, 0xFF2C2048, 0xFFFF3E9D, 0xFF44F2FF, 2, "", "3f,ff0000,3", "4231000");
        var buf = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
        com.modtek.core.ModNetwork.SyncPlayerBodyPacket.encode(pkt, buf);
        var dec = com.modtek.core.ModNetwork.SyncPlayerBodyPacket.decode(buf);
        h.assertTrue(dec.playerId().equals(id) && dec.synthetic(), "UUID e flag sintetico deveriam preservar");
        h.assertTrue(dec.body() == 0xFF141024 && dec.trim() == 0xFF2C2048, "body/trim deveriam preservar");
        h.assertTrue(dec.primary() == 0xFFFF3E9D && dec.accent() == 0xFF44F2FF && dec.style() == 2, "primary/accent/style deveriam preservar");
        h.assertTrue(com.modtek.robotics.RobotTraits.load(dec.bot()).equals(new com.modtek.robotics.RobotTraits(63, 0xFF0000, 3)), "olhos, luz e nivel deveriam preservar");
        h.succeed();
    }

    @GameTest(template = BOX, timeoutTicks = 40)
    public static void vinculoCamaraETransferencia3s(GameTestHelper h) {
        var player = h.makeMockPlayer();
        BlockPos stPos = new BlockPos(2, 2, 2);
        h.setBlock(stPos, ModBlocks.ADVANCED_SURGERY_STATION.get());
        var st = (com.modtek.surgery.AdvancedSurgeryStationBlockEntity) h.getBlockEntity(stPos);
        st.loadChassis(com.modtek.surgery.PlayerBodyState.DEFAULT_BODY_ID);
        h.assertTrue(st.startTransfer(player.getUUID()) && st.isTransferring(), "transferencia de 3s deveria iniciar");

        BlockPos cryoPos = new BlockPos(4, 2, 2);
        h.setBlock(cryoPos, ModBlocks.CRYO_CHAMBER.get());
        var cryo = (com.modtek.surgery.CryoChamberBlockEntity) h.getBlockEntity(cryoPos);
        cryo.storeBody(player.getUUID(), "Teste");
        com.modtek.surgery.PlayerBodyState.preserveOriginalBody(player, "minecraft:overworld", cryoPos.asLong());
        h.assertTrue(com.modtek.surgery.PlayerBodyState.cryoDim(player).equals("minecraft:overworld")
                && com.modtek.surgery.PlayerBodyState.cryoPos(player) == cryoPos.asLong(), "vinculo (dim, pos) da camara deveria persistir");
        h.succeed();
    }

    @GameTest(template = BOX, timeoutTicks = 40)
    public static void perksChipsNoDataCenterEFalasVariadas(GameTestHelper h) {
        h.assertTrue(com.modtek.ai.AiPersonality.ENGINEER.trainSpeedMultiplier() > 1.1f, "engenheiro deve acelerar treino");
        h.assertTrue(com.modtek.ai.AiPersonality.CHAOTIC.trainSpeedMultiplier() > 1.2f, "caotico deve acelerar mais o treino");
        h.assertTrue(com.modtek.ai.AiPersonality.SENTINEL.cameraAlertCooldownMultiplier() <= 0.5f, "sentinela deve dobrar alerta da camera");
        h.assertTrue(com.modtek.ai.AiPersonality.ANALYST.rackHeatMultiplier() < 1.0f, "analista deve reduzir calor");
        var f1 = com.modtek.ai.AiPersonality.CHAOTIC.flavor(false);
        var f2 = com.modtek.ai.AiPersonality.CHAOTIC.flavor(false);
        var f3 = com.modtek.ai.AiPersonality.CHAOTIC.flavor(false);
        h.assertTrue(!f1.equals(f2) && !f2.equals(f3), "falas do chip devem variar entre chamadas");
        h.succeed();
    }

    @GameTest(template = BOX, timeoutTicks = 40)
    public static void regrasCameraUpsEDiagnosticoSintoma(GameTestHelper h) {
        var rCam = com.modtek.ai.AiRuleEngine.parse("quando camera detectar ameaca desliga tudo");
        h.assertTrue(rCam != null && rCam.condition == com.modtek.ai.AiRuleEngine.Condition.CAMERA_THREAT, "deveria parsear CAMERA_THREAT");
        h.assertTrue(com.modtek.ai.AiRuleEngine.matches(rCam, 40f, 0, 1000, false, true, 1, 100), "CAMERA_THREAT deveria disparar com 1 ameaca");
        h.assertTrue(!com.modtek.ai.AiRuleEngine.matches(rCam, 40f, 0, 1000, false, true, 0, 100), "CAMERA_THREAT nao deveria disparar sem ameaca");

        var rUps = com.modtek.ai.AiRuleEngine.parse("quando ups baixar de 25 desliga tudo");
        h.assertTrue(rUps != null && rUps.condition == com.modtek.ai.AiRuleEngine.Condition.UPS_LOW && rUps.threshold == 25, "deveria parsear UPS_LOW 25");
        h.assertTrue(com.modtek.ai.AiRuleEngine.matches(rUps, 40f, 0, 1000, false, true, 0, 20), "UPS_LOW deveria disparar em 20%");
        h.assertTrue(!com.modtek.ai.AiRuleEngine.matches(rUps, 40f, 0, 1000, false, true, 0, 80), "UPS_LOW nao deveria disparar em 80%");

        var st = com.modtek.datacenter.os.OsState.empty();
        var diag1 = com.modtek.ai.AiAssistant.answer("meu acelerador parou", 4, st);
        h.assertTrue(diag1.lines().get(0).getString().toLowerCase().contains("accelerator"), "diagnostico acelerador falhou");
        var diag2 = com.modtek.ai.AiAssistant.answer("perdi meu corpo", 4, st);
        h.assertTrue(diag2.lines().stream().anyMatch(c -> c.getString().toLowerCase().contains("flesh")), "diagnostico corpo perdido falhou");
        h.succeed();
    }

    @GameTest(template = BOX, timeoutTicks = 40)
    public static void androidMenuMochilaEModos(GameTestHelper h) {
        var bot = com.modtek.core.ModEntities.AI_ANDROID.get().create(h.getLevel());
        h.assertTrue(bot != null, "nao criou androide");
        bot.moveTo(h.absolutePos(new BlockPos(2, 2, 2)), 0f, 0f);
        h.getLevel().addFreshEntity(bot);
        var player = h.makeMockPlayer();
        var menu = new com.modtek.robotics.AndroidMenu(1, player.getInventory(), bot);
        h.assertTrue(menu.slots.size() == 9 + 36, "menu deveria ter 9 slots mochila + 36 player, deu " + menu.slots.size());
        h.assertTrue(menu.clickMenuButton(player, com.modtek.robotics.AiAndroidEntity.MODE_FARM), "botao FAZENDA falhou");
        h.assertTrue(bot.mode() == com.modtek.robotics.AiAndroidEntity.MODE_FARM, "modo deveria ser FAZENDA");
        h.assertTrue(menu.clickMenuButton(player, com.modtek.robotics.AiAndroidEntity.MODE_WORKER), "botao OPERARIO falhou");
        h.assertTrue(bot.mode() == com.modtek.robotics.AiAndroidEntity.MODE_WORKER, "modo deveria ser OPERARIO");
        bot.discard();
        h.succeed();
    }

    @GameTest(template = BOX, timeoutTicks = 40)
    public static void androideProtecaoDonoEAutoRecarga(GameTestHelper h) {
        var bot = com.modtek.core.ModEntities.AI_ANDROID.get().create(h.getLevel());
        var owner = h.makeMockPlayer();
        var other = h.makeMockPlayer();
        bot.applyIdentity("Guardiao", 3, com.modtek.ai.AiPersonality.SENTINEL, 0xFFFF5A4A, 0xFFFFD0C0, owner.getUUID());
        h.assertTrue(bot.isOwner(owner), "dono deveria ter acesso ao androide");
        h.assertTrue(!bot.isOwner(other) || owner.getUUID().equals(other.getUUID()), "outro jogador nao deveria ter acesso");
        bot.discard();
        h.succeed();
    }

    @GameTest(template = BOX, timeoutTicks = 40)
    public static void liberacaoCamaraCriogenica(GameTestHelper h) {
        BlockPos cp = new BlockPos(2, 2, 2);
        h.setBlock(cp, ModBlocks.CRYO_CHAMBER.get());
        var cbe = (com.modtek.surgery.CryoChamberBlockEntity) h.getBlockEntity(cp);
        var player = h.makeMockPlayer();
        cbe.storeBody(player.getUUID(), "Dono");
        h.assertTrue(cbe.hasBody(), "camara deveria estar ocupada");
        cbe.releaseBody();
        h.assertTrue(!cbe.hasBody() && cbe.storedOwner() == null, "releaseBody deveria liberar a camara");
        h.succeed();
    }

    // ------------------------------------------------------------------ complexidade: modos, cogeracao, divisao
    private static Item mod(String id) {
        return ForgeRegistries.ITEMS.getValue(new net.minecraft.resources.ResourceLocation(ModTek.MOD_ID, id));
    }

    private static void feed(net.minecraft.world.level.block.entity.BlockEntity be) {
        be.getCapability(ForgeCapabilities.ENERGY, null).ifPresent(e -> e.receiveEnergy(1024, false));
    }

    private static com.modtek.machines.shaping.ShapingMachineBlockEntity lathe(GameTestHelper h, BlockPos p, int mode) {
        h.setBlock(p, ModBlocks.CNC_LATHE.get());
        var m = (com.modtek.machines.shaping.ShapingMachineBlockEntity) h.getBlockEntity(p);
        m.items().setStackInSlot(0, new ItemStack(Items.IRON_INGOT, 2));
        m.items().setStackInSlot(1, new ItemStack(mod("lathe_bit_steel")));
        m.setMode(mode);
        return m;
    }

    /** Rapido gasta a ferramenta em dobro; Precisao nao deixa refugo. */
    @GameTest(template = BOX, timeoutTicks = 900)
    public static void modosDoTornoMudamResultado(GameTestHelper h) {
        var fast = lathe(h, new BlockPos(3, 2, 3), com.modtek.machines.shaping.ShapingMachineBlockEntity.FAST);
        var fine = lathe(h, new BlockPos(7, 2, 3), com.modtek.machines.shaping.ShapingMachineBlockEntity.PRECISE);
        h.onEachTick(() -> { feed(fast); feed(fine); });
        h.succeedWhen(() -> {
            h.assertTrue(fast.items().getStackInSlot(0).isEmpty() && fine.items().getStackInSlot(0).isEmpty(), "ainda trabalhando");
            int damage = fast.items().getStackInSlot(1).getDamageValue();
            h.assertTrue(damage == 2 * fine.items().getStackInSlot(1).getDamageValue(), "desgaste do rapido " + damage);
            h.assertTrue(fine.items().getStackInSlot(3).isEmpty(), "precisao deixou refugo");
        });
    }

    /** O Corte a Arco cortando serve de fonte quente para a Peltier. */
    @GameTest(template = BOX, timeoutTicks = 100)
    public static void arcoEsquentaPeltier(GameTestHelper h) {
        BlockPos p = new BlockPos(5, 2, 5);
        h.setBlock(p, ModBlocks.ARC_CUTTER.get());
        var m = (com.modtek.machines.shaping.ShapingMachineBlockEntity) h.getBlockEntity(p);
        m.items().setStackInSlot(0, new ItemStack(mod("copper_plate"), 16));
        m.items().setStackInSlot(1, new ItemStack(mod("electrode_graphite")));
        h.onEachTick(() -> feed(m));
        h.succeedWhen(() -> h.assertTrue(com.modtek.machines.peltier.PeltierSources.hot(h.getLevel(), h.absolutePos(p))
                == com.modtek.machines.peltier.PeltierSources.Hot.ARC_CUTTER, "arco sem calor, status da maquina"));
    }

    /** Extracao em modo dividir manda itens para os dois baus, nao so para o mais perto. */
    @GameTest(template = BOX, timeoutTicks = 200)
    public static void tuboDivideEntreDestinos(GameTestHelper h) {
        BlockPos source = new BlockPos(2, 2, 2), a = new BlockPos(3, 2, 2), b = new BlockPos(4, 2, 2);
        h.setBlock(a, ModBlocks.ITEM_PIPE.get());
        h.setBlock(b, ModBlocks.ITEM_PIPE.get());
        h.setBlock(source, Blocks.CHEST);
        h.setBlock(a.south(), Blocks.CHEST);
        h.setBlock(b.south(), Blocks.CHEST);
        h.setBlock(a, h.getBlockState(a).setValue(com.modtek.core.logistics.ItemPipeBlock.ARMS.get(Direction.WEST),
                com.modtek.core.logistics.PipeMode.EXTRACT));
        ((com.modtek.core.logistics.ItemPipeBlockEntity) h.getBlockEntity(a)).toggleSplit(Direction.WEST);
        ((ChestBlockEntity) h.getBlockEntity(source)).setItem(0, new ItemStack(Items.COBBLESTONE, 32));
        h.succeedWhen(() -> {
            h.assertTrue(!((ChestBlockEntity) h.getBlockEntity(a.south())).isEmpty(), "primeiro bau vazio");
            h.assertTrue(!((ChestBlockEntity) h.getBlockEntity(b.south())).isEmpty(), "segundo bau vazio");
        });
    }

    /** As receitas que agora passam pela linha de fabrica carregam e sao da Bancada. */
    @GameTest(template = BOX)
    public static void receitasDeFimDeJogoUsamABancada(GameTestHelper h) {
        for (String id : new String[]{"neural_drive", "android_chassis", "android_skin_station", "cryo_chamber", "advanced_surgery_station"}) {
            var r = h.getLevel().getRecipeManager().byKey(new net.minecraft.resources.ResourceLocation(ModTek.MOD_ID, id));
            h.assertTrue(r.isPresent() && r.get().getType() == com.modtek.core.ModRecipes.ASSEMBLY_TYPE.get(), "receita " + id);
            h.assertTrue(r.get().getIngredients().stream().noneMatch(i -> !i.isEmpty() && i.getItems().length == 0), "ingrediente vazio em " + id);
        }
        h.succeed();
    }

    // ------------------------------------------------------------------ conteudo: tambor, plataforma, motor, androide
    /** O tambor guarda um tipo so, devolve em pilhas e leva o conteudo ao ser quebrado. */
    @GameTest(template = BOX)
    public static void tamborGuardaELevaConteudo(GameTestHelper h) {
        BlockPos p = new BlockPos(5, 2, 5);
        h.setBlock(p, ModBlocks.ITEM_DRUM.get());
        var drum = (com.modtek.core.logistics.ItemDrumBlockEntity) h.getBlockEntity(p);
        for (int i = 0; i < 70; i++) drum.insertItem(0, new ItemStack(Items.COBBLESTONE, 64), false);
        h.assertTrue(drum.count() == 64 * 64, "capacidade " + drum.count());
        h.assertTrue(drum.insertItem(0, new ItemStack(Items.DIRT), false).getCount() == 1, "aceitou segundo tipo");
        h.assertTrue(drum.extractItem(0, 500, false).getCount() == 64, "saida maior que uma pilha");
        var drops = Block.getDrops(h.getBlockState(p), h.getLevel(), h.absolutePos(p), drum);
        h.assertTrue(drops.size() == 1 && drops.get(0).getTagElement("BlockEntityTag").getInt("Count") == 64 * 63, "perdeu o conteudo: " + drops);
        h.succeed();
    }

    /** O que entra numa plataforma sai na outra, sem duplicar, e gasta FE. */
    @GameTest(template = BOX, timeoutTicks = 100)
    public static void plataformaLevaCarga(GameTestHelper h) {
        BlockPos a = new BlockPos(2, 2, 2), b = new BlockPos(8, 2, 8);
        h.setBlock(a, ModBlocks.TRANSPORT_PAD.get());
        h.setBlock(b, ModBlocks.TRANSPORT_PAD.get());
        var from = (com.modtek.core.transport.TransportPadBlockEntity) h.getBlockEntity(a);
        var to = (com.modtek.core.transport.TransportPadBlockEntity) h.getBlockEntity(b);
        from.setLink(h.absolutePos(b));
        fill(from);
        from.items().setStackInSlot(0, new ItemStack(Items.IRON_INGOT, 40));
        h.succeedWhen(() -> {
            h.assertTrue(from.items().getStackInSlot(0).isEmpty(), "carga nao saiu");
            h.assertTrue(to.items().getStackInSlot(com.modtek.core.transport.TransportPadBlockEntity.SEND).getCount() == 40, "carga nao chegou");
            h.assertTrue(from.energy().getEnergyStored() < from.capacity(), "viagem de graca");
        });
    }

    /** O motor gera com o escapamento livre e para quando ele e tampado. */
    @GameTest(template = BOX, timeoutTicks = 100)
    public static void motorAtomizadoPrecisaDeEscapamento(GameTestHelper h) {
        BlockPos p = new BlockPos(5, 2, 5);
        h.setBlock(p, ModBlocks.ATOMIZED_ENGINE.get());                   // frente para o norte: escapa pelo sul
        UtilityMachine engine = (UtilityMachine) h.getBlockEntity(p);
        engine.items().setStackInSlot(0, new ItemStack(mod("atomized_fuel"), 4));
        h.runAfterDelay(20, () -> {
            int made = engine.energy().getEnergyStored();
            h.assertTrue(made >= 140 * 15 && engine.status() == UtilityMachine.Status.WORKING, "gerou " + made);
            h.setBlock(p.south(), Blocks.STONE);
            h.runAfterDelay(10, () -> {
                h.assertTrue(engine.status() == UtilityMachine.Status.BLOCKED, "status " + engine.status());
                h.succeed();
            });
        });
    }

    /** O androide lenhador corta arvore natural e deixa em paz tronco sem folhas (construcao). */
    @GameTest(template = BOX)
    public static void androideLenhadorPoupaConstrucao(GameTestHelper h) {
        var bot = h.spawn(com.modtek.core.ModEntities.AI_ANDROID.get(), new BlockPos(5, 2, 5));
        bot.setMode(com.modtek.robotics.AiAndroidEntity.MODE_LUMBER);
        bot.setEnergy(com.modtek.robotics.AiAndroidEntity.MAX_ENERGY);
        BlockPos house = new BlockPos(2, 2, 2), tree = new BlockPos(8, 2, 8);
        h.setBlock(house, Blocks.OAK_LOG);
        h.assertTrue(!bot.chopNearbyLog(), "cortou a construcao");
        h.setBlock(tree, Blocks.OAK_LOG);
        h.setBlock(tree.above(), Blocks.OAK_LOG);
        h.setBlock(tree.above().east(), Blocks.OAK_LEAVES);
        h.assertTrue(bot.chopNearbyLog(), "nao cortou a arvore");
        h.assertBlockPresent(Blocks.OAK_LOG, house);
        h.succeed();
    }

    /** Todas as receitas novas carregam. */
    @GameTest(template = BOX)
    public static void receitasDeConteudoCarregam(GameTestHelper h) {
        for (String id : new String[]{"injection_artillery", "injection_warrior", "item_drum", "item_drum_large", "transport_pad",
                "atomized_engine", "coil_magnet", "shock_baton", "grapple_hook", "pure_fuel", "resonant_crushing/atomized_fuel_coal",
                "lathe/brass_rod", "lathe/titanium_housing", "arc_cutting/bronze_panel", "workshop_door", "ceramic_cabinet", "titanium_console"}) {
            h.assertTrue(h.getLevel().getRecipeManager().byKey(new net.minecraft.resources.ResourceLocation(ModTek.MOD_ID, id)).isPresent(), "receita " + id);
        }
        h.succeed();
    }

    // ------------------------------------------------------------------ diversao, fase 1
    private static void wrench(GameTestHelper h, net.minecraft.world.entity.player.Player player, BlockPos p) {
        player.setShiftKeyDown(true);
        ItemStack tool = new ItemStack(ModItems.ENGINEERING_WRENCH.get());
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, tool);
        BlockPos at = h.absolutePos(p);
        tool.useOn(new net.minecraft.world.item.context.UseOnContext(player, net.minecraft.world.InteractionHand.MAIN_HAND,
                new net.minecraft.world.phys.BlockHitResult(at.getCenter(), net.minecraft.core.Direction.UP, at, false)));
    }

    /** Desmontar com a chave nao apaga nada: tambor leva o conteudo, maquina solta os itens, camara ocupada nao sai. */
    @GameTest(template = BOX)
    public static void chaveInglesaNaoApagaItens(GameTestHelper h) {
        var player = h.makeMockPlayer();
        BlockPos d = new BlockPos(2, 2, 2), e = new BlockPos(6, 2, 6), f = new BlockPos(9, 2, 2);
        h.setBlock(d, ModBlocks.ITEM_DRUM.get());
        ((com.modtek.core.logistics.ItemDrumBlockEntity) h.getBlockEntity(d)).insertItem(0, new ItemStack(Items.COBBLESTONE, 64), false);
        wrench(h, player, d);
        h.assertBlockPresent(net.minecraft.world.level.block.Blocks.AIR, d);
        int kept = 0;
        for (ItemStack s : player.getInventory().items) {
            var tag = s.is(ModItems.ITEM_DRUM.get()) ? s.getTagElement("BlockEntityTag") : null;
            if (tag != null) kept = tag.getInt("Count");
        }
        h.assertTrue(kept == 64, "tambor desmontado guardou " + kept);

        h.setBlock(e, ModBlocks.TRANSPORT_PAD.get());
        ((com.modtek.core.transport.TransportPadBlockEntity) h.getBlockEntity(e)).items().setStackInSlot(0, new ItemStack(Items.IRON_INGOT, 40));
        wrench(h, player, e);
        h.assertItemEntityCountIs(Items.IRON_INGOT, e, 3, 40);
        h.assertTrue(player.getInventory().countItem(ModItems.TRANSPORT_PAD.get()) == 1, "a propria maquina deveria voltar uma vez");

        h.setBlock(f, ModBlocks.CRYO_CHAMBER.get());
        ((com.modtek.surgery.CryoChamberBlockEntity) h.getBlockEntity(f)).storeBody(java.util.UUID.randomUUID(), "Teste");
        wrench(h, player, f);
        h.assertBlockPresent(ModBlocks.CRYO_CHAMBER.get(), f);
        h.succeed();
    }

    /** Os avisos de 5 e 1 minuto saem exatamente uma vez, seja qual for o tick em que a contagem comecou. */
    @GameTest(template = BOX)
    public static void avisosDoCorpoSempreSaem(GameTestHelper h) {
        for (int phase = 0; phase < 20; phase++) {
            int five = 0, one = 0;
            for (long left = 18_000 - phase; left > 0; left -= 20) {
                int m = com.modtek.surgery.PlayerBodyState.warningMinute(left);
                if (m == 5) five++;
                if (m == 1) one++;
            }
            h.assertTrue(five == 1 && one == 1, "fase " + phase + ": " + five + " e " + one);
        }
        var player = h.makeMockPlayer();
        com.modtek.surgery.PlayerBodyState.enterBody(player, null);
        long end = com.modtek.surgery.PlayerBodyState.originalExpireTick(player);
        com.modtek.surgery.PlayerBodyState.tickBody(player, end - 1);
        h.assertTrue(!com.modtek.surgery.PlayerBodyState.isOriginalLost(player), "perdeu antes da hora");
        com.modtek.surgery.PlayerBodyState.tickBody(player, end);
        h.assertTrue(com.modtek.surgery.PlayerBodyState.isOriginalLost(player), "deveria perder no fim do prazo");
        h.succeed();
    }

    /** A transferencia pede dois cliques do mesmo jogador, em ate 10 segundos. */
    @GameTest(template = BOX)
    public static void transferenciaPedeConfirmacao(GameTestHelper h) {
        BlockPos p = new BlockPos(2, 2, 2);
        h.setBlock(p, ModBlocks.ADVANCED_SURGERY_STATION.get());
        var be = (com.modtek.surgery.AdvancedSurgeryStationBlockEntity) h.getBlockEntity(p);
        var a = java.util.UUID.randomUUID();
        h.assertTrue(!be.confirm(a, 0) && !be.confirm(java.util.UUID.randomUUID(), 5), "primeiro clique so avisa");
        h.assertTrue(!be.confirm(a, 10) && !be.confirm(a, 500), "prazo vencido avisa de novo");
        h.assertTrue(be.confirm(a, 600) && !be.confirm(a, 610), "segundo clique confirma uma vez");
        h.succeed();
    }
}
