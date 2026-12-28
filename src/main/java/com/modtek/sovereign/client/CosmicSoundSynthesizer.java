package com.modtek.sovereign.client;

import com.modtek.sovereign.registry.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.sounds.SoundSource;

/** Sons que nascem no proprio cliente: o tiro da minigun e o metal se formando no corpo. */
public final class CosmicSoundSynthesizer {
    public static final int SND_GUN = 0, SND_VOID_SLASH = 7;

    private CosmicSoundSynthesizer() {}

    public static void play(int id, double x, double y, double z, float vol) {
        var level = Minecraft.getInstance().level;
        if (level == null) return;
        boolean gun = id == SND_GUN;
        level.playLocalSound(x, y, z, (gun ? ModSounds.IMPACT_METAL : ModSounds.LIQUID_POUR).get(), SoundSource.PLAYERS,
                gun ? vol * 0.6f : vol, (gun ? 1.7f : 1.3f) + level.random.nextFloat() * 0.2f, false);
    }
}
