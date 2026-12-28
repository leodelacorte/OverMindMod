package com.modtek.sovereign.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
import com.modtek.ModTek;
import com.modtek.sovereign.client.fx.SyringeShape;
import com.modtek.sovereign.client.fx.WeaponShapes;
import com.modtek.sovereign.item.InjectionItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * A aplicação da injeção enquanto o botão direito está apertado: o braço leva a seringa ao peito, crava e
 * empurra o êmbolo, com o líquido se espalhando em veias. Vale em terceira e em primeira pessoa.
 */
@Mod.EventBusSubscriber(modid = ModTek.MOD_ID, value = Dist.CLIENT)
public final class SyringeFx {
    private static final ResourceLocation WHITE =
            new ResourceLocation(ModTek.MOD_ID, "textures/armor/sovereign_liquid.png");

    private SyringeFx() {
    }

    /** O jogador está aplicando uma injeção com esta mão? */
    public static boolean applying(Player player) {
        return player.isUsingItem() && player.getUseItem().getItem() instanceof InjectionItem;
    }

    private static float progress(Player player, float partial) {
        return Mth.clamp((player.getTicksUsingItem() + partial) / InjectionItem.APPLY_TICKS, 0.0F, 1.0F);
    }

    private static boolean leftHanded(Player player) {
        boolean right = player.getMainArm() == HumanoidArm.RIGHT;
        return player.getUsedItemHand() == InteractionHand.MAIN_HAND ? !right : right;
    }

    /** O braço leva a seringa ao peito e a cabeça olha para o que está fazendo. */
    static void pose(PlayerModel<AbstractClientPlayer> model, AbstractClientPlayer player, float partial) {
        if (!applying(player)) {
            return;
        }
        SyringeShape.Frame frame = SyringeShape.frame(progress(player, partial));
        boolean left = leftHanded(player);
        var arm = left ? model.leftArm : model.rightArm;
        arm.xRot = Mth.lerp(frame.weight(), arm.xRot, frame.armX());
        arm.yRot = Mth.lerp(frame.weight(), arm.yRot, left ? -frame.armY() : frame.armY());
        arm.zRot = Mth.lerp(frame.weight(), arm.zRot, 0.0F);
        model.head.xRot = Mth.lerp(frame.weight(), model.head.xRot, 0.42F);
        model.head.yRot = Mth.lerp(frame.weight(), model.head.yRot, 0.0F);
        model.hat.copyFrom(model.head);
        model.rightSleeve.copyFrom(model.rightArm);
        model.leftSleeve.copyFrom(model.leftArm);
    }

    /** O boneco sendo desenhado agora está aplicando? Aí o item comum na mão não aparece. */
    public static boolean hidesHeldItem() {
        return FlightPlayerModel.posing != null && applying(FlightPlayerModel.posing);
    }

    @SubscribeEvent
    public static void onRender(RenderLevelStageEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS || mc.level == null) {
            return;
        }
        float partial = event.getPartialTick();
        float time = mc.level.getGameTime() % 24000L + partial;
        for (Player player : mc.level.players()) {
            boolean own = player == mc.getCameraEntity() && mc.options.getCameraType().isFirstPerson();
            if (own || player.isInvisible() || !applying(player)) {
                continue;
            }
            RenderSystem.disableBlend();
            RenderSystem.disableCull();
            RenderSystem.depthMask(true);
            RenderSystem.setShader(GameRenderer::getPositionColorShader);
            Tesselator tess = Tesselator.getInstance();
            BufferBuilder buf = tess.getBuilder();
            buf.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
            draw(buf, event.getPoseStack(), event.getCamera().getPosition(), player, partial, time);
            tess.end();
            RenderSystem.enableCull();
        }
    }

    private static void draw(BufferBuilder buf, PoseStack pose, Vec3 camera, Player player, float partial, float time) {
        Minecraft mc = Minecraft.getInstance();
        SyringeShape.Frame frame = SyringeShape.frame(progress(player, partial));
        if (frame.weight() < 0.03F) {
            return;
        }
        boolean warrior = ((InjectionItem) player.getUseItem().getItem()).warrior();
        float mirror = leftHanded(player) ? -1.0F : 1.0F;
        Vec3 feet = player.getPosition(partial);
        float light = ArmorColors.brightness(LevelRenderer.getLightColor(mc.level, BlockPos.containing(feet.add(0.0D, 1.0D, 0.0D))), partial);
        pose.pushPose();
        pose.translate(feet.x - camera.x, feet.y - camera.y, feet.z - camera.z);
        ElytraFlightPose.lean(pose, player, partial);
        if (player.isCrouching()) {
            pose.translate(0.0F, -0.2F, 0.0F);
        }
        // O mesmo caminho que o desenho do jogador faz até o espaço do modelo
        pose.mulPose(Axis.YP.rotationDegrees(180.0F - Mth.rotLerp(partial, player.yBodyRotO, player.yBodyRot)));
        pose.scale(-1.0F, -1.0F, 1.0F);
        pose.scale(0.9375F, 0.9375F, 0.9375F);
        pose.translate(0.0F, -1.501F, 0.0F);
        Matrix4f matrix = pose.last().pose();
        Matrix3f normals = pose.last().normal();
        Vector3f n = new Vector3f();
        float[] tip = {frame.tip()[0] * mirror, frame.tip()[1], frame.tip()[2]};
        float[] axis = {frame.axis()[0] * mirror, frame.axis()[1], frame.axis()[2]};
        float size = SyringeShape.HELD;
        WeaponShapes.Out syringe = (role, molten, p, normal) -> {
            for (int i = 0; i < 4; i++) {
                float[] at = SyringeShape.place(tip, axis, p[i * 3] * size, p[i * 3 + 1] * size, p[i * 3 + 2] * size);
                float[] way = SyringeShape.place(null, axis, normal[i * 3], normal[i * 3 + 1], normal[i * 3 + 2]);
                n.set(way[0], -way[1], way[2]).mul(normals).normalize();
                int color = SyringeShape.color(role, warrior, n.x, n.y, n.z, p[i * 3], p[i * 3 + 1], p[i * 3 + 2], time, light);
                vertex(buf, matrix, at, color);
            }
        };
        SyringeShape.build(frame.push(), time, syringe);
        SyringeShape.veins(frame.spread(), time, (p, normal) -> {
            for (int i = 0; i < 4; i++) {
                n.set(normal[i * 3], -normal[i * 3 + 1], normal[i * 3 + 2]).mul(normals).normalize();
                int color = SyringeShape.color(WeaponShapes.LIQUID, warrior, n.x, n.y, n.z, p[i * 3], p[i * 3 + 1], p[i * 3 + 2], time, light);
                vertex(buf, matrix, new float[]{p[i * 3], SyringeShape.SOCKET + p[i * 3 + 1], -3.5F + p[i * 3 + 2]}, color);
            }
        });
        // O metal sobe pelo corpo em ondas de luz na cor da injeção
        com.modtek.sovereign.client.fx.MechaCoreShape.scan(ramp(progress(player, partial), 0.62F, 1.0F), (role, molten, p, normal) -> {
            for (int i = 0; i < 4; i++) {
                n.set(normal[i * 3], -normal[i * 3 + 1], normal[i * 3 + 2]).mul(normals).normalize();
                vertex(buf, matrix, new float[]{p[i * 3], p[i * 3 + 1], p[i * 3 + 2]},
                        SyringeShape.color(role, warrior, n.x, n.y, n.z, p[i * 3], p[i * 3 + 1], p[i * 3 + 2], time, light));
            }
        });
        pose.popPose();
    }

    /** Um canto nas medidas do corpo, levado ao espaço do modelo. */
    private static void vertex(BufferBuilder buf, Matrix4f matrix, float[] body, int color) {
        buf.vertex(matrix, body[0] / 16.0F, (24.0F - body[1]) / 16.0F, body[2] / 16.0F)
                .color((color >> 16) & 0xFF, (color >> 8) & 0xFF, color & 0xFF, 255)
                .endVertex();
    }

    /** Em primeira pessoa: a seringa sobe na frente dos olhos e desce cravando no próprio peito. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onRenderHand(RenderHandEvent event) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || !applying(player) || event.getHand() != player.getUsedItemHand()) {
            return;
        }
        event.setCanceled(true);
        float partial = event.getPartialTick();
        float p = progress(player, partial);
        SyringeShape.Frame frame = SyringeShape.frame(p);
        boolean warrior = ((InjectionItem) player.getUseItem().getItem()).warrior();
        float mirror = leftHanded(player) ? -1.0F : 1.0F;
        float wind = ramp(p, 0.24F, 0.40F), stab = ramp(p, 0.41F, 0.49F);
        float shake = frame.push() > 0.0F && frame.push() < 1.0F ? Mth.sin(p * 190.0F) * 0.004F : 0.0F;
        float x = Mth.lerp(stab, Mth.lerp(wind, 0.13F, 0.19F), 0.015F) + shake;
        float y = Mth.lerp(stab, Mth.lerp(wind, -0.22F, -0.17F), -0.46F) - (1.0F - frame.weight()) * 0.45F;
        float z = Mth.lerp(stab, Mth.lerp(wind, -0.72F, -0.84F), -0.50F);
        float[] tip = {x * mirror, y, z};
        // Da agulha, apontada para o peito, até o êmbolo, para cima e para a frente
        float[] axis = SyringeShape.normalize(new float[]{0.55F * mirror, 0.62F, -0.52F});
        float size = 0.026F;
        PoseStack pose = event.getPoseStack();
        Matrix4f matrix = pose.last().pose();
        Matrix3f normals = pose.last().normal();
        VertexConsumer buffer = event.getMultiBufferSource().getBuffer(com.modtek.sovereign.client.renderer.SolidLayer.of(WHITE));
        int light = event.getPackedLight();
        float time = player.tickCount + partial;
        Vector3f n = new Vector3f();
        SyringeShape.build(frame.push(), time, (role, molten, q, normal) -> {
            int lit = role == WeaponShapes.GLOW ? LightTexture.FULL_BRIGHT : light;
            float[][] points = new float[4][];
            int[] colors = new int[4];
            for (int i = 0; i < 4; i++) {
                points[i] = SyringeShape.place(tip, axis, q[i * 3] * size, q[i * 3 + 1] * size, q[i * 3 + 2] * size);
                float[] way = SyringeShape.place(null, axis, normal[i * 3], normal[i * 3 + 1], normal[i * 3 + 2]);
                n.set(way[0], way[1], way[2]).mul(normals).normalize();
                colors[i] = SyringeShape.color(role, warrior, n.x, n.y, n.z, q[i * 3], q[i * 3 + 1], q[i * 3 + 2], time, 1.0F);
            }
            both(buffer, matrix, points, colors, lit);
        });
        // O próprio braço blindado empunhando: o punho no meio do tubo, o resto saindo pelo canto da tela
        float[] fist = SyringeShape.place(tip, axis, 0.0F, SyringeShape.GRIP * size, 0.0F);
        arm(pose, event, player, fist, mirror);
    }

    static void arm(PoseStack pose, RenderHandEvent event, LocalPlayer player, float[] fist, float mirror) {
        if (!(Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(player) instanceof PlayerRenderer renderer)) {
            return;
        }
        boolean right = mirror > 0.0F;
        // Do ombro, fora da tela, até o punho
        Vector3f way = new Vector3f(-0.46F * mirror, 0.42F, -0.78F).normalize();
        pose.pushPose();
        pose.translate(fist[0] - way.x * 0.035F, fist[1] - way.y * 0.035F, fist[2] - way.z * 0.035F);
        pose.mulPose(new Quaternionf().rotationTo(new Vector3f(0.0F, 1.0F, 0.0F), way));
        pose.mulPose(Axis.YP.rotationDegrees(180.0F));
        pose.scale(0.58F, 0.58F, 0.58F);
        // A ponta do braço no modelo fica 10 pixels abaixo do ombro
        pose.translate((right ? 6.0F : -6.0F) / 16.0F, -12.0F / 16.0F, 0.0F);
        if (right) {
            renderer.renderRightHand(pose, event.getMultiBufferSource(), event.getPackedLight(), player);
        } else {
            renderer.renderLeftHand(pose, event.getMultiBufferSource(), event.getPackedLight(), player);
        }
        pose.popPose();
    }

    static void both(VertexConsumer buffer, Matrix4f matrix, float[][] points, int[] colors, int light) {
        for (int i = 0; i < 4; i++) {
            corner(buffer, matrix, points[i], colors[i], light);
        }
    }

    private static void corner(VertexConsumer buffer, Matrix4f matrix, float[] p, int color, int light) {
        buffer.vertex(matrix, p[0], p[1], p[2])
                .color((color >> 16) & 0xFF, (color >> 8) & 0xFF, color & 0xFF, 255)
                .uv(0.5F, 0.5F)
                .uv2(light)
                .endVertex();
    }

    private static float ramp(float t, float from, float to) {
        float k = Mth.clamp((t - from) / (to - from), 0.0F, 1.0F);
        return k * k * (3.0F - 2.0F * k);
    }
}
