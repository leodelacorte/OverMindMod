package com.modtek.core.energy;

import net.minecraftforge.energy.EnergyStorage;

/**
 * Bateria interna das maquinas (Forge Energy, FE). So recebe de fora; a maquina gasta com {@link #consume(int)}.
 * {@code onChanged} marca o block entity como sujo para salvar.
 */
public class MachineEnergyStorage extends EnergyStorage {
    private final Runnable onChanged;

    public MachineEnergyStorage(int capacity, int maxReceive, Runnable onChanged) {
        super(capacity, maxReceive, 0);
        this.onChanged = onChanged;
    }

    @Override
    public int receiveEnergy(int maxReceive, boolean simulate) {
        int got = super.receiveEnergy(maxReceive, simulate);
        if (got > 0 && !simulate) {
            onChanged.run();
        }
        return got;
    }

    /** Gasta exatamente {@code amount} FE se houver; devolve false (sem gastar nada) se faltar. */
    public boolean consume(int amount) {
        if (energy < amount) {
            return false;
        }
        energy -= amount;
        onChanged.run();
        return true;
    }

    /** Muda a capacidade (ex.: placas da Peltier somam buffer). */
    public void setCapacity(int value) {
        capacity = Math.max(1, value);
        energy = Math.min(energy, capacity);
    }

    public void setStored(int value) {
        energy = Math.max(0, Math.min(capacity, value));
    }
}
