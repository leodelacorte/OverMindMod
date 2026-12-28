package com.modtek.sovereign.client.armor;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.modtek.ModTek;
import com.modtek.sovereign.client.LiquidAssembly;
import com.modtek.sovereign.client.MechaClient;
import com.modtek.sovereign.client.MetalFlow;
import com.modtek.sovereign.energy.ForgedMetal;
import com.modtek.sovereign.item.SovereignDamage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * Armadura do Soberano no corpo: usa as articulações do modelo humano do jogo (que copiam a pose de quem
 * veste) e desenha nelas o modelo próprio, na liga em que cada peça foi forjada, com a luz do visor, a
 * montagem, o autorreparo e a falta de metal.
 */
public final class SovereignArmorModel extends HumanoidModel<LivingEntity> {
    private static final ResourceLocation WHITE = texture("sovereign_liquid");
    /** Medidas que o jogo usa para o corpo de filhotes. */
    private static final float BABY_HEAD = 0.75F, BABY_BODY = 0.5F;

    private static SovereignArmorModel instance;

    private LivingEntity wearer;
    private ItemStack stack = ItemStack.EMPTY;
    private EquipmentSlot slot = EquipmentSlot.CHEST;
    /** O jogo chama o modelo de novo para enfeites e brilho: a armadura é desenhada uma vez só. */
    private boolean pending;
    private java.util.function.Predicate<ArmorMesh.Quad> shows;

    private SovereignArmorModel() {
        super(LayerDefinition.create(HumanoidModel.createMesh(CubeDeformation.NONE, 0.0F), 64, 32).bakeRoot());
    }

    public static SovereignArmorModel prepare(LivingEntity wearer, ItemStack stack, EquipmentSlot slot) {
        if (instance == null) {
            instance = new SovereignArmorModel();
        }
        instance.wearer = wearer;
        instance.stack = stack;
        instance.slot = slot;
        instance.pending = true;
        return instance;
    }

    private static ResourceLocation texture(String name) {
        return new ResourceLocation(ModTek.MOD_ID, "textures/armor/" + name + ".png");
    }

    @Override
    public void renderToBuffer(PoseStack poseStack, VertexConsumer unused, int packedLight, int packedOverlay,
                               float red, float green, float blue, float alpha) {
        if (!pending || wearer == null) {
            return;
        }
        pending = false;
        // Quando o jogador esta no Corpo Cibernetico completo, o CyberBodyLayer substitui a casca da armadura
        // (mantendo voo, metal liquido no peito, seringas, armas e capa 100% ativos!).
        if (wearer instanceof Player synP && com.modtek.surgery.client.PlayerBodyClientCache.isSynthetic(synP.getUUID())) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        MultiBufferSource buffers = mc.renderBuffers().bufferSource();
        if (mc.levelRenderer.shouldShowEntityOutlines() && mc.shouldEntityAppearGlowing(wearer)) {
            buffers = mc.renderBuffers().outlineBufferSource();
        }
        ArmorPainter.State state = state(mc.getFrameTime());
        ForgedMetal accent = ForgedMetal.detail(stack);
        String detail = accent == null ? null : accent.id();
        ArmorGlow.Skin skin = ArmorGlow.skin(state.metal().id(), detail);

        RenderType solid = RenderType.armorCutoutNoCull(skin.base());
        draw(poseStack, ItemRenderer.getArmorFoilBuffer(buffers, solid, false, stack.hasFoil()), state,
                ArmorPainter.Pass.CLEAN, packedLight, packedOverlay);
        // Na camada de luz só vão as faces que têm algo aceso; o resto seria jogado fora pela placa de vídeo
        shows = ArmorGlow.lit(state.metal().id());
        draw(poseStack, buffers.getBuffer(ArmorGlow.layer(skin.lights())), state,
                ArmorPainter.Pass.CLEAN, LightTexture.FULL_BRIGHT, packedOverlay);
        shows = null;
        if (state.whole()) {
            return;
        }
        if (state.repaired() < 1.0F && state.progress() >= 1.0F) {
            draw(poseStack, buffers.getBuffer(RenderType.armorCutoutNoCull(ArmorGlow.damaged(state.metal().id(), detail))), state,
                    ArmorPainter.Pass.DAMAGED, packedLight, packedOverlay);
        }
        draw(poseStack, buffers.getBuffer(RenderType.entityTranslucentEmissive(WHITE)), state,
                ArmorPainter.Pass.LIQUID, packedLight, packedOverlay);
    }

    private static ArmorPainter.State withProgress(ArmorPainter.State s, float k) {
        return new ArmorPainter.State(s.piece(), Math.min(s.progress(), k), s.repaired(), s.reserve(), s.time(), s.metal());
    }

    /** Quando cada parte se monta, dentro da transformação (0 a 1): pernas, tronco, braços, cabeça. */
    private static float sequence(String bone, float t) {
        float from = bone.contains("Leg") || bone.contains("Boot") ? 0.0F : bone.equals("armorBody") ? 0.15F
                : bone.contains("Arm") ? 0.3F : 0.45F;
        float to = Math.min(1.0F, from + 0.55F);
        return Math.max(0.0F, Math.min(1.0F, (t - from) / (to - from)));
    }

    private ArmorPainter.State state(float partialTick) {
        float progress = wearer instanceof Player player ? LiquidAssembly.progress(player, slot, partialTick) : 1.0F;
        float repaired = 1.0F;
        if (SovereignDamage.isDamaged(stack, wearer.level())) {
            float left = stack.getTag().getLong(SovereignDamage.TAG_DAMAGED_UNTIL)
                    - wearer.level().getGameTime() - partialTick;
            repaired = Math.max(0.0F, Math.min(0.999F, 1.0F - left / SovereignDamage.REPAIR_TICKS));
        }
        int piece = switch (slot) {
            case HEAD -> 0;
            case CHEST -> 1;
            case LEGS -> 2;
            default -> 3;
        };
        return new ArmorPainter.State(piece, progress, repaired, MetalFlow.coverage(wearer, partialTick),
                wearer.tickCount + partialTick, ForgedMetal.of(stack));
    }

    /** Desenha os ossos da peça atual, cada um preso à sua parte do corpo. */
    private void draw(PoseStack pose, VertexConsumer buffer, ArmorPainter.State state, ArmorPainter.Pass pass,
                      int light, int overlay) {
        switch (slot) {
            case HEAD -> bone(pose, buffer, "armorHead", head, true, state, pass, light, overlay);
            case CHEST -> {
                bone(pose, buffer, "armorBody", body, false, state, pass, light, overlay);
                bone(pose, buffer, "armorRightArm", rightArm, false, state, pass, light, overlay);
                bone(pose, buffer, "armorLeftArm", leftArm, false, state, pass, light, overlay);
            }
            case LEGS -> {
                bone(pose, buffer, "armorRightLeg", rightLeg, false, state, pass, light, overlay);
                bone(pose, buffer, "armorLeftLeg", leftLeg, false, state, pass, light, overlay);
            }
            case FEET -> {
                bone(pose, buffer, "armorRightBoot", rightLeg, false, state, pass, light, overlay);
                bone(pose, buffer, "armorLeftBoot", leftLeg, false, state, pass, light, overlay);
            }
            default -> {
            }
        }
    }

    private void bone(PoseStack pose, VertexConsumer buffer, String name, ModelPart part, boolean isHead,
                      ArmorPainter.State state, ArmorPainter.Pass pass, int light, int overlay) {
        ArmorMesh.Bone bone = ArmorMeshes.sovereign().bone(name);
        if (bone == null) {
            return;
        }
        pose.pushPose();
        if (young) {
            if (isHead) {
                pose.scale(BABY_HEAD, BABY_HEAD, BABY_HEAD);
                pose.translate(0.0F, 1.0F, 0.0F);
            } else {
                pose.scale(BABY_BODY, BABY_BODY, BABY_BODY);
                pose.translate(0.0F, 1.5F, 0.0F);
            }
        }
        float mecha = wearer instanceof Player player ? MechaClient.progress(player, Minecraft.getInstance().getFrameTime()) : 0.0F;
        float k = MechaClient.ease(mecha);
        // As placas se montam em sequência: pernas, tronco, braços e, por fim, a cabeça
        float plates = MechaClient.ease(sequence(name, mecha));
        if (mecha > 0.0F) {
            // O membro sobe e se afasta antes de girar na articulação: as pernas ficaram mais longas e o ombro mais largo
            float[] lift = MechaRig.lift(name);
            pose.translate(lift[0] * k / 16.0F, -lift[1] * k / 16.0F, 0.0F);
        }
        part.translateAndRotate(pose);
        // No Mecha o metal se redistribui: a malha do osso já vem com a anatomia nova (cabeça menor, peito em V...)
        ArmorMesh.Bone shaped = mecha > 0.0F ? MechaRig.body(name, k) : null;
        ArmorPainter.draw(pose, buffer, shaped != null ? shaped : bone, state, pass, light, overlay, shows);
        ArmorMesh.Bone extra = mecha > 0.0F ? MechaPlates.of(name) : null;
        if (extra != null) {
            // As placas crescem do próprio metal da armadura: saem da articulação e se abrem até o tamanho final
            pose.scale(0.55F + 0.45F * plates, 0.55F + 0.45F * plates, 0.55F + 0.45F * plates);
            ArmorPainter.draw(pose, buffer, extra, mecha < 1.0F ? withProgress(state, plates) : state, pass, light, overlay, shows);
            // Com o Módulo de Armamento: canhão no ombro e pods de mísseis nas costas
            ArmorMesh.Bone armament = slot == EquipmentSlot.CHEST && com.modtek.sovereign.item.Mecha.armed(stack) ? MechaPlates.armamentOf(name) : null;
            if (armament != null) {
                ArmorPainter.draw(pose, buffer, armament, mecha < 1.0F ? withProgress(state, plates) : state, pass, light, overlay, shows);
            }
        }
        pose.popPose();
    }
}
