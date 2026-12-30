package com.modtek.surgery.client;

import com.modtek.ModTek;
import com.modtek.core.ModNetwork;
import com.modtek.surgery.ImplantType;
import com.modtek.surgery.PlayerImplants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Overlay HUD do implante Visor Optico: sincroniza FE/temp reais do servidor a cada 5 ticks. */
@OnlyIn(Dist.CLIENT)
@Mod.EventBusSubscriber(modid = ModTek.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class OpticHudOverlay {
    private static BlockPos probedPos;
    private static String probedLine1 = "";
    private static String probedLine2 = "";
    private static long lastProbeTick;

    private OpticHudOverlay() {}

    public static void updateProbe(BlockPos pos, String l1, String l2) {
        probedPos = pos;
        probedLine1 = l1 != null ? l1 : "";
        probedLine2 = l2 != null ? l2 : "";
    }

    @SubscribeEvent
    public static void onRenderOverlay(RenderGuiOverlayEvent.Post event) {
        if (event.getOverlay() != VanillaGuiOverlay.CROSSHAIR.type()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.screen != null) return;
        if (!PlayerImplants.isEnabled(mc.player, ImplantType.OPTIC_HUD)) return;
        if (!(mc.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) return;

        BlockPos pos = hit.getBlockPos();
        boolean isModTek = mc.level.getBlockState(pos).getBlock().getDescriptionId().startsWith("block.modtek.");
        if (!isModTek && mc.level.getBlockEntity(pos) == null) return;

        long tick = mc.level.getGameTime();
        if (probedPos == null || !probedPos.equals(pos) || tick - lastProbeTick >= 5) {
            lastProbeTick = tick;
            ModNetwork.CHANNEL.sendToServer(new ModNetwork.ProbeBlockPacket(pos, hit.getDirection()));
        }

        String name = mc.level.getBlockState(pos).getBlock().getName().getString();
        String l1 = (probedPos != null && probedPos.equals(pos)) ? probedLine1 : "";
        String l2 = (probedPos != null && probedPos.equals(pos)) ? probedLine2 : "";
        if (!isModTek && l1.isEmpty() && l2.isEmpty()) return;

        GuiGraphics g = event.getGuiGraphics();
        int sw = mc.getWindow().getGuiScaledWidth();
        int w = mc.font.width(name);
        if (!l1.isEmpty()) w = Math.max(w, mc.font.width(l1));
        if (!l2.isEmpty()) w = Math.max(w, mc.font.width(l2));
        int boxW = w + 16;
        int lines = 1 + (l1.isEmpty() ? 0 : 1) + (l2.isEmpty() ? 0 : 1);
        int boxH = 8 + lines * 10;
        int x = (sw - boxW) / 2;
        int y = 8;
        g.fill(x, y, x + boxW, y + boxH, 0xCC0C1A22);
        g.fill(x, y, x + boxW, y + 1, 0xFF35D6F0);
        g.fill(x, y + boxH - 1, x + boxW, y + boxH, 0xFF35D6F0);
        int cy = y + 5;
        g.drawString(mc.font, name, x + 8, cy, 0xFFEAF6FF, false);
        if (!l1.isEmpty()) {
            cy += 10;
            g.drawString(mc.font, l1, x + 8, cy, 0xFF5CE6B0, false);
        }
        if (!l2.isEmpty()) {
            cy += 10;
            g.drawString(mc.font, l2, x + 8, cy, 0xFFFFC15E, false);
        }
    }
}
