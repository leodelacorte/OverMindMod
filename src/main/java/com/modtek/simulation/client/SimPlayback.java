package com.modtek.simulation.client;

import com.modtek.ModTek;
import com.modtek.core.client.Fx;
import com.modtek.core.client.PartialModels;
import com.modtek.core.client.ShellRender;
import com.modtek.simulation.Simulation;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.Util;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.joml.Matrix4f;

import javax.annotation.Nullable;
import java.util.Map;

/**
 * "Ver funcionando" da janela 3D da Biblioteca de Simulacao (estilo Ponder):
 * 1) Montagem: os blocos caem no lugar camada por camada;
 * 2) Formacao (so multiblocos do mod): os blocos somem e a carcaca formada sobe do chao, acesa;
 * 3) Funcionando: luzes pulsando, helice girando e o efeito proprio de cada maquina, em ciclo.
 * Tudo so no cliente, sem mundo nem BlockEntity: usa as mesmas malhas dos renderizadores reais.
 */
@OnlyIn(Dist.CLIENT)
public final class SimPlayback {
    public enum Phase { BUILD, FORM, WORK, DONE }

    private enum Effect { SNOW, VORTEX, ARC, BUBBLES, SCAN, BEAM }

    /** Multibloco formado: carcaca, centro da helice em px (ou null) e o efeito de "trabalhando". */
    private record Machine(ResourceLocation shell, @Nullable float[] fan, Effect effect, int color, int back) {
        Machine(ResourceLocation shell, @Nullable float[] fan, Effect effect, int color) { this(shell, fan, effect, color, 1); }
    }

    private static final Map<String, Machine> MACHINES = Map.of(
            "crystallizer_controller", new Machine(rl("crystallizer_shell"), new float[]{0, 89, 0}, Effect.SNOW, 0xBFEFFF),
            "supercritical_controller", new Machine(rl("supercritical_shell"), new float[]{0, 73, 0}, Effect.VORTEX, 0xFFB040),
            "arc_reactor_controller", new Machine(rl("arc_reactor_shell"), new float[]{0, 73, 0}, Effect.ARC, 0xC8B0FF),
            "electrochem_controller", new Machine(rl("electrochem_shell"), null, Effect.BUBBLES, 0x9CFF8A),
            "accelerator_controller", new Machine(rl("accelerator_shell"), null, Effect.BEAM, 0x6FE8FF, 3),
            "surgical_chamber", new Machine(rl("surgical_chamber_shell"), null, Effect.SCAN, 0x35D6F0));

    private static final ResourceLocation ROTOR = rl("supercritical_rotor_core");
    private static final float LAYER_S = 0.45f, FORM_S = 2f;

    private boolean playing = true;
    private float elapsed;              // segundos de animacao ja mostrados
    private long last = Util.getMillis();

    private static ResourceLocation rl(String p) {
        return new ResourceLocation(ModTek.MOD_ID, "block/" + p);
    }

    public void restart() {
        elapsed = 0;
        playing = true;
        last = Util.getMillis();
    }

    public void toggle() {
        playing = !playing;
        last = Util.getMillis();
    }

    /** Pula para este segundo da animacao. */
    public void seek(float seconds) { elapsed = seconds; }

    public boolean playing() {
        return playing;
    }

    /** Avanca o relogio (chamar uma vez por quadro). */
    public void tick() {
        long now = Util.getMillis();
        if (playing) elapsed += Math.min(0.25f, (now - last) / 1000f);
        last = now;
    }

    // ------------------------------------------------------------------ roteiro (area 6: estilo Ponder)
    /** Peca explicada: aparece sozinha, a montagem pausa, a camera vai ate ela e um texto com seta explica. */
    public record Step(BlockPos pos, String key, net.minecraft.network.chat.Component name, float start, float end) {}

    /** Horario em que cada bloco cai, os passos explicados e o fim da montagem. */
    private record Schedule(float[] appear, int[] layerAt, java.util.List<Step> steps, float end) {}

    private static final float SPOT_S = 2.6f;
    private final java.util.Map<String, Schedule> schedules = new java.util.HashMap<>();
    @Nullable
    private float[] arrow;                                                     // seta: ponto da peca na tela (x, y)

    /** Tipo de peca que merece explicacao (uma vez por simulacao), ou null. */
    @Nullable
    private static String stepKey(BlockState st) {
        String p = BuiltInRegistries.BLOCK.getKey(st.getBlock()).getPath();
        if (p.endsWith("_controller") || p.equals("surgical_chamber")) return "controller";
        if (SmallParts.isSmall(p)) return "machine";
        if (p.contains("energy_in")) return "ignition";
        if (p.contains("supermagnet")) return "magnet";
        if (p.contains("collision_chamber")) return "collision";
        if (p.contains("item_port")) return "target";
        if (p.contains("energy_port") || p.contains("energy_out")) return "energy";
        if (p.contains("coolant_port")) return "coolant";
        if (p.contains("fluid_in") || p.contains("fluid_port") || p.contains("gas_port")) return "fluid_in";
        if (p.contains("fluid_out")) return "fluid_out";
        if (p.contains("item_out")) return "item_out";
        if (p.contains("thermal_core") || p.contains("rotor_core")) return "core";
        if (p.equals("arc_reactor_electrode")) return "electrode";
        if (p.contains("plate_feeder")) return "feeder";
        if (p.equals("operating_lamp")) return "lamp";
        if (p.startsWith("energy_cube")) return "battery";
        if (p.startsWith("energy_cable")) return "cable";
        if (p.equals("hopper")) return "hopper";
        if (p.equals("chest")) return "chest";
        return null;
    }

    private Schedule schedule(Simulation sim) {
        return schedules.computeIfAbsent(sim.id(), k -> {
            var blocks = sim.blocks();
            float[] appear = new float[blocks.size()];
            int h = Math.max(1, sim.size().getY());
            int[] layerAt = new int[h];
            java.util.List<Step> steps = new java.util.ArrayList<>();
            java.util.Set<String> seen = new java.util.HashSet<>();
            float t = 0;
            for (int y = 0; y < h; y++) {
                java.util.List<Integer> special = new java.util.ArrayList<>();
                for (int i = 0; i < blocks.size(); i++) {
                    BlockPos p = blocks.get(i).pos();
                    if (p.getY() != y) continue;
                    String key = stepKey(sim.state(blocks.get(i)));
                    if (key != null && seen.add(key)) special.add(i);
                    else appear[i] = t + LAYER_S * 0.6f * (((p.getX() * 7 + p.getZ() * 13) & 15) / 15f);
                }
                t += LAYER_S;
                for (int i : special) {                                            // cada peca importante tem a sua vez
                    BlockState st = sim.state(blocks.get(i));
                    appear[i] = t;
                    steps.add(new Step(blocks.get(i).pos(), stepKey(st), st.getBlock().getName(), t, t + SPOT_S));
                    t += SPOT_S;
                }
                layerAt[y] = Math.round(t * 1000);
            }
            return new Schedule(appear, layerAt, steps, t + 0.4f);
        });
    }

    private float buildTime(Simulation sim) {
        return schedule(sim).end();
    }

    public Phase phase(Simulation sim) {
        float b = buildTime(sim);
        if (elapsed < b) return Phase.BUILD;
        if (controller(sim) != null) return elapsed < b + FORM_S ? Phase.FORM : Phase.WORK;
        return smallMachine(sim) != null ? Phase.WORK : Phase.DONE;
    }

    /** Camada que esta sendo montada (1..altura), para o texto da janela. */
    public int buildingLayer(Simulation sim) {
        int[] l = schedule(sim).layerAt();
        for (int y = 0; y < l.length; y++) if (elapsed * 1000 < l[y]) return y + 1;
        return l.length;
    }

    /** Passo explicado agora (so durante a montagem), ou null. */
    @Nullable
    public Step step(Simulation sim) {
        if (phase(sim) != Phase.BUILD) return null;
        for (Step st : schedule(sim).steps()) if (elapsed >= st.start() && elapsed < st.end()) return st;
        return null;
    }

    /** Onde a seta deve apontar (pixels da tela), calculado no ultimo quadro; null sem passo ativo. */
    @Nullable
    public float[] arrow() {
        return arrow;
    }

    @Nullable
    private static Simulation.Block controller(Simulation sim) {
        for (Simulation.Block b : sim.blocks()) {
            if (MACHINES.containsKey(BuiltInRegistries.BLOCK.getKey(sim.state(b).getBlock()).getPath())) return b;
        }
        return null;
    }

    /**
     * Desenha o quadro atual. O pose ja esta no canto (0,0,0) da estrutura, em blocos.
     */
    public void render(Simulation sim, PoseStack ps, MultiBufferSource.BufferSource buf, int maxLayer,
                       BlockDrawer drawer) {
        float b = buildTime(sim);
        Phase phase = phase(sim);
        Simulation.Block ctrl = controller(sim);
        Schedule sc = schedule(sim);
        Step step = step(sim);
        arrow = null;

        // ---- blocos (montagem com queda, ou parados ate a carcaca comecar a subir)
        if (phase == Phase.BUILD || phase == Phase.DONE || (phase == Phase.WORK && ctrl == null)) {
            float work = phase == Phase.WORK ? elapsed - b : 0f;
            var blocks = sim.blocks();
            for (int i = 0; i < blocks.size(); i++) {
                Simulation.Block bl = blocks.get(i);
                BlockPos p = bl.pos();
                if (p.getY() > maxLayer) continue;
                float k = phase == Phase.BUILD ? Mth.clamp((elapsed - sc.appear()[i]) / 0.35f, 0f, 1f) : 1f;
                if (k <= 0f) continue;
                float drop = (1f - k) * (1f - k) * 1.6f;                      // cai e assenta
                ps.pushPose();
                ps.translate(p.getX(), p.getY() + drop, p.getZ());
                BlockState st = sim.state(bl);
                drawer.draw(st, ps);
                SmallParts.draw(st, ps, buf, work);                            // pecas moveis das maquinas pequenas
                ps.popPose();
            }
            if (step != null && step.pos().getY() <= maxLayer) highlight(step, ps, buf);
            return;
        }
        if (ctrl == null) return;

        BlockState cs = sim.state(ctrl);
        Machine m = MACHINES.get(BuiltInRegistries.BLOCK.getKey(cs.getBlock()).getPath());
        Direction facing = cs.getOptionalValue(BlockStateProperties.HORIZONTAL_FACING).orElse(Direction.NORTH);
        BlockPos center = ctrl.pos().relative(facing.getOpposite(), m.back());
        float time = elapsed * 20f;                                           // em ticks, como no jogo
        float form = phase == Phase.FORM ? (elapsed - b) / FORM_S : 1f;
        float grow = 1f - (1f - form) * (1f - form) * (1f - form);
        float on = phase == Phase.WORK ? Mth.clamp((elapsed - b - FORM_S) / 1.2f, 0f, 1f) : 0f;   // liga devagar
        int full = LightTexture.FULL_BRIGHT, ov = OverlayTexture.NO_OVERLAY;

        ps.pushPose();
        ps.translate(center.getX() + 0.5, center.getY(), center.getZ() + 0.5);
        ps.mulPose(Axis.YP.rotationDegrees(switch (facing) {
            case SOUTH -> 180f;
            case WEST -> 90f;
            case EAST -> -90f;
            default -> 0f;
        }));
        ps.pushPose();
        ps.scale(1f, Math.max(0.02f, grow), 1f);
        ShellRender.model(ps, buf.getBuffer(RenderType.cutout()), cs, m.shell(), full, ov, 1f, RenderType.cutout());
        float pulse = 1f - 0.12f * on * (0.5f + 0.5f * Mth.sin(time * 0.12f));
        float lit = (0.28f + 0.72f * on) * pulse;
        ShellRender.model(ps, buf.getBuffer(RenderType.cutout()), cs, ShellRender.part(m.shell(), "_lights"), full, ov, lit, RenderType.cutout());
        if (m.fan() != null) {
            float[] f = m.fan();
            ps.pushPose();
            ps.translate(f[0] / 16f, 0, f[2] / 16f);
            ps.mulPose(Axis.YP.rotationDegrees(time * ShellRender.spin(m.shell()) * on % 360f));
            ps.translate(-f[0] / 16f, 0, -f[2] / 16f);
            ShellRender.model(ps, buf.getBuffer(RenderType.cutout()), cs, ShellRender.part(m.shell(), "_fan"), full, ov, 1f, RenderType.cutout());
            ps.popPose();
        }
        if (m.effect() == Effect.SCAN) arms(ps, buf, cs, on, time);
        ps.popPose();
        if (phase == Phase.WORK) effect(m, ps, buf, cs, on, time);
        ps.scale(1f, Math.max(0.02f, grow), 1f);                              // vidro por ultimo: o efeito aparece atras dele
        ShellRender.model(ps, buf.getBuffer(RenderType.translucent()), cs, ShellRender.part(m.shell(), "_glass"), full, ov, 1f, RenderType.translucent());
        ps.popPose();
    }

    /** Peca em destaque: caixa de luz piscando em volta dela + halo; guarda o ponto da seta na tela. */
    private void highlight(Step st, PoseStack ps, MultiBufferSource buf) {
        BlockPos p = st.pos();
        float blink = 0.5f + 0.5f * Mth.sin(elapsed * 9f);
        VertexConsumer vc = buf.getBuffer(RenderType.lightning());
        Matrix4f m = ps.last().pose();
        float e = 0.04f, x0 = p.getX() - e, y0 = p.getY() - e, z0 = p.getZ() - e, x1 = p.getX() + 1 + e, y1 = p.getY() + 1 + e, z1 = p.getZ() + 1 + e;
        int c = 0xFFD45A;
        float a = 0.12f + 0.16f * blink;
        Fx.quad(vc, m, x0, y1, z0, x1, y1, z0, x1, y1, z1, x0, y1, z1, c, a);
        Fx.quad(vc, m, x0, y0, z0, x1, y0, z0, x1, y1, z0, x0, y1, z0, c, a);
        Fx.quad(vc, m, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, c, a);
        Fx.quad(vc, m, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, c, a);
        Fx.quad(vc, m, x1, y0, z0, x1, y0, z1, x1, y1, z1, x1, y1, z0, c, a);
        org.joml.Vector4f v = new org.joml.Vector4f(p.getX() + .5f, p.getY() + 1.05f, p.getZ() + .5f, 1f).mul(m);
        arrow = new float[]{v.x(), v.y()};
    }

    /** Bracos da Camara Cirurgica abrindo e operando (mesmo pivo do SurgicalChamberRenderer). */
    private static void arms(PoseStack ps, MultiBufferSource buf, BlockState cs, float on, float time) {
        ResourceLocation base = rl("surgical_chamber_shell");
        float out = on * (0.5f + 0.5f * Mth.sin(time * 0.05f));
        float jitter = on * Mth.sin(time * 0.9f) * 2.5f;
        for (int sgn : new int[]{1, -1}) {
            ps.pushPose();
            ps.translate(sgn * 19 / 16f, 44 / 16f, 0);
            ps.mulPose(Axis.ZP.rotationDegrees(sgn * (-55f * (1 - out) + jitter)));
            ps.translate(-sgn * 19 / 16f, -44 / 16f, 0);
            ShellRender.model(ps, buf.getBuffer(RenderType.cutout()), cs, ShellRender.part(base, sgn > 0 ? "_arm_l" : "_arm_r"),
                    LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 1f, RenderType.cutout());
            ps.popPose();
        }
    }

    /** Efeito de cada maquina. Origem = centro da base (x/z no meio da coluna), y = chao. */
    private static void effect(Machine m, PoseStack ps, MultiBufferSource buf, BlockState cs, float on, float time) {
        VertexConsumer add = buf.getBuffer(RenderType.lightning());
        Matrix4f mat = ps.last().pose();
        int c = m.color();
        switch (m.effect()) {
            case SNOW -> {                                                     // cristais caindo na solucao
                Fx.panel(ps, buf, -0.48f, 1.02f, 0.48f, 1.02f + 3.6f, 0, c, 0.10f * on);
                for (int k = 0; k < 40; k++) {
                    float fx = hash(k), fz = hash(k + 99), sp = 0.012f + 0.01f * hash(k + 7);
                    float y = 4.6f - (time * sp + fx * 9f) % 3.5f;
                    float x = (fx - 0.5f) * 0.84f + 0.05f * Mth.sin(time * 0.08f + k), z = (fz - 0.5f) * 0.84f;
                    spark(add, mat, x, y, z, 0.03f, c, 0.8f * on);
                }
            }
            case VORTEX -> {                                                   // rotor girando + redemoinho ambar
                ps.pushPose();
                ps.translate(0, 2, 0);
                ps.mulPose(Axis.YP.rotationDegrees(time * 18f * on));
                ps.translate(-0.5, 0, -0.5);
                PartialModels.draw(ps, buf.getBuffer(RenderType.cutout()),
                        BuiltInRegistries.BLOCK.get(new ResourceLocation(ModTek.MOD_ID, "supercritical_rotor_core")).defaultBlockState(),
                        ROTOR, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
                ps.popPose();
                add = buf.getBuffer(RenderType.lightning());
                for (int k = 0; k < 36; k++) {
                    float a = time * 0.15f + k * 0.52f, y = 1.1f + (k % 12) * 0.22f, r = 0.15f + 0.3f * Mth.abs(y - 2.4f) / 1.3f;
                    spark(add, mat, Mth.cos(a) * r, y, Mth.sin(a) * r, 0.035f, c, 0.7f * on);
                }
                Fx.glow(ps, buf, 0, 2.5f, 0, 1.4f, c, 0.5f * on);
            }
            case ARC -> {                                                      // raio tremendo entre os eletrodos
                float y0 = 1.85f, y1 = 3.15f, px = 0, pz = 0;
                long seed = (long) (time / 2f);
                for (int s = 1; s <= 8; s++) {
                    float t = s / 8f, y = Mth.lerp(t, y0, y1);
                    float nx = s == 8 ? 0 : (hash((int) seed * 31 + s) - 0.5f) * 0.35f, nz = s == 8 ? 0 : (hash((int) seed * 17 + s) - 0.5f) * 0.35f;
                    float yp = Mth.lerp((s - 1) / 8f, y0, y1);
                    Fx.quad(add, mat, px - 0.04f, yp, pz, px + 0.04f, yp, pz, nx + 0.04f, y, nz, nx - 0.04f, y, nz, 0xFFFFFF, on);
                    Fx.quad(add, mat, px - 0.1f, yp, pz, px + 0.1f, yp, pz, nx + 0.1f, y, nz, nx - 0.1f, y, nz, c, 0.4f * on);
                    px = nx;
                    pz = nz;
                }
                Fx.glow(ps, buf, 0, 2.5f, 0, 1.6f * (0.8f + 0.2f * hash((int) seed)), c, 0.6f * on);
            }
            case BUBBLES -> {                                                  // bolhas subindo no banho acido
                for (int k = -1; k <= 1; k++) Fx.panel(ps, buf, k * 1.625f - 0.7f, 1.3f, k * 1.625f + 0.7f, 2.7f, 0, c, 0.12f * on);
                for (int k = 0; k < 45; k++) {
                    float fx = hash(k), fz = hash(k + 50), sp = 0.01f + 0.012f * hash(k + 3);
                    float y = 1.3f + (time * sp + fz * 5f) % 1.4f;
                    spark(add, mat, (k % 3 - 1) * 1.625f + (fx - 0.5f) * 1.1f, y, (fz - 0.5f) * 1.1f, 0.03f + 0.02f * hash(k + 9), c, 0.7f * on);
                }
            }
            case BEAM -> {                                                     // particulas correndo pelo anel, cada vez mais rapidas
                for (int k = 0; k < 90; k++) {
                    float at = (time * 0.55f + k * 0.045f + (k % 3) * 8f) % 24f, side = at % 6f - 3f;
                    int leg = (int) (at / 6f);
                    float x = leg == 0 ? side : leg == 1 ? 3f : leg == 2 ? -side : -3f, z = leg == 0 ? -3f : leg == 1 ? side : leg == 2 ? 3f : -side;
                    spark(add, mat, x, 1.5f, z, 0.03f + 0.07f * (k / 90f), c, (0.25f + 0.75f * k / 90f) * on);
                }
                Fx.glow(ps, buf, 0, 1.5f, 3f, 1.1f + 0.3f * Mth.sin(time * 0.6f), 0xFFFFFF, 0.55f * on);
            }
            case SCAN -> {                                                     // plano de luz varrendo o paciente
                float y = 1.05f + 1.9f * (0.5f + 0.5f * Mth.sin(time * 0.06f));
                Fx.quad(add, mat, -0.6f, y, -0.6f, 0.6f, y, -0.6f, 0.6f, y, 0.6f, -0.6f, y, 0.6f, c, 0.35f * on);
                Fx.beam(ps, buf, 0, 1.0f, 3.0f, 0, 0.12f, c, 0.35f * on);
                Fx.glow(ps, buf, 0, y, 0, 0.8f, c, 0.4f * on);
            }
        }
    }

    /** Pontinho aceso visto de todos os lados (duas cruzes). */
    private static void spark(VertexConsumer vc, Matrix4f m, float x, float y, float z, float s, int rgb, float a) {
        Fx.quad(vc, m, x - s, y - s, z, x + s, y - s, z, x + s, y + s, z, x - s, y + s, z, rgb, a);
        Fx.quad(vc, m, x, y - s, z - s, x, y - s, z + s, x, y + s, z + s, x, y + s, z - s, rgb, a);
    }

    private static float hash(int k) {
        float v = Mth.sin(k * 12.9898f) * 43758.5453f;
        return v - Mth.floor(v);
    }

    // ------------------------------------------------------------------ maquinas pequenas funcionando (area 6, item 40)
    @Nullable
    private static Simulation.Block smallMachine(Simulation sim) {
        for (Simulation.Block b : sim.blocks()) {
            if (SmallParts.isSmall(BuiltInRegistries.BLOCK.getKey(sim.state(b).getBlock()).getPath())) return b;
        }
        return null;
    }

    @FunctionalInterface
    public interface BlockDrawer {
        void draw(BlockState state, PoseStack ps);
    }
}
