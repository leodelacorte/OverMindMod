package com.modtek.core.client;

import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.model.BakedModelWrapper;
import net.minecraftforge.client.model.data.ModelData;
import net.minecraftforge.client.model.data.ModelProperty;
import net.minecraftforge.client.model.pipeline.QuadBakingVertexConsumer;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Vidro conectado: a moldura da textura (FRAME texels da borda) some no lado em que ha outro bloco do mesmo vidro,
 * e paredes grandes viram uma janela so. Cada face e montada em 3x3 pedacos da propria textura: a borda de um lado
 * ligado e trocada por uma faixa limpa do vidro, e o canto vira continuacao da moldura que sobrou.
 * Sem dependencia nova (Forge puro); as quads ficam em cache por face + 4 vizinhos.
 */
@OnlyIn(Dist.CLIENT)
public class ConnectedGlassModel extends BakedModelWrapper<BakedModel> {
    private static final ModelProperty<Integer> SAME = new ModelProperty<>();
    private final float B;                                // largura da moldura (fracao da textura): vidro 3 px, luminaria 6 px

    private final TextureAtlasSprite sprite;
    private TextureAtlasSprite clean;                     // <vidro>_ctm: vidro sem moldura (tools/texturas/gerar_vidro_limpo.py)
    private final Map<Integer, List<BakedQuad>> cache = new ConcurrentHashMap<>();

    public ConnectedGlassModel(BakedModel original) {
        this(original, 3);
    }

    /** @param borderPx largura da moldura na textura de 32 px (a parte que some entre blocos iguais) */
    public ConnectedGlassModel(BakedModel original, int borderPx) {
        super(original);
        this.B = borderPx / 32f;
        this.sprite = original.getParticleIcon(ModelData.EMPTY);
    }

    @Override
    public @NotNull ModelData getModelData(@NotNull BlockAndTintGetter level, @NotNull BlockPos pos, @NotNull BlockState state, @NotNull ModelData data) {
        int mask = 0;
        for (Direction d : Direction.values()) {
            if (level.getBlockState(pos.relative(d)).is(state.getBlock())) mask |= 1 << d.ordinal();
        }
        return data.derive().with(SAME, mask).build();
    }

    @Override
    public @NotNull List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, @NotNull RandomSource rand,
                                            @NotNull ModelData data, @Nullable RenderType type) {
        Integer mask = data.get(SAME);
        if (side == null || mask == null) return super.getQuads(state, side, rand, data, type);
        Direction[] ax = axes(side);                     // [direita, cima] da face, vista de fora
        int l = bit(mask, ax[0].getOpposite()), r = bit(mask, ax[0]), d = bit(mask, ax[1].getOpposite()), u = bit(mask, ax[1]);
        int key = side.ordinal() << 4 | l | r << 1 | d << 2 | u << 3;
        if (clean == null) {
            var id = sprite.contents().name();
            clean = net.minecraft.client.Minecraft.getInstance().getModelManager()
                    .getAtlas(net.minecraft.world.inventory.InventoryMenu.BLOCK_ATLAS)
                    .getSprite(new net.minecraft.resources.ResourceLocation(id.getNamespace(), id.getPath() + "_ctm"));
        }
        return cache.computeIfAbsent(key, k -> build(side, ax, l == 1, r == 1, d == 1, u == 1));
    }

    private static int bit(int mask, Direction d) {
        return mask >> d.ordinal() & 1;
    }

    /** Direita e cima da textura em cada face (como uma pessoa olhando a face de fora). */
    private static Direction[] axes(Direction side) {
        return switch (side) {
            case NORTH -> new Direction[]{Direction.WEST, Direction.UP};
            case SOUTH -> new Direction[]{Direction.EAST, Direction.UP};
            case EAST -> new Direction[]{Direction.NORTH, Direction.UP};
            case WEST -> new Direction[]{Direction.SOUTH, Direction.UP};
            case UP -> new Direction[]{Direction.EAST, Direction.NORTH};
            case DOWN -> new Direction[]{Direction.EAST, Direction.SOUTH};
        };
    }

    private List<BakedQuad> build(Direction side, Direction[] ax, boolean l, boolean r, boolean d, boolean u) {
        float[] cut = {0, B, 1 - B, 1};
        List<BakedQuad> out = new ArrayList<>(9);
        for (int i = 0; i < 3; i++) {
            for (int j = 0; j < 3; j++) {
                float s0 = cut[i], s1 = cut[i + 1], t0 = cut[j], t1 = cut[j + 1];
                // uv padrao: o mesmo pedaco da textura (v cresce para baixo: v = 1 - t)
                float us0 = s0, us1 = s1, vt0 = 1 - t1, vt1 = 1 - t0;
                TextureAtlasSprite tex = sprite;
                boolean hEdge = i == 0 ? l : i == 2 ? r : false;   // ligado na horizontal (esq/dir)
                boolean vEdge = j == 0 ? d : j == 2 ? u : false;   // ligado na vertical (baixo/cima)
                if (i != 1 && j == 1 && hEdge) tex = clean;                               // borda lateral -> vidro limpo
                if (j != 1 && i == 1 && vEdge) tex = clean;                               // borda de cima/baixo -> vidro limpo
                if (i != 1 && j != 1) {                                                    // cantos
                    if (hEdge && vEdge) tex = clean;
                    else if (hEdge) { us0 = .5f - B / 2; us1 = .5f + B / 2; }              // continua a moldura horizontal
                    else if (vEdge) { vt0 = .5f - B / 2; vt1 = .5f + B / 2; }              // continua a moldura vertical
                }
                out.add(quad(tex, side, ax, s0, s1, t0, t1, us0, us1, vt0, vt1));
            }
        }
        return out;
    }

    private BakedQuad quad(TextureAtlasSprite sprite, Direction side, Direction[] ax, float s0, float s1, float t0, float t1, float u0, float u1, float v0, float v1) {
        var n = side.getNormal();
        var rt = ax[0].getNormal();
        var up = ax[1].getNormal();
        float[][] st = {{s0, t1}, {s0, t0}, {s1, t0}, {s1, t1}};
        float[][] uv = {{u0, v0}, {u0, v1}, {u1, v1}, {u1, v0}};
        QuadBakingVertexConsumer.Buffered b = new QuadBakingVertexConsumer.Buffered();
        b.setSprite(sprite);
        b.setDirection(side);
        b.setShade(true);
        b.setHasAmbientOcclusion(true);
        for (int k = 0; k < 4; k++) {
            float s = st[k][0] - .5f, t = st[k][1] - .5f;
            float x = .5f + n.getX() * .5f + rt.getX() * s + up.getX() * t;
            float y = .5f + n.getY() * .5f + rt.getY() * s + up.getY() * t;
            float z = .5f + n.getZ() * .5f + rt.getZ() * s + up.getZ() * t;
            b.vertex(x, y, z);
            b.color(255, 255, 255, 255);
            b.uv(sprite.getU(uv[k][0] * 16), sprite.getV(uv[k][1] * 16));
            b.overlayCoords(0, 10);
            b.uv2(0, 0);
            b.normal(n.getX(), n.getY(), n.getZ());
            b.endVertex();
        }
        return b.getQuad();
    }
}
