package com.modtek.surgery.client;

import com.modtek.ModTek;
import com.modtek.core.ModNetwork;
import com.modtek.sovereign.client.FxParticles;
import com.modtek.sovereign.client.ModKeybinds;
import com.modtek.sovereign.registry.ModSounds;
import com.modtek.surgery.Rig;
import com.modtek.surgery.Rig.Module;
import com.modtek.surgery.RigPowers;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ComputeFovModifierEvent;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.common.Tags;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Tecla de modulo, visoes (noturna, termica, raio-X), mira com zoom e os efeitos dos modulos. Tudo so no cliente. */
@Mod.EventBusSubscriber(modid = ModTek.MOD_ID, value = Dist.CLIENT)
public final class RigVision {
    public static final int NONE = 0, NIGHT = 1, HEAT = 2, XRAY = 3;
    private static final int HOLD = 6, MAX_ORES = 500;

    /** Triangulos coloridos que aparecem atraves das paredes. */
    private static final class See extends RenderStateShard {
        private See() { super("", () -> {}, () -> {}); }

        static final RenderType THROUGH = RenderType.create("modtek_through", DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.QUADS, 4096, false, true, RenderType.CompositeState.builder()
                .setShaderState(POSITION_COLOR_SHADER).setTransparencyState(TRANSLUCENT_TRANSPARENCY).setDepthTestState(NO_DEPTH_TEST).setCullState(NO_CULL).setWriteMaskState(COLOR_WRITE).createCompositeState(false));
    }

    private record Ore(BlockPos at, int color) {}

    private static final Map<String, Integer> COLORS = Map.ofEntries(Map.entry("coal", 0x707880), Map.entry("iron", 0xE0B08C), Map.entry("gold", 0xFFD83A), Map.entry("diamond", 0x4DF0E6), Map.entry("emerald", 0x3CE070),
            Map.entry("redstone", 0xFF3A2A), Map.entry("lapis", 0x3C68FF), Map.entry("copper", 0xF08050), Map.entry("quartz", 0xF4ECE0), Map.entry("titanium", 0xB9C6E8), Map.entry("tin", 0xC8E0E8), Map.entry("zinc", 0xA8D0B0));

    private static Module selected;
    private static int held = -1, mode, tick, scanY;
    private static boolean zoom, lit;
    private static List<Ore> ores = new ArrayList<>(), next = new ArrayList<>();
    private static LivingEntity target;
    private static BlockPos center = BlockPos.ZERO;

    private RigVision() {}

    private static LocalPlayer body() {
        LocalPlayer p = Minecraft.getInstance().player;
        return p != null && !p.isSpectator() && PlayerBodyClientCache.isSynthetic(p.getUUID()) ? p : null;
    }

    private static int lv(LocalPlayer p, Module m) { return RobotBodyClient.battery <= 0 && !p.getAbilities().instabuild ? 0 : Rig.of(p).active(m); }

    /** Modulos acionaveis que estao ligados. */
    public static List<Module> usable() {
        List<Module> out = new ArrayList<>();
        LocalPlayer p = body();
        if (p != null) for (Module m : Module.values()) if (m.used && Rig.of(p).active(m) > 0) out.add(m);
        return out;
    }

    public static Module selected() {
        List<Module> all = usable();
        if (all.isEmpty()) return null;
        return selected != null && all.contains(selected) ? selected : all.get(0);
    }

    public static void select(Module m) { selected = m; }

    /** Direto para um modo de visao (fotos de conferencia). */
    public static void show(int m, boolean z) {
        mode = m;
        zoom = z;
    }

    static void reset() {
        mode = NONE;
        zoom = lit = false;
        held = -1;
        ores = new ArrayList<>();
        next = new ArrayList<>();
        target = null;
    }

    // ------------------------------------------------------------------ tecla
    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent e) {
        Minecraft mc = Minecraft.getInstance();
        if (e.phase != TickEvent.Phase.END || mc.isPaused()) return;
        tick++;
        LocalPlayer p = body();
        while (ModKeybinds.MODULE.consumeClick()) if (p != null && held < 0 && mc.screen == null && !SurgeryScenes.running()) held = 0;
        if (p == null) {
            if (mode != NONE || lit || zoom) {
                if (lit && mc.player != null) mc.player.removeEffect(MobEffects.NIGHT_VISION);
                reset();
            }
            return;
        }
        if (held >= 0) {
            if (mc.screen != null) held = -1;
            else if (!ModKeybinds.MODULE.isDown()) {
                held = -1;
                use(p);
            } else if (++held > HOLD) {
                held = -1;
                if (usable().isEmpty()) p.displayClientMessage(Component.translatable("message.modtek.rig.none"), true);
                else mc.setScreen(new ModuleWheelScreen(usable(), false));
            }
        }
        if (mode > Math.min(XRAY, lv(p, Module.VISION))) mode = NONE;
        if (lv(p, Module.TARGET) == 0) zoom = false;
        night(p);
        if (mode == XRAY) scan(p, lv(p, Module.VISION) >= 4 ? 16 : 10);
        else if (!ores.isEmpty()) ores = new ArrayList<>();
        target = lv(p, Module.TARGET) > 0 ? aim(p, RigPowers.aimRange(lv(p, Module.TARGET))) : null;
    }

    private static void use(LocalPlayer p) {
        Module m = selected();
        if (m == null) {
            p.displayClientMessage(Component.translatable("message.modtek.rig.none"), true);
            return;
        }
        switch (m) {
            case VISION -> {
                mode = (mode + 1) % (Math.min(XRAY, lv(p, m)) + 1);
                p.displayClientMessage(Component.translatable("message.modtek.rig.vision." + mode), true);
                p.playSound(ModSounds.UI_CLICK.get(), .5f, 1.5f);
            }
            case TARGET -> {
                zoom = !zoom;
                p.playSound(ModSounds.SERVO_OPEN.get(), .3f, zoom ? 1.8f : 1.4f);
            }
            default -> ModNetwork.CHANNEL.sendToServer(new ModNetwork.ModulePacket(m.ordinal()));
        }
    }

    // ------------------------------------------------------------------ visoes
    /** O efeito e so deste cliente; se o jogador tem uma pocao de verdade, nao encosta nela. */
    private static void night(LocalPlayer p) {
        boolean want = mode != NONE;
        if (want && (lit || !p.hasEffect(MobEffects.NIGHT_VISION))) {
            if (tick % 20 == 0 || !lit) p.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 600, 0, true, false, false));
            lit = true;
        } else if (!want && lit) {
            p.removeEffect(MobEffects.NIGHT_VISION);
            lit = false;
        }
    }

    /** Uma camada de altura por tick, para nao pesar. */
    private static void scan(LocalPlayer p, int r) {
        if (scanY == 0) center = p.blockPosition();
        for (int k = 0; k < 3; k++) {
            int y = scanY - r;
            BlockPos.MutableBlockPos q = new BlockPos.MutableBlockPos();
            for (int x = -r; x <= r; x++) for (int z = -r; z <= r; z++) {
                q.set(center.getX() + x, center.getY() + y, center.getZ() + z);
                BlockState s = p.level().getBlockState(q);
                if (s.isAir() || next.size() >= MAX_ORES || !s.is(Tags.Blocks.ORES)) continue;
                next.add(new Ore(q.immutable(), color(s)));
            }
            if (++scanY <= 2 * r) continue;
            scanY = 0;
            ores = next;
            next = new ArrayList<>();
            return;
        }
    }

    private static int color(BlockState s) {
        String id = BuiltInRegistries.BLOCK.getKey(s.getBlock()).getPath();
        for (var c : COLORS.entrySet()) if (id.contains(c.getKey())) return c.getValue();
        return 0xFF7AE0;
    }

    @SubscribeEvent
    public static void onLevel(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES || mode < HEAT) return;
        LocalPlayer p = body();
        if (p == null) return;
        var buf = Minecraft.getInstance().renderBuffers().bufferSource();
        VertexConsumer vc = buf.getBuffer(See.THROUGH);
        PoseStack ps = e.getPoseStack();
        Vec3 cam = e.getCamera().getPosition();
        ps.pushPose();
        ps.translate(-cam.x, -cam.y, -cam.z);
        Matrix4f m = ps.last().pose();
        if (mode == HEAT) {
            for (Entity x : Minecraft.getInstance().level.entitiesForRendering()) {
                if (x == p || !(x instanceof LivingEntity t) || !t.isAlive() || t.distanceToSqr(p) > 48 * 48) continue;
                AABB b = t.getBoundingBox().move(t.getPosition(e.getPartialTick()).subtract(t.position()));
                boolean cold = t.getMobType() == net.minecraft.world.entity.MobType.UNDEAD || t instanceof com.modtek.robotics.AiAndroidEntity;       // morto e maquina quase nao esquentam
                for (int i = 0; i < 4; i++) {                                                     // do frio na borda ao quente no meio
                    double in = i * .11;
                    AABB c = new AABB(b.minX + b.getXsize() * in, b.minY + b.getYsize() * in * .8, b.minZ + b.getZsize() * in, b.maxX - b.getXsize() * in, b.maxY - b.getYsize() * in * .6, b.maxZ - b.getZsize() * in);
                    int rgb = cold ? new int[]{0x2038C0, 0x3C60E8, 0x50A0F0, 0x90E0FF}[i] : new int[]{0xC02060, 0xF04828, 0xFFA020, 0xFFF0A0}[i];
                    faces(vc, m, c, rgb, 90);
                }
            }
        } else for (Ore o : ores) if (o.at.distToCenterSqr(p.position()) < 24 * 24) edges(vc, m, o.at, o.color);
        ps.popPose();
        // o "sem teste" do jogo so nao liga a profundidade; se ela ja vem ligada, a parede esconde tudo
        com.mojang.blaze3d.systems.RenderSystem.disableDepthTest();
        buf.endBatch(See.THROUGH);
        com.mojang.blaze3d.systems.RenderSystem.enableDepthTest();
    }

    private static void faces(VertexConsumer v, Matrix4f m, AABB b, int c, int a) {
        float x0 = (float) b.minX, y0 = (float) b.minY, z0 = (float) b.minZ, x1 = (float) b.maxX, y1 = (float) b.maxY, z1 = (float) b.maxZ;
        q(v, m, c, a, x0, y0, z0, x1, y0, z0, x1, y1, z0, x0, y1, z0);
        q(v, m, c, a, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1);
        q(v, m, c, a, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0);
        q(v, m, c, a, x1, y0, z0, x1, y0, z1, x1, y1, z1, x1, y1, z0);
        q(v, m, c, a, x0, y1, z0, x1, y1, z0, x1, y1, z1, x0, y1, z1);
        q(v, m, c, a, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1);
    }

    /** Miolo colorido do minerio, com as 12 quinas mais fortes. */
    private static void edges(VertexConsumer v, Matrix4f m, BlockPos p, int c) {
        AABB b = new AABB(p).deflate(.08);
        faces(v, m, b.deflate(.12), c, 60);
        double w = .05;
        for (int i = 0; i < 4; i++) {
            double a = (i & 1) == 0 ? 0 : 1, d = i < 2 ? 0 : 1;
            double y = Mth.lerp(a, b.minY, b.maxY - w), z = Mth.lerp(d, b.minZ, b.maxZ - w), x = Mth.lerp(a, b.minX, b.maxX - w), yy = Mth.lerp(d, b.minY, b.maxY - w);
            faces(v, m, new AABB(b.minX, y, z, b.maxX, y + w, z + w), c, 120);
            faces(v, m, new AABB(x, b.minY, z, x + w, b.maxY, z + w), c, 120);
            faces(v, m, new AABB(x, yy, b.minZ, x + w, yy + w, b.maxZ), c, 120);
        }
    }

    private static void q(VertexConsumer v, Matrix4f m, int c, int a, float... p) {
        for (int i = 0; i < 4; i++) v.vertex(m, p[i * 3], p[i * 3 + 1], p[i * 3 + 2]).color(c >> 16 & 255, c >> 8 & 255, c & 255, a).endVertex();
    }

    // ------------------------------------------------------------------ mira
    private static LivingEntity aim(LocalPlayer p, double range) {
        Vec3 eye = p.getEyePosition(), end = eye.add(p.getLookAngle().scale(range));
        HitResult b = p.level().clip(new ClipContext(eye, end, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, p));
        if (b.getType() != HitResult.Type.MISS) end = b.getLocation();
        var h = ProjectileUtil.getEntityHitResult(p.level(), p, eye, end, new AABB(eye, end).inflate(1), x -> x instanceof LivingEntity && x.isAlive() && !x.isSpectator() && !x.isInvisible(), .3f);
        return h == null ? null : (LivingEntity) h.getEntity();
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onFov(ComputeFovModifierEvent e) {
        if (!zoom || e.getPlayer() != body()) return;
        e.setNewFovModifier(new float[]{1, .5f, .34f, .22f, .13f}[lv((LocalPlayer) e.getPlayer(), Module.TARGET)]);
    }

    @SubscribeEvent
    public static void onGui(RenderGuiEvent.Pre e) {
        LocalPlayer p = body();
        Minecraft mc = Minecraft.getInstance();
        if (p == null || mc.options.hideGui || SurgeryScenes.running() || !mc.options.getCameraType().isFirstPerson()) return;
        GuiGraphics g = e.getGuiGraphics();
        int w = g.guiWidth(), h = g.guiHeight(), c = Rig.of(p).power().color;
        if (mode != NONE) {                                                                       // cada visao tinge a tela
            int tint = mode == NIGHT ? 0x1830E060 : mode == HEAT ? 0x503018A0 : 0x3010A0C0;
            g.fill(0, 0, w, h, tint);
            int y = Math.floorMod(tick * 2, h + 40) - 20;
            g.fillGradient(0, y, w, y + 20, tint & 0xFFFFFF, 0x20000000 | tint & 0xFFFFFF);
        }
        if (zoom) {
            int r = Math.min(w, h) / 2 - 18, cx = w / 2, cy = h / 2;
            for (int i = -1; i <= 1; i += 2) {
                g.fill(cx + i * r - 1, cy - 14, cx + i * r + 1, cy + 14, 0xC0000000 | c);
                g.fill(cx - 14, cy + i * r - 1, cx + 14, cy + i * r + 1, 0xC0000000 | c);
            }
            for (int i = 1; i < 6; i++) g.fill(cx - 5 + i, cy + i * 9, cx + 6 - i, cy + i * 9 + 1, 0x90000000 | c);
        }
        LivingEntity t = target;
        if (t == null || !t.isAlive()) return;
        int cx = w / 2 + 78, y = h / 2 - 10, bw = 90;                                              // ao lado, para nao tampar o alvo
        boolean back = RigPowers.behind(p, t);
        g.fill(cx - bw / 2 - 3, y - 2, cx + bw / 2 + 3, y + (back ? 32 : 21), 0xA00B1218);
        g.fill(cx - bw / 2 - 3, y - 2, cx + bw / 2 + 3, y - 1, 0xFF000000 | (t instanceof Enemy ? 0xFF5A4A : c));
        line(g, t.getDisplayName(), cx - bw / 2, y + 1, 0xFFE8F2F6, false);
        line(g, Component.literal(Math.round(t.distanceTo(p)) + " m"), cx + bw / 2, y + 1, 0xFF9FB2BE, true);
        float k = Mth.clamp(t.getHealth() / t.getMaxHealth(), 0, 1);
        g.fill(cx - bw / 2, y + 9, cx + bw / 2, y + 12, 0xFF1B232D);
        g.fill(cx - bw / 2, y + 9, cx - bw / 2 + Math.round(bw * k), y + 12, com.modtek.sovereign.client.MetalPaint.health(k));
        line(g, Component.literal(String.format("%.0f / %.0f", t.getHealth(), t.getMaxHealth())), cx - bw / 2, y + 14, 0xFF9FB2BE, false);
        if (back) line(g, Component.translatable("hud.modtek.rig.weak", 15 * lv(p, Module.TARGET)), cx - bw / 2, y + 23, 0xFFFFC44D, false);
    }

    private static void line(GuiGraphics g, Component s, int x, int y, int color, boolean right) {
        var f = Minecraft.getInstance().font;
        g.pose().pushPose();
        g.pose().translate(right ? x - f.width(s) * .7f : x, y, 0);
        g.pose().scale(.7f, .7f, 1);
        g.drawString(f, s, 0, 0, color, true);
        g.pose().popPose();
    }

    // ------------------------------------------------------------------ efeitos
    public static void effect(ModNetwork.RigFxPacket e) {
        var level = Minecraft.getInstance().level;
        if (level == null || !(level.getEntity(e.who()) instanceof LivingEntity who)) return;
        Vec3 to = e.to(), from = hand(who, e.kind() != RigPowers.FX_PLASMA);
        int c = e.color();
        var r = level.random;
        switch (e.kind()) {
            case RigPowers.FX_PLASMA -> {
                FxParticles.beam(from.x, from.y, from.z, to.x, to.y, to.z, c, .09f, 7, false);
                FxParticles.beam(from.x, from.y, from.z, to.x, to.y, to.z, 0xFFFFFF, .035f, 6, false);
                FxParticles.ring(to.x, to.y, to.z, c, 2.2f, 10);
                burst(to, c, 22, .28f);
                sound(from, ModSounds.ENERGY_PULSE.get(), 1.8f);
                sound(to, ModSounds.IMPACT_METAL.get(), 1.5f);
            }
            case RigPowers.FX_CLAW -> {
                for (int i = 0; i < 3; i++) FxParticles.beam(from.x, from.y - .06 + i * .06, from.z, to.x, to.y + (i - 1) * .18, to.z, i == 1 ? 0xC8D4DE : 0x8A97A6, .035f, 9, false);
                burst(to, c, 8, .12f);
                sound(from, ModSounds.CHAIN_RATTLE.get(), 1.3f);
            }
            case RigPowers.FX_WELD -> {
                FxParticles.beam(from.x, from.y, from.z, to.x, to.y, to.z, 0x8FD8FF, .04f, 4, false);
                burst(to, 0xFFB040, 12, .16f);
                sound(to, ModSounds.LIQUID_HISS.get(), 1.8f);
            }
            case RigPowers.FX_BLINK -> {
                for (Vec3 at : new Vec3[]{to, who.position().add(0, 1, 0)}) {
                    for (int i = 0; i < 3; i++) FxParticles.ring(at.x, at.y - .8 + i * .8, at.z, c, 1f, 9 + i * 2);
                    burst(at, c, 20, .2f);
                }
                sound(who.position(), ModSounds.VOID_DASH.get(), 1.3f);
            }
            case RigPowers.FX_DOCK -> {
                FxParticles.beam(from.x, from.y, from.z, to.x, to.y, to.z, c, .05f, 24, false);
                FxParticles.ring(to.x, to.y, to.z, c, 1.1f, 18);
                burst(to, c, 6, .07f);
            }
            case RigPowers.FX_ECHO -> {
                for (int i = 0; i < 2; i++) FxParticles.ring(to.x, to.y - .3 + i * .5, to.z, 0xC48CFF, 1.4f, 8 + i * 3);
                burst(to, 0xC48CFF, 14, .2f);
                sound(to, ModSounds.IMPACT_METAL.get(), 1.7f);
            }
            case RigPowers.FX_SLAM -> {
                for (int i = 0; i < 3; i++) FxParticles.ring(to.x, to.y + i * .15, to.z, i == 1 ? 0xFFFFFF : c, 4 + i * 2, 10 + i * 4);
                for (int i = 0; i < 40; i++) {
                    double a = r.nextDouble() * Math.PI * 2;
                    FxParticles.shard(to.x + Math.cos(a), to.y, to.z + Math.sin(a), Math.cos(a) * .3, .2 + r.nextDouble() * .25, Math.sin(a) * .3, 0x8A8074, .1f, 16);
                }
                sound(to, ModSounds.SEISMIC_SLAM.get(), .9f);
            }
            default -> {
                for (int i = 0; i < 4; i++) FxParticles.ring(to.x, to.y - .6 + i * .4, to.z, i % 2 == 0 ? c : 0xFFFFFF, 6 + i * 3, 14 + i * 4);
                burst(to, c, 90, .9f);
                level.addParticle(net.minecraft.core.particles.ParticleTypes.EXPLOSION_EMITTER, to.x, to.y, to.z, 0, 0, 0);
                sound(to, ModSounds.SEISMIC_SLAM.get(), .7f);
            }
        }
    }

    private static void burst(Vec3 at, int c, int n, float v) {
        var r = Minecraft.getInstance().level.random;
        for (int i = 0; i < n; i++) FxParticles.spark(at.x, at.y, at.z, r.nextGaussian() * v * .6, r.nextGaussian() * v * .6 + v * .3, r.nextGaussian() * v * .6, i % 3 == 0 ? 0xFFFFFF : c, .06f, 10 + r.nextInt(8));
    }

    /** Mao direita (ou esquerda) de quem usou, perto do canto da tela em primeira pessoa. */
    private static Vec3 hand(LivingEntity e, boolean right) {
        boolean me = e == Minecraft.getInstance().player && Minecraft.getInstance().options.getCameraType().isFirstPerson();
        float yaw = (me ? e.getYRot() : e.yBodyRot) * Mth.DEG_TO_RAD;
        Vec3 side = new Vec3(-Mth.cos(yaw), 0, -Mth.sin(yaw)).scale(right ? .38 : -.38);
        return e.getEyePosition().add(side).add(e.getLookAngle().scale(me ? 1.3 : .7)).subtract(0, me ? .4 : .45, 0);
    }

    private static void sound(Vec3 at, net.minecraft.sounds.SoundEvent s, float pitch) { Minecraft.getInstance().level.playLocalSound(at.x, at.y, at.z, s, net.minecraft.sounds.SoundSource.PLAYERS, .6f, pitch, false); }
}
