package com.modtek.robotics;

import java.util.Optional;
import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Entidade Drone Construtor 3D:
 * - Voa suavemente ate o proximo bloco da obra e dispara um feixe laser ciano ate o alvo.
 * - Sem gravidade, imune a fogo/queda, leve para o servidor.
 */
public class AiDroneEntity extends Entity {
    private static final EntityDataAccessor<Optional<BlockPos>> DOCK_POS =
            SynchedEntityData.defineId(AiDroneEntity.class, EntityDataSerializers.OPTIONAL_BLOCK_POS);
    private static final EntityDataAccessor<Optional<BlockPos>> TARGET_POS =
            SynchedEntityData.defineId(AiDroneEntity.class, EntityDataSerializers.OPTIONAL_BLOCK_POS);
    private static final EntityDataAccessor<Boolean> LASER_ON =
            SynchedEntityData.defineId(AiDroneEntity.class, EntityDataSerializers.BOOLEAN);

    private static final EntityDataAccessor<net.minecraft.world.item.ItemStack> CARRY =
            SynchedEntityData.defineId(AiDroneEntity.class, EntityDataSerializers.ITEM_STACK);

    public float rotorAngle = 0f, prevRotorAngle = 0f;
    /** Cliente: para onde o nariz aponta e quanto esta inclinado para frente (graus). */
    public float heading, prevHeading, tilt, prevTilt;

    public AiDroneEntity(EntityType<? extends AiDroneEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    @Override
    protected void defineSynchedData() {
        entityData.define(DOCK_POS, Optional.empty());
        entityData.define(TARGET_POS, Optional.empty());
        entityData.define(LASER_ON, false);
        entityData.define(CARRY, net.minecraft.world.item.ItemStack.EMPTY);
    }

    public void setDockPos(BlockPos pos) { entityData.set(DOCK_POS, Optional.of(pos.immutable())); }
    public void setTargetPos(@Nullable BlockPos pos) { entityData.set(TARGET_POS, Optional.ofNullable(pos).map(BlockPos::immutable)); }
    public void setLaserOn(boolean on) { entityData.set(LASER_ON, on); }

    /** Bloco que aparece nos ganchos enquanto constroi. */
    public void setCarried(net.minecraft.world.item.ItemStack s) { entityData.set(CARRY, s.isEmpty() ? net.minecraft.world.item.ItemStack.EMPTY : s.copyWithCount(1)); }
    public net.minecraft.world.item.ItemStack carried() { return entityData.get(CARRY); }

    @Nullable public BlockPos dockPos() { return entityData.get(DOCK_POS).orElse(null); }
    @Nullable public BlockPos targetPos() { return entityData.get(TARGET_POS).orElse(null); }
    public boolean laserOn() { return entityData.get(LASER_ON); }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            prevRotorAngle = rotorAngle;
            rotorAngle += 47f;
            if (rotorAngle > 36000f) {
                rotorAngle -= 36000f;
                prevRotorAngle -= 36000f;
            }
            if (tickCount % 34 == 1) {
                net.minecraft.sounds.SoundEvent hum = com.modtek.core.ModSounds.get("drone.hover");
                if (hum != null) level().playLocalSound(getX(), getY(), getZ(), hum, net.minecraft.sounds.SoundSource.NEUTRAL, 0.25f + tilt * 0.01f, 0.95f + tilt * 0.01f, false);
            }
            prevHeading = heading;
            prevTilt = tilt;
            double dx = getX() - xo, dz = getZ() - zo, v = Math.sqrt(dx * dx + dz * dz);
            BlockPos look = targetPos();
            if (v > 0.03) heading = net.minecraft.util.Mth.approachDegrees(heading, (float) Math.toDegrees(Math.atan2(-dx, dz)), 14f);
            else if (look == null) heading += 0.6f;
            tilt += ((float) Math.min(28, v * 70) - tilt) * 0.2f;
            return;
        }
        if (client != null) {
            deliver();
            return;
        }
        BlockPos home = dockPos();                             // sobra de mundo antigo ou estacao quebrada: some
        if (home == null || level().isLoaded(home) && !(level().getBlockEntity(home) instanceof DroneDockBlockEntity dk && dk.owns(this))) {
            discard();
            return;
        }
        // Fly smoothly toward target (or hover above dock)
        BlockPos goal = targetPos();
        Vec3 dest;
        if (goal != null) {
            dest = new Vec3(goal.getX() + 0.5, goal.getY() + 2.2, goal.getZ() + 0.5);
        } else {
            BlockPos dock = dockPos();
            if (dock == null || !level().isLoaded(dock) || !(level().getBlockEntity(dock) instanceof DroneDockBlockEntity)) {
                discard();
                return;
            }
            dest = new Vec3(dock.getX() + 0.5, dock.getY() + 1.35 + Math.sin(tickCount * 0.1) * 0.1, dock.getZ() + 0.5);
        }
        Vec3 cur = position();
        Vec3 next = cur.add(dest.subtract(cur).scale(0.22));
        setPos(next.x, next.y, next.z);
    }

    // ------------------------------------------------------------------ entrega do mercado
    @Nullable private java.util.UUID client;
    private boolean leaving;

    /** Vira entregador: voa ate o jogador, entrega o que o mercado guarda para ele e vai embora. A encomenda nao viaja aqui dentro. */
    public void courier(java.util.UUID player, net.minecraft.world.item.ItemStack shown) {
        client = player;
        setCarried(shown);
    }

    private void deliver() {
        net.minecraft.server.level.ServerPlayer p = getServer() == null ? null : getServer().getPlayerList().getPlayer(client);
        if (tickCount > 1200 || p == null || p.level() != level()) {
            discard();
            return;
        }
        Vec3 to = leaving ? position().add(0, 6, 3) : p.position().add(0, 2.2, 0), way = to.subtract(position());
        double far = way.length();
        setPos(position().add(way.scale(Math.min(1, 0.6 / Math.max(0.01, far)))));
        if (!leaving && far < 1.2) {
            leaving = true;
            tickCount = 1140;                                                          // sobe por 3 s e some
            setCarried(net.minecraft.world.item.ItemStack.EMPTY);
            com.modtek.ai.MarketData.get(getServer()).deliver(p);
        }
    }

    @Override
    public boolean shouldBeSaved() {
        return client == null && super.shouldBeSaved();
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        if (tag.contains("Dock")) setDockPos(BlockPos.of(tag.getLong("Dock")));
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        BlockPos d = dockPos();
        if (d != null) tag.putLong("Dock", d.asLong());
    }
}
