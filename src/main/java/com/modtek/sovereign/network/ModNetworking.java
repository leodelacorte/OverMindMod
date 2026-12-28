package com.modtek.sovereign.network;

import com.modtek.ModTek;
import com.modtek.sovereign.artillery.ArtilleryServer;
import com.modtek.sovereign.client.SovereignFx;
import com.modtek.sovereign.energy.MetalCosts;
import com.modtek.sovereign.energy.MetalReserve;
import com.modtek.sovereign.event.SovereignCrash;
import com.modtek.sovereign.item.SovereignArmorItem;
import com.modtek.sovereign.registry.ModItems;
import com.modtek.sovereign.registry.ModSounds;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/** Canal de rede exclusivo da armadura Sovereign e das seringas (separado do canal principal do ModTek). */
public final class ModNetworking {
    private static final String PROTOCOL = "2";
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(ModTek.MOD_ID, "sovereign"),
            () -> PROTOCOL,
            PROTOCOL::equals,
            PROTOCOL::equals
    );

    private static int nextId = 0;

    private ModNetworking() {
    }

    public static void register() {
        CHANNEL.messageBuilder(ToggleMaskPacket.class, nextId++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(ToggleMaskPacket::encode).decoder(ToggleMaskPacket::decode).consumerMainThread(ToggleMaskPacket::handle).add();
        CHANNEL.messageBuilder(ToggleCapePacket.class, nextId++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(ToggleCapePacket::encode).decoder(ToggleCapePacket::decode).consumerMainThread(ToggleCapePacket::handle).add();
        CHANNEL.messageBuilder(ToggleArmorPacket.class, nextId++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(ToggleArmorPacket::encode).decoder(ToggleArmorPacket::decode).consumerMainThread(ToggleArmorPacket::handle).add();
        CHANNEL.messageBuilder(CrashPacket.class, nextId++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(CrashPacket::encode).decoder(CrashPacket::decode).consumerMainThread(CrashPacket::handle).add();
        CHANNEL.messageBuilder(SonicBoomPacket.class, nextId++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(SonicBoomPacket::encode).decoder(SonicBoomPacket::decode).consumerMainThread(SonicBoomPacket::handle).add();
        CHANNEL.messageBuilder(FlightActionPacket.class, nextId++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(FlightActionPacket::encode).decoder(FlightActionPacket::decode).consumerMainThread(FlightActionPacket::handle).add();
        CHANNEL.messageBuilder(FlightFxPacket.class, nextId++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(FlightFxPacket::encode).decoder(FlightFxPacket::decode).consumerMainThread(FlightFxPacket::handle).add();
        CHANNEL.messageBuilder(WeaponSelectPacket.class, nextId++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(WeaponSelectPacket::encode).decoder(WeaponSelectPacket::decode).consumerMainThread(WeaponSelectPacket::handle).add();
        CHANNEL.messageBuilder(WeaponTriggerPacket.class, nextId++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(WeaponTriggerPacket::encode).decoder(WeaponTriggerPacket::decode).consumerMainThread(WeaponTriggerPacket::handle).add();
        CHANNEL.messageBuilder(ArtilleryFxPacket.class, nextId++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(ArtilleryFxPacket::encode).decoder(ArtilleryFxPacket::decode).consumerMainThread(ArtilleryFxPacket::handle).add();
        CHANNEL.messageBuilder(PerkActionPacket.class, nextId++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(PerkActionPacket::encode).decoder(PerkActionPacket::decode).consumerMainThread(PerkActionPacket::handle).add();
        CHANNEL.messageBuilder(MetalHeartsPacket.class, nextId++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(MetalHeartsPacket::encode).decoder(MetalHeartsPacket::decode).consumerMainThread(MetalHeartsPacket::handle).add();
        CHANNEL.messageBuilder(SyncCosmicVfxPacket.class, nextId++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(SyncCosmicVfxPacket::encode).decoder(SyncCosmicVfxPacket::decode).consumerMainThread(SyncCosmicVfxPacket::handle).add();
        CHANNEL.messageBuilder(FxPacket.class, nextId++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(FxPacket::encode).decoder(FxPacket::decode).consumerMainThread(FxPacket::handle).add();
    }

    public static void sendToServer(Object msg) {
        CHANNEL.sendToServer(msg);
    }

    public static void sendToPlayer(ServerPlayer player, Object msg) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), msg);
    }

    public static void sendToTrackingAndSelf(ServerPlayer player, Object msg) {
        CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> player), msg);
    }

    public static void sendToTracking(Entity entity, Object msg) {
        CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> entity), msg);
    }

    public record CrashPacket(float speed) {
        public static void encode(CrashPacket msg, FriendlyByteBuf buf) { buf.writeFloat(msg.speed); }
        public static CrashPacket decode(FriendlyByteBuf buf) { return new CrashPacket(buf.readFloat()); }
        public static void handle(CrashPacket msg, Supplier<NetworkEvent.Context> ctx) {
            ctx.get().enqueueWork(() -> {
                ServerPlayer player = ctx.get().getSender();
                if (player != null) SovereignCrash.trigger(player, msg.speed);
            });
            ctx.get().setPacketHandled(true);
        }
    }

    public record ToggleMaskPacket() {
        public static void encode(ToggleMaskPacket msg, FriendlyByteBuf buf) {}
        public static ToggleMaskPacket decode(FriendlyByteBuf buf) { return new ToggleMaskPacket(); }
        public static void handle(ToggleMaskPacket msg, Supplier<NetworkEvent.Context> ctx) {
            ctx.get().enqueueWork(() -> {
                ServerPlayer player = ctx.get().getSender();
                if (player == null || com.modtek.surgery.BodyArmor.isBody(player)) return;            // o corpo robotico nao tem armadura para recolher
                ItemStack head = com.modtek.surgery.BodyArmor.part(player, EquipmentSlot.HEAD);
                if (head.getItem() instanceof SovereignArmorItem) {
                    boolean next = !head.getOrCreateTag().getBoolean(SovereignArmorItem.TAG_MASK_OPEN);
                    head.getOrCreateTag().putBoolean(SovereignArmorItem.TAG_MASK_OPEN, next);
                    player.displayClientMessage((next ? Component.translatable("text.modtek.mod_networking.1") : Component.translatable("text.modtek.mod_networking.2")), true);
                }
            });
            ctx.get().setPacketHandled(true);
        }
    }

    public record ToggleCapePacket() {
        public static void encode(ToggleCapePacket msg, FriendlyByteBuf buf) {}
        public static ToggleCapePacket decode(FriendlyByteBuf buf) { return new ToggleCapePacket(); }
        public static void handle(ToggleCapePacket msg, Supplier<NetworkEvent.Context> ctx) {
            ctx.get().enqueueWork(() -> {
                ServerPlayer player = ctx.get().getSender();
                if (player == null || com.modtek.surgery.BodyArmor.isBody(player)) return;            // o corpo robotico nao tem armadura para recolher
                ItemStack chest = com.modtek.surgery.BodyArmor.part(player, EquipmentSlot.CHEST);
                if (!chest.is(ModItems.SOVEREIGN_CHESTPLATE.get())) return;
                boolean next = !chest.getOrCreateTag().getBoolean(SovereignArmorItem.TAG_CAPE_RETRACTED);
                chest.getOrCreateTag().putBoolean(SovereignArmorItem.TAG_CAPE_RETRACTED, next);
                player.displayClientMessage((next ? Component.translatable("text.modtek.mod_networking.3") : Component.translatable("text.modtek.mod_networking.4")), true);
            });
            ctx.get().setPacketHandled(true);
        }
    }

    public record ToggleArmorPacket() {
        public static void encode(ToggleArmorPacket msg, FriendlyByteBuf buf) {}
        public static ToggleArmorPacket decode(FriendlyByteBuf buf) { return new ToggleArmorPacket(); }
        public static void handle(ToggleArmorPacket msg, Supplier<NetworkEvent.Context> ctx) {
            ctx.get().enqueueWork(() -> {
                ServerPlayer player = ctx.get().getSender();
                if (player == null || com.modtek.surgery.BodyArmor.isBody(player)) return;            // o corpo robotico nao tem armadura para recolher
                List<ItemStack> worn = new ArrayList<>();
                for (ItemStack stack : com.modtek.surgery.BodyArmor.parts(player)) {
                    if (stack.getItem() instanceof SovereignArmorItem) worn.add(stack);
                }
                if (worn.isEmpty()) return;
                boolean hide = worn.stream().anyMatch(
                        stack -> !stack.getOrCreateTag().getBoolean(SovereignArmorItem.TAG_HIDDEN));
                worn.forEach(stack -> stack.getOrCreateTag().putBoolean(SovereignArmorItem.TAG_HIDDEN, hide));
                if (!hide) MetalReserve.drain(player, MetalCosts.REASSEMBLE);
                player.displayClientMessage((hide ? Component.translatable("text.modtek.mod_networking.5") : Component.translatable("text.modtek.mod_networking.6")), true);
            });
            ctx.get().setPacketHandled(true);
        }
    }

    public record SonicBoomPacket() {
        private static final String TAG_LAST = "SovereignSonicBoom";
        public static void encode(SonicBoomPacket msg, FriendlyByteBuf buf) {}
        public static SonicBoomPacket decode(FriendlyByteBuf buf) { return new SonicBoomPacket(); }
        public static void handle(SonicBoomPacket msg, Supplier<NetworkEvent.Context> ctx) {
            ctx.get().enqueueWork(() -> {
                ServerPlayer player = ctx.get().getSender();
                if (player == null || !player.getAbilities().flying || !SovereignArmorItem.canArmorFly(player)) return;
                long now = player.level().getGameTime();
                long last = player.getPersistentData().getLong(TAG_LAST);
                if (now >= last && now - last < 20) return;
                player.getPersistentData().putLong(TAG_LAST, now);
                Vec3 look = player.getLookAngle();
                sendToTrackingAndSelf(player, new SyncCosmicVfxPacket(player.getId(), SyncCosmicVfxPacket.VFX_SONIC,
                        0xCFEFFF, player.getX(), player.getY() + player.getBbHeight() / 2.0D, player.getZ(),
                        look.x, look.y, look.z));
            });
            ctx.get().setPacketHandled(true);
        }
    }

    public record FlightActionPacket(int action) {
        public static final int TAKEOFF = 0;
        public static final int LAND = 1;
        public static final int DODGE_LEFT = 2;
        public static final int DODGE_RIGHT = 3;
        private static final String TAG_LAST = "SovFlightAction";

        public static void encode(FlightActionPacket msg, FriendlyByteBuf buf) { buf.writeVarInt(msg.action); }
        public static FlightActionPacket decode(FriendlyByteBuf buf) { return new FlightActionPacket(buf.readVarInt()); }

        private static void effect(ServerPlayer player, int kind, float size,
                                   SoundEvent sound, float volume, float pitch) {
            sendToTrackingAndSelf(player,
                    new FlightFxPacket(kind, player.getId(), player.getX(), player.getY(), player.getZ(), size));
            player.level().playSound(null, player.getX(), player.getY(), player.getZ(), sound,
                    SoundSource.PLAYERS, volume, pitch);
        }

        public static void handle(FlightActionPacket msg, Supplier<NetworkEvent.Context> ctx) {
            ctx.get().enqueueWork(() -> {
                ServerPlayer player = ctx.get().getSender();
                if (player == null || !SovereignArmorItem.canArmorFly(player)) return;
                long now = player.level().getGameTime();
                long last = player.getPersistentData().getLong(TAG_LAST);
                if (now >= last && now - last < 8) return;
                player.getPersistentData().putLong(TAG_LAST, now);
                MetalReserve.drain(player, MetalCosts.MANEUVER);
                switch (msg.action) {
                    case TAKEOFF, LAND -> {
                        boolean land = msg.action == LAND;
                        player.fallDistance = 0.0F;
                        effect(player, FlightFxPacket.DUST, land ? 2.0F : 1.0F,
                                ModSounds.SEISMIC_SLAM.get(), land ? 0.9F : 0.6F, land ? 0.9F : 1.6F);
                    }
                    case DODGE_LEFT, DODGE_RIGHT -> effect(player, FlightFxPacket.ROLL,
                            msg.action == DODGE_RIGHT ? 1.0F : -1.0F, ModSounds.VOID_DASH.get(), 0.4F, 1.7F);
                    default -> {}
                }
            });
            ctx.get().setPacketHandled(true);
        }
    }

    public record WeaponSelectPacket(int weapon) {
        public static void encode(WeaponSelectPacket msg, FriendlyByteBuf buf) { buf.writeVarInt(msg.weapon); }
        public static WeaponSelectPacket decode(FriendlyByteBuf buf) { return new WeaponSelectPacket(buf.readVarInt()); }
        public static void handle(WeaponSelectPacket msg, Supplier<NetworkEvent.Context> ctx) {
            ctx.get().enqueueWork(() -> {
                ServerPlayer player = ctx.get().getSender();
                if (player != null) ArtilleryServer.select(player, msg.weapon);
            });
            ctx.get().setPacketHandled(true);
        }
    }

    public record WeaponTriggerPacket(boolean down) {
        public static void encode(WeaponTriggerPacket msg, FriendlyByteBuf buf) { buf.writeBoolean(msg.down); }
        public static WeaponTriggerPacket decode(FriendlyByteBuf buf) { return new WeaponTriggerPacket(buf.readBoolean()); }
        public static void handle(WeaponTriggerPacket msg, Supplier<NetworkEvent.Context> ctx) {
            ctx.get().enqueueWork(() -> {
                ServerPlayer player = ctx.get().getSender();
                if (player != null) ArtilleryServer.trigger(player, msg.down);
            });
            ctx.get().setPacketHandled(true);
        }
    }

    public record SyncCosmicVfxPacket(
            int casterId, int effectKind, int colorHex,
            double x, double y, double z,
            double dx, double dy, double dz
    ) {
        public static final int VFX_CHEST_BURST = 0;
        public static final int VFX_ENTROPY_BEAM = 1;
        public static final int VFX_SEISMIC_SHOCKWAVE = 2;
        public static final int VFX_BLACK_HOLE_PULL = 3;
        public static final int VFX_CHRONOS_REWIND = 4;
        public static final int VFX_VOID_SLASH = 5;
        public static final int VFX_ASTRAL_SLASH = 6;
        public static final int VFX_FORGE_BURST = 7;
        public static final int VFX_CRASH = 9;
        public static final int VFX_SHIELD = 10;
        public static final int VFX_ARC = 11;
        public static final int VFX_SONIC = 12;

        public static void encode(SyncCosmicVfxPacket msg, FriendlyByteBuf buf) {
            buf.writeVarInt(msg.casterId);
            buf.writeVarInt(msg.effectKind);
            buf.writeInt(msg.colorHex);
            buf.writeDouble(msg.x); buf.writeDouble(msg.y); buf.writeDouble(msg.z);
            buf.writeDouble(msg.dx); buf.writeDouble(msg.dy); buf.writeDouble(msg.dz);
        }

        public static SyncCosmicVfxPacket decode(FriendlyByteBuf buf) {
            return new SyncCosmicVfxPacket(
                    buf.readVarInt(), buf.readVarInt(), buf.readInt(),
                    buf.readDouble(), buf.readDouble(), buf.readDouble(),
                    buf.readDouble(), buf.readDouble(), buf.readDouble()
            );
        }

        public static void handle(SyncCosmicVfxPacket msg, Supplier<NetworkEvent.Context> ctx) {
            ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.modtek.sovereign.client.SovereignFx.accept(msg)));
            ctx.get().setPacketHandled(true);
        }
    }

    /** Servidor para cliente: gotas de luz do metal (MOTES) ou a onda da sobrecarga (SHOCK). */
    public record FxPacket(int kind, double x, double y, double z, double dx, double dy, double dz, int color, int count) {
        public static final int MOTES = 0, SHOCK = 1;

        public static void encode(FxPacket msg, FriendlyByteBuf buf) {
            buf.writeByte(msg.kind);
            buf.writeDouble(msg.x); buf.writeDouble(msg.y); buf.writeDouble(msg.z);
            buf.writeFloat((float) msg.dx); buf.writeFloat((float) msg.dy); buf.writeFloat((float) msg.dz);
            buf.writeInt(msg.color);
            buf.writeVarInt(msg.count);
        }

        public static FxPacket decode(FriendlyByteBuf buf) {
            return new FxPacket(buf.readByte(), buf.readDouble(), buf.readDouble(), buf.readDouble(),
                    buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readInt(), buf.readVarInt());
        }

        public static void handle(FxPacket msg, Supplier<NetworkEvent.Context> ctx) {
            ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.modtek.sovereign.client.SovereignFx.accept(msg)));
            ctx.get().setPacketHandled(true);
        }
    }
}
