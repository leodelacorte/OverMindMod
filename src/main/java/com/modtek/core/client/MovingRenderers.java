package com.modtek.core.client;

import com.modtek.core.ModBlockEntities;
import com.modtek.core.energy.EnergyCubeBlockEntity;
import com.modtek.core.logistics.FluidTankBlockEntity;
import com.modtek.datacenter.DatacenterUpsBlockEntity;
import com.modtek.datacenter.DcMachineBlock;
import com.modtek.powers.photonic.LightLoomBlock;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.event.EntityRenderersEvent;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Rodada A da beleza: os blocos que eram parados. As pecas moveis vem de tools/animacao/separar_pecas.py
 * (o bloco no mundo usa {@code <nome>_base}; aqui se desenha {@code <nome>_<peca>}). Tudo so no cliente.
 */
@OnlyIn(Dist.CLIENT)
public final class MovingRenderers {
    public static final List<String> PARTS = List.of("security_camera_cabeca", "uplink_antenna_prato", "resonant_bell_sino",
            "farm_carro_poste", "farm_carro_viga", "farm_carro_motor", "mega_mesa", "mega_press_ponte", "mega_press_cabeca",
            "mega_rolo", "mega_cadinho", "mega_metal", "montadora_braco",
            "belt_press_head", "belt_saw_blade");

    /** Para onde cada camera esta olhando agora (graus), para virar suave e nao aos saltos. */
    private static final Map<BlockPos, float[]> LOOK = new HashMap<>();

    private MovingRenderers() {}

    @FunctionalInterface
    private interface Body<T extends BlockEntity> {
        void draw(T be, PoseStack pose, MultiBufferSource buf, int light, int overlay, float time);
    }

    private static <T extends BlockEntity> void register(EntityRenderersEvent.RegisterRenderers e, BlockEntityType<T> type, boolean turn, Body<T> body) {
        e.registerBlockEntityRenderer(type, ctx -> new BlockEntityRenderer<>() {
            @Override
            public void render(T be, float pt, PoseStack pose, MultiBufferSource buf, int light, int overlay) {
                if (be.getLevel() == null) return;
                Fx.connectors(be, pose, buf, light, overlay);          // flange onde ha cabo/tubo encostado
                pose.pushPose();
                BlockState st = be.getBlockState();
                if (turn && st.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) Fx.face(pose, st.getValue(BlockStateProperties.HORIZONTAL_FACING));
                body.draw(be, pose, buf, light, overlay, be.getLevel().getGameTime() + pt);
                pose.popPose();
            }

            @Override
            public int getViewDistance() {
                return 48;
            }
        });
    }

    public static void register(EntityRenderersEvent.RegisterRenderers e) {
        register(e, ModBlockEntities.SECURITY_CAMERA.get(), false, MovingRenderers::camera);
        register(e, ModBlockEntities.UPLINK_ANTENNA.get(), true, MovingRenderers::antenna);
        register(e, ModBlockEntities.RESONANT_BELL.get(), false, MovingRenderers::bell);
        register(e, ModBlockEntities.ENERGY_CUBE.get(), true, MovingRenderers::cube);
        register(e, ModBlockEntities.FLUID_TANK.get(), false, MovingRenderers::tank);
        register(e, ModBlockEntities.DATACENTER_UPS.get(), false, MovingRenderers::ups);
        register(e, ModBlockEntities.NETWORK_ROUTER.get(), true, MovingRenderers::router);
        register(e, ModBlockEntities.RACK_COOLER.get(), true, MovingRenderers::cooler);
        register(e, ModBlockEntities.INFINITE_NETWORK_CORE.get(), true, MovingRenderers::core);
        register(e, ModBlockEntities.LIGHT_LOOM.get(), true, MovingRenderers::loom);
        register(e, ModBlockEntities.DRONE_DOCK.get(), false, MovingRenderers::dock);
        register(e, ModBlockEntities.ITEM_DRUM.get(), true, MovingRenderers::drum);
    }

    private static boolean active(BlockEntity be) {
        BlockState s = be.getBlockState();
        if (s.hasProperty(DcMachineBlock.ACTIVE)) return s.getValue(DcMachineBlock.ACTIVE);
        return s.hasProperty(LightLoomBlock.ACTIVE) && s.getValue(LightLoomBlock.ACTIVE);
    }

    /** Som ambiente do bloco (loop que segue a intensidade 0..1; some sozinho quando o bloco sai). */
    public static void hum(BlockEntity be, String id, float intensity, float volume) {
        MachineSounds.tick(be, id.substring(0, id.lastIndexOf('.')), be.getBlockPos(), intensity, volume, 0.92f, 1.06f, id);
    }

    /** Pseudo-aleatorio estavel por bloco e por instante: LEDs piscando sem sincronia. */
    private static float noise(BlockPos p, int i, long t) {
        long h = p.asLong() * 31 + i * 7919L + t * 104729L;
        h ^= h >>> 17;
        h *= 0xed5ad4bbL;
        h ^= h >>> 11;
        return (h & 1023) / 1023f;
    }

    // ------------------------------------------------------------------ camera: segue o jogador perto
    private static void camera(BlockEntity be, PoseStack pose, MultiBufferSource buf, int light, int overlay, float time) {
        float[] look = LOOK.computeIfAbsent(be.getBlockPos(), k -> new float[]{0f, 0f});
        Player pl = Minecraft.getInstance().player;
        Vec3 c = Vec3.atCenterOf(be.getBlockPos());
        float yaw, pitch;
        if (pl != null && pl.distanceToSqr(c) < 12 * 12) {
            Vec3 d = pl.getEyePosition().subtract(c.x, c.y + 0.1, c.z);
            yaw = (float) Math.toDegrees(Math.atan2(-d.x, -d.z));                        // lente olha para -z (norte) no modelo
            pitch = (float) Mth.clamp(Math.toDegrees(Math.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z))), -35, 25);
        } else {                                                                     // ronda devagar
            yaw = Mth.sin(time * 0.012f + be.getBlockPos().getX()) * 70f;
            pitch = -8f;
        }
        float turn = Math.abs(Mth.wrapDegrees(yaw - look[0])) * 0.08f;
        hum(be, "security_camera.servo", Mth.clamp(turn / 2.5f, 0f, 1f), 0.25f);   // servo so quando gira
        look[0] += Mth.wrapDegrees(yaw - look[0]) * 0.08f;
        look[1] += (pitch - look[1]) * 0.08f;
        Fx.spin(pose, Axis.YP, look[0], 8, 8, 8);
        Fx.spin(pose, Axis.XP, look[1] - 0f, 8, 10, 8);
        Fx.part(pose, buf, be.getBlockState(), "security_camera_cabeca", light, overlay);
        // LED de gravacao piscando (1 s) com halo
        if (time % 20 < 12) Fx.glow(pose, buf, 5.75f / 16f, 12.25f / 16f, 1.7f / 16f, 0.06f, 0xFF3030, 0.9f);
    }

    // ------------------------------------------------------------------ antena: prato varre o ceu
    private static void antenna(BlockEntity be, PoseStack pose, MultiBufferSource buf, int light, int overlay, float time) {
        boolean on = active(be);
        hum(be, "uplink_antenna.loop", on ? 1f : 0f, 0.3f);
        Fx.spin(pose, Axis.YP, Fx.ramp(be, on, 1.2f, time), 8, 0, 8);
        Fx.part(pose, buf, be.getBlockState(), "uplink_antenna_prato", light, overlay);
        if (on && time % 30 < 4) Fx.glow(pose, buf, 0.5f, 17f / 16f, 0.5f, 0.18f, 0xFF4040, 0.9f);   // farol de aviao
    }

    // ------------------------------------------------------------------ sino: balanca
    private static void bell(BlockEntity be, PoseStack pose, MultiBufferSource buf, int light, int overlay, float time) {
        float a = Mth.sin(time * 0.16f) * 7f + Mth.sin(time * 0.37f) * 2f;
        Fx.spin(pose, Axis.XP, a, 8, 13, 8);
        Fx.spin(pose, Axis.ZP, a * 0.35f, 8, 13, 8);
        Fx.part(pose, buf, be.getBlockState(), "resonant_bell_sino", light, overlay);
        Fx.glow(pose, buf, 0.5f, 7f / 16f, 0.5f, 0.4f, 0xB880FF, 0.35f + 0.15f * Mth.sin(time * 0.1f));
    }

    // ------------------------------------------------------------------ cubo: barra de carga na frente
    private static final int[] TIER = {0, 0x6CF08C, 0x58C8FF, 0xC080FF, 0xFFD060};

    private static void cube(EnergyCubeBlockEntity be, PoseStack pose, MultiBufferSource buf, int light, int overlay, float time) {
        float f = be.capacity() == 0 ? 0 : (float) be.energy() / be.capacity();
        hum(be, "energy_cube.loop", f > 0.005f ? 0.25f + 0.75f * f : 0f, 0.25f);   // zumbido cresce com a carga
        int c = TIER[Mth.clamp(be.tier(), 1, 4)];
        Fx.panel(pose, buf, 6.5f, 2.5f, 9.5f, 13.5f, -0.02f, 0x101418, 0.5f);
        if (f <= 0.005f) return;
        float top = 2.5f + 11f * f;
        float pulse = f > 0.98f ? 0.75f + 0.25f * Mth.sin(time * 0.15f) : 0.9f;
        Fx.panel(pose, buf, 6.75f, 2.5f, 9.25f, top, -0.03f, c, pulse);
        Fx.panel(pose, buf, 6.75f, top - 0.5f, 9.25f, top, -0.04f, 0xFFFFFF, 0.6f * pulse);  // borda clara no topo
    }

    // ------------------------------------------------------------------ tambor: item, nivel e quantidade na frente
    private static void drum(com.modtek.core.logistics.ItemDrumBlockEntity be, PoseStack pose, MultiBufferSource buf, int light, int overlay, float time) {
        if (be.count() <= 0 || !Fx.near(be.getBlockPos(), 32)) return;
        boolean large = ((com.modtek.core.logistics.ItemDrumBlock) be.getBlockState().getBlock()).stacks > 64;
        float z = large ? 0.5f : 1f;                                                 // plano da janela, em px (gerar_fase1.py)
        int front = net.minecraft.client.renderer.LevelRenderer.getLightColor(be.getLevel(),
                be.getBlockPos().relative(be.getBlockState().getValue(BlockStateProperties.HORIZONTAL_FACING)));
        float f = Mth.clamp((float) be.count() / be.capacity(), 0f, 1f);
        Fx.panel(pose, buf, 11.3f - 6.6f * f, 6.1f, 11.3f, 6.6f, z - 0.06f, 0xFF9F1C, 0.9f);
        pose.pushPose();
        pose.translate(0.5f, 9.6f / 16f, (z - 0.12f) / 16f);
        pose.mulPose(Axis.YP.rotationDegrees(180));
        pose.scale(0.34f, 0.34f, 0.004f);                                            // achatado: parece um adesivo na janela
        Minecraft.getInstance().getItemRenderer().renderStatic(be.type(), net.minecraft.world.item.ItemDisplayContext.GUI, front, overlay, pose, buf, be.getLevel(), 0);
        pose.popPose();
        if (!Fx.near(be.getBlockPos(), 16)) return;
        var font = Minecraft.getInstance().font;
        String n = Integer.toString(be.count());
        pose.pushPose();
        pose.translate(0.5f, 4.9f / 16f, (z - 0.08f) / 16f);
        pose.mulPose(Axis.YP.rotationDegrees(180));
        pose.scale(0.0135f, -0.0135f, 0.0135f);
        font.drawInBatch(n, -font.width(n) / 2f + 0.5f, 0, 0xFFFFC060, false, pose.last().pose(), buf, net.minecraft.client.gui.Font.DisplayMode.NORMAL, 0, Fx.FULL);
        pose.popPose();
    }

    // ------------------------------------------------------------------ tanque: liquido de verdade
    private static void tank(FluidTankBlockEntity be, PoseStack pose, MultiBufferSource buf, int light, int overlay, float time) {
        var fs = be.tank().getFluid();
        if (fs.isEmpty()) return;
        float f = (float) fs.getAmount() / FluidTankBlockEntity.CAPACITY;
        float top = 2.05f + 11.9f * Math.max(0.02f, f);
        Fx.fluidBox(pose, buf, fs, 2.05f, 2.05f, 2.05f, 13.95f, top, 13.95f, light);
    }

    // ------------------------------------------------------------------ UPS: carga e luzes
    private static void ups(DatacenterUpsBlockEntity be, PoseStack pose, MultiBufferSource buf, int light, int overlay, float time) {
        float f = be.pct() / 100f;
        hum(be, "datacenter_ups.loop", f > 0 ? 1f : 0f, 0.22f);
        int c = f > 0.5f ? 0x6CF08C : f > 0.2f ? 0xFFC040 : 0xFF4A3A;
        if (f > 0.005f) Fx.panel(pose, buf, 3f, 4f, 3f + 10f * f, 5f, -0.02f, c, 0.85f);
        float[][] leds = {{3.5f, 10.5f, 4.5f, 11.5f}, {6f, 10.5f, 7f, 12.5f}, {8.5f, 10.5f, 9.5f, 12.5f}, {11f, 10.5f, 12f, 12.5f}};
        int lit = Mth.ceil(f * 4);
        for (int i = 0; i < 4; i++) {
            if (i >= lit) continue;
            float blink = f < 0.2f && time % 20 < 10 ? 0.25f : 0.9f;
            Fx.panel(pose, buf, leds[i][0], leds[i][1], leds[i][2], leds[i][3], -0.02f, c, blink);
        }
    }

    // ------------------------------------------------------------------ roteador: LEDs de trafego
    private static final float[][] ROUTER_LEDS = {
            {13, 11, 14, 12}, {10.5f, 11, 11.5f, 12}, {8, 11, 9, 12}, {5.5f, 11, 6.5f, 12},
            {13, 8.5f, 14, 9.5f}, {10.5f, 8.5f, 11.5f, 9.5f}, {8, 8.5f, 9, 9.5f}, {5.5f, 8.5f, 6.5f, 9.5f}};

    private static void router(BlockEntity be, PoseStack pose, MultiBufferSource buf, int light, int overlay, float time) {
        boolean on = active(be);
        hum(be, "network_router.loop", on ? 1f : 0f, 0.22f);
        long tick = (long) (time / 2);
        for (int i = 0; i < ROUTER_LEDS.length; i++) {
            float[] r = ROUTER_LEDS[i];
            int col;
            float a;
            if (!on) {
                if (i != 0) continue;
                col = 0xFF4A3A;
                a = time % 40 < 20 ? 0.8f : 0.15f;
            } else {
                boolean blink = noise(be.getBlockPos(), i, tick) > 0.45f;
                col = i % 4 == 3 ? 0xFFB030 : 0x6CF08C;
                a = blink ? 0.95f : 0.2f;
            }
            Fx.panel(pose, buf, r[0], r[1], r[2], r[3], -0.53f, col, a);
        }
    }

    // ------------------------------------------------------------------ resfriamento: ventoinha e brilho frio
    private static void cooler(BlockEntity be, PoseStack pose, MultiBufferSource buf, int light, int overlay, float time) {
        boolean on = active(be);
        hum(be, "rack_cooler.loop", on ? 1f : 0f, 0.3f);
        float cx = 4.5f / 16f, cy = 12.5f / 16f, z = -0.03f / 16f, r = 1.4f / 16f;
        pose.pushPose();
        pose.translate(cx, cy, z);
        pose.mulPose(Axis.ZP.rotationDegrees(Fx.ramp(be, on, 25f, time)));
        var vc = buf.getBuffer(RenderType.debugQuads());
        var m = pose.last().pose();
        for (int k = 0; k < 4; k++) {                                                // 4 pas
            double a = Math.toRadians(k * 90), b = a + 0.55;
            float x1 = (float) Math.cos(a) * r, y1 = (float) Math.sin(a) * r, x2 = (float) Math.cos(b) * r, y2 = (float) Math.sin(b) * r;
            Fx.quad(vc, m, 0, 0, 0, x1, y1, 0, x2, y2, 0, 0, 0, 0, 0x3A4048, 1f);
        }
        pose.popPose();
        if (on) Fx.glow(pose, buf, 4.5f / 16f, 12.5f / 16f, -0.15f, 0.22f, 0x7FD8FF, 0.35f + 0.1f * Mth.sin(time * 0.2f));
    }

    // ------------------------------------------------------------------ nucleo infinito: cristal pulsando com orbitas
    private static void core(BlockEntity be, PoseStack pose, MultiBufferSource buf, int light, int overlay, float time) {
        hum(be, "infinite_network_core.loop", 1f, 0.4f);
        float p = 0.6f + 0.4f * Mth.sin(time * 0.08f);
        Fx.glow(pose, buf, 0.5f, 8f / 16f, 0.5f, 0.55f, 0xC080FF, 0.55f * p);
        for (int k = 0; k < 3; k++) {
            double a = time * 0.06f + k * Math.PI * 2 / 3;
            float y = (8f + 3f * Mth.sin(time * 0.05f + k * 2f)) / 16f;
            Fx.glow(pose, buf, 0.5f + (float) Math.cos(a) * 0.3f, y, 0.5f + (float) Math.sin(a) * 0.3f, 0.07f, 0xE0C0FF, 0.9f);
        }
        float[][] tips = {{2.5f, 2.5f}, {13.5f, 2.5f}, {2.5f, 13.5f}, {13.5f, 13.5f}};
        for (int k = 0; k < 4; k++) {
            if ((time + k * 5) % 20 < 6) Fx.glow(pose, buf, tips[k][0] / 16f, 17.8f / 16f, tips[k][1] / 16f, 0.1f, 0xC080FF, 0.9f);
        }
    }

    // ------------------------------------------------------------------ tear de luz: lente acesa e feixe pulsando
    private static void loom(BlockEntity be, PoseStack pose, MultiBufferSource buf, int light, int overlay, float time) {
        hum(be, "light_loom.loop", active(be) ? 1f : 0f, 0.3f);
        if (!active(be)) return;
        float p = 0.7f + 0.3f * Mth.sin(time * 0.3f);
        Fx.glow(pose, buf, 0.5f, 12f / 16f, 0.5f, 0.35f, 0xFFF0A0, 0.6f * p);
        Fx.beam(pose, buf, 0.5f, 12.5f / 16f, 1.6f, 0.5f, 0.06f * p, 0xFFF0A0, 0.6f * p);
    }

    /** Limpa a memoria das cameras ao trocar de mundo. */
    // ------------------------------------------------------------------ doca: drone pousado quando nao esta voando
    private static final java.util.Map<BlockPos, long[]> DOCK_AWAY = new java.util.concurrent.ConcurrentHashMap<>();

    private static void dock(BlockEntity be, PoseStack pose, MultiBufferSource buf, int light, int overlay, float time) {
        BlockPos pos = be.getBlockPos();
        long now = be.getLevel().getGameTime();
        long[] c = DOCK_AWAY.computeIfAbsent(pos.immutable(), k -> new long[]{-100, 0});
        if (now - c[0] >= 10) {                                // procura o drone desta doca 2x por segundo
            c[0] = now;
            c[1] = be.getLevel().getEntitiesOfClass(com.modtek.robotics.AiDroneEntity.class, new net.minecraft.world.phys.AABB(pos).inflate(64),
                    d -> pos.equals(d.dockPos())).isEmpty() ? 0 : 1;
        }
        if (c[1] != 0) return;                                 // esta voando: o drone de verdade aparece
        net.minecraft.world.level.block.state.BlockState st = net.minecraft.world.level.block.Blocks.IRON_BLOCK.defaultBlockState();
        pose.pushPose();
        pose.translate(0, 11.5f / 16f + 0.04f, 0);             // pousado nos pinos de recarga
        Fx.part(pose, buf, st, "ai_drone", light, overlay);
        Fx.part(pose, buf, st, "ai_drone_casco", light, overlay);
        float arm = 6.6f * 0.7071f / 16f;
        for (int k = 0; k < 4; k++) {                          // helices paradas, cada uma num angulo
            pose.pushPose();
            pose.translate(k < 2 ? arm : -arm, 0, k % 2 == 0 ? arm : -arm);
            Fx.spin(pose, com.mojang.math.Axis.YP, 20f + k * 37f, 8, 0, 8);
            Fx.part(pose, buf, st, "ai_drone_helice", light, overlay);
            pose.popPose();
        }
        pose.popPose();
    }

    public static void clear() {
        DOCK_AWAY.clear();
        LOOK.clear();
    }
}
