package com.modtek.surgery.client;

import com.modtek.ModTek;
import com.modtek.core.ModClientConfig;
import com.modtek.core.ModNetwork;
import com.modtek.core.ModSounds;
import com.modtek.core.client.Fx;
import com.modtek.surgery.AdvancedSurgeryStationBlockEntity;
import com.modtek.surgery.BodyBedBlock;
import com.modtek.surgery.ImplantType;
import com.modtek.surgery.SurgeryScene;
import com.modtek.surgery.SurgicalChamberBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;

/**
 * O filme de cada cirurgia. O servidor diz qual e onde ({@link ModNetwork.ScenePacket}); aqui uma camera solta percorre as
 * tomadas, a tela ganha faixas de cinema e textos, e no acordar a visao e a do corpo novo: maquina ligando, ou olhos
 * humanos abrindo. Espaco pula o filme (a cirurgia continua). So visual: nada aqui decide o jogo.
 */
@Mod.EventBusSubscriber(modid = ModTek.MOD_ID, value = Dist.CLIENT)
public final class SurgeryScenes {
    private static final int CYAN = 0x7FE8FF, WARM = 0xFFC9A0, RED = 0xFF5A4A, ICE = 0xBFEFFF;

    /** Uma tomada: camera e alvo andam de um ponto a outro. {@code sub}: legenda, ou vazio. */
    private record Shot(float from, float to, Vec3 p0, Vec3 p1, Vec3 l0, Vec3 l1, float fov0, float fov1, String sub) {}

    /** Camera solta; existe so aqui, nunca entra no mundo. */
    private static final class Eye extends Entity {
        Eye(Level l) { super(EntityType.MARKER, l); }

        @Override protected void defineSynchedData() {}
        @Override protected void readAdditionalSaveData(CompoundTag t) {}
        @Override protected void addAdditionalSaveData(CompoundTag t) {}
        /** A mesma altura dos olhos do jogador: trocar de camera nao da um solavanco. */
        @Override protected float getEyeHeight(Pose p, EntityDimensions d) { return 1.62f; }

        void aim(Vec3 at, Vec3 look) {
            Vec3 d = look.subtract(at);
            float yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z)), pitch = (float) -Math.toDegrees(Math.atan2(d.y, Math.hypot(d.x, d.z)));
            put(at, yaw, pitch);
        }

        void put(Vec3 at, float yaw, float pitch) {
            setPos(at.x, at.y - 1.62, at.z);
            xo = xOld = getX();
            yo = yOld = getY();
            zo = zOld = getZ();
            setYRot(yRotO = yaw);
            setXRot(xRotO = pitch);
        }
    }

    private static String kind = "";
    private static final List<Shot> SHOTS = new ArrayList<>();
    private static int age, swap, end, data;
    private static Vec3 base = Vec3.ZERO, front = Vec3.ZERO, right = Vec3.ZERO, from = Vec3.ZERO, to = Vec3.ZERO;
    private static BlockPos at = BlockPos.ZERO;
    @Nullable
    private static Eye eye;
    @Nullable
    private static Level level;
    private static CameraType before = CameraType.FIRST_PERSON;
    private static float fov;

    private SurgeryScenes() {}

    public static boolean running() { return eye != null; }

    private static boolean is(String k) { return kind.equals(k); }

    /** Quem acorda e uma maquina. */
    private static boolean robotic() { return is(SurgeryScene.TRANSFER) || is(SurgeryScene.ENTER) || is(SurgeryScene.RESERVE); }

    /** Ponto no quadro da mesa: r para a direita de quem olha de frente, u para cima, f para a frente. */
    private static Vec3 w(double r, double u, double f) { return base.add(right.scale(r)).add(0, u, 0).add(front.scale(f)); }

    // ------------------------------------------------------------------ comeco e fim
    public static void start(ModNetwork.ScenePacket p) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || p.kind().isEmpty() || !on()) {
            finish();
            return;
        }
        boolean again = p.kind().equals(SurgeryScene.RESULT) && is(SurgeryScene.IMPLANT) && eye != null;
        if (p.kind().equals(SurgeryScene.RESULT) && !again) return;                                            // pulou o filme: o resultado vem so pela mensagem
        if (!again) finish();
        level = mc.level;
        kind = p.kind();
        at = p.at();
        data = p.data();
        age = 0;
        SHOTS.clear();
        if (is(SurgeryScene.IMPLANT) || is(SurgeryScene.RESULT)) {
            front = p.to();
            right = new Vec3(front.z, 0, -front.x);
            base = Vec3.atBottomCenterOf(at);
        } else if (is(SurgeryScene.RESERVE)) {                                                             // onde o corpo caiu, sem mesa nenhuma
            front = Vec3.directionFromRotation(0, data);
            right = new Vec3(front.z, 0, -front.x);
            base = p.to();
        } else {
            var s = mc.level.getBlockState(at);
            boolean booth = (is(SurgeryScene.REPAIR) || is(SurgeryScene.MODULE)) && s.getBlock() instanceof com.modtek.robotics.AndroidSkinStationBlock;
            if (!booth && !(s.getBlock() instanceof BodyBedBlock)) {
                kind = "";
                return;
            }
            Direction f = s.getValue(BodyBedBlock.FACING), r = f.getCounterClockWise();
            front = Vec3.atLowerCornerOf(f.getNormal());
            right = Vec3.atLowerCornerOf(r.getNormal());
            base = booth ? Vec3.atBottomCenterOf(at) : BodyBedBlock.area(s, at).getCenter().with(Direction.Axis.Y, at.getY());
        }
        to = p.to();
        script();
        if (eye == null) {
            before = mc.options.getCameraType();
            eye = new Eye(mc.level);
        }
        mc.options.setCameraType(CameraType.FIRST_PERSON);
        if (mc.screen != null) mc.player.closeContainer();
        frame(0);
        mc.setCameraEntity(eye);
    }

    private static boolean on() {
        try {
            return ModClientConfig.SURGERY_SCENES.get();
        } catch (IllegalStateException notLoaded) {
            return true;
        }
    }

    private static void finish() {
        Minecraft mc = Minecraft.getInstance();
        if (eye != null) {
            if (mc.player != null) mc.setCameraEntity(mc.player);
            mc.options.setCameraType(before);
        }
        eye = null;
        kind = "";
        level = null;
        SHOTS.clear();
    }

    private static void shot(float len, Vec3 p0, Vec3 p1, Vec3 l0, Vec3 l1, float f0, float f1, String sub) {
        float a = SHOTS.isEmpty() ? 0 : SHOTS.get(SHOTS.size() - 1).to;
        SHOTS.add(new Shot(a, a + len, p0, p1, l0, l1, f0, f1, sub));
    }

    // ------------------------------------------------------------------ roteiros
    /** A cabeceira fica do lado esquerdo de quem olha de frente. */
    private static void script() {
        Vec3 table = w(-.62, 1.0, 0), human = w(0, 1.62, 1.2);
        switch (kind) {
            case SurgeryScene.TRANSFER -> {
                from = human;
                to = table;
                shot(32, w(-3.2, 2.5, 3.6), w(-2.2, 2.0, 3.2), w(0, .9, .4), w(0, 1, .4), 60, 52, "1");
                shot(28, w(-1.75, 1.95, .75), w(-1.45, 1.6, .5), w(-.62, .95, 0), table, 55, 44, "2");
                shot(26, w(.55, 1.72, .25), w(.3, 1.68, .42), human, human, 55, 42, "3");
                shot(34, w(2.6, 1.7, 2.6), w(2.0, 1.6, 2.3), w(-.1, 1.2, .5), w(-.3, 1.15, .4), 55, 44, "4");
                wakeOnBed(table);
            }
            case SurgeryScene.ENTER -> {
                Vec3 look = Vec3.directionFromRotation(0, data), head = to.add(0, 1.68, 0), side = new Vec3(-look.z, 0, look.x);
                from = table;
                to = head;
                Vec3 mid = table.lerp(head, .5).add(front.scale(2.2)).add(0, 1.2, 0);
                shot(32, w(-3.0, 2.3, 3.0), w(-2.0, 1.9, 2.6), w(0, .9, 0), w(0, .9, 0), 60, 52, "1");
                shot(26, w(-1.75, 1.95, .75), w(-1.45, 1.6, .5), table, table, 52, 42, "3");
                shot(34, w(.4, 1.9, 2.4), mid, table, head, 60, 60, "4");
                shot(28, head.add(look.scale(2.1)).add(side.scale(.7)), head.add(look.scale(1.35)).add(side.scale(.35)), head, head, 52, 42, "2");
                Vec3 e = head.add(look.scale(.3));
                shot(42, e, e, e.add(look).add(0, -.5, 0), e.add(look), 70, 70, "");
                shot(18, e, e, e.add(look), e.add(look), 70, 70, "");
            }
            case SurgeryScene.RETURN, SurgeryScene.FLESH -> {
                from = human;
                to = table;
                shot(28, w(3.0, 2.4, 3.4), w(2.1, 1.9, 3.0), w(0, .9, .4), w(0, 1, .4), 60, 52, "1");
                shot(24, w(.55, 1.75, .25), w(.35, 1.7, .4), human, human, 55, 42, "2");
                shot(24, w(-2.7, 1.8, 2.3), w(-2.2, 1.6, 2.0), w(0, 1.2, .5), w(-.2, 1.1, .3), 55, 46, "3");
                shot(24, w(-.95, 1.9, .6), w(-.75, 1.5, .4), table, table, 50, 36, "4");
                wakeOnBed(table);
            }
            case SurgeryScene.THAW -> {
                from = human;
                to = w(-.6, .75, 0);
                shot(28, w(-3.0, 2.0, 3.2), w(-2.2, 1.6, 2.7), w(0, .6, .3), w(0, .6, .3), 60, 52, "1");
                shot(22, w(.4, .75, 1.9), w(.15, .7, 1.45), w(0, .5, .5), w(0, .5, .5), 55, 46, "2");
                shot(24, w(2.4, 1.9, 2.2), w(1.8, 1.6, 1.9), w(0, 1.0, .5), w(-.2, .9, .3), 55, 46, "3");
                shot(26, w(-.9, 2.0, .85), w(-.65, 1.55, .5), w(-.6, .7, 0), w(-.6, .7, 0), 52, 40, "4");
                Vec3 e = w(-.5, .9, .1), sit = w(-.3, 1.5, .5);                                               // senta para fora da capsula, longe da tampa
                shot(36, e, e, w(-.4, 2, .35), w(-.3, 2, .45), 70, 70, "");
                shot(28, e, sit, w(-.3, 2, .45), w(.9, 1.5, 2.2), 70, 70, "");
            }
            case SurgeryScene.RESERVE -> {                                                                     // o corpo cai, e a mente sobe ate achar o outro
                from = w(0, .35, -1.4);
                to = from.add(0, 16, 0);
                shot(34, w(2.6, 1.5, 1.6), w(1.9, .9, .4), w(0, 1, 0), w(0, .3, -.8), 60, 48, "1");
                shot(30, w(.9, 1.1, -.4), w(.4, 1.6, -.6), from, from, 52, 42, "2");
                shot(36, w(.6, 2.4, -.9), w(.4, 11, -1.1), from.add(0, .4, 0), from.add(0, 14, 0), 60, 80, "3");
                shot(56, to, to, to, to, 70, 70, "");
            }
            case SurgeryScene.FREEZE -> {
                shot(34, w(2.6, 2.1, 3.0), w(1.8, 1.7, 2.6), w(0, .7, 0), w(0, .7, 0), 60, 52, "1");
                shot(34, w(-.95, 2.1, .8), w(-.65, 1.6, .45), w(-.6, .7, 0), w(-.6, .7, 0), 52, 40, "2");
                shot(24, w(.3, .7, 1.4), w(0, .65, 2.6), w(0, .45, .5), w(0, .6, 0), 46, 55, "3");
            }
            case SurgeryScene.REPAIR -> {                                                                      // o tanque fica a direita, na frente
                shot(34, w(-2.7, 2.2, 3.9), w(-1.9, 1.9, 3.3), w(0, 1.25, 0), w(0, 1.3, 0), 60, 52, "1");
                shot(22, w(2.2, 1.55, 2.5), w(1.9, 1.35, 2.2), w(1, 1, .97), w(.9, 1.05, .9), 50, 42, "2");
                shot(34, w(-.9, 1.9, 2.9), w(.6, 1.6, 2.9), w(0, 1.35, 0), w(0, 1.3, 0), 42, 36, "3");
                shot(26, w(.5, .8, 2.7), w(0, 1.3, 3.2), w(0, 1.35, 0), w(0, 1.35, 0), 52, 56, "4");
            }
            case SurgeryScene.MODULE -> {                                                                      // a camera vai ate a parte que muda
                var all = com.modtek.surgery.Rig.Module.values();
                var part = data >= 100 ? com.modtek.surgery.Rig.Part.TORSO : all[Math.min(all.length - 1, data)].part;
                boolean back = part == com.modtek.surgery.Rig.Part.BACK;
                double y = data >= 100 ? 1.65 : new double[]{2.05, 1.35, 1.35, .75, 1.6}[part.ordinal()], f = back ? -1 : 1, r = part == com.modtek.surgery.Rig.Part.ARMS ? -.35 : 0;
                shot(24, w(-2.7, 2.2, 3.9), w(-1.9, 1.9, 3.3), w(0, 1.25, 0), w(0, 1.3, 0), 60, 52, "1");
                shot(30, w(r - .8, y + .25, f * (back ? 2.0 : 1.9)), w(r + .5, y + .1, f * (back ? 1.9 : 1.7)), w(r, y, 0), w(r, y, 0), 50, 40, "2");
                shot(20, w(.5, .8, 2.7), w(0, 1.3, 3.2), w(0, 1.35, 0), w(0, 1.35, 0), 52, 56, "3");
            }
            case SurgeryScene.RESULT -> {
                boolean ok = (data & 255) > 0;
                shot(40, ok ? w(.5, .7, 2.6) : w(.2, 1.7, 1.2), ok ? w(.25, 1.3, 2.9) : w(.3, 1.6, 1.4), w(0, 1.3, 0), w(0, 1.3, 0), 50, 56, "");
            }
            default -> {}
        }
        float last = SHOTS.isEmpty() ? 0 : SHOTS.get(SHOTS.size() - 1).to;
        swap = is(SurgeryScene.TRANSFER) || is(SurgeryScene.ENTER) ? AdvancedSurgeryStationBlockEntity.TRANSFER_DURATION
                : is(SurgeryScene.RETURN) || is(SurgeryScene.FLESH) || is(SurgeryScene.THAW) || is(SurgeryScene.RESERVE) ? SurgeryScene.RETURN_AT : Integer.MAX_VALUE;
        end = is(SurgeryScene.IMPLANT) ? Integer.MAX_VALUE : Math.round(last) + 16;                  // os ultimos 16 ticks levam a camera de volta aos olhos
    }

    /** Pelos olhos de quem acorda deitado: o teto, depois os proprios pes, depois a sala. */
    private static void wakeOnBed(Vec3 head) {
        Vec3 up = head.add(0, .12, 0);
        shot(36, up, up, up.add(right.scale(.25)).add(0, 1, 0), up.add(right.scale(.4)).add(0, 1, 0), 70, 70, "");
        shot(20, up, up.add(right.scale(.25)).add(0, .55, 0), up.add(right.scale(.4)).add(0, 1, 0), up.add(right.scale(1.6)).add(front.scale(.6)).add(0, .1, 0), 70, 70, "");
        shot(8, up.add(right.scale(.25)).add(0, .55, 0), up.add(right.scale(.3)).add(0, .7, 0), up.add(right.scale(1.6)).add(front.scale(.6)).add(0, .1, 0), up.add(front.scale(1.6)).add(0, .2, 0), 70, 70, "");
    }

    @Nullable
    private static SurgicalChamberBlockEntity chamber() {
        Minecraft mc = Minecraft.getInstance();
        BlockPos c = BlockPos.containing(base.add(front)).below();
        return mc.level != null && mc.level.getBlockEntity(c) instanceof SurgicalChamberBlockEntity be ? be : null;
    }

    private static ImplantType implant() { return ImplantType.values()[Math.min(ImplantType.values().length - 1, is(SurgeryScene.RESULT) ? data >> 8 & 255 : data & 255)]; }

    private static boolean removing() { return is(SurgeryScene.RESULT) ? (data >> 16 & 1) != 0 : (data & 256) != 0; }

    /** A Camara Cirurgica demora o quanto a maquina demorar: a tomada vem do estado dela. */
    private static Shot live(float t) {
        SurgicalChamberBlockEntity be = chamber();
        int stage = be == null ? 0 : be.clientStage();
        float k = be == null ? 0 : be.clientProgress();
        Vec3 head = w(0, 1.62, 0);
        if (stage <= SurgicalChamberBlockEntity.SCAN) {                                                       // sobe dos pes a cabeca junto com o anel
            float u = .25f + 1.35f * Mth.clamp(k * 1.15f, 0, 1);
            Vec3 p = w(.35, u + .1, 2.3), l = w(0, u, 0);
            return new Shot(0, 1, p, p, l, l, 50, 50, "scan");
        }
        if (stage == SurgicalChamberBlockEntity.SEDATE) {                                                     // pelos olhos do paciente, a luz da sala apagando
            Vec3 p = w(0, 1.66, .3);
            return new Shot(0, 1, p, p, w(0, 1.9 + k * .5, 1.3), w(0, 1.9 + k * .5, 1.3), 70, 60, "sedate");
        }
        if (stage == SurgicalChamberBlockEntity.CLOSE) return new Shot(0, 1, w(.3, 1.5, 1.6 + k * 1.6), w(.3, 1.5, 1.6 + k * 1.6), w(0, 1.4, 0), w(0, 1.4, 0), 50, 50, "close");
        ImplantType type = implant();
        boolean chest = type == ImplantType.EXO_SERVO || type == ImplantType.THERMAL_CORE || type == ImplantType.KINETIC_SHIELD || type == ImplantType.ECHO;
        float len = 46, x = t % (len * 4), in = (x % len) / len;
        return switch ((int) (x / len)) {
            case 0 -> chest ? new Shot(0, 1, w(.45, 1.45, 2.1 - in * .3), w(.45, 1.45, 2.1 - in * .3), w(0, 1.15, 0), w(0, 1.15, 0), 50, 50, "op") : new Shot(0, 1, w(.3, 1.78, 1.25 - in * .2), w(.3, 1.78, 1.25 - in * .2), head, head, 46, 46, "op");
            case 1 -> new Shot(0, 1, w(-.9 + in * .5, 1.7, 3.5), w(-.9 + in * .5, 1.7, 3.5), w(0, 1.25, 0), w(0, 1.25, 0), 45, 45, "op");
            case 2 -> new Shot(0, 1, w(-.35, .45 + in * .25, 1.35), w(-.35, .45 + in * .25, 1.35), w(0, 1.55, 0), w(0, 1.55, 0), 58, 58, "op");
            default -> chest ? new Shot(0, 1, w(-.5 + in, 1.1, 1.9), w(-.5 + in, 1.1, 1.9), w(0, 1.05, 0), w(0, 1.05, 0), 52, 52, "op") : new Shot(0, 1, w(-.32 + in * .6, 1.62, .98), w(-.32 + in * .6, 1.62, .98), head, head, 40, 40, "op");
        };
    }

    // ------------------------------------------------------------------ camera
    private static float ease(float k) { return k * k * (3 - 2 * k); }

    private static Shot current(float t) {
        if (is(SurgeryScene.IMPLANT)) return live(t);
        for (Shot s : SHOTS) if (t < s.to) return s;
        return SHOTS.get(SHOTS.size() - 1);
    }

    private static void frame(float pt) {
        Minecraft mc = Minecraft.getInstance();
        if (eye == null || mc.player == null || SHOTS.isEmpty() && !is(SurgeryScene.IMPLANT)) return;
        float t = age + pt;
        Shot s = current(t);
        float k = ease(Mth.clamp((t - s.from) / (s.to - s.from), 0, 1));
        Vec3 p = s.p0.lerp(s.p1, k), l = s.l0.lerp(s.l1, k);
        fov = Mth.lerp(k, s.fov0, s.fov1);
        float home = end == Integer.MAX_VALUE ? 0 : ease(Mth.clamp((t - (end - 16)) / 16f, 0, 1));
        if (is(SurgeryScene.RESERVE) && t >= swap) {                                                         // ja pelos olhos do outro corpo, onde quer que ele esteja
            float nod = (1 - ease(Mth.clamp((t - swap) / 50f, 0, 1))) * 38;
            eye.put(mc.player.getEyePosition(pt), mc.player.getViewYRot(pt), mc.player.getViewXRot(pt) + nod);
            return;
        }
        eye.aim(p, l);
        if (home > 0) {                                                                                       // termina exatamente nos olhos do jogador
            Vec3 e = mc.player.getEyePosition(pt);
            float yaw = Mth.rotLerp(home, eye.getYRot(), mc.player.getViewYRot(pt)), pitch = Mth.lerp(home, eye.getXRot(), mc.player.getViewXRot(pt));
            fov = Mth.lerp(home, fov, mc.options.fov().get());
            eye.put(p.lerp(e, home), yaw, pitch);
        }
    }

    @SubscribeEvent
    public static void onFrame(TickEvent.RenderTickEvent e) {
        if (e.phase == TickEvent.Phase.START && eye != null) frame(Minecraft.getInstance().isPaused() ? 0 : e.renderTickTime);
    }

    @SubscribeEvent
    public static void onFov(ViewportEvent.ComputeFov e) {
        if (eye != null && e.usedConfiguredFov()) e.setFOV(fov);
    }

    @SubscribeEvent
    public static void onAngles(ViewportEvent.ComputeCameraAngles e) {
        if (eye == null) return;
        float t = age + (float) e.getPartialTick(), near = swap == Integer.MAX_VALUE ? 0 : Mth.clamp(1 - Math.abs(t - swap) / 14f, 0, 1);
        if (is(SurgeryScene.RESULT) && (data & 255) == 0) near = Mth.clamp(1 - t / 24f, 0, 1);                 // complicacao: tudo treme
        float hand = .35f;                                                                                    // camera de mao, bem de leve
        e.setYaw(e.getYaw() + Mth.sin(t * .07f) * hand + Mth.sin(t * 2.1f) * near * 1.3f);
        e.setPitch(e.getPitch() + Mth.sin(t * .09f + 1) * hand + Mth.sin(t * 2.7f) * near * 1.3f);
        if (swap != Integer.MAX_VALUE && t >= swap) e.setRoll((1 - ease(Mth.clamp((t - swap) / 55f, 0, 1))) * 16f);
    }

    // ------------------------------------------------------------------ tempo e som
    private static void sound(SoundEvent s, float vol, float pitch) { Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(s, pitch, vol)); }

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent e) {
        Minecraft mc = Minecraft.getInstance();
        if (e.phase != TickEvent.Phase.END || eye == null || mc.isPaused()) return;
        if (mc.level != level || mc.player == null || !mc.player.isAlive() || mc.getCameraEntity() != eye && mc.getCameraEntity() != mc.player) {
            finish();
            return;
        }
        if (mc.options.keyJump.isDown() && age > 10) {
            finish();
            return;
        }
        age++;
        boolean human = is(SurgeryScene.RETURN) || is(SurgeryScene.FLESH) || is(SurgeryScene.THAW);
        if (swap != Integer.MAX_VALUE) {
            if (age == swap - 40) sound(com.modtek.sovereign.registry.ModSounds.ENERGY_CHARGE.get(), .7f, human ? .8f : 1.1f);
            if (age == swap) sound(com.modtek.sovereign.registry.ModSounds.ENERGY_PULSE.get(), .8f, human ? .7f : 1.2f);
            if (human && age > swap - 60 && age < swap + 60 && age % (age < swap ? 26 : 18) == 0) sound(SoundEvents.WARDEN_HEARTBEAT, 1f, 1f);
            if (!human && age == swap + 12) sound(ModSounds.get("machine.gears"), .5f, 1.4f);
            if (!human && age > swap + 12 && age < swap + 44 && age % 8 == 0) sound(com.modtek.sovereign.registry.ModSounds.UI_CLICK.get(), .5f, 1.4f);
        }
        if ((is(SurgeryScene.FREEZE) || is(SurgeryScene.THAW)) && age == 4) sound(com.modtek.sovereign.registry.ModSounds.LIQUID_HISS.get(), .8f, .7f);
        if (is(SurgeryScene.FREEZE) && age == 36) sound(SoundEvents.GLASS_PLACE, .8f, .6f);
        if (is(SurgeryScene.RESULT) && age == 1) sound((data & 255) > 0 ? com.modtek.sovereign.registry.ModSounds.CHIME.get() : ModSounds.get("machine.alarm"), .7f, 1f);
        if (is(SurgeryScene.IMPLANT) && age > 20 && chamber() != null && chamber().clientStage() == SurgicalChamberBlockEntity.IDLE && age > 60) finish();
        else if (age >= end) finish();
    }

    // ------------------------------------------------------------------ nada de mao, tela ou clique durante o filme
    @SubscribeEvent
    public static void onHand(RenderHandEvent e) { if (eye != null) e.setCanceled(true); }

    @SubscribeEvent
    public static void onClick(InputEvent.InteractionKeyMappingTriggered e) {
        if (eye == null) return;
        e.setSwingHand(false);
        e.setCanceled(true);
    }

    @SubscribeEvent
    public static void onScreen(ScreenEvent.Opening e) {
        if (eye != null && e.getNewScreen() instanceof net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?>) e.setCanceled(true);
    }

    /** Quem esta deitado na mesa nao aparece tambem em pe; e quem acorda ve pelos proprios olhos, sem ver a propria nuca. */
    @SubscribeEvent
    public static void onPlayer(RenderPlayerEvent.Pre e) {
        if (AdvancedSurgeryStationRenderer.onTable(e.getEntity())) {
            e.setCanceled(true);
            return;
        }
        if (eye == null || e.getEntity() != Minecraft.getInstance().player) return;
        boolean eyes = age >= swap - 1 || is(SurgeryScene.IMPLANT) && chamber() != null && chamber().clientStage() == SurgicalChamberBlockEntity.SEDATE;
        String sub = SHOTS.isEmpty() ? "" : current(age).sub;
        if (eyes || is(SurgeryScene.FREEZE) && sub.equals("3") || is(SurgeryScene.THAW) && sub.equals("2")) e.setCanceled(true);   // a camera passa por dentro dele
        else if (is(SurgeryScene.RESERVE)) {
            float k = Mth.clamp((age + e.getPartialTick() - 6) / 16f, 0, 1);
            var axis = new org.joml.Vector3f((float) right.x, 0, (float) right.z);
            e.getPoseStack().pushPose();
            e.getPoseStack().mulPose(new org.joml.Quaternionf().rotationAxis(k * k * 1.5f, axis));
            e.getPoseStack().translate(0, .12 * k, 0);
            fell = true;
        }
    }

    private static boolean fell;

    @SubscribeEvent
    public static void onPlayerDone(RenderPlayerEvent.Post e) {
        if (!fell) return;
        fell = false;
        e.getPoseStack().popPose();
    }

    @SubscribeEvent
    public static void onName(net.minecraftforge.client.event.RenderNameTagEvent e) { if (eye != null) e.setResult(net.minecraftforge.eventbus.api.Event.Result.DENY); }

    // ------------------------------------------------------------------ luz no mundo
    @SubscribeEvent
    public static void onWorld(RenderLevelStageEvent e) {
        if (eye == null || e.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        Minecraft mc = Minecraft.getInstance();
        MultiBufferSource.BufferSource buf = mc.renderBuffers().bufferSource();
        PoseStack ps = e.getPoseStack();
        Vec3 c = e.getCamera().getPosition();
        ps.pushPose();
        ps.translate(-c.x, -c.y, -c.z);
        float t = age + e.getPartialTick();
        if (swap != Integer.MAX_VALUE && t < swap + 4) mind(ps, buf, t);
        if (is(SurgeryScene.IMPLANT)) implantLight(ps, buf, t);
        if (is(SurgeryScene.FREEZE) || is(SurgeryScene.THAW) && t < swap) mist(ps, buf, t);
        ps.popPose();
        com.mojang.blaze3d.systems.RenderSystem.depthMask(false);                                             // luz nao tampa luz
        buf.endBatch();
        com.mojang.blaze3d.systems.RenderSystem.depthMask(true);
    }

    /** A consciencia: sai de uma cabeca em fios de luz, junta num nucleo e entra na outra. */
    private static void mind(PoseStack ps, MultiBufferSource buf, float t) {
        float go = Mth.clamp((t - (swap - 58)) / 56f, 0, 1), rise = Mth.clamp((t - 30) / 30f, 0, 1);
        int c = is(SurgeryScene.FLESH) ? RED : robotic() ? CYAN : WARM;
        double arc = .35 + from.distanceTo(to) * .12;
        float pulse = .8f + .2f * Mth.sin(t * .5f);
        glow(ps, buf, from, .32f * rise * (1 - go * .8f) * pulse, c, .8f * rise);
        if (go <= 0) return;
        for (int i = 0; i < 26; i++) {                                                                        // fio de contas em helice
            float k = go * 1.15f - i * .022f;
            if (k <= 0 || k >= 1) continue;
            Vec3 p = from.lerp(to, k).add(0, Math.sin(k * Math.PI) * arc, 0);
            double a = k * 22 + t * .25, w = .1 * Math.sin(k * Math.PI);
            glow(ps, buf, p.add(right.scale(Math.cos(a) * w)).add(0, Math.sin(a) * w, 0), i == 0 ? .3f : .13f - i * .003f, i % 3 == 0 ? 0xFFFFFF : c, i == 0 ? 1f : .9f - i * .025f);
        }
        glow(ps, buf, to, .55f * go * go * pulse, c, go);
    }

    private static void glow(PoseStack ps, MultiBufferSource buf, Vec3 p, float r, int rgb, float a) { Fx.glow(ps, buf, (float) p.x, (float) p.y, (float) p.z, r, rgb, a); }

    private static void ring(PoseStack ps, MultiBufferSource buf, Vec3 p, float r, float w, int rgb, float a) { Fx.ring(ps, buf, (float) p.x, (float) p.y, (float) p.z, r, w, rgb, a); }

    /** Nevoa gelada escorrendo da capsula. */
    private static void mist(PoseStack ps, MultiBufferSource buf, float t) {
        for (int i = 0; i < 22; i++) {
            float k = (t * .012f + i * .0454f) % 1f;
            double r = -1 + (i * .37) % 2, f = .45 + k * .8;
            glow(ps, buf, w(r + Math.sin(i * 3 + t * .02) * .1, .95 - k * .9, f), .16f + k * .22f, ICE, .28f * (1 - k) * Math.min(1, k * 6));
        }
    }

    private static final int[] TYPE_COLOR = {0x5BE7FF, 0x6BFFB0, 0xFFB347, 0xFF6A3A, 0x6FA8FF, 0xFFF3A0, 0xC58BFF, 0xFF8BD8};

    /** Cada chip acende o corpo de um jeito. */
    private static void implantLight(PoseStack ps, MultiBufferSource buf, float t) {
        SurgicalChamberBlockEntity be = chamber();
        if (be == null) return;
        ImplantType type = implant();
        int c = TYPE_COLOR[type.ordinal()];
        float k = be.clientProgress();
        if (be.clientStage() == SurgicalChamberBlockEntity.SCAN) {
            float u = .05f + 1.8f * Mth.clamp(k * 1.15f, 0, 1);
            ring(ps, buf, w(0, u, 0), .46f, .05f, c, .9f);
            ring(ps, buf, w(0, u - .06, 0), .43f, .02f, c, .4f);
            return;
        }
        if (be.clientStage() != SurgicalChamberBlockEntity.OPERATE) return;
        if (removing()) k = 1 - k;
        Vec3 head = w(0, 1.62, 0), chest = w(0, 1.2, 0);
        float p = .75f + .25f * Mth.sin(t * .35f);
        Vec3 chip = head.add(front.scale(.55 - .25 * k)).add(0, .3 - .2 * k, 0);                               // o chip desce ate o corpo (ou sai dele)
        glow(ps, buf, chip, .14f, c, 1f);
        ring(ps, buf, chip, .1f + .02f * p, .02f, 0xFFFFFF, .8f);
        switch (type) {
            case NEURAL_LINK -> {                                                                             // sinapses acendendo em volta da cabeca
                for (int i = 0; i < 14; i++) {
                    double a = i * 2.4 + t * .02, y = (i / 14.0 - .5) * .6;
                    float on = Mth.clamp(k * 16 - i, 0, 1) * (.5f + .5f * Mth.sin(t * .4f + i * 1.9f));
                    glow(ps, buf, head.add(right.scale(Math.cos(a) * .42)).add(front.scale(Math.sin(a) * .42)).add(0, y, 0), .1f, c, on);
                }
            }
            case OPTIC_HUD -> {                                                                               // os dois olhos e a mira
                for (int s = -1; s <= 1; s += 2) glow(ps, buf, head.add(right.scale(.12 * s)).add(front.scale(.27)), .12f * p, c, .5f + .5f * k);
            }
            case EXO_SERVO -> {                                                                               // aneis correndo por bracos e pernas
                for (int i = 0; i < 4; i++) ring(ps, buf, w(0, .15 + (i * .4 + t * .02) % 1.5, 0), .42f, .035f, c, .7f * k + .15f);
            }
            case THERMAL_CORE -> {                                                                            // um nucleo quente no peito
                glow(ps, buf, chest.add(front.scale(.16)), (.25f + .35f * k) * p, c, .9f);
                glow(ps, buf, chest.add(front.scale(.16)), .12f, 0xFFF0B0, 1f);
            }
            case KINETIC_SHIELD -> {                                                                          // uma bolha de aneis se fechando
                for (int i = 0; i < 9; i++) {
                    float y = -.9f + i * .225f, r = Mth.sqrt(1 - y * y) * .5f;
                    ring(ps, buf, w(0, .95 + y, 0), r, .02f, c, Mth.clamp(k * 10 - i, 0, 1) * .8f * p);
                }
            }
            case PHOTONIC -> {                                                                                // a luz se abre em cores
                int[] rainbow = {0xFF5A5A, 0xFFB347, 0xFFF36B, 0x6BFF8A, 0x5BC8FF, 0xB47BFF};
                for (int i = 0; i < 6; i++) for (int j = 1; j < 7; j++) {
                    double a = (i - 2.5) * .28 + Math.sin(t * .03) * .1, d = j * .09 * (.4 + k);
                    glow(ps, buf, head.add(right.scale(Math.sin(a) * d)).add(0, Math.cos(a) * d + .2, 0), .07f, rainbow[i], .8f - j * .1f);
                }
            }
            case CYMATIC -> {                                                                                 // ondas de som saindo da cabeca
                for (int i = 0; i < 4; i++) {
                    float q = (t * .03f + i * .25f) % 1f;
                    ring(ps, buf, head.add(0, (i - 1.5) * .05, 0), .15f + q * .75f, .03f, c, (1 - q) * (.4f + .6f * k));
                }
            }
            case ECHO -> {                                                                                    // copias do corpo ao lado do corpo
                for (int s = -1; s <= 1; s += 2) for (int j = 0; j < 6; j++)
                    glow(ps, buf, w(s * (.1 + .3 * k) * p, .2 + j * .29, 0), .17f, c, .35f * k + .1f);
            }
        }
    }

    // ------------------------------------------------------------------ tela
    /** Quanto a palpebra esta fechada, de 0 a 1. */
    private static float lids(float t) {
        if (is(SurgeryScene.IMPLANT)) {
            SurgicalChamberBlockEntity be = chamber();
            return be != null && be.clientStage() == SurgicalChamberBlockEntity.SEDATE ? Mth.clamp(be.clientProgress() * 1.5f - .35f + .18f * Mth.sin(t * .35f), 0, 1) : 0;
        }
        float a = t - swap;
        if (swap == Integer.MAX_VALUE || a < 0) return 0;
        boolean human = !robotic();
        if (!human) return a < 8 ? 1 : 0;                                                                     // a maquina liga; nao pisca
        float open = a < 8 ? 0 : a < 16 ? .35f * (a - 8) / 8 : a < 22 ? .35f * (1 - (a - 16) / 6) : a < 34 ? .75f * (a - 22) / 12 : a < 38 ? .75f - .5f * (a - 34) / 4 : .25f + .75f * (a - 38) / 10;
        return 1 - Mth.clamp(open, 0, 1);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onGui(RenderGuiEvent.Pre e) {
        if (eye == null) return;
        e.setCanceled(true);
        Minecraft mc = Minecraft.getInstance();
        GuiGraphics g = e.getGuiGraphics();
        Font font = mc.font;
        int w = e.getWindow().getGuiScaledWidth(), h = e.getWindow().getGuiScaledHeight();
        float t = age + e.getPartialTick(), out = end == Integer.MAX_VALUE ? 1 : Mth.clamp((end - t) / 14f, 0, 1), in = ease(Mth.clamp(t / 10f, 0, 1)) * out;
        boolean robot = robotic();
        float a = t - swap;
        if (swap != Integer.MAX_VALUE) {
            float flash = a < 0 ? Mth.clamp(1 + a / 7f, 0, 1) : Mth.clamp(1 - a / 12f, 0, 1);
            if (flash > .02f) g.fill(0, 0, w, h, (int) (flash * 235) << 24 | (robot ? 0xD8F8FF : 0xFFF2E0));
        }
        if (is(SurgeryScene.FREEZE)) frost(g, w, h, Mth.clamp(t / 90f, 0, 1) * out);
        if (is(SurgeryScene.THAW) && a > 0) frost(g, w, h, Mth.clamp(1 - a / 50f, 0, 1));
        if (is(SurgeryScene.RESULT) && (data & 255) == 0 && t < 30) g.fill(0, 0, w, h, (int) ((.35f + .25f * Mth.sin(t)) * (1 - t / 30f) * 255) << 24 | 0xD01818);
        float lid = lids(t);
        if (lid > 0) {
            int y = Math.round(h * .5f * lid);
            for (int i = 0; i < 10; i++) {                                                                    // borda macia, como um olho mesmo
                int soft = (int) (255 * (1 - i / 10f)) << 24;
                g.fill(0, y + i * 3, w, y + i * 3 + 3, soft);
                g.fill(0, h - y - i * 3 - 3, w, h - y - i * 3, soft);
            }
            g.fill(0, 0, w, y, 0xFF000000);
            g.fill(0, h - y, w, h, 0xFF000000);
        }
        if (robot && a > 4 && a < 66) boot(g, font, w, h, a - 4);
        // faixas de cinema
        int bar = Math.round(h * .1f * in);
        g.fill(0, 0, w, bar, 0xFF000000);
        g.fill(0, h - bar, w, h, 0xFF000000);
        if (in < .6f) return;
        boolean waking = swap != Integer.MAX_VALUE && a > 0;
        if (!waking) {
            Component title = is(SurgeryScene.IMPLANT) ? Component.translatable(removing() ? "scene.modtek.implant.remove" : "scene.modtek.implant.title", implant().displayName())
                    : is(SurgeryScene.RESULT) ? Component.translatable((data & 255) == 0 ? "scene.modtek.result.fail" : removing() ? "scene.modtek.result.removed" : "scene.modtek.result.ok", implant().displayName(), data & 255)
                    : Component.translatable("scene.modtek." + kind + ".title");
            g.drawCenteredString(font, title, w / 2, Math.max(4, bar / 2 - 4), is(SurgeryScene.RESULT) ? (data & 255) == 0 ? 0xFFFF6A5A : 0xFF8CFFB8 : 0xFFE8F6FF);
            Shot s = current(t);
            if (!s.sub.isEmpty()) {
                Component sub = is(SurgeryScene.IMPLANT) ? Component.translatable("scene.modtek.implant." + (s.sub.equals("op") ? "op." + implant().id : s.sub)) : Component.translatable("scene.modtek." + kind + "." + s.sub);
                String text = sub.getString();
                float since = is(SurgeryScene.IMPLANT) ? 99 : t - s.from;
                text = text.substring(0, Math.min(text.length(), (int) (since * 2.6f)));                       // escreve letra por letra
                int tw = font.width(sub.getString());
                g.drawString(font, text, (w - tw) / 2, h - bar - 18, 0xFFBFEFFF, true);
            }
        }
        float done = is(SurgeryScene.IMPLANT) ? chamber() == null ? 0 : (Math.max(0, chamber().clientStage() - 1) + chamber().clientProgress()) / 4f : swap != Integer.MAX_VALUE ? Mth.clamp(t / swap, 0, 1) : Mth.clamp(t / end, 0, 1);
        int bw = Math.min(180, w / 3), by = h - Math.max(8, bar / 2);
        g.fill((w - bw) / 2, by, (w + bw) / 2, by + 2, 0xFF25313C);
        g.fill((w - bw) / 2, by, (w - bw) / 2 + Math.round(bw * done), by + 2, robot ? 0xFF7FE8FF : 0xFFFFC9A0);
        Component skip = Component.translatable("scene.modtek.skip", mc.options.keyJump.getTranslatedKeyMessage());
        g.drawString(font, skip, w - font.width(skip) - 8, h - Math.max(12, bar / 2 + 4), 0xFF7F8C98, false);
    }

    /** A maquina ligando, linha por linha, e a mira se fechando. */
    private static void boot(GuiGraphics g, Font font, int w, int h, float a) {
        float fade = Mth.clamp((62 - a) / 10f, 0, 1);
        int alpha = Math.max(8, (int) (255 * fade)) << 24, x = w / 2 - 130, y = h / 2 - 40;
        for (int i = 0; i < h; i += 3) g.fill(0, i, w, i + 1, (int) (38 * fade) << 24 | 0x0A2A34);
        g.fill(x - 8, y - 6, x + 262, y + 67, (int) (150 * fade) << 24 | 0x04141A);
        for (int i = 0; i < 5; i++) {
            float k = a - 4 - i * 8;
            if (k < 0) break;
            Component name = Component.translatable("scene.modtek.boot." + i);
            g.drawString(font, name, x, y + i * 13, alpha | 0x7FE8FF, false);
            if (k > 5) g.drawString(font, "OK", x + 240, y + i * 13, alpha | 0x8CFFB8, false);
        }
        int r = Math.round(Mth.lerp(ease(Mth.clamp(a / 40f, 0, 1)), h * .6f, 26)), cx = w / 2, cy = h / 2 + 50;
        for (int s = -1; s <= 1; s += 2) {
            g.fill(cx + s * r - 1, cy - 8, cx + s * r + 1, cy + 8, alpha | 0x7FE8FF);
            g.fill(cx - 8, cy + s * Math.min(r, 40) - 1, cx + 8, cy + s * Math.min(r, 40) + 1, alpha | 0x7FE8FF);
        }
    }

    /** Geada entrando pelas bordas da tela. */
    private static void frost(GuiGraphics g, int w, int h, float k) {
        int n = 14, reach = Math.round(h * .3f * k);
        for (int i = 0; i < n; i++) {
            int a = (int) (150 * k * (1 - i / (float) n)) << 24 | 0xE6F8FF, s = Math.max(1, reach / n), o = i * s;
            g.fill(o, o, w - o, o + s, a);
            g.fill(o, h - o - s, w - o, h - o, a);
            g.fill(o, o + s, o + s, h - o - s, a);
            g.fill(w - o - s, o + s, w - o, h - o - s, a);
        }
    }
}
