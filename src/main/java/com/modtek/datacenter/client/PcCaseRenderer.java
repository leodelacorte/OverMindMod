package com.modtek.datacenter.client;

import java.util.ArrayList;
import java.util.List;

import com.modtek.ModTek;
import com.modtek.core.client.Fx;
import com.modtek.core.client.MovingRenderers;
import com.modtek.core.client.PartialModels;
import com.modtek.datacenter.HardwarePart;
import com.modtek.datacenter.PcCaseBlock;
import com.modtek.datacenter.PcCaseBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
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
 * Interior do Gabinete (tools/fabrica/pc_tek.py): so as pecas instaladas, cada uma no seu lugar atras do vidro. A cor da luz e o
 * tier. Ligado: as luzes acendem e giram a ventoinha do gabinete e a do cooler. O 2o pente de RAM usa o mesmo modelo, RAM_STEP para tras.
 */
@OnlyIn(Dist.CLIENT)
public class PcCaseRenderer implements BlockEntityRenderer<PcCaseBlockEntity> {
    private static final String[] CASES = {"pc_case_standard", "pc_case_panoramic"};
    private static final float RAM_STEP = 2f / 16f;                                   // RAM_PASSO de pc_tek.py

    /** Todos os modelos parciais (registrados em ModelEvent.RegisterAdditional). */
    public static List<ResourceLocation> allModels() {
        List<String> n = new ArrayList<>(List.of("pc_peca_mb", "pc_peca_mb_luz", "pc_peca_cooler", "pc_peca_cooler_pas", "pc_peca_psu", "pc_peca_psu_cables",
                "pc_peca_cpu_t1", "pc_peca_cpu_t2", "pc_peca_cpu_t2_luz"));
        for (String c : CASES) n.addAll(List.of(c + "_pas", c + "_vidro"));
        for (String g : new String[]{"ram", "gpu", "drive"})
            for (int t = 1; t <= (g.equals("gpu") ? 6 : 5); t++) n.addAll(List.of("pc_peca_" + g + "_t" + t, "pc_peca_" + g + "_t" + t + "_luz"));
        List<ResourceLocation> out = new ArrayList<>();
        for (String s : n) out.add(new ResourceLocation(ModTek.MOD_ID, "block/" + s));
        return out;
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
    public void render(PcCaseBlockEntity be, float pt, PoseStack pose, MultiBufferSource buf, int light, int overlay) {
        Fx.connectors(be, pose, buf, light, overlay);                                  // flange onde ha cabo/tubo encostado
        BlockState st = be.getBlockState();
        if (!(st.getBlock() instanceof PcCaseBlock) || be.getLevel() == null) return;
        String name = BuiltInRegistries.BLOCK.getKey(st.getBlock()).getPath();
        boolean on = st.getValue(PcCaseBlock.POWERED);
        MovingRenderers.hum(be, "pc_case.loop", on ? 1f : 0f, 0.22f);
        float time = be.getLevel().getGameTime() + pt, spin = Fx.ramp(be, on, 24f, time), pulse = 0.88f + 0.12f * Mth.sin(time * 0.1f);
        int inner = on ? LightTexture.pack(Math.max(LightTexture.block(light), 11), LightTexture.sky(light)) : light;
        pose.pushPose();
        PartialModels.faceLikeBlockstate(pose, st.getValue(PcCaseBlock.FACING));
        for (int i = 0; i < PcCaseBlockEntity.SLOTS; i++) {
            HardwarePart p = be.part(i);
            String g = p == null ? null : group(p);
            if (g == null) continue;
            pose.pushPose();
            if (i == PcCaseBlockEntity.SLOT_RAM + 1) pose.translate(0, 0, RAM_STEP);
            Fx.part(pose, buf, st, "pc_peca_" + g, inner, overlay);
            boolean glows = p.type == HardwarePart.Type.MOTHERBOARD || p.type == HardwarePart.Type.RAM || p.type == HardwarePart.Type.GPU
                    || p.type == HardwarePart.Type.DRIVE || g.equals("cpu_t2");
            if (on && glows) Fx.shine(pose, buf, st, "pc_peca_" + g + "_luz", overlay, pulse);
            if (g.equals("psu")) Fx.part(pose, buf, st, "pc_peca_psu_cables", inner, overlay);
            if (g.equals("cooler")) {
                Fx.spin(pose, Axis.XP, spin, 8, 11.3f, 10.3f);
                Fx.part(pose, buf, st, "pc_peca_cooler_pas", inner, overlay);
            }
            pose.popPose();
        }
        pose.pushPose();                                                             // a ventoinha grande: na frente do classico, no teto do panoramico
        if (name.equals("pc_case_panoramic")) Fx.spin(pose, Axis.YP, spin, 8, 0, 8);
        else Fx.spin(pose, Axis.ZP, spin, 8, 8.3f, 8);
        Fx.part(pose, buf, st, name + "_pas", light, overlay);
        pose.popPose();
        Fx.part(pose, buf, st, name + "_vidro", light, overlay, 0xFFFFFF, 1f, RenderType.translucent());
        pose.popPose();
    }
}
