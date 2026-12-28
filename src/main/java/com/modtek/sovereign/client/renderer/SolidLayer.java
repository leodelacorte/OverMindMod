package com.modtek.sovereign.client.renderer;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.Util;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;

import java.util.function.Function;

/**
 * A mesma camada de cor por vértice do texto do jogo, mas sem descartar o verso. As peças desenhadas pelo mod
 * (casulo, seringa, chip, líquidos) iam duas vezes para a placa de vídeo, uma em cada sentido; aqui basta uma.
 */
public final class SolidLayer extends RenderType {
    private static final Function<ResourceLocation, RenderType> LAYER = Util.memoize(texture -> create(
            "technocosmos_solid", DefaultVertexFormat.POSITION_COLOR_TEX_LIGHTMAP, VertexFormat.Mode.QUADS, 1536, false, false,
            CompositeState.builder()
                    .setShaderState(RENDERTYPE_TEXT_SHADER)
                    .setTextureState(new TextureStateShard(texture, false, false))
                    .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                    .setLightmapState(LIGHTMAP)
                    .setCullState(NO_CULL)
                    .createCompositeState(false)));

    /** Nunca é instanciada: a herança só dá acesso às peças de montagem de um tipo de render. */
    private SolidLayer() {
        super("technocosmos_unused_solid", DefaultVertexFormat.POSITION_COLOR_TEX_LIGHTMAP, VertexFormat.Mode.QUADS, 256, false,
                false, () -> {
                }, () -> {
                });
    }

    public static RenderType of(ResourceLocation texture) {
        return LAYER.apply(texture);
    }
}
