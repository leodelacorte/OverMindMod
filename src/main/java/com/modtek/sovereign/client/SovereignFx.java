package com.modtek.sovereign.client;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.modtek.ModTek;
import com.modtek.sovereign.client.fx.SonicMath;
import com.modtek.sovereign.item.SovereignArmorItem;
import com.modtek.sovereign.item.SovereignDamage;
import com.modtek.sovereign.network.ModNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;

import java.util.Random;

/**
 * Efeitos próprios da armadura do Soberano, todos desenhados em geometria (nenhuma partícula do
 * Minecraft): colisão, escudo, arcos elétricos e avarias.
 */
@Mod.EventBusSubscriber(modid = ModTek.MOD_ID, value = Dist.CLIENT)
public final class SovereignFx {
    private SovereignFx() {
    }

    // ===================== Efeitos disparados por pacote =====================

    public static boolean handles(int kind) {
        return kind >= ModNetworking.SyncCosmicVfxPacket.VFX_CRASH
                && kind <= ModNetworking.SyncCosmicVfxPacket.VFX_ARC;
    }

    private static final class Active {
        final ModNetworking.SyncCosmicVfxPacket msg;
        final int life;
        int age;

        Active(ModNetworking.SyncCosmicVfxPacket msg, int life) {
            this.msg = msg;
            this.life = life;
        }
    }

    private static final java.util.List<Active> ACTIVE = new java.util.ArrayList<>();

    /** Batida, escudo, arco ou estouro sonico avisado pelo servidor. */
    public static void accept(ModNetworking.SyncCosmicVfxPacket msg) {
        Minecraft mc = Minecraft.getInstance();
        boolean sonic = msg.effectKind() == ModNetworking.SyncCosmicVfxPacket.VFX_SONIC;
        if (mc.level == null || !sonic && !handles(msg.effectKind())) {
            return;
        }
        boolean crash = msg.effectKind() == ModNetworking.SyncCosmicVfxPacket.VFX_CRASH;
        ACTIVE.add(new Active(msg, sonic ? SonicMath.BOOM_TICKS : crash ? 28 : 10));
        if (mc.player != null && (sonic || crash)) {
            double near = 1.0D - Math.min(1.0D, Math.sqrt(mc.player.distanceToSqr(msg.x(), msg.y(), msg.z())) / 24.0D);
            ClientVfxHandler.triggerCameraShake((float) ((crash ? 10.0D : 4.0D) * near), crash ? 0.8F : 0.4F);
        }
    }

    /** Gotas de luz do metal ou a onda da sobrecarga. */
    public static void accept(ModNetworking.FxPacket msg) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }
        if (msg.kind() == ModNetworking.FxPacket.SHOCK) {
            for (int i = 0; i < 3; i++) {
                float radius = 5.5F - i * 1.1F;
                FxParticles.later(i * 3, () -> FxParticles.ring(msg.x(), msg.y() + 0.15D, msg.z(), msg.color(), radius, 14));
            }
            for (int i = 0; i < 26; i++) {
                double a = i * Math.PI * 2.0D / 26.0D;
                FxParticles.shard(msg.x(), msg.y() + 1.1D, msg.z(), Math.cos(a) * 0.45D, 0.12D, Math.sin(a) * 0.45D, msg.color(), 0.09F, 22);
            }
            ClientVfxHandler.triggerCameraShake(mc.player != null && mc.player.distanceToSqr(msg.x(), msg.y(), msg.z()) < 64.0D ? 5.0F : 0.0F, 0.4F);
            return;
        }
        Random random = new Random();
        for (int i = 0; i < Math.min(64, msg.count()); i++) {
            FxParticles.mote(msg.x() + random.nextGaussian() * msg.dx(), msg.y() + random.nextGaussian() * msg.dy(),
                    msg.z() + random.nextGaussian() * msg.dz(), 0.0D, 0.015D, 0.0D, msg.color(), 0.07F, 16);
        }
    }

    @SubscribeEvent
    public static void onTick(net.minecraftforge.event.TickEvent.ClientTickEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (event.phase != net.minecraftforge.event.TickEvent.Phase.END || mc.isPaused()) {
            return;
        }
        if (mc.level == null) {
            ACTIVE.clear();
        } else {
            ACTIVE.removeIf(a -> ++a.age >= a.life);
        }
    }

    private static void packets(BufferBuilder buf, Matrix4f mat, float partial, boolean glowPass) {
        for (Active a : ACTIVE) {
            Vec3 at = new Vec3(a.msg.x(), a.msg.y(), a.msg.z());
            Vec3 dir = new Vec3(a.msg.dx(), a.msg.dy(), a.msg.dz());
            float age = a.age + partial, progress = Math.min(1.0F, age / a.life);
            if (a.msg.effectKind() == ModNetworking.SyncCosmicVfxPacket.VFX_SONIC) {
                sonicBoom(buf, mat, a.msg.casterId(), at, dir, age, partial, glowPass);
            } else if (glowPass) {
                light(buf, mat, a.msg.effectKind(), at, dir, age, progress);
            } else {
                solid(buf, mat, a.msg.effectKind(), at, age, progress);
            }
        }
    }

    /** Camada de luz (mistura aditiva). Coordenadas no mundo. */
    static void light(BufferBuilder buf, Matrix4f mat, int kind, Vec3 at, Vec3 dir, float age, float progress) {
        float fade = 1.0F - progress;
        Vec3 forward = dir.lengthSqr() < 1.0E-4D ? new Vec3(0.0D, 1.0D, 0.0D) : dir.normalize();
        Vec3 side = perpendicular(forward);
        Vec3 up = side.cross(forward).normalize();
        Random random = new Random(Double.doubleToLongBits(at.x * 31.0D + at.y * 17.0D + at.z));

        if (kind == ModNetworking.SyncCosmicVfxPacket.VFX_CRASH) {
            double burst = 1.0D - Math.pow(fade, 4);
            if (progress < 0.45F) {
                float f = 1.0F - progress / 0.45F;
                orb(buf, mat, at, 0.6D + burst * 3.6D, 1.0F, 0.45F, 0.08F, f * 0.75F);
                orb(buf, mat, at, 0.4D + burst * 2.0D, 1.0F, 0.85F, 0.35F, f);
                orb(buf, mat, at, 0.2D + burst * 0.9D, 1.0F, 1.0F, 0.9F, f);
            }
            Vec3 flat = new Vec3(1.0D, 0.0D, 0.0D);
            Vec3 depth = new Vec3(0.0D, 0.0D, 1.0D);
            ring(buf, mat, at.add(0.0D, -0.7D, 0.0D), flat, depth, 0.5D + burst * 8.0D, 0.9D * fade, 40, 1.0F, 0.55F, 0.15F, fade);
            ring(buf, mat, at, side, up, 0.5D + burst * 4.5D, 0.35D * fade, 32, 0.6F, 0.9F, 1.0F, fade * fade);
            // Faíscas com gravidade
            for (int i = 0; i < 60; i++) {
                Vec3 velocity = randomDirection(random).scale(0.18D + random.nextDouble() * 0.42D);
                Vec3 head = ballistic(at, velocity, age, 0.016D);
                Vec3 tail = ballistic(at, velocity, Math.max(0.0F, age - 2.0F), 0.016D);
                streak(buf, mat, tail, head, 0.045D, 1.0F, 0.6F + random.nextFloat() * 0.35F, 0.2F, fade);
            }
        } else if (kind == ModNetworking.SyncCosmicVfxPacket.VFX_SHIELD) {
            for (int i = 0; i < 3; i++) {
                ring(buf, mat, at, side, up, 0.25D + i * 0.22D + progress * 0.5D, 0.05D, 6, 0.95F, 0.8F, 0.3F, fade);
            }
        } else if (kind == ModNetworking.SyncCosmicVfxPacket.VFX_ARC) {
            Random jitter = new Random(random.nextLong() + (long) age);
            for (int i = 0; i < 6; i++) {
                Vec3 from = at.add(randomDirection(jitter).scale(0.25D));
                bolt(buf, mat, from, at.add(randomDirection(jitter).scale(0.95D)), jitter, 0.025D, 0.6F, 0.85F, 1.0F, fade);
            }
        }
    }

    /** Camada opaca (fumaça e estilhaços da colisão), desenhada com mistura normal. */
    static void solid(BufferBuilder buf, Matrix4f mat, int kind, Vec3 at, float age, float progress) {
        if (kind != ModNetworking.SyncCosmicVfxPacket.VFX_CRASH) {
            return;
        }
        float fade = 1.0F - progress;
        Random random = new Random(Double.doubleToLongBits(at.x + at.y * 13.0D + at.z * 57.0D));
        for (int i = 0; i < 22; i++) {
            Vec3 drift = randomDirection(random).scale(0.6D + random.nextDouble() * 2.2D);
            Vec3 center = at.add(drift.scale(1.0D - Math.pow(fade, 3))).add(0.0D, progress * 1.8D, 0.0D);
            float gray = 0.08F + random.nextFloat() * 0.16F;
            cube(buf, mat, center, 0.14D + progress * 0.35D + random.nextDouble() * 0.12D,
                    age * 0.05D + i, gray, gray, gray + 0.02F, fade * 0.7F);
        }
        // Pedaços da armadura arrancados: azul, prata e ouro
        float[][] metals = {{0.28F, 0.45F, 0.62F}, {0.70F, 0.73F, 0.77F}, {0.85F, 0.66F, 0.12F}};
        for (int i = 0; i < 24; i++) {
            Vec3 velocity = randomDirection(random).scale(0.14D + random.nextDouble() * 0.3D).add(0.0D, 0.12D, 0.0D);
            float[] metal = metals[i % metals.length];
            cube(buf, mat, ballistic(at, velocity, age, 0.022D), 0.05D + random.nextDouble() * 0.07D,
                    age * 0.4D + i, metal[0], metal[1], metal[2], Math.min(1.0F, fade * 2.0F));
        }
    }

    // ===================== Barreira do som =====================

    /** Velocidade (blocos por tick) em que o cone de vapor começa a aparecer e em que fica completo. */
    private static final double CONE_FROM = 2.3D;
    private static final double CONE_FULL = 2.9D;

    /** Estouro preso a quem rompeu a barreira, para continuar visível apesar da velocidade. */
    static void sonicBoom(BufferBuilder buf, Matrix4f mat, int casterId, Vec3 fallback, Vec3 dir,
                          float age, float partialTick, boolean glowPass) {
        Minecraft mc = Minecraft.getInstance();
        Vec3 at = fallback;
        float ahead = 0.0F;
        if (mc.level != null && mc.level.getEntity(casterId) instanceof Player caster) {
            at = caster.getPosition(partialTick).add(0.0D, caster.getBbHeight() / 2.0D, 0.0D);
            // Em primeira pessoa o anel abre à frente da câmera
            if (caster == mc.getCameraEntity() && mc.options.getCameraType().isFirstPerson()) {
                ahead = 5.0F;
            }
        }
        SonicMath.boom(sink(buf, mat, at, glowPass), floats(dir), age, ahead);
    }

    /** Cone de vapor e riscos de vento em quem estiver voando acima da barreira. */
    private static void sonicCones(BufferBuilder buf, Matrix4f mat, float partialTick, float time, boolean glowPass) {
        Minecraft mc = Minecraft.getInstance();
        for (Player player : mc.level.players()) {
            if (player.isInvisible() || player.onGround() || !SovereignArmorItem.canArmorFly(player)) {
                continue;
            }
            Vec3 motion = new Vec3(player.getX() - player.xo, player.getY() - player.yo, player.getZ() - player.zo);
            double speed = motion.length();
            if (speed <= CONE_FROM || speed > 8.0D) {
                continue; // acima disso é teletransporte
            }
            float strength = (float) Math.min(1.0D, (speed - CONE_FROM) / (CONE_FULL - CONE_FROM));
            boolean firstPerson = player == mc.getCameraEntity() && mc.options.getCameraType().isFirstPerson();
            Vec3 at = player.getPosition(partialTick).add(0.0D, player.getBbHeight() / 2.0D, 0.0D);
            SonicMath.cone(sink(buf, mat, at, glowPass), floats(motion), strength, time, firstPerson);
        }
    }

    private static SonicMath.Sink sink(BufferBuilder buf, Matrix4f mat, Vec3 origin, boolean glowPass) {
        return (points, rgb, alpha, glow) -> {
            if (glow != glowPass) {
                return;
            }
            for (int i = 0; i < 4; i++) {
                vertex(buf, mat, origin.add(points[i][0], points[i][1], points[i][2]),
                        ((rgb >> 16) & 0xFF) / 255.0F, ((rgb >> 8) & 0xFF) / 255.0F, (rgb & 0xFF) / 255.0F, alpha[i]);
            }
        };
    }

    private static float[] floats(Vec3 v) {
        return new float[]{(float) v.x, (float) v.y, (float) v.z};
    }

    // ===================== Avarias e metal líquido =====================

    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS || mc.level == null) {
            return;
        }
        Vec3 cam = event.getCamera().getPosition();
        PoseStack pose = event.getPoseStack();
        pose.pushPose();
        pose.translate(-cam.x, -cam.y, -cam.z);

        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);

        Tesselator tess = Tesselator.getInstance();
        BufferBuilder buf = tess.getBuilder();
        buf.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        Matrix4f mat = pose.last().pose();
        float time = mc.level.getGameTime() + event.getPartialTick();

        for (Player player : mc.level.players()) {
            if (player.isInvisible()) {
                continue;
            }
            boolean firstPerson = player == mc.getCameraEntity() && mc.options.getCameraType().isFirstPerson();
            if (!firstPerson && SovereignDamage.isDamaged(com.modtek.surgery.BodyArmor.part(player, EquipmentSlot.CHEST), mc.level)) {
                // Curtos-circuitos que aparecem de forma intermitente pela armadura
                Random random = new Random((long) (time / 2.0F) * 341873128712L + player.getId());
                if (random.nextInt(3) == 0) {
                    Vec3 base = player.getPosition(event.getPartialTick());
                    Vec3 from = base.add(random.nextDouble() * 0.8D - 0.4D, 0.2D + random.nextDouble() * 1.6D,
                            random.nextDouble() * 0.8D - 0.4D);
                    bolt(buf, mat, from, from.add(randomDirection(random).scale(0.45D)), random, 0.014D,
                            0.55F, 0.85F, 1.0F, 0.95F);
                    orb(buf, mat, from, 0.05D, 1.0F, 0.7F, 0.25F, 0.9F);
                }
            }
        }

        sonicCones(buf, mat, event.getPartialTick(), time, true);
        packets(buf, mat, event.getPartialTick(), true);
        tess.end();

        // Vapor com mistura normal, para aparecer também contra o céu claro
        RenderSystem.defaultBlendFunc();
        buf.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        sonicCones(buf, mat, event.getPartialTick(), time, false);
        packets(buf, mat, event.getPartialTick(), false);
        tess.end();

        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
        pose.popPose();
    }

    // ===================== Primitivas =====================

    static Vec3 perpendicular(Vec3 forward) {
        Vec3 reference = Math.abs(forward.y) > 0.95D ? new Vec3(1.0D, 0.0D, 0.0D) : new Vec3(0.0D, 1.0D, 0.0D);
        return forward.cross(reference).normalize();
    }

    static Vec3 randomDirection(Random random) {
        return new Vec3(random.nextGaussian(), random.nextGaussian(), random.nextGaussian()).normalize();
    }

    static Vec3 ballistic(Vec3 origin, Vec3 velocity, float age, double gravity) {
        return origin.add(velocity.scale(age)).add(0.0D, -gravity * age * age * 0.5D, 0.0D);
    }

    static void ring(BufferBuilder buf, Matrix4f mat, Vec3 center, Vec3 side, Vec3 up, double radius,
                             double width, int segments, float r, float g, float b, float a) {
        double inner = Math.max(0.0D, radius - width * 0.5D);
        double outer = radius + width * 0.5D;
        for (int i = 0; i < segments; i++) {
            double a0 = i * Math.PI * 2.0D / segments;
            double a1 = (i + 1) * Math.PI * 2.0D / segments;
            Vec3 d0 = side.scale(Math.cos(a0)).add(up.scale(Math.sin(a0)));
            Vec3 d1 = side.scale(Math.cos(a1)).add(up.scale(Math.sin(a1)));
            quad(buf, mat, center.add(d0.scale(inner)), center.add(d0.scale(outer)),
                    center.add(d1.scale(outer)), center.add(d1.scale(inner)), r, g, b, a);
        }
    }

    /** Esfera facetada de baixa resolução. */
    static void orb(BufferBuilder buf, Matrix4f mat, Vec3 center, double radius,
                            float r, float g, float b, float a) {
        int stacks = 6;
        int slices = 10;
        for (int i = 0; i < stacks; i++) {
            double p0 = Math.PI * i / stacks;
            double p1 = Math.PI * (i + 1) / stacks;
            for (int j = 0; j < slices; j++) {
                double y0 = Math.PI * 2.0D * j / slices;
                double y1 = Math.PI * 2.0D * (j + 1) / slices;
                quad(buf, mat, sphere(center, radius, p0, y0), sphere(center, radius, p1, y0),
                        sphere(center, radius, p1, y1), sphere(center, radius, p0, y1), r, g, b, a * 0.5F);
            }
        }
    }

    private static Vec3 sphere(Vec3 center, double radius, double polar, double yaw) {
        return center.add(Math.sin(polar) * Math.cos(yaw) * radius, Math.cos(polar) * radius,
                Math.sin(polar) * Math.sin(yaw) * radius);
    }

    static void cube(BufferBuilder buf, Matrix4f mat, Vec3 c, double half, double spin,
                             float r, float g, float b, float a) {
        Vec3 x = new Vec3(Math.cos(spin), 0.0D, Math.sin(spin)).scale(half);
        Vec3 z = new Vec3(-Math.sin(spin), 0.0D, Math.cos(spin)).scale(half);
        Vec3 y = new Vec3(0.0D, half, 0.0D);
        face(buf, mat, c.add(y), x, z, r, g, b, a);
        face(buf, mat, c.subtract(y), x, z, r * 0.55F, g * 0.55F, b * 0.55F, a);
        face(buf, mat, c.add(x), z, y, r * 0.8F, g * 0.8F, b * 0.8F, a);
        face(buf, mat, c.subtract(x), z, y, r * 0.8F, g * 0.8F, b * 0.8F, a);
        face(buf, mat, c.add(z), x, y, r * 0.7F, g * 0.7F, b * 0.7F, a);
        face(buf, mat, c.subtract(z), x, y, r * 0.7F, g * 0.7F, b * 0.7F, a);
    }

    private static void face(BufferBuilder buf, Matrix4f mat, Vec3 c, Vec3 u, Vec3 v,
                             float r, float g, float b, float a) {
        quad(buf, mat, c.subtract(u).subtract(v), c.add(u).subtract(v), c.add(u).add(v), c.subtract(u).add(v), r, g, b, a);
    }

    /** Risco de luz com duas faces cruzadas, visível de qualquer ângulo. */
    static void streak(BufferBuilder buf, Matrix4f mat, Vec3 from, Vec3 to, double width,
                               float r, float g, float b, float a) {
        Vec3 along = to.subtract(from);
        if (along.lengthSqr() < 1.0E-6D) {
            return;
        }
        Vec3 side = perpendicular(along.normalize());
        Vec3 up = side.cross(along).normalize();
        ribbon(buf, mat, from, to, side, width, width * 0.3D, r, g, b, a, a);
        ribbon(buf, mat, from, to, up, width, width * 0.3D, r, g, b, a, a);
    }

    static void bolt(BufferBuilder buf, Matrix4f mat, Vec3 from, Vec3 to, Random random, double width,
                             float r, float g, float b, float a) {
        Vec3 previous = from;
        for (int i = 1; i <= 5; i++) {
            Vec3 point = from.lerp(to, i / 5.0D);
            if (i < 5) {
                point = point.add(randomDirection(random).scale(from.distanceTo(to) * 0.16D));
            }
            streak(buf, mat, previous, point, width, r, g, b, a);
            previous = point;
        }
    }

    private static void ribbon(BufferBuilder buf, Matrix4f mat, Vec3 from, Vec3 to, Vec3 across,
                               double fromWidth, double toWidth, float r, float g, float b,
                               float fromAlpha, float toAlpha) {
        Vec3 a = across.scale(fromWidth);
        Vec3 c = across.scale(toWidth);
        vertex(buf, mat, from.subtract(a), r, g, b, fromAlpha);
        vertex(buf, mat, from.add(a), r, g, b, fromAlpha);
        vertex(buf, mat, to.add(c), r, g, b, toAlpha);
        vertex(buf, mat, to.subtract(c), r, g, b, toAlpha);
    }

    static void quad(BufferBuilder buf, Matrix4f mat, Vec3 p0, Vec3 p1, Vec3 p2, Vec3 p3,
                             float r, float g, float b, float a) {
        vertex(buf, mat, p0, r, g, b, a);
        vertex(buf, mat, p1, r, g, b, a);
        vertex(buf, mat, p2, r, g, b, a);
        vertex(buf, mat, p3, r, g, b, a);
    }

    private static void vertex(BufferBuilder buf, Matrix4f mat, Vec3 p, float r, float g, float b, float a) {
        buf.vertex(mat, (float) p.x, (float) p.y, (float) p.z)
                .color(r, g, b, Mth.clamp(a, 0.0F, 1.0F))
                .endVertex();
    }
}
