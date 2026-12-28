package com.modtek.powers.photonic;

import com.modtek.core.ModBlockEntities;
import com.modtek.datacenter.DataNetwork;
import com.modtek.simulation.SimTarget;
import com.modtek.simulation.Simulation;
import com.modtek.simulation.SimulationManager;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;

/**
 * A cada segundo, com redstone: mede quantos blocos a forma tem, paga 1 foton por bloco dos Prismas da mesma rede
 * de dados e renova a Luz Solida por 3 s (ao perder energia/redstone a forma some sozinha em ate 3 s).
 * Limite de tamanho = GPU da rede ({@link DataNetwork#gpuLimit}).
 */
public class LightLoomBlockEntity extends BlockEntity implements SimTarget {
    public static final int OK = 0, NO_SIM = 1, TOO_BIG = 2, NO_PHOTONS = 3, OFF = 4;
    private String simId = "";
    private int rotation, status = NO_SIM, lastCost;
    private boolean conveyor;

    public LightLoomBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.LIGHT_LOOM.get(), pos, state);
    }

    public boolean conveyor() {
        return conveyor;
    }

    public void toggleConveyor() {
        conveyor = !conveyor;
        setChanged();
    }

    @Override
    public void select(String id, int rot) {
        simId = id == null ? "" : id;
        rotation = Math.floorMod(rot, 4);
        setChanged();
    }

    private BlockPos worldOf(BlockPos local) {
        int x = local.getX(), z = local.getZ();
        int rx = switch (rotation) { case 1 -> -z; case 2 -> -x; case 3 -> z; default -> x; };
        int rz = switch (rotation) { case 1 -> x; case 2 -> -z; case 3 -> -x; default -> z; };
        return worldPosition.offset(rx, local.getY() + 1, rz);
    }

    public Component statusLine() {
        return Component.translatable("message.modtek.loom.status." + status, lastCost).withStyle(status == OK ? ChatFormatting.GOLD : ChatFormatting.RED);
    }

    void serverTick(Level level) {
        if (level.getGameTime() % 20 != 0) return;
        status = work(level);
        boolean on = status == OK;
        if (getBlockState().getValue(LightLoomBlock.ACTIVE) != on) {
            level.setBlock(worldPosition, getBlockState().setValue(LightLoomBlock.ACTIVE, on), Block.UPDATE_ALL);
        }
    }

    private int work(Level level) {
        Simulation sim = SimulationManager.byId(simId).orElse(null);
        if (sim == null) return NO_SIM;
        int limit = DataNetwork.gpuLimit(DataNetwork.scan(level, worldPosition));
        if (Math.max(sim.size().getX(), Math.max(sim.size().getY(), sim.size().getZ())) > limit) return TOO_BIG;
        int cost = sim.blocks().size();
        lastCost = cost;
        List<PhotonPrismBlockEntity> prisms = new ArrayList<>();
        int available = 0;
        for (BlockPos p : DataNetwork.nodes(level, worldPosition)) {
            if (level.getBlockEntity(p) instanceof PhotonPrismBlockEntity pr) {
                prisms.add(pr);
                available += pr.photons();
            }
        }
        if (available < cost) return NO_PHOTONS;
        int left = cost;
        for (PhotonPrismBlockEntity pr : prisms) {
            left -= pr.draw(left);
            if (left <= 0) break;
        }
        Direction face = getBlockState().getValue(LightLoomBlock.FACING);
        SolidLightBlock.Kind kind = conveyor ? SolidLightBlock.Kind.flowing(face) : SolidLightBlock.Kind.SOLID;
        boolean any = false;
        for (Simulation.Block b : sim.blocks()) any |= SolidLightBlock.weave(level, worldOf(b.pos()), kind, 60, null);
        if (any && level.getGameTime() % 100 == 0) {
            level.playSound(null, worldPosition, com.modtek.core.ModSounds.get("photonic.weave"), SoundSource.BLOCKS, 0.4f, 1.2f);
        }
        return OK;
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putString("Sim", simId);
        tag.putInt("Rot", rotation);
        tag.putBoolean("Conveyor", conveyor);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        simId = tag.getString("Sim");
        rotation = tag.getInt("Rot");
        conveyor = tag.getBoolean("Conveyor");
    }
}
