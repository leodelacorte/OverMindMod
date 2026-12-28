package com.modtek.ai.bench.client;

import com.modtek.ModTek;
import com.modtek.ai.bench.BenchStep;
import com.modtek.ai.bench.NeuralBenchBlock;
import com.modtek.ai.bench.NeuralBenchBlockEntity;
import com.modtek.core.ModNetwork;
import com.modtek.core.ModSounds;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;

/**
 * Quem esta sentado na Bancada Neural: a camera chega perto, o mouse vira a mao e a etapa roda aqui, uma vez por quadro, ANTES
 * de o mundo ser desenhado (assim a mao nunca aparece um quadro atrasada). So visual e entrada: as regras sao do servidor.
 */
@Mod.EventBusSubscriber(modid = ModTek.MOD_ID, value = Dist.CLIENT)
public final class BenchView {
    /** Camera solta; existe so aqui, nunca entra no mundo. */
    private static final class Eye extends Entity {
        Eye(Level l) { super(EntityType.MARKER, l); }

        @Override protected void defineSynchedData() {}
        @Override protected void readAdditionalSaveData(CompoundTag t) {}
        @Override protected void addAdditionalSaveData(CompoundTag t) {}
        @Override protected float getEyeHeight(Pose p, EntityDimensions d) { return 1.62f; }
    }

    static final Random RND = new Random();
    static final Hand HAND = new Hand();
    static final Sparks SPARKS = new Sparks();
    @Nullable
    private static NeuralBenchBlockEntity be;
    @Nullable
    private static Eye eye;
    @Nullable
    private static BenchGame game;
    private static CameraType old = CameraType.FIRST_PERSON;
    private static Vec3 camAt = Vec3.ZERO, camLook = Vec3.ZERO, fwd = new Vec3(0, 0, 1), right = new Vec3(1, 0, 0), up = new Vec3(0, 1, 0);
    private static double fov = 60, jolt;
    /** Cursor da mao: -1..1 nos dois eixos da tela (y para cima). */
    static double cx, cy;
    static float speed = 1f;
    private static boolean button;
    static boolean slow;
    private static long nano;
    static double clock, dark;
    private static final Map<String, Loop> LOOPS = new HashMap<>();

    /** So no modo foto: quem mexe a mao no lugar do jogador. */
    @Nullable
    static java.util.function.DoubleConsumer pilot;

    /** A peca que acabou de ficar pronta, girando na luz. */
    @Nullable
    static com.modtek.ai.bench.BenchProject hero;
    static double heroTime, since, last;
    private static final Cine CINE = new Cine();
    private static Vec3 focus = new Vec3(16, 18, 6);

    private BenchView() {}

    static void hero(@Nullable com.modtek.ai.bench.BenchProject p) {
        hero = p;
        heroTime = 0;
    }

    /** Desenha a cena de cinema na tela inteira. Falso = nao da, usar o desenho comum. */
    static boolean cinema(float partial) {
        if (eye == null || be == null || game == null || !Cine.ready() || Minecraft.getInstance().player == null) return false;
        net.minecraft.client.player.AbstractClientPlayer pl = Minecraft.getInstance().player;
        double dt = last;
        CINE.begin();
        CinePen p = new CinePen(CINE, (float) (clock * 20));
        boolean idle = game instanceof BenchGames.Idle;
        p.part("fixo");
        BenchRenderer.scene(p, be, game, true);
        if (hero != null) {
            heroTime += dt;
            double in = 1 - Math.pow(1 - Math.min(1, heroTime / 1.6), 3);
            boolean core = hero.chip == null;
            float y = (float) ((core ? 1.2 : 9) * in + Math.sin(heroTime * 1.1) * .25), a = (float) (heroTime * .55 + (core ? -.9 : 0));
            if (core) {
                p.base.translate(16, y, 3).rotateY(a).translate(-16, 0, -6);
                for (String s : new String[]{"nucleo_base", "nucleo_topo", "nucleo_dir", "nucleo_esq", "nucleo_fundo", "nucleo_frente"}) p.part(s);
                p.eye(Vec3.ZERO, Math.min(1, heroTime / 1.2), new Vec3(Math.sin(heroTime * .8) * .5, 0, 0), 1, .3);
            } else {
                p.base.translate(16, 14.5f + y, 1).rotateX((float) (-.95 * in)).rotateY(a).scale(1.25f).translate(-3, -15, -6);
                p.loose("soquete", BenchGame.PAD, 0, 0, 1, 0xFFFFFF, false);
                p.loose("lamina", BenchGame.PAD.add(0, .5, 0), 0, 0, 1, 0xFFFFFF, false);
                BenchGame.circuit(p, hero, BenchGame.PAD.add(0, .87, 0), BenchGame.INK, hero.color, true);
                p.glow(BenchGame.PAD.add(0, 1.4, 0), 3.4, hero.color, .35 + .1 * Math.sin(heroTime * 2));
            }
            p.base.identity();
        }
        CineArms.both(p, pl, game, HAND, dt);
        int glow = be.project() == null ? 0x2C8CB0 : be.project().color;
        p.light(new Vec3(16, 23, 9), 26, glow, 1.6);                                    // o monitor ilumina a mesa
        Vec3 want = hero != null ? new Vec3(16, hero.chip == null ? 24 : 23, 0) : idle ? new Vec3(16, 17, 4) : game.focus(HAND);
        focus = focus.lerp(want, 1 - Math.exp(-5 * dt));
        CINE.focus = focus;
        since += dt;
        double flick = since < 1.1 ? (Math.sin(since * 47) * Math.sin(since * 23) > -.2 ? 1 : .25) * Math.min(1, since * 1.4) : 1;       // a lampada pisca antes de firmar
        CINE.key = (be.stored() > 0 ? 1 : .35) * flick * (1 - Math.min(.94, dark * 1.12));
        // a luz do mundo em volta: dia claro, sombra ou tocha
        var level = be.getLevel();
        var over = be.getBlockPos().above(2);
        double sky = level.getBrightness(net.minecraft.world.level.LightLayer.SKY, over) / 15.0 * ((net.minecraft.client.multiplayer.ClientLevel) level).getSkyDarken(partial), torch = level.getBrightness(net.minecraft.world.level.LightLayer.BLOCK, over) / 15.0;
        CINE.dim = 1 - .72 * Math.min(1, dark);                                         // na ignicao e no despertar o mundo escurece junto
        CINE.day = new Vec3(sky * sky + torch * torch * .75, sky * sky + torch * torch * .55, sky * sky + torch * torch * .34).scale(.62 * CINE.dim);
        CINE.key *= 1 - .45 * sky;
        CINE.fade = Math.min(1, .4 + since);
        CINE.bars = (idle && hero == null ? 0 : .11) * Math.min(1, since / 1.2);
        CINE.punch = Math.min(1, jolt);
        CINE.lens = idle && hero == null ? .35 : .8;
        if (!hasEye()) CINE.eyePower = 0;
        CINE.render(camAt, right, up, fwd, fov, clock, pl.getSkinTextureLocation());
        return true;
    }

    private static boolean hasEye() { return hero != null || be != null && be.past(BenchStep.COOL) || game instanceof BenchGames.Pour; }

    public static boolean on(NeuralBenchBlockEntity b) { return be == b && eye != null; }

    public static boolean running() { return eye != null; }

    @Nullable
    static NeuralBenchBlockEntity bench() { return be; }

    @Nullable
    static BenchGame game() { return game; }

    static Vec3 cam() { return camAt; }

    static Vec3 camRight() { return right; }

    static Vec3 camUp() { return up; }

    static Vec3 camForward() { return fwd; }

    // ------------------------------------------------------------------ entrar e sair
    static void start(NeuralBenchBlockEntity b) {
        Minecraft mc = Minecraft.getInstance();
        stop();
        if (mc.level == null || mc.player == null) return;
        be = b;
        eye = new Eye(mc.level);
        old = mc.options.getCameraType();
        mc.options.setCameraType(CameraType.FIRST_PERSON);
        camAt = bench(mc.player.getEyePosition());                                  // sai dos olhos do jogador, sem corte
        camLook = camAt.add(bench(mc.player.getEyePosition().add(mc.player.getLookAngle())).subtract(camAt).scale(2));
        fov = mc.options.fov().get();
        nano = System.nanoTime();
        cx = cy = clock = dark = jolt = since = 0;
        button = slow = false;
        HAND.place(new Vec3(20, 14, -8));
        SPARKS.clear();
        aim();
        mc.setCameraEntity(eye);
    }

    static void stop() {
        Minecraft mc = Minecraft.getInstance();
        if (eye != null) Cine.release();
        CineArms.clear();
        hero = null;
        LOOPS.values().forEach(Loop::end);
        LOOPS.clear();
        if (eye != null) {
            if (mc.player != null) mc.setCameraEntity(mc.player);
            mc.options.setCameraType(old);
        }
        eye = null;
        be = null;
        game = null;
    }

    static void press(boolean now) { button = now; }

    /** Mouse andou dx, dy em pixels da tela. */
    static void move(double dx, double dy) {
        var w = Minecraft.getInstance().getWindow();
        double k = speed * (slow ? .3 : 1) * 2 / Math.max(1, w.getScreenHeight());
        if (game instanceof BenchGames.Ignite g && g.dragging()) {
            g.drag(-dy * k);
            return;
        }
        double wide = w.getScreenWidth() / (double) Math.max(1, w.getScreenHeight());
        cx = Mth.clamp(cx + dx * k / wide, -.97, .97);
        cy = Mth.clamp(cy - dy * k, -.95, .95);
    }

    static void jolt(double f) { jolt = Math.min(1.5, jolt + f); }

    // ------------------------------------------------------------------ mundo <-> bancada
    static Direction facing(NeuralBenchBlockEntity b) { return b.getBlockState().getValue(NeuralBenchBlock.FACING); }

    private static Vec3 world(Vec3 p) {
        Direction f = facing(be);
        Vec3 r = Vec3.atLowerCornerOf(f.getCounterClockWise().getNormal()), back = Vec3.atLowerCornerOf(f.getOpposite().getNormal());
        return Vec3.atBottomCenterOf(be.getBlockPos()).add(r.scale((p.x - 8) / 16)).add(0, p.y / 16, 0).add(back.scale((p.z - 8) / 16));
    }

    private static Vec3 bench(Vec3 w) {
        Direction f = facing(be);
        Vec3 d = w.subtract(Vec3.atBottomCenterOf(be.getBlockPos()));
        return new Vec3(8 + 16 * d.dot(Vec3.atLowerCornerOf(f.getCounterClockWise().getNormal())), 16 * d.y, 8 + 16 * d.dot(Vec3.atLowerCornerOf(f.getOpposite().getNormal())));
    }

    private static void aim() {
        if (eye == null) return;
        fwd = camLook.subtract(camAt).normalize();
        right = new Vec3(fwd.z, 0, -fwd.x).normalize();
        up = new Vec3(-right.z * fwd.y, right.z * fwd.x - right.x * fwd.z, right.x * fwd.y);
        if (up.y < 0) up = up.scale(-1);
        Vec3 at = world(camAt), d = world(camAt.add(fwd)).subtract(at);
        eye.setPos(at.x, at.y - 1.62, at.z);                                        // a mesma altura dos olhos do jogador: trocar de camera nao da solavanco
        eye.xo = eye.xOld = at.x;
        eye.yo = eye.yOld = at.y - 1.62;
        eye.zo = eye.zOld = at.z;
        float yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z)), pitch = (float) -Math.toDegrees(Math.atan2(d.y, Math.hypot(d.x, d.z)));
        eye.setYRot(eye.yRotO = yaw);
        eye.setXRot(eye.xRotO = pitch);
    }

    /** Onde o cursor toca o plano da etapa. */
    private static Vec3 pointer(BenchGame.Plane pl) {
        var w = Minecraft.getInstance().getWindow();
        double t = Math.tan(Math.toRadians(fov) / 2), wide = w.getScreenWidth() / (double) Math.max(1, w.getScreenHeight());
        Vec3 ray = fwd.add(right.scale(cx * t * wide)).add(up.scale(cy * t)).normalize();
        double den = ray.dot(pl.normal());
        if (Math.abs(den) < 1e-4) return HAND.tip;
        double k = pl.at().subtract(camAt).dot(pl.normal()) / den;
        if (k <= 0) return HAND.tip;
        Vec3 q = camAt.add(ray.scale(Math.min(k, 90)));
        return new Vec3(Mth.clamp(q.x, -18, 50), Mth.clamp(q.y, 14.2, 36), Mth.clamp(q.z, -14, 13));
    }

    /** Camera da etapa, mais perto se tiver parede no caminho. */
    private static Vec3 open(BenchGame.Cam c) {
        Minecraft mc = Minecraft.getInstance();
        Vec3 from = c.look().lerp(c.at(), (-1.5 - c.look().z) / (c.at().z - c.look().z));
        if (mc.level == null || eye == null) return c.at();
        var hit = mc.level.clip(new net.minecraft.world.level.ClipContext(world(from), world(c.at()), net.minecraft.world.level.ClipContext.Block.VISUAL, net.minecraft.world.level.ClipContext.Fluid.NONE, eye));
        return hit.getType() == net.minecraft.world.phys.HitResult.Type.MISS ? c.at() : from.lerp(bench(hit.getLocation()), .9);
    }

    /** Leva o cursor para cima de um ponto (comeco de etapa: a mao ja nasce no lugar certo). */
    static void point(Vec3 p) {
        Vec3 d = p.subtract(camAt);
        double z = d.dot(fwd), t = Math.tan(Math.toRadians(fov) / 2);
        var w = Minecraft.getInstance().getWindow();
        if (z < .1) return;
        cx = Mth.clamp(d.dot(right) / z / t / (w.getScreenWidth() / (double) Math.max(1, w.getScreenHeight())), -.9, .9);
        cy = Mth.clamp(d.dot(up) / z / t, -.9, .9);
    }

    // ------------------------------------------------------------------ um quadro
    @SubscribeEvent
    public static void frame(TickEvent.RenderTickEvent e) {
        if (e.phase != TickEvent.Phase.START || eye == null || be == null) return;
        Minecraft mc = Minecraft.getInstance();
        long now = System.nanoTime();
        double dt = Math.min(.1, (now - nano) / 1e9);
        nano = now;
        if (mc.level == null || mc.player == null || be.isRemoved() || !(mc.screen instanceof BenchScreen)) {
            if (mc.screen instanceof BenchScreen s) s.onClose();
            stop();
            return;
        }
        run(dt);
    }

    /** Separado do relogio para o modo foto e os testes poderem andar o tempo na mao. */
    static void run(double dt) {
        clock += dt;
        last = dt;
        BenchStep s = be.begun() ? be.step() : null;
        if (game == null || game.step != s || game.project != be.project()) {
            game = BenchGame.of(be, s);
            game.fresh = true;
            button = false;                                                        // etapa nova: tem que apertar de novo
        }
        if (pilot != null) pilot.accept(dt);
        // camera: chega macio e acompanha um pouco a mao, sem nunca mexer o suficiente para atrapalhar a mira
        boolean cine = Cine.ready();
        BenchGame.Cam c = hero != null ? new BenchGame.Cam(new Vec3(16, 32, -20), new Vec3(16, 22.4, 2), 44) : cine ? game.eyes() : game.cam();
        double k = 1 - Math.exp((cine && !game.fresh ? -3.2 : cine ? -4 : -5.5) * dt);
        Vec3 at = open(c).add(right.scale(cx * .55)).add(0, cy * .35, 0);
        if (cine) {                                                                // cabeca viva: respira e chega perto quando a etapa fica pronta
            double calm = HAND.pressed ? .25 : 1;
            at = at.add(Math.sin(clock * .55) * .16 * calm, Math.sin(clock * 1.5) * .10 * calm, Math.sin(clock * .41 + 1) * .12 * calm);
            if (game.done()) at = at.lerp(focus, .20);
        }
        camAt = camAt.lerp(at, k);
        camLook = camLook.lerp(c.look().add(right.scale(cx * .8)), k);
        fov += (c.fov() - fov) * k;
        aim();
        boolean settled = camAt.distanceTo(at) < 2.5;
        if (game.fresh && settled) {
            point(game.home());
            game.fresh = false;
        }
        Vec3 raw = pointer(game.plane()), held = game.wall(raw, HAND), target = game.guide(held, HAND);
        if (settled && held.distanceToSqr(raw) > 1e-4) point(held);
        boolean press = button && settled && !game.done();
        HAND.update(dt, target, press, game.effort());
        if (settled) game.tick(dt, HAND);
        if (game instanceof BenchGames.Ignite g && g.dragging()) point(HAND.tip);  // ao soltar, a mao continua de onde a alavanca parou
        if (jolt > .01) {
            double a = jolt * .22;
            Vec3 keep = camAt;
            camAt = camAt.add(RND.nextGaussian() * a, RND.nextGaussian() * a, 0);
            aim();
            camAt = keep;
            jolt *= Math.exp(-7 * dt);
        }
        dark += (game.gloom() - dark) * (1 - Math.exp(-3 * dt));
        SPARKS.tick(dt);
        if (game.done() && !game.sent && game.settle(dt)) {
            game.sent = true;
            send(NeuralBenchBlockEntity.DONE, game.score());
        } else if (game.sent && game.retry(dt)) send(NeuralBenchBlockEntity.DONE, game.score());
        LOOPS.values().removeIf(l -> l.isStopped());
    }

    static void send(int op, int arg) { if (be != null) ModNetwork.CHANNEL.sendToServer(new ModNetwork.BenchPacket(be.getBlockPos(), op, arg)); }

    // ------------------------------------------------------------------ som
    static void sound(String id, float volume, float pitch) {
        SoundEvent s = ModSounds.get("bench." + id);
        if (s != null) Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(s, pitch, volume));
    }

    /** Som continuo que acompanha o trabalho: chamar a cada quadro com o volume de agora. */
    static void loop(String id, double volume, double pitch) {
        Loop l = LOOPS.get(id);
        if (l == null) {
            if (volume < .02) return;
            SoundEvent s = ModSounds.get("bench." + id);
            if (s == null) return;
            LOOPS.put(id, l = new Loop(s));
            l.want = (float) volume;
            Minecraft.getInstance().getSoundManager().play(l);
        }
        l.want = (float) volume;
        l.tone = (float) pitch;
        l.fed = 0;
    }

    private static final class Loop extends AbstractTickableSoundInstance {
        float want, tone = 1;
        int fed;

        Loop(SoundEvent s) {
            super(s, SoundSource.BLOCKS, RandomSource.create());
            looping = true;
            delay = 0;
            volume = .01f;
            relative = true;
            attenuation = SoundInstance.Attenuation.NONE;
        }

        @Override public boolean canStartSilent() { return true; }

        @Override
        public void tick() {
            if (++fed > 5) want = 0;                                                // ninguem alimenta mais: some sozinho
            volume += (want - volume) * .45f;
            pitch += (tone - pitch) * .4f;
            if (want == 0 && volume < .01f) stop();
        }

        void end() { stop(); }
    }

    // ------------------------------------------------------------------ o jogo em volta sai do caminho
    @SubscribeEvent
    public static void fov(ViewportEvent.ComputeFov e) { if (eye != null) e.setFOV(fov); }

    @SubscribeEvent
    public static void depth(net.minecraftforge.client.event.RenderLevelStageEvent e) {
        if (eye != null && e.getStage() == net.minecraftforge.client.event.RenderLevelStageEvent.Stage.AFTER_LEVEL && Cine.ready()) Cine.world();
    }

    @SubscribeEvent
    public static void hand(RenderHandEvent e) { if (eye != null) e.setCanceled(true); }

    @SubscribeEvent
    public static void player(RenderPlayerEvent.Pre e) { if (eye != null && e.getEntity() == Minecraft.getInstance().player) e.setCanceled(true); }

    @SubscribeEvent
    public static void overlay(RenderGuiOverlayEvent.Pre e) { if (eye != null) e.setCanceled(true); }
}
