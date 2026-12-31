package com.modtek.core.client;

import com.modtek.core.ModBlockEntities;
import com.modtek.core.energy.EnergyCubeBlockEntity;
import com.modtek.core.logistics.FluidTankBlockEntity;
import com.modtek.datacenter.DatacenterUpsBlockEntity;
import com.modtek.datacenter.DcMachineBlock;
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
    public static final List<String> PARTS = List.of("security_camera_garfo", "security_camera_cabeca", "security_camera_cabeca_on",
            "uplink_antenna_garfo", "uplink_antenna_prato", "uplink_antenna_prato_on", "datacenter_ups_anel", "rack_cooler_pas",
            "infinite_network_core_sol", "infinite_network_core_aro", "infinite_network_core_fio", "infinite_network_core_giro",
            "datacenter_rack_gaveta1", "datacenter_rack_gaveta2", "datacenter_rack_gaveta3", "datacenter_rack_gaveta4",
            "datacenter_rack_gaveta1_on", "datacenter_rack_gaveta2_on", "datacenter_rack_gaveta3_on", "datacenter_rack_gaveta4_on", "datacenter_rack_helice", "datacenter_rack_vidro", "ai_terminal_cristal", "ai_terminal_vidro",
            "energy_cube_t1_topo", "energy_cube_t2_topo", "energy_cube_t3_topo", "energy_cube_t4_topo", "energy_cube_t1_faixa", "energy_cube_t2_faixa",
            "energy_cube_t3_faixa", "energy_cube_t4_estrela", "energy_cube_t4_vidro", "fluid_tank_vidro", "holo_projector_holo", "holo_projector_feixe",
            "farm_carro_poste", "farm_carro_viga", "farm_carro_motor",
            "mega_crusher_base", "mega_crusher_base_erro", "mega_crusher_base_on", "mega_crusher_corpo", "mega_crusher_corpo_erro",
            "mega_crusher_corpo_on", "mega_crusher_luz_erro", "mega_crusher_luz_on", "mega_furnace_base", "mega_furnace_base_erro",
            "mega_furnace_base_on", "mega_furnace_corpo", "mega_furnace_corpo_erro", "mega_furnace_corpo_on", "mega_furnace_luz_erro",
            "mega_furnace_luz_on", "mega_furnace_topo", "mega_furnace_topo_erro", "mega_furnace_topo_on", "mega_martelo", "mega_martelo_erro",
            "mega_martelo_on", "mega_press_base", "mega_press_base_erro", "mega_press_base_on", "mega_press_corpo", "mega_press_corpo_erro",
            "mega_press_corpo_on", "mega_press_luz_erro", "mega_press_luz_on", "mega_press_topo", "mega_press_topo_erro", "mega_press_topo_on",
            "mega_tambor", "mega_tambor_erro", "mega_tambor_on",
            "montadora_braco", "montadora_braco_on", "montadora_braco_erro", "auto_assembler_luz_on", "auto_assembler_luz_erro",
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
        register(e, ModBlockEntities.ENERGY_CUBE.get(), true, MovingRenderers::cube);
        register(e, ModBlockEntities.FLUID_TANK.get(), false, MovingRenderers::tank);
        register(e, ModBlockEntities.DATACENTER_UPS.get(), false, MovingRenderers::ups);
        register(e, ModBlockEntities.NETWORK_ROUTER.get(), true, MovingRenderers::router);
        register(e, ModBlockEntities.RACK_COOLER.get(), true, MovingRenderers::cooler);
        register(e, ModBlockEntities.INFINITE_NETWORK_CORE.get(), true, MovingRenderers::core);
        register(e, ModBlockEntities.DRONE_DOCK.get(), false, MovingRenderers::dock);
        register(e, ModBlockEntities.ITEM_DRUM.get(), true, MovingRenderers::drum);
    }

    private static boolean active(BlockEntity be) {
        BlockState s = be.getBlockState();
        if (s.hasProperty(DcMachineBlock.ACTIVE)) return s.getValue(DcMachineBlock.ACTIVE);
        return false;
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
            Vec3 d = pl.getEyePosition().subtract(c.x, c.y + 0.16, c.z);
            yaw = (float) Math.toDegrees(Math.atan2(-d.x, -d.z));                        // lente olha para -z (norte) no modelo
            pitch = (float) Mth.clamp(Math.toDegrees(Math.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z))), -20, 25);
        } else {                                                                     // ronda devagar
            yaw = Mth.sin(time * 0.012f + be.getBlockPos().getX()) * 70f;
            pitch = -8f;
        }
        float turn = Math.abs(Mth.wrapDegrees(yaw - look[0])) * 0.08f;
        hum(be, "security_camera.servo", Mth.clamp(turn / 2.5f, 0f, 1f), 0.25f);   // servo so quando gira
        look[0] += Mth.wrapDegrees(yaw - look[0]) * 0.08f;
        look[1] += (pitch - look[1]) * 0.08f;
        Fx.spin(pose, Axis.YP, look[0], 8, 8, 8);
        Fx.part(pose, buf, be.getBlockState(), "security_camera_garfo", light, overlay);
        Fx.spin(pose, Axis.XP, look[1], 8, 10.6f, 8.5f);                             // so o tubo sobe e desce, no eixo do garfo
        Fx.part(pose, buf, be.getBlockState(), "security_camera_cabeca", light, overlay);
        Fx.shine(pose, buf, be.getBlockState(), "security_camera_cabeca_on", overlay, 1f);
        // LED de gravacao piscando (1 s) com halo
        if (time % 20 < 12) {
            Fx.panel(pose, buf, 10.6f, 13f, 11.6f, 14f, 2.55f, 0xFF3030, 0.95f);
            Fx.glow(pose, buf, 11.1f / 16f, 13.5f / 16f, 2.4f / 16f, 0.08f, 0xFF3030, 0.9f);
        }
    }

    // ------------------------------------------------------------------ antena: prato varre o ceu
    private static void antenna(BlockEntity be, PoseStack pose, MultiBufferSource buf, int light, int overlay, float time) {
        boolean on = active(be);
        hum(be, "uplink_antenna.loop", on ? 1f : 0f, 0.3f);
        Fx.spin(pose, Axis.YP, Fx.ramp(be, on, 1.2f, time), 8, 0, 8);
        Fx.part(pose, buf, be.getBlockState(), "uplink_antenna_garfo", light, overlay);
        Fx.spin(pose, Axis.XP, 22f + (on ? 4f * Mth.sin(time * 0.02f) : 0f), 8, 15, 8.2f);           // mira o ceu, procurando o sinal
        Fx.part(pose, buf, be.getBlockState(), "uplink_antenna_prato", light, overlay);
        if (!on) return;
        float p = 0.75f + 0.25f * Mth.sin(time * 0.2f);
        Fx.shine(pose, buf, be.getBlockState(), "uplink_antenna_prato_on", overlay, p);
        Fx.glow(pose, buf, 0.5f, 17f / 16f, -3.4f / 16f, 0.2f, 0x8FE8FF, 0.6f * p);                  // ponta do alimentador
    }

    // ------------------------------------------------------------------ cubo: as faixas de luz sao a carga
    private static final int[] TIER = {0, 0x4FDC7C, 0x48C4FF, 0xFFCF48, 0xFF74CC};    // as mesmas cores de estoque_tek.NIVEL
    private static final float[] BAND_Y = {0, 6f, 5.35f, 4.85f}, BAND_H = {0, 4f, 2.2f, 1.5f};

    private static void cube(EnergyCubeBlockEntity be, PoseStack pose, MultiBufferSource buf, int light, int overlay, float time) {
        float f = be.capacity() == 0 ? 0 : (float) be.energy() / be.capacity();
        hum(be, "energy_cube.loop", f > 0.005f ? 0.25f + 0.75f * f : 0f, 0.25f);   // zumbido cresce com a carga
        int n = Mth.clamp(be.tier(), 1, 4);
        String id = "energy_cube_t" + n;
        BlockState st = be.getBlockState();
        float pulse = f > 0.98f ? 0.88f + 0.12f * Mth.sin(time * 0.15f) : 1f;
        if (f > 0.005f) Fx.part(pose, buf, st, id + "_topo", Fx.FULL, overlay, 0xFFFFFF, (0.55f + 0.45f * f) * pulse, RenderType.cutout());
        if (n < 4) {                                                                 // cada faixa enche de baixo para cima, uma depois da outra
            for (int i = 0; i < n; i++) {
                float level = Mth.clamp(f * n - i, 0f, 1f);
                if (level <= 0.01f) break;
                pose.pushPose();
                pose.translate(0, i * (BAND_H[n] + 0.9f) / 16f, 0);
                Fx.fill(pose, level, BAND_Y[n]);
                Fx.part(pose, buf, st, id + "_faixa", Fx.FULL, overlay, 0xFFFFFF, pulse, RenderType.cutout());
                pose.popPose();
            }
            return;
        }
        pose.pushPose();                                                             // quantico: a estrela gira e brilha com a carga
        pose.translate(0, 0.02f * Mth.sin(time * 0.06f), 0);
        Fx.spin(pose, Axis.YP, time * (0.6f + 2f * f) % 360f, 8, 0, 8);
        Fx.part(pose, buf, st, id + "_estrela", f > 0.005f ? Fx.FULL : light, overlay, 0xFFFFFF, f > 0.005f ? (0.5f + 0.5f * f) * pulse : 0.35f, RenderType.cutout());
        pose.popPose();
        if (f > 0.005f) Fx.glow(pose, buf, 0.5f, 0.5f, 0.5f, 0.5f, TIER[4], 0.45f * f * pulse);
        Fx.part(pose, buf, st, id + "_vidro", light, overlay, 0xFFFFFF, 1f, RenderType.translucent());
    }

    // ------------------------------------------------------------------ tambor: item, nivel e quantidade na frente
    private static void drum(com.modtek.core.logistics.ItemDrumBlockEntity be, PoseStack pose, MultiBufferSource buf, int light, int overlay, float time) {
        if (be.count() <= 0 || !Fx.near(be.getBlockPos(), 32)) return;
        boolean large = ((com.modtek.core.logistics.ItemDrumBlock) be.getBlockState().getBlock()).stacks > 64;
        float z = large ? -0.25f : 0.15f;                                            // plano do vidro, em px (estoque_tek.janela)
        int front = net.minecraft.client.renderer.LevelRenderer.getLightColor(be.getLevel(),
                be.getBlockPos().relative(be.getBlockState().getValue(BlockStateProperties.HORIZONTAL_FACING)));
        float f = Mth.clamp((float) be.count() / be.capacity(), 0f, 1f);
        Fx.panel(pose, buf, 5f, 6.3f, 11f, 6.9f, z - 0.03f, 0x5E637A, 0.35f);        // trilho da barra
        Fx.panel(pose, buf, 11f - 6f * f, 6.3f, 11f, 6.9f, z - 0.06f, 0xFFC93A, 0.95f);
        pose.pushPose();
        pose.translate(0.5f, 9.3f / 16f, (z - 0.12f) / 16f);
        pose.mulPose(Axis.YP.rotationDegrees(180));
        pose.scale(0.27f, 0.27f, 0.004f);                                            // achatado: parece um adesivo na janela
        Minecraft.getInstance().getItemRenderer().renderStatic(be.type(), net.minecraft.world.item.ItemDisplayContext.GUI, front, overlay, pose, buf, be.getLevel(), 0);
        pose.popPose();
        if (!Fx.near(be.getBlockPos(), 16)) return;
        var font = Minecraft.getInstance().font;
        String n = Integer.toString(be.count());
        pose.pushPose();
        pose.translate(0.5f, 6f / 16f, (z - 0.08f) / 16f);
        pose.mulPose(Axis.YP.rotationDegrees(180));
        pose.scale(0.0115f, -0.0115f, 0.0115f);
        font.drawInBatch(n, -font.width(n) / 2f + 0.5f, 0, 0xFFFFC060, false, pose.last().pose(), buf, net.minecraft.client.gui.Font.DisplayMode.NORMAL, 0, Fx.FULL);
        pose.popPose();
    }

    // ------------------------------------------------------------------ tanque: liquido de verdade
    private static void tank(FluidTankBlockEntity be, PoseStack pose, MultiBufferSource buf, int light, int overlay, float time) {
        var fs = be.tank().getFluid();
        if (!fs.isEmpty()) {
            float f = (float) fs.getAmount() / FluidTankBlockEntity.CAPACITY;
            Fx.fluidPrism(pose, buf, fs, 8f, 8f, 6.5f, 2.8f, 3.6f + 9f * f, light);       // a cinta de baixo cobre ate y 3,6
        }
        Fx.part(pose, buf, be.getBlockState(), "fluid_tank_vidro", light, overlay, 0xFFFFFF, 1f, RenderType.translucent());
    }

    // ------------------------------------------------------------------ UPS: carga e luzes
    private static void ups(DatacenterUpsBlockEntity be, PoseStack pose, MultiBufferSource buf, int light, int overlay, float time) {
        float f = be.pct() / 100f;
        hum(be, "datacenter_ups.loop", f > 0 ? 1f : 0f, 0.22f);
        int c = f > 0.5f ? 0x6CF08C : f > 0.2f ? 0xFFC040 : 0xFF4A3A;
        int lit = Mth.ceil(f * 6 - 0.02f);                                           // seis aneis: sobem juntos nas duas baterias
        float blink = f < 0.2f && time % 20 < 10 ? 0.3f : 1f;
        for (int i = 0; i < lit; i++) {
            pose.pushPose();
            pose.translate(i % 2 == 0 ? 7.6f / 16f : 0f, i / 2 * 2.3f / 16f, 0f);
            Fx.part(pose, buf, be.getBlockState(), "datacenter_ups_anel", Fx.FULL, overlay, c, blink, RenderType.cutout());
            pose.popPose();
        }
        if (f > 0.005f) {                                                            // mostrador da frente e a luz da ponte
            Fx.panel(pose, buf, 7.45f, 3.95f, 8.55f, 3.95f + 3.7f * f, 0.55f, c, 0.95f * blink);
            Fx.panel(pose, buf, 7.4f, 16f, 8.6f, 17f, 3.55f, c, 0.95f * blink);
        }
    }

    // ------------------------------------------------------------------ roteador: LEDs de trafego
    private static final float[][] ROUTER_LEDS = new float[8][];                     // duas luzes em cima de cada porta (rede_tek.roteador)

    static {
        for (int i = 0; i < 4; i++) {
            float x = 1.8f + 3.2f * i;
            ROUTER_LEDS[i] = new float[]{x + 0.4f, 6.6f, x + 1.2f, 7.3f};
            ROUTER_LEDS[i + 4] = new float[]{x + 1.6f, 6.6f, x + 2.4f, 7.3f};
        }
    }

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
                col = i == 6 ? 0xFF5A3A : i < 4 ? 0xCFF6FF : 0x6CF08C;                 // a porta sem cabo fica vermelha
                a = blink ? 0.95f : 0.2f;
            }
            Fx.panel(pose, buf, r[0], r[1], r[2], r[3], 1.05f, col, a);
        }
    }

    // ------------------------------------------------------------------ resfriamento: ventoinha e brilho frio
    private static void cooler(BlockEntity be, PoseStack pose, MultiBufferSource buf, int light, int overlay, float time) {
        boolean on = active(be);
        hum(be, "rack_cooler.loop", on ? 1f : 0f, 0.3f);
        pose.pushPose();
        Fx.spin(pose, Axis.ZP, Fx.ramp(be, on, 25f, time), 8, 8.2f, 0);
        Fx.part(pose, buf, be.getBlockState(), "rack_cooler_pas", light, overlay);
        pose.popPose();
        if (on) Fx.glow(pose, buf, 0.5f, 17f / 16f, 5.8f / 16f, 0.3f, 0x7FD8FF, 0.3f + 0.1f * Mth.sin(time * 0.2f));   // faixa fria do tambor
    }

    // ------------------------------------------------------------------ nucleo infinito: cristal pulsando com orbitas
    private static void core(BlockEntity be, PoseStack pose, MultiBufferSource buf, int light, int overlay, float time) {
        hum(be, "infinite_network_core.loop", 1f, 0.4f);
        float p = 0.6f + 0.4f * Mth.sin(time * 0.08f);
        BlockState st = be.getBlockState();
        pose.pushPose();
        Fx.spin(pose, Axis.YP, time * 1.5f % 360f, 8, 0, 8);
        Fx.part(pose, buf, st, "infinite_network_core_sol", Fx.FULL, overlay, 0xFFFFFF, 0.85f + 0.15f * p, RenderType.cutout());
        pose.popPose();
        pose.pushPose();                                                             // aro de fora: gira no proprio eixo
        Fx.spin(pose, Axis.ZP, -time % 360f, 8, 17, 8);
        Fx.part(pose, buf, st, "infinite_network_core_aro", light, overlay);
        Fx.part(pose, buf, st, "infinite_network_core_fio", Fx.FULL, overlay, 0xFFFFFF, 0.7f + 0.3f * p, RenderType.cutout());
        pose.popPose();
        pose.pushPose();                                                             // aro de dentro: tomba como giroscopio, sem encostar no de fora
        Fx.spin(pose, Axis.XP, time * 2f % 360f, 8, 17, 8);
        Fx.part(pose, buf, st, "infinite_network_core_giro", light, overlay);
        pose.popPose();
        Fx.glow(pose, buf, 0.5f, 17f / 16f, 0.5f, 0.6f, 0x7FE0FF, 0.4f * p);
        for (int k = 0; k < 4; k++) {                                                // pontas das garras
            if ((time + k * 5) % 20 < 6) Fx.glow(pose, buf, (k % 2 == 0 ? 2.9f : 13.1f) / 16f, 11.6f / 16f, (k < 2 ? 2.9f : 13.1f) / 16f, 0.12f, 0x9FE8FF, 0.9f);
        }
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
        if (be instanceof com.modtek.core.machine.UtilityMachine m)
            com.modtek.core.machine.client.MachineRenderers.shine(m, pose, buf, be.getBlockState(), time, overlay, "drone_dock_luz");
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
