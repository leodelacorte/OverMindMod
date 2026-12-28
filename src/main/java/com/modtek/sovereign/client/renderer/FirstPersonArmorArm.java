package com.modtek.sovereign.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.modtek.ModTek;
import com.modtek.sovereign.client.LiquidAssembly;
import com.modtek.sovereign.client.MetalFlow;
import com.modtek.sovereign.client.armor.ArmorGlow;
import com.modtek.sovereign.client.armor.ArmorMesh;
import com.modtek.sovereign.client.armor.ArmorMeshes;
import com.modtek.sovereign.client.armor.ArmorPainter;
import com.modtek.sovereign.energy.ForgedMetal;
import com.modtek.sovereign.item.SovereignDamage;
import com.modtek.sovereign.registry.ModItems;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderArmEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Braço blindado em primeira pessoa. O Minecraft só desenha o braço com a skin nessa visão, então
 * aqui o braço do modelo do Soberano é desenhado no lugar dele, inclusive durante o metal líquido.
 */
@Mod.EventBusSubscriber(modid = ModTek.MOD_ID, value = Dist.CLIENT)
public final class FirstPersonArmorArm {
    private static final ResourceLocation WHITE =
            new ResourceLocation(ModTek.MOD_ID, "textures/armor/sovereign_liquid.png");
    /** Índice do peitoral na montagem em metal líquido. */
    private static final int CHEST_PIECE = 1;

    private FirstPersonArmorArm() {
    }

    @SubscribeEvent
    public static void onRenderArm(RenderArmEvent event) {
        AbstractClientPlayer player = event.getPlayer();
        ItemStack chest = com.modtek.surgery.BodyArmor.part(player, EquipmentSlot.CHEST);
        if (com.modtek.surgery.BodyArmor.isBody(player) || !chest.is(ModItems.SOVEREIGN_CHESTPLATE.get())) {
            return;
        }
        float partialTick = Minecraft.getInstance().getFrameTime();
        float progress = LiquidAssembly.progress(player, EquipmentSlot.CHEST, partialTick);
        if (progress <= 0.0F) {
            return; // armadura escondida: fica o braço normal
        }
        boolean right = event.getArm() == HumanoidArm.RIGHT;
        ArmorMesh.Bone arm = ArmorMeshes.sovereign().bone(right ? "armorRightArm" : "armorLeftArm");
        if (arm == null) {
            return;
        }

        ForgedMetal metal = ForgedMetal.of(chest);
        float reserve = MetalFlow.coverage(player, partialTick);
        ArmorPainter.State state = new ArmorPainter.State(CHEST_PIECE, progress, 1.0F, reserve,
                player.tickCount + partialTick, metal);
        boolean damaged = SovereignDamage.isDamaged(chest, player.level());
        ForgedMetal accent = ForgedMetal.detail(chest);
        String detail = accent == null ? null : accent.id();
        ArmorGlow.Skin skin = ArmorGlow.skin(metal.id(), detail);
        ResourceLocation base = damaged ? ArmorGlow.damaged(metal.id(), detail) : skin.base();
        ResourceLocation lights = damaged ? texture("textures/armor/sovereign_armor_" + metal.id() + "_damaged_glowmask.png")
                : skin.lights();

        PoseStack pose = event.getPoseStack();
        pose.pushPose();
        pose(player, right).translateAndRotate(pose);
        MultiBufferSource buffers = event.getMultiBufferSource();
        ArmorPainter.draw(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(base)), arm, state,
                ArmorPainter.Pass.CLEAN, event.getPackedLight(), OverlayTexture.NO_OVERLAY);
        ArmorPainter.draw(pose, buffers.getBuffer(RenderType.entityTranslucentEmissive(lights)),
                arm, state, ArmorPainter.Pass.CLEAN, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
        if (!state.whole()) {
            ArmorPainter.draw(pose, buffers.getBuffer(RenderType.entityTranslucentEmissive(WHITE)), arm, state,
                    ArmorPainter.Pass.LIQUID, event.getPackedLight(), OverlayTexture.NO_OVERLAY);
        }
        pose.popPose();
        // Inteira, a armadura substitui o braço; faltando pedaços, a skin continua por baixo
        event.setCanceled(state.whole());
    }

    /** Mesma pose que o jogo usa para o braço vazio em primeira pessoa. */
    private static ModelPart pose(AbstractClientPlayer player, boolean right) {
        PlayerRenderer renderer = (PlayerRenderer) Minecraft.getInstance().getEntityRenderDispatcher()
                .<AbstractClientPlayer>getRenderer(player);
        PlayerModel<AbstractClientPlayer> model = renderer.getModel();
        model.attackTime = 0.0F;
        model.crouching = false;
        model.swimAmount = 0.0F;
        model.setupAnim(player, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F);
        ModelPart part = right ? model.rightArm : model.leftArm;
        part.xRot = 0.0F;
        return part;
    }

    private static ResourceLocation texture(String path) {
        return new ResourceLocation(ModTek.MOD_ID, path);
    }
}
