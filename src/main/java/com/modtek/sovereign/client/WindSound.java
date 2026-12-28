package com.modtek.sovereign.client;

import net.minecraft.client.Minecraft;
import net.minecraft.sounds.SoundSource;
import org.lwjgl.openal.AL10;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Random;

/** Vento do voo, sintetizado em um laço contínuo cujo volume e tom seguem a velocidade. */
final class WindSound {
    private static final int RATE = 44100;
    private static int source;
    private static int buffer;
    private static float gain;

    private WindSound() {
    }

    static void update(float volume, float pitch) {
        try {
            gain += (volume - gain) * 0.15F;
            if (volume <= 0.0F && gain < 0.01F) {
                gain = 0.0F;
                if (source != 0 && AL10.alIsSource(source)) {
                    AL10.alSourcePause(source);
                }
                return;
            }
            ensure();
            if (source == 0) {
                return;
            }
            float master = Minecraft.getInstance().options.getSoundSourceVolume(SoundSource.PLAYERS);
            AL10.alSourcef(source, AL10.AL_GAIN, gain * master);
            AL10.alSourcef(source, AL10.AL_PITCH, pitch);
            if (AL10.alGetSourcei(source, AL10.AL_SOURCE_STATE) != AL10.AL_PLAYING) {
                AL10.alSourcePlay(source);
            }
        } catch (Throwable ignored) {
            source = 0;
        }
    }

    /** Cria (ou recria, se o motor de som reiniciou) a fonte presa ao ouvinte. */
    private static void ensure() {
        if (source != 0 && AL10.alIsSource(source) && AL10.alIsBuffer(buffer)) {
            return;
        }
        short[] samples = synth();
        ByteBuffer pcm = ByteBuffer.allocateDirect(samples.length * 2).order(ByteOrder.nativeOrder());
        for (short s : samples) {
            pcm.putShort(s);
        }
        pcm.flip();
        buffer = AL10.alGenBuffers();
        AL10.alBufferData(buffer, AL10.AL_FORMAT_MONO16, pcm, RATE);
        source = AL10.alGenSources();
        AL10.alSourcei(source, AL10.AL_BUFFER, buffer);
        AL10.alSourcei(source, AL10.AL_LOOPING, AL10.AL_TRUE);
        AL10.alSourcei(source, AL10.AL_SOURCE_RELATIVE, AL10.AL_TRUE);
        AL10.alSource3f(source, AL10.AL_POSITION, 0.0F, 0.0F, 0.0F);
    }

    /** Ruído filtrado com rajadas; o fim é misturado ao começo para o laço não estalar. */
    private static short[] synth() {
        int length = RATE * 3;
        int blend = RATE / 4;
        double[] raw = new double[length + blend];
        Random random = new Random(11L);
        double low = 0.0D, mid = 0.0D;
        for (int i = 0; i < raw.length; i++) {
            double noise = random.nextDouble() * 2.0D - 1.0D;
            low += (noise - low) * 0.025D;
            mid += (noise - mid) * 0.16D;
            double t = i / (double) RATE;
            double gust = 1.0D + 0.22D * Math.sin(t * 2.0D * Math.PI * 2.0D / 3.0D) + 0.12D * Math.sin(t * 2.0D * Math.PI * 7.0D / 3.0D);
            raw[i] = (low * 3.2D + (mid - low) * 0.9D) * gust;
        }
        short[] out = new short[length];
        for (int i = 0; i < length; i++) {
            double value = raw[i];
            if (i < blend) {
                double mix = i / (double) blend;
                value = raw[i] * mix + raw[length + i] * (1.0D - mix);
            }
            out[i] = (short) Math.round(Math.tanh(value) * 24000.0D);
        }
        return out;
    }
}
