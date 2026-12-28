package com.modtek.gametest;

import com.modtek.ModTek;
import com.modtek.core.ModBlocks;
import com.modtek.core.ModItems;
import com.modtek.machines.accelerator.AcceleratorControllerBlockEntity;
import com.modtek.machines.arcreactor.ArcReactorControllerBlockEntity;
import com.modtek.machines.crystallizer.CrystallizerControllerBlockEntity;
import com.modtek.machines.electrochem.ElectrochemControllerBlockEntity;
import com.modtek.machines.supercritical.SupercriticalControllerBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.lang.reflect.Method;
import java.util.ArrayList;

/** As 5 usinas montadas de verdade: formam, recebem pelas portas, geram, entregam FE, salvam e param quando devem. */
@GameTestHolder(ModTek.MOD_ID)
@PrefixGameTestTemplate(false)
public final class UsinasTests {
    private static final String BOX = "caixa_teste";
    /** Terminal virado para o norte; a estrutura fica ao sul dele. */
    static final BlockPos AT = new BlockPos(6, 2, 4);

    private UsinasTests() {}

    /** Monta bloco a bloco seguindo o proprio "falta tal bloco" do terminal. ports = blocos na fileira da frente e lados. */
    static BlockEntity build(GameTestHelper h, Block controller, int half, Block... ports) {
        h.setBlock(AT, controller);
        BlockEntity be = h.getBlockEntity(AT);
        try {
            Method check = null;
            for (Method m : be.getClass().getDeclaredMethods()) if (m.getName().equals("check")) check = m;
            check.setAccessible(true);
            Object problem = be;
            for (int i = 0; i < 300 && problem != null; i++) {
                Object[] lists = new Object[check.getParameterCount()];
                for (int k = 0; k < lists.length; k++) lists[k] = new ArrayList<BlockPos>();
                problem = check.invoke(be, lists);
                if (problem == null) break;
                Method expected = problem.getClass().getMethod("expected"), pos = problem.getClass().getMethod("pos");
                expected.setAccessible(true);
                pos.setAccessible(true);
                Block want = (Block) expected.invoke(problem);
                h.getLevel().setBlock((BlockPos) pos.invoke(problem), (want == null ? Blocks.AIR : want).defaultBlockState(), 3);
            }
            if (problem != null) h.fail("nao montou: " + problem);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
        for (int i = 0; i < ports.length; i++) h.setBlock(port(i, half), ports[i]);
        return be;
    }

    /** Portas: ao lado do terminal, na fileira da frente (oeste, leste) e depois nas quinas laterais. */
    static BlockPos port(int i, int half) {
        return switch (i) {
            case 0 -> AT.west();
            case 1 -> AT.east();
            default -> AT.south(half).relative(i == 2 ? Direction.WEST : Direction.EAST, half);
        };
    }

    static int pour(GameTestHelper h, BlockPos port, Fluid f, int mb) {
        IFluidHandler t = h.getBlockEntity(port).getCapability(ForgeCapabilities.FLUID_HANDLER, Direction.NORTH).orElse(null);
        h.assertTrue(t != null, "porta sem fluido em " + port);
        return t.fill(new FluidStack(f, mb), IFluidHandler.FluidAction.EXECUTE);
    }

    private static int stored(GameTestHelper h, BlockPos cube) {
        return h.getBlockEntity(cube).getCapability(ForgeCapabilities.ENERGY).map(e -> e.getEnergyStored()).orElse(-1);
    }

    /** Salvar e carregar no meio do trabalho nao pode mudar nada. */
    private static void reload(GameTestHelper h, BlockEntity be) {
        CompoundTag a = be.saveWithoutMetadata();
        be.load(a.copy());
        CompoundTag b = be.saveWithoutMetadata();
        h.assertTrue(a.equals(b), "perdeu dados ao recarregar: " + a + " -> " + b);
    }

    @GameTest(template = BOX)
    public static void usinaCristalizacaoGera(GameTestHelper h) {
        var be = (CrystallizerControllerBlockEntity) build(h, ModBlocks.CRYSTALLIZER_CONTROLLER.get(), 1,
                ModBlocks.CRYSTALLIZER_FLUID_IN.get(), ModBlocks.CRYSTALLIZER_ENERGY_PORT.get());
        BlockPos cube = port(1, 1).north();
        h.setBlock(cube, ModBlocks.ENERGY_CUBE_T1.get());
        be.serverTick(h.getLevel());
        h.assertTrue(be.isFormed(), "nao formou");
        h.assertTrue(pour(h, port(0, 1), Fluids.WATER, 8000) == 8000, "nao encheu");
        be.items().setStackInSlot(0, new ItemStack(Items.QUARTZ, 8));
        be.pressButton(0);
        for (int i = 0; i < 1000; i++) be.serverTick(h.getLevel());
        h.assertTrue(be.plantOutput() > 4000, "geracao baixa: " + be.plantOutput());
        h.assertTrue(stored(h, cube) > 0, "nao entregou FE");
        h.assertTrue(be.items().getStackInSlot(1).getCount() > 0, "sem cristal");
        reload(h, be);
        be.items().setStackInSlot(1, new ItemStack(ModItems.PRECIPITATED_CRYSTAL.get(), 64));
        be.serverTick(h.getLevel());
        h.assertTrue(be.plantOutput() == 0, "entupida e gerando");
        h.setBlock(AT.south().above(5), Blocks.AIR);
        for (int i = 0; i < 25; i++) be.serverTick(h.getLevel());
        h.assertTrue(!be.isFormed() && !be.plantRunning(), "quebrada e ligada");
        h.succeed();
    }

    @GameTest(template = BOX)
    public static void usinaArcoGeraEDesarma(GameTestHelper h) {
        var be = (ArcReactorControllerBlockEntity) build(h, ModBlocks.ARC_REACTOR_CONTROLLER.get(), 1,
                ModBlocks.ARC_REACTOR_COOLANT_PORT.get(), ModBlocks.ARC_REACTOR_ENERGY_PORT.get());
        BlockPos cube = port(1, 1).north();
        h.setBlock(cube, ModBlocks.ENERGY_CUBE_T1.get());
        be.serverTick(h.getLevel());
        h.assertTrue(be.isFormed(), "nao formou");
        be.pressButton(0);
        h.assertTrue(!be.plantRunning(), "ligou sem gas");
        be.items().setStackInSlot(0, new ItemStack(ModItems.ARGON_CANISTER.get(), 1));
        pour(h, port(0, 1), Fluids.WATER, 16000);
        be.serverTick(h.getLevel());
        be.pressButton(0);
        for (int i = 0; i < 1000; i++) be.serverTick(h.getLevel());
        h.assertTrue(be.plantRunning() && be.plantOutput() > 5000, "geracao baixa: " + be.plantOutput());
        h.assertTrue(stored(h, cube) > 0, "nao entregou FE");
        reload(h, be);
        be.pressButton(1);                                                     // Alta Tensao com a agua acabando: tem que desarmar
        boolean tripped = false;
        for (int i = 0; i < 9000 && !tripped; i++) {
            be.serverTick(h.getLevel());
            tripped = !be.plantRunning();
        }
        h.assertTrue(tripped, "sem agua e nunca desligou");
        h.succeed();
    }

    @GameTest(template = BOX)
    public static void usinaSupercriticaGera(GameTestHelper h) {
        var be = (SupercriticalControllerBlockEntity) build(h, ModBlocks.SUPERCRITICAL_CONTROLLER.get(), 1,
                ModBlocks.SUPERCRITICAL_FLUID_PORT.get(), ModBlocks.SUPERCRITICAL_ENERGY_PORT.get());
        BlockPos cube = port(1, 1).north();
        h.setBlock(cube, ModBlocks.ENERGY_CUBE_T1.get());
        be.serverTick(h.getLevel());
        h.assertTrue(be.isFormed(), "nao formou");
        pour(h, port(0, 1), Fluids.WATER, 16000);
        be.items().setStackInSlot(0, new ItemStack(ModItems.CO2_CANISTER.get(), 8));
        for (int i = 0; i < 10; i++) be.serverTick(h.getLevel());
        be.pressButton(0);
        float best = 0;
        for (int i = 0; i < 3000; i++) {
            be.serverTick(h.getLevel());
            best = Math.max(best, be.plantOutput());
        }
        h.assertTrue(best > 3000, "nunca chegou ao supercritico: " + best);
        h.assertTrue(stored(h, cube) > 0, "nao entregou FE");
        reload(h, be);
        h.succeed();
    }

    @GameTest(template = BOX)
    public static void usinaEletroquimicaGeraETrocaDeAcido(GameTestHelper h) {
        var be = (ElectrochemControllerBlockEntity) build(h, ModBlocks.ELECTROCHEM_CONTROLLER.get(), 1,
                ModBlocks.ELECTROCHEM_FLUID_IN.get(), ModBlocks.ELECTROCHEM_ENERGY_PORT.get(), ModBlocks.ELECTROCHEM_FLUID_OUT.get());
        BlockPos cube = port(1, 1).north();
        h.setBlock(cube, ModBlocks.ENERGY_CUBE_T1.get());
        be.serverTick(h.getLevel());
        h.assertTrue(be.isFormed(), "nao formou");
        java.util.List<Fluid> acids = new ArrayList<>();
        for (Fluid f : net.minecraftforge.registries.ForgeRegistries.FLUIDS)
            if (f.isSource(f.defaultFluidState()) && ElectrochemControllerBlockEntity.isAcid(f)) acids.add(f);
        h.assertTrue(!acids.isEmpty(), "nenhum acido aceito");
        h.assertTrue(pour(h, port(0, 1), acids.get(0), 6000) == 6000, "nao encheu");
        be.items().setStackInSlot(0, new ItemStack(Items.GOLD_INGOT));
        be.items().setStackInSlot(1, new ItemStack(Items.DIAMOND));
        be.pressButton(0);
        for (int i = 0; i < 400; i++) be.serverTick(h.getLevel());
        h.assertTrue(be.plantOutput() > 8000, "geracao baixa: " + be.plantOutput());
        h.assertTrue(stored(h, cube) > 0, "nao entregou FE");
        reload(h, be);
        if (acids.size() > 1) {
            h.assertTrue(pour(h, port(0, 1), acids.get(1), 8000) > 0, "nao aceitou o outro acido");
            for (int i = 0; i < 600; i++) be.serverTick(h.getLevel());
            var id = net.minecraftforge.registries.ForgeRegistries.FLUIDS.getKey(acids.get(1)).toString();
            h.assertTrue(be.saveWithoutMetadata().toString().contains(id) && be.plantOutput() > 0
                    && be.saveWithoutMetadata().getString("BathFluid").equals(id), "banho travado no acido velho: " + be.saveWithoutMetadata());
        }
        h.succeed();
    }

    @GameTest(template = BOX)
    public static void usinaAceleradorGeraSemCombustivelInfinito(GameTestHelper h) {
        var be = (AcceleratorControllerBlockEntity) build(h, ModBlocks.ACCELERATOR_CONTROLLER.get(), 3,
                ModBlocks.ACCELERATOR_COOLANT_PORT.get(), ModBlocks.ACCELERATOR_ENERGY_OUT.get());
        h.setBlock(AT.west(2), ModBlocks.ACCELERATOR_ENERGY_IN.get());
        BlockPos cube = port(1, 3).north();
        h.setBlock(cube, ModBlocks.ENERGY_CUBE_T4.get());
        be.serverTick(h.getLevel());
        h.assertTrue(be.isFormed(), "nao formou");
        be.items().setStackInSlot(0, new ItemStack(Items.QUARTZ, 1));
        be.pressButton(0);
        if (!be.saveWithoutMetadata().getBoolean("Collide")) be.pressButton(1);
        var in = h.getBlockEntity(AT.west(2)).getCapability(ForgeCapabilities.ENERGY, Direction.NORTH).orElseThrow(IllegalStateException::new);
        Runnable tick = () -> {
            pour(h, port(0, 3), Fluids.WATER, 1000);
            in.receiveEnergy(100_000, false);
            be.serverTick(h.getLevel());
        };
        float best = 0;
        for (int i = 0; i < 2500; i++) {
            tick.run();
            best = Math.max(best, be.plantOutput());
        }
        h.assertTrue(best > 100_000, "nunca colidiu: " + best + " " + be.saveWithoutMetadata());
        h.assertTrue(be.items().getStackInSlot(1).getCount() == 1, "quartzo deveria render 1 isotopo");
        h.assertTrue(stored(h, cube) > 0, "nao entregou FE");
        reload(h, be);
        be.items().setStackInSlot(1, ItemStack.EMPTY);
        be.items().setStackInSlot(0, new ItemStack(ModItems.EXOTIC_ISOTOPE.get(), 1));
        for (int i = 0; i < 1500; i++) {
            tick.run();
            if (i == 100) reload(h, be);
        }
        h.assertTrue(be.items().getStackInSlot(0).isEmpty(), "nao queimou o isotopo");
        h.assertTrue(be.items().getStackInSlot(1).isEmpty(), "isotopo virou combustivel infinito");
        h.succeed();
    }

    /** Os numeros de FE que o jogador le (telas e manual, pt e en) tem que ser os do codigo. */
    @GameTest(template = BOX)
    public static void textosDizemOsNumerosCertos(GameTestHelper h) {
        java.util.Map<String, int[]> want = new java.util.LinkedHashMap<>();
        var arc = com.modtek.machines.arcreactor.ArcGas.values();
        var gas = com.modtek.machines.supercritical.SupercriticalGas.values();
        var pair = com.modtek.machines.electrochem.ElectrochemMetal.Pair.values();
        int[] a = {arc[1].baseOutput, arc[2].baseOutput, arc[3].baseOutput}, p = {pair[1].output, pair[2].output, pair[3].output};
        int[] c = {CrystallizerControllerBlockEntity.tierOutput(1), CrystallizerControllerBlockEntity.tierOutput(2)};
        int[] r = {AcceleratorControllerBlockEntity.tierOutput(1), AcceleratorControllerBlockEntity.tierOutput(3)};
        want.put("gui.modtek.arc_reactor.tip.gases", a);
        want.put("book.modtek.generators.30", a);
        want.put("gui.modtek.electrochem.tip.pairs", p);
        want.put("book.modtek.generators.26", p);
        want.put("gui.modtek.crystallizer.tip.slot_reagent", c);
        want.put("book.modtek.generators.34", c);
        want.put("gui.modtek.accelerator.tip.slot_target", r);
        want.put("book.modtek.generators.38", new int[]{r[0], r[1], AcceleratorControllerBlockEntity.ACCEL_COST});
        want.put("book.modtek.generators.22", new int[]{gas[1].baseOutput, gas[2].baseOutput});
        for (String lang : new String[]{"pt_br", "en_us"}) {
            try (var in = new java.io.InputStreamReader(UsinasTests.class.getResourceAsStream("/assets/modtek/lang/" + lang + ".json"),
                    java.nio.charset.StandardCharsets.UTF_8)) {
                var json = com.google.gson.JsonParser.parseReader(in).getAsJsonObject();
                want.forEach((k, nums) -> {
                    for (int n : nums) if (!json.get(k).getAsString().matches("(?s).*(?<!\\d)" + n + "(?!\\d).*")) h.fail(lang + " " + k + " nao diz " + n);
                });
            } catch (java.io.IOException e) {
                throw new IllegalStateException(e);
            }
        }
        h.succeed();
    }

    /** Chave inglesa: a maquina volta para a mochila com a energia e, recolocada, ainda tem. */
    @GameTest(template = BOX)
    public static void chaveGuardaEnergiaDaMaquina(GameTestHelper h) {
        BlockPos at = new BlockPos(5, 2, 5);
        h.setBlock(at, ModBlocks.MECHANICAL_DRILL.get());
        h.getBlockEntity(at).getCapability(ForgeCapabilities.ENERGY).ifPresent(e -> e.receiveEnergy(5_000, false));
        int had = stored(h, at);
        h.assertTrue(had > 0, "a broca nao carregou");
        var player = h.makeMockPlayer();
        player.setShiftKeyDown(true);
        ItemStack wrench = new ItemStack(ModItems.ENGINEERING_WRENCH.get());
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, wrench);
        BlockPos abs = h.absolutePos(at);
        var hit = new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(abs), Direction.UP, abs, false);
        wrench.useOn(new net.minecraft.world.item.context.UseOnContext(player, net.minecraft.world.InteractionHand.MAIN_HAND, hit));
        h.assertBlockPresent(Blocks.AIR, at);
        ItemStack drop = ItemStack.EMPTY;
        for (ItemStack s : player.getInventory().items) if (s.is(ModBlocks.MECHANICAL_DRILL.get().asItem())) drop = s;
        h.assertTrue(!drop.isEmpty(), "a broca sumiu");
        h.setBlock(at, ModBlocks.MECHANICAL_DRILL.get());
        net.minecraft.world.item.BlockItem.updateCustomBlockEntityTag(h.getLevel(), player, abs, drop);
        h.assertTrue(stored(h, at) == had, "tinha " + had + " FE e voltou com " + stored(h, at));
        h.succeed();
    }

    /** Pulso do Carretel: acerta zumbi; poupa vaca, aldeao e lobo domado. */
    @GameTest(template = BOX)
    public static void pulsoPoupaAmigos(GameTestHelper h) {
        var lvl = h.getLevel();
        var p = net.minecraftforge.common.util.FakePlayerFactory.get(lvl, new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "eco"));
        BlockPos a = h.absolutePos(new BlockPos(8, 2, 8));
        p.moveTo(a.getX() + .5, a.getY(), a.getZ() + .5, 0, 0);
        com.modtek.surgery.PlayerImplants.data(p).install(com.modtek.surgery.ImplantType.ECHO, 100);
        p.getPersistentData().putFloat("ModTekImpact", 10);
        ItemStack reel = new ItemStack(ModItems.ECHO_REEL.get());
        reel.getOrCreateTag().putInt("Mode", 2);
        p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, reel);
        var zombie = h.spawnWithNoFreeWill(net.minecraft.world.entity.EntityType.ZOMBIE, new BlockPos(10, 2, 8));
        var cow = h.spawnWithNoFreeWill(net.minecraft.world.entity.EntityType.COW, new BlockPos(6, 2, 8));
        var villager = h.spawnWithNoFreeWill(net.minecraft.world.entity.EntityType.VILLAGER, new BlockPos(8, 2, 10));
        var wolf = h.spawnWithNoFreeWill(net.minecraft.world.entity.EntityType.WOLF, new BlockPos(8, 2, 6));
        wolf.setTame(true);
        wolf.setOwnerUUID(p.getUUID());
        reel.use(lvl, p, net.minecraft.world.InteractionHand.MAIN_HAND);
        h.assertTrue(zombie.getHealth() < zombie.getMaxHealth(), "o zumbi nao levou dano");
        h.assertTrue(cow.getHealth() == cow.getMaxHealth() && villager.getHealth() == villager.getMaxHealth()
                && wolf.getHealth() == wolf.getMaxHealth(), "o pulso machucou um amigo");
        h.killAllEntities();
        h.succeed();
    }

    /** Base grande: 300 cabos, 40 maquinas e um datacenter de 30 blocos ligados. O tick da base toda tem que caber em 5 ms. */
    @GameTest(template = BOX)
    @SuppressWarnings("unchecked")
    public static void pesoDeUmaBaseGrande(GameTestHelper h) {
        java.util.List<BlockPos> at = new ArrayList<>();
        java.util.function.BiConsumer<BlockPos, Block> put = (p, b) -> { h.setBlock(p, b); at.add(p); };
        for (int x = 0; x < 20; x++) for (int z = 0; z < 15; z++) put.accept(new BlockPos(x, 2, z), ModBlocks.ENERGY_CABLE.get());
        put.accept(new BlockPos(0, 3, 0), ModBlocks.CREATIVE_SOURCE.get());
        for (int i = 0; i < 40; i++) put.accept(new BlockPos(2 + i % 10 * 2 - i % 2, 3, 2 + i / 10 * 3),
                i % 3 == 0 ? ModBlocks.MECHANICAL_SAW.get() : i % 3 == 1 ? ModBlocks.MECHANICAL_HARVESTER.get() : ModBlocks.MECHANICAL_DRILL.get());
        for (int i = 0; i < 28; i++) put.accept(new BlockPos(i % 14, 6 + i / 14, 18), ModBlocks.DATACENTER_RACK.get());
        put.accept(new BlockPos(14, 6, 18), ModBlocks.AI_TERMINAL.get());
        put.accept(new BlockPos(15, 6, 18), ModBlocks.NETWORK_ROUTER.get());
        var lvl = h.getLevel();
        h.runAfterDelay(5, () -> {
            long best = Long.MAX_VALUE;
            for (int round = 0; round < 6; round++) {                          // a melhor de 6 rodadas: ignora engasgo do PC
                long t0 = System.nanoTime();
                for (int i = 0; i < 100; i++) for (BlockPos p : at) {
                    BlockEntity be = h.getLevel().getBlockEntity(h.absolutePos(p));
                    if (be == null) continue;
                    var t = (net.minecraft.world.level.block.entity.BlockEntityTicker<BlockEntity>) be.getBlockState().getTicker(lvl,
                            (net.minecraft.world.level.block.entity.BlockEntityType<BlockEntity>) be.getType());
                    if (t != null) t.tick(lvl, be.getBlockPos(), be.getBlockState(), be);
                }
                best = Math.min(best, System.nanoTime() - t0);
            }
            double ms = best / 1e8;
            com.mojang.logging.LogUtils.getLogger().info("[PESO] base grande: {} blocos, {} ms por tick", at.size(), String.format("%.3f", ms));
            h.assertTrue(ms < 5, "base grande custa " + ms + " ms por tick");
            h.succeed();
        });
    }
}
