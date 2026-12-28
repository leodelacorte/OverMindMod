package com.modtek.datacenter;

import java.util.List;
import javax.annotation.Nullable;

import com.modtek.core.ModBlockEntities;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/**
 * Câmera de Segurança da rede da IA:
 * - Detecta mobs hostis e jogadores num raio de 12 blocos e reporta no chat/Link Neural.
 */
public class SecurityCameraBlock extends Block implements EntityBlock, DataLinkBlock {

    /** Colisao gerada do proprio modelo (tools/gerar_formas.py). */
    @Override
    public net.minecraft.world.phys.shapes.VoxelShape getShape(BlockState state, net.minecraft.world.level.BlockGetter level,
            net.minecraft.core.BlockPos pos, net.minecraft.world.phys.shapes.CollisionContext ctx) {
        return com.modtek.core.ModelShapes.get(net.minecraftforge.registries.ForgeRegistries.BLOCKS.getKey(this).getPath(), state);
    }
    public SecurityCameraBlock(Properties props) { super(props); }

    @Override public void appendHoverText(ItemStack stack, @Nullable BlockGetter level, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.translatable("tooltip.modtek.security_camera").withStyle(ChatFormatting.AQUA));
        tip.add(Component.translatable("tooltip.modtek.security_camera.use").withStyle(ChatFormatting.GRAY));
    }

    @Nullable @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new SecurityCameraBlockEntity(pos, state);
    }

    @Nullable @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide || type != ModBlockEntities.SECURITY_CAMERA.get()) return null;
        return (lvl, p, st, be) -> ((SecurityCameraBlockEntity) be).serverTick(lvl);
    }

    public static class SecurityCameraBlockEntity extends BlockEntity {
        public record EntityBlip(byte dx, byte dz, byte kind, String label) {}

        private int timer = 0;
        private int cooldown = 0;
        private int lastHostiles = 0;
        private int lastIntruders = 0;
        private boolean lastDegraded = false;
        /** "hostis|intrusos|sinal ruim": o monitor escreve na lingua de quem olha. */
        private String lastSnapshot = "0|0|0";
        private List<EntityBlip> lastBlips = List.of();

        public SecurityCameraBlockEntity(BlockPos pos, BlockState state) {
            super(ModBlockEntities.SECURITY_CAMERA.get(), pos, state);
        }

        public int hostilesDetected() { return lastHostiles; }
        public int intrudersDetected() { return lastIntruders; }
        public boolean isDegraded() { return lastDegraded; }
        public String lastSnapshot() { return lastSnapshot; }
        public List<EntityBlip> lastBlips() { return lastBlips; }

        public void serverTick(Level level) {
            if (cooldown > 0) cooldown--;
            if (++timer < 40) return;
            timer = 0;
            scanNow(level);
        }

        /** Varredura imediata: detecta mobs hostis e jogadores nao autorizados, aciona alarme e grava na memoria da IA. */
        public void scanNow(Level level) {
            AABB box = new AABB(worldPosition).inflate(12.0);
            List<LivingEntity> hostiles = level.getEntitiesOfClass(LivingEntity.class, box, e -> e instanceof Enemy);
            lastHostiles = hostiles.size();
            java.util.ArrayList<EntityBlip> blips = new java.util.ArrayList<>();
            for (LivingEntity e : hostiles) {
                if (blips.size() >= 12) break;
                byte dx = (byte) net.minecraft.util.Mth.clamp(Math.round(e.getX() - (worldPosition.getX() + 0.5)), -12, 12);
                byte dz = (byte) net.minecraft.util.Mth.clamp(Math.round(e.getZ() - (worldPosition.getZ() + 0.5)), -12, 12);
                String name = e.getType().getDescription().getString();
                if (name.length() > 14) name = name.substring(0, 14);
                blips.add(new EntityBlip(dx, dz, (byte) 0, name));
            }

            DataNetwork.Cluster cluster = DataNetwork.adjacent(level, worldPosition);
            String ownerUuid = null;
            if (cluster != null && !cluster.terminals().isEmpty() && level instanceof net.minecraft.server.level.ServerLevel sl) {
                var term = cluster.terminals().get(0);
                ownerUuid = com.modtek.ai.ModNetworkSavedData.get(sl.getServer())
                        .owner(sl.dimension().location().toString(), term.getBlockPos().asLong());
            }

            int intruders = 0;
            for (Player p : level.getEntitiesOfClass(Player.class, box)) {
                boolean isIntruder = ownerUuid != null && !ownerUuid.equals(p.getUUID().toString());
                if (isIntruder) intruders++;
                if (blips.size() < 12) {
                    byte dx = (byte) net.minecraft.util.Mth.clamp(Math.round(p.getX() - (worldPosition.getX() + 0.5)), -12, 12);
                    byte dz = (byte) net.minecraft.util.Mth.clamp(Math.round(p.getZ() - (worldPosition.getZ() + 0.5)), -12, 12);
                    String name = p.getName().getString();
                    if (name.length() > 14) name = name.substring(0, 14);
                    blips.add(new EntityBlip(dx, dz, (byte) (isIntruder ? 1 : 2), name));
                }
            }
            lastIntruders = intruders;
            lastBlips = List.copyOf(blips);

            boolean hasThreat = lastHostiles > 0 || lastIntruders > 0;
            boolean degraded = cluster != null && cluster.isSaturated();
            lastDegraded = degraded;
            if (!hasThreat) {
                lastSnapshot = "0|0|" + (degraded ? 1 : 0);
            } else {
                lastSnapshot = lastHostiles + "|" + lastIntruders + "|" + (degraded ? 1 : 0);
            }

            if (hasThreat && cooldown <= 0) {
                float cdMult = (cluster != null && !cluster.terminals().isEmpty())
                        ? com.modtek.ai.bench.BenchQuality.scale(cluster.terminals().get(0).personality().cameraAlertCooldownMultiplier(), cluster.terminals().get(0).chipQuality()) : 1.0f;
                cooldown = Math.max(100, Math.round(600 * cdMult)); // 30s (15s com chip Sentinela!)
                Component msg = Component.translatable(lastIntruders > 0 ? "ai.modtek.log.camera_people" : "ai.modtek.log.camera", worldPosition.getX(), worldPosition.getZ(), lastHostiles, lastIntruders);
                Component alert = msg.copy().withStyle(ChatFormatting.RED);
                for (Player p : level.players()) {
                    if (p.distanceToSqr(worldPosition.getX(), worldPosition.getY(), worldPosition.getZ()) < 64 * 64
                            || com.modtek.surgery.PlayerImplants.has(p, com.modtek.surgery.ImplantType.NEURAL_LINK)) {
                        p.displayClientMessage(alert, true);
                    }
                }
                if (level instanceof net.minecraft.server.level.ServerLevel sl) {
                    String netName = (cluster != null && !cluster.terminals().isEmpty())
                            ? cluster.terminals().get(0).networkName() : "default";
                    com.modtek.ai.AiMemorySavedData.get(sl.getServer()).record(netName, msg);
                    com.modtek.ai.AiPast.accident(com.modtek.ai.AiMemorySavedData.get(sl.getServer()), netName, "camera", com.modtek.ai.AiPast.day(sl));
                }
            }
        }
    }
}
