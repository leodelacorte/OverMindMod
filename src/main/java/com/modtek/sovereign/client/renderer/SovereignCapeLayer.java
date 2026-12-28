package com.modtek.sovereign.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.modtek.ModTek;
import com.modtek.sovereign.client.ElytraFlightPose;
import com.modtek.sovereign.client.LiquidAssembly;
import com.modtek.sovereign.client.fx.LiquidMetalMath;
import com.modtek.sovereign.item.SovereignDamage;
import com.modtek.sovereign.registry.ModItems;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * Manto do Soberano, na cor da liga do peitoral: uma malha de tecido contínua (não é feita de cubos), com pregas,
 * barra arredondada, ondulação e reação ao vento da corrida e do voo.
 */
public class SovereignCapeLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    private static final int COLUMNS = 28;
    private static final int ROWS = 32;
    // Medidas em pixels do modelo (16 = 1 bloco), relativas ao tronco: y cresce para baixo, z para trás
    private static final float LENGTH = 22.8F;
    private static final float TOP_HALF_WIDTH = 4.8F;
    private static final float BOTTOM_HALF_WIDTH = 9.6F;
    private static final float TOP_Y = 0.1F;
    private static final float BACK_Z = 2.9F;
    private static final float THICKNESS = 0.16F;

    private static final ResourceLocation LIQUID =
            new ResourceLocation(ModTek.MOD_ID, "textures/armor/sovereign_liquid.png");

    private final Map<Player, float[]> memory = new WeakHashMap<>();

    public SovereignCapeLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
        super(parent);
    }

    private static ResourceLocation texture(String name) {
        return new ResourceLocation(ModTek.MOD_ID, "textures/armor/sovereign_cape_" + name + ".png");
    }

    @Override
    public void render(PoseStack poseStack, MultiBufferSource buffers, int packedLight,
                       AbstractClientPlayer player, float limbSwing, float limbSwingAmount,
                       float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
        ItemStack chest = com.modtek.surgery.BodyArmor.part(player, EquipmentSlot.CHEST);
        if (player.isInvisible() || com.modtek.surgery.BodyArmor.isBody(player) || !chest.is(ModItems.SOVEREIGN_CHESTPLATE.get())) {
            return;
        }

        float assembly = LiquidAssembly.progress(player, EquipmentSlot.CHEST, partialTick);
        float poured = Mth.clamp((assembly - 0.45F) / 0.55F, 0.0F, 1.0F);
        // Com pouco metal a capa é a primeira a ser recolhida
        float deploy = Math.min(LiquidAssembly.capeDeploy(player, partialTick),
                Mth.clamp((com.modtek.sovereign.client.MetalFlow.coverage(player, partialTick) - 0.6F) / 0.2F, 0.0F, 1.0F));
        if (poured <= 0.0F || deploy <= 0.0F) {
            return;
        }
        poured = poured * poured * (3.0F - 2.0F * poured);

        com.modtek.sovereign.energy.ForgedMetal metal = com.modtek.sovereign.energy.ForgedMetal.of(chest);
        float lift = lift(player, partialTick, ageInTicks);
        Vector3f[][] cloth = shape(ageInTicks + player.getId() * 7.0F, lift, poured, deploy);
        Vector3f[][] normals = normals(cloth);

        com.modtek.sovereign.energy.ForgedMetal accent = com.modtek.sovereign.energy.ForgedMetal.detail(chest);
        String detail = accent == null ? null : accent.id();

        poseStack.pushPose();
        // No Mecha a capa sobe com o tronco, passa atrás da mochila e fica mais larga e mais longa
        float mecha = com.modtek.sovereign.client.MechaClient.ease(com.modtek.sovereign.client.MechaClient.progress(player, partialTick));
        if (mecha > 0.0F) {
            poseStack.translate(0.0F, -com.modtek.sovereign.client.armor.MechaRig.RAISE * mecha / 16.0F, 0.0F);
        }
        getParentModel().body.translateAndRotate(poseStack);
        if (mecha > 0.0F) {
            poseStack.translate(0.0F, 0.0F, 5.0F * mecha / 16.0F);
            poseStack.scale(1.0F + 0.3F * mecha, 1.0F + 0.25F * mecha, 1.0F);
        }
        // Manto chamuscado enquanto a armadura está avariada
        float tint = !SovereignDamage.isDamaged(chest, player.level()) ? 1.0F
                : 1.0F - 0.45F * Math.min(1.0F, (chest.getTag().getLong(SovereignDamage.TAG_DAMAGED_UNTIL)
                        - player.level().getGameTime()) / (float) SovereignDamage.REPAIR_TICKS);
        draw(poseStack, buffers.getBuffer(RenderType.entityCutoutNoCull(
                        com.modtek.sovereign.client.armor.ArmorGlow.cape(metal.id(), detail, false))),
                cloth, normals, 0.0F, packedLight, tint, deploy);
        draw(poseStack, buffers.getBuffer(RenderType.entityCutoutNoCull(
                        com.modtek.sovereign.client.armor.ArmorGlow.cape(metal.id(), detail, true))),
                cloth, normals, -THICKNESS, packedLight, tint, deploy);
        draw(poseStack, buffers.getBuffer(RenderType.eyes(texture(metal.id() + "_glow"))),
                cloth, normals, 0.03F, LightTexture.FULL_BRIGHT, tint, deploy);
        if (deploy < 1.0F) {
            liquid(poseStack, buffers.getBuffer(RenderType.entityTranslucentEmissive(LIQUID)),
                    cloth, normals, deploy, ageInTicks, metal);
        }
        poseStack.popPose();
    }

    /** Quanto o manto se abre (em graus), suavizado por jogador para não dar trancos. */
    private float lift(Player player, float partialTick, float time) {
        double dx = player.getX() - player.xo;
        double dy = player.getY() - player.yo;
        double dz = player.getZ() - player.zo;
        double yaw = player.yBodyRot * Mth.DEG_TO_RAD;
        double forward = -Math.sin(yaw) * dx + Math.cos(yaw) * dz;
        float target = (float) (Math.max(0.0D, forward) * 150.0D + Math.max(0.0D, -dy) * 45.0D);
        if (player.getAbilities().flying) {
            target += 7.0F;
        }
        target = Math.min(target, 68.0F);
        // Com o corpo deitado (pose de Elytra) o manto acompanha as costas
        target = Mth.lerp(ElytraFlightPose.progress(player, partialTick), target, 11.0F);

        float[] state = memory.computeIfAbsent(player, p -> new float[]{0.0F, time});
        float elapsed = Mth.clamp(time - state[1], 0.0F, 10.0F);
        state[0] += (target - state[0]) * (1.0F - (float) Math.pow(0.84D, elapsed));
        state[1] = time;
        return state[0];
    }

    private static Vector3f[][] shape(float time, float lift, float poured, float deploy) {
        Vector3f[][] points = new Vector3f[COLUMNS + 1][ROWS + 1];
        float wind = Math.min(1.0F, lift / 45.0F);
        for (int i = 0; i <= COLUMNS; i++) {
            float u = i * 2.0F / COLUMNS - 1.0F;
            // Barra arredondada: o centro desce um pouco mais que as pontas
            float remaining = LiquidMetalMath.capeLength(u, deploy);
            float step = LENGTH * poured * remaining * (1.0F - 0.07F * u * u) / ROWS;
            float y = TOP_Y;
            // Ao ser recolhida, a capa encosta nas costas
            float z = Mth.lerp(remaining, 2.5F, BACK_Z);
            for (int j = 0; j <= ROWS; j++) {
                float t = j / (float) ROWS;
                float wave = Mth.sin(time * (0.09F + wind * 0.22F) - t * 4.5F + u * 0.8F);
                float angle = (4.0F + 5.0F * t + lift * (0.65F + 0.45F * t) + wave * t * (2.5F + 7.0F * wind))
                        * remaining * Mth.DEG_TO_RAD;
                float sin = Mth.sin(angle);
                float cos = Mth.cos(angle);
                if (j > 0) {
                    y += cos * step;
                    z += sin * step;
                }
                float spread = t * t * (3.0F - 2.0F * t) * 0.7F + t * 0.3F;
                float x = u * Mth.lerp(spread * remaining, TOP_HALF_WIDTH, BOTTOM_HALF_WIDTH)
                        * LiquidMetalMath.capeWidth(deploy);
                // Pregas que se aprofundam para baixo, sempre empurrando o tecido para longe do corpo
                float fold = (0.12F + 1.35F * t) * (0.5F + 0.5F * Mth.cos(foldPhase(u, t, time)));
                float ripple = t * (0.25F + 0.55F * wind) * (1.0F + Mth.sin(time * (0.15F + wind * 0.3F) + u * 2.4F - t * 7.0F));
                float shoulder = 0.35F * Mth.sin(Math.min(1.0F, t * 7.0F) * Mth.PI);
                float out = (fold + ripple + shoulder) * remaining;
                points[i][j] = new Vector3f(x, y - sin * out, z + cos * out);
            }
        }
        return points;
    }

    private static float foldPhase(float u, float t, float time) {
        return u * Mth.PI * 3.0F + Mth.sin(time * 0.05F + u * 1.7F) * 0.5F * t;
    }

    private static Vector3f[][] normals(Vector3f[][] p) {
        Vector3f[][] n = new Vector3f[COLUMNS + 1][ROWS + 1];
        for (int i = 0; i <= COLUMNS; i++) {
            for (int j = 0; j <= ROWS; j++) {
                Vector3f across = new Vector3f(p[Math.min(i + 1, COLUMNS)][j]).sub(p[Math.max(i - 1, 0)][j]);
                Vector3f down = new Vector3f(p[i][Math.min(j + 1, ROWS)]).sub(p[i][Math.max(j - 1, 0)]);
                n[i][j] = across.cross(down).normalize();
            }
        }
        return n;
    }

    private static void draw(PoseStack poseStack, VertexConsumer vc, Vector3f[][] p, Vector3f[][] n,
                             float offset, int light, float tint, float deploy) {
        Matrix4f pose = poseStack.last().pose();
        Matrix3f normal = poseStack.last().normal();
        for (int i = 0; i < COLUMNS; i++) {
            for (int j = 0; j < ROWS; j++) {
                if (molten(i, j, deploy) >= 0.0F) {
                    continue;
                }
                vertex(vc, pose, normal, p, n, i, j, offset, light, tint);
                vertex(vc, pose, normal, p, n, i, j + 1, offset, light, tint);
                vertex(vc, pose, normal, p, n, i + 1, j + 1, offset, light, tint);
                vertex(vc, pose, normal, p, n, i + 1, j, offset, light, tint);
            }
        }
    }

    /** Fase do metal no centro de uma célula da malha; negativa = a célula ainda é tecido. */
    private static float molten(int i, int j, float deploy) {
        return LiquidMetalMath.capeMolten((i + 0.5F) * 2.0F / COLUMNS - 1.0F, (j + 0.5F) / ROWS, deploy);
    }

    /** Células já derretidas: cromo líquido estufado nas duas faces do manto. */
    private static void liquid(PoseStack poseStack, VertexConsumer vc, Vector3f[][] p, Vector3f[][] n,
                               float deploy, float time, com.modtek.sovereign.energy.ForgedMetal metal) {
        Matrix4f pose = poseStack.last().pose();
        Matrix3f normal = poseStack.last().normal();
        int[][] corners = {{0, 0}, {0, 1}, {1, 1}, {1, 0}};
        for (int i = 0; i < COLUMNS; i++) {
            for (int j = 0; j < ROWS; j++) {
                float phase = molten(i, j, deploy);
                if (phase < 0.0F) {
                    continue;
                }
                for (int side = 1; side >= -1; side -= 2) {
                    for (int[] corner : corners) {
                        Vector3f point = p[i + corner[0]][j + corner[1]];
                        Vector3f dir = n[i + corner[0]][j + corner[1]];
                        float x = point.x, y = 24.0F - point.y, z = point.z;
                        int color = metal.tint(LiquidMetalMath.chrome(x, y, z, dir.x * side, -dir.y * side, dir.z * side,
                                phase, time, metal.glow()));
                        float swell = LiquidMetalMath.bulge(x, y, z, phase, time);
                        float offset = side > 0 ? swell : -THICKNESS - swell;
                        vc.vertex(pose,
                                        (point.x + dir.x * offset) / 16.0F,
                                        (point.y + dir.y * offset) / 16.0F,
                                        (point.z + dir.z * offset) / 16.0F)
                                .color((color >> 16) & 0xFF, (color >> 8) & 0xFF, color & 0xFF, 255)
                                .uv(0.5F, 0.5F)
                                .overlayCoords(OverlayTexture.NO_OVERLAY)
                                .uv2(LightTexture.FULL_BRIGHT)
                                .normal(normal, dir.x * side, dir.y * side, dir.z * side)
                                .endVertex();
                    }
                }
            }
        }
    }

    private static void vertex(VertexConsumer vc, Matrix4f pose, Matrix3f normal, Vector3f[][] p, Vector3f[][] n,
                               int i, int j, float offset, int light, float tint) {
        Vector3f point = p[i][j];
        Vector3f dir = n[i][j];
        float u = i / (float) COLUMNS;
        float t = j / (float) ROWS;
        // Sombra suave no fundo das pregas
        float depth = Math.min(1.0F, t * 2.5F);
        float ridge = 0.5F + 0.5F * Mth.cos(foldPhase(u * 2.0F - 1.0F, t, 0.0F));
        int shade = (int) (255.0F * tint * (1.0F - 0.16F * depth * (1.0F - ridge)));
        vc.vertex(pose,
                        (point.x + dir.x * offset) / 16.0F,
                        (point.y + dir.y * offset) / 16.0F,
                        (point.z + dir.z * offset) / 16.0F)
                .color(shade, shade, shade, 255)
                .uv(u, t)
                .overlayCoords(OverlayTexture.NO_OVERLAY)
                .uv2(light)
                .normal(normal, dir.x, dir.y, dir.z)
                .endVertex();
    }
}
