package com.modtek.datacenter.client;

import java.util.ArrayList;
import java.util.List;

import com.modtek.ModTek;
import com.modtek.core.client.PartialModels;
import com.modtek.datacenter.HardwarePart;
import com.modtek.datacenter.PcCaseBlock;
import com.modtek.datacenter.PcCaseBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/**
 * Interior do Gabinete: cada peca instalada e um modelo 3D proprio (tools/pc/gerar_pc.py), ja na posicao certa de
 * um PC de verdade - placa-mae na parede, CPU no soquete, cooler torre por cima, RAMs em pe nos slots (o 2o pente
 * 1,5 px para tras), GPU no slot PCIe, disco na baia da frente e fonte no piso de tras. O visual muda por tier.
 * Ligado: fitas de LED ciano no teto e no piso.
 */
@OnlyIn(Dist.CLIENT)
public class PcCaseRenderer implements BlockEntityRenderer<PcCaseBlockEntity> {
    public static final String[] CASES = {"pc_case_standard", "pc_case_panoramic"};
    public static final String[] GROUPS;

    static {
        List<String> g = new ArrayList<>(List.of("mb", "cooler", "psu", "psu_cables", "cpu_t1", "cpu_t2"));
        for (int t = 1; t <= 5; t++) g.add("ram_t" + t);
        for (int t = 1; t <= 6; t++) g.add("gpu_t" + t);
        for (int t = 1; t <= 5; t++) g.add("drive_t" + t);
        GROUPS = g.toArray(String[]::new);
    }

    /** Todos os modelos parciais (registrados em ModelEvent.RegisterAdditional). */
    public static List<ResourceLocation> allModels() {
        List<ResourceLocation> out = new ArrayList<>();
        for (String c : CASES) for (String g : GROUPS) out.add(model(c, g));
        return out;
    }

    private static ResourceLocation model(String caseName, String group) {
        return new ResourceLocation(ModTek.MOD_ID, "block/" + caseName + "_" + group);
    }

    public PcCaseRenderer(BlockEntityRendererProvider.Context ctx) {
    }

    private static String group(HardwarePart p) {
        return switch (p.type) {
            case MOTHERBOARD -> "mb";
            case CPU_COOLER -> "cooler";
            case PSU -> "psu";
            case CPU -> "cpu_t" + Mth.clamp(p.tier, 1, 2);
            case RAM -> "ram_t" + Mth.clamp(p.tier, 1, 5);
            case GPU -> "gpu_t" + Mth.clamp(p.tier, 1, 6);
            case DRIVE -> "drive_t" + Mth.clamp(p.tier, 1, 5);
            default -> null;
        };
    }

    @Override
    public void render(PcCaseBlockEntity be, float pt, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        com.modtek.core.client.Fx.connectors(be, pose, buffers, light, overlay);   // flange onde ha cabo/tubo encostado
        BlockState state = be.getBlockState();
        if (!(state.getBlock() instanceof PcCaseBlock) || be.getLevel() == null) return;
        String caseName = BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
        boolean on = state.getValue(PcCaseBlock.POWERED);
        com.modtek.core.client.MovingRenderers.hum(be, "pc_case.loop", on ? 1f : 0f, 0.22f);
        int inner = on ? LightTexture.pack(Math.max(LightTexture.block(light), 11), LightTexture.sky(light)) : light;
        VertexConsumer solid = buffers.getBuffer(RenderType.cutout());
        pose.pushPose();
        PartialModels.faceLikeBlockstate(pose, state.getValue(PcCaseBlock.FACING));
        for (int i = 0; i < PcCaseBlockEntity.SLOTS; i++) {
            HardwarePart p = be.part(i);
            String g = p == null ? null : group(p);
            if (g == null) continue;
            boolean secondRam = i == PcCaseBlockEntity.SLOT_RAM + 1;
            if (secondRam) {
                pose.pushPose();
                pose.translate(0, 0, 1.5f / 16f);
            }
            PartialModels.draw(pose, solid, state, model(caseName, g), inner, overlay);
            if (g.equals("psu")) PartialModels.draw(pose, solid, state, model(caseName, "psu_cables"), inner, overlay);
            if (secondRam) pose.popPose();
        }
        if (on) {
            long t = be.getLevel().getGameTime();
            float pulse = 0.7f + 0.3f * Mth.sin((t + pt) * 0.1f);
            VertexConsumer vc = buffers.getBuffer(RenderType.lightning());
            HardwareRender.glow(vc, pose.last().pose(), 0.08f, 0.9f, 0.12f, 0.88f, 0.92f, 0.16f, 0x35D6F0, Math.round(150 * pulse));
            HardwareRender.glow(vc, pose.last().pose(), 0.08f, 0.1f, 0.12f, 0.88f, 0.12f, 0.16f, 0x35D6F0, Math.round(150 * pulse));
        }
        pose.popPose();
    }
}
