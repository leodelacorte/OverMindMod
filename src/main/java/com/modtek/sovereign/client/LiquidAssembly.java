package com.modtek.sovereign.client;

import com.modtek.ModTek;
import com.modtek.sovereign.item.SovereignArmorItem;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Arrays;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Controla a montagem em metal líquido: cada peça do Soberano que acaba de ser vestida escorre
 * a partir do seu ponto de origem e depois solidifica. A tecla M recolhe e remonta o capacete,
 * a tecla N recolhe a capa para dentro da armadura
 * e a tecla B esconde a armadura inteira.
 */
@Mod.EventBusSubscriber(modid = ModTek.MOD_ID, value = Dist.CLIENT)
public final class LiquidAssembly {
    /** Duração da montagem em ticks. */
    public static final int DURATION = 50;
    /** Duração da retração da capa em ticks. */
    public static final int CAPE_DURATION = 32;
    private static final EquipmentSlot[] SLOTS = {
            EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

    private static final Map<Player, State> STATES = new WeakHashMap<>();

    private static final class State {
        final boolean[] wearing = new boolean[4];
        /** Estágio de montagem por peça: 0 = recolhida, DURATION = pronta. */
        final int[] age = new int[4];
        final int[] previous = new int[4];
        /** Capa: 0 = dentro da armadura, CAPE_DURATION = aberta. */
        int cape;
        int capePrevious;
        /** Injeção do peitoral no último tick: quando muda, a armadura se reconfigura. */
        String injection = "";
    }

    private LiquidAssembly() {
    }

    /** 0 = ainda não surgiu, 1 = totalmente sólida. */
    public static float progress(Player player, EquipmentSlot slot, float partialTick) {
        State state = STATES.get(player);
        int index = index(slot);
        if (state == null || index < 0) {
            return 1.0F;
        }
        if (!state.wearing[index]) {
            // Peça vestida neste instante e ainda não registrada pelo tick
            return 0.0F;
        }
        return Mth.clamp(Mth.lerp(partialTick, state.previous[index], state.age[index]) / DURATION, 0.0F, 1.0F);
    }

    /** 0 = capa dentro da armadura, 1 = totalmente aberta. */
    public static float capeDeploy(Player player, float partialTick) {
        State state = STATES.get(player);
        if (state == null || !state.wearing[1]) {
            return capeRetracted(com.modtek.surgery.BodyArmor.part(player, EquipmentSlot.CHEST)) ? 0.0F : 1.0F;
        }
        return Mth.clamp(Mth.lerp(partialTick, state.capePrevious, state.cape) / CAPE_DURATION, 0.0F, 1.0F);
    }

    private static boolean capeRetracted(ItemStack chest) {
        return chest.hasTag() && chest.getTag().getBoolean(SovereignArmorItem.TAG_CAPE_RETRACTED);
    }

    private static int index(EquipmentSlot slot) {
        for (int i = 0; i < SLOTS.length; i++) {
            if (SLOTS[i] == slot) {
                return i;
            }
        }
        return -1;
    }

    /** Com o inventário aberto a montagem do próprio jogador espera, para ser vista no mundo. */
    private static boolean waiting(Player player) {
        return player.isLocalPlayer() && Minecraft.getInstance().screen != null;
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (event.phase != TickEvent.Phase.END || mc.isPaused()) {
            return;
        }
        if (mc.level == null) {
            STATES.clear();
            return;
        }
        for (Player player : mc.level.players()) {
            State state = STATES.get(player);
            boolean firstSight = state == null;
            if (firstSight) {
                state = new State();
                Arrays.fill(state.age, DURATION);
                Arrays.fill(state.previous, DURATION);
                STATES.put(player, state);
            }
            boolean started = false;
            ItemStack chest = com.modtek.surgery.BodyArmor.part(player, EquipmentSlot.CHEST);
            boolean hasChest = chest.getItem() instanceof SovereignArmorItem;
            int capeTarget = hasChest && capeRetracted(chest) ? 0 : CAPE_DURATION;
            state.capePrevious = state.cape;
            if (firstSight || !hasChest || !state.wearing[1]) {
                state.cape = state.capePrevious = capeTarget;
            } else if (state.cape != capeTarget && !waiting(player)) {
                started = state.cape == 0 || state.cape == CAPE_DURATION;
                state.cape += state.cape < capeTarget ? 1 : -1;
            }
            String injection = hasChest && chest.hasTag()
                    ? chest.getTag().getString(com.modtek.sovereign.artillery.ArmWeapon.TAG_INJECTION) : "";
            if (!firstSight && state.wearing[1] && !injection.isEmpty() && !injection.equals(state.injection)) {
                Arrays.fill(state.age, 0);
            }
            state.injection = injection;
            for (int i = 0; i < SLOTS.length; i++) {
                ItemStack stack = com.modtek.surgery.BodyArmor.part(player, SLOTS[i]);
                boolean now = stack.getItem() instanceof SovereignArmorItem;
                boolean retracted = now && stack.hasTag()
                        && (stack.getTag().getBoolean(SovereignArmorItem.TAG_HIDDEN)
                        || (SLOTS[i] == EquipmentSlot.HEAD && stack.getTag().getBoolean(SovereignArmorItem.TAG_MASK_OPEN)));
                int target = retracted ? 0 : DURATION;
                state.previous[i] = state.age[i];
                if (now && firstSight) {
                    state.age[i] = state.previous[i] = target;
                } else if (now && !state.wearing[i]) {
                    state.age[i] = state.previous[i] = 0;
                    started |= !retracted;
                } else if (now && state.age[i] != target && !waiting(player)) {
                    // Recolher e remontar o capacete é duas vezes mais rápido que vestir
                    int step = SLOTS[i] == EquipmentSlot.HEAD ? 2 : 1;
                    if ((state.age[i] == DURATION && retracted) || (state.age[i] == 0 && !retracted)) {
                        started = true;
                    }
                    state.age[i] = retracted ? Math.max(0, state.age[i] - step) : Math.min(DURATION, state.age[i] + step);
                }
                state.wearing[i] = now;
            }
            if (started) {
                CosmicSoundSynthesizer.play(CosmicSoundSynthesizer.SND_VOID_SLASH,
                        player.getX(), player.getY() + 1.0D, player.getZ(), 0.45F);
            }
        }
    }
}
