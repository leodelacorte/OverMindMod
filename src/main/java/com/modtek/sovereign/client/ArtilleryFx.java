package com.modtek.sovereign.client;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.modtek.ModTek;
import com.modtek.sovereign.artillery.ArmWeapon;
import com.modtek.sovereign.client.fx.ArmorPalette;
import com.modtek.sovereign.client.fx.AttackShapes;
import com.modtek.sovereign.client.fx.DroneShape;
import com.modtek.sovereign.client.fx.LiquidShade;
import com.modtek.sovereign.client.fx.LiquidShapes;
import com.modtek.sovereign.client.fx.StrikeShapes;
import com.modtek.sovereign.client.fx.WeaponShapes;
import com.modtek.sovereign.energy.ForgedMetal;
import com.modtek.sovereign.network.ArtilleryFxPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Tiros, feixe, lanças, mísseis e impactos da artilharia, todos de metal líquido na liga do peitoral:
 * gotas, jatos e respingos sólidos e cromados, com um toque de luz na cor da liga.
 */
@Mod.EventBusSubscriber(modid = ModTek.MOD_ID, value = Dist.CLIENT)
public final class ArtilleryFx {
    private static final int TRACER_TICKS = 7;
    private static final int BLAST_TICKS = 15;
    private static final double BEAM_RANGE = 40.0D;

    private static final class Tracer {
        final int caster;
        final Vec3 end;
        final boolean hit;
        int age;

        Tracer(int caster, Vec3 end, boolean hit) {
            this.caster = caster;
            this.end = end;
            this.hit = hit;
        }
    }

    private static final class Blast {
        final int caster;
        final Vec3 at;
        final float radius;
        int age;

        Blast(int caster, Vec3 at, float radius) {
            this.caster = caster;
            this.at = at;
            this.radius = radius;
        }
    }

    private static final int SLASH_TICKS = 7;
    private static final int SHOCK_TICKS = 14;
    private static final int LASH_TICKS = 11;

    /** Efeito curto do Guerreiro: quem fez, para onde e há quanto tempo. */
    private static final class Strike {
        final int caster;
        final Vec3 at;
        final Vec3 to;
        final int style;
        int age;

        Strike(int caster, Vec3 at, Vec3 to, int style) {
            this.caster = caster;
            this.at = at;
            this.to = to;
            this.style = style;
        }
    }

    private static final class Drone {
        Vec3 previous;
        Vec3 position;
        float previousYaw;
        float yaw;
        int age;

        Drone(Vec3 position, float yaw) {
            this.previous = this.position = position;
            this.previousYaw = this.yaw = yaw;
        }
    }

    /** Onde está o drone de um jogador, ou nulo. */
    static Vec3 dronePosition(int owner) {
        Drone drone = DRONES.get(owner);
        return drone == null ? null : drone.position;
    }

    private static final List<Strike> SLASHES = new ArrayList<>();
    private static final List<Strike> SHOCKS = new ArrayList<>();
    private static final List<Strike> LASHES = new ArrayList<>();
    private static final Map<Integer, Drone> DRONES = new HashMap<>();

    private static final int STRIDE = 8, TRAIL = 11;

    private static final class Volley {
        double[] data = new double[0];
        /** Por onde cada projétil passou, o mais recente primeiro. */
        final Map<Integer, ArrayDeque<Vec3>> trails = new HashMap<>();
        int age;
    }

    /** Dados de um quadro de desenho. */
    record Frame(BufferBuilder buf, PoseStack pose, Vec3 camera, float partialTick, float time) {
    }

    private static final List<Tracer> TRACERS = new ArrayList<>();
    private static final List<Blast> BLASTS = new ArrayList<>();
    private static final Map<Integer, Volley> VOLLEYS = new HashMap<>();

    private ArtilleryFx() {
    }

    public static void accept(ArtilleryFxPacket msg) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }
        double[] d = msg.data();
        if (msg.kind() == ArtilleryFxPacket.PLANETARY) {
            PlanetaryFx.accept(msg.casterId(), Math.round(msg.value()), d);
            return;
        }
        if (msg.kind() == ArtilleryFxPacket.BLAST && d.length >= 3) {
            BLASTS.add(new Blast(msg.casterId(), new Vec3(d[0], d[1], d[2]), msg.value()));
            if (msg.value() >= 2.0F && mc.player != null && mc.player.distanceToSqr(d[0], d[1], d[2]) < 400.0D) {
                ClientVfxHandler.triggerCameraShake(5.0F, 0.4F);
            }
            return;
        }
        if (msg.kind() == ArtilleryFxPacket.DRONE) {
            if (msg.value() <= 0.0F || d.length < 4) {
                DRONES.remove(msg.casterId());
                return;
            }
            Vec3 at = new Vec3(d[0], d[1], d[2]);
            Drone drone = DRONES.computeIfAbsent(msg.casterId(), id -> new Drone(at, (float) d[3]));
            drone.previous = drone.position;
            drone.position = at;
            drone.previousYaw = drone.yaw;
            drone.yaw = (float) d[3];
            drone.age = 0;
            return;
        }
        if (msg.kind() == ArtilleryFxPacket.SLAM && d.length >= 3) {
            Vec3 at = new Vec3(d[0], d[1], d[2]);
            SHOCKS.add(new Strike(msg.casterId(), at, at, 0));
            BLASTS.add(new Blast(msg.casterId(), at.add(0.0D, 0.2D, 0.0D), 1.8F));
            if (mc.player != null && mc.player.distanceToSqr(at) < 300.0D) {
                ClientVfxHandler.triggerCameraShake(7.0F, 0.6F);
            }
            return;
        }
        if (msg.kind() == ArtilleryFxPacket.PROJECTILES) {
            Volley volley = VOLLEYS.computeIfAbsent(msg.casterId(), id -> new Volley());
            volley.data = d;
            volley.age = 0;
            Set<Integer> alive = new HashSet<>();
            for (int i = 0; i + STRIDE - 1 < d.length; i += STRIDE) {
                int id = (int) d[i + 7];
                alive.add(id);
                ArrayDeque<Vec3> trail = volley.trails.computeIfAbsent(id, key -> new ArrayDeque<>());
                trail.addFirst(new Vec3(d[i + 1], d[i + 2], d[i + 3]));
                while (trail.size() > TRAIL) {
                    trail.removeLast();
                }
            }
            volley.trails.keySet().retainAll(alive);
            return;
        }
        if (!(mc.level.getEntity(msg.casterId()) instanceof Player caster)) {
            return;
        }
        WeaponClient.State state = WeaponClient.state(caster);
        switch (msg.kind()) {
            case ArtilleryFxPacket.SHOT -> {
                if (d.length >= 3) {
                    TRACERS.add(new Tracer(msg.casterId(), new Vec3(d[0], d[1], d[2]), msg.value() > 0.0F));
                    state.firing = 5;
                    CosmicSoundSynthesizer.play(CosmicSoundSynthesizer.SND_GUN,
                            caster.getX(), caster.getEyeY(), caster.getZ(), 0.55F);
                }
            }
            case ArtilleryFxPacket.SWING -> {
                ArmWeapon weapon = ArmWeapon.byIndex(Math.round(msg.value()));
                state.strike(switch (weapon) {
                    case HAMMER -> 14;
                    case WHIP -> 11;
                    case CLAWS -> 5;
                    default -> 8;
                });
                if (weapon == ArmWeapon.BLADE || weapon == ArmWeapon.CLAWS) {
                    SLASHES.add(new Strike(msg.casterId(), Vec3.ZERO, Vec3.ZERO,
                            (weapon == ArmWeapon.CLAWS ? 2 : 1) * state.strikeSide()));
                }
            }
            case ArtilleryFxPacket.LASH -> {
                if (d.length >= 3) {
                    LASHES.add(new Strike(msg.casterId(), Vec3.ZERO, new Vec3(d[0], d[1], d[2]), 0));
                }
            }
            case ArtilleryFxPacket.BEAM -> state.beam = msg.value() > 0.0F ? 15 : 0;
            case ArtilleryFxPacket.CHARGE -> state.charge = msg.value();
            case ArtilleryFxPacket.METER -> {
                if (caster == mc.player) {
                    WeaponClient.meter = msg.value();
                    WeaponClient.meterBlocked = d.length > 0 && d[0] > 0.0D;
                }
            }
            default -> {
            }
        }
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (event.phase != TickEvent.Phase.END || mc.isPaused()) {
            return;
        }
        if (mc.level == null) {
            TRACERS.clear();
            BLASTS.clear();
            VOLLEYS.clear();
            SLASHES.clear();
            SHOCKS.clear();
            LASHES.clear();
            DRONES.clear();
            return;
        }
        SLASHES.removeIf(s -> ++s.age >= SLASH_TICKS);
        SHOCKS.removeIf(s -> ++s.age >= SHOCK_TICKS);
        LASHES.removeIf(s -> ++s.age >= LASH_TICKS);
        // Drone sem notícia do servidor some
        DRONES.values().removeIf(drone -> ++drone.age > 10);
        TRACERS.removeIf(t -> ++t.age >= TRACER_TICKS);
        BLASTS.removeIf(b -> ++b.age >= BLAST_TICKS);
        // Sem notícia do servidor por alguns ticks, os projéteis somem
        VOLLEYS.values().removeIf(v -> ++v.age > 4 || v.data.length == 0);
    }

    @SubscribeEvent
    public static void onRender(RenderLevelStageEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS || mc.level == null) {
            return;
        }
        float partial = event.getPartialTick();
        float time = mc.level.getGameTime() % 24000L + partial;
        RenderSystem.enableBlend();
        RenderSystem.disableCull();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        Tesselator tess = Tesselator.getInstance();
        BufferBuilder buf = tess.getBuilder();
        Frame frame = new Frame(buf, event.getPoseStack(), event.getCamera().getPosition(), partial, time);

        // O metal é sólido: escreve profundidade
        RenderSystem.defaultBlendFunc();
        RenderSystem.depthMask(true);
        buf.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        TRACERS.forEach(t -> bullet(frame, t));
        VOLLEYS.forEach((caster, volley) -> projectiles(frame, caster, volley));
        BLASTS.forEach(b -> splash(frame, b));
        SLASHES.forEach(s -> slash(frame, s));
        SHOCKS.forEach(s -> shock(frame, s));
        LASHES.forEach(s -> whip(frame, s));
        DRONES.forEach((caster, drone) -> drone(frame, caster, drone));
        for (Player player : mc.level.players()) {
            cannonMetal(frame, player);
        }
        MechaSkillFx.solid(frame);
        PlanetaryFx.solid(frame);
        tess.end();

        // Luz por cima
        RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
        RenderSystem.depthMask(false);
        PoseStack pose = frame.pose;
        pose.pushPose();
        pose.translate(-frame.camera.x, -frame.camera.y, -frame.camera.z);
        Matrix4f mat = pose.last().pose();
        buf.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        TRACERS.forEach(t -> bulletLight(buf, mat, t, partial));
        VOLLEYS.forEach((caster, volley) -> projectileLight(buf, mat, caster, volley, partial));
        BLASTS.forEach(b -> splashLight(buf, mat, b, partial));
        DRONES.forEach((caster, drone) -> droneLight(buf, mat, caster, drone, partial));
        for (Player player : mc.level.players()) {
            cannonLight(buf, mat, player, partial);
        }
        MechaSkillFx.light(buf, mat, partial);
        PlanetaryFx.light(buf, mat, partial);
        tess.end();
        pose.popPose();

        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
    }

    // ===================== Guerreiro =====================

    /** Direção horizontal para onde o jogador olha. */
    private static float[] heading(Player player, float partial) {
        double yaw = Math.toRadians(player.getViewYRot(partial));
        return new float[]{(float) -Math.sin(yaw), (float) Math.cos(yaw)};
    }

    private static void slash(Frame f, Strike s) {
        if (!(Minecraft.getInstance().level.getEntity(s.caster) instanceof Player player)) {
            return;
        }
        float t = Math.min(1.0F, (s.age + f.partialTick) / SLASH_TICKS);
        float side = Math.signum(s.style);
        float[] way = heading(player, f.partialTick);
        Vec3 origin = player.getPosition(f.partialTick).add(0.0D, 1.1D * MechaClient.heighten(player, f.partialTick), 0.0D);
        metal(f, origin, alloy(s.caster), sink -> {
            LiquidShapes.Sink turned = AttackShapes.facing(sink, way[0], way[1]);
            if (Math.abs(s.style) == 1) {
                AttackShapes.crescent(turned, t, side, 34.0F, 0.0F, 3.5F, f.time);
            } else {
                // Três riscos paralelos das garras, em diagonal, de cima para baixo
                for (int k = -1; k <= 1; k++) {
                    AttackShapes.rake(turned, t, side, 26.0F, k * 6.5F, 2.3F, f.time + k);
                }
            }
        });
        parts(f, origin, s.caster, 1.0F, out -> {
            WeaponShapes.Out turned = (role, molten, points, normals) -> AttackShapes.facing(
                    (p, n) -> out.quad(role, molten, p, n), way[0], way[1]).quad(points, normals);
            if (Math.abs(s.style) == 1) {
                StrikeShapes.slashEdge(turned, t, side, 34.0F, 0.0F, 3.5F, f.time);
            } else {
                for (int k = -1; k <= 1; k++) {
                    StrikeShapes.rakeEdge(turned, t, side, 26.0F, k * 6.5F, 2.3F, f.time + k);
                }
            }
        });
    }

    private static void shock(Frame f, Strike s) {
        float t = Math.min(1.0F, (s.age + f.partialTick) / SHOCK_TICKS);
        metal(f, s.at, alloy(s.caster), sink -> AttackShapes.shockwave(sink, 66.0F, t, f.time));
        parts(f, s.at, s.caster, 1.0F, out -> StrikeShapes.quake(out, 72.0F, t, f.time));
    }

    private static void whip(Frame f, Strike s) {
        if (!(Minecraft.getInstance().level.getEntity(s.caster) instanceof Player player)) {
            return;
        }
        float t = Math.min(1.0F, (s.age + f.partialTick) / LASH_TICKS);
        Vec3 from = muzzle(player, f.partialTick);
        Vec3 to = s.to.subtract(from).scale(16.0D);
        metal(f, from, alloy(s.caster), sink -> AttackShapes.lash(sink, (float) to.x, (float) to.y, (float) to.z, t, f.time));
        // O estalo na ponta
        if (t > 0.26F && t < 0.86F) {
            parts(f, s.to, s.caster, 1.0F, out -> StrikeShapes.burst(out, 0.7F, (t - 0.26F) / 0.6F, s.caster * 31L, f.time));
        }
    }

    // ===================== Drone =====================

    /** O rumo do drone, como direção no plano do chão. */
    private static float[] course(Drone drone, float partial) {
        double yaw = Math.toRadians(Mth.rotLerp(partial, drone.previousYaw, drone.yaw));
        return new float[]{(float) -Math.sin(yaw), (float) Math.cos(yaw)};
    }

    /** Enquanto o dono pilota, a câmera está dentro do drone dele: não se desenha. */
    private static boolean inside(int caster) {
        Minecraft mc = Minecraft.getInstance();
        return DroneControl.active() && mc.player != null && mc.player.getId() == caster;
    }

    /** Quadricóptero em blocos, pintado na liga do peitoral (enfeites na liga de detalhe, se houver). */
    private static void drone(Frame f, int caster, Drone drone) {
        if (inside(caster) || !(Minecraft.getInstance().level.getEntity(caster) instanceof Player player)) {
            return;
        }
        float[] way = course(drone, f.partialTick);
        Vec3 at = drone.previous.lerp(drone.position, f.partialTick);
        ForgedMetal alloy = alloy(caster);
        ForgedMetal detail = ForgedMetal.detail(com.modtek.surgery.BodyArmor.part(player, EquipmentSlot.CHEST));
        float light = lightAt(at, f.partialTick);
        ArmorPalette palette = ArmorColors.of(alloy, detail);
        f.pose.pushPose();
        f.pose.translate(at.x - f.camera.x, at.y - f.camera.y, at.z - f.camera.z);
        f.pose.scale(0.0625F, 0.0625F, 0.0625F);
        Matrix4f matrix = f.pose.last().pose();
        DroneShape.build(way[0], way[1], palette.shell(), detail == null ? palette.shell() : palette.trim(),
                alloy.glow(), light, f.time, (p, color) -> {
                    for (int i = 0; i < 4; i++) {
                        f.buf.vertex(matrix, p[i * 3], p[i * 3 + 1], p[i * 3 + 2])
                                .color((color >> 16) & 0xFF, (color >> 8) & 0xFF, color & 0xFF, 255)
                                .endVertex();
                    }
                });
        f.pose.popPose();
    }

    private static void droneLight(BufferBuilder buf, Matrix4f mat, int caster, Drone drone, float partial) {
        if (inside(caster)) {
            return;
        }
        int color = alloy(caster).glow();
        float r = ((color >> 16) & 0xFF) / 255.0F, g = ((color >> 8) & 0xFF) / 255.0F, b = (color & 0xFF) / 255.0F;
        float[] way = course(drone, partial);
        Vec3 at = drone.previous.lerp(drone.position, partial);
        // Brilho na lente da câmera
        double ahead = 4.9D * DroneShape.SIZE / 16.0D, below = 3.35D * DroneShape.SIZE / 16.0D;
        SovereignFx.orb(buf, mat, at.add(way[0] * ahead, -below, way[1] * ahead), 0.05D, r, g, b, 0.8F);
    }

    // ===================== Apoio =====================

    static ForgedMetal alloy(int casterId) {
        Minecraft mc = Minecraft.getInstance();
        return mc.level != null && mc.level.getEntity(casterId) instanceof Player player
                ? ForgedMetal.of(com.modtek.surgery.BodyArmor.part(player, EquipmentSlot.CHEST)) : ForgedMetal.ORIGINAL;
    }

    /** Desenha formas de metal em volta de um ponto do mundo; dentro, as unidades são pixels (16 = 1 bloco). */
    static void metal(Frame f, Vec3 origin, ForgedMetal alloy, Consumer<LiquidShapes.Sink> shape) {
        f.pose.pushPose();
        f.pose.translate(origin.x - f.camera.x, origin.y - f.camera.y, origin.z - f.camera.z);
        f.pose.scale(0.0625F, 0.0625F, 0.0625F);
        Matrix4f matrix = f.pose.last().pose();
        Matrix3f normals = f.pose.last().normal();
        float light = Math.max(0.2F, lightAt(origin, f.partialTick));
        int[] ramp = ArmorColors.of(alloy, null).shell();
        Vector3f n = new Vector3f();
        shape.accept((p, normal) -> {
            for (int i = 0; i < 4; i++) {
                n.set(normal[i * 3], normal[i * 3 + 1], normal[i * 3 + 2]).mul(normals).normalize();
                int color = LiquidShade.metal(n.x, n.y, n.z, p[i * 3], p[i * 3 + 1], p[i * 3 + 2], f.time,
                        ramp[0], ramp[1], ramp[2], light);
                f.buf.vertex(matrix, p[i * 3], p[i * 3 + 1], p[i * 3 + 2])
                        .color((color >> 16) & 0xFF, (color >> 8) & 0xFF, color & 0xFF, 255)
                        .endVertex();
            }
        });
        f.pose.popPose();
    }

    /** Como {@link #metal}, mas para as peças de vários tons (metal, enfeite, energia e metal vivo). */
    static void parts(Frame f, Vec3 origin, int caster, float size, Consumer<WeaponShapes.Out> shape) {
        Minecraft mc = Minecraft.getInstance();
        ForgedMetal alloy = alloy(caster);
        ForgedMetal detail = mc.level.getEntity(caster) instanceof Player player
                ? ForgedMetal.detail(com.modtek.surgery.BodyArmor.part(player, EquipmentSlot.CHEST)) : null;
        ArmorPalette palette = ArmorColors.of(alloy, detail);
        f.pose.pushPose();
        f.pose.translate(origin.x - f.camera.x, origin.y - f.camera.y, origin.z - f.camera.z);
        f.pose.scale(0.0625F * size, 0.0625F * size, 0.0625F * size);
        Matrix4f matrix = f.pose.last().pose();
        Matrix3f normals = f.pose.last().normal();
        float light = Math.max(0.2F, lightAt(origin, f.partialTick));
        Vector3f n = new Vector3f();
        shape.accept((role, molten, p, normal) -> {
            for (int i = 0; i < 4; i++) {
                n.set(normal[i * 3], normal[i * 3 + 1], normal[i * 3 + 2]).mul(normals).normalize();
                int color = LiquidShade.weapon(role, molten, palette.shell(), palette.trim(), alloy.glow(), n.x, n.y, n.z,
                        p[i * 3], p[i * 3 + 1], p[i * 3 + 2], f.time, light);
                f.buf.vertex(matrix, p[i * 3], p[i * 3 + 1], p[i * 3 + 2])
                        .color((color >> 16) & 0xFF, (color >> 8) & 0xFF, color & 0xFF, 255)
                        .endVertex();
            }
        });
        f.pose.popPose();
    }

    /** O próprio jogador visto pelos olhos dele. */
    private static boolean own(Player player) {
        Minecraft mc = Minecraft.getInstance();
        return player == mc.getCameraEntity() && mc.options.getCameraType().isFirstPerson();
    }

    static float lightAt(Vec3 at, float partial) {
        return ArmorColors.brightness(LevelRenderer.getLightColor(Minecraft.getInstance().level, BlockPos.containing(at)), partial);
    }

    private static float[] floats(Vec3 v) {
        return new float[]{(float) v.x, (float) v.y, (float) v.z};
    }

    /** Boca da arma no mundo: em primeira pessoa fica no canto de baixo da tela. */
    private static Vec3 muzzle(Player player, float partial) {
        Minecraft mc = Minecraft.getInstance();
        Vec3 look = player.getViewVector(partial);
        double yaw = Math.toRadians(player.getViewYRot(partial));
        Vec3 right = new Vec3(-Math.cos(yaw), 0.0D, -Math.sin(yaw));
        Vec3 eye = player.getEyePosition(partial);
        if (player == mc.getCameraEntity() && mc.options.getCameraType().isFirstPerson()) {
            Vec3 down = right.cross(look).normalize().scale(-1.0D);
            return eye.add(look.scale(1.5D)).add(right.scale(0.36D)).add(down.scale(0.31D));
        }
        // No Mecha a boca da arma fica mais longe do corpo, na proporção dele
        double wide = MechaClient.widen(player, partial), tall = MechaClient.heighten(player, partial);
        return eye.add(0.0D, -0.45D * tall, 0.0D).add(right.scale(0.36D * wide)).add(look.scale(1.65D * wide));
    }

    // ===================== Balas =====================

    private static void bullet(Frame f, Tracer t) {
        if (!(Minecraft.getInstance().level.getEntity(t.caster) instanceof Player player)) {
            return;
        }
        float age = t.age + f.partialTick;
        Vec3 from = muzzle(player, f.partialTick);
        Vec3 way = t.end.subtract(from).normalize();
        ForgedMetal alloy = alloy(t.caster);
        double travel = Math.min(1.0D, 0.3D + age * 0.5D);
        if (age < 1.6F) {
            metal(f, from.lerp(t.end, travel), alloy, sink -> AttackShapes.bullet(sink, floats(way), f.time));
            // De perto da câmera o clarão é menor, para não tapar a vista
            parts(f, from, t.caster, own(player) ? 0.5F : 1.0F, out -> StrikeShapes.muzzle(out, floats(way), age / 1.6F,
                    Double.doubleToLongBits(t.end.x + t.end.z), f.time));
        } else {
            // O metal bate e respinga
            float since = age - 1.6F;
            float fade = Math.max(0.0F, 1.0F - since / (TRACER_TICKS - 1.6F));
            long seed = Double.doubleToLongBits(t.end.x * 13.0D + t.end.y * 7.0D + t.end.z);
            metal(f, t.end, alloy, sink -> AttackShapes.bulletHit(sink, floats(way), since, fade, t.hit ? 7 : 5, seed, f.time));
        }
    }

    private static void bulletLight(BufferBuilder buf, Matrix4f mat, Tracer t, float partial) {
        if (!(Minecraft.getInstance().level.getEntity(t.caster) instanceof Player player)) {
            return;
        }
        float age = t.age + partial;
        if (age >= 1.6F) {
            return;
        }
        float fade = 1.0F - age / 1.6F;
        int color = alloy(t.caster).glow();
        float r = ((color >> 16) & 0xFF) / 255.0F, g = ((color >> 8) & 0xFF) / 255.0F, b = (color & 0xFF) / 255.0F;
        Vec3 from = muzzle(player, partial);
        SovereignFx.orb(buf, mat, from, 0.09D, r, g, b, fade * 0.8F);
        Vec3 head = from.lerp(t.end, Math.min(1.0D, 0.3D + age * 0.5D));
        SovereignFx.streak(buf, mat, head.lerp(from, 0.3D), head, 0.012D, r, g, b, fade * 0.55F);
    }

    // ===================== Canhão =====================

    private static Vec3 beamEnd(Player player, float partial) {
        Vec3 eye = player.getEyePosition(partial);
        return player.level().clip(new ClipContext(eye, eye.add(player.getViewVector(partial).scale(BEAM_RANGE)),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player)).getLocation();
    }

    private static boolean cannonActive(Player player) {
        WeaponClient.State state = WeaponClient.state(player);
        return ArmWeapon.equipped(player) == ArmWeapon.CANNON && (state.charge > 0.0F || state.beam > 0);
    }

    private static void cannonMetal(Frame f, Player player) {
        if (!cannonActive(player)) {
            return;
        }
        WeaponClient.State state = WeaponClient.state(player);
        ForgedMetal alloy = alloy(player.getId());
        Vec3 from = muzzle(player, f.partialTick);
        float time = f.time;
        if (state.beam <= 0) {
            float charge = state.charge;
            metal(f, from, alloy, sink -> AttackShapes.charging(sink, charge, player.getId() * 31L, time));
            return;
        }
        // Jato contínuo de metal derretido, que engrossa e afina enquanto corre
        Vec3 to = beamEnd(player, f.partialTick);
        Vec3 whole = to.subtract(from);
        double length = whole.length();
        if (length < 0.4D) {
            return;
        }
        Vec3 way = whole.normalize();
        metal(f, from, alloy, sink -> AttackShapes.jet(sink, floats(way), (float) (length * 16.0D), time));
        metal(f, to.subtract(way.scale(0.15D)), alloy,
                sink -> AttackShapes.jetHit(sink, floats(way), player.getId() * 97L, time));
        // Em primeira pessoa os anéis começam mais longe dos olhos
        double skip = own(player) ? 1.4D : 0.0D;
        if (length > skip + 0.5D) {
            parts(f, from.add(way.scale(skip)), player.getId(), 1.0F,
                    out -> StrikeShapes.jetRings(out, floats(way), (float) ((length - skip) * 16.0D), time));
        }
        parts(f, to.subtract(way.scale(0.15D)), player.getId(), 1.0F, out -> StrikeShapes.jetBurst(out, floats(way), time));
    }

    private static void cannonLight(BufferBuilder buf, Matrix4f mat, Player player, float partial) {
        if (!cannonActive(player)) {
            return;
        }
        WeaponClient.State state = WeaponClient.state(player);
        int color = alloy(player.getId()).glow();
        float r = ((color >> 16) & 0xFF) / 255.0F, g = ((color >> 8) & 0xFF) / 255.0F, b = (color & 0xFF) / 255.0F;
        Vec3 from = muzzle(player, partial);
        if (state.beam <= 0) {
            SovereignFx.orb(buf, mat, from, 0.07D + state.charge * 0.2D, r, g, b, state.charge * 0.75F);
            return;
        }
        Vec3 to = beamEnd(player, partial);
        SovereignFx.streak(buf, mat, from, to, 0.34D, r, g, b, 0.16F);
        SovereignFx.streak(buf, mat, from, to, 0.05D, 1.0F, 1.0F, 1.0F, 0.55F);
        SovereignFx.orb(buf, mat, from, 0.22D, r, g, b, 0.6F);
        SovereignFx.orb(buf, mat, to, 0.5D, r, g, b, 0.5F);
        // Em Zárkio: espiral elétrica de raiozinhos 3D enrolando o feixe inteiro em 60fps!
        if (alloy(player.getId()) == ForgedMetal.ZARKIO) {
            Vec3 diff = to.subtract(from);
            double len = diff.length();
            if (len > 1.0D) {
                Vec3 dir = diff.normalize();
                Vec3 side = Math.abs(dir.y) < 0.9D ? dir.cross(new Vec3(0, 1, 0)).normalize() : dir.cross(new Vec3(1, 0, 0)).normalize();
                Vec3 up = side.cross(dir).normalize();
                int segs = Math.min(28, Math.max(6, (int) (len * 0.85D)));
                float phase = (player.tickCount + partial) * 0.85F;
                Vec3 prev = from;
                for (int i = 1; i <= segs; i++) {
                    double t = i / (double) segs;
                    double ang = t * 14.0D - phase;
                    double rad = 0.28D * Math.sin(t * Math.PI);
                    Vec3 cur = from.lerp(to, t).add(side.scale(Math.cos(ang) * rad)).add(up.scale(Math.sin(ang) * rad));
                    SovereignFx.streak(buf, mat, prev, cur, 0.045D, 0.85F, 0.98F, 1.0F, 0.75F);
                    prev = cur;
                }
            }
        }
    }

    // ===================== Lanças e mísseis =====================

    private static void projectiles(Frame f, int caster, Volley volley) {
        double[] d = volley.data;
        for (int i = 0; i + STRIDE - 1 < d.length; i += STRIDE) {
            Vec3 velocity = new Vec3(d[i + 4], d[i + 5], d[i + 6]);
            Vec3 at = new Vec3(d[i + 1], d[i + 2], d[i + 3]).add(velocity.scale(volley.age + f.partialTick));
            Vec3 way = velocity.normalize();
            boolean lance = (int) d[i] == ArmWeapon.LANCES.ordinal();
            float time = f.time + i;
            ArrayDeque<Vec3> history = volley.trails.get((int) d[i + 7]);
            parts(f, at, caster, 1.0F, out -> {
                if (lance) {
                    StrikeShapes.lance(out, floats(way), time);
                    return;
                }
                StrikeShapes.missile(out, floats(way), time);
                if (history != null && history.size() > 1) {
                    // Do ponto mais antigo até a cauda do míssil, em pixels
                    float[][] path = new float[history.size() + 1][];
                    int k = history.size() - 1;
                    for (Vec3 point : history) {
                        path[k--] = floats(point.subtract(at).scale(16.0D));
                    }
                    path[history.size()] = floats(way.scale(-8.0D));
                    StrikeShapes.trail(out, path, 1.9F, time);
                }
            });
        }
    }

    private static void projectileLight(BufferBuilder buf, Matrix4f mat, int caster, Volley volley, float partial) {
        int color = alloy(caster).glow();
        float r = ((color >> 16) & 0xFF) / 255.0F, g = ((color >> 8) & 0xFF) / 255.0F, b = (color & 0xFF) / 255.0F;
        double[] d = volley.data;
        for (int i = 0; i + STRIDE - 1 < d.length; i += STRIDE) {
            Vec3 velocity = new Vec3(d[i + 4], d[i + 5], d[i + 6]);
            Vec3 at = new Vec3(d[i + 1], d[i + 2], d[i + 3]).add(velocity.scale(volley.age + partial));
            Vec3 way = velocity.normalize();
            boolean lance = (int) d[i] == ArmWeapon.LANCES.ordinal();
            SovereignFx.streak(buf, mat, at.subtract(way.scale(lance ? 3.8D : 2.0D)), at.subtract(way.scale(0.4D)), 0.03D,
                    r, g, b, 0.5F);
            SovereignFx.orb(buf, mat, at.add(way.scale(lance ? 0.75D : 0.25D)), lance ? 0.09D : 0.14D, r, g, b, 0.65F);
        }
    }

    // ===================== Impactos =====================

    /** Poça que estoura: bolha central, coroa e gotas que caem. */
    private static void splash(Frame f, Blast blast) {
        float age = blast.age + f.partialTick;
        float p = Math.min(1.0F, age / BLAST_TICKS);
        long seed = Double.doubleToLongBits(blast.at.x * 31.0D + blast.at.z * 17.0D + blast.at.y);
        metal(f, blast.at, alloy(blast.caster),
                sink -> AttackShapes.splash(sink, blast.radius, age, p, seed, f.time));
        parts(f, blast.at, blast.caster, 1.0F, out -> StrikeShapes.burst(out, blast.radius, p, seed, f.time));
    }

    private static void splashLight(BufferBuilder buf, Matrix4f mat, Blast blast, float partial) {
        float p = Math.min(1.0F, (blast.age + partial) / BLAST_TICKS);
        float flash = Math.max(0.0F, 1.0F - p * 2.6F);
        if (flash <= 0.0F) {
            return;
        }
        int color = alloy(blast.caster).glow();
        float r = ((color >> 16) & 0xFF) / 255.0F, g = ((color >> 8) & 0xFF) / 255.0F, b = (color & 0xFF) / 255.0F;
        SovereignFx.orb(buf, mat, blast.at, blast.radius * (0.2D + p), r, g, b, flash * 0.7F);
        SovereignFx.orb(buf, mat, blast.at, blast.radius * 0.14D, 1.0F, 1.0F, 1.0F, flash);
    }
}
