package com.modtek.surgery;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

import com.modtek.core.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Estado persistido da Estacao de Cirurgia Avancada: guarda o corpo robotico vazio
 * posicionado para transferencia de consciencia.
 */
public class AdvancedSurgeryStationBlockEntity extends BlockEntity {
    public static final int TRANSFER_DURATION = 120;   // 6 segundos de cena ate a troca

    private boolean hasChassis;
    private String bodyId = PlayerBodyState.DEFAULT_BODY_ID;
    @Nullable
    private java.util.UUID transferringPlayer;
    private int transferTicks;
    /** So no cliente: ha transferencia em andamento (o arco corre rapido). */
    private boolean scanning;

    public AdvancedSurgeryStationBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.ADVANCED_SURGERY_STATION.get(), pos, state);
    }

    public boolean hasChassis() { return hasChassis; }
    public String bodyId() { return bodyId; }
    public boolean isTransferring() { return transferringPlayer != null; }
    public int transferTicks() { return transferTicks; }
    public boolean scanning() { return scanning; }

    private void sync() {
        if (level != null && !level.isClientSide) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 2);
    }

    /** O corpo humano deitado na mesa durante a cena (o dono dele), ou null. */
    @Nullable
    private java.util.UUID lying;
    /** A mente esta voltando para o humano. */
    private boolean returning;

    @Nullable
    public java.util.UUID lying() { return lying; }

    public void returning(boolean on, @Nullable java.util.UUID who) {
        returning = on;
        lying = who;
        sync();
    }

    /** Onde o corpo deita, em cima da mesa. */
    public net.minecraft.world.phys.Vec3 top() {
        return BodyBedBlock.area(getBlockState(), worldPosition).getCenter().with(net.minecraft.core.Direction.Axis.Y, worldPosition.getY() + 12.5 / 16);
    }

    /** Onde o paciente fica em pe durante a transferencia; null = ainda nao escolhido. */
    @Nullable
    private net.minecraft.world.phys.Vec3 spot;

    /** Cores e skin do chassi deitado, escolhidas na Estacao de Skin ligada; null = de fabrica. */
    @Nullable
    private PlayerBodyState.Skin look;

    public PlayerBodyState.Skin look() { return look == null ? PlayerBodyState.DEFAULT_SKIN : look; }

    public void setLook(PlayerBodyState.Skin s) {
        look = s;
        setChanged();
        sync();
    }

    /** O arco do scanner sobe acima do bloco. */
    @Override
    public net.minecraft.world.phys.AABB getRenderBoundingBox() {
        return BodyBedBlock.area(getBlockState(), worldPosition).inflate(1);
    }


    public void loadChassis(String id) {
        this.hasChassis = true;
        this.bodyId = (id == null || id.isBlank()) ? PlayerBodyState.DEFAULT_BODY_ID : id;
        setChanged();
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    public String consumeChassis() {
        String id = this.bodyId;
        this.hasChassis = false;
        this.look = null;
        this.bodyId = PlayerBodyState.DEFAULT_BODY_ID;
        this.transferringPlayer = null;
        this.transferTicks = 0;
        setChanged();
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
        return id;
    }

    @Nullable
    private java.util.UUID asked;
    private long askedUntil;

    /** Primeiro clique: so avisa. Verdadeiro no segundo clique do mesmo jogador, em ate 10 segundos. */
    public boolean confirm(java.util.UUID playerId, long now) {
        boolean ok = playerId.equals(asked) && now <= askedUntil;
        asked = ok ? null : playerId;
        askedUntil = now + 200L;
        return ok;
    }

    public boolean startTransfer(java.util.UUID playerId) {
        if (!hasChassis || transferringPlayer != null || playerId == null) return false;
        this.body = null;
        this.transferringPlayer = playerId;
        this.transferTicks = 0;
        this.spot = null;
        setChanged();
        sync();
        return true;
    }

    /** O corpo ja montado em que a mente vai entrar; null = o Chassi da maca. */
    @Nullable
    private java.util.UUID body;

    /** O corpo mais perto da maca que e deste jogador e esta livre. */
    @Nullable
    public com.modtek.robotics.AiAndroidEntity bodyNear(net.minecraft.world.entity.player.Player p) {
        if (level == null) return null;
        BlockPos booth = com.modtek.robotics.AndroidSkinStationBlockEntity.nearest(level, worldPosition, com.modtek.robotics.AndroidSkinStationBlockEntity.class);
        if (booth != null && level.getBlockEntity(booth) instanceof com.modtek.robotics.AndroidSkinStationBlockEntity s      // o corpo na cabine ligada vem primeiro
                && s.body() != null && s.body().ownerUuid() != null && s.body().isOwner(p) && s.body().pilot() == null) return s.body();
        return level.getEntitiesOfClass(com.modtek.robotics.AiAndroidEntity.class, new net.minecraft.world.phys.AABB(worldPosition).inflate(4),
                b -> b.isAlive() && b.ownerUuid() != null && b.isOwner(p) && b.pilot() == null).stream()
                .min(java.util.Comparator.comparingDouble(b -> b.distanceToSqr(worldPosition.getCenter()))).orElse(null);
    }

    /** Transferencia para um corpo que ja existe. */
    public boolean startTransfer(java.util.UUID playerId, com.modtek.robotics.AiAndroidEntity into) {
        if (transferringPlayer != null || playerId == null || into == null) return false;
        this.transferringPlayer = playerId;
        this.body = into.getUUID();
        this.transferTicks = 0;
        this.spot = null;
        setChanged();
        sync();
        return true;
    }

    public void cancelTransfer(net.minecraft.world.level.Level level, net.minecraft.network.chat.Component reason) {
        if (transferringPlayer == null) return;
        java.util.UUID oldId = transferringPlayer;
        lying = null;
        transferringPlayer = null;
        transferTicks = 0;
        setChanged();
        sync();
        if (level instanceof net.minecraft.server.level.ServerLevel sl) {
            var player = sl.getServer().getPlayerList().getPlayer(oldId);
            if (player != null) {
                SurgeryScene.stop(player);
                player.displayClientMessage(net.minecraft.network.chat.Component.translatable("text.modtek.advanced_surgery_station_block_entity.1", reason)
                        .withStyle(net.minecraft.ChatFormatting.RED), false);
            }
            com.modtek.core.ModSounds.play(sl, worldPosition, "alarm.warn", 0.6f, 0.9f);
            sl.sendParticles(net.minecraft.core.particles.ParticleTypes.SMOKE,
                    worldPosition.getX() + 0.5, worldPosition.getY() + 1.25, worldPosition.getZ() + 0.5,
                    10, 0.25, 0.2, 0.25, 0.02);
        }
    }

    public void serverTick(net.minecraft.world.level.Level level) {
        if (level.getGameTime() % 100 == 0 && getBlockState().getBlock() instanceof BodyBedBlock b) b.fill(level, getBlockState(), worldPosition);   // mesa de 1 bloco de um mundo antigo
        if (transferringPlayer == null || !(level instanceof net.minecraft.server.level.ServerLevel sl)) return;
        var player = sl.getServer().getPlayerList().getPlayer(transferringPlayer);
        if (player == null) {
            lying = null;
            transferringPlayer = null;
            transferTicks = 0;
            setChanged();
            sync();
            return;
        }
        if (!player.isAlive()) {
            cancelTransfer(sl, net.minecraft.network.chat.Component.translatable("message.modtek.transfer.gone"));
            return;
        }
        if (player.level() != sl) {
            cancelTransfer(sl, net.minecraft.network.chat.Component.translatable("message.modtek.transfer.world"));
            return;
        }
        if (PlayerBodyState.isSynthetic(player)) {
            cancelTransfer(sl, net.minecraft.network.chat.Component.translatable("message.modtek.transfer.already"));
            return;
        }
        if (player.distanceToSqr(worldPosition.getCenter()) > 36) {
            cancelTransfer(sl, net.minecraft.network.chat.Component.translatable("message.modtek.transfer.far"));
            return;
        }
        com.modtek.robotics.AiAndroidEntity into = body != null && sl.getEntity(body) instanceof com.modtek.robotics.AiAndroidEntity b ? b : null;
        if (body != null && (into == null || !into.isAlive() || into.pilot() != null || !into.isOwner(player) || into.distanceToSqr(worldPosition.getCenter()) > 121)) {
            cancelTransfer(sl, net.minecraft.network.chat.Component.translatable("ai.modtek.body.gone"));
            return;
        }
        if (into != null) into.hold(into.getYRot());
        if (spot == null) {                                                                  // primeiro tick: cada um no seu lugar, e a cena comeca
            player.stopRiding();
            spot = SurgeryScene.beside(player, worldPosition);
            if (into != null) {                                                              // com o corpo ja montado, quem deita na mesa e o humano
                lying = player.getUUID();
                sync();
            }
            SurgeryScene.show(player, into != null ? SurgeryScene.ENTER : SurgeryScene.TRANSFER, worldPosition, into != null ? into.position() : top(),
                    into != null ? Math.floorMod(Math.round(into.getYRot()), 360) : 0, TRANSFER_DURATION + SurgeryScene.WAKE);
        }
        SurgeryScene.hold(player, spot);
        transferTicks++;
        if (transferTicks > 60 && transferTicks % 2 == 0) {                                 // a mente a caminho, visivel para quem assiste de fora
            net.minecraft.world.phys.Vec3 a = into != null ? top().add(0, .3, 0) : player.getEyePosition(), b = into != null ? into.getEyePosition() : top().add(0, .3, 0);
            float k = (transferTicks - 60f) / (TRANSFER_DURATION - 60);
            net.minecraft.world.phys.Vec3 at = a.lerp(b, k).add(0, Math.sin(k * Math.PI) * .5, 0);
            for (var other : sl.players()) if (other != player) sl.sendParticles(other, net.minecraft.core.particles.ParticleTypes.END_ROD, false, at.x, at.y, at.z, 2, .05, .05, .05, 0.005);   // o paciente ve o filme
        }
        if (transferTicks % 10 == 0) {
            int pct = Math.min(100, Math.round(transferTicks * 100f / TRANSFER_DURATION));
            sl.sendParticles(net.minecraft.core.particles.ParticleTypes.ELECTRIC_SPARK,
                    worldPosition.getX() + 0.5, worldPosition.getY() + 1.25, worldPosition.getZ() + 0.5, 4, 0.25, 0.2, 0.25, 0.02);
            player.displayClientMessage(net.minecraft.network.chat.Component.translatable("text.modtek.advanced_surgery_station_block_entity.2", pct)
                    .withStyle(net.minecraft.ChatFormatting.AQUA), true);
        }
        if (transferTicks >= TRANSFER_DURATION) {
            net.minecraft.world.phys.Vec3 fell = player.position(), wake = into != null ? into.position()
                    : top();
            float yaw = into != null ? into.getYRot() : getBlockState().getValue(BodyBedBlock.FACING).toYRot();
            lying = null;
            if (into != null) {
                body = null;
                transferringPlayer = null;
                transferTicks = 0;
                setChanged();
                sync();
                BodyUnit.enter(player, into);
            } else {
                PlayerBodyState.Skin skin = look();
                String id = consumeChassis();
                PlayerBodyState.enterBody(player, id);
                PlayerBodyState.setSkin(player, skin);
            }
            OriginalBody.drop(player, fell, player.getYRot());                               // o de carne cai onde estava; a mente acorda no outro
            SurgeryScene.wakeAt(player, wake, yaw);
            com.modtek.core.ModSounds.play(sl, worldPosition, "surgery.done", 0.85f, 1.2f);
            for (var other : sl.players()) if (other != player) sl.sendParticles(other, net.minecraft.core.particles.ParticleTypes.END_ROD, false,
                    worldPosition.getX() + 0.5, worldPosition.getY() + 1.3, worldPosition.getZ() + 0.5, 18, 0.35, 0.35, 0.35, 0.04);
            player.displayClientMessage(net.minecraft.network.chat.Component.translatable("text.modtek.advanced_surgery_station_block_entity.3")
                    .withStyle(net.minecraft.ChatFormatting.AQUA), false);
            if (PlayerBodyState.lossEnabled()) player.displayClientMessage(net.minecraft.network.chat.Component.translatable(
                    "message.modtek.body.deadline", PlayerBodyState.decayTicks() / 1200L)
                    .withStyle(net.minecraft.ChatFormatting.GOLD), false);
        }
    }

    @Override
    protected void saveAdditional(@Nonnull CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putBoolean("HasChassis", hasChassis);
        tag.putString("BodyId", bodyId);
        if (look != null) tag.put("Look", look.save());
    }

    @Override
    public void load(@Nonnull CompoundTag tag) {
        super.load(tag);
        hasChassis = tag.getBoolean("HasChassis");
        look = tag.contains("Look") ? PlayerBodyState.Skin.load(tag.getCompound("Look")) : null;
        scanning = tag.getBoolean("Scanning");
        lying = tag.hasUUID("Lying") ? tag.getUUID("Lying") : null;
        if (tag.contains("BodyId")) bodyId = tag.getString("BodyId");
    }

    @Override
    public CompoundTag getUpdateTag() {
        CompoundTag tag = super.getUpdateTag();
        saveAdditional(tag);
        tag.putBoolean("Scanning", isTransferring() || returning);
        if (lying != null) tag.putUUID("Lying", lying);
        return tag;
    }

    @Override
    public void handleUpdateTag(CompoundTag tag) {
        load(tag);
    }

    @Nullable
    @Override
    public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getUpdatePacket() {
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
    }
}
