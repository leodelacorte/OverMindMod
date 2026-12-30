package com.modtek.hardware.client;

import com.modtek.ModTek;
import com.modtek.core.ModNetwork;
import com.modtek.hardware.HwBenchBlockEntity;
import com.modtek.hardware.HwProject;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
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
import org.jetbrains.annotations.Nullable;

/**
 * Quem esta na Bancada de Hardware: a camera chega em cima da mesa, o mouse vira a mao e o minijogo anda aqui, uma vez por
 * quadro. So visual e entrada; as regras sao do servidor.
 */
@Mod.EventBusSubscriber(modid = ModTek.MOD_ID, value = Dist.CLIENT)
public final class HwView {
    /** Camera solta; existe so aqui, nunca entra no mundo. */
    private static final class Eye extends Entity {
        Eye(Level l) { super(EntityType.MARKER, l); }

        @Override protected void defineSynchedData() {}
        @Override protected void readAdditionalSaveData(CompoundTag t) {}
        @Override protected void addAdditionalSaveData(CompoundTag t) {}
        @Override protected float getEyeHeight(Pose p, EntityDimensions d) { return 1.62f; }
    }

    /** A peca pronta gira por este tempo antes de voltar a escolha. */
    private static final double HERO_TIME = 4.5;

    @Nullable
    private static HwBenchBlockEntity be;
    @Nullable
    private static Eye eye;
    @Nullable
    static HwGame game;
    @Nullable
    static HwProject hero;
    @Nullable
    private static HwProject working;
    static double heroTime, clock, popped;
    /** Nota da ultima peca que ficou pronta nesta visita. */
    static int lastGrade;
    private static int key, made, sentKey, step;
    private static double doneAt, puff;
    private static long nano;
    private static CameraType old = CameraType.FIRST_PERSON;
    private static Vec3 camAt = Vec3.ZERO, camLook = Vec3.ZERO;
    private static double fov = 60;

    private HwView() {}

    static boolean running() { return eye != null; }

    @Nullable
    static HwBenchBlockEntity bench() { return be; }

    public static boolean on(HwBenchBlockEntity b) { return be == b && eye != null; }

    static void start(HwBenchBlockEntity b) {
        Minecraft mc = Minecraft.getInstance();
        stop();
        if (mc.level == null || mc.player == null) return;
        be = b;
        eye = new Eye(mc.level);
        old = mc.options.getCameraType();
        mc.options.setCameraType(CameraType.FIRST_PERSON);
        camAt = table(mc.player.getEyePosition());                                   // sai dos olhos do jogador, sem corte
        camLook = camAt.add(table(mc.player.getEyePosition().add(mc.player.getLookAngle())).subtract(camAt).scale(16));
        fov = mc.options.fov().get();
        made = b.made();
        key = sentKey = -1;
        lastGrade = 0;
        clock = doneAt = popped = 0;
        nano = System.nanoTime();
        aim();
        mc.setCameraEntity(eye);
    }

    static void stop() {
        Minecraft mc = Minecraft.getInstance();
        if (eye != null) {
            if (mc.player != null) mc.setCameraEntity(mc.player);
            mc.options.setCameraType(old);
        }
        eye = null;
        be = null;
        game = null;
        hero = working = null;
    }

    static void skipHero() { hero = null; }

    // ------------------------------------------------------------------ mundo <-> mesa (pixels: u direita, h cima, v longe)
    private static Direction facing() { return be.getBlockState().getValue(net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING); }

    private static Vec3 world(double u, double h, double v) {
        Direction f = facing();
        Vec3 r = Vec3.atLowerCornerOf(f.getCounterClockWise().getNormal()), away = Vec3.atLowerCornerOf(f.getOpposite().getNormal());
        return Vec3.atBottomCenterOf(be.getBlockPos()).add(r.scale(u / 16)).add(0, h / 16, 0).add(away.scale(v / 16));
    }

    private static Vec3 table(Vec3 w) {
        Direction f = facing();
        Vec3 d = w.subtract(Vec3.atBottomCenterOf(be.getBlockPos()));
        return new Vec3(16 * d.dot(Vec3.atLowerCornerOf(f.getCounterClockWise().getNormal())), 16 * d.y, 16 * d.dot(Vec3.atLowerCornerOf(f.getOpposite().getNormal())));
    }

    static void burst(ParticleOptions p, double u, double h, double v, int n, double speed) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || be == null) return;
        Vec3 at = world(u, h, v);
        for (int i = 0; i < n; i++)
            mc.level.addParticle(p, at.x, at.y, at.z, (mc.level.random.nextDouble() - .5) * speed, mc.level.random.nextDouble() * speed * .5, (mc.level.random.nextDouble() - .5) * speed);
    }

    private static void aim() {
        if (eye == null || be == null) return;
        Vec3 at = world(camAt.x, camAt.y, camAt.z), d = world(camLook.x, camLook.y, camLook.z).subtract(at);
        eye.setPos(at.x, at.y - 1.62, at.z);
        eye.xo = eye.xOld = at.x;
        eye.yo = eye.yOld = at.y - 1.62;
        eye.zo = eye.zOld = at.z;
        float yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z)), pitch = (float) -Math.toDegrees(Math.atan2(d.y, Math.hypot(d.x, d.z)));
        eye.setYRot(eye.yRotO = yaw);
        eye.setXRot(eye.xRotO = pitch);
    }

    /** O ponto do plano de trabalho embaixo do mouse, seguindo a camera. */
    private static void pointer() {
        Minecraft mc = Minecraft.getInstance();
        var w = mc.getWindow();
        double cx = mc.mouseHandler.xpos() / Math.max(1, w.getScreenWidth()) * 2 - 1, cy = 1 - mc.mouseHandler.ypos() / Math.max(1, w.getScreenHeight()) * 2;
        double t = Math.tan(Math.toRadians(fov) / 2), wide = w.getScreenWidth() / (double) Math.max(1, w.getScreenHeight());
        Vec3 f = camLook.subtract(camAt).normalize(), right = new Vec3(f.z, 0, -f.x).normalize();
        Vec3 up = new Vec3(-f.x * f.y, f.x * f.x + f.z * f.z, -f.z * f.y).normalize();
        Vec3 ray = f.add(right.scale(cx * t * wide)).add(up.scale(cy * t));
        if (ray.y > -1e-3) return;
        double k = (HwPaint.TOP + 1 - camAt.y) / ray.y;
        game.u = Mth.clamp(camAt.x + ray.x * k, -14, 14);
        game.v = Mth.clamp(camAt.z + ray.z * k, -9, 7);
    }

    static void press(boolean now) {
        if (game == null) return;
        game.down = now;
        if (now) game.click();
        else game.release();
    }

    // ------------------------------------------------------------------ um quadro
    @SubscribeEvent
    public static void frame(TickEvent.RenderTickEvent e) {
        if (e.phase != TickEvent.Phase.START || eye == null || be == null) return;
        Minecraft mc = Minecraft.getInstance();
        long now = System.nanoTime();
        double dt = Math.min(.05, (now - nano) / 1e9);
        nano = now;
        if (mc.level == null || mc.player == null || be.isRemoved() || !(mc.screen instanceof HwBenchScreen)) {
            if (mc.screen instanceof HwBenchScreen s) s.onClose();
            stop();
            return;
        }
        clock += dt;
        popped += dt;
        if (be.made() != made) {                                                       // a peca ficou pronta: cena final
            made = be.made();
            if (working != null) {
                hero = working;
                heroTime = 0;
                lastGrade = be.lastQuality();
                HwGame.sound(SoundEvents.BEACON_ACTIVATE, 1.6f);
                burst(ParticleTypes.FIREWORK, 0, HwPaint.TOP + 9, 0, 40, .25);
            }
            working = null;
        }
        if (be.project() == null) {
            game = null;
            key = -1;
            working = null;
        } else {
            working = be.project();
            hero = null;
            int now2 = be.project().ordinal() * 16 + be.index();
            if (now2 != key) {
                key = now2;
                game = HwGame.of(be.step());
                sentKey = -1;
                doneAt = 0;
                popped = 0;
                if (be.index() > 0) burst(ParticleTypes.END_ROD, 17, HwPaint.TOP + 6, 0, 16, .08);
            }
        }
        if (hero != null) {
            heroTime += dt;
            puff -= dt;
            if (puff < 0) {
                puff = .08;
                double a = clock * 3;
                burst(ParticleTypes.END_ROD, Math.cos(a) * 9, HwPaint.TOP + 5 + Math.sin(clock * 2) * 3, Math.sin(a) * 5, 1, .01);
            }
            if (heroTime > HERO_TIME) hero = null;
        }
        camera(dt);
        if (game != null) {
            pointer();
            game.tick(dt);
            if (game.score >= 0) {
                if (doneAt == 0) {
                    doneAt = clock;
                    HwGame.sound(SoundEvents.PLAYER_LEVELUP, 1.7f);
                }
                if (clock - doneAt > 1.3 && (sentKey != key || clock - doneAt > 4)) {  // se o servidor nao responder, manda de novo
                    sentKey = key;
                    doneAt = clock - 1.3;
                    ModNetwork.CHANNEL.sendToServer(new ModNetwork.HwPacket(be.getBlockPos(), HwBenchBlockEntity.DONE, game.score));
                }
            }
        }
    }

    private static void camera(double dt) {
        Vec3 at, look;
        double want;
        if (hero != null) {
            double a = Math.min(1, heroTime / HERO_TIME);
            at = new Vec3(Math.sin(a * 2.4 - 1.2) * 7, 32 - a * 3, -19 + a * 4);
            look = new Vec3(0, 22, 0);
            want = 46;
        } else if (game != null) {
            boolean close = game.score >= 0;
            at = new Vec3(game.u * .06, close ? 31 : 34, close ? -12 : -15);
            look = new Vec3(game.u * .08, 14, -.5);
            want = close ? 50 : 58;
        } else {
            at = new Vec3(0, 36, -26);
            look = new Vec3(0, 14, -1);
            want = 62;
        }
        double k = 1 - Math.exp(-4.5 * dt);
        camAt = camAt.lerp(at, k);
        camLook = camLook.lerp(look, k);
        fov += (want - fov) * k;
        aim();
    }

    // ------------------------------------------------------------------ o jogo em volta sai do caminho
    @SubscribeEvent
    public static void fov(ViewportEvent.ComputeFov e) { if (eye != null) e.setFOV(fov); }

    @SubscribeEvent
    public static void hand(RenderHandEvent e) { if (eye != null) e.setCanceled(true); }

    @SubscribeEvent
    public static void player(RenderPlayerEvent.Pre e) { if (eye != null && e.getEntity() == Minecraft.getInstance().player) e.setCanceled(true); }

    @SubscribeEvent
    public static void overlay(RenderGuiOverlayEvent.Pre e) { if (eye != null) e.setCanceled(true); }
}
