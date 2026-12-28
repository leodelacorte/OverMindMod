package com.modtek.sovereign.client;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
import com.modtek.ModTek;
import com.modtek.sovereign.network.FlightFxPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;

/** Sensação de velocidade: rastros, espuma e poeira, riscos na tela, vento, inclinação e tremor da câmera. */
@Mod.EventBusSubscriber(modid = ModTek.MOD_ID, value = Dist.CLIENT)
public final class FlightEffects {
    /** Inclinação da câmera nas curvas; desligável por tecla nos Controles. */
    static boolean cameraBank = true;

    private static final int DUST_TICKS = 18;
    private static final List<Dust> DUSTS = new ArrayList<>();

    private static final class Dust {
        final Vec3 at;
        final float size;
        int age;

        Dust(Vec3 at, float size) {
            this.at = at;
            this.size = size;
        }
    }

    private FlightEffects() {
    }

    /** Recebe o que o servidor avisou sobre decolagem, pouso e esquiva. */
    public static void accept(FlightFxPacket msg) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || !(mc.level.getEntity(msg.casterId()) instanceof Player flyer)) {
            return;
        }
        if (msg.kind() == FlightFxPacket.ROLL) {
            FlightVisuals.barrelRoll(flyer, msg.size() > 0.0F ? 1 : -1);
            return;
        }
        DUSTS.add(new Dust(new Vec3(msg.x(), msg.y(), msg.z()), msg.size()));
        if (msg.size() >= 2.0F) {
            FlightVisuals.kneel(flyer);
            if (flyer == mc.player) {
                ClientVfxHandler.triggerCameraShake(10.0F, 1.0F);
            }
        }
    }

    /** Anel de poeira da decolagem (tamanho 1) e do pouso de impacto (tamanho 2). */
    private static void dust(BufferBuilder buf, Matrix4f mat, Dust dust, float partialTick) {
        float t = dust.age + partialTick;
        float p = Math.min(1.0F, t / DUST_TICKS);
        float fade = 1.0F - p;
        double reach = (1.2D + dust.size * 1.9D) * (1.0D - fade * fade);
        Random random = new Random(Double.doubleToLongBits(dust.at.x * 31.0D + dust.at.z));
        for (int i = 0; i < (int) (22 * dust.size); i++) {
            double angle = random.nextDouble() * Math.PI * 2.0D;
            double out = reach * (0.55D + random.nextDouble() * 0.5D);
            Vec3 point = dust.at.add(Math.cos(angle) * out, 0.12D + random.nextDouble() * p * dust.size * 0.8D,
                    Math.sin(angle) * out);
            float shade = 0.5F + random.nextFloat() * 0.22F;
            SovereignFx.cube(buf, mat, point, 0.08D + p * 0.2D * dust.size * random.nextDouble(), t * 0.1D + i,
                    shade, shade * 0.92F, shade * 0.8F, fade * 0.65F);
        }
    }

    // ===================== Rastros, espuma e poeira =====================

    @SubscribeEvent
    public static void onRender(RenderLevelStageEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS || mc.level == null
                || (DUSTS.isEmpty()
                && FlightVisuals.all().values().stream().allMatch(s -> s.trail.size() < 2 && s.splashes.isEmpty()))) {
            return;
        }
        Vec3 cam = event.getCamera().getPosition();
        PoseStack pose = event.getPoseStack();
        pose.pushPose();
        pose.translate(-cam.x, -cam.y, -cam.z);
        RenderSystem.enableBlend();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        Tesselator tess = Tesselator.getInstance();
        BufferBuilder buf = tess.getBuilder();
        Matrix4f mat = pose.last().pose();

        // Espuma e poeira com mistura normal
        RenderSystem.defaultBlendFunc();
        buf.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        FlightVisuals.all().values().forEach(s -> s.splashes.forEach(
                splash -> splash(buf, mat, splash, event.getPartialTick())));
        DUSTS.forEach(d -> dust(buf, mat, d, event.getPartialTick()));
        tess.end();

        // Rastros de luz por cima
        RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
        buf.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        for (Map.Entry<Player, FlightVisuals.State> entry : FlightVisuals.all().entrySet()) {
            trail(buf, mat, entry.getKey(), entry.getValue(), event.getPartialTick());
        }
        tess.end();

        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
        pose.popPose();
    }

    private static void trail(BufferBuilder buf, Matrix4f mat, Player player, FlightVisuals.State state,
                              float partialTick) {
        if (state.trail.size() < 2) {
            return;
        }
        int color = com.modtek.sovereign.energy.ForgedMetal.of(
                com.modtek.surgery.BodyArmor.part(player, EquipmentSlot.CHEST)).glow();
        float r = ((color >> 16) & 0xFF) / 255.0F, g = ((color >> 8) & 0xFF) / 255.0F, b = (color & 0xFF) / 255.0F;
        double thick = 1.0D + (com.modtek.sovereign.item.Mecha.SCALE - 1.0D) * MechaClient.ease(MechaClient.progress(player, partialTick));
        List<Vec3[]> samples = new ArrayList<>(state.trail);
        if (state.sampling) {
            // A ponta acompanha o boneco, que é desenhado entre o tick anterior e o atual
            Vec3[] newest = samples.get(samples.size() - 1);
            Vec3[] before = samples.get(samples.size() - 2);
            Vec3[] tip = new Vec3[newest.length];
            for (int k = 0; k < tip.length; k++) {
                tip[k] = before[k].lerp(newest[k], partialTick);
            }
            samples.set(samples.size() - 1, tip);
        }
        for (int i = 1; i < samples.size(); i++) {
            float strength = i / (float) samples.size();
            for (int k = 0; k < 4; k++) {
                // Botas largas e fortes; mãos finas. No Mecha tudo engrossa junto com o corpo
                double width = (k < 2 ? 0.085D : 0.035D) * strength * thick;
                float alpha = (k < 2 ? 0.75F : 0.5F) * strength;
                Vec3 from = samples.get(i - 1)[k], to = samples.get(i)[k];
                Vec3 along = to.subtract(from);
                if (along.lengthSqr() < 1.0E-5D) {
                    continue;
                }
                Vec3 side = SovereignFx.perpendicular(along.normalize());
                Vec3 up = side.cross(along).normalize();
                for (Vec3 across : new Vec3[]{side, up}) {
                    Vec3 w = across.scale(width);
                    SovereignFx.quad(buf, mat, from.subtract(w), from.add(w), to.add(w), to.subtract(w), r, g, b, alpha);
                }
            }
        }
    }

    private static void splash(BufferBuilder buf, Matrix4f mat, FlightVisuals.Splash splash, float partialTick) {
        float t = splash.age + partialTick;
        float fade = Math.max(0.0F, 1.0F - t / 18.0F);
        Random random = new Random(Double.doubleToLongBits(splash.at.x * 71.0D + splash.at.z));
        float r = splash.water ? 0.86F : 0.55F, g = splash.water ? 0.95F : 0.47F, b = splash.water ? 1.0F : 0.36F;
        for (int i = 0; i < 6; i++) {
            double angle = random.nextDouble() * Math.PI * 2.0D;
            double out = 0.06D + random.nextDouble() * 0.12D;
            double lift = splash.water ? 0.18D + random.nextDouble() * 0.2D : 0.05D + random.nextDouble() * 0.09D;
            double gravity = splash.water ? 0.028D : 0.004D;
            Vec3 at = SovereignFx.ballistic(splash.at.add(0.0D, 0.1D, 0.0D),
                    new Vec3(Math.cos(angle) * out, lift, Math.sin(angle) * out), t, gravity);
            double size = splash.water ? 0.06D + random.nextDouble() * 0.08D : 0.1D + t * 0.016D;
            SovereignFx.cube(buf, mat, at, size, t * 0.2D + i, r, g, b, fade * (splash.water ? 0.8F : 0.45F));
        }
    }

    // ===================== Riscos nas bordas da tela =====================

    @SubscribeEvent
    public static void onGui(RenderGuiEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.screen != null) {
            return;
        }
        FlightVisuals.State state = FlightVisuals.state(mc.player);
        float strength = state.flying ? (float) Mth.clamp((state.speed - 1.1D) / 1.8D, 0.0D, 1.0D) : 0.0F;
        if (strength <= 0.0F) {
            return;
        }
        GuiGraphics g = event.getGuiGraphics();
        float width = g.guiWidth(), height = g.guiHeight();
        float reach = (float) Math.hypot(width, height) * 0.5F;
        long frame = mc.level.getGameTime();
        Random random = new Random(frame * 7919L);
        int lines = (int) (12 + 26 * strength);
        for (int i = 0; i < lines; i++) {
            float angle = random.nextFloat() * 360.0F;
            float start = reach * (0.62F + random.nextFloat() * 0.25F);
            int length = (int) (reach * (0.12F + random.nextFloat() * 0.22F) * (0.5F + strength));
            int alpha = (int) (35 + 80 * strength * random.nextFloat());
            g.pose().pushPose();
            g.pose().translate(width / 2.0F, height / 2.0F, 0.0F);
            g.pose().mulPose(Axis.ZP.rotationDegrees(angle));
            g.pose().translate(start, 0.0F, 0.0F);
            g.fill(0, 0, length, 1, (alpha << 24) | 0xE8F6FF);
            g.pose().popPose();
        }
    }

    // ===================== Câmera e vento =====================

    @SubscribeEvent
    public static void onCamera(ViewportEvent.ComputeCameraAngles event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.getCameraEntity() != mc.player) {
            return;
        }
        FlightVisuals.State state = FlightVisuals.state(mc.player);
        if (!state.flying) {
            return;
        }
        float partial = (float) event.getPartialTick();
        if (cameraBank) {
            event.setRoll(event.getRoll() + state.bank(partial) * 0.28F);
        }
        float shake = (float) Mth.clamp((state.speed - 1.9D) / 1.3D, 0.0D, 1.0D) * 0.28F;
        if (shake > 0.0F && !mc.isPaused()) {
            float time = mc.player.tickCount + partial;
            event.setYaw(event.getYaw() + Mth.sin(time * 3.1F) * shake);
            event.setPitch(event.getPitch() + Mth.cos(time * 4.3F) * shake);
        }
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            DUSTS.clear();
        } else if (!mc.isPaused()) {
            DUSTS.removeIf(d -> ++d.age >= DUST_TICKS);
        }
        double speed = 0.0D;
        if (mc.player != null && mc.level != null && !mc.isPaused()) {
            FlightVisuals.State state = FlightVisuals.state(mc.player);
            speed = state.flying ? state.speed : 0.0D;
        }
        float amount = (float) Mth.clamp((speed - 0.3D) / 2.6D, 0.0D, 1.0D);
        WindSound.update(amount * 0.8F, 0.65F + amount * 0.9F);
    }
}
