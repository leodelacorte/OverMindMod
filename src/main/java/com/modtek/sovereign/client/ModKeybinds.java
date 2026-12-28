package com.modtek.sovereign.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.modtek.ModTek;
import com.modtek.sovereign.client.screen.ActionWheelScreen;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.settings.KeyConflictContext;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

import java.util.EnumMap;
import java.util.Map;

/**
 * Teclas do mod. So quatro vem definidas, todas livres no jogo base: [V] armas (toque monta ou guarda, segurar abre a
 * roda), [G] roda de acoes, [O] sobrecarga e [Y] marcar alvo (as duas de combate). As outras acoes ficam na roda e
 * aparecem nos Controles sem tecla, para quem quiser um atalho direto.
 */
public final class ModKeybinds {
    public static final String CATEGORY = "key.categories." + ModTek.MOD_ID;

    public static final KeyMapping WEAPON_WHEEL = key("weapon_wheel", GLFW.GLFW_KEY_V);
    public static final KeyMapping ACTION_WHEEL = key("action_wheel", GLFW.GLFW_KEY_G);
    public static final KeyMapping BODY_PANEL = key("body_panel", GLFW.GLFW_KEY_N);
    public static final KeyMapping BODY_ACCEPT = key("body_accept", GLFW.GLFW_KEY_J);
    public static final KeyMapping MODULE = key("body_module", GLFW.GLFW_KEY_R);
    public static final KeyMapping GOAL = key("goal", GLFW.GLFW_KEY_K);
    public static final KeyMapping BODY_FORM = key("body_form", GLFW.GLFW_KEY_U);
    private static final Map<ArmorAction, KeyMapping> DIRECT = new EnumMap<>(Map.of(
            ArmorAction.OVERLOAD, key("overload", GLFW.GLFW_KEY_O),
            ArmorAction.MARK, key("mark", GLFW.GLFW_KEY_Y),
            ArmorAction.MASK, key("toggle_mask", GLFW.GLFW_KEY_UNKNOWN),
            ArmorAction.CAPE, key("toggle_cape", GLFW.GLFW_KEY_UNKNOWN),
            ArmorAction.ARMOR, key("toggle_armor", GLFW.GLFW_KEY_UNKNOWN),
            ArmorAction.CAMERA, key("toggle_camera_bank", GLFW.GLFW_KEY_UNKNOWN),
            ArmorAction.REPAIR, key("field_repair", GLFW.GLFW_KEY_UNKNOWN),
            ArmorAction.COLLECT, key("collect", GLFW.GLFW_KEY_UNKNOWN)));

    private ModKeybinds() {}

    private static KeyMapping key(String name, int code) {
        return new KeyMapping("key." + ModTek.MOD_ID + "." + name, KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, code, CATEGORY);
    }

    @Mod.EventBusSubscriber(modid = ModTek.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class ModBusEvents {
        @SubscribeEvent
        public static void registerKeys(RegisterKeyMappingsEvent event) {
            event.register(WEAPON_WHEEL);
            event.register(ACTION_WHEEL);
            event.register(BODY_PANEL);
            event.register(MODULE);
            event.register(BODY_ACCEPT);
            event.register(BODY_FORM);
            event.register(GOAL);
            DIRECT.values().forEach(event::register);
        }
    }

    @Mod.EventBusSubscriber(modid = ModTek.MOD_ID, value = Dist.CLIENT)
    public static final class ForgeBusEvents {
        @SubscribeEvent
        public static void onClientTick(TickEvent.ClientTickEvent event) {
            if (event.phase != TickEvent.Phase.END) return;
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null || mc.screen != null) return;
            DIRECT.forEach((action, key) -> {
                while (key.consumeClick()) action.run();
            });
            while (GOAL.consumeClick()) com.modtek.core.diary.client.DiaryHud.toggle();
            while (BODY_FORM.consumeClick()) if (com.modtek.surgery.client.PlayerBodyClientCache.isSynthetic(mc.player.getUUID()) && !mc.player.isSpectator()) com.modtek.surgery.client.BodyAiScreen.send("form", "");
            while (BODY_PANEL.consumeClick()) if (com.modtek.surgery.client.PlayerBodyClientCache.isSynthetic(mc.player.getUUID()) && !mc.player.isSpectator())
                com.modtek.surgery.client.BodyAiScreen.send("open", "");
            while (BODY_ACCEPT.consumeClick()) if (com.modtek.surgery.client.PlayerBodyClientCache.isSynthetic(mc.player.getUUID()) && !mc.player.isSpectator()) com.modtek.surgery.client.BodyAiScreen.send("accept", "");
            boolean wheel = false;
            while (ACTION_WHEEL.consumeClick()) wheel = true;
            if (wheel) mc.setScreen(new ActionWheelScreen(ACTION_WHEEL.getKey()));
        }
    }
}
