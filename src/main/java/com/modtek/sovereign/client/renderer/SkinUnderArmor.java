package com.modtek.sovereign.client.renderer;

import com.modtek.ModTek;
import com.modtek.sovereign.client.LiquidAssembly;
import com.modtek.sovereign.client.MetalFlow;
import com.modtek.sovereign.client.fx.LiquidMetalMath;
import com.modtek.sovereign.item.SovereignArmorItem;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Esconde a pele que a armadura do Soberano cobre. Algumas caixas da armadura são mais justas que o corpo
 * (principalmente que a camada de fora da skin: mangas, calça, chapéu), e sem isto ela aparece atravessando.
 * Cada parte volta a aparecer assim que a armadura dali é escondida, ainda está se formando ou começa a se
 * desfazer por falta de metal. O jogo religa todas as partes antes de cada desenho do jogador.
 */
@Mod.EventBusSubscriber(modid = ModTek.MOD_ID, value = Dist.CLIENT)
public final class SkinUnderArmor {
    private SkinUnderArmor() {
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onRenderPlayer(RenderPlayerEvent.Pre event) {
        Player player = event.getEntity();
        float partialTick = event.getPartialTick();
        float reserve = MetalFlow.coverage(player, partialTick);
        PlayerModel<AbstractClientPlayer> model = event.getRenderer().getModel();

        if (formed(player, EquipmentSlot.HEAD, partialTick)
                && LiquidMetalMath.intact(LiquidMetalMath.PART_HEAD, reserve)) {
            model.hat.visible = false;
        }
        if (formed(player, EquipmentSlot.CHEST, partialTick)) {
            if (LiquidMetalMath.intact(LiquidMetalMath.PART_TORSO, reserve)) {
                model.jacket.visible = false;
            }
            if (LiquidMetalMath.intact(LiquidMetalMath.PART_RIGHT_ARM, reserve)) {
                model.rightArm.visible = false;
                model.rightSleeve.visible = false;
            }
            if (LiquidMetalMath.intact(LiquidMetalMath.PART_LEFT_ARM, reserve)) {
                model.leftArm.visible = false;
                model.leftSleeve.visible = false;
            }
        }
        if (formed(player, EquipmentSlot.LEGS, partialTick)
                && LiquidMetalMath.intact(LiquidMetalMath.PART_LEG, reserve)) {
            model.rightPants.visible = false;
            model.leftPants.visible = false;
            // A perna em si só some com as botas junto: sozinhas, as grevas não cobrem os pés
            if (formed(player, EquipmentSlot.FEET, partialTick)
                    && LiquidMetalMath.intact(LiquidMetalMath.PART_BOOT, reserve)) {
                model.rightLeg.visible = false;
                model.leftLeg.visible = false;
            }
        }
    }

    private static boolean formed(Player player, EquipmentSlot slot, float partialTick) {
        return player.getItemBySlot(slot).getItem() instanceof SovereignArmorItem
                && LiquidAssembly.progress(player, slot, partialTick) >= 1.0F;
    }
}
