package com.modtek.gametest.client;

import com.modtek.ModTek;
import com.modtek.ai.AiTerminalBlockEntity;
import com.modtek.core.ModBlocks;
import com.modtek.core.ModItems;
import com.modtek.gametest.DiversaoTests;
import com.modtek.surgery.AdvancedSurgeryStationBlockEntity;
import com.modtek.surgery.BodyForms;
import com.modtek.surgery.BodyPrototypeBlockEntity;
import com.modtek.surgery.client.SurgeryScenes;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.CameraType;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;
import org.lwjgl.opengl.GL11;
import org.lwjgl.system.MemoryUtil;

import java.io.File;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.channels.Channels;
import java.nio.channels.WritableByteChannel;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.function.Consumer;

/**
 * Modo de gravacao (./gradlew runFotos -Pso=video): monta cenas, anda com a camera e grava cada tomada em pe, 1080x1920, num mp4 em
 * run-fotos/video, com o ffmpeg que ja esta no PC (MODTEK_FFMPEG). So funciona no modo foto; num jogo normal nao faz nada.
 */
@Mod.EventBusSubscriber(modid = ModTek.MOD_ID, value = Dist.CLIENT)
final class VideoMode {
    /** Tamanho e quadros por segundo: MODTEK_VIDEO="720x960x20" para maquinas sem placa de video. */
    private static final String[] SIZE = java.util.Objects.requireNonNullElse(System.getenv("MODTEK_VIDEO"), "1080x1920x60").split("x");
    private static final int W = Integer.parseInt(SIZE[0]), H = Integer.parseInt(SIZE[1]), FPS = Integer.parseInt(SIZE[2]), Y = -60;

    private interface Path { Vec3[] at(double k); }

    /** Algo que acontece no segundo {@code at} da tomada. */
    private record Cue(double at, Consumer<ServerPlayer> what) {}

    private record Clip(String name, int warm, double secs, float fov, Path path, Consumer<ServerPlayer> setup, Cue... cues) {}

    private static final class Eye extends Entity {
        Eye(Level l) { super(EntityType.MARKER, l); }

        @Override protected void defineSynchedData() {}
        @Override protected void readAdditionalSaveData(CompoundTag t) {}
        @Override protected void addAdditionalSaveData(CompoundTag t) {}
        @Override protected float getEyeHeight(Pose p, EntityDimensions d) { return 0; }

        void aim(Vec3 at, Vec3 look) {
            Vec3 d = look.subtract(at);
            setPos(at);
            xo = xOld = at.x;
            yo = yOld = at.y;
            zo = zOld = at.z;
            setYRot(yRotO = (float) Math.toDegrees(Math.atan2(-d.x, d.z)));
            setXRot(xRotO = (float) -Math.toDegrees(Math.atan2(d.y, Math.hypot(d.x, d.z))));
        }
    }

    private static final Deque<Clip> CLIPS = new ArrayDeque<>();
    private static Clip clip;
    private static Eye eye;
    private static boolean on;
    private static int wait, sent, late, cue;
    private static long start;

    private static Process ffmpeg;
    private static Thread writer;
    private static final List<ByteBuffer> ALL = new ArrayList<>();
    private static final BlockingQueue<ByteBuffer> FREE = new ArrayBlockingQueue<>(16), FULL = new ArrayBlockingQueue<>(16);
    private static final ByteBuffer END = ByteBuffer.allocate(0);

    private VideoMode() {}

    private static Minecraft mc() { return Minecraft.getInstance(); }

    // ------------------------------------------------------------------ motor
    static void begin() {
        Minecraft mc = mc();
        mc.options.pauseOnLostFocus = false;
        mc.options.enableVsync().set(false);
        mc.options.framerateLimit().set(260);
        mc.options.renderDistance().set(8);
        mc.options.gamma().set(.75);
        mc.options.cloudStatus().set(CloudStatus.OFF);
        mc.options.hideGui = true;
        mc.options.setCameraType(CameraType.FIRST_PERSON);
        mc.getWindow().setWidth(W);                                             // desenha em pe mesmo com a janela deitada
        mc.getWindow().setHeight(H);
        mc.resizeDisplay();
        for (int i = 0; i < 12; i++) {
            ByteBuffer b = MemoryUtil.memAlloc(W * H * 3);
            ALL.add(b);
            FREE.add(b);
        }
        eye = new Eye(mc.level);
        if (System.getProperty("modtek.fotos.so", "").equals("video_fabrica")) factory();
        else if (System.getProperty("modtek.fotos.so", "").equals("video_pedreira")) quarry();
        else script();
        on = true;
        next();
    }

    private static void next() {
        clip = CLIPS.poll();
        if (clip == null) {
            on = false;
            ModTek.LOGGER.info("[VIDEO] fim");
            mc().stop();
            return;
        }
        wait = clip.warm;
        cue = 0;
        PhotoMode.server(clip.setup);
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        if (!on || e.phase != TickEvent.Phase.END || wait <= 0 || --wait > 0) return;
        try {
            open(clip.name);
        } catch (Exception x) {
            ModTek.LOGGER.error("[VIDEO] nao abriu o ffmpeg", x);
            on = false;
            mc().stop();
        }
    }

    private static double time() { return ffmpeg == null ? 0 : (System.nanoTime() - start) / 1e9; }

    @SubscribeEvent
    public static void frame(TickEvent.RenderTickEvent e) {
        if (!on) return;
        if (e.phase == TickEvent.Phase.START) {
            if (clip.path != null && !SurgeryScenes.running()) {
                double k = Math.min(1, time() / clip.secs);
                Vec3[] v = clip.path.at(k * k * (3 - 2 * k));
                eye.aim(v[0], v[1]);
                if (clip.name.endsWith("mecha")) {                                   // de frente para a camera
                    var me = mc().player;
                    me.yBodyRot = me.yBodyRotO = me.yHeadRot = me.yHeadRotO = 180;
                }
                if (mc().getCameraEntity() != eye) mc().setCameraEntity(eye);
            }
            return;
        }
        if (ffmpeg == null) return;
        double t = time();
        while (cue < clip.cues.length && clip.cues[cue].at <= t) PhotoMode.server(clip.cues[cue++].what);
        int due = Math.min((int) (t * FPS) + 1, (int) (clip.secs * FPS));
        if (due > sent) {
            late += due - sent - 1;
            try {
                ByteBuffer b = FREE.take();
                b.clear();
                mc().getMainRenderTarget().bindRead();
                RenderSystem.pixelStore(GL11.GL_PACK_ALIGNMENT, 1);
                GL11.glGetTexImage(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGB, GL11.GL_UNSIGNED_BYTE, b);
                for (int n = due - sent; n > 1; n--) FULL.put(b.duplicate().limit(0));  // quadro repetido: o anterior de novo
                FULL.put(b);
            } catch (InterruptedException x) {
                throw new IllegalStateException(x);
            }
            sent = due;
        }
        if (sent >= (int) (clip.secs * FPS)) close();
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void name(net.minecraftforge.client.event.RenderNameTagEvent e) {
        if (on) e.setResult(net.minecraftforge.eventbus.api.Event.Result.DENY);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void fov(ViewportEvent.ComputeFov e) {
        if (on && clip != null) e.setFOV(SurgeryScenes.running() ? Math.min(100, e.getFOV() * 1.3) : clip.fov);
    }

    private static void open(String name) throws java.io.IOException {
        File out = new File(mc().gameDirectory, "video/" + name + ".mp4");
        out.getParentFile().mkdirs();
        ffmpeg = new ProcessBuilder(System.getenv("MODTEK_FFMPEG"), "-y", "-loglevel", "error", "-f", "rawvideo", "-pix_fmt", "rgb24", "-s", W + "x" + H, "-r", "" + FPS, "-i", "-",
                "-vf", "vflip", "-c:v", "libx264", "-preset", "ultrafast", "-crf", "12", "-pix_fmt", "yuv420p", out.getAbsolutePath()).redirectErrorStream(true).redirectOutput(new File(out.getParentFile(), "ffmpeg.log")).start();
        OutputStream to = ffmpeg.getOutputStream();
        writer = new Thread(() -> {
            ByteBuffer last = null;
            try (WritableByteChannel ch = Channels.newChannel(to)) {
                for (ByteBuffer b; (b = FULL.take()) != END; ) {
                    boolean again = b.limit() == 0;
                    if (again && last == null) continue;
                    if (!again) {
                        if (last != null) FREE.put(last);
                        last = b;
                    }
                    ch.write(last.duplicate().clear());
                }
            } catch (Exception x) {
                ModTek.LOGGER.error("[VIDEO] gravando", x);
            }
            try { if (last != null) FREE.put(last); } catch (InterruptedException ignored) { }
        }, "video");
        writer.start();
        sent = late = 0;
        start = System.nanoTime();
    }

    private static void close() {
        try {
            FULL.put(END);
            writer.join(30_000);
            ffmpeg.waitFor();
        } catch (InterruptedException x) {
            throw new IllegalStateException(x);
        }
        ModTek.LOGGER.info("[VIDEO] {}: {} quadros, {} repetidos", clip.name, sent, late);
        ffmpeg = null;
        next();
    }

    // ------------------------------------------------------------------ cenas
    private static Block b(String id) { return ForgeRegistries.BLOCKS.getValue(new ResourceLocation(ModTek.MOD_ID, id)); }

    /** Camera girando em volta de um ponto (graus; 0 = de frente, do lado norte). */
    private static Path orbit(Vec3 c, double d0, double d1, double a0, double a1, double u0, double u1) {
        return k -> {
            double d = d0 + (d1 - d0) * k, a = Math.toRadians(a0 + (a1 - a0) * k);
            return new Vec3[]{c.add(Math.sin(a) * d, u0 + (u1 - u0) * k, -Math.cos(a) * d), c};
        };
    }

    private static void lamps(ServerLevel l, boolean lit) {
        for (int x = -6; x <= 6; x += 4) for (int z = -6; z <= 4; z += 5) l.setBlock(new BlockPos(x, Y + 5, z), lit ? Blocks.SEA_LANTERN.defaultBlockState() : b("workshop_panel").defaultBlockState(), 3);
    }

    private static void room(ServerLevel l) {
        for (BlockPos q : BlockPos.betweenClosed(-9, Y - 1, -10, 9, Y + 5, 6)) {
            boolean wall = q.getX() == -9 || q.getX() == 9 || q.getZ() == -10 || q.getZ() == 6;
            String id = q.getY() == Y - 1 ? "workshop_tiles" : q.getY() == Y + 5 ? "workshop_panel" : !wall ? null : (q.getX() + q.getZ() + 40) % 4 == 0 ? "workshop_beam" : "workshop_panel";
            l.setBlock(q, id == null ? Blocks.AIR.defaultBlockState() : b(id).defaultBlockState(), 2);
        }
    }

    private static void script() {
        BlockPos term = new BlockPos(0, Y, 3), proto = new BlockPos(-4, Y, 1), table = new BlockPos(4, Y, 0);
        Vec3 holo = Vec3.atBottomCenterOf(term).add(0, 1.25, 0);
        Consumer<ServerPlayer> away = p -> p.connection.teleport(.5, Y + 8, -30, 0, 0);

        CLIPS.add(new Clip("1_liga", 100, 6, 55, orbit(holo, 6.5, 2.6, -14, 0, .7, .2), p -> {
            ServerLevel l = p.serverLevel();
            l.setDayTime(18000);
            p.getInventory().clearContent();
            room(l);
            for (int s = -1; s <= 1; s += 2) for (int n = 1; n <= 3; n++) for (int y = 0; y < 2; y++) {
                BlockPos q = term.offset(s * n, y, 0);
                PhotoMode.place(p, q, ModItems.DATACENTER_RACK.get());
                DiversaoTests.simpleParts(List.of(((com.modtek.datacenter.DatacenterRackBlockEntity) l.getBlockEntity(q)).items()));
            }
            PhotoMode.place(p, term, ModItems.AI_TERMINAL.get());
            var tag = l.getBlockEntity(term).saveWithoutMetadata();
            tag.putInt("Trained", 1);
            l.getBlockEntity(term).load(tag);
            PhotoMode.place(p, new BlockPos(-6, Y, 4), ModItems.INDUCTION_FURNACE.get());
            PhotoMode.place(p, new BlockPos(6, Y, 4), ModItems.CNC_LATHE.get());
            l.setBlock(new BlockPos(0, Y, -5), b("workshop_lamp").defaultBlockState(), 3);
            away.accept(p);
        }, new Cue(2, p -> power(p, term)), new Cue(2.2, p -> {
            power(p, term);
            ((AiTerminalBlockEntity) p.serverLevel().getBlockEntity(term)).pressButton(0, p);
        }), new Cue(2.8, p -> lamps(p.serverLevel(), true))));

        CLIPS.add(new Clip("2_holo", 20, 4, 45, orbit(holo.add(0, .25, 0), 2.1, 1.4, -14, 14, .1, .25), p -> power(p, term)));

        List<Cue> build = new ArrayList<>();
        for (int i = 0; i < 4; i++) build.add(new Cue(.8 + i * 1.1, p -> ((BodyPrototypeBlockEntity) p.serverLevel().getBlockEntity(proto)).use(p)));
        build.add(new Cue(4.15, p -> pose(p, Vec3.atBottomCenterOf(proto.north()), 180)));
        CLIPS.add(new Clip("3_prototipo", 40, 8, 50, orbit(Vec3.atBottomCenterOf(proto).add(0, 1.05, -.4), 3.7, 4.4, -35, 22, .5, .2), p -> {
            PhotoMode.place(p, proto, ForgeRegistries.ITEMS.getValue(new ResourceLocation(ModTek.MOD_ID, "body_prototype")));
            power(p, term);
        }, build.toArray(Cue[]::new)));

        CLIPS.add(new Clip("4_mente", 50, 10.6, 55, null, p -> {
            ServerLevel l = p.serverLevel();
            pose(p, new Vec3(1.4, Y, 2), -115);                                 // ela assiste
            p.getInventory().clearContent();
            l.removeBlock(proto, false);
            power(p, term);
            PhotoMode.place(p, table, ModItems.ADVANCED_SURGERY_STATION.get());
            p.connection.teleport(table.getX() - .5, Y, table.getZ() - 2.5, 0, 0);
            p.getAbilities().flying = false;
            p.onUpdateAbilities();
        }, new Cue(.1, p -> {
            var be = (AdvancedSurgeryStationBlockEntity) p.serverLevel().getBlockEntity(table);
            be.loadChassis(null);
            be.startTransfer(p.getUUID());
        })));

        Vec3 stage = new Vec3(40.5, Y, .5);
        CLIPS.add(new Clip("5_mecha", 80, 8, 60, orbit(stage.add(0, 1.7, 0), 3.4, 6.2, -30, 25, -1.1, -1.2), p -> {
            ServerLevel l = p.serverLevel();
            l.setDayTime(12500);
            for (BlockPos q : BlockPos.betweenClosed(28, Y - 1, -12, 52, Y - 1, 12)) l.setBlock(q, b((q.getX() + q.getZ()) % 5 == 0 ? "workshop_tread_plate" : "workshop_tiles").defaultBlockState(), 2);
            p.getInventory().clearContent();
            com.modtek.surgery.PlayerBodyState.exitBody(p);
            com.modtek.surgery.BodyUnit.enter(p, PhotoMode.apexBody(p, "Aurora", ""));
            p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
            p.connection.teleport(stage.x, stage.y, stage.z, 180, 0);
        }, new Cue(1.8, p -> ModTek.LOGGER.info("[VIDEO] mecha: {}", BodyForms.use(p, BodyForms.Form.MECHA).getString()))));
    }

    // ------------------------------------------------------------------ a fabrica trabalhando
    private static void ground(ServerLevel l, BlockPos c) {
        l.setDayTime(3500);
        for (BlockPos q : BlockPos.betweenClosed(c.offset(-9, -1, -9), c.offset(11, -1, 12)))
            l.setBlock(q, b((q.getX() + q.getZ()) % 2 == 0 ? "ceramic_tiles" : "workshop_tiles").defaultBlockState(), 2);
    }

    private static void near(ServerPlayer p, BlockPos c) {
        p.getAbilities().flying = true;
        p.onUpdateAbilities();
        p.connection.teleport(c.getX() + .5, Y + 6, c.getZ() - 24, 0, 0);          // perto o bastante para tudo funcionar, fora da foto
    }

    private static net.minecraft.world.level.block.state.BlockState facing(Block block, net.minecraft.core.Direction d) {
        return block.defaultBlockState().setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING, d);
    }

    private static void give(ServerLevel l, BlockPos at, net.minecraft.world.item.ItemStack s) {
        var be = l.getBlockEntity(at);
        if (be == null) ModTek.LOGGER.error("[VIDEO] sem bloco em {}", at);
        else be.getCapability(net.minecraftforge.common.capabilities.ForgeCapabilities.ITEM_HANDLER)
                .ifPresent(h -> net.minecraftforge.items.ItemHandlerHelper.insertItemStacked(h, s, false));
    }

    private static net.minecraft.world.item.ItemStack stack(String id, int n) {
        return new net.minecraft.world.item.ItemStack(ForgeRegistries.ITEMS.getValue(new ResourceLocation(id.contains(":") ? id : "modtek:" + id)), n);
    }

    private static void charge(ServerLevel l, BlockPos c) {
        for (BlockPos q : BlockPos.betweenClosed(c.offset(-3, 0, -3), c.offset(8, 0, 4))) {
            var be = l.getBlockEntity(q);
            if (be instanceof com.modtek.factory.RobotArmBlockEntity a) a.charge(4000);
            else if (be instanceof com.modtek.factory.QuarryBlockEntity m) m.charge(4000);
            else if (be instanceof com.modtek.factory.PenBlockEntity m) m.charge(1000);
            else if (be instanceof com.modtek.core.logistics.ConveyorBlockEntity m) m.charge(200);
        }
    }

    /** Energia a cada meio segundo da tomada, mais o que acontecer no meio dela. */
    private static Cue[] powered(BlockPos c, double secs, Cue... extra) {
        List<Cue> out = new ArrayList<>(List.of(extra));
        for (double t = 0; t < secs; t += .5) out.add(new Cue(t, p -> charge(p.serverLevel(), c)));
        out.sort((x, z) -> Double.compare(x.at, z.at));
        return out.toArray(Cue[]::new);
    }

    private static void mobs(ServerLevel l, EntityType<? extends net.minecraft.world.entity.Mob> type, BlockPos at, int n) {
        for (int i = 0; i < n; i++) {
            var m = type.spawn(l, at.offset(i % 3 - 1, 0, i / 3), net.minecraft.world.entity.MobSpawnType.COMMAND);
            if (m == null) continue;
            m.setNoAi(true);
            m.setPersistenceRequired();
        }
    }

    /** So a pedreira: de perto (o carro batendo) e de longe (o portico e o buraco), em chao de pedra de verdade. */
    private static void quarry() {
        BlockPos pit = new BlockPos(0, Y, 0);
        Consumer<ServerPlayer> set = p -> {
            ServerLevel l = p.serverLevel();
            ground(l, pit);
            near(p, pit);
            for (BlockPos q : BlockPos.betweenClosed(pit.offset(-6, -5, 1), pit.offset(6, -1, 11))) l.setBlock(q, Blocks.STONE.defaultBlockState(), 2);
            l.setBlock(pit.below(), Blocks.CHEST.defaultBlockState(), 3);
            l.setBlock(pit, facing(b("quarry"), net.minecraft.core.Direction.SOUTH), 3);
            charge(l, pit);
        };
        CLIPS.add(new Clip("1_perto", 60, 9, 50, orbit(Vec3.atBottomCenterOf(pit).add(0, .9, 0), 3.2, 2.9, 150, 215, 1.4, 1.2), set, powered(pit, 9)));
        CLIPS.add(new Clip("2_longe", 40, 9, 60, orbit(Vec3.atBottomCenterOf(pit.offset(0, 0, 4)).add(0, .6, 0), 9.5, 8.5, 120, 60, 5.5, 4.5), p -> {}, powered(pit, 9)));
    }

    private static void factory() {
        var south = net.minecraft.core.Direction.SOUTH;
        var east = net.minecraft.core.Direction.EAST;

        BlockPos line = new BlockPos(0, Y, 0);                                       // tres bracos numa esteira
        Consumer<ServerPlayer> lineUp = p -> {
            ServerLevel l = p.serverLevel();
            ground(l, line);
            near(p, line);
            String[] parts = {"coil_magnet", "precision_shaft", "bearing_ring"};
            l.setBlock(line, Blocks.CHEST.defaultBlockState(), 3);
            give(l, line, stack("steel_plate", 16));
            for (int i = 0; i < 3; i++) {
                l.setBlock(line.offset(1 + i, 0, 0), facing(b("conveyor"), east), 3);
                l.setBlock(line.offset(1 + i, 0, -2), Blocks.CHEST.defaultBlockState(), 3);
                give(l, line.offset(1 + i, 0, -2), stack(parts[i], 48));
                l.setBlock(line.offset(1 + i, 0, -1), facing(b("robot_arm"), south), 3);
                if (l.getBlockEntity(line.offset(1 + i, 0, -1)) instanceof com.modtek.factory.RobotArmBlockEntity a)
                    a.setStep(com.modtek.factory.LineRecipes.ALL.get(i));
            }
            l.setBlock(line.offset(4, 0, 0), Blocks.CHEST.defaultBlockState(), 3);
            charge(l, line);
        };
        CLIPS.add(new Clip("1_bracos", 60, 12, 55, orbit(Vec3.atBottomCenterOf(line.offset(2, 0, 0)).add(0, .7, -.4), 5.2, 4.4, 150, 210, 3.0, 2.4),
                lineUp, powered(line, 12)));

        BlockPos pit = new BlockPos(40, Y, 0);                                       // a pedreira cavando
        CLIPS.add(new Clip("2_pedreira", 80, 9, 60, orbit(Vec3.atBottomCenterOf(pit.offset(0, 0, 2)).add(0, .3, 0), 7, 5.8, 65, 115, 4.6, 3.8), p -> {
            ServerLevel l = p.serverLevel();
            ground(l, pit);
            near(p, pit);
            l.setBlock(pit.west(), Blocks.CHEST.defaultBlockState(), 3);
            l.setBlock(pit, facing(b("quarry"), south), 3);
            charge(l, pit);
        }, powered(pit, 9)));

        BlockPos mill = new BlockPos(80, Y, 0);                                      // o moedor
        CLIPS.add(new Clip("3_moedor", 60, 9, 55, orbit(Vec3.atBottomCenterOf(mill.offset(0, 0, 1)).add(0, .7, 0), 4.6, 3.6, 40, -25, 2.6, 2), p -> {
            ServerLevel l = p.serverLevel();
            ground(l, mill);
            near(p, mill);
            l.setBlock(mill.west(), Blocks.CHEST.defaultBlockState(), 3);
            l.setBlock(mill, facing(b("mob_grinder"), south), 3);
            charge(l, mill);
        }, powered(mill, 9, new Cue(.5, p -> mobs(p.serverLevel(), EntityType.HUSK, mill.south(2), 4)),
                new Cue(4.5, p -> mobs(p.serverLevel(), EntityType.HUSK, mill.south(2), 4)))));

        BlockPos farm = new BlockPos(120, Y, 0);                                     // o curral
        CLIPS.add(new Clip("4_curral", 60, 9, 60, orbit(Vec3.atBottomCenterOf(farm.offset(0, 0, 2)).add(0, .7, 0), 6.5, 5.5, -40, 25, 3.2, 2.6), p -> {
            ServerLevel l = p.serverLevel();
            ground(l, farm);
            near(p, farm);
            l.setBlock(farm.west(), Blocks.CHEST.defaultBlockState(), 3);
            give(l, farm.west(), stack("minecraft:wheat", 32));
            l.setBlock(farm, facing(b("animal_pen"), south), 3);
            charge(l, farm);
        }, powered(farm, 9, new Cue(.5, p -> mobs(p.serverLevel(), EntityType.SHEEP, farm.south(3), 6)))));

        BlockPos store = new BlockPos(160, Y, 0);                                    // armazem e estantes enchendo
        String[] goods = {"minecraft:iron_ingot", "minecraft:apple", "minecraft:diamond", "minecraft:oak_log", "minecraft:gold_ingot",
                "minecraft:redstone", "minecraft:bread", "minecraft:copper_ingot"};
        List<Cue> fill = new ArrayList<>();
        for (int i = 0; i < 24; i++) {
            int n = i;
            fill.add(new Cue(.4 + i * .3, p -> give(p.serverLevel(), store.offset(1 + n % 4, 0, 0), stack(goods[(n + n / 4) % goods.length], 20))));
        }
        CLIPS.add(new Clip("5_armazem", 60, 9, 55, orbit(Vec3.atBottomCenterOf(store.offset(2, 0, 0)).add(0, .6, 0), 7.6, 6.4, 22, -12, 2.6, 2.0), p -> {
            ServerLevel l = p.serverLevel();
            ground(l, store);
            near(p, store);
            l.setBlock(store, b("warehouse").defaultBlockState(), 3);
            for (int i = 1; i <= 4; i++) PhotoMode.place(p, store.offset(i, 0, 0), ForgeRegistries.ITEMS.getValue(new ResourceLocation(ModTek.MOD_ID, "warehouse_shelf")));
        }, fill.toArray(Cue[]::new)));
    }

    /** O Androide fica parado num lugar, virado para um lado. */
    private static void pose(ServerPlayer p, Vec3 at, float yaw) {
        for (var a : p.serverLevel().getEntitiesOfClass(com.modtek.robotics.AiAndroidEntity.class, new net.minecraft.world.phys.AABB(0, Y, 0, 1, Y + 1, 1).inflate(30))) {
            a.setNoAi(true);
            a.moveTo(at.x, at.y, at.z, yaw, 0);
            a.setYHeadRot(yaw);
            a.setYBodyRot(yaw);
        }
    }

    private static void power(ServerPlayer p, BlockPos term) {
        for (int s = -1; s <= 1; s += 2) for (int n = 1; n <= 3; n++) for (int y = 0; y < 2; y++) PhotoMode.feed(p.serverLevel(), term.offset(s * n, y, 0));
    }
}
