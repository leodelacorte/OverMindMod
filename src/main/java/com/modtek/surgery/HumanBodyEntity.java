package com.modtek.surgery;

import com.modtek.core.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraftforge.network.NetworkHooks;

import java.util.Optional;
import java.util.UUID;

/** Corpo humano sem a mente, caido no chao com a skin do dono. O dono pega com Shift + clique direito. */
public class HumanBodyEntity extends Entity {
    private static final EntityDataAccessor<Optional<UUID>> OWNER = SynchedEntityData.defineId(HumanBodyEntity.class, EntityDataSerializers.OPTIONAL_UUID);
    private static final EntityDataAccessor<String> NAME = SynchedEntityData.defineId(HumanBodyEntity.class, EntityDataSerializers.STRING);
    /** Acabou de perder a mente: o cliente mostra ele tombando. */
    private static final EntityDataAccessor<Boolean> FALLING = SynchedEntityData.defineId(HumanBodyEntity.class, EntityDataSerializers.BOOLEAN);
    private UUID token = Util.NIL_UUID;

    public HumanBodyEntity(EntityType<? extends HumanBodyEntity> type, Level level) { super(type, level); }

    void setup(UUID owner, String name, UUID token) {
        entityData.set(OWNER, Optional.of(owner));
        entityData.set(NAME, name);
        this.token = token;
    }

    void fall() { entityData.set(FALLING, true); }

    public UUID token() { return token; }
    public UUID owner() { return entityData.get(OWNER).orElse(Util.NIL_UUID); }
    public String ownerName() { return entityData.get(NAME); }
    public boolean falling() { return entityData.get(FALLING); }

    @Override
    protected void defineSynchedData() {
        entityData.define(OWNER, Optional.empty());
        entityData.define(NAME, "");
        entityData.define(FALLING, false);
    }

    @Override
    public void tick() {
        super.tick();
        if (!isNoGravity()) setDeltaMovement(getDeltaMovement().add(0, isInWater() ? -.01 : -.04, 0));
        move(MoverType.SELF, getDeltaMovement());
        double drag = onGround() ? .5 : .95;
        setDeltaMovement(getDeltaMovement().multiply(drag, .98, drag));
        if (level().isClientSide) return;
        if (tickCount == 12 && falling()) ModSounds.play(level(), blockPosition(), "build.place", 0.5f, 0.6f);
        if (tickCount == 40) entityData.set(FALLING, false);
        if (tickCount % 20 != 0 || level().getServer() == null) return;
        var owner = level().getServer().getPlayerList().getPlayer(owner());                      // dono fora do servidor: espera
        if (owner != null && !OriginalBody.valid(owner, token)) discard();
    }

    /** Caiu no vazio: volta para os pes do dono em vez de se perder. */
    @Override
    protected void onBelowWorld() {
        if (level().getServer() == null) return;
        var o = level().getServer().getPlayerList().getPlayer(owner());
        if (o == null) {
            setDeltaMovement(0, 0, 0);
            setNoGravity(true);
            setPos(getX(), level().getMinBuildHeight(), getZ());
            return;
        }
        if (OriginalBody.valid(o, token)) OriginalBody.place(o.level(), o.position(), o.getYRot(), owner(), ownerName(), token);
        discard();
    }

    @Override
    public InteractionResult interact(Player p, InteractionHand hand) {
        if (level().isClientSide) return InteractionResult.SUCCESS;
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (!p.getUUID().equals(owner())) {
            p.displayClientMessage(Component.translatable("message.modtek.human_body.not_yours", ownerName()).withStyle(ChatFormatting.RED), true);
        } else if (!p.isShiftKeyDown()) {
            p.displayClientMessage(Component.translatable("message.modtek.human_body.hint").withStyle(ChatFormatting.AQUA), true);
        } else {
            ItemStack s = OriginalBody.item(owner(), ownerName(), token);
            if (p.getMainHandItem().isEmpty()) p.setItemInHand(InteractionHand.MAIN_HAND, s);
            else if (!p.getInventory().add(s)) {
                p.displayClientMessage(Component.translatable("message.modtek.human_body.full").withStyle(ChatFormatting.GOLD), true);
                return InteractionResult.CONSUME;
            }
            ModSounds.play(level(), blockPosition(), "mechanical_arm.grab", 0.6f, 0.8f);
            p.displayClientMessage(Component.translatable("message.modtek.human_body.taken").withStyle(ChatFormatting.AQUA), true);
            discard();
        }
        return InteractionResult.CONSUME;
    }

    @Override
    public boolean isPickable() { return !isRemoved(); }

    @Override
    public boolean hurt(DamageSource src, float amount) { return false; }

    @Override
    public boolean isInvulnerableTo(DamageSource src) { return true; }

    @Override
    protected void readAdditionalSaveData(CompoundTag t) {
        if (t.hasUUID("Owner")) entityData.set(OWNER, Optional.of(t.getUUID("Owner")));
        entityData.set(NAME, t.getString("Name"));
        if (t.hasUUID("Token")) token = t.getUUID("Token");
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag t) {
        t.putUUID("Owner", owner());
        t.putString("Name", ownerName());
        t.putUUID("Token", token);
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() { return NetworkHooks.getEntitySpawningPacket(this); }
}
