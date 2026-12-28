package com.modtek.surgery.client;

import com.modtek.ModTek;
import com.modtek.surgery.RobotBody;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Corpo robotico do lado do jogador: pulo alto e a bateria no lugar da fome e do ar. */
@Mod.EventBusSubscriber(modid = ModTek.MOD_ID, value = Dist.CLIENT)
public final class RobotBodyClient {
    /** Carga em %, enviada pelo servidor uma vez por segundo. */
    public static int battery = 100;

    /** Carga dos outros jogadores a vista, pelo numero da entidade: a falha dos olhos e as faiscas aparecem para todos. */
    static final java.util.Map<Integer, Integer> OTHERS = new java.util.HashMap<>();

    private RobotBodyClient() {}

    public static void receive(int id, int pct, int fe, int shield, int shieldMax) {
        RigHud.receive(id, fe, shield, shieldMax);
        var me = Minecraft.getInstance().player;
        if (me != null && me.getId() == id) battery = pct;
        else OTHERS.put(id, pct);
    }

    private static boolean robot() {
        Minecraft mc = Minecraft.getInstance();
        return mc.player != null && PlayerBodyClientCache.isSynthetic(mc.player.getUUID());
    }

    @SubscribeEvent
    public static void onJump(LivingEvent.LivingJumpEvent e) {
        if (e.getEntity() == Minecraft.getInstance().player && robot() && battery > 0)
            e.getEntity().setDeltaMovement(e.getEntity().getDeltaMovement().add(0, RobotBody.JUMP_BOOST + .05 * com.modtek.surgery.Rig.of(e.getEntity()).active(com.modtek.surgery.Rig.Module.LEGS), 0));
    }

    @SubscribeEvent
    public static void onOverlay(RenderGuiOverlayEvent.Pre e) {
        boolean food = e.getOverlay().id().equals(VanillaGuiOverlay.FOOD_LEVEL.id());
        if (!food && !e.getOverlay().id().equals(VanillaGuiOverlay.AIR_LEVEL.id()) || !robot()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.gameMode == null || !mc.gameMode.canHurtPlayer()) return;
        e.setCanceled(true);
        if (!food || mc.options.hideGui || !(mc.gui instanceof ForgeGui gui)) return;
        GuiGraphics g = e.getGuiGraphics();
        int w = 81, x = e.getWindow().getGuiScaledWidth() / 2 + 10, y = e.getWindow().getGuiScaledHeight() - gui.rightHeight;
        gui.rightHeight += 10;
        boolean blink = battery <= 15 && mc.player.tickCount / 10 % 2 == 0;
        int color = battery <= 15 ? (blink ? 0xFFFF5A4A : 0xFF7A2A24) : battery <= 40 ? 0xFFFFB347 : com.modtek.surgery.Rig.of(mc.player).core() == 0 ? 0xFF35D6F0 : 0xFF000000 | com.modtek.surgery.Rig.of(mc.player).power().color;
        g.fill(x, y, x + w - 2, y + 8, 0xFF0B1016);
        g.fill(x + w - 2, y + 2, x + w, y + 6, 0xFF3E4858);                                   // polo da pilha
        g.fill(x + 1, y + 1, x + w - 3, y + 7, 0xFF1B232D);
        for (int i = 0; i < 10; i++) {
            if (battery * 10 <= i * 100) break;
            int sx = x + 2 + i * 7 + i / 2;
            g.fill(sx, y + 2, sx + 6, y + 6, color);
            g.fill(sx, y + 2, sx + 6, y + 3, 0x55FFFFFF);
        }
    }
}
