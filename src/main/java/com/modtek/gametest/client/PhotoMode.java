package com.modtek.gametest.client;

import com.modtek.ModTek;
import com.modtek.ai.AiPersonality;
import com.modtek.core.ModBlocks;
import com.modtek.core.ModEntities;
import com.modtek.core.ModItems;
import com.modtek.sovereign.artillery.ArmWeapon;
import com.modtek.sovereign.artillery.ArtilleryServer;
import com.modtek.surgery.PlayerBodyState;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

import java.io.File;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Modo foto (so com -Dmodtek.fotos=true, ./gradlew runFotos): cria um mundo plano, monta uma galeria com tudo, tira as fotos
 * em run-fotos/fotos, mede o FPS e fecha o jogo. Num jogo normal nao faz nada. -Dmodtek.fotos.so=texto filtra pelo nome.
 */
@Mod.EventBusSubscriber(modid = ModTek.MOD_ID, value = Dist.CLIENT)
public final class PhotoMode {
    private static final boolean ON = Boolean.getBoolean("modtek.fotos");
    private static final String ONLY = System.getProperty("modtek.fotos.so", "").replaceFirst("^,$", "");
    private static final int Y = -60;

    private record Shot(String name, int ticks, Runnable setup) {}

    private static final List<Shot> SHOTS = new ArrayList<>();
    private static int phase, timer, index;
    private static boolean grab;
    private static final List<Runnable> EACH_TICK = new ArrayList<>();
    private static long frames, fpsStart;

    private PhotoMode() {}

    private static Minecraft mc() { return Minecraft.getInstance(); }

    static void server(Consumer<ServerPlayer> what) {
        var s = mc().getSingleplayerServer();
        var id = mc().player.getUUID();
        s.execute(() -> {
            try {
                what.accept(s.getPlayerList().getPlayer(id));
            } catch (Throwable t) {
                ModTek.LOGGER.error("[FOTO] erro", t);
            }
        });
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        if (!ON || e.phase != TickEvent.Phase.END) return;
        Minecraft mc = mc();
        if (!SERVER.isEmpty()) {
            visit(mc);
            return;
        }
        if (phase == 0 && mc.screen instanceof TitleScreen && ++timer > 20) {
            phase = 1;
            timer = 0;
            GameRules rules = new GameRules();
            rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
            rules.getRule(GameRules.RULE_WEATHER_CYCLE).set(false, null);
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            mc.createWorldOpenFlows().createFreshLevel("fotos_" + System.currentTimeMillis(), new LevelSettings("fotos", GameType.CREATIVE, false, Difficulty.NORMAL, true, rules, WorldDataConfiguration.DEFAULT),
                    new WorldOptions(1, false, false), r -> r.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(ONLY.equals("mina_real") ? WorldPresets.NORMAL : WorldPresets.FLAT).value().createWorldDimensions());
        } else if (phase == 1 && mc.player != null && mc.level != null && ++timer > 60) {
            phase = 2;
            timer = 0;
            mc.setScreen(null);
            if (ONLY.startsWith("video")) {
                phase = 5;                                                     // daqui em diante e com o VideoMode
                VideoMode.begin();
                return;
            }
            if (ONLY.equals("mina_real")) realMine();
            else if (ONLY.equals("fabrica")) factory();
            else if (ONLY.equals("corpo_sala")) bodyRoom();
            else if (ONLY.equals("robo_skin")) robotSkins();
            else if (ONLY.equals("modulos")) modules();
            else if (ONLY.equals("ia_corpo")) mind();
            else if (ONLY.equals("apice")) apex();
            else if (ONLY.equals("historia")) story();
            else if (ONLY.equals("ligacoes")) links();
            else if (ONLY.equals("livro")) book();
            else if (ONLY.equals("reparo")) repair();
            else if (ONLY.equals("criativo")) creative();
            else if (ONLY.equals("bancada")) bench();
            else if (ONLY.equals("bancada_novas")) {
                factory();
                newMachines();
            }
            else if (ONLY.equals("bancada_vitrine")) showcase();
            else if (ONLY.equals("bancada_etapa1")) closeups("engineering_workbench", "cnc_lathe", "arc_cutter", "induction_furnace", "resonant_hammer", "conveyor", "mechanical_arm", "mechanical_saw", "mechanical_drill", "mechanical_harvester", "atomized_engine", "peltier_generator", "piezo_generator", "wind_turbine", "item_drum");
            else if (ONLY.equals("bancada_poder")) aiPowers();
            else if (ONLY.equals("bancada_robos")) workers();
            else if (ONLY.equals("bancada_etapa5a")) closeups("laser_quarry", "matter_synthesizer", "acid_recycler", "cryo_plant", "leaching_vat", "drone_dock", "transport_pad", "item_drum_large", "creative_source", "energy_cube_t1", "energy_cube_t2", "energy_cube_t3", "energy_cube_t4", "fluid_tank");
            else if (ONLY.equals("bancada_etapa5c")) {
                closeups("drone_dock");
                plants();
                SHOTS.removeIf(s -> !s.name.startsWith("perto_") && !s.name.equals("limpa") && !s.name.startsWith("multi_accelerator"));
            }
            else if (ONLY.equals("bancada_etapa5b")) {
                plants();
                SHOTS.removeIf(s -> s.name.startsWith("tela_"));
            }
            else if (ONLY.equals("bancada_etapa4")) bodyShots();
            else if (ONLY.equals("bancada_etapa3")) closeups("ai_terminal", "datacenter_rack", "datacenter_ups", "rack_cooler", "network_router", "infinite_network_core", "uplink_antenna", "security_camera", "pc_case_standard", "pc_case_panoramic", "pc_monitor", "keyboard_and_mouse", "modular_desk", "holo_projector");
            else if (ONLY.equals("bancada_rede")) network();
            else if (ONLY.equals("bancada_estoque")) storage();
            else if (ONLY.equals("bancada_pc")) computer();
            else if (ONLY.equals("bancada_tudo")) everything();
            else if (ONLY.equals("bancada_rapido")) benchQuick();
            else if (ONLY.startsWith("cena_")) scenes(ONLY.substring(5));
            else {
                server(PhotoMode::prepare);
                plan();
            }
            if (!ONLY.isEmpty() && !ONLY.startsWith("bancada") && !ONLY.equals("criativo") && !ONLY.equals("fabrica") && !ONLY.equals("corpo_sala") && !ONLY.equals("robo_skin") && !ONLY.equals("modulos") && !ONLY.equals("ia_corpo") && !ONLY.equals("apice") && !ONLY.equals("historia") && !ONLY.equals("ligacoes") && !ONLY.equals("reparo") && !ONLY.startsWith("cena_")) SHOTS.removeIf(s -> java.util.Arrays.stream(ONLY.split(",")).noneMatch(s.name::contains) && !s.name.equals("montagem") && !s.name.equals("limpa"));
            ModTek.LOGGER.info("[FOTO] {} fotos", SHOTS.size());
        } else if (phase == 2) {
            EACH_TICK.forEach(Runnable::run);
            if (timer == 0) {
                if (index >= SHOTS.size()) {
                    phase = 3;
                    return;
                }
                try {
                    SHOTS.get(index).setup.run();
                } catch (Throwable t) {
                    ModTek.LOGGER.error("[FOTO] " + SHOTS.get(index).name, t);
                }
            }
            if (++timer >= SHOTS.get(index).ticks) grab = true;
        } else if (phase == 3) {
            phase = 4;
            ModTek.LOGGER.info("[FOTO] fim");
            mc.stop();
        }
    }

    private static final String SERVER = System.getProperty("modtek.servidor", "");
    private static int visits;

    /** Entra no servidor de teste, tira uma foto a cada 10 s, volta se cair e fecha quando o servidor acaba. */
    private static void visit(Minecraft mc) {
        if (mc.level == null) {
            timer++;
            if (mc.screen instanceof net.minecraft.client.gui.screens.ConnectScreen || timer < 60) return;
            timer = 0;
            if (++visits > 6) {
                mc.stop();
                return;
            }
            ModTek.LOGGER.info("[DUPLO] entrando, vez {}", visits);
            net.minecraft.client.gui.screens.ConnectScreen.startConnecting(new TitleScreen(), mc, net.minecraft.client.multiplayer.resolver.ServerAddress.parseString(SERVER),
                    new net.minecraft.client.multiplayer.ServerData("teste", SERVER, false), false);
        } else if (++timer % 200 == 100) {
            if (visits > 2 && index > 0) visits = 2;
            SHOTS.add(new Shot(mc.getUser().getName() + "_" + (index + 1), 0, () -> { }));
            grab = true;
        }
    }

    @SubscribeEvent
    public static void render(TickEvent.RenderTickEvent e) {
        if (!ON || e.phase != TickEvent.Phase.END) return;
        frames++;
        if (com.modtek.ai.bench.client.BenchPilot.snap != null) {
            File at = new File(mc().gameDirectory, "fotos");
            at.mkdirs();
            try (NativeImage img = Screenshot.takeScreenshot(mc().getMainRenderTarget())) {
                img.writeToFile(new File(at, com.modtek.ai.bench.client.BenchPilot.snap + ".png"));
            } catch (Exception ex) {
                ModTek.LOGGER.error("[FOTO] nao gravou", ex);
            }
            com.modtek.ai.bench.client.BenchPilot.snap = null;
        }
        if (!grab) return;
        grab = false;
        String name = SHOTS.get(index).name;
        if (name.startsWith("fps_")) {
            double fps = frames * 1e9 / (System.nanoTime() - fpsStart);
            ModTek.LOGGER.info("[FOTO] FPS {} = {}", name, Math.round(fps));
        }
        File dir = new File(mc().gameDirectory, "fotos");
        dir.mkdirs();
        try (NativeImage img = Screenshot.takeScreenshot(mc().getMainRenderTarget())) {
            img.writeToFile(new File(dir, name + ".png"));
        } catch (Exception ex) {
            ModTek.LOGGER.error("[FOTO] nao gravou " + name, ex);
        }
        index++;
        timer = 0;
    }

    // ------------------------------------------------------------------ sala do corpo: cirurgia, criogenia, cabine de skin
    /** Uma skin inventada aqui (camisa vermelha, calca azul, mochila), para nao usar a de ninguem. */
    private static void drawSkin(File to) {
        try (NativeImage im = new NativeImage(64, 64, true)) {
            int[][] r = {{0, 0, 32, 16, 0xFF7FB4E0}, {8, 8, 16, 16, 0xFF9CC8F0}, {0, 0, 32, 8, 0xFF1E3A6E}, {8, 8, 16, 10, 0xFF1E3A6E}, {9, 12, 11, 13, 0xFFFFFFFF}, {13, 12, 15, 13, 0xFFFFFFFF}, {10, 12, 11, 13, 0xFF402010}, {13, 12, 14, 13, 0xFF402010},
                    {16, 16, 40, 32, 0xFF2B2BC8}, {20, 20, 28, 32, 0xFF3C3CE6}, {23, 20, 25, 32, 0xFFF0F0F0}, {40, 16, 56, 32, 0xFF2B2BC8}, {40, 28, 56, 32, 0xFF9CC8F0}, {32, 48, 48, 64, 0xFF2B2BC8}, {32, 60, 48, 64, 0xFF9CC8F0},
                    {0, 16, 16, 32, 0xFF8A4A20}, {0, 29, 16, 32, 0xFF202020}, {16, 48, 32, 64, 0xFF8A4A20}, {16, 61, 32, 64, 0xFF202020}, {32, 0, 64, 6, 0xFF2FB0F0}, {40, 8, 48, 10, 0xFF2FB0F0}};
            for (int[] b : r) for (int y = b[1]; y < b[3]; y++) for (int x = b[0]; x < b[2]; x++) im.setPixelRGBA(x, y, b[4]);
            to.getParentFile().mkdirs();
            im.writeToFile(to);
        } catch (java.io.IOException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Fotos de uma cena ao longo do tempo: a primeira espera inclui o comeco dela. */
    private static void film(String name, Runnable start, int... ages) {
        for (int i = 0; i < ages.length; i++) {
            int k = i;
            SHOTS.add(new Shot("cena_" + name + "_" + (i + 1), i == 0 ? ages[0] : ages[i] - ages[i - 1], () -> { if (k == 0) start.run(); }));
        }
        SHOTS.add(new Shot("limpa", 90, () -> {}));
    }

    private static Object field(Object o, String name, Object set) throws ReflectiveOperationException {
        var f = o.getClass().getDeclaredField(name);
        f.setAccessible(true);
        if (set != null) f.set(o, set);
        return f.get(o);
    }

    /** Cutscenes de cirurgia: -Pso=cena_mesa, cena_cabine ou cena_implante. */
    private static void scenes(String which) {
        BlockPos o = new BlockPos(0, Y, 0), table = o.offset(6, 0, 1), cryo = o.offset(-3, 0, 2), ctrl = o.offset(0, 0, -8);
        com.modtek.surgery.AdvancedSurgeryStationBlockEntity[] be = {null};
        SHOTS.add(new Shot("limpa", 100, () -> server(p -> {
            ServerLevel l = p.serverLevel();
            l.setDayTime(3500);
            mc().options.hideGui = false;
            for (BlockPos q : BlockPos.betweenClosed(o.offset(-12, -1, -14), o.offset(14, -1, 8))) l.setBlock(q, Blocks.SMOOTH_QUARTZ.defaultBlockState(), 2);
            for (BlockPos q : BlockPos.betweenClosed(o.offset(-12, 0, 6), o.offset(14, 5, 6))) l.setBlock(q, Blocks.LIGHT_GRAY_CONCRETE.defaultBlockState(), 2);
            for (BlockPos q : BlockPos.betweenClosed(o.offset(-12, 5, -6), o.offset(14, 5, 6))) l.setBlock(q, (q.getX() + q.getZ()) % 4 == 0 ? Blocks.SEA_LANTERN.defaultBlockState() : Blocks.WHITE_CONCRETE.defaultBlockState(), 2);
            if (which.equals("cabine")) place(p, o, ModItems.ANDROID_SKIN_STATION.get());
            place(p, table, ModItems.ADVANCED_SURGERY_STATION.get());
            place(p, cryo, ModItems.CRYO_CHAMBER.get());
            be[0] = (com.modtek.surgery.AdvancedSurgeryStationBlockEntity) l.getBlockEntity(table);
            if (which.startsWith("implante")) {
                l.setBlock(ctrl, ModBlocks.SURGICAL_CHAMBER.get().defaultBlockState().setValue(com.modtek.surgery.SurgicalChamberBlock.FACING, Direction.NORTH), 3);
                com.modtek.surgery.SurgicalStructure.forEach(ctrl, Direction.NORTH, (q, b) -> { if (b != null) l.setBlock(q, b.defaultBlockState(), 3); });
            }
            p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            p.connection.teleport(o.getX() + 5.5, o.getY(), o.getZ() - 2.5, 0, 0);
            p.getAbilities().flying = false;
            p.onUpdateAbilities();
        })));
        java.util.function.BiConsumer<BlockPos, Boolean> click = (q, shift) -> server(p -> {
            p.setShiftKeyDown(shift);
            p.serverLevel().getBlockState(q).use(p.serverLevel(), p, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(q), Direction.UP, q, false));
            p.setShiftKeyDown(false);
        });
        if (which.equals("mesa")) {
            film("ida", () -> server(p -> { be[0].loadChassis(null); be[0].startTransfer(p.getUUID()); }), 20, 50, 78, 105, 117, 132, 155, 172, 188, 210);
            film("volta", () -> click.accept(table, true), 18, 42, 68, 94, 112, 130, 148, 172);
            film("gelo", () -> server(p -> {
                com.modtek.surgery.PlayerBodyState.enterBody(p, null);
                p.connection.teleport(cryo.getX() + .5, cryo.getY(), cryo.getZ() - 2, 0, 0);
                click.accept(cryo, false);
            }), 20, 55, 80, 100);
            film("degelo", () -> click.accept(cryo, true), 15, 42, 65, 92, 114, 130, 148, 172);
        } else if (which.equals("cabine")) {
            film("cabine", () -> server(p -> {
                var s = (com.modtek.robotics.AndroidSkinStationBlockEntity) p.serverLevel().getBlockEntity(o.south());
                s.deploy(p, new ItemStack(ModItems.ANDROID_CHASSIS.get()));
                be[0].startTransfer(p.getUUID(), s.body());
            }), 20, 50, 78, 88, 110, 132, 155, 178, 205);
        } else {
            for (var t : com.modtek.surgery.ImplantType.values()) {
                if (which.equals("implante2") && !java.util.Set.of("EXO_SERVO", "THERMAL_CORE", "KINETIC_SHIELD", "ECHO").contains(t.name())) continue;
                film("implante_" + t.id, () -> server(p -> {
                    try {
                        var c = (com.modtek.surgery.SurgicalChamberBlockEntity) p.serverLevel().getBlockEntity(ctrl);
                        c.getCapability(ForgeCapabilities.ENERGY).ifPresent(e -> { for (int k = 0; k < 40; k++) e.receiveEnergy(100_000, false); });
                        field(c, "patient", p.getUUID());
                        field(c, "target", t);
                        field(c, "precision", 1f);
                        var m = c.getClass().getDeclaredMethod("setStage", int.class, int.class);
                        m.setAccessible(true);
                        m.invoke(c, 1, 60);
                        p.connection.teleport(c.patientCell().getX() + .5, c.patientCell().getY(), c.patientCell().getZ() + .5, 180, 0);
                        com.modtek.surgery.SurgeryScene.show(p, "implant", c.patientCell(), new Vec3(0, 0, -1), t.ordinal(), 600);
                    } catch (ReflectiveOperationException x) {
                        throw new IllegalStateException(x);
                    }
                }), t.ordinal() == 0 ? new int[]{30, 88, 130, 170, 210, 250, 290, 312, 330, 355} : new int[]{118, 100 + 150, 100 + t.ticks + 55});
            }
        }
    }

    /** -Pso=ligacoes: os cabos que aparecem sozinhos entre blocos que trabalham juntos. */
    private static void links() {
        BlockPos o = new BlockPos(0, Y, 0);
        SHOTS.add(new Shot("limpa", 60, () -> server(p -> {
            ServerLevel l = p.serverLevel();
            l.setDayTime(3500);
            for (BlockPos q : BlockPos.betweenClosed(o.offset(-9, -1, -9), o.offset(9, -1, 8))) l.setBlock(q, Blocks.SMOOTH_QUARTZ.defaultBlockState(), 2);
            for (int x = -1; x <= 1; x++) for (int z = 0; z <= 1; z++) l.setBlock(o.offset(x, 0, z), Blocks.SPRUCE_PLANKS.defaultBlockState(), 2);
            place(p, o.offset(0, 1, 1), com.modtek.core.ModItems.PC_MONITOR.get());
            place(p, o.offset(-1, 1, 1), com.modtek.core.ModItems.PC_CASE_PANORAMIC.get());
        })));
        Vec3 desk = Vec3.atBottomCenterOf(o).add(0, 1.25, .3);
        SHOTS.add(new Shot("liga_antes", 30, () -> camera(desk, 2.6, 20, 1.3)));
        SHOTS.add(new Shot("liga_crescendo", 14, () -> server(p -> place(p, o.offset(0, 1, 0), com.modtek.core.ModItems.KEYBOARD_AND_MOUSE.get()))));
        SHOTS.add(new Shot("liga_mesa", 30, () -> camera(desk, 2.6, 20, 1.3)));
        SHOTS.add(new Shot("liga_mesa_perto", 10, () -> camera(desk.add(0, 0, .2), 1.3, -15, .8)));
        SHOTS.add(new Shot("liga_mesa_tras", 10, () -> camera(desk.add(-.5, 0, .5), 2.4, 165, 1.2)));
        SHOTS.add(new Shot("liga_mesa_noite", 20, () -> { server(p -> {
            p.serverLevel().setDayTime(18000);
            var m = p.serverLevel().getBlockState(o.offset(0, 1, 1));
            p.serverLevel().setBlock(o.offset(0, 1, 1), m.setValue(com.modtek.datacenter.PcMonitorBlock.ACTIVE, true), 2);
        }); camera(desk, 2.6, 20, 1.3); }));
        SHOTS.add(new Shot("limpa", 20, () -> server(p -> {
            ServerLevel l = p.serverLevel();
            l.setDayTime(3500);
            for (BlockPos q : BlockPos.betweenClosed(o.offset(-3, 0, -3), o.offset(3, 3, 3))) l.setBlock(q, Blocks.AIR.defaultBlockState(), 2);
            // teclado de lado, e gabinete no chao ao lado da mesa
            for (int x = 2; x <= 4; x++) l.setBlock(o.offset(x, 0, 0), Blocks.SPRUCE_PLANKS.defaultBlockState(), 2);
            place(p, o.offset(3, 1, 0), com.modtek.core.ModItems.PC_MONITOR.get());
            place(p, o.offset(2, 1, 0), com.modtek.core.ModItems.KEYBOARD_AND_MOUSE.get());
            place(p, o.offset(5, 0, 0), com.modtek.core.ModItems.PC_CASE_STANDARD.get());
            // fileira de data center
            place(p, o.offset(-1, 0, 0), com.modtek.core.ModItems.DATACENTER_UPS.get());
            for (int x = -2; x >= -3; x--) for (int y = 0; y < 2; y++) place(p, o.offset(x, y, 0), com.modtek.core.ModItems.DATACENTER_RACK.get());
            place(p, o.offset(-4, 0, 0), com.modtek.core.ModItems.RACK_COOLER.get());
            place(p, o.offset(-5, 0, 0), com.modtek.core.ModItems.AI_TERMINAL.get());
            place(p, o.offset(-6, 0, 0), com.modtek.core.ModItems.NETWORK_ROUTER.get());
        })));
        Vec3 row = Vec3.atBottomCenterOf(o).add(-3, .8, 0);
        SHOTS.add(new Shot("liga_lado", 30, () -> camera(Vec3.atBottomCenterOf(o).add(3.4, .9, 0), 3, 15, 1.6)));
        SHOTS.add(new Shot("liga_racks", 20, () -> camera(row, 5, 15, 2)));
        SHOTS.add(new Shot("liga_racks_tras", 10, () -> camera(row, 4.6, 165, 1.6)));
        SHOTS.add(new Shot("limpa", 20, () -> server(p -> {
            ServerLevel l = p.serverLevel();
            for (BlockPos q : BlockPos.betweenClosed(o.offset(-7, 0, -3), o.offset(7, 3, 3))) l.setBlock(q, Blocks.AIR.defaultBlockState(), 2);
            place(p, o.offset(4, 0, 0), com.modtek.core.ModItems.LEACHING_VAT.get());
            place(p, o.offset(3, 0, 0), com.modtek.core.ModItems.ACID_RECYCLER.get());
            place(p, o.offset(1, 0, 0), com.modtek.core.ModItems.DRONE_DOCK.get());
            place(p, o, Items.CHEST);
            place(p, o.offset(-2, 0, 0), com.modtek.core.ModItems.ENERGY_CUBE_T1.get());
            l.setBlock(o.offset(-2, 0, 0), l.getBlockState(o.offset(-2, 0, 0)).setValue(com.modtek.core.energy.EnergyCubeBlock.FACING, Direction.WEST), 2);
            place(p, o.offset(-3, 0, 0), com.modtek.core.ModItems.ARC_CUTTER.get());
        })));
        SHOTS.add(new Shot("liga_maquinas", 30, () -> camera(Vec3.atBottomCenterOf(o).add(.5, .6, 0), 5.4, 10, 2.4)));
        SHOTS.add(new Shot("liga_maquinas_perto", 10, () -> camera(Vec3.atBottomCenterOf(o).add(3.5, .9, 0), 2.4, -20, 1.2)));
        SHOTS.add(new Shot("liga_energia_noite", 30, () -> { server(p -> {
            p.serverLevel().setDayTime(18000);
            p.serverLevel().getBlockEntity(o.offset(-2, 0, 0)).getCapability(net.minecraftforge.common.capabilities.ForgeCapabilities.ENERGY, Direction.UP).ifPresent(e -> { for (int i = 0; i < 40; i++) e.receiveEnergy(16000, false); });
        }); camera(Vec3.atBottomCenterOf(o).add(-2.5, .9, 0), 2.6, -20, 1.2); }));
    }

    /** -Pso=reparo: a barra de metal nova, o tanque, a aba Reparo e o filme do conserto. */
    /** Caderno do Diario, objetivo na tela, icones do que falta e o editor de sites (-Pso=livro). */
    private static void book() {
        BlockPos o = new BlockPos(0, Y, 0);
        java.util.function.BiConsumer<Integer, Integer> tap = (x, y) -> {
            var s = mc().screen;
            boolean diary = s instanceof com.modtek.core.diary.client.DiaryScreen;
            int w = diary ? 312 : ((net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?>) s).getXSize(), h = diary ? 214 : ((net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?>) s).getYSize();
            s.mouseClicked((s.width - w) / 2 + x, (s.height - h) / 2 + y, 0);
        };
        Consumer<String[]> did = events -> server(p -> { for (String e : events) com.modtek.core.diary.Diary.event(p, e); });
        SHOTS.add(new Shot("limpa", 40, () -> server(p -> {
            ServerLevel l = p.serverLevel();
            l.setDayTime(3500);
            floor(l, o, 7);
            p.setGameMode(GameType.SURVIVAL);
            p.getPersistentData().remove(net.minecraft.world.entity.player.Player.PERSISTED_NBT_TAG);
            p.getInventory().clearContent();
            p.getInventory().add(new ItemStack(Items.WATER_BUCKET));
            p.connection.teleport(o.getX() + .5, o.getY(), o.getZ() - 3.5, 0, 12);
            net.minecraft.world.level.block.Block[] row = {com.modtek.core.ModBlocks.INDUCTION_FURNACE.get(), com.modtek.core.ModBlocks.CNC_LATHE.get(), com.modtek.core.ModBlocks.ARC_CUTTER.get()};
            for (int i = 0; i < 3; i++) l.setBlockAndUpdate(o.offset(2 - i * 2, 0, 1), row[i].defaultBlockState());
            var f = (com.modtek.machines.furnace.InductionFurnaceBlockEntity) l.getBlockEntity(o.offset(2, 0, 1));
            f.getCapability(net.minecraftforge.common.capabilities.ForgeCapabilities.ITEM_HANDLER).ifPresent(h -> {
                ItemStack a = new ItemStack(Items.COPPER_INGOT, 4), b = new ItemStack(ModItems.ZINC_INGOT.get(), 4);
                for (int k = 0; k < h.getSlots(); k++) { a = h.insertItem(k, a, false); b = h.insertItem(k, b, false); }
            });
            var t = (com.modtek.machines.shaping.ShapingMachineBlockEntity) l.getBlockEntity(o.offset(0, 0, 1));
            t.items().setStackInSlot(com.modtek.machines.shaping.ShapingMachineBlockEntity.IN, new ItemStack(Items.IRON_INGOT, 8));
            t.items().setStackInSlot(com.modtek.machines.shaping.ShapingMachineBlockEntity.TOOL, new ItemStack(ModItems.LATHE_BIT_STEEL.get()));
            ((com.modtek.machines.shaping.ShapingMachineBlockEntity) l.getBlockEntity(o.offset(-2, 0, 1))).items().setStackInSlot(com.modtek.machines.shaping.ShapingMachineBlockEntity.IN, new ItemStack(Items.IRON_INGOT, 8));
            net.minecraftforge.event.ForgeEventFactory.firePlayerCraftingEvent(p, new ItemStack(ModItems.ENGINEER_DIARY.get()), new net.minecraft.world.SimpleContainer(1));
        })));
        SHOTS.add(new Shot("livro_mundo", 40, () -> { mc().setScreen(null); mc().options.hideGui = false; }));
        SHOTS.add(new Shot("livro_inicio", 15, () -> server(p -> com.modtek.core.diary.Diary.send(p, null, true))));
        SHOTS.add(new Shot("limpa", 2, () -> mc().setScreen(null)));
        SHOTS.add(new Shot("livro_aviso", 12, () -> did.accept(new String[]{"generate"})));
        SHOTS.add(new Shot("livro_carimbo", 15, () -> server(p -> com.modtek.core.diary.Diary.send(p, null, true))));
        SHOTS.add(new Shot("livro_pago", 15, () -> tap.accept(8 + 100, 20 + 88)));
        SHOTS.add(new Shot("livro_receita", 60, () -> tap.accept(8 + 14, 20 + 130)));
        for (var s : com.modtek.core.diary.Diary.Step.values()) SHOTS.add(new Shot("livro_p" + (s.ordinal() + 10) + "_" + s.name().toLowerCase(), 8, () -> server(p -> {
            for (var k : com.modtek.core.diary.Diary.Step.values()) if (k.ordinal() < s.ordinal()) com.modtek.core.diary.Diary.event(p, k.event);
            for (var k : com.modtek.core.diary.Diary.Step.values()) com.modtek.core.diary.Diary.claim(p, k);
            com.modtek.core.diary.Diary.send(p, null, true);
        })));
        BlockPos term = o.offset(0, 0, -6);
        SHOTS.add(new Shot("limpa", 20, () -> { mc().setScreen(null); server(p -> p.serverLevel().setBlockAndUpdate(term, com.modtek.core.ModBlocks.AI_TERMINAL.get().defaultBlockState())); }));
        SHOTS.add(new Shot("livro_site_cluster", 20, () -> open(term)));
        SHOTS.add(new Shot("livro_site_simples", 10, () -> tap.accept(120, 24)));
        SHOTS.add(new Shot("livro_site_simples2", 10, () -> { tap.accept(30, 80); tap.accept(44 + 33 * 6 + 5, 160); }));
        SHOTS.add(new Shot("livro_site_avancado", 10, () -> tap.accept(30, 196)));
        SHOTS.add(new Shot("livro_site_blocos", 10, () -> tap.accept(100, 42)));
        SHOTS.add(new Shot("livro_site_mural", 10, () -> tap.accept(156 + 3 * 38 + 8, 120)));
        SHOTS.add(new Shot("limpa", 5, () -> tap.accept(30, 196)));
        SHOTS.add(new Shot("livro_site_publica", 30, () -> { tap.accept(200, 196); tap.accept(200, 196); }));
        SHOTS.add(new Shot("livro_site_publica2", 90, () -> tap.accept(200, 196)));
        SHOTS.add(new Shot("limpa", 5, () -> server(p -> {
            var be = (com.modtek.ai.AiTerminalBlockEntity) p.serverLevel().getBlockEntity(term);
            ModTek.LOGGER.info("[FOTO] site no servidor: no ar={} endereco={} cor={}", be.published(), be.site().domain(), Integer.toHexString(be.site().primaryColor()));
        })));
        // o caminho inteiro: ligar a IA, trocar a cor, publicar e abrir digitando o endereco no PC
        SHOTS.add(new Shot("limpa", 40, () -> { mc().player.closeContainer(); server(p -> {
            ServerLevel l = p.serverLevel();
            com.modtek.gametest.DiversaoTests.siteBase(l, term);
            var tag = l.getBlockEntity(term).saveWithoutMetadata();
            tag.putInt("Trained", 1);
            l.getBlockEntity(term).load(tag);
        }); }));
        SHOTS.add(new Shot("limpa", 20, () -> open(term)));
        SHOTS.add(new Shot("livro_site_ligada", 50, () -> mc().gameMode.handleInventoryButtonClick(mc().player.containerMenu.containerId, 0)));
        SHOTS.add(new Shot("limpa", 10, () -> tap.accept(120, 24)));
        SHOTS.add(new Shot("livro_site_online", 30, () -> { tap.accept(44 + 33 + 5, 160); tap.accept(200, 196); }));
        SHOTS.add(new Shot("limpa", 30, () -> { mc().player.closeContainer(); server(p -> com.modtek.gametest.DiversaoTests.siteEnergy(p.serverLevel(), term)); }));
        SHOTS.add(new Shot("livro_site_pc_inicio", 40, () -> open(term.above().east(3))));
        SHOTS.add(new Shot("livro_site_pc_aberto", 30, () -> {
            var s = mc().screen;
            for (var c : s.children()) if (c instanceof net.minecraft.client.gui.components.EditBox b && b.isVisible() && b.getValue().startsWith("tek://")) {
                s.mouseClicked(b.getX() + 3, b.getY() + 3, 0);
                b.setValue(((com.modtek.ai.AiTerminalBlockEntity) mc().level.getBlockEntity(term)).site().domain());
                s.keyPressed(257, 0, 0);
                return;
            }
            ModTek.LOGGER.error("[FOTO] sem barra de endereco em {}", s);
        }));
        for (int t = 0; t < 3; t++) {
            int tpl = t;
            SHOTS.add(new Shot("limpa", 6, () -> {
                var buf = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
                buf.writeBlockPos(term);
                var s = new com.modtek.datacenter.client.PcMonitorScreen(new com.modtek.datacenter.PcMonitorMenu(0, mc().player.getInventory(), buf), mc().player.getInventory(), Component.translatable("gui.modtek.os.title"));
                mc().setScreen(s);
            }));
            SHOTS.add(new Shot("livro_site_real" + tpl, 6, () -> SITE = com.modtek.ai.AiSiteDesign.defaultFor("Minha IA").withTemplate(tpl)));
        }
        SHOTS.add(new Shot("limpa", 2, () -> { SITE = null; mc().setScreen(null); }));
    }

    /** Site desenhado por cima da tela, no tamanho em que o Navegador do PC mostra. */
    private static com.modtek.ai.AiSiteDesign SITE;

    @SubscribeEvent
    public static void site(net.minecraftforge.client.event.ScreenEvent.Render.Post e) {
        if (!ON || SITE == null) return;
        int x = (e.getScreen().width - 260) / 2, y = (e.getScreen().height - 134) / 2;
        com.modtek.ai.client.AiSiteRenderer.render(e.getGuiGraphics(), mc().font, SITE, com.modtek.ai.client.AiSiteRenderer.LiveData.preview(3, 2, 2, 512, 512, 20_000, 40), x, y, 260, 134, 40, 0, null, -1, -1);
    }

    private static void repair() {
        BlockPos o = new BlockPos(0, Y, 0);
        Vec3 mid = Vec3.atBottomCenterOf(o).add(0, 1.3, 0);
        java.util.function.BiConsumer<ServerPlayer, String> dress = (p, alloy) -> {
            Item[] set = {com.modtek.sovereign.registry.ModItems.SOVEREIGN_HOOD.get(), com.modtek.sovereign.registry.ModItems.SOVEREIGN_CHESTPLATE.get(), com.modtek.sovereign.registry.ModItems.SOVEREIGN_LEGGINGS.get(), com.modtek.sovereign.registry.ModItems.SOVEREIGN_BOOTS.get()};
            net.minecraft.world.entity.EquipmentSlot[] at = {net.minecraft.world.entity.EquipmentSlot.HEAD, net.minecraft.world.entity.EquipmentSlot.CHEST, net.minecraft.world.entity.EquipmentSlot.LEGS, net.minecraft.world.entity.EquipmentSlot.FEET};
            for (int i = 0; i < 4; i++) {
                ItemStack s = new ItemStack(set[i]);
                s.getOrCreateTag().putString("ForgedMetal", alloy);
                s.setDamageValue(s.getMaxDamage() * (i * 28 + 5) / 100);
                if (i == 1) com.modtek.sovereign.energy.MetalReserve.set(s, 620);
                p.setItemSlot(at[i], s);
            }
        };
        SHOTS.add(new Shot("limpa", 60, () -> server(p -> {
            ServerLevel l = p.serverLevel();
            l.setDayTime(3500);
            for (BlockPos q : BlockPos.betweenClosed(o.offset(-9, -1, -9), o.offset(9, -1, 8))) l.setBlock(q, Blocks.SMOOTH_QUARTZ.defaultBlockState(), 2);
            place(p, o.offset(0, 0, -1), com.modtek.core.ModItems.ANDROID_SKIN_STATION.get());
            dress.accept(p, "gold");
        })));
        SHOTS.add(new Shot("reparo_vazio", 30, () -> camera(mid, 4.8, 25, 1)));
        SHOTS.add(new Shot("reparo_tanque", 60, () -> { server(p -> {
            if (p.serverLevel().getBlockEntity(o) instanceof com.modtek.robotics.AndroidSkinStationBlockEntity be) for (int i = 0; i < 3; i++) be.insert(p, new ItemStack(Items.GOLD_BLOCK));
        }); camera(mid.add(-1, -.4, -1), 2.2, 10, .6); }));
        for (String alloy : new String[]{"gold", "netherite", "tarnio", "none"})
            SHOTS.add(new Shot("barra_" + alloy, 30, () -> { server(p -> dress.accept(p, alloy)); camera(mid, 4.8, 25, 1); mc().options.hideGui = false; }));
        SHOTS.add(new Shot("barra_baixa", 30, () -> { server(p -> com.modtek.sovereign.energy.MetalReserve.set(p.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST), 140)); mc().options.hideGui = false; }));
        SHOTS.add(new Shot("reparo_tela", 30, () -> { server(p -> dress.accept(p, "gold")); if (mc().level.getBlockEntity(o) instanceof com.modtek.robotics.AndroidSkinStationBlockEntity be) {
            com.modtek.robotics.client.AndroidSkinScreen.open(be);
            if (mc().screen instanceof com.modtek.robotics.client.AndroidSkinScreen s) s.onMetal();
        } }));
        SHOTS.add(new Shot("funil_vazio", 20, () -> { server(p -> {
            if (p.serverLevel().getBlockEntity(o) instanceof com.modtek.robotics.AndroidSkinStationBlockEntity be) be.drain();
            p.getInventory().setItem(10, new ItemStack(Items.GOLD_INGOT, 23));
            p.getInventory().setItem(11, new ItemStack(Items.IRON_INGOT, 40));
            p.getInventory().setItem(12, new ItemStack(Items.NETHERITE_INGOT, 2));
        }); }));
        SHOTS.add(new Shot("funil_caindo", 14, () -> { if (mc().screen instanceof com.modtek.robotics.client.AndroidSkinScreen s) s.demo(); }));
        SHOTS.add(new Shot("funil_derrete", 5, () -> {}));
        SHOTS.add(new Shot("funil_derrete2", 7, () -> {}));
        SHOTS.add(new Shot("funil_cheio", 50, () -> {}));
        SHOTS.add(new Shot("reparo_filme1", 26, () -> { mc().setScreen(null); server(p -> { if (p.serverLevel().getBlockEntity(o) instanceof com.modtek.robotics.AndroidSkinStationBlockEntity be) ModTek.LOGGER.info("[FOTO] reparo: {}", be.startRepair(p)); }); }));
        for (int i = 2; i <= 6; i++) SHOTS.add(new Shot("reparo_filme" + i, 14, () -> {}));
        SHOTS.add(new Shot("reparo_fim", 50, () -> mc().options.hideGui = false));
    }

    /** -Pso=apice: as duas camadas perdendo metal, as duas formas, o enxame, as abas Formas e Metas e o filme da reserva. */
    private static void apex() {
        BlockPos o = new BlockPos(0, Y, 0);
        Vec3 mid = Vec3.atBottomCenterOf(o).add(0, 1.1, -3);
        String[] skin = {""};
        SHOTS.add(new Shot("limpa", 80, () -> server(p -> {
            ServerLevel l = p.serverLevel();
            l.setDayTime(3500);
            for (BlockPos q : BlockPos.betweenClosed(o.offset(-16, -1, -16), o.offset(16, -1, 16))) l.setBlock(q, Blocks.SMOOTH_QUARTZ.defaultBlockState(), 2);
            try (var in = mc().getResourceManager().open(new net.minecraft.resources.ResourceLocation("textures/entity/player/wide/steve.png"))) {
                java.nio.file.Path f = com.modtek.robotics.client.BodySkins.folder().resolve("steve.png");
                java.nio.file.Files.createDirectories(f.getParent());
                java.nio.file.Files.write(f, in.readAllBytes());
                skin[0] = com.modtek.robotics.BodySkinStore.put(p.server, com.modtek.robotics.client.BodySkins.read(f, null).rgba(), false);
            } catch (java.io.IOException e) { throw new IllegalStateException(e); }
            for (int i = 0; i < 6; i++) {
                var b = apexBody(p, "C" + i, skin[0]);
                b.addMetal(i == 5 ? 0 : -i * 240);
                if (i == 5) {
                    com.modtek.surgery.BodyArmor.chestOf(b.parts()).getOrCreateTag().putBoolean("SkinOff", true);
                    b.setParts(b.parts());
                }
                b.setNoAi(true);
                b.moveTo(o.getX() + 4.25 - i * 1.5, Y, o.getZ() - 2.5, 180, 0);
                b.setYBodyRot(180);
                b.setYHeadRot(180);
                l.addFreshEntity(b);
            }
        })));
        SHOTS.add(new Shot("camadas", 30, () -> camera(mid, 6.2, 0, .5)));
        SHOTS.add(new Shot("limpa", 40, () -> server(p -> {
            for (var b : p.serverLevel().getEntitiesOfClass(com.modtek.robotics.AiAndroidEntity.class, new net.minecraft.world.phys.AABB(o).inflate(16))) b.discard();
            p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
            p.connection.teleport(o.getX() + .5, Y, o.getZ() - 4.5, 0, 5);
            com.modtek.surgery.BodyUnit.enter(p, apexBody(p, "Aurora", skin[0]));
            for (int i = 0; i < 4; i++) {
                var b = apexBody(p, "Eco " + (i + 1), skin[0]);
                b.moveTo(o.getX() - 3.5 + i * 2.4, Y, o.getZ() - 8.5, 0, 0);
                p.serverLevel().addFreshEntity(b);
            }
            place(p, o.offset(6, 0, 8), com.modtek.core.ModItems.AI_TERMINAL.get());
            p.connection.teleport(o.getX() + .5, Y, o.getZ() - 4.5, 0, 5);
        })));
        SHOTS.add(new Shot("enxame", 70, () -> { mc().options.setCameraType(CameraType.THIRD_PERSON_FRONT); mc().options.hideGui = false; server(p -> com.modtek.surgery.Swarm.call(p)); }));
        SHOTS.add(new Shot("limpa", 20, () -> server(p -> { com.modtek.surgery.Reserve.toggle(p); com.modtek.surgery.client.BodyAiScreen.send("open", ""); })));
        SHOTS.add(new Shot("painel_formas", 30, () -> { if (mc().screen instanceof com.modtek.surgery.client.BodyAiScreen s) s.show(3); }));
        SHOTS.add(new Shot("painel_metas_vazio", 30, () -> { server(p -> apexNet(p, o)); if (mc().screen instanceof com.modtek.surgery.client.BodyAiScreen s) s.show(4); }));
        SHOTS.add(new Shot("painel_metas", 20, () -> server(p -> {
            for (BlockPos q : BlockPos.betweenClosed(o.offset(2, -1, 3), o.offset(12, 3, 14))) if (p.level().getBlockEntity(q) instanceof com.modtek.ai.AiTerminalBlockEntity t) {
                t.setGoal(new com.modtek.ai.AiGoals.Ask(com.modtek.ai.AiGoals.Type.POWER, 10_000, ""), p);
                var d = com.modtek.ai.AiMemorySavedData.get(p.server);
                com.modtek.ai.AiPast.built(d, t.networkName(), "modtek:wind_turbine", 1);
                com.modtek.ai.AiPast.built(d, t.networkName(), "modtek:supercritical_controller", 4);
                com.modtek.ai.AiPast.accident(d, t.networkName(), "heat", 5);
                for (int i = 0; i < 6; i++) com.modtek.ai.AiPast.habit(d, t.networkName(), com.modtek.ai.AiAssistant.Effect.STOP_ONE, 6);
                var view = com.modtek.surgery.BodyMind.view(p);                                     // a cena nao tem data center: a foto mostra a tela de uma v4
                var plan = new net.minecraft.nbt.CompoundTag();
                plan.putInt("Version", 4);
                var goal = t.goal().save();
                goal.getList("Steps", 10).getCompound(0).putBoolean("Done", true);
                plan.put("Goal", goal);
                var soon = new net.minecraft.nbt.ListTag();
                for (var s : new com.modtek.ai.AiForecast.Soon[]{new com.modtek.ai.AiForecast.Soon("a", net.minecraft.network.chat.Component.translatable("block.modtek.electrochem_controller"), "acid", 480),
                        new com.modtek.ai.AiForecast.Soon("b", net.minecraft.network.chat.Component.translatable("block.modtek.wind_turbine"), "grease", 2_900)}) soon.add(net.minecraft.nbt.StringTag.valueOf(net.minecraft.network.chat.Component.Serializer.toJson(s.text())));
                plan.put("Soon", soon);
                var past = new net.minecraft.nbt.ListTag();
                for (var c : com.modtek.ai.AiPast.tell(d.past(t.networkName()), 9)) past.add(net.minecraft.nbt.StringTag.valueOf(net.minecraft.network.chat.Component.Serializer.toJson(c)));
                plan.put("Past", past);
                view.put("Plan", plan);
                mc().execute(() -> EACH_TICK.add(() -> { if (mc().screen instanceof com.modtek.surgery.client.BodyAiScreen) com.modtek.surgery.client.BodyAiScreen.receive(view); }));
            }
        })));
        SHOTS.add(new Shot("mecha", 60, () -> { mc().setScreen(null); server(p -> com.modtek.surgery.BodyForms.use(p, com.modtek.surgery.BodyForms.Form.MECHA)); }));
        SHOTS.add(new Shot("mecha_costas", 20, () -> mc().options.setCameraType(CameraType.THIRD_PERSON_BACK)));
        SHOTS.add(new Shot("mecha_visor", 20, () -> mc().options.setCameraType(CameraType.FIRST_PERSON)));
        SHOTS.add(new Shot("limpa", 30, () -> server(p -> {
            com.modtek.surgery.BodyForms.use(p, null);
            com.modtek.sovereign.energy.MetalReserve.set(com.modtek.surgery.BodyArmor.part(p, net.minecraft.world.entity.EquipmentSlot.CHEST), 1000);
            com.modtek.surgery.RobotBody.setBattery(p, 350_000_000);
            com.modtek.surgery.Swarm.dismiss(p);
        })));
        SHOTS.add(new Shot("singularidade", 60, () -> { mc().options.setCameraType(CameraType.THIRD_PERSON_BACK); server(p -> { com.modtek.surgery.Rig.set(p, com.modtek.surgery.Rig.of(p).mark(com.modtek.surgery.Docking.Mark.COLLIDER)); com.modtek.surgery.BodyForms.use(p, com.modtek.surgery.BodyForms.Form.SINGULARITY); }); }));
        SHOTS.add(new Shot("sem_metal", 50, () -> { mc().options.setCameraType(CameraType.THIRD_PERSON_FRONT); server(p -> com.modtek.surgery.BodyForms.use(p, null)); }));
        SHOTS.add(new Shot("reserva1", 30, () -> server(p -> p.hurt(p.damageSources().magic(), 9999))));
        for (int i = 2; i <= 6; i++) SHOTS.add(new Shot("reserva" + i, 24, () -> {}));
        SHOTS.add(new Shot("reserva_fim", 120, () -> {}));
    }

    /** -Pso=historia: o Prototipo nas 4 fases, o corpo ligado a uma usina, marcas, luz, onda, eco, painel N e os modulos. */
    private static void story() {
        BlockPos o = new BlockPos(0, Y, 0);
        SHOTS.add(new Shot("limpa", 80, () -> server(p -> {
            ServerLevel l = p.serverLevel();
            l.setDayTime(3500);
            for (BlockPos q : BlockPos.betweenClosed(o.offset(-16, -1, -16), o.offset(16, -1, 16))) l.setBlock(q, Blocks.SMOOTH_STONE.defaultBlockState(), 2);
            for (int s = 0; s < 4; s++) {
                BlockPos at = o.offset(3 - s * 2, 0, 0);
                l.setBlock(at, com.modtek.core.ModBlocks.BODY_PROTOTYPE.get().defaultBlockState(), 3);
                var t = new net.minecraft.nbt.CompoundTag();
                t.putInt("Stage", s);
                l.getBlockEntity(at).load(t);
                l.sendBlockUpdated(at, l.getBlockState(at), l.getBlockState(at), 3);
            }
            l.setBlock(o.offset(3, 0, 2), com.modtek.core.ModBlocks.INDUCTION_FURNACE.get().defaultBlockState(), 3);
        })));
        SHOTS.add(new Shot("prototipo", 60, () -> camera(Vec3.atBottomCenterOf(o).add(0, 1, 0), 6, 0, 1)));
        SHOTS.add(new Shot("prototipo_lado", 20, () -> camera(Vec3.atBottomCenterOf(o).add(-2.4, 1, 0), 3.6, 40, .8)));
        SHOTS.add(new Shot("limpa", 40, () -> server(p -> {
            ServerLevel l = p.serverLevel();
            for (BlockPos q : BlockPos.betweenClosed(o.offset(-16, 0, -16), o.offset(16, 6, 16))) l.setBlock(q, Blocks.AIR.defaultBlockState(), 2);
            l.setBlock(o, com.modtek.core.ModBlocks.ARC_REACTOR_CONTROLLER.get().defaultBlockState(), 3);
            p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
            p.connection.teleport(o.getX() + .5, Y, o.getZ() - 2.5, 0, 5);
            com.modtek.surgery.BodyUnit.enter(p, apexBody(p, "Aurora", ""));
            var r = com.modtek.surgery.Rig.of(p);
            for (var m : com.modtek.surgery.Docking.Mark.values()) if (m != com.modtek.surgery.Docking.Mark.FLOW) r = r.mark(m);
            com.modtek.surgery.Rig.set(p, r);
            com.modtek.surgery.PlayerImplants.set(p, com.modtek.surgery.ImplantType.NEURAL_LINK, true);
        })));
        SHOTS.add(new Shot("ligado", 14, () -> { mc().options.setCameraType(CameraType.THIRD_PERSON_BACK); mc().options.hideGui = false; server(p -> com.modtek.surgery.Docking.toggle(p, o)); }));
        SHOTS.add(new Shot("marcas", 40, () -> { mc().options.setCameraType(CameraType.THIRD_PERSON_FRONT); server(p -> com.modtek.surgery.SkinLayer.toggle(p)); }));
        SHOTS.add(new Shot("painel", 40, () -> server(p -> com.modtek.surgery.client.BodyAiScreen.send("open", ""))));
        SHOTS.add(new Shot("limpa", 40, () -> {
            mc().setScreen(null);
            server(p -> {
                place(p, o.offset(6, 0, 6), com.modtek.core.ModItems.ANDROID_SKIN_STATION.get());
                p.connection.teleport(o.getX() + 6.5, Y, o.getZ() + 2.5, 0, 5);
            });
        }));
        for (int i = 0; i < 5; i++) {
            int part = i;
            SHOTS.add(new Shot("modulos" + i, 12, () -> {
                for (BlockPos q : BlockPos.betweenClosed(o.offset(2, -1, 3), o.offset(12, 3, 14)))
                    if (part == 0 && mc().screen == null && mc().level.getBlockEntity(q) instanceof com.modtek.robotics.AndroidSkinStationBlockEntity be) com.modtek.robotics.client.AndroidSkinScreen.open(be);
                if (mc().screen instanceof com.modtek.robotics.client.AndroidSkinScreen s) s.onModules(part);
            }));
        }
    }

    private static void apexNet(ServerPlayer p, BlockPos o) {
        var web = com.modtek.ai.ModNetworkSavedData.get(p.server);
        String dim = p.level().dimension().location().toString();
        for (BlockPos q : BlockPos.betweenClosed(o.offset(2, -1, 3), o.offset(12, 3, 14))) if (p.level().getBlockEntity(q) instanceof com.modtek.ai.AiTerminalBlockEntity) {
            web.put(new com.modtek.ai.ModNetworkSavedData.Entry("Oficina", 4, dim, q.asLong(), true, true, new long[0]));
            web.setOwner(dim, q.asLong(), p.getUUID());
        }
    }

    static com.modtek.robotics.AiAndroidEntity apexBody(ServerPlayer p, String name, String skin) {
        var b = com.modtek.core.ModEntities.AI_ANDROID.get().create(p.serverLevel());
        b.applyIdentity(name, 4, com.modtek.ai.AiPersonality.ANALYST, 0xFF35D6F0, 0xFFAFF4FF, p.getUUID());
        b.setSkinId(skin);
        b.setRig(com.modtek.surgery.Rig.NONE.withAi(4).withCore(3).with(com.modtek.surgery.Rig.Module.PLASMA, 1, true));
        b.setEnergy(350_000_000);
        b.addMetal(1000);
        return b;
    }

    /** -Pso=ia_corpo: falas no visor, as abas do painel do corpo, a mochila e a IA construindo. */
    private static void mind() {
        BlockPos o = new BlockPos(0, Y, 0);
        SHOTS.add(new Shot("limpa", 80, () -> server(p -> {
            ServerLevel l = p.serverLevel();
            l.setDayTime(3500);
            for (BlockPos q : BlockPos.betweenClosed(o.offset(-14, -1, -14), o.offset(14, -1, 14))) l.setBlock(q, Blocks.GRASS_BLOCK.defaultBlockState(), 2);
            place(p, o.offset(4, 0, 6), com.modtek.core.ModItems.AI_TERMINAL.get());
            BlockPos term = null;
            for (BlockPos q : BlockPos.betweenClosed(o.offset(2, -1, 3), o.offset(6, 2, 8))) if (l.getBlockEntity(q) instanceof com.modtek.ai.AiTerminalBlockEntity) term = q.immutable();
            if (term == null) throw new IllegalStateException("sem terminal");
            l.setBlock(term.east(), com.modtek.core.ModBlocks.DRONE_DOCK.get().defaultBlockState(), 3);
            l.setBlock(term.east(2), Blocks.CHEST.defaultBlockState(), 3);
            var chest = (net.minecraft.world.level.block.entity.ChestBlockEntity) l.getBlockEntity(term.east(2));
            Item[] stock = {Items.IRON_INGOT, Items.GOLD_INGOT, Items.REDSTONE, Items.DIAMOND, Items.COAL, Items.OAK_LOG, Items.COPPER_INGOT, Items.BREAD, Items.TORCH, Items.QUARTZ};
            for (int i = 0; i < stock.length; i++) chest.setItem(i, new ItemStack(stock[i], 64 - i * 5));
            l.setBlock(o.offset(-4, 0, 6), com.modtek.core.ModBlocks.PELTIER_GENERATOR.get().defaultBlockState(), 3);
            l.setBlock(o.offset(-6, 0, 6), com.modtek.core.ModBlocks.ARC_REACTOR_CONTROLLER.get().defaultBlockState(), 3);
            if (l.getBlockEntity(term.east()) instanceof com.modtek.robotics.DroneDockBlockEntity d) d.energy().receiveEnergy(100_000, false);
            var web = com.modtek.ai.ModNetworkSavedData.get(p.server);
            String dim = l.dimension().location().toString();
            web.put(new com.modtek.ai.ModNetworkSavedData.Entry("Oficina", 3, dim, term.asLong(), true, true, new long[0]));
            web.setOwner(dim, term.asLong(), p.getUUID());
            p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
            p.connection.teleport(o.getX() + .5, Y, o.getZ() - 8.5, 0, 5);
            var bot = com.modtek.core.ModEntities.AI_ANDROID.get().create(l);
            bot.applyIdentity("Aurora", 4, com.modtek.ai.AiPersonality.ANALYST, 0xFF35D6F0, 0xFFAFF4FF, p.getUUID());
            bot.setRig(com.modtek.surgery.Rig.NONE.withAi(4).withCore(3).with(com.modtek.surgery.Rig.Module.PLASMA, 1, true).with(com.modtek.surgery.Rig.Module.WELDER, 1, true));
            bot.setEnergy(312_000_000);
            var foes = new net.minecraft.nbt.CompoundTag();
            foes.putInt("minecraft:zombie", 74);
            foes.putInt("minecraft:skeleton", 31);
            foes.putInt("minecraft:creeper", 12);
            bot.mind().put("Foes", foes);
            var ores = new net.minecraft.nbt.CompoundTag();
            ores.putInt("IRON", 180);
            ores.putInt("DIAMOND", 22);
            bot.mind().put("Ores", ores);
            com.modtek.surgery.BodyUnit.enter(p, bot);
        })));
        SHOTS.add(new Shot("ia_aviso", 130, () -> { mc().options.setCameraType(CameraType.FIRST_PERSON); mc().options.hideGui = false; server(p -> {
            com.modtek.surgery.BodyMind.say(p, com.modtek.surgery.BodyMind.WARN, net.minecraft.network.chat.Component.translatable("ai.modtek.copilot.creeper", 4));
            com.modtek.surgery.BodyMind.offer(p, new com.modtek.surgery.BodyMind.Line("clear", new com.modtek.robotics.BodyOrders.Order(null, 0, -3, com.modtek.robotics.BodyTask.Kind.FIGHT, ""), 5));
        }); }));
        SHOTS.add(new Shot("ia_painel0", 20, () -> com.modtek.surgery.client.BodyAiScreen.send("open", "")));
        for (int i = 1; i < 3; i++) {
            int t = i;
            SHOTS.add(new Shot("ia_painel" + i, t == 2 ? 12 : 45, () -> { if (t == 2) server(p -> {              // o terminal da cena nao esta publicado
                var web = com.modtek.ai.ModNetworkSavedData.get(p.server);
                String dim = p.level().dimension().location().toString();
                for (BlockPos q : BlockPos.betweenClosed(o.offset(-2, -1, 3), o.offset(9, 2, 9))) if (p.level().getBlockEntity(q) instanceof com.modtek.ai.AiTerminalBlockEntity) {
                    web.put(new com.modtek.ai.ModNetworkSavedData.Entry("Oficina", 3, dim, q.asLong(), true, true, new long[0]));
                    web.setOwner(dim, q.asLong(), p.getUUID());
                }
            }); if (mc().screen instanceof com.modtek.surgery.client.BodyAiScreen s) s.show(t); }));
        }
        SHOTS.add(new Shot("ia_mochila", 20, () -> { mc().setScreen(null); com.modtek.core.ModNetwork.CHANNEL.sendToServer(new com.modtek.core.ModNetwork.OpenBodyPacket()); }));
        SHOTS.add(new Shot("ia_obra", 160, () -> { mc().player.closeContainer(); server(p -> {
            p.getAbilities().instabuild = true;                                                       // so para a foto: material de graca
            com.modtek.robotics.BodyOrders.hear(p, "construa uma cabana", x -> {}, true);
            p.getAbilities().instabuild = false;
        }); }));
        SHOTS.add(new Shot("ia_obra2", 200, () -> {}));
        SHOTS.add(new Shot("ia_fim", 500, () -> {}));
    }

    /** -Pso=modulos: pecas no corpo com e sem skin, aba Modulos, partida do visor, escudo e o filme da montagem. */
    private static void modules() {
        BlockPos o = new BlockPos(0, Y, 0);
        Vec3 mid = Vec3.atBottomCenterOf(o).add(0, 1.15, -3);
        var full = com.modtek.surgery.Rig.NONE.withAi(4).withCore(2);
        for (var m : com.modtek.surgery.Rig.Module.values()) full = full.with(m, 4, true);
        final var all = full;
        final var some = com.modtek.surgery.Rig.NONE.withAi(4).withCore(3).with(com.modtek.surgery.Rig.Module.SENSOR, 2, true).with(com.modtek.surgery.Rig.Module.SHIELD, 3, true)
                .with(com.modtek.surgery.Rig.Module.SERVO, 2, true).with(com.modtek.surgery.Rig.Module.SOLAR, 1, false)
                .with(com.modtek.surgery.Rig.Module.VISION, 3, true).with(com.modtek.surgery.Rig.Module.TARGET, 2, true).with(com.modtek.surgery.Rig.Module.PLASMA, 1, true).with(com.modtek.surgery.Rig.Module.DRILL, 2, true)
                .with(com.modtek.surgery.Rig.Module.BLINK, 1, true).with(com.modtek.surgery.Rig.Module.MAGNET, 1, true).with(com.modtek.surgery.Rig.Module.CLAW, 1, true);
        SHOTS.add(new Shot("limpa", 80, () -> server(p -> {
            ServerLevel l = p.serverLevel();
            l.setDayTime(3500);
            for (BlockPos q : BlockPos.betweenClosed(o.offset(-9, -1, -9), o.offset(9, -1, 8))) l.setBlock(q, Blocks.SMOOTH_QUARTZ.defaultBlockState(), 2);
            String steve = "";
            try (var in = mc().getResourceManager().open(new net.minecraft.resources.ResourceLocation("textures/entity/player/wide/steve.png"))) {
                java.nio.file.Path f = com.modtek.robotics.client.BodySkins.folder().resolve("steve.png");
                java.nio.file.Files.createDirectories(f.getParent());
                java.nio.file.Files.write(f, in.readAllBytes());
                steve = com.modtek.robotics.BodySkinStore.put(p.server, com.modtek.robotics.client.BodySkins.read(f, null).rgba(), false);
            } catch (java.io.IOException e) { throw new IllegalStateException(e); }
            for (int i = 0; i < 3; i++) {
                var b = com.modtek.core.ModEntities.AI_ANDROID.get().create(l);
                b.applyIdentity("R" + i, 4, com.modtek.ai.AiPersonality.ANALYST, 0xFF35D6F0, 0xFFAFF4FF, p.getUUID());
                if (i != 1) b.setSkinId(steve);
                b.setNoAi(true);
                b.setRig(i == 2 ? some : all);
                b.moveTo(o.getX() + 2.5 - i * 2, o.getY(), o.getZ() - 2.5, 180, 0);
                b.setYBodyRot(180);
                b.setYHeadRot(180);
                l.addFreshEntity(b);
            }
        })));
        SHOTS.add(new Shot("mod_frente", 30, () -> camera(mid, 4.6, 8, 1)));
        SHOTS.add(new Shot("mod_costas", 30, () -> server(p -> { for (var b : p.serverLevel().getEntitiesOfClass(com.modtek.robotics.AiAndroidEntity.class, new net.minecraft.world.phys.AABB(o).inflate(12))) { b.setYRot(30); b.setYBodyRot(30); b.setYHeadRot(30); } })));
        SHOTS.add(new Shot("limpa", 30, () -> server(p -> {
            for (var b : p.serverLevel().getEntitiesOfClass(com.modtek.robotics.AiAndroidEntity.class, new net.minecraft.world.phys.AABB(o).inflate(12))) b.discard();
            place(p, o.offset(0, 0, -1), com.modtek.core.ModItems.ANDROID_SKIN_STATION.get());
            p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
            p.connection.teleport(o.getX() + .5, Y, o.getZ() - 4.5, 0, 5);
            var bot = com.modtek.core.ModEntities.AI_ANDROID.get().create(p.serverLevel());
            bot.applyIdentity("Aurora", 4, com.modtek.ai.AiPersonality.ANALYST, 0xFF35D6F0, 0xFFAFF4FF, p.getUUID());
            bot.setRig(some);
            bot.setEnergy(312_000_000);
            com.modtek.surgery.BodyUnit.enter(p, bot);
            for (int i = 0; i < 5; i++) {
                var z = net.minecraft.world.entity.EntityType.ZOMBIE.create(p.serverLevel());
                z.setNoAi(true);
                z.moveTo(o.getX() - 6 + i * 3, Y, o.getZ() + 4 - i * 2, 180, 0);
                p.serverLevel().addFreshEntity(z);
            }
            p.getInventory().add(new ItemStack(com.modtek.surgery.Rig.Module.LEGS.item(), 3));
            p.getInventory().add(new ItemStack(com.modtek.surgery.Rig.Module.SHIELD.item(), 4));
            p.getInventory().add(new ItemStack(com.modtek.core.ModItems.CORE_ARC.get()));
        })));
        SHOTS.add(new Shot("visor_liga1", 16, () -> { mc().options.setCameraType(CameraType.FIRST_PERSON); mc().options.hideGui = false; com.modtek.surgery.client.RigHud.restart(); }));
        SHOTS.add(new Shot("visor_liga2", 36, () -> {}));
        SHOTS.add(new Shot("visor_golpe", 5, () -> server(p -> p.hurt(p.damageSources().magic(), 9))));
        SHOTS.add(new Shot("escudo_fora", 20, () -> { mc().options.setCameraType(CameraType.THIRD_PERSON_FRONT); server(p -> p.connection.teleport(o.getX() + .5, Y, o.getZ() - 5.5, 180, 5)); }));
        SHOTS.add(new Shot("escudo_golpe", 4, () -> server(p -> p.hurt(p.damageSources().magic(), 9))));
        SHOTS.add(new Shot("mod_tela", 20, () -> { mc().options.setCameraType(CameraType.FIRST_PERSON); if (mc().level.getBlockEntity(o) instanceof com.modtek.robotics.AndroidSkinStationBlockEntity be) {
            com.modtek.robotics.client.AndroidSkinScreen.open(be);
            if (mc().screen instanceof com.modtek.robotics.client.AndroidSkinScreen s) s.onModules(1);
        } }));
        for (int i = 0; i < 5; i++) if (i != 1) {
            int at = i;
            SHOTS.add(new Shot("mod_tela" + i, 6, () -> { if (mc().screen instanceof com.modtek.robotics.client.AndroidSkinScreen s) s.onModules(at); }));
        }
        SHOTS.add(new Shot("mod_roda", 10, () -> mc().setScreen(new com.modtek.surgery.client.ModuleWheelScreen(com.modtek.surgery.client.RigVision.usable(), true))));
        SHOTS.add(new Shot("limpa", 40, () -> { mc().setScreen(null); server(p -> {
            ServerLevel l = p.serverLevel();
            var ore = new net.minecraft.world.level.block.Block[]{Blocks.DIAMOND_ORE, Blocks.IRON_ORE, Blocks.GOLD_ORE, Blocks.REDSTONE_ORE, Blocks.COAL_ORE, Blocks.EMERALD_ORE};
            for (int x = -6; x <= 6; x++) for (int y = 0; y < 5; y++) for (int z = -14; z <= -12; z++) l.setBlock(o.offset(x, y, z), Blocks.STONE.defaultBlockState(), 2);
            for (int i = 0; i < 18; i++) l.setBlock(o.offset(-5 + i * 7 % 11, i % 4, -13 - i % 2), ore[i / 3].defaultBlockState(), 2);
            for (var z : l.getEntitiesOfClass(net.minecraft.world.entity.monster.Zombie.class, new net.minecraft.world.phys.AABB(o).inflate(20))) z.discard();
            var cow = net.minecraft.world.entity.EntityType.COW.create(l);
            cow.setNoAi(true); cow.moveTo(o.getX() - 2.5, Y, o.getZ() - 16, 40, 0); l.addFreshEntity(cow);
            var z = net.minecraft.world.entity.EntityType.HUSK.create(l);
            z.setNoAi(true); z.moveTo(o.getX() + .5, Y, o.getZ() - 10.5, 180, 0); z.setYBodyRot(180); l.addFreshEntity(z);
            var v = net.minecraft.world.entity.EntityType.VILLAGER.create(l);
            v.setNoAi(true); v.moveTo(o.getX() + 3.5, Y, o.getZ() - 16, 0, 0); l.addFreshEntity(v);
            p.connection.teleport(o.getX() + .5, Y, o.getZ() - 4.5, 180, 3);
        }); }));
        SHOTS.add(new Shot("mira", 12, () -> com.modtek.surgery.client.RigVision.show(0, false)));
        SHOTS.add(new Shot("mira_zoom", 16, () -> com.modtek.surgery.client.RigVision.show(0, true)));
        SHOTS.add(new Shot("visao_termica", 16, () -> com.modtek.surgery.client.RigVision.show(2, false)));
        SHOTS.add(new Shot("visao_raiox", 40, () -> com.modtek.surgery.client.RigVision.show(3, false)));
        SHOTS.add(new Shot("visao_noturna", 30, () -> { com.modtek.surgery.client.RigVision.show(1, false); server(p -> p.serverLevel().setDayTime(18000)); }));
        SHOTS.add(new Shot("limpa", 30, () -> { com.modtek.surgery.client.RigVision.show(0, false); server(p -> p.serverLevel().setDayTime(3500)); }));
        SHOTS.add(new Shot("plasma", 5, () -> { server(p -> { ModTek.LOGGER.info("[FOTO] plasma: {}", com.modtek.surgery.RigPowers.use(p, com.modtek.surgery.Rig.Module.PLASMA)); }); }));
        SHOTS.add(new Shot("salto", 5, () -> { mc().options.setCameraType(CameraType.THIRD_PERSON_BACK); server(p -> { p.connection.teleport(o.getX() + 5.5, Y, o.getZ() - 1.5, 180, 0); ModTek.LOGGER.info("[FOTO] salto: {}", com.modtek.surgery.RigPowers.use(p, com.modtek.surgery.Rig.Module.BLINK)); }); }));
        SHOTS.add(new Shot("limpa", 20, () -> { mc().options.setCameraType(CameraType.FIRST_PERSON); server(p -> p.connection.teleport(o.getX() + .5, Y, o.getZ() - 4.5, 0, 5)); }));
        SHOTS.add(new Shot("mod_filme1", 18, () -> { mc().setScreen(null); server(p -> { if (p.serverLevel().getBlockEntity(o) instanceof com.modtek.robotics.AndroidSkinStationBlockEntity be) ModTek.LOGGER.info("[FOTO] modulo: {}", be.rig(p, com.modtek.surgery.RigWork.INSTALL, 3)); }); }));
        for (int i = 2; i <= 4; i++) SHOTS.add(new Shot("mod_filme" + i, 20, () -> {}));
        SHOTS.add(new Shot("mod_fim", 40, () -> {}));
    }

    /** -Pso=robo_skin: detalhes de robo por cima de skins de verdade (as padrao do jogo e as da pasta). */
    private static void robotSkins() {
        BlockPos o = new BlockPos(0, Y, 0);
        String[] names = {"steve", "alex", "efe", "kai", "sunny", "zuri"};
        List<com.modtek.robotics.client.BodySkins.Picked> skins = new ArrayList<>();
        List<com.modtek.robotics.AiAndroidEntity> row = new ArrayList<>();
        Vec3 mid = Vec3.atBottomCenterOf(o).add(0, 1.1, 0);
        SHOTS.add(new Shot("limpa", 80, () -> {
            for (String n : names) try (var in = mc().getResourceManager().open(new net.minecraft.resources.ResourceLocation("textures/entity/player/wide/" + n + ".png"))) {
                java.nio.file.Path f = com.modtek.robotics.client.BodySkins.folder().resolve(n + ".png");
                java.nio.file.Files.createDirectories(f.getParent());
                java.nio.file.Files.write(f, in.readAllBytes());
                skins.add(com.modtek.robotics.client.BodySkins.read(f, null));
            } catch (java.io.IOException e) { throw new IllegalStateException(e); }
            server(p -> {
                ServerLevel l = p.serverLevel();
                l.setDayTime(3500);
                for (BlockPos q : BlockPos.betweenClosed(o.offset(-9, -1, -9), o.offset(9, -1, 8))) l.setBlock(q, Blocks.SMOOTH_QUARTZ.defaultBlockState(), 2);
                for (int i = 0; i < 6; i++) {
                    var b = com.modtek.core.ModEntities.AI_ANDROID.get().create(l);
                    b.applyIdentity("R" + i, 1, com.modtek.ai.AiPersonality.ANALYST, 0xFF35D6F0, 0xFFAFF4FF, p.getUUID());
                    b.setSkinId(com.modtek.robotics.BodySkinStore.put(p.server, skins.get(i).rgba(), false));
                    b.setNoAi(true);
                    b.setEnergy(com.modtek.robotics.AiAndroidEntity.MAX_ENERGY);
                    b.moveTo(o.getX() + 3.5 - i * 1.4, o.getY(), o.getZ() + .5, 180, 0);
                    b.yBodyRot = b.yHeadRot = b.yBodyRotO = b.yHeadRotO = 180;
                    l.addFreshEntity(b);
                    row.add(b);
                }
            });
            camera(mid, 5, 0, .6);
        }));
        java.util.function.BiConsumer<int[], float[]> set = (levels, hp) -> server(p -> {
            for (int i = 0; i < 6; i++) {
                row.get(i).setTraits(new com.modtek.robotics.RobotTraits(-1, i == 4 ? 0xFF3B30 : i == 5 ? 0xFFE45A : 0, levels[i]));
                row.get(i).setHealth(row.get(i).getMaxHealth() * hp[i]);
            }
        });
        SHOTS.add(new Shot("robo_niveis", 15, () -> { set.accept(new int[]{0, 1, 2, 3, 1, 3}, new float[]{1, 1, 1, 1, 1, 1}); camera(mid, 5, 0, .6); }));
        SHOTS.add(new Shot("robo_niveis_costas", 15, () -> camera(mid, 5, 180, .6)));
        SHOTS.add(new Shot("robo_niveis_lado", 15, () -> camera(mid.add(2.8, .5, 0), 1.9, 65, .3)));
        SHOTS.add(new Shot("robo_rosto", 15, () -> camera(mid.add(2.1, .6, 0), 1.9, 0, .1)));
        SHOTS.add(new Shot("robo_noite", 15, () -> { server(p -> p.serverLevel().setDayTime(18000)); camera(mid, 5, 0, .6); }));
        SHOTS.add(new Shot("robo_dano", 15, () -> { server(p -> p.serverLevel().setDayTime(3500)); set.accept(new int[]{1, 1, 1, 1, 1, 0}, new float[]{1, .75f, .5f, .3f, .1f, .1f}); camera(mid, 5, 0, .6); }));
        SHOTS.add(new Shot("robo_dano_perto", 15, () -> camera(mid.add(-1.3, .5, 0), 2.6, -20, .2)));
        SHOTS.add(new Shot("robo_dano_costas", 15, () -> camera(mid, 5, 160, .6)));
        java.nio.file.Path mine = com.modtek.robotics.client.BodySkins.folder().resolve("dono.png");
        if (java.nio.file.Files.exists(mine)) for (int side : new int[]{0, 55, 180}) SHOTS.add(new Shot("robo_dono_" + side, 15, () -> {
            var pk = com.modtek.robotics.client.BodySkins.read(mine, null);
            server(p -> {
                float[] hp = {1, 1, .5f, .3f, .1f, 1};
                for (int i = 0; i < 6; i++) {
                    row.get(i).setSkinId(com.modtek.robotics.BodySkinStore.put(p.server, pk.rgba(), pk.slim()));
                    row.get(i).setTraits(new com.modtek.robotics.RobotTraits(-1, i == 5 ? 0xFF3B30 : 0, new int[]{1, 3, 1, 1, 1, 0}[i]));
                    row.get(i).setHealth(row.get(i).getMaxHealth() * hp[i]);
                    row.get(i).setEnergy(i == 1 ? 1000 : com.modtek.robotics.AiAndroidEntity.MAX_ENERGY);
                }
            });
            camera(side == 55 ? mid.add(2.8, .5, 0) : mid, side == 55 ? 2.4 : 4.4, side, .5);
        }));
        SHOTS.add(new Shot("robo_abas", 15, () -> camera(mid, 5, 0, .6)));
        Runnable me = () -> server(p -> {
            com.modtek.surgery.PlayerBodyState.enterBody(p, null);
            com.modtek.surgery.PlayerBodyState.setSkin(p, new com.modtek.surgery.PlayerBodyState.Skin(1, 2, 3, 4, 0, skins.get(0).id()));
            com.modtek.surgery.RobotBody.setBattery(p, 1_000_000);
            for (var b : row) b.discard();
            ItemStack c = com.modtek.surgery.BodyArmor.part(p, EquipmentSlot.CHEST);
            c.getOrCreateTag().putString(ArmWeapon.TAG_INJECTION, ArmWeapon.WARRIOR);
            c.getTag().putInt(ArmWeapon.TAG_WEAPON, ArmWeapon.arsenal(ArmWeapon.WARRIOR)[0].ordinal());
            p.getAbilities().flying = false;
            p.onUpdateAbilities();
            p.connection.teleport(o.getX() + .5, o.getY(), o.getZ() + .5, 180, 0);
        });
        SHOTS.add(new Shot("robo_arma", 50, () -> { me.run(); mc().options.setCameraType(CameraType.THIRD_PERSON_FRONT); }));
        SHOTS.add(new Shot("robo_arma_costas", 15, () -> mc().options.setCameraType(CameraType.THIRD_PERSON_BACK)));
        SHOTS.add(new Shot("robo_voo", 30, () -> server(p -> {
            com.modtek.surgery.BodyArmor.part(p, EquipmentSlot.CHEST).getTag().remove(ArmWeapon.TAG_WEAPON);
            p.connection.teleport(o.getX() + .5, o.getY() + 3, o.getZ() + .5, 180, 0);
            p.getAbilities().mayfly = p.getAbilities().flying = true;
            p.onUpdateAbilities();
        })));
        SHOTS.add(new Shot("robo_metal", 5, () -> { mc().options.setCameraType(CameraType.THIRD_PERSON_FRONT); server(p -> com.modtek.sovereign.energy.MetalReserve.drain(p, 30)); }));
        SHOTS.add(new Shot("robo_primeira", 8, () -> { mc().options.setCameraType(CameraType.FIRST_PERSON); mc().options.hideGui = false; server(p -> { p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY); com.modtek.sovereign.energy.MetalReserve.drain(p, 30); }); }));
        BlockPos booth = o.offset(4, 0, 0);
        SHOTS.add(new Shot("robo_tela", 30, () -> server(p -> place(p, booth, ModItems.ANDROID_SKIN_STATION.get()))));
        java.util.function.BiConsumer<Integer, Integer> tap = (x, y) -> mc().screen.mouseClicked((mc().screen.width - 300) / 2.0 + x, (mc().screen.height - 198) / 2.0 + y, 0);
        SHOTS.add(new Shot("robo_tela_1", 10, () -> { com.modtek.robotics.client.AndroidSkinScreen.open((com.modtek.robotics.AndroidSkinStationBlockEntity) mc().level.getBlockEntity(booth.south())); tap.accept(116 + 140, 26); }));
        SHOTS.add(new Shot("robo_tela_2", 10, () -> { tap.accept(116 + 82 + 60, 40 + 52); for (int i = 0; i < 3; i++) tap.accept(116 + 90, 40 + 70); tap.accept(116 + 5 * 17 + 4, 40 + 95); tap.accept(116 + 4, 47 + 40); }));
    }

    private static void bodyRoom() {
        BlockPos o = new BlockPos(0, Y, 0), booth = o.offset(0, 0, 0), table = o.offset(6, 0, 1), cryo = o.offset(-3, 0, 2);
        Vec3 mid = Vec3.atBottomCenterOf(booth.south()).add(0, 1.3, 0);
        File skin = com.modtek.robotics.client.BodySkins.folder().resolve("exemplo.png").toFile();
        drawSkin(skin);
        SHOTS.add(new Shot("limpa", 60, () -> server(p -> {
            ServerLevel l = p.serverLevel();
            l.setDayTime(3500);
            for (BlockPos q : BlockPos.betweenClosed(o.offset(-9, -1, -9), o.offset(11, -1, 8))) l.setBlock(q, Blocks.SMOOTH_QUARTZ.defaultBlockState(), 2);
            for (BlockPos q : BlockPos.betweenClosed(o.offset(-9, 0, 6), o.offset(11, 4, 6))) l.setBlock(q, Blocks.LIGHT_GRAY_CONCRETE.defaultBlockState(), 2);
            place(p, booth, ModItems.ANDROID_SKIN_STATION.get());
            place(p, table, ModItems.ADVANCED_SURGERY_STATION.get());
            place(p, cryo, ModItems.CRYO_CHAMBER.get());
            ((com.modtek.robotics.AndroidSkinStationBlockEntity) l.getBlockEntity(booth.south())).deploy(p, new ItemStack(ModItems.ANDROID_CHASSIS.get()));
            ((com.modtek.surgery.AdvancedSurgeryStationBlockEntity) l.getBlockEntity(table)).loadChassis("modtek:android_chassis");
            camera(mid, 9, 0, 3);
        })));
        SHOTS.add(new Shot("corpo_sala", 20, () -> camera(mid, 9, 0, 3)));
        SHOTS.add(new Shot("corpo_cabine", 10, () -> camera(mid, 4.6, 25, 1)));
        SHOTS.add(new Shot("corpo_mesa", 10, () -> camera(Vec3.atCenterOf(table).add(-.5, .3, 0), 3, 25, 1.4)));
        SHOTS.add(new Shot("corpo_mesa_livre", 25, () -> { server(p -> ((com.modtek.surgery.AdvancedSurgeryStationBlockEntity) p.serverLevel().getBlockEntity(table)).consumeChassis()); camera(Vec3.atCenterOf(table).add(-.5, .3, 0), 3, -20, 1.4); }));
        SHOTS.add(new Shot("corpo_camara_vazia", 40, () -> camera(Vec3.atCenterOf(cryo).add(-.5, .3, 0), 3, -20, 1.6)));
        SHOTS.add(new Shot("corpo_camara_cheia", 40, () -> { server(p -> ((com.modtek.surgery.CryoChamberBlockEntity) p.serverLevel().getBlockEntity(cryo)).storeBody(p.getUUID(), "Leo")); camera(Vec3.atCenterOf(cryo).add(-.5, .3, 0), 3, -20, 1.6); }));
        Runnable open = () -> { mc().options.hideGui = false; com.modtek.robotics.client.AndroidSkinScreen.open((com.modtek.robotics.AndroidSkinStationBlockEntity) mc().level.getBlockEntity(booth.south())); };
        SHOTS.add(new Shot("corpo_tela", 10, open));
        SHOTS.add(new Shot("corpo_tela_skin", 10, () -> mc().screen.onFilesDrop(List.of(skin.toPath()))));
        SHOTS.add(new Shot("corpo_tela_pintura", 10, () -> mc().screen.mouseClicked((mc().screen.width - 300) / 2.0 + 116 + 80, (mc().screen.height - 198) / 2.0 + 25, 0)));
        SHOTS.add(new Shot("corpo_pintando", 22, () -> {
            mc().screen.mouseClicked((mc().screen.width - 300) / 2.0 + 200, (mc().screen.height - 198) / 2.0 + 180, 0);
            camera(mid, 4.6, 25, 1);
        }));
        SHOTS.add(new Shot("corpo_com_skin", 60, () -> camera(mid, 4.6, 25, 1)));
        BlockPos fall = o.offset(3, 0, -4);
        Runnable third = () -> camera(Vec3.atCenterOf(fall), 3.4, 30, 1.6);
        SHOTS.add(new Shot("corpo_entra", 30, () -> server(p -> {
            var b = ((com.modtek.robotics.AndroidSkinStationBlockEntity) p.serverLevel().getBlockEntity(booth.south())).body();
            com.modtek.surgery.BodyUnit.enter(p, b);
        })));
        SHOTS.add(new Shot("corpo_caindo", 12, () -> { server(p -> com.modtek.surgery.OriginalBody.drop(p, Vec3.atBottomCenterOf(fall), 160)); third.run(); }));
        SHOTS.add(new Shot("corpo_no_chao", 40, third));
        SHOTS.add(new Shot("corpo_em_primeira", 20, () -> { mc().options.hideGui = false; }));
        SHOTS.add(new Shot("corpo_em_terceira", 20, () -> { server(p -> { p.getAbilities().flying = false; p.onUpdateAbilities(); p.connection.teleport(o.getX() + 3.5, o.getY(), o.getZ() - 2.5, 180, 10); }); mc().options.setCameraType(CameraType.THIRD_PERSON_FRONT); }));
        SHOTS.add(new Shot("corpo_na_mao", 20, () -> server(p -> {
            for (var e : p.serverLevel().getEntitiesOfClass(com.modtek.surgery.HumanBodyEntity.class, p.getBoundingBox().inflate(12))) {
                p.setShiftKeyDown(true);
                e.interact(p, InteractionHand.MAIN_HAND);
                p.setShiftKeyDown(false);
            }
        })));
        SHOTS.add(new Shot("corpo_na_mao_primeira", 20, () -> mc().options.setCameraType(CameraType.FIRST_PERSON)));
        SHOTS.add(new Shot("corpo_livro", 15, () -> { mc().options.hideGui = false; mc().setScreen(new IconSheet(List.of(ModItems.HUMAN_BODY.get()))); }));
        SHOTS.add(new Shot("corpo_icones", 10, () -> mc().setScreen(new IconSheet(List.of(ModItems.ANDROID_SKIN_STATION.get(), ModItems.ADVANCED_SURGERY_STATION.get(), ModItems.CRYO_CHAMBER.get(), ModItems.ANDROID_CHASSIS.get())))));
    }

    // ------------------------------------------------------------------ fabrica de exemplo
    /** -Pso=fabrica: uma fabrica inteira funcionando (cobre + zinco -> forno -> martelo -> chapa), de dia e de noite. */
    private static void factory() {
        BlockPos o = new BlockPos(0, Y, 0);
        BlockPos hammer = o.offset(11, 0, 4), oven = o.offset(7, 0, 4);
        SHOTS.add(new Shot("limpa", 40, () -> server(p -> {
            ServerLevel l = p.serverLevel();
            l.setDayTime(3500);
            Function2 set = (x, y, z, id, props) -> {
                Block b = net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(new net.minecraft.resources.ResourceLocation(id.contains(":") ? id : "modtek:" + id));
                if (b == Blocks.AIR && !id.endsWith("air")) ModTek.LOGGER.error("[FOTO] bloco errado {}", id);
                l.setBlock(o.offset(x, y, z), props.apply(b.defaultBlockState()), 3);
            };
            var none = java.util.function.UnaryOperator.<net.minecraft.world.level.block.state.BlockState>identity();
            for (int x = -1; x <= 17; x++) for (int z = -1; z <= 12; z++) set.put(x, -1, z, z >= 3 && z <= 5 ? "workshop_tread_plate" : z == 2 || z == 6 ? "workshop_hazard" : (x + z) % 2 == 0 ? "ceramic_tiles" : "workshop_tiles", none);
            for (int x = -1; x <= 17; x++) for (int y = 0; y < 6; y++) {              // parede de tras com janelas, pilares e viga
                boolean post = x % 6 == 5 || x == -1;
                boolean window = !post && y >= 2 && y <= 3 && Math.floorMod(x, 6) >= 1 && Math.floorMod(x, 6) <= 3;
                set.put(x, y, 12, post ? "workshop_beam" : window ? "workshop_glass" : "workshop_panel", none);
            }
            for (int z = 0; z < 12; z++) for (int y = 0; y < 5; y++) set.put(-1, y, z, z % 5 == 4 ? "workshop_beam" : y >= 2 && y <= 3 && z % 5 != 0 ? "workshop_glass" : "minecraft:bricks", none);
            for (int x = -1; x <= 17; x += 6) {                                        // teto: vigas com luminarias penduradas
                for (int z = 0; z <= 11; z++) set.put(x, 5, z, "workshop_beam", s -> s.setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.AXIS, Direction.Axis.Z));
                if (x < 17) for (int z = 2; z <= 10; z += 4) {
                    for (int k = 0; k < 5; k++) set.put(x + 1 + k, 5, z, "workshop_beam", s -> s.setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.AXIS, Direction.Axis.X));
                    set.put(x + 3, 4, z, "workshop_lamp", none);
                }
            }
            for (int z : new int[]{0, 6}) for (int y = 0; y < 5; y++) set.put(17, y, z, "workshop_beam", none);
            // tubo de vidro: tambor -> alto da parede -> bau
            set.put(2, 0, 7, "minecraft:barrel", none);
            set.put(5, 0, 7, "minecraft:barrel", none);
            place(p, o.offset(2, 1, 7), ModItems.ITEM_PIPE.get());
            for (int x = 2; x <= 5; x++) place(p, o.offset(x, 2, 7), ModItems.ITEM_PIPE.get());
            place(p, o.offset(5, 1, 7), ModItems.ITEM_PIPE.get());
            l.setBlock(o.offset(2, 1, 7), l.getBlockState(o.offset(2, 1, 7)).setValue(com.modtek.core.logistics.ItemPipeBlock.ARMS.get(Direction.DOWN), com.modtek.core.logistics.PipeMode.EXTRACT), 3);
            java.util.function.UnaryOperator<net.minecraft.world.level.block.state.BlockState> east = s -> s.setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING, Direction.EAST);
            // linha: bau -> esteira -> forno -> esteira -> martelo -> esteira (curva) -> tambor
            set.put(1, 0, 4, "minecraft:barrel", none);
            for (int x = 2; x <= 5; x++) set.put(x, 0, 4, "conveyor", east);
            place(p, oven, ModItems.INDUCTION_FURNACE.get());
            for (int x = 8; x <= 10; x++) set.put(x, 0, 4, "conveyor", east);
            set.put(11, 0, 4, "resonant_hammer", none);
            for (int x = 12; x <= 13; x++) set.put(x, 0, 4, "conveyor", east);
            for (int z = 4; z <= 7; z++) set.put(14, 0, z, "conveyor", s -> s.setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH));
            set.put(14, 0, 8, "minecraft:barrel", none);
            Item[] around = {ModItems.ENGINEERING_WORKBENCH.get(), ModItems.CNC_LATHE.get(), ModItems.ARC_CUTTER.get(), ModItems.MECHANICAL_ARM.get(), ModItems.PELTIER_GENERATOR.get(), ModItems.ITEM_DRUM.get(), ModItems.LEACHING_VAT.get()};
            int[] xs = {1, 4, 6, 8, 10, 12, 15};
            for (int i = 0; i < around.length; i++) place(p, o.offset(xs[i], 0, 9), around[i]);
            place(p, o.offset(16, 0, 2), ModItems.WIND_TURBINE.get());
            place(p, o.offset(0, 0, 1), ModItems.MECHANICAL_SAW.get());
            place(p, o.offset(3, 0, 0), ModItems.MECHANICAL_DRILL.get());
            place(p, o.offset(6, 0, 0), ModItems.MECHANICAL_HARVESTER.get());
            place(p, o.offset(9, 0, 0), ModItems.ATOMIZED_ENGINE.get());
            place(p, o.offset(12, 0, 0), ModItems.LASER_QUARRY.get());
            place(p, o.offset(15, 0, 0), ModItems.CRYO_PLANT.get());
        })));
        EACH_TICK.add(() -> server(p -> {
            ServerLevel l = p.serverLevel();
            if (l.getBlockEntity(o.offset(1, 0, 4)) instanceof net.minecraft.world.Container c) {
                if (c.isEmpty()) {
                    c.setItem(0, new ItemStack(Items.COPPER_INGOT, 2));
                    c.setItem(1, new ItemStack(ModItems.ZINC_INGOT.get(), 1));
                }
            }
            if (l.getBlockEntity(o.offset(2, 0, 7)) instanceof net.minecraft.world.Container c && c.getItem(0).isEmpty()) c.setItem(0, new ItemStack(Items.GOLD_INGOT, 64));
            for (int x = 0; x <= 16; x++) for (int z = 0; z <= 9; z++) {
                BlockEntity be = l.getBlockEntity(o.offset(x, 0, z));
                if (be != null) be.getCapability(ForgeCapabilities.ENERGY, Direction.UP).ifPresent(en -> en.receiveEnergy(1000, false));
            }
            if (l.getBlockEntity(hammer) instanceof com.modtek.machines.shaping.ShapingMachineBlockEntity m && m.items().getStackInSlot(1).isEmpty()) m.items().setStackInSlot(1, new ItemStack(ModItems.RESONATOR_CRYSTAL.get()));
            if (l.getBlockEntity(o.offset(6, 0, 4)) instanceof com.modtek.machines.furnace.InductionFurnaceBlockEntity f && f.master() != null && f.master().items().getStackInSlot(4).isEmpty()) f.master().items().setStackInSlot(4, new ItemStack(ModItems.INGOT_MOLD.get()));
        }));
        Vec3 c = new Vec3(8, Y + 1, 5);
        SHOTS.add(new Shot("fab_inicio", 160, () -> camera(c, 14, -25, 7)));
        SHOTS.add(new Shot("fab_dia", 1100, () -> camera(c, 14, -25, 7)));
        for (boolean on : new boolean[]{false, true, false, true}) {                       // peso da luz de cinema: mesmo lugar, desligada e ligada
            SHOTS.add(new Shot("fps_troca_" + on, 40, () -> com.modtek.core.ModClientConfig.WORLD_LIGHT.set(on)));
            SHOTS.add(new Shot("fps_mede_" + on, 100, () -> ModTek.LOGGER.info("[FPS] comeca luz={}", on)));
            SHOTS.add(new Shot("fps_fim_" + on, 2, () -> ModTek.LOGGER.info("[FPS] luz={} fps={}", on, mc().getFps())));
        }
        SHOTS.add(new Shot("fab_forno", 30, () -> camera(new Vec3(7, Y + .8, 4.5), 3.6, -20, 2.2)));
        for (int i = 0; i < 4; i++) SHOTS.add(new Shot("fab_martelo_" + i, i == 0 ? 30 : 4, () -> camera(new Vec3(11.5, Y + .9, 4.5), 3.4, 25, 1.4)));
        SHOTS.add(new Shot("fab_curva", 30, () -> camera(new Vec3(14, Y + .4, 5.5), 3.6, 30, 2.8)));
        SHOTS.add(new Shot("fab_tubo", 30, () -> camera(new Vec3(4, Y + 1.8, 7.5), 3.2, 15, .8)));
        SHOTS.add(new Shot("fab_fundo", 30, () -> camera(new Vec3(8, Y + 1, 9), 6.5, 10, 2.5)));
        SHOTS.add(new Shot("fab_frente", 30, () -> camera(new Vec3(7.5, Y + .7, 0), 7.5, -12, 3)));
        SHOTS.add(new Shot("fab_noite", 60, () -> { server(p -> p.serverLevel().setDayTime(18000)); camera(c, 14, -25, 7); }));
    }

    @FunctionalInterface
    private interface Function2 {
        void put(int x, int y, int z, String id, java.util.function.UnaryOperator<net.minecraft.world.level.block.state.BlockState> props);
    }

    // ------------------------------------------------------------------ mineracao em terreno de verdade
    /** -Pso=mina_real: 8 corpos mineram num mundo normal e 4 no Nether, com o tempo deles acelerado; o resultado sai no log. */
    private static void realMine() {
        List<com.modtek.robotics.AiAndroidEntity> bots = new ArrayList<>();
        List<com.modtek.robotics.MineJob> jobs = new ArrayList<>();
        List<BlockPos> homes = new ArrayList<>();
        int[] lava = new int[12], spent = new int[12];
        SHOTS.add(new Shot("mina_real", 2_400, () -> server(p -> {
            for (int i = 0; i < 12; i++) {
                boolean nether = i >= 8;
                ServerLevel l = nether ? p.server.getLevel(net.minecraft.world.level.Level.NETHER) : p.serverLevel();
                BlockPos at = null;
                for (int k = 0; k < 400 && at == null; k++) {
                    int x = 300 + i * 160 + k * 7, z = 300 + k * 5;
                    l.getChunk(x >> 4, z >> 4);
                    int y = nether ? 100 : l.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                    BlockPos q = new BlockPos(x, y, z);
                    while (nether && q.getY() > 35 && !(l.isEmptyBlock(q) && l.isEmptyBlock(q.above()) && l.getBlockState(q.below()).isSolidRender(l, q.below()))) q = q.below();
                    if (l.isEmptyBlock(q) && l.getBlockState(q.below()).isSolidRender(l, q.below())) at = q;
                }
                if (at == null) { ModTek.LOGGER.info("[MINA] {} sem lugar", i); continue; }
                var b = ModEntities.AI_ANDROID.get().create(l);
                b.moveTo(at.getX() + .5, at.getY(), at.getZ() + .5);
                b.applyIdentity("T" + i, 1 + i % 4, AiPersonality.ANALYST, -1, -1, null);
                b.setEnergy(100_000);
                var ore = nether ? com.modtek.robotics.MineJob.Ore.QUARTZ : new com.modtek.robotics.MineJob.Ore[]{com.modtek.robotics.MineJob.Ore.DIAMOND, com.modtek.robotics.MineJob.Ore.IRON, com.modtek.robotics.MineJob.Ore.DIAMOND, com.modtek.robotics.MineJob.Ore.TITANIUM}[i % 4];
                var j = new com.modtek.robotics.MineJob(ore, ore.amount, at, Direction.SOUTH, l.getMinBuildHeight());
                b.setJob(j);
                l.addFreshEntity(b);
                bots.add(b);
                jobs.add(j);
                homes.add(at);
            }
        })));
        EACH_TICK.add(() -> server(p -> {
            long stop = System.nanoTime() + 40_000_000L;
            for (int n = 0; n < 40 && System.nanoTime() < stop; n++) for (int i = 0; i < bots.size(); i++) {
                var b = bots.get(i);
                if (b.job() == null || !b.isAlive()) continue;
                b.tick();
                spent[i]++;
                if (b.isInLava()) lava[i]++;
                if (b.job() == null || spent[i] % 6_000 == 0 || !b.isAlive())
                    ModTek.LOGGER.info("[MINA] {} {} v{} {} fim='{}' achou={}/{} y={} casa={} dist={} ticks={} lava={} vida={} fe={}", i, jobs.get(i).ore, b.aiVersion(), jobs.get(i).phase(), jobs.get(i).end(), jobs.get(i).got(), jobs.get(i).wanted,
                            b.blockPosition().getY(), homes.get(i).getY(), Math.round(Math.sqrt(b.blockPosition().distSqr(homes.get(i)))), spent[i], lava[i], Math.round(b.getHealth()), b.energy());
            }
        }));
    }

    // ------------------------------------------------------------------ mundo
    private static void prepare(ServerPlayer p) {
        ServerLevel l = p.serverLevel();
        l.setDayTime(3500);
        p.getAbilities().flying = true;
        p.onUpdateAbilities();
    }

    private static BlockPos spot(int i) {
        return new BlockPos(20 + (i % 12) * 12, Y, 20 + i / 12 * 12);
    }

    private static void floor(ServerLevel l, BlockPos c, int r) {
        for (BlockPos q : BlockPos.betweenClosed(c.offset(-r, -1, -r), c.offset(r, -1, r))) l.setBlock(q, Blocks.SMOOTH_STONE.defaultBlockState(), 2);
    }

    /** Camera olhando para {@code at} de {@code dist} blocos, yaw em graus (0 = da frente/norte) e altura. */
    /** Abre o inventario criativo como o jogador: monta a busca lendo a descricao de todos os itens. */
    private static void creative() {
        SHOTS.add(new Shot("bancada_criativo", 60, () -> mc().setScreen(new net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen(mc().player, mc().player.connection.enabledFeatures(), true))));
    }

    /** Etapas 2 a 6 do acabamento: todas as outras maquinas, usinas montadas, cabos e uma parede de cada bloco. */
    private static void plants() {
        multiblock(0, ModBlocks.CRYSTALLIZER_CONTROLLER.get(), 1, Fluids.WATER, new Item[]{Items.QUARTZ}, ModBlocks.CRYSTALLIZER_FLUID_IN.get(), ModBlocks.CRYSTALLIZER_ENERGY_PORT.get());
        multiblock(1, ModBlocks.ARC_REACTOR_CONTROLLER.get(), 1, Fluids.WATER, new Item[]{ModItems.ARGON_CANISTER.get()}, ModBlocks.ARC_REACTOR_COOLANT_PORT.get(), ModBlocks.ARC_REACTOR_ENERGY_PORT.get());
        multiblock(2, ModBlocks.SUPERCRITICAL_CONTROLLER.get(), 1, Fluids.WATER, new Item[]{ModItems.CO2_CANISTER.get()}, ModBlocks.SUPERCRITICAL_FLUID_PORT.get(), ModBlocks.SUPERCRITICAL_ENERGY_PORT.get());
        multiblock(3, ModBlocks.ELECTROCHEM_CONTROLLER.get(), 1, Fluids.WATER, new Item[]{Items.GOLD_INGOT, Items.DIAMOND}, ModBlocks.ELECTROCHEM_FLUID_IN.get(), ModBlocks.ELECTROCHEM_ENERGY_PORT.get());
        multiblock(4, ModBlocks.ACCELERATOR_CONTROLLER.get(), 3, Fluids.WATER, new Item[]{Items.QUARTZ}, ModBlocks.ACCELERATOR_COOLANT_PORT.get(), ModBlocks.ACCELERATOR_ENERGY_OUT.get());
    }

    private static void everything() {
        closeups("laser_quarry", "matter_synthesizer", "acid_recycler", "cryo_plant", "leaching_vat", "drone_dock", "transport_pad", "item_drum_large", "creative_source", "energy_cube_t1", "energy_cube_t2", "energy_cube_t3", "energy_cube_t4", "fluid_tank", "ai_terminal", "datacenter_rack", "datacenter_ups", "rack_cooler", "network_router", "infinite_network_core", "uplink_antenna", "security_camera", "pc_case_standard", "pc_case_panoramic", "pc_monitor", "keyboard_and_mouse", "modular_desk", "holo_projector", "android_skin_station", "advanced_surgery_station", "cryo_chamber", "body_prototype", "operating_lamp", "precision_arm", "surgical_base", "surgical_frame");
        plants();
        cables();
        List<Item> plain = new ArrayList<>();
        for (Item i : ForgeRegistries.ITEMS) if (ForgeRegistries.ITEMS.getKey(i).getNamespace().equals(ModTek.MOD_ID) && i instanceof BlockItem b && !(b.getBlock() instanceof EntityBlock)) plain.add(i);
        for (int from = 0; from < plain.size(); from += 12) {
            List<Item> row = plain.subList(from, Math.min(plain.size(), from + 12));
            BlockPos at = new BlockPos(20 + from / 12 * 40, Y, -80);
            SHOTS.add(new Shot("parede_" + from / 12, 26, () -> {
                camera(Vec3.atCenterOf(at).add(10, 2, 0), 11, 12, 1.2);
                server(p -> {
                    floor(p.serverLevel(), at.offset(10, 0, 0), 14);
                    for (int k = 0; k < row.size(); k++) for (int x = 0; x < 3; x++) for (int y = 0; y < 3; y++) place(p, at.offset(k % 6 * 4 - 1 + x, y + k / 6 * 4, 0), row.get(k));
                });
            }));
        }
        SHOTS.removeIf(s -> s.name.startsWith("tela_"));
    }

    /** Retrato de cada maquina, sempre do mesmo angulo, para comparar antes e depois. */
    /** Robos Trabalhadores: a equipe levando itens entre bau, forno e barril, e um de perto acordado e dormindo. */
    private static void workers() {
        BlockPos term = new BlockPos(0, Y, 0);
        SHOTS.add(new Shot("limpa", 100, () -> server(p -> {
            prepare(p);
            var l = p.serverLevel();
            l.setBlockAndUpdate(term, ModBlocks.AI_TERMINAL.get().defaultBlockState());
            com.modtek.gametest.DiversaoTests.siteBase(l, term);
            feed(l, term.above().south());
            var t = (com.modtek.ai.AiTerminalBlockEntity) l.getBlockEntity(term);
            t.installChip(com.modtek.ai.AiPersonality.ENGINEER, 3);
            var n = t.saveWithoutMetadata();
            n.putInt("Trained", 1);
            n.putBoolean("Booted", true);
            t.load(n);
            var goods = new net.minecraft.world.item.Item[]{net.minecraft.world.item.Items.RAW_IRON, net.minecraft.world.item.Items.DIAMOND, net.minecraft.world.item.Items.OAK_LOG, net.minecraft.world.item.Items.GOLD_INGOT};
            for (int k = 0; k < 4; k++) {
                BlockPos a = new BlockPos(-5 + k * 3, Y, -3), b = a.north(k == 0 ? 8 : 7);
                l.setBlockAndUpdate(a, net.minecraft.world.level.block.Blocks.CHEST.defaultBlockState().setValue(net.minecraft.world.level.block.ChestBlock.FACING, net.minecraft.core.Direction.NORTH));
                l.setBlockAndUpdate(b, (k == 0 ? net.minecraft.world.level.block.Blocks.FURNACE : net.minecraft.world.level.block.Blocks.BARREL).defaultBlockState());
                var c = (net.minecraft.world.Container) l.getBlockEntity(a);
                for (int i = 0; i < 27; i++) c.setItem(i, new net.minecraft.world.item.ItemStack(goods[k], 64));
                var w = com.modtek.core.ModEntities.WORKER_ROBOT.get().create(l);
                w.moveTo(a.getX() + .5, Y, a.getZ() - 1.5 - k * .7, 180, 0);
                w.bind(p.getUUID(), term);
                w.teach(a, b);
                l.addFreshEntity(w);
            }
        })));
        for (int k = 0; k < 6; k++) SHOTS.add(new Shot("robos_equipe_" + k, 14, () -> camera(new Vec3(0, Y + .8, -6), 6.5, 25, 2)));
        SHOTS.add(new Shot("robos_perto_0", 30, () -> server(p -> {
            for (int k = 0; k < 2; k++) {
                var w = com.modtek.core.ModEntities.WORKER_ROBOT.get().create(p.serverLevel());
                w.moveTo(30.5 + k * 1.4, Y, .5, 0, 0);
                w.yBodyRot = w.yHeadRot = 0;
                if (k == 0) w.bind(p.getUUID(), term);
                p.serverLevel().addFreshEntity(w);
            }
        })));
        for (int k = 0; k < 2; k++) {
            int yaw = k == 0 ? 25 : 200;
            SHOTS.add(new Shot("robos_perto_" + (k + 1), 20, () -> camera(new Vec3(31.2, Y + .6, .5), 2.6, yaw, .7)));
        }
        SHOTS.add(new Shot("limpa", 20, () -> server(p -> p.getInventory().setItem(0, new net.minecraft.world.item.ItemStack(ModItems.WORKER_ROBOT.get())))));
        SHOTS.add(new Shot("robos_item", 15, () -> mc().setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(mc().player))));
    }

    /** Aba Poder do Terminal com cada chip, e Sentinela e Caotico em acao de noite. */
    private static void aiPowers() {
        BlockPos term = new BlockPos(0, Y, 0);
        var chips = com.modtek.ai.AiPersonality.values();
        SHOTS.add(new Shot("limpa", 60, () -> server(p -> {
            prepare(p);
            p.serverLevel().setBlockAndUpdate(term, ModBlocks.AI_TERMINAL.get().defaultBlockState());
            com.modtek.gametest.DiversaoTests.siteBase(p.serverLevel(), term);
            feed(p.serverLevel(), term.above().south());
        })));
        for (int i = 0; i < chips.length; i++) {
            var chip = chips[i];
            SHOTS.add(new Shot("limpa", 30, () -> {
                mc().setScreen(null);
                server(p -> {
                    var t = (com.modtek.ai.AiTerminalBlockEntity) p.serverLevel().getBlockEntity(term);
                    t.installChip(chip, 3);
                    var n = t.saveWithoutMetadata();
                    n.putInt("Trained", 1);
                    n.putBoolean("Booted", true);
                    n.putInt("Focus", chip == com.modtek.ai.AiPersonality.ANALYST ? 430 : 1000);
                    t.load(n);
                });
                open(term);
            }));
            SHOTS.add(new Shot("poder_" + chip.id, 12, () -> mc().screen.mouseClicked((mc().screen.width - 280) / 2.0 + 200, (mc().screen.height - 190) / 2.0 + 24, 0)));
        }
        for (var chip : new com.modtek.ai.AiPersonality[]{com.modtek.ai.AiPersonality.SENTINEL, com.modtek.ai.AiPersonality.CHAOTIC}) {
            BlockPos o = new BlockPos(40, Y, 0);
            SHOTS.add(new Shot("limpa", 20, () -> {
                mc().setScreen(null);
                camera(Vec3.atBottomCenterOf(o).add(0, 1, 0), 8, 22, 2.2);
                server(p -> {
                    p.serverLevel().setDayTime(15000);
                    p.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.Mob.class, new net.minecraft.world.phys.AABB(o).inflate(30)).forEach(net.minecraft.world.entity.Entity::discard);
                    for (int k = 0; k < 7; k++) net.minecraft.world.entity.EntityType.HUSK.spawn(p.serverLevel(), o.offset(k % 4 * 2 - 3, 0, k / 4 * 3 - 1), net.minecraft.world.entity.MobSpawnType.COMMAND);
                });
            }));
            for (int k = 0; k < 2; k++) {
                int n = k;
                SHOTS.add(new Shot("acao_" + chip.id + "_" + k, k == 0 ? 3 : 40, () -> {
                    if (n == 0) server(p -> com.modtek.ai.AiPower.fire(p.serverLevel(), term, chip, 1, p));
                }));
            }
        }
    }

    /** Etapa 4: blocos de corpo e cirurgia soltos, a camara montada e a camara com os blocos a vista. */
    private static void bodyShots() {
        closeups("surgical_base", "surgical_frame", "precision_arm", "operating_lamp", "surgical_chamber", "advanced_surgery_station", "cryo_chamber", "body_prototype", "android_skin_station");
        String[] big = {"advanced_surgery_station", "cryo_chamber", "body_prototype", "android_skin_station"};
        for (int i = 0; i < big.length; i++) {
            Vec3 at = new Vec3((i + 5) * 6 + .5, Y + (i == 3 ? 1.5 : .7), i == 3 ? 1.5 : .5);
            double dist = i == 3 ? 6 : 3.6;
            SHOTS.add(new Shot("longe_" + big[i], 12, () -> camera(at, dist, -25, 1.3)));
        }
        for (int k = 0; k < 2; k++) {
            boolean whole = k == 1;
            BlockPos ctrl = new BlockPos(-14 - k * 10, Y, 0);
            SHOTS.add(new Shot("camara_poe_" + k, 5, () -> server(p -> {
                ServerLevel l = p.serverLevel();
                com.modtek.surgery.SurgicalStructure.forEach(ctrl, Direction.NORTH, (q, b) -> {
                    if (b != null && (whole || !q.equals(ctrl.above(3)))) l.setBlock(q, b.defaultBlockState(), 3);
                });
                l.setBlock(ctrl, ModBlocks.SURGICAL_CHAMBER.get().defaultBlockState().setValue(com.modtek.surgery.SurgicalChamberBlock.FACING, Direction.NORTH), 3);
            })));
            SHOTS.add(new Shot("camara_" + (whole ? "montada" : "blocos"), 60, () -> camera(Vec3.atCenterOf(ctrl).add(0, 1.6, 1), 5.2, 28, 1.6)));
        }
    }

    /** O grupo do computador: vazio, montado, ligado e a mesa completa. */
    private static void computer() {
        String[] ids = {"pc_case_standard", "pc_case_panoramic", "pc_monitor", "keyboard_and_mouse", "modular_desk"};
        closeups(ids);
        BlockPos desk = new BlockPos(40, Y, 0);
        SHOTS.add(new Shot("limpa", 40, () -> server(p -> {
            for (int x = 0; x < 2; x++) for (int z = 0; z < 2; z++) place(p, desk.offset(x, 0, z), ModItems.MODULAR_DESK.get());
            place(p, desk.offset(1, 1, 1), ModItems.PC_CASE_PANORAMIC.get());
            place(p, desk.offset(0, 1, 1), ForgeRegistries.ITEMS.getValue(ModTek.id("pc_monitor")));
            place(p, desk.offset(0, 1, 0), ForgeRegistries.ITEMS.getValue(ModTek.id("keyboard_and_mouse")));
            String[][] parts = {{"motherboard_item", "cpu_tier1", "pc_cpu_cooler", "ram_128gb", "ram_128gb", "gpu_32gb", "drive_1tb", "pc_psu"},
                    {"motherboard_item", "cpu_tier2", "pc_cpu_cooler", "ram_256gb", "ram_256gb", "gpu_512gb", "drive_50tb", "pc_psu"}};
            BlockPos[] at = {BlockPos.ZERO.above(Y), new BlockPos(6, Y, 0), desk.offset(1, 1, 1)};
            for (int c = 0; c < at.length; c++)
                if (p.serverLevel().getBlockEntity(at[c]) instanceof com.modtek.datacenter.PcCaseBlockEntity be)
                    for (int k = 0; k < 8; k++) {
                        Item it = ForgeRegistries.ITEMS.getValue(ModTek.id(parts[Math.min(c, 1)][k]));
                        if (it == null || it == Items.AIR) ModTek.LOGGER.error("[FOTO] item errado {}", parts[Math.min(c, 1)][k]);
                        else be.items().setStackInSlot(k, new ItemStack(it));
                    }
                else ModTek.LOGGER.error("[FOTO] sem gabinete em {}", at[c]);
        })));
        SHOTS.add(new Shot("limpa", 40, () -> {                                     // ligados so aos olhos do cliente
            for (BlockPos b : BlockPos.betweenClosed(new BlockPos(0, Y, 0), desk.offset(1, 1, 1))) {
                var st = mc().level.getBlockState(b);
                for (var prop : new net.minecraft.world.level.block.state.properties.BooleanProperty[]{com.modtek.datacenter.PcCaseBlock.POWERED, com.modtek.datacenter.PcMonitorBlock.ACTIVE})
                    if (st.hasProperty(prop)) mc().level.setBlock(b.immutable(), st.setValue(prop, true), 19);
            }
        }));
        for (int i = 0; i < 3; i++) for (int yaw : new int[]{-45, 45, 150}) {
            BlockPos at = new BlockPos(i * 6, Y, 0);
            SHOTS.add(new Shot("pc_" + ids[i] + "_" + (yaw + 180), 30, () -> camera(Vec3.atBottomCenterOf(at).add(0, .5, 0), 2.3, yaw, .8)));
        }
        for (int yaw : new int[]{-35, 35}) SHOTS.add(new Shot("pc_mesa_" + (yaw + 180), 30, () -> camera(new Vec3(41, Y + 1, 1), 3.4, yaw, 1.3)));
    }

    /** Os nove de armazenamento e energia: vazios e depois cheios. */
    private static void storage() {
        String[] ids = {"item_drum", "item_drum_large", "fluid_tank", "energy_cube_t1", "energy_cube_t2", "energy_cube_t3", "energy_cube_t4", "creative_source", "holo_projector"};
        closeups(ids);
        SHOTS.add(new Shot("limpa", 40, () -> server(p -> {
            var l = p.serverLevel();
            for (int i = 0; i < ids.length; i++) {
                var be = l.getBlockEntity(new BlockPos(i * 6, Y, 0));
                if (be instanceof com.modtek.core.logistics.ItemDrumBlockEntity d) {
                    for (int k = 0; k < (i == 0 ? 40 : 200); k++) d.insertItem(0, new ItemStack(i == 0 ? Items.DIAMOND : Items.IRON_INGOT, 64), false);
                }
                if (be instanceof com.modtek.core.logistics.FluidTankBlockEntity t)
                    t.tank().fill(new net.minecraftforge.fluids.FluidStack(net.minecraft.world.level.material.Fluids.WATER, com.modtek.core.logistics.FluidTankBlockEntity.CAPACITY * 6 / 10), net.minecraftforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
                if (be instanceof com.modtek.core.energy.EnergyCubeBlockEntity c) {
                    var tag = c.saveWithoutMetadata();
                    tag.putInt("Energy", (int) (c.capacity() * .8));
                    c.load(tag);
                }
            }
        })));
        for (int i = 0; i < 7; i++) {
            BlockPos at = new BlockPos(i * 6, Y, 0);
            SHOTS.add(new Shot("estoque_" + ids[i], 30, () -> camera(Vec3.atBottomCenterOf(at).add(0, .5, 0), 2.4, 30, .9)));
        }
    }

    private static void network() {
        String[] ids = {"ai_terminal", "datacenter_rack", "datacenter_ups", "rack_cooler", "network_router", "infinite_network_core", "uplink_antenna", "security_camera"};
        closeups(ids);
        SHOTS.add(new Shot("limpa", 40, () -> server(p -> {
            var l = p.serverLevel();
            for (int i = 0; i < ids.length; i++) {
                var be = l.getBlockEntity(new BlockPos(i * 6, Y, 0));
                if (be instanceof com.modtek.ai.AiTerminalBlockEntity t) t.installCore(new ItemStack(ModItems.AI_CORE.get()));
                if (be instanceof com.modtek.datacenter.DatacenterUpsBlockEntity u)
                    u.getCapability(net.minecraftforge.common.capabilities.ForgeCapabilities.ENERGY, null).ifPresent(e -> { for (int k = 0; k < 4000 && e.getEnergyStored() < e.getMaxEnergyStored() * .8; k++) e.receiveEnergy(Integer.MAX_VALUE / 2, false); });
                if (be instanceof com.modtek.datacenter.DatacenterRackBlockEntity r) {
                    String[] parts = {"motherboard_item", "cpu_tier1", "cpu_tier2", "ram_16gb", "ram_16gb", "ram_16gb", "ram_16gb", "gpu_16gb", "gpu_64gb", "drive_500gb", "drive_500gb"};
                    for (int k = 0; k < parts.length; k++) {
                        Item it = ForgeRegistries.ITEMS.getValue(ModTek.id(parts[k]));
                        if (it == null || it == Items.AIR) ModTek.LOGGER.error("[FOTO] item errado {}", parts[k]);
                        else r.items().setStackInSlot(k, new ItemStack(it));
                    }
                }
            }
        })));
        for (int i = 0; i < ids.length; i++) {                                       // ligados so aos olhos do cliente: o servidor nao tem rede montada aqui
            BlockPos at = new BlockPos(i * 6, Y, 0);
            for (int side = 0; side < 2; side++) {
                int yaw = side == 0 ? 30 : 150;
                if (side == 1 && i != 6 && i != 7 && i != 2) continue;
                SHOTS.add(new Shot("rede_" + ids[i] + (side == 0 ? "" : "_costas"), 30, () -> {
                    var st = mc().level.getBlockState(at);
                    for (var prop : new net.minecraft.world.level.block.state.properties.BooleanProperty[]{com.modtek.ai.AiTerminalBlock.ONLINE, com.modtek.datacenter.DcMachineBlock.ACTIVE, com.modtek.datacenter.DatacenterRackBlock.POWERED})
                        if (st.hasProperty(prop)) st = st.setValue(prop, true);
                    mc().level.setBlock(at, st, 19);
                    camera(Vec3.atBottomCenterOf(at).add(0, .75, 0), 2.7, yaw, .9);
                }));
            }
        }
    }

    private static void closeups(String... ids) {
        SHOTS.add(new Shot("limpa", 40, () -> server(p -> {
            prepare(p);
            p.serverLevel().setDayTime(3500);
            for (int i = 0; i < ids.length; i++) {
                Item it = net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(ModTek.id(ids[i]));
                if (it == null || it == Items.AIR) ModTek.LOGGER.error("[FOTO] item errado {}", ids[i]);
                else place(p, new BlockPos(i * 6, Y, 0), it);
            }
        })));
        for (int i = 0; i < ids.length; i++) {
            Vec3 at = new Vec3(i * 6 + .5, Y + (ids[i].equals("wind_turbine") ? 1.4 : .6), .5);
            double dist = ids[i].equals("wind_turbine") ? 4.6 : 2.7;
            SHOTS.add(new Shot("perto_" + ids[i], 12, () -> camera(at, dist, 30, 1.3)));
        }
    }

    /** A bancada vista de fora e todos os itens do mod, como no inventario. */
    private static void showcase() {
        BlockPos at = new BlockPos(0, Y, 0);
        server(p -> {
            prepare(p);
            place(p, at, ModItems.NEURAL_BENCH.get());
        });
        SHOTS.add(new Shot("bancada_chao", 70, () -> {
            camera(new Vec3(12.5, Y + .3, .5), 3.6, 10, 1.7);
            server(p -> {
                p.serverLevel().setDayTime(13200);
                String[] ids = {"ai_core", "chip_sentinel", "core_arc", "module_plasma", "piezo_crystal", "exotic_isotope", "titanium_ingot", "neural_drive", "chip_chaotic", "copper_plate"};
                for (int i = 0; i < ids.length; i++) {
                    var d = new net.minecraft.world.entity.item.ItemEntity(p.serverLevel(), 10.7 + i % 5 * .9, Y + .1, i / 5 * 1.1, new ItemStack(ForgeRegistries.ITEMS.getValue(ModTek.id(ids[i]))), 0, 0, 0);
                    d.setNeverPickUp();
                    p.serverLevel().addFreshEntity(d);
                }
            });
        }));
        SHOTS.add(new Shot("bancada_fora_a", 60, () -> camera(new Vec3(.5, Y + .9, .5), 3.2, 28, 1.3)));
        SHOTS.add(new Shot("bancada_fora_b", 20, () -> camera(new Vec3(.5, Y + .9, .5), 3.0, -35, .7)));
        java.util.List<Item> all = net.minecraftforge.registries.ForgeRegistries.ITEMS.getEntries().stream().filter(e -> e.getKey().location().getNamespace().equals("modtek")).map(java.util.Map.Entry::getValue).toList();
        for (int page = 0; page * 84 < all.size(); page++) {
            java.util.List<Item> part = all.subList(page * 84, Math.min(all.size(), page * 84 + 84));
            SHOTS.add(new Shot("bancada_itens_" + page, 12, () -> mc().setScreen(new net.minecraft.client.gui.screens.Screen(net.minecraft.network.chat.Component.empty()) {
                @Override
                public void render(net.minecraft.client.gui.GuiGraphics g, int mx, int my, float pt) {
                    g.fill(0, 0, width, height, 0xFF8B8B8B);
                    float k = Math.min(width / (14 * 18f), height / (6 * 18f));
                    g.pose().pushPose();
                    g.pose().scale(k, k, 1);
                    for (int i = 0; i < part.size(); i++) g.renderItem(new ItemStack(part.get(i)), i % 14 * 18 + 1, i / 14 * 18 + 1);
                    g.pose().popPose();
                }
            })));
        }
    }

    /** Uma foto por etapa, sem jogar tudo: o servidor deixa o trabalho pronto ate ali. */
    private static void benchQuick() {
        BlockPos at = new BlockPos(0, Y, 0);
        server(p -> {
            prepare(p);
            place(p, at, ModItems.NEURAL_BENCH.get());
        });
        java.util.function.Consumer<Consumer<com.modtek.ai.bench.NeuralBenchBlockEntity>> each = c -> {
            for (int x = -4; x < 5; x++) if (mc().level.getBlockEntity(at.offset(x, 0, 0)) instanceof com.modtek.ai.bench.NeuralBenchBlockEntity b) c.accept(b);
        };
        SHOTS.add(new Shot("bancada_nada", 30, () -> camera(new Vec3(.5, Y + 1, .5), 4.5, 20, 1.4)));
        String[] jobs = {"CORE 0", "CORE 1", "CORE 2", "CORE 3", "CORE 4", "CORE 5", "CORE 6", "CORE 7", "SENTINEL 3", "SENTINEL 4"};
        for (String j : jobs) {
            String[] q = j.split(" ");
            SHOTS.add(new Shot("bancada_z", 12, () -> {
                mc().setScreen(null);
                server(p -> {
                    for (int x = -4; x < 5; x++) if (p.serverLevel().getBlockEntity(at.offset(x, 0, 0)) instanceof com.modtek.ai.bench.NeuralBenchBlockEntity b) {
                        var t = b.saveWithoutMetadata();
                        t.putInt("Energy", 40_000);
                        t.putInt("Acid", 7);
                        t.putString("Project", q[0]);
                        t.putInt("Step", Integer.parseInt(q[1]));
                        t.putBoolean("Begun", true);
                        t.putIntArray("Scores", new int[8]);
                        b.load(t);
                        p.serverLevel().sendBlockUpdated(b.getBlockPos(), b.getBlockState(), b.getBlockState(), 3);
                    }
                });
            }));
            SHOTS.add(new Shot("bancada_z", 460, () -> each.accept(com.modtek.ai.bench.client.BenchPilot::only)));
        }
        EACH_TICK.add(() -> {
            if (index > 0 && com.modtek.ai.bench.client.BenchPilot.finished() && timer > 40 && com.modtek.ai.bench.client.BenchPilot.snap == null) {
                timer = 9999;
                com.modtek.ai.bench.client.BenchPilot.end();
            }
        });
    }

    // ------------------------------------------------------------------ Bancada Neural, jogada inteira por um piloto
    private static void bench() {
        BlockPos at = new BlockPos(0, Y, 0);
        server(p -> {
            prepare(p);
            for (int x = -6; x < 7; x++) for (int y = 0; y < 5; y++) p.serverLevel().setBlockAndUpdate(at.offset(x, y, 1), net.minecraft.world.level.block.Blocks.DEEPSLATE_TILES.defaultBlockState());
            place(p, at, ModItems.NEURAL_BENCH.get());
            for (int x = -4; x < 5; x++) if (p.serverLevel().getBlockEntity(at.offset(x, 0, 0)) instanceof com.modtek.ai.bench.NeuralBenchBlockEntity b) b.energy().setStored(40_000);
        });
        SHOTS.add(new Shot("bancada_fora", 60, () -> camera(new Vec3(.5, Y + 1, .5), 4.5, 20, 1.4)));
        String[] runs = {"CORE", "SENTINEL"};
        for (String r : runs) SHOTS.add(new Shot("bancada_fim_" + r.toLowerCase(java.util.Locale.ROOT), 2200, () -> {
            for (int x = -4; x < 5; x++) if (mc().level.getBlockEntity(at.offset(x, 0, 0)) instanceof com.modtek.ai.bench.NeuralBenchBlockEntity b) {
                com.modtek.ai.bench.client.BenchPilot.clumsy = !r.equals("CORE");
                com.modtek.ai.bench.client.BenchPilot.begin(b, com.modtek.ai.bench.BenchProject.valueOf(r));
            }
        }));
        EACH_TICK.add(() -> {
            if (index > 0 && com.modtek.ai.bench.client.BenchPilot.finished() && timer > 40) {
                timer = 9999;
                com.modtek.ai.bench.client.BenchPilot.end();
            }
        });
        SHOTS.add(new Shot("bancada_itens", 30, () -> {
            mc().setScreen(null);
            server(p -> { for (Item i : new Item[]{ModItems.NEURAL_BENCH.get(), ModItems.AI_CORE.get(), ModItems.CHIP_SENTINEL.get()}) p.getInventory().add(new ItemStack(i)); });
            mc().options.hideGui = false;
        }));
    }

    /** As maquinas novas da fabrica ao lado de duas antigas, com energia, de frente, de costas e de noite. */
    private static void newMachines() {
        String[] ids = {"mechanical_saw", "mechanical_drill", "mechanical_harvester", "quarry", "warehouse", "warehouse_shelf", "animal_pen", "mob_grinder", "robot_arm", "hw_bench",
                "auto_assembler", "mechanical_arm", "conveyor", "belt_press", "belt_saw", "belt_splitter", "belt_filter", "belt_lift", "belt_bridge", "farm_station", "factory_brain",
                "cnc_lathe", "arc_cutter", "resonant_hammer", "induction_furnace", "atomized_engine", "wind_turbine", "peltier_generator", "piezo_generator",
                "laser_quarry", "matter_synthesizer", "acid_recycler", "cryo_plant", "leaching_vat", "drone_dock", "transport_pad", "engineering_workbench"};
        int x0 = 60, gap = 5;
        SHOTS.add(new Shot("limpa", 80, () -> server(p -> {
            prepare(p);
            ServerLevel l = p.serverLevel();
            for (int x = -4; x <= ids.length * gap + 2; x++)
                for (int z = -8; z <= 14; z++) l.setBlock(new BlockPos(x0 + x, Y - 1, z), Blocks.SMOOTH_STONE.defaultBlockState(), 2);
            for (int i = 0; i < ids.length; i++) {
                Item it = ForgeRegistries.ITEMS.getValue(ModTek.id(ids[i]));
                BlockPos at = new BlockPos(x0 + i * gap, Y, 0);
                if (it == null || it == Items.AIR) ModTek.LOGGER.error("[FOTO] item errado {}", ids[i]);
                else place(p, at, it);
                if (ids[i].equals("quarry")) l.setBlock(at.below(), Blocks.CHEST.defaultBlockState(), 3);     // onde guardar o que cavar
                if (ids[i].equals("atomized_engine")) place(p, at.west(), ModItems.ENERGY_CUBE_T3.get());           // quem gasta o que ele gera
                else feed(l, at);
            }
        })));
        for (int i = 0; i < ids.length; i++) {
            BlockPos at = new BlockPos(x0 + i * gap, Y, 0);
            Vec3 c = new Vec3(at.getX() + (ids[i].equals("induction_furnace") || ids[i].equals("engineering_workbench") ? 0 : .5), Y + (ids[i].equals("wind_turbine") ? 1.4 : .7), .5);
            double dist = ids[i].equals("wind_turbine") ? 5 : ids[i].equals("induction_furnace") || ids[i].equals("resonant_hammer") || ids[i].equals("engineering_workbench") ? 3.7 : ids[i].equals("hw_bench") || ids[i].equals("farm_station") ? 4.2 : 2.9;
            boolean motor = ids[i].equals("atomized_engine");
            SHOTS.add(new Shot("nova_" + ids[i] + "_a", 20, () -> {
                if (!motor) server(p -> feed(p.serverLevel(), at));
                camera(c, dist, 35, 1.4);
            }));
            SHOTS.add(new Shot("nova_" + ids[i] + "_b", 20, () -> camera(c, dist, 215, 1.4)));
        }
        Vec3 cava = new Vec3(x0 + 3 * gap + .5, Y + 1, 6);                                              // a pedreira inteira
        SHOTS.add(new Shot("nova_pedreira_a", 40, () -> camera(cava, 12, 35, 5)));
        SHOTS.add(new Shot("nova_pedreira_b", 40, () -> camera(cava, 9, 160, 6)));
        String[] megas = {"mega_press", "mega_crusher", "mega_furnace"};
        SHOTS.add(new Shot("nova_megas", 100, () -> {
            server(p -> {
                ServerLevel l = p.serverLevel();
                for (int x = -6; x <= 24; x++) for (int z = -38; z <= -18; z++) l.setBlock(new BlockPos(x0 + x, Y - 1, z), Blocks.SMOOTH_STONE.defaultBlockState(), 2);
                for (int i = 0; i < megas.length; i++) {
                    BlockPos at = new BlockPos(x0 + i * 8, Y, -28);
                    l.setBlock(at, ForgeRegistries.BLOCKS.getValue(ModTek.id(megas[i])).defaultBlockState().setValue(com.modtek.automation.MegaMachineBlock.FACING, Direction.NORTH), 3);
                    for (BlockPos c : com.modtek.automation.MegaMachineBlockEntity.casings(at, Direction.SOUTH)) l.setBlock(c, ModBlocks.INDUSTRIAL_CASING.get().defaultBlockState(), 3);
                    feed(l, at);
                }
                l.setBlock(new BlockPos(x0 + 20, Y, -29), ModBlocks.INDUSTRIAL_CASING.get().defaultBlockState(), 3);
            });
            camera(new Vec3(x0 + 9, Y + 2, -26.5), 15, 20, 4);
        }));
        for (int i = 0; i < megas.length; i++) {
            BlockPos at = new BlockPos(x0 + i * 8, Y, -28);
            Vec3 c = new Vec3(at.getX() + .5, Y + 2.2, -26.5);
            SHOTS.add(new Shot("nova_" + megas[i] + "_a", 45, () -> { server(p -> feed(p.serverLevel(), at)); camera(c, 6.6, 32, 1.6); }));
            SHOTS.add(new Shot("nova_" + megas[i] + "_b", 33, () -> camera(c, 6.6, 215, 2.2)));
        }
        cables();
        BlockPos fila = new BlockPos(x0 + 8, Y, 10);
        SHOTS.add(new Shot("estantes", 60, () -> {
            server(p -> {
                ServerLevel l = p.serverLevel();
                Item[] cheio = {Items.IRON_INGOT, Items.GOLD_INGOT, Items.APPLE, Items.OAK_LOG, Items.REDSTONE, Items.DIAMOND, Items.BREAD, Items.COPPER_INGOT};
                for (int i = 0; i < 4; i++) place(p, fila.offset(i, 0, 0), ModItems.WAREHOUSE_SHELF.get());
                place(p, fila.offset(4, 0, 0), ModItems.WAREHOUSE.get());
                for (int i = 0; i < 4; i++) {
                    BlockEntity be = l.getBlockEntity(fila.offset(i, 0, 0));
                    int n = i;
                    if (be != null) be.getCapability(ForgeCapabilities.ITEM_HANDLER, null).ifPresent(h -> {
                        for (int s = 0; s < 8; s++) h.insertItem(s, new ItemStack(cheio[(s + n) % cheio.length], 16 + s), false);
                    });
                }
            });
            camera(new Vec3(fila.getX() + 2.5, Y + .6, 10.5), 4.2, 20, 1.3);
        }));
        List<String> ordem = List.of(ids);                                                            // o lote 3 trabalhando de verdade
        java.util.function.Function<String, BlockPos> onde = id -> new BlockPos(x0 + ordem.indexOf(id) * gap, Y, 0);
        EACH_TICK.add(() -> server(p -> {
            ServerLevel l = p.serverLevel();
            for (String id : new String[]{"cnc_lathe", "arc_cutter", "resonant_hammer"}) {
                if (!(l.getBlockEntity(onde.apply(id)) instanceof com.modtek.machines.shaping.ShapingMachineBlockEntity m)) continue;
                m.getCapability(ForgeCapabilities.ENERGY, Direction.UP).ifPresent(en -> en.receiveEnergy(1000, false));
                int in = com.modtek.machines.shaping.ShapingMachineBlockEntity.IN, tool = com.modtek.machines.shaping.ShapingMachineBlockEntity.TOOL;
                if (m.items().getStackInSlot(in).getCount() < 4) m.items().setStackInSlot(in, new ItemStack(id.equals("arc_cutter") ? ForgeRegistries.ITEMS.getValue(ModTek.id("iron_plate")) : id.equals("cnc_lathe") ? Items.COPPER_INGOT : Items.BLAZE_ROD, 32));
                if (m.items().getStackInSlot(tool).isEmpty()) m.items().setStackInSlot(tool, new ItemStack(id.equals("cnc_lathe") ? ModItems.LATHE_BIT_STEEL.get() : id.equals("arc_cutter") ? ModItems.ELECTRODE_GRAPHITE.get() : ModItems.RESONATOR_CRYSTAL.get()));
                m.items().setStackInSlot(com.modtek.machines.shaping.ShapingMachineBlockEntity.OUT, ItemStack.EMPTY);
            }
            if (l.getBlockEntity(onde.apply("induction_furnace")) instanceof com.modtek.machines.furnace.InductionFurnaceBlockEntity q && q.master() != null) {
                var f = q.master();
                f.getCapability(ForgeCapabilities.ENERGY, Direction.UP).ifPresent(en -> en.receiveEnergy(4000, false));
                f.items().setStackInSlot(com.modtek.machines.furnace.InductionFurnaceBlockEntity.SLOT_A, new ItemStack(Items.COPPER_INGOT, 16));
                f.items().setStackInSlot(com.modtek.machines.furnace.InductionFurnaceBlockEntity.SLOT_B, new ItemStack(ModItems.ZINC_INGOT.get(), 16));
                f.items().setStackInSlot(com.modtek.machines.furnace.InductionFurnaceBlockEntity.SLOT_MOLD, new ItemStack(ModItems.INGOT_MOLD.get()));
                f.items().setStackInSlot(com.modtek.machines.furnace.InductionFurnaceBlockEntity.SLOT_OUT, ItemStack.EMPTY);
            }
            BlockEntity motor = l.getBlockEntity(onde.apply("atomized_engine"));
            if (motor != null) motor.getCapability(ForgeCapabilities.ITEM_HANDLER, Direction.UP).ifPresent(h -> h.insertItem(0, new ItemStack(ModItems.PURE_FUEL.get()), false));
            if (l.getBlockEntity(onde.apply("wind_turbine")) instanceof com.modtek.machines.wind.WindTurbineBlockEntity t && t.items().getStackInSlot(0).isEmpty()) t.items().setStackInSlot(0, new ItemStack(ModItems.AXIAL_BEARING_T3.get()));
            if (l.getBlockEntity(onde.apply("piezo_generator")) instanceof com.modtek.machines.piezo.PiezoGeneratorBlockEntity z && z.items().getStackInSlot(0).isEmpty()) z.items().setStackInSlot(0, new ItemStack(ModItems.PIEZO_CRYSTAL.get()));
        }));
        EACH_TICK.add(() -> server(p -> {                                                             // o lote 4
            ServerLevel l = p.serverLevel();
            for (String id : new String[]{"laser_quarry", "matter_synthesizer", "acid_recycler", "cryo_plant", "leaching_vat", "drone_dock"}) {
                if (!(l.getBlockEntity(onde.apply(id)) instanceof com.modtek.core.machine.UtilityMachine m)) continue;
                m.getCapability(ForgeCapabilities.ENERGY, Direction.UP).ifPresent(en -> en.receiveEnergy(20_000, false));
                net.minecraft.world.level.material.Fluid fluid = id.equals("acid_recycler") ? com.modtek.core.ModFluids.SPENT_ACID.get() : id.equals("leaching_vat") ? com.modtek.core.ModFluids.INDUSTRIAL_ACID.get() : Fluids.WATER;
                m.getCapability(ForgeCapabilities.FLUID_HANDLER, Direction.UP).ifPresent(q -> q.fill(new FluidStack(fluid, 1000), IFluidHandler.FluidAction.EXECUTE));
                net.minecraft.world.level.material.Fluid sai = id.equals("acid_recycler") ? com.modtek.core.ModFluids.INDUSTRIAL_ACID.get() : id.equals("leaching_vat") ? com.modtek.core.ModFluids.SPENT_ACID.get() : com.modtek.core.ModFluids.CRYO_COOLANT.get();
                for (Direction d : Direction.values())                                                 // a saida para na metade, senao a maquina enche e para
                    m.getCapability(ForgeCapabilities.FLUID_HANDLER, d).ifPresent(q -> {
                        for (int k = 0; k < q.getTanks(); k++)
                            if (q.getFluidInTank(k).getFluid().isSame(sai) && q.getFluidInTank(k).getAmount() > q.getTankCapacity(k) / 2)
                                q.drain(new FluidStack(sai, q.getFluidInTank(k).getAmount() - q.getTankCapacity(k) / 2), IFluidHandler.FluidAction.EXECUTE);
                    });
                if (id.equals("cryo_plant") && m.items().getStackInSlot(0).isEmpty()) m.items().setStackInSlot(0, new ItemStack(Items.PACKED_ICE, 64));
                if (id.equals("laser_quarry"))
                    for (int k = 0; k < 6; k++) l.setBlock(onde.apply(id).offset(k - 3, -2, 2), Blocks.IRON_ORE.defaultBlockState(), 2);
                if (id.equals("leaching_vat")) {
                    if (m.items().getStackInSlot(0).isEmpty()) m.items().setStackInSlot(0, new ItemStack(Items.RAW_COPPER, 32));
                    m.items().setStackInSlot(1, ItemStack.EMPTY);
                }
                if (id.equals("matter_synthesizer")) {
                    if (m.items().getStackInSlot(0).isEmpty()) m.items().setStackInSlot(0, new ItemStack(Items.DIAMOND));
                    if (m.items().getStackInSlot(1).isEmpty()) m.items().setStackInSlot(1, new ItemStack(ModItems.EXOTIC_ISOTOPE.get(), 8));
                    m.items().setStackInSlot(2, ItemStack.EMPTY);
                }
            }
        }));
        BlockPos farm = new BlockPos(x0 + 20, Y, 6), pad = onde.apply("transport_pad");
        SHOTS.add(new Shot("farm_portico", 160, () -> {
            server(p -> {
                ServerLevel l = p.serverLevel();
                if (l.getBlockEntity(pad) instanceof com.modtek.core.transport.TransportPadBlockEntity a) {
                    place(p, pad.south(3), ModItems.TRANSPORT_PAD.get());
                    a.setLink(pad.south(3));
                }
                place(p, farm, ModItems.FARM_STATION.get());
                for (int i = 1; i <= 6; i++) {
                    l.setBlock(farm.south(i), ModBlocks.FARM_RAIL.get().defaultBlockState(), 3);
                    for (int c = 1; c <= 3; c++) {
                        l.setBlock(farm.south(i).west(c).below(), Blocks.FARMLAND.defaultBlockState(), 2);
                        l.setBlock(farm.south(i).west(c), ((net.minecraft.world.level.block.CropBlock) Blocks.WHEAT).getStateForAge(7), 2 | 16);
                    }
                }
                if (l.getBlockEntity(farm) instanceof com.modtek.core.machine.UtilityMachine m) {
                    m.items().setStackInSlot(0, new ItemStack(ModItems.FARM_HEAD_BLADE.get()));
                    m.items().setStackInSlot(1, new ItemStack(ModItems.FARM_HEAD_PLANTER.get()));
                    m.items().setStackInSlot(3, new ItemStack(Items.WHEAT_SEEDS, 64));
                }
                feed(l, farm);
            });
            camera(new Vec3(farm.getX() - 1.5, Y + .8, 9.5), 5.6, 35, 2.4);
        }));
        BlockPos alto = new BlockPos(x0 + 80, 130, 8);                                                // vento de verdade so no alto
        SHOTS.add(new Shot("turbina_girando", 160, () -> {
            server(p -> {
                for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) p.serverLevel().setBlock(alto.offset(x, -1, z), Blocks.SMOOTH_STONE.defaultBlockState(), 3);
                place(p, alto, ModItems.WIND_TURBINE.get());
                if (p.serverLevel().getBlockEntity(alto) instanceof com.modtek.machines.wind.WindTurbineBlockEntity t) t.items().setStackInSlot(0, new ItemStack(ModItems.AXIAL_BEARING_T3.get()));
            });
            camera(new Vec3(alto.getX() + .5, 131.4, 8.5), 4.4, 35, 1.4);
        }));
        BlockPos celula = onde.apply("peltier_generator").offset(0, 0, 8);
        SHOTS.add(new Shot("peltier_ligada", 120, () -> {
            server(p -> {
                place(p, celula, ModItems.PELTIER_GENERATOR.get());
                p.serverLevel().setBlock(celula.north(), Blocks.MAGMA_BLOCK.defaultBlockState(), 3);
                p.serverLevel().setBlock(celula.south(), Blocks.BLUE_ICE.defaultBlockState(), 3);
            });
            camera(new Vec3(celula.getX() + .5, Y + .6, 8.5), 3.2, 80, 1.5);
        }));
        BlockPos linha = new BlockPos(x0 + 40, Y, 8);                                                 // o Cerebro comandando uma linha de bracos
        Direction leste = Direction.EAST;
        SHOTS.add(new Shot("cerebro_linha", 200, () -> {
            server(p -> {
                ServerLevel l = p.serverLevel();
                for (int i = 0; i < 6; i++) l.setBlock(linha.offset(i, 0, 2), com.modtek.core.ModBlocks.CONVEYOR.get().defaultBlockState().setValue(com.modtek.core.logistics.ConveyorBlock.FACING, leste), 3);
                l.setBlock(linha.offset(6, 0, 2), Blocks.BARREL.defaultBlockState(), 3);
                place(p, linha.offset(2, 0, 0), ModItems.FACTORY_BRAIN.get());
                Item[] faz = {Items.BUCKET, Items.IRON_BARS};
                for (int i = 0; i < 2; i++) {
                    l.setBlock(linha.offset(i * 4, 0, 0), Blocks.BARREL.defaultBlockState(), 3);
                    if (l.getBlockEntity(linha.offset(i * 4, 0, 0)) instanceof net.minecraft.world.Container c) for (int k = 0; k < 9; k++) c.setItem(k, new ItemStack(Items.IRON_INGOT, 64));
                    place(p, linha.offset(i * 4, 0, 1), ModItems.ROBOT_ARM.get());
                    if (l.getBlockEntity(linha.offset(i * 4, 0, 1)) instanceof com.modtek.factory.RobotArmBlockEntity a) a.setCraft(new ItemStack(faz[i]));
                }
                if (l.getBlockEntity(linha.offset(2, 0, 0)) instanceof com.modtek.factory.FactoryBrainBlockEntity b) {
                    Item[] sabe = {Items.BUCKET, ModItems.CONTROL_BOARD.get(), Items.IRON_BARS, ModItems.DRIVE_MOTOR.get(), ModItems.SERVO_MOTOR.get()};
                    int[] vezes = {2_000, 640, 180, 45, 8};
                    for (int i = 0; i < sabe.length; i++) for (int k = 0; k < vezes[i]; k++) b.learn(sabe[i], List.of());
                }
            });
            camera(new Vec3(linha.getX() + 2.8, Y + .8, 9.4), 4.6, 200, 2.2);
        }));
        EACH_TICK.add(() -> server(p -> {
            for (int x = 0; x < 6; x++) for (int z = 0; z < 3; z++) {
                BlockEntity be = p.serverLevel().getBlockEntity(linha.offset(x, 0, z));
                if (be != null) be.getCapability(ForgeCapabilities.ENERGY, Direction.UP).ifPresent(en -> en.receiveEnergy(1000, false));
            }
        }));
        SHOTS.add(new Shot("cerebro_perto", 30, () -> camera(new Vec3(linha.getX() + 2.5, Y + 1, 8.5), 2.6, 205, 1)));
        SHOTS.add(new Shot("cerebro_tela", 30, () -> com.modtek.factory.client.FactoryBrainScreen.open(linha.offset(2, 0, 0))));
        SHOTS.add(new Shot("cerebro_fecha", 5, () -> mc().setScreen(null)));
        Vec3 meio = new Vec3(x0 + (ids.length - 1) * gap / 2.0 + .5, Y + 1, .5);
        SHOTS.add(new Shot("todas_dia", 60, () -> camera(meio, 17, 12, 8)));
        SHOTS.add(new Shot("todas_noite", 80, () -> {
            camera(meio, 17, -12, 8);
            server(p -> p.serverLevel().setDayTime(18000));
        }));
    }

    private static void camera(Vec3 at, double dist, double side, double up) {
        double a = Math.toRadians(side);
        Vec3 eye = at.add(Math.sin(a) * dist, up, -Math.cos(a) * dist), d = at.subtract(eye);
        float yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z)), pitch = (float) -Math.toDegrees(Math.atan2(d.y, Math.hypot(d.x, d.z)));
        mc().options.setCameraType(CameraType.FIRST_PERSON);
        mc().options.hideGui = true;
        server(p -> {
            p.getAbilities().flying = true;
            p.onUpdateAbilities();
            p.connection.teleport(eye.x, eye.y - 1.62, eye.z, yaw, pitch);
        });
    }

    static void place(ServerPlayer p, BlockPos at, Item item) {
        ServerLevel l = p.serverLevel();
        float yaw = p.getYRot();
        p.setYRot(0);                                                          // olha para o sul: a frente fica para o norte
        ItemStack s = new ItemStack(item);
        ((BlockItem) item).place(new BlockPlaceContext(l, p, InteractionHand.MAIN_HAND, s, new BlockHitResult(Vec3.atBottomCenterOf(at), Direction.UP, at.below(), false)));
        p.setYRot(yaw);
    }

    static void feed(ServerLevel l, BlockPos at) {
        BlockEntity be = l.getBlockEntity(at);
        if (be == null) return;
        for (Direction d : new Direction[]{null, Direction.UP, Direction.NORTH, Direction.EAST}) {
            be.getCapability(ForgeCapabilities.ENERGY, d).ifPresent(en -> { for (int i = 0; i < 40; i++) en.receiveEnergy(1_000_000, false); });
            be.getCapability(ForgeCapabilities.FLUID_HANDLER, d).ifPresent(f -> f.fill(new FluidStack(Fluids.WATER, 8000), IFluidHandler.FluidAction.EXECUTE));
            be.getCapability(ForgeCapabilities.ITEM_HANDLER, d).ifPresent(it -> {
                for (int s = 0; s < it.getSlots(); s++) for (Item i : new Item[]{Items.IRON_INGOT, Items.RAW_IRON, Items.QUARTZ, Items.BLUE_ICE, ModItems.PIEZO_CRYSTAL.get(), ModItems.AXIAL_BEARING_T3.get(), ModItems.BRASS_INGOT.get()})
                    if (it.getStackInSlot(s).isEmpty() && it.isItemValid(s, new ItemStack(i))) it.insertItem(s, new ItemStack(i, Math.min(16, i.getMaxStackSize())), false);
            });
        }
    }

    private static BlockEntity build(ServerLevel l, BlockPos at, Block controller) throws ReflectiveOperationException {
        l.setBlock(at, controller.defaultBlockState(), 3);
        BlockEntity be = l.getBlockEntity(at);
        Method check = null;
        for (Method m : be.getClass().getDeclaredMethods()) if (m.getName().equals("check")) check = m;
        check.setAccessible(true);
        for (int i = 0; i < 300; i++) {
            Object[] lists = new Object[check.getParameterCount()];
            for (int k = 0; k < lists.length; k++) lists[k] = new ArrayList<BlockPos>();
            Object problem = check.invoke(be, lists);
            if (problem == null) break;
            Method expected = problem.getClass().getMethod("expected"), pos = problem.getClass().getMethod("pos");
            expected.setAccessible(true);
            pos.setAccessible(true);
            Block want = (Block) expected.invoke(problem);
            l.setBlock((BlockPos) pos.invoke(problem), (want == null ? Blocks.AIR : want).defaultBlockState(), 3);
        }
        return be;
    }

    private static void press(BlockEntity be, int id) {
        for (Method m : be.getClass().getMethods()) if (m.getName().equals("pressButton") && m.getParameterCount() == 1) {
            try {
                m.invoke(be, id);
            } catch (ReflectiveOperationException ex) {
                ModTek.LOGGER.error("[FOTO] botao", ex);
            }
            return;
        }
    }

    private static void tickServer(BlockEntity be, ServerLevel l) {
        for (Method m : be.getClass().getMethods()) if (m.getName().equals("serverTick") && m.getParameterCount() == 1) {
            try {
                m.invoke(be, l);
            } catch (ReflectiveOperationException ex) {
                throw new IllegalStateException(ex);
            }
        }
    }

    private static void multiblock(int i, Block controller, int half, Fluid fluid, Item[] items, Block... ports) {
        String n = ForgeRegistries.BLOCKS.getKey(controller).getPath().replace("_controller", "");
        BlockPos at = new BlockPos(20 + i * 24, Y, -40);
        Vec3 c = Vec3.atCenterOf(at).add(0, half == 3 ? 1.5 : 2, half);
        double dist = half == 3 ? 12 : 8.5;
        SHOTS.add(new Shot("multi_" + n + "_parado", 30, () -> {
            camera(c, dist, 30, 2.5);
            server(p -> {
                ServerLevel l = p.serverLevel();
                floor(l, at.south(half), half + 3);
                try {
                    build(l, at, controller);
                } catch (ReflectiveOperationException ex) {
                    throw new IllegalStateException(ex);
                }
                BlockPos[] w = {at.west(), at.east(), at.south(half).west(half), at.west(2)};
                for (int k = 0; k < ports.length; k++) l.setBlock(w[k], ports[k].defaultBlockState(), 3);
            });
        }));
        Runnable start = () -> server(p -> {
            ServerLevel l = p.serverLevel();
            BlockEntity be = l.getBlockEntity(at);
            BlockEntity in = l.getBlockEntity(at.west());
            if (in != null) in.getCapability(ForgeCapabilities.FLUID_HANDLER, Direction.NORTH).ifPresent(f -> f.fill(new FluidStack(fluid, 16000), IFluidHandler.FluidAction.EXECUTE));
            be.getCapability(ForgeCapabilities.ITEM_HANDLER).ifPresent(x -> {});
            try {
                var h = (net.minecraftforge.items.ItemStackHandler) be.getClass().getMethod("items").invoke(be);
                for (int k = 0; k < items.length; k++) h.setStackInSlot(k, new ItemStack(items[k], Math.min(8, items[k].getMaxStackSize())));
            } catch (ReflectiveOperationException ex) {
                throw new IllegalStateException(ex);
            }
            for (int k = 0; k < 30; k++) tickServer(be, l);                     // carrega gas e agua antes de ligar
            press(be, 0);
            for (int k = 0; k < (half == 3 ? 0 : 1500); k++) tickServer(be, l);
            if (half == 3) {
                l.setBlock(at.west(2), ModBlocks.ACCELERATOR_ENERGY_IN.get().defaultBlockState(), 3);
                Runnable feed = () -> { if (l.getBlockEntity(at.west(2)) != null) l.getBlockEntity(at.west(2)).getCapability(ForgeCapabilities.ENERGY, Direction.NORTH).ifPresent(e -> e.receiveEnergy(10_000_000, false)); };
                for (int k = 0; k < 2500; k++) { feed.run(); tickServer(be, l); }
                EACH_TICK.add(() -> server(q -> feed.run()));
                press(be, 1);
            }
        });
        SHOTS.add(new Shot("multi_" + n + "_ligado", 90, () -> { start.run(); camera(c, dist, 30, 2.5); }));
        SHOTS.add(new Shot("multi_" + n + "_perto", 7, () -> camera(c.add(0, -0.8, -half), 3.2, -25, 0.8)));
        SHOTS.add(new Shot("multi_" + n + "_tras", 7, () -> camera(c.add(0, 1, 0), dist + 1.5, 205, 3)));
        SHOTS.add(new Shot("tela_" + n, 20, () -> { camera(c, dist, 0, 1); open(at); }));
        SHOTS.add(new Shot("limpa", 2, () -> mc().setScreen(null)));
    }

    private static void open(BlockPos at) {
        server(p -> {
            p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            p.connection.teleport(at.getX() + .5, at.getY(), at.getZ() - 2.5, 0, 10);
            var s = p.serverLevel().getBlockState(at);
            s.use(p.serverLevel(), p, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(at), Direction.NORTH, at, false));
        });
    }

    // ------------------------------------------------------------------ lista de fotos
    private static void plan() {
        List<Item> all = new ArrayList<>(), machines = new ArrayList<>(), plain = new ArrayList<>();
        for (Item i : ForgeRegistries.ITEMS) if (ForgeRegistries.ITEMS.getKey(i).getNamespace().equals(ModTek.MOD_ID)) {
            all.add(i);
            if (i instanceof BlockItem b) (b.getBlock() instanceof EntityBlock ? machines : plain).add(i);
        }
        for (int from = 0; from < all.size(); from += 84) {
            List<Item> page = all.subList(from, Math.min(all.size(), from + 84));
            SHOTS.add(new Shot("icones_" + from / 84, 5, () -> mc().setScreen(new IconSheet(page))));
        }
        SHOTS.add(new Shot("limpa", 2, () -> mc().setScreen(null)));
        SHOTS.add(new Shot("montagem", 120, () -> {
            camera(new Vec3(80, Y + 1, 45), 30, 0, 14);
            for (int k = 0; k < machines.size(); k++) {
                Item i = machines.get(k);
                BlockPos at = spot(k);
                server(p -> {
                    floor(p.serverLevel(), at, 4);
                    place(p, at, i);
                    feed(p.serverLevel(), at);
                });
            }
        }));
        int n = 0;
        for (Item i : machines) {
            BlockPos at = spot(n++);
            String id = ForgeRegistries.ITEMS.getKey(i).getPath();
            SHOTS.add(new Shot("maq_" + id, 7, () -> camera(Vec3.atCenterOf(at).add(0, 0.2, 0), 2.7, 35, 1.1)));
            BlockEntity peek = null;
            if (!(((BlockItem) i).getBlock() instanceof EntityBlock eb && (peek = eb.newBlockEntity(at, ((BlockItem) i).getBlock().defaultBlockState())) instanceof MenuProvider)
                    && !id.matches(".*(workbench|station|projector|library).*")) continue;
            SHOTS.add(new Shot("tela_" + id, 9, () -> {
                server(p -> feed(p.serverLevel(), at));
                BlockEntity be = mc().level.getBlockEntity(at);
                if (be instanceof MenuProvider || id.contains("workbench") || id.contains("station") || id.contains("projector") || id.contains("library")) open(at);
            }));
            SHOTS.add(new Shot("limpa", 2, () -> mc().setScreen(null)));
        }
        // blocos de construcao: paredes 3x3 lado a lado, 6 por foto
        for (int from = 0; from < plain.size(); from += 6) {
            List<Item> row = plain.subList(from, Math.min(plain.size(), from + 6));
            BlockPos at = new BlockPos(20 + from / 6 * 26, Y, -80);
            SHOTS.add(new Shot("bloco_" + from / 6, 26, () -> {
                camera(Vec3.atCenterOf(at).add(10, 0.2, 0), 9.5, 12, 1.2);
                server(p -> {
                    floor(p.serverLevel(), at.offset(10, 0, 0), 14);
                    for (int k = 0; k < row.size(); k++) for (int x = 0; x < 3; x++) for (int y = 0; y < 3; y++) place(p, at.offset(k * 4 - 1 + x, y, 0), row.get(k));
                });
            }));
            ModTek.LOGGER.info("[FOTO] bloco_{} = {}", from / 6, row);
        }
        multiblock(0, ModBlocks.CRYSTALLIZER_CONTROLLER.get(), 1, Fluids.WATER, new Item[]{Items.QUARTZ}, ModBlocks.CRYSTALLIZER_FLUID_IN.get(), ModBlocks.CRYSTALLIZER_ENERGY_PORT.get());
        multiblock(1, ModBlocks.ARC_REACTOR_CONTROLLER.get(), 1, Fluids.WATER, new Item[]{ModItems.ARGON_CANISTER.get()}, ModBlocks.ARC_REACTOR_COOLANT_PORT.get(), ModBlocks.ARC_REACTOR_ENERGY_PORT.get());
        multiblock(2, ModBlocks.SUPERCRITICAL_CONTROLLER.get(), 1, Fluids.WATER, new Item[]{ModItems.CO2_CANISTER.get()}, ModBlocks.SUPERCRITICAL_FLUID_PORT.get(), ModBlocks.SUPERCRITICAL_ENERGY_PORT.get());
        Fluid acid = ForgeRegistries.FLUIDS.getValue(new net.minecraft.resources.ResourceLocation("modtek", "industrial_acid"));
        multiblock(3, ModBlocks.ELECTROCHEM_CONTROLLER.get(), 1, acid, new Item[]{Items.GOLD_INGOT, Items.DIAMOND}, ModBlocks.ELECTROCHEM_FLUID_IN.get(), ModBlocks.ELECTROCHEM_ENERGY_PORT.get(), ModBlocks.ELECTROCHEM_FLUID_OUT.get());
        multiblock(4, ModBlocks.ACCELERATOR_CONTROLLER.get(), 3, Fluids.WATER, new Item[]{Items.QUARTZ}, ModBlocks.ACCELERATOR_COOLANT_PORT.get(), ModBlocks.ACCELERATOR_ENERGY_OUT.get());
        cables();
        creatures();
        fun();
        armor();
        hands();
        // conjunto, noite e FPS
        SHOTS.add(new Shot("geral_dia", 60, () -> camera(new Vec3(80, Y + 1, 30), 24, 20, 12)));
        SHOTS.add(new Shot("geral_noite", 60, () -> { server(p -> p.serverLevel().setDayTime(18000)); camera(new Vec3(80, Y + 1, 30), 24, 20, 12); }));
        SHOTS.add(new Shot("noite_multi", 40, () -> camera(new Vec3(56, Y + 2, -38), 22, 10, 5)));
        SHOTS.add(new Shot("fps_aquece_galeria", 60, () -> { server(p -> p.serverLevel().setDayTime(3500)); camera(new Vec3(80, Y + 1, 30), 24, 20, 12); fpsStart = System.nanoTime(); frames = 0; }));
        SHOTS.add(new Shot("fps_galeria", 100, () -> { fpsStart = System.nanoTime(); frames = 0; }));
        SHOTS.add(new Shot("fps_aquece_vazio", 60, () -> { camera(new Vec3(80, Y + 1, 500), 24, 20, 12); fpsStart = System.nanoTime(); frames = 0; }));
        SHOTS.add(new Shot("fps_vazio", 100, () -> { fpsStart = System.nanoTime(); frames = 0; }));
    }

    /** Uma linha de cada cabo e tubo, em todos os niveis, com maquina nas duas pontas, um T e uma subida. */
    private static void cables() {
        BlockPos at = new BlockPos(20, Y, 24);
        String[] lines = {"energy_cable", "energy_cable_t2", "energy_cable_t3", "energy_cable_t4", "item_pipe", "fluid_pipe", "network_cable", "network_cable_t2", "network_cable_t3", "network_cable_t4",
                "fiber_optic_cable", "fiber_optic_cable_t2", "fiber_optic_cable_t3", "fiber_optic_cable_t4"};
        SHOTS.add(new Shot("cabos", 80, () -> {
            camera(Vec3.atCenterOf(at).add(3, 0.5, 8), 13, 25, 7);
            server(p -> {
                ServerLevel l = p.serverLevel();
                for (int k = -1; k <= lines.length / 3; k++) floor(l, at.offset(3, 0, k * 9), 9);
                for (int k = 0; k < lines.length; k++) {
                    BlockPos o = at.offset(0, 0, k * 3);
                    Block a = k < 4 ? ModBlocks.CREATIVE_SOURCE.get() : k == 4 ? Blocks.CHEST : k == 5 ? ModBlocks.FLUID_TANK.get() : ModBlocks.FACTORY_BRAIN.get();
                    l.setBlock(o.west(), a.defaultBlockState(), 3);
                    l.setBlock(o.east(7), (k < 4 ? ModBlocks.ENERGY_CUBE_T1.get() : a).defaultBlockState(), 3);
                    for (int[] q : new int[][]{{0, 0, 0}, {1, 0, 0}, {2, 0, 0}, {3, 0, 0}, {3, 1, 0}, {3, 2, 0}, {4, 0, 0}, {5, 0, 0}, {5, 0, -1}, {6, 0, 0}}) place(p, o.offset(q[0], q[1], q[2]), item(lines[k]));
                    if (k == 4 || k == 5) {
                        var arms = k == 4 ? com.modtek.core.logistics.ItemPipeBlock.ARMS : com.modtek.core.logistics.FluidPipeBlock.ARMS;
                        l.setBlock(o, l.getBlockState(o).setValue(arms.get(Direction.WEST), com.modtek.core.logistics.PipeMode.EXTRACT), 3);
                        feed(l, o.west());
                    }
                }
            });
        }));
        for (int k = 0; k < lines.length; k++) {
            BlockPos o = at.offset(3, 0, k * 3);
            int n = k;
            SHOTS.add(new Shot("cabo_" + lines[k], 25, () -> {
                camera(Vec3.atCenterOf(o).add(0.5, 0.5, 0), 4.6, 22, 2.2);
                server(p -> {                                                     // rede: um lado do T aceso, o resto apagado
                    ServerLevel l = p.serverLevel();
                    if (n >= 6 && n < 10) for (int x = 0; x < 3; x++) {
                        BlockPos q = at.offset(x, 0, n * 3);
                        l.setBlock(q, l.getBlockState(q).setValue(com.modtek.datacenter.NetworkCableBlock.ACTIVE, true), 2);
                    }
                });
            }));
        }
        SHOTS.add(new Shot("cabos_perto", 25, () -> camera(Vec3.atCenterOf(at).add(1.5, 0.2, 12), 2, 25, 1.2)));
    }

    private static Item item(String id) {
        return ForgeRegistries.ITEMS.getValue(new net.minecraft.resources.ResourceLocation("modtek", id));
    }

    private static void creatures() {
        BlockPos at = new BlockPos(-40, Y, 20);
        SHOTS.add(new Shot("androides", 40, () -> {
            camera(Vec3.atCenterOf(at).add(4, 0.6, 0), 6, 15, 0.8);
            server(p -> {
                floor(p.serverLevel(), at.offset(4, 0, 0), 8);
                int k = 0;
                for (AiPersonality q : AiPersonality.values()) {
                    var a = ModEntities.AI_ANDROID.get().create(p.serverLevel());
                    a.moveTo(at.getX() + .5 + k++ * 2, at.getY(), at.getZ() + .5, 180, 0);
                    a.setYBodyRot(180);
                    a.setYHeadRot(180);
                    a.setNoAi(true);
                    a.setPersonality(q);
                    p.serverLevel().addFreshEntity(a);
                }
                var d = ModEntities.AI_DRONE.get().create(p.serverLevel());
                d.moveTo(at.getX() + 4.5, at.getY() + 2.6, at.getZ() + .5, 180, 0);
                p.serverLevel().addFreshEntity(d);
            });
        }));
        SHOTS.add(new Shot("androide_perto", 10, () -> camera(Vec3.atCenterOf(at).add(2, 0.8, 0), 2.2, 25, 0.4)));
    }

    /** Telas da leva de diversao: Diario, Bancada, manual, mercado, correio, androide e bateria do corpo. */
    private static void fun() {
        BlockPos at = new BlockPos(-70, Y, 90);
        SHOTS.add(new Shot("nova_diario_inicio", 25, () -> {
            camera(new Vec3(-69, Y + 1, 86), 6, 0, 2);
            server(p -> {
                floor(p.serverLevel(), at, 5);
                p.getPersistentData().remove(net.minecraft.world.entity.player.Player.PERSISTED_NBT_TAG);
                p.getInventory().clearContent();
                p.serverLevel().setBlockAndUpdate(at, com.modtek.core.ModBlocks.ENGINEERING_WORKBENCH.get().defaultBlockState());
                com.modtek.core.diary.Diary.send(p, null, true);
            });
        }));
        SHOTS.add(new Shot("nova_diario_feito", 25, () -> server(p -> {
            for (String e : new String[]{"generate", "melt", "steel", "shape"}) com.modtek.core.diary.Diary.event(p, e);
            com.modtek.core.diary.Diary.send(p, com.modtek.core.diary.Diary.Step.LATHE, true);
        })));
        SHOTS.add(new Shot("nova_diario_escolha", 25, () -> server(p -> {
            for (String e : new String[]{"assemble", "prototype", "automate", "form", "rack", "ai", "implant"}) com.modtek.core.diary.Diary.event(p, e);
            com.modtek.core.diary.Diary.send(p, null, true);
        })));
        SHOTS.add(new Shot("nova_comemoracao", 14, () -> { mc().setScreen(null); mc().options.hideGui = false; }));
        SHOTS.add(new Shot("nova_bancada", 130, () -> {
            server(p -> {
                p.getInventory().clearContent();
                for (var r : p.level().getRecipeManager().getAllRecipesFor(com.modtek.core.ModRecipes.ASSEMBLY_TYPE.get()).subList(0, 4))
                    for (var in : r.getIngredients()) if (!in.isEmpty()) p.getInventory().add(in.getItems()[0].copyWithCount(3));
            });
            open(at);
        }));
        for (int page : new int[]{47, 49, 51, 55, 59, 63, 67, 71, 75, 79}) SHOTS.add(new Shot("nova_manual_" + page, 8, () -> {
            try {
                var m = com.modtek.core.guide.client.GuideBookClient.class.getDeclaredMethod("openPage", int.class);
                m.setAccessible(true);
                mc().setScreen(null);
                m.invoke(null, page);
            } catch (ReflectiveOperationException x) { throw new IllegalStateException(x); }
        }));
        for (String url : new String[]{"tek://inicio", "tek://mercado.tek", "tek://correio.tek"}) {
            String name = "nova_pc_" + url.replaceAll("tek://|\\.tek", "");
            SHOTS.add(new Shot("limpa", 6, () -> {
                var buf = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
                buf.writeBlockPos(at);
                var s = new com.modtek.datacenter.client.PcMonitorScreen(new com.modtek.datacenter.PcMonitorMenu(0, mc().player.getInventory(), buf), mc().player.getInventory(), Component.translatable("gui.modtek.os.title"));
                mc().setScreen(s);
                com.modtek.datacenter.os.OsClientCache.state = com.modtek.gametest.DefeitosTests.state(3, List.of());
                try {
                    var u = s.getClass().getDeclaredField("currentUrl");
                    u.setAccessible(true);
                    u.set(s, url);
                } catch (ReflectiveOperationException x) { throw new IllegalStateException(x); }
                server(p -> { p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND, 3)); p.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(ModItems.BRASS_INGOT.get(), 16)); });
                mc().player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(ModItems.BRASS_INGOT.get(), 16));
            }));
            SHOTS.add(new Shot(name, 6, () -> {
                java.util.UUID other = java.util.UUID.randomUUID();
                com.modtek.datacenter.client.MarketPages.data = new com.modtek.core.ModNetwork.MarketPacket(List.of(
                        new com.modtek.ai.MarketData.Offer(1, other, "Bia", new ItemStack(ModItems.CARBON_STEEL_INGOT.get(), 32), new ItemStack(Items.DIAMOND, 2)),
                        new com.modtek.ai.MarketData.Offer(2, mc().player.getUUID(), mc().player.getScoreboardName(), new ItemStack(ModItems.PIEZO_CRYSTAL.get(), 4), new ItemStack(Items.EMERALD, 8)),
                        new com.modtek.ai.MarketData.Offer(3, other, "Bia", new ItemStack(Items.ELYTRA), new ItemStack(ModItems.TITANIUM_INGOT.get(), 64))),
                        List.of("Bia: consegui o titanio, passa aqui", "Caio: sua turbina parou de novo"), List.of("Bia", "Caio"), 1);
            }));
        }
        Object[][] cards = {{"latao", "brass_ingot", 4, false, 4f}, {"rack", "datacenter_rack", 1, false, .75f}, {"rack_pronto", "datacenter_rack", 1, false, 4f}, {"eixo", "precision_shaft", 1, false, 4f}, {"acelerador", "accelerator_controller", 1, false, 4f},
                {"acel_3d_inicio", "accelerator_controller", 1, true, 1.3f}, {"acel_3d_meio", "accelerator_controller", 1, true, 21f}, {"acel_3d_fim", "accelerator_controller", 1, true, 60f}, {"arco_3d", "arc_reactor_controller", 1, true, 3f}, {"arco_3d_fim", "arc_reactor_controller", 1, true, 60f}, {"serra", "mechanical_saw", 1, false, 4f}, {"serra_3d", "mechanical_saw", 1, true, 40f},
                {"super_3d", "supercritical_controller", 1, true, 80f}, {"torre_3d", "crystallizer_controller", 1, true, 80f}, {"eletro_3d", "electrochem_controller", 1, true, 80f}, {"camara_3d", "surgical_chamber", 1, true, 80f}};
        for (Object[] c : cards) SHOTS.add(new Shot("cartao_" + c[0], 5, () -> {
            mc().setScreen(null);
            server(p -> { p.getInventory().clearContent(); p.getInventory().add(new ItemStack(Items.COPPER_INGOT, 20)); p.getInventory().add(new ItemStack(ModItems.CARBON_STEEL_INGOT.get(), 10)); });
            com.modtek.ai.client.RecipeCardScreen.show(new com.modtek.core.ModNetwork.RecipeCardPacket(ModTek.id((String) c[1]), (int) c[2], (boolean) c[3]));
            ((com.modtek.ai.client.RecipeCardScreen) mc().screen).photo((float) c[4]);
        }));
        SHOTS.add(new Shot("cartao_no_pc", 6, () -> {
            var buf = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
            buf.writeBlockPos(at);
            var s = new com.modtek.datacenter.client.PcMonitorScreen(new com.modtek.datacenter.PcMonitorMenu(0, mc().player.getInventory(), buf), mc().player.getInventory(), Component.translatable("gui.modtek.os.title"));
            mc().setScreen(s);
            com.modtek.datacenter.os.OsClientCache.state = com.modtek.gametest.DefeitosTests.state(3, List.of());
            try {
                var tab = s.getClass().getDeclaredField("tab");
                tab.setAccessible(true);
                tab.set(s, 2);
                var in = s.getClass().getDeclaredField("enteredSite");
                in.setAccessible(true);
                in.set(s, true);
            } catch (ReflectiveOperationException x) { throw new IllegalStateException(x); }
        }));
        BlockPos hill = new BlockPos(-70, Y, 130);
        SHOTS.add(new Shot("limpa", 20, () -> server(p -> {
            var l = p.serverLevel();
            for (BlockPos q : BlockPos.betweenClosed(hill.offset(-12, 0, 0), hill.offset(12, 8, 60))) l.setBlock(q, Blocks.STONE.defaultBlockState(), 2);
            for (BlockPos q : BlockPos.betweenClosed(hill.offset(-1, 0, 0), hill.offset(1, 2, 2))) l.setBlock(q, Blocks.AIR.defaultBlockState(), 2);
            for (int z : new int[]{12, 13, 20, 21}) for (int x = 1; x < 4; x++) l.setBlock(hill.offset(x, 1, z), Blocks.DIAMOND_ORE.defaultBlockState(), 2);
            for (BlockPos q : BlockPos.betweenClosed(hill.offset(0, 0, 6), hill.offset(0, 1, 9))) l.setBlock(q, Blocks.AIR.defaultBlockState(), 2);
            net.minecraft.world.entity.EntityType.ZOMBIE.spawn(l, hill.offset(0, 0, 8), net.minecraft.world.entity.MobSpawnType.COMMAND);
            p.getInventory().clearContent();
            p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
            p.connection.teleport(hill.getX() + .5, hill.getY(), hill.getZ() + .5, 0, 5);
            var bot = ModEntities.AI_ANDROID.get().create(l);
            bot.moveTo(hill.getX() + .5, hill.getY(), hill.getZ() - 2.5);
            bot.applyIdentity("Aurora", 3, AiPersonality.ENGINEER, 0xFFFFB347, 0xFFFFE09A, p.getUUID());
            bot.applySkin(0xFF3A2A1E, 0xFF6A4A2A, 0xFFFFB347, 0xFFFFE09A, 1);
            bot.setXp(200);
            bot.setEnergy(100_000);
            bot.addToBackpack(new ItemStack(Items.TORCH, 12));
            l.addFreshEntity(bot);
            com.modtek.surgery.BodyUnit.enter(p, bot);
        })));
        SHOTS.add(new Shot("corpo_painel", 25, () -> { mc().options.hideGui = false; mc().options.setCameraType(CameraType.FIRST_PERSON); com.modtek.core.ModNetwork.CHANNEL.sendToServer(new com.modtek.core.ModNetwork.OpenBodyPacket()); }));
        SHOTS.add(new Shot("corpo_ia_minera", 130, () -> mc().gameMode.handleInventoryButtonClick(mc().player.containerMenu.containerId, com.modtek.robotics.AndroidMenu.MINE)));
        SHOTS.add(new Shot("corpo_ia_fora", 60, () -> mc().options.setCameraType(CameraType.THIRD_PERSON_BACK)));
        SHOTS.add(new Shot("corpo_ia_volta", 500, () -> mc().options.setCameraType(CameraType.FIRST_PERSON)));
        SHOTS.add(new Shot("corpo_fim", 20, () -> server(p -> {
            ModTek.LOGGER.info("[FOTO] piloto ativo={} modo={} diamantes={}", com.modtek.surgery.BodyPilot.active(p), p.gameMode.getGameModeForPlayer(), p.getInventory().countItem(Items.DIAMOND));
            com.modtek.surgery.BodyPilot.stop(p, null);
            com.modtek.surgery.BodyUnit.leave(p, p.position().add(0, 0, 2), 180);
        })));
        SHOTS.add(new Shot("limpa", 10, () -> server(p -> p.setGameMode(net.minecraft.world.level.GameType.CREATIVE))));
        SHOTS.add(new Shot("nova_androide", 30, () -> {
            mc().setScreen(null);
            server(p -> {
                var bot = ModEntities.AI_ANDROID.get().create(p.serverLevel());
                bot.moveTo(at.getX() + 2.5, at.getY(), at.getZ() + .5, 180, 0);
                bot.applyIdentity("Aurora", 3, com.modtek.ai.AiPersonality.ENGINEER, 0xFFFFB347, 0xFFFFE09A, p.getUUID());
                bot.setXp(200);
                p.serverLevel().addFreshEntity(bot);
                p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                p.teleportTo(at.getX() + 2.5, at.getY(), at.getZ() - 1.5);
                p.interactOn(bot, InteractionHand.MAIN_HAND);
            });
        }));
        SHOTS.add(new Shot("nova_bateria", 60, () -> {
            mc().setScreen(null);
            server(p -> {
                p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
                PlayerBodyState.enterBody(p, null);
                com.modtek.surgery.RobotBody.setBattery(p, 62_000);
            });
            third(CameraType.FIRST_PERSON, 0, 5);
            mc().options.hideGui = false;
        }));
        SHOTS.add(new Shot("limpa", 10, () -> server(p -> { PlayerBodyState.exitBody(p); p.setGameMode(net.minecraft.world.level.GameType.CREATIVE); })));
    }

    private static void third(CameraType t, float yaw, float pitch) {
        mc().options.setCameraType(t);
        mc().options.hideGui = true;
        server(p -> {
            p.getAbilities().flying = false;
            p.onUpdateAbilities();
            p.connection.teleport(-39.5, Y, 50.5, yaw, pitch);
        });
    }

    private static void armor() {
        SHOTS.add(new Shot("armadura_frente", 60, () -> {
            third(CameraType.THIRD_PERSON_FRONT, 0, 5);
            server(p -> {
                floor(p.serverLevel(), new BlockPos(-40, Y, 50), 12);
                p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                PlayerBodyState.enterBody(p, null);
            });
        }));
        SHOTS.add(new Shot("armadura_lado", 14, () -> third(CameraType.THIRD_PERSON_FRONT, 50, 5)));
        SHOTS.add(new Shot("braco_robo", 14, () -> { third(CameraType.FIRST_PERSON, 0, 5); mc().options.hideGui = false; }));
        SHOTS.add(new Shot("armadura_costas", 20, () -> third(CameraType.THIRD_PERSON_BACK, 0, 5)));
        for (String kind : new String[]{ArmWeapon.ARTILLERY, ArmWeapon.WARRIOR}) for (ArmWeapon w : ArmWeapon.arsenal(kind)) {
            boolean[] fire = {false};
            EACH_TICK.add(() -> { if (fire[0]) server(p -> ArtilleryServer.trigger(p, true)); });
            SHOTS.add(new Shot("arma_" + w.name().toLowerCase(java.util.Locale.ROOT), 60, () -> {
                third(CameraType.THIRD_PERSON_FRONT, 20, 5);
                server(p -> {
                    ItemStack c = p.getItemBySlot(EquipmentSlot.CHEST);
                    c.getOrCreateTag().putString(ArmWeapon.TAG_INJECTION, kind);
                    c.getTag().putInt(ArmWeapon.TAG_WEAPON, w.ordinal());
                });
            }));
            SHOTS.add(new Shot("arma_" + w.name().toLowerCase(java.util.Locale.ROOT) + "_tiro", 14, () -> { fire[0] = true; third(CameraType.THIRD_PERSON_BACK, 20, 5); }));
            SHOTS.add(new Shot("limpa", 2, () -> fire[0] = false));
        }
        SHOTS.add(new Shot("sobrecarga", 7, () -> { third(CameraType.THIRD_PERSON_BACK, 0, 15); server(com.modtek.sovereign.event.PerkActions::overload); }));
        SHOTS.add(new Shot("humano", 14, () -> server(PlayerBodyState::exitBody)));
        for (String metal : new String[]{"none", "gold", "copper", "netherite"}) for (boolean front : new boolean[]{true, false})
            SHOTS.add(new Shot("sovereign_" + metal + (front ? "_frente" : "_costas"), front ? 40 : 10, () -> {
                third(front ? CameraType.THIRD_PERSON_FRONT : CameraType.THIRD_PERSON_BACK, 25, 5);
                server(p -> {
                    for (var a : ForgeRegistries.ITEMS) if (a instanceof com.modtek.sovereign.item.SovereignArmorItem ar) {
                        ItemStack s = new ItemStack(a);
                        for (var m : com.modtek.sovereign.energy.ForgedMetal.values()) if (m.id().equals(metal)) s.getOrCreateTag().putString("ForgedMetal", m.id());
                        p.setItemSlot(ar.getEquipmentSlot(), s);
                    }
                });
            }));
    }

    private static void hands() {
        for (String id : new String[]{"engineering_wrench", "prism_gauntlet", "tuning_fork", "echo_reel", "echo_disc", "shock_baton", "grapple_hook", "coil_magnet", "neural_drive", "gpu_512gb", "brass_ingot", "piezo_crystal"}) {
            Item it = item(id);
            if (it == null || it == Items.AIR) continue;
            SHOTS.add(new Shot("mao_" + id, 16, () -> {
                third(CameraType.FIRST_PERSON, 0, 5);
                mc().options.hideGui = false;
                server(p -> p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(it)));
            }));
        }
        SHOTS.add(new Shot("livro", 14, () -> {
            server(p -> p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.GENERATOR_MANUAL.get())));
            mc().player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.GENERATOR_MANUAL.get()));
            mc().player.getMainHandItem().use(mc().level, mc().player, InteractionHand.MAIN_HAND);
        }));
        SHOTS.add(new Shot("limpa", 2, () -> mc().setScreen(null)));
    }

    /** Folha de icones em tamanho 2x, para olhar todos juntos. */
    private static final class IconSheet extends Screen {
        private final List<Item> items;

        IconSheet(List<Item> items) {
            super(Component.empty());
            this.items = items;
        }

        @Override
        public void render(GuiGraphics g, int mx, int my, float pt) {
            g.fill(0, 0, width, height, 0xFF8B8B8B);
            int cols = 14;
            float k = Math.min(width / (cols * 18f), height / (6 * 18f));
            g.pose().pushPose();
            g.pose().scale(k, k, 1);
            for (int i = 0; i < items.size(); i++) g.renderItem(new ItemStack(items.get(i)), i % cols * 18 + 1, i / cols * 18 + 1);
            g.pose().popPose();
        }
    }
}
