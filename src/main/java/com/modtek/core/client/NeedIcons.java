package com.modtek.core.client;

import com.modtek.ModTek;
import com.modtek.core.ModClientConfig;
import com.modtek.core.ModItems;
import com.modtek.core.machine.UtilityMachine;
import com.modtek.machines.furnace.InductionFurnaceBlockEntity;
import com.modtek.machines.shaping.ShapingKind;
import com.modtek.machines.shaping.ShapingMachineBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;

/** Maquina parada pede o que falta: o icone flutua em cima dela (raio = energia, molde, ferramenta, bau = saida cheia). */
@OnlyIn(Dist.CLIENT)
@Mod.EventBusSubscriber(modid = ModTek.MOD_ID, value = Dist.CLIENT)
public final class NeedIcons {
    private static final int RANGE = 10, MOST = 24;
    private static final String[] BOLT = {"...##", "..##.", ".##..", "#####", "..##.", ".##..", "##..."};

    /** item vazio = raio. */
    private record Icon(Vec3 at, ItemStack item) {}

    private static List<Icon> icons = List.of();

    private NeedIcons() {}

    /** O que falta nesta maquina: null = nada; pilha vazia = energia. */
    @Nullable
    public static ItemStack need(BlockEntity be) {
        if (be instanceof InductionFurnaceBlockEntity f) return switch (f.clientStatus()) {
            case InductionFurnaceBlockEntity.NO_POWER -> ItemStack.EMPTY;
            case InductionFurnaceBlockEntity.NO_MOLD -> new ItemStack(ModItems.INGOT_MOLD.get());
            case InductionFurnaceBlockEntity.OUTPUT_FULL -> new ItemStack(Items.CHEST);
            default -> null;
        };
        if (be instanceof ShapingMachineBlockEntity m) return switch (m.status()) {
            case ShapingMachineBlockEntity.NO_POWER -> ItemStack.EMPTY;
            case ShapingMachineBlockEntity.NO_TOOL -> new ItemStack(m.kind() == ShapingKind.LATHE ? ModItems.LATHE_BIT_STEEL.get() : m.kind() == ShapingKind.ARC ? ModItems.ELECTRODE_GRAPHITE.get() : ModItems.RESONATOR_CRYSTAL.get());
            case ShapingMachineBlockEntity.WEAK_TOOL -> new ItemStack(m.kind() == ShapingKind.LATHE ? ModItems.LATHE_BIT_CARBIDE.get() : m.kind() == ShapingKind.ARC ? ModItems.ELECTRODE_TUNGSTEN.get() : ModItems.RESONATOR_CRYSTAL.get());
            case ShapingMachineBlockEntity.OUTPUT_FULL -> new ItemStack(Items.CHEST);
            default -> null;
        };
        if (be instanceof UtilityMachine u) return switch (u.status()) {
            case NO_POWER -> ItemStack.EMPTY;
            case FULL -> new ItemStack(Items.CHEST);
            case MISSING, NO_INPUT -> u.needed() == Items.AIR ? null : new ItemStack(u.needed());
            default -> null;
        };
        return null;
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        Minecraft mc = Minecraft.getInstance();
        if (e.phase != TickEvent.Phase.END) return;
        if (mc.level == null || mc.player == null || !ModClientConfig.NEED_ICONS.get()) {
            icons = List.of();
            return;
        }
        if (mc.player.tickCount % 10 != 0) return;
        List<Icon> now = new ArrayList<>();
        BlockPos p = mc.player.blockPosition();
        for (int cx = SectionPos.blockToSectionCoord(p.getX() - RANGE); cx <= SectionPos.blockToSectionCoord(p.getX() + RANGE); cx++)
            for (int cz = SectionPos.blockToSectionCoord(p.getZ() - RANGE); cz <= SectionPos.blockToSectionCoord(p.getZ() + RANGE); cz++) {
                if (!mc.level.hasChunk(cx, cz)) continue;
                for (BlockEntity be : mc.level.getChunk(cx, cz).getBlockEntities().values()) {
                    if (now.size() >= MOST) break;
                    if (be.getBlockPos().distSqr(p) > RANGE * RANGE) continue;
                    ItemStack s = need(be);
                    if (s == null) continue;
                    VoxelShape shape = be.getBlockState().getShape(mc.level, be.getBlockPos());
                    double top = shape.isEmpty() ? 1 : Math.max(1, shape.bounds().maxY);
                    now.add(new Icon(Vec3.atBottomCenterOf(be.getBlockPos()).add(0, top + .5, 0), s));
                }
            }
        icons = now;
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent e) {
        Minecraft mc = Minecraft.getInstance();
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES || icons.isEmpty() || mc.level == null || mc.options.hideGui) return;
        PoseStack pose = e.getPoseStack();
        MultiBufferSource.BufferSource buf = mc.renderBuffers().bufferSource();
        Vec3 eye = e.getCamera().getPosition();
        float t = mc.level.getGameTime() % 100_000 + e.getPartialTick();
        for (Icon i : icons) {
            pose.pushPose();
            pose.translate(i.at.x - eye.x, i.at.y - eye.y + Mth.sin(t * .1f + (float) i.at.x) * .05, i.at.z - eye.z);
            pose.mulPose(e.getCamera().rotation());
            pose.mulPose(Axis.YP.rotationDegrees(180));                               // agora +z olha para quem ve
            VertexConsumer v = buf.getBuffer(RenderType.debugQuads());
            Matrix4f m = pose.last().pose();
            quad(v, m, -.25f, -.25f, .25f, .25f, -.03f, 255, 159, 28, 230);
            quad(v, m, -.225f, -.225f, .225f, .225f, -.02f, 30, 24, 20, 235);
            if (i.item.isEmpty()) {
                int glow = 170 + Math.round(40 * Mth.sin(t * .25f));
                float px = .05f;
                for (int r = 0; r < BOLT.length; r++) for (int c = 0; c < 5; c++) if (BOLT[r].charAt(c) == '#') {
                    float x = (c - 2.5f) * px, y = (3.5f - r) * px;
                    quad(v, m, x, y - px, x + px, y, 0f, 255, glow, 40, 255);
                }
            } else {
                pose.scale(.36f, .36f, .02f);
                mc.getItemRenderer().renderStatic(i.item, ItemDisplayContext.GUI, 0xF000F0, OverlayTexture.NO_OVERLAY, pose, buf, mc.level, 0);
            }
            pose.popPose();
        }
        buf.endBatch();
    }

    private static void quad(VertexConsumer v, Matrix4f m, float x0, float y0, float x1, float y1, float z, int r, int g, int b, int a) {
        v.vertex(m, x0, y0, z).color(r, g, b, a).endVertex();
        v.vertex(m, x1, y0, z).color(r, g, b, a).endVertex();
        v.vertex(m, x1, y1, z).color(r, g, b, a).endVertex();
        v.vertex(m, x0, y1, z).color(r, g, b, a).endVertex();
    }
}
