package com.modtek.machines.shaping;

import com.modtek.core.ModBlockEntities;
import com.modtek.machines.shaping.ShapingKind;
import com.modtek.machines.shaping.ShapingMachineBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;

/** Logica de maquina em {@link ShapingMachineBlockEntity}; aqui so a animacao da cabeca (bate na frequencia). */
public class ResonantHammerBlockEntity extends ShapingMachineBlockEntity {
    private float phase, prevPhase;

    public ResonantHammerBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.RESONANT_HAMMER.get(), pos, state);
    }

    @Override
    public ShapingKind kind() {
        return ShapingKind.HAMMER;
    }

    @Override
    protected void animate() {
        prevPhase = phase;
        phase += speed * 0.28f;
        if (level != null && level.isClientSide && speed > 0.3f && (int) (phase / Mth.PI) != (int) (prevPhase / Mth.PI)) {
            level.addParticle(com.modtek.core.ModParticles.SOUND_RING.get(), worldPosition.getX() + .5, worldPosition.getY() + .62, worldPosition.getZ() + .5, 0, 0, 0);
            var rnd = level.random;                                             // a batida solta lasca, faisca e poeira para os lados
            boolean metal = shown().is(net.minecraftforge.common.Tags.Items.INGOTS);
            for (int i = 0; i < 9; i++) {
                double a = rnd.nextDouble() * Math.PI * 2, v = .05 + rnd.nextDouble() * .09;
                level.addParticle(metal ? i % 3 == 0 ? net.minecraft.core.particles.ParticleTypes.LAVA : com.modtek.core.ModParticles.METAL_CHIP.get()
                                : new net.minecraft.core.particles.ItemParticleOption(net.minecraft.core.particles.ParticleTypes.ITEM, shown().isEmpty() ? net.minecraft.world.item.Items.GRAVEL.getDefaultInstance() : shown()),
                        worldPosition.getX() + .5 + Math.cos(a) * .2, worldPosition.getY() + .7, worldPosition.getZ() + .5 + Math.sin(a) * .2, Math.cos(a) * v, .1, Math.sin(a) * v);
            }
        }
    }

    /** Altura da cabeca em pixels (0 = encostada no cristal, 6,5 = levantada). */
    public float headLift(float pt) {
        float t = Mth.lerp(pt, prevPhase, phase) / Mth.PI % 1f;                      // sobe devagar, para um instante e despenca
        float k = t < .62f ? 1f - (1f - t / .62f) * (1f - t / .62f) : t < .74f ? 1f : 1f - (t - .74f) * (t - .74f) / .0676f;
        return Mth.clamp(k, 0f, 1f) * 6.5f;
    }

    /** A torre passa do bloco: sem isto ela some quando a base sai da tela. */
    @Override
    public net.minecraft.world.phys.AABB getRenderBoundingBox() { return new net.minecraft.world.phys.AABB(worldPosition).expandTowards(0, 1, 0); }

    @Override
    protected String soundId() {
        return "resonant_hammer";
    }
}
