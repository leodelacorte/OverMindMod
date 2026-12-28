package com.modtek.sovereign.client;

import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;

/**
 * Modelo do jogador igual ao do jogo, com um passo a mais: as poses de voo do Soberano. A armadura e as
 * demais camadas copiam estes ângulos, então acompanham sozinhas.
 */
public class FlightPlayerModel extends PlayerModel<AbstractClientPlayer> {
    /** Jogador sendo desenhado no mundo agora; o braço em primeira pessoa não recebe pose. */
    static AbstractClientPlayer posing;

    public FlightPlayerModel(ModelPart root, boolean slim) {
        super(root, slim);
    }

    @Override
    public void setupAnim(AbstractClientPlayer player, float limbSwing, float limbSwingAmount, float ageInTicks,
                          float netHeadYaw, float headPitch) {
        super.setupAnim(player, limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch);
        if (player == posing) {
            FlightVisuals.pose(this, player, ageInTicks);
            float partial = net.minecraft.util.Mth.clamp(ageInTicks - player.tickCount, 0.0F, 1.0F);
            WeaponClient.pose(this, player, partial);
            SyringeFx.pose(this, player, partial);
        }
    }
}
