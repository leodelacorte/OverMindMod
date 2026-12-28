package com.modtek.sovereign.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.modtek.ModTek;
import com.modtek.sovereign.artillery.ArmWeapon;
import com.modtek.sovereign.client.LiquidAssembly;
import com.modtek.sovereign.client.fx.ChestLiquid;
import com.modtek.sovereign.client.fx.SyringeShape;
import com.modtek.sovereign.item.InjectionItem;
import com.modtek.sovereign.item.SovereignArmorItem;
import com.modtek.sovereign.registry.ModItems;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.List;

/** O líquido da injeção pairando no encaixe do peito de quem está injetado; segue o tronco em qualquer pose. */
public class ChestLiquidLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    private static final ResourceLocation WHITE =
            new ResourceLocation(ModTek.MOD_ID, "textures/armor/sovereign_liquid.png");

    private record Quad(float[] p, int[] argb) {
    }

    public ChestLiquidLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
        super(parent);
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int packedLight, AbstractClientPlayer player,
                       float limbSwing, float limbSwingAmount, float partialTick, float ageInTicks,
                       float netHeadYaw, float headPitch) {
        ItemStack chest = com.modtek.surgery.BodyArmor.part(player, EquipmentSlot.CHEST);
        if (player.isInvisible() || com.modtek.surgery.BodyArmor.isBody(player) || !chest.is(ModItems.SOVEREIGN_CHESTPLATE.get())
                || chest.hasTag() && chest.getTag().getBoolean(SovereignArmorItem.TAG_HIDDEN)
                || LiquidAssembly.progress(player, EquipmentSlot.CHEST, partialTick) < 1.0F) {
            return;
        }
        boolean injected = ArmWeapon.isInjected(chest);
        boolean warrior = ArmWeapon.WARRIOR.equals(ArmWeapon.injection(chest));
        float fill = injected ? 1.0F : 0.0F;
        // Enquanto a seringa empurra, o líquido novo vai chegando pelo encaixe (e o antigo sai)
        if (player.isUsingItem() && player.getUseItem().getItem() instanceof InjectionItem item) {
            float p = Math.min(1.0F, (player.getTicksUsingItem() + partialTick) / InjectionItem.APPLY_TICKS);
            float push = SyringeShape.frame(p).push();
            if (injected && push <= 0.0F) {
                fill = Math.max(0.0F, 1.0F - p / 0.45F);
            } else {
                warrior = item.warrior();
                fill = push;
            }
        }
        float wear = com.modtek.sovereign.client.LowMetalFx.wear(player);
        if (wear > 0.0F) {
            // Pouco metal: o líquido do peito falha e volta, cada vez mais irregular
            float flick = (float) (Math.sin(ageInTicks * (1.7F + wear * 2.0F)) * Math.sin(ageInTicks * 0.53F + 1.0F));
            fill *= flick > 0.55F - wear * 0.5F ? 1.0F : 0.35F + 0.4F * (1.0F - wear);
        }
        // Sem modulo Mecha opcional: apenas o liquido real no peito
        boolean core = false;
        if (fill <= 0.0F && !core) {
            return;
        }
        List<Quad> lights = new ArrayList<>();
        pose.pushPose();
        // No Mecha o tronco sobe e é mais curto: o líquido e o orbe seguem o encaixe do reator, que foi junto
        float mecha = com.modtek.sovereign.client.MechaClient.ease(com.modtek.sovereign.client.MechaClient.progress(player, partialTick));
        if (mecha > 0.0F) {
            pose.translate(0.0F, -com.modtek.sovereign.client.armor.MechaRig.RAISE * mecha / 16.0F, 0.0F);
        }
        getParentModel().body.translateAndRotate(pose);
        if (mecha > 0.0F) {
            // y' = 12 + (y - 12) * TORSO, no espaço do corpo (y para baixo a partir do pescoço)
            float squash = 1.0F + (com.modtek.sovereign.client.armor.MechaRig.TORSO - 1.0F) * mecha;
            pose.translate(0.0F, 12.0F * (1.0F - squash) / 16.0F, 0.0F);
            pose.scale(1.0F, squash, 1.0F);
        }
        Matrix4f matrix = pose.last().pose();
        VertexConsumer solid = buffers.getBuffer(SolidLayer.of(WHITE));
        // O líquido tem luz própria: aceso de dia e de noite
        ChestLiquid.Sink sink = (p, argb, light) -> {
            if (light) {
                lights.add(new Quad(p, argb));
                return;
            }
            for (int i = 0; i < 4; i++) {
                solid.vertex(matrix, p[i * 3] / 16.0F, (24.0F - p[i * 3 + 1]) / 16.0F, p[i * 3 + 2] / 16.0F).color(argb[i])
                        .uv(0.5F, 0.5F).uv2(LightTexture.FULL_BRIGHT).endVertex();
            }
        };
        if (fill > 0.0F) {
            ChestLiquid.build(warrior, fill, ageInTicks, sink);
        }
        if (core) {
            // Desativado sem modulo Mecha opcional
        }
        VertexConsumer glow = buffers.getBuffer(RenderType.lightning());
        for (Quad quad : lights) {
            for (int side = 0; side < 2; side++) {
                for (int n = 0; n < 4; n++) {
                    int i = side == 0 ? n : 3 - n;
                    glow.vertex(matrix, quad.p()[i * 3] / 16.0F, (24.0F - quad.p()[i * 3 + 1]) / 16.0F, quad.p()[i * 3 + 2] / 16.0F)
                            .color(quad.argb()[i]).endVertex();
                }
            }
        }
        pose.popPose();
    }
}
