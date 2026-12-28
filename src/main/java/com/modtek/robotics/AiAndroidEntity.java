package com.modtek.robotics;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import javax.annotation.Nullable;

import com.modtek.ai.AiPersonality;
import com.modtek.ai.PersonalityChipItem;
import com.modtek.core.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

/**
 * Corpo fisico robotico que abriga uma IA do ModTek.
 * - Herda nome, versao (v1..v4), chip de personalidade e cores do site tek:// via Drive Neural.
 * - Modos: 0 = SEGUIR, 1 = GUARDAR, 2 = SENTINELA (patrulha e ataca mobs hostis).
 * - Interacao: Chip de Personalidade (troca instantanea), Drive Neural (atualiza IA),
 *   mao vazia (fala status na personalidade), Shift + mao vazia (alterna modo),
 *   Shift + Chave de Engenharia (recolhe chassi + Drive Neural com a IA salva).
 */
public class AiAndroidEntity extends PathfinderMob {
    private static final EntityDataAccessor<String> RIG = SynchedEntityData.defineId(AiAndroidEntity.class, EntityDataSerializers.STRING);
    public static final int MAX_ENERGY = 100_000;
    public static final int MODE_FOLLOW = 0, MODE_GUARD = 1, MODE_SENTINEL = 2, MODE_FARM = 3, MODE_WORKER = 4, MODE_LUMBER = 5, MODES = 6;
    public static final int BACKPACK_SIZE = 9;

    private final net.minecraft.world.SimpleContainer backpack = new net.minecraft.world.SimpleContainer(BACKPACK_SIZE);

    public net.minecraft.world.SimpleContainer backpack() { return backpack; }

    private static final EntityDataAccessor<String> AI_NAME =
            SynchedEntityData.defineId(AiAndroidEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Integer> AI_VERSION =
            SynchedEntityData.defineId(AiAndroidEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<String> PERSONALITY =
            SynchedEntityData.defineId(AiAndroidEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Integer> PRIMARY_COLOR =
            SynchedEntityData.defineId(AiAndroidEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> ACCENT_COLOR =
            SynchedEntityData.defineId(AiAndroidEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> BODY_COLOR =
            SynchedEntityData.defineId(AiAndroidEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> TRIM_COLOR =
            SynchedEntityData.defineId(AiAndroidEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> SKIN_STYLE =
            SynchedEntityData.defineId(AiAndroidEntity.class, EntityDataSerializers.INT);
    /** Skin de Minecraft que o corpo usa ({@link BodySkin}); vazio = pintura robotica. */
    private static final EntityDataAccessor<String> SKIN =
            SynchedEntityData.defineId(AiAndroidEntity.class, EntityDataSerializers.STRING);
    /** O que denuncia o robo na skin ({@link RobotTraits}). */
    private static final EntityDataAccessor<String> TRAITS =
            SynchedEntityData.defineId(AiAndroidEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Boolean> BUSY =
            SynchedEntityData.defineId(AiAndroidEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> MODE =
            SynchedEntityData.defineId(AiAndroidEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> ENERGY =
            SynchedEntityData.defineId(AiAndroidEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Optional<UUID>> OWNER_UUID =
            SynchedEntityData.defineId(AiAndroidEntity.class, EntityDataSerializers.OPTIONAL_UUID);

    /** Metal liquido do corpo em milesimos; com a camada de skin recolhida soma {@link #SKIN_OFF}. */
    private static final EntityDataAccessor<Integer> METAL = SynchedEntityData.defineId(AiAndroidEntity.class, EntityDataSerializers.INT);
    /** Lugar no enxame do dono: 0 = fora, 1 a 3. */
    private static final EntityDataAccessor<Integer> SWARM = SynchedEntityData.defineId(AiAndroidEntity.class, EntityDataSerializers.INT);
    /** Corpo reserva: dorme de pe e espera a mente do dono. */
    private static final EntityDataAccessor<Boolean> RESERVE = SynchedEntityData.defineId(AiAndroidEntity.class, EntityDataSerializers.BOOLEAN);
    private static final int SKIN_OFF = 10_000;

    private static final EntityDataAccessor<Integer> XP =
            SynchedEntityData.defineId(AiAndroidEntity.class, EntityDataSerializers.INT);

    // ------------------------------------------------------------------ aprendizado
    public static final int MAX_LEVEL = 10, SKILL_LEVEL = 3, REACH_LEVEL = 6, REPAIR_LEVEL = 9;

    /** Experiencia total para chegar ao nivel: 40, 120, 240, 400... */
    public static int xpFor(int level) { return 20 * level * (level - 1); }

    public static int levelOf(int xp) {
        int l = 1;
        while (l < MAX_LEVEL && xp >= xpFor(l + 1)) l++;
        return l;
    }

    public int xp() { return entityData.get(XP); }
    public int skillLevel() { return levelOf(xp()); }
    public void setXp(int xp) { entityData.set(XP, Math.max(0, Math.min(xpFor(MAX_LEVEL), xp))); }
    public boolean skilled() { return skillLevel() >= SKILL_LEVEL; }

    /** Quanto falta para o proximo nivel, de 0 a 1. */
    public float levelProgress() {
        int l = skillLevel();
        return l >= MAX_LEVEL ? 1f : (xp() - xpFor(l)) / (float) (xpFor(l + 1) - xpFor(l));
    }

    /** Aprende trabalhando. Subir de nivel aparece para quem esta perto e conta para o dono. */
    public void learn(int amount) {
        int before = skillLevel();
        entityData.set(XP, Math.min(xpFor(MAX_LEVEL), xp() + amount));
        int now = skillLevel();
        if (now == before || !(level() instanceof ServerLevel sl)) return;
        sl.sendParticles(net.minecraft.core.particles.ParticleTypes.END_ROD, getX(), getY() + 1.2, getZ(), 24, .4, .7, .4, .04);
        com.modtek.core.ModSounds.play(sl, blockPosition(), "matter_synthesizer.done", 0.6f, 1.4f);
        if (ownerUuid() == null || !(level().getPlayerByUUID(ownerUuid()) instanceof net.minecraft.server.level.ServerPlayer owner)) return;
        String gain = now == SKILL_LEVEL ? "skill" : now == REACH_LEVEL ? "reach" : now == REPAIR_LEVEL ? "repair" : "faster";
        owner.displayClientMessage(Component.translatable("message.modtek.android.level", aiName(), now, Component.translatable("message.modtek.android.gain." + gain)).withStyle(personality().chatColor), false);
        if (now >= SKILL_LEVEL) com.modtek.core.diary.Diary.event(owner, "android_level");
    }

    /** Cada nivel gasta 4% menos energia e trabalha 5% mais rapido. */
    private int cost(int base) {
        return Math.max(1, Math.round(base * com.modtek.ai.bench.BenchQuality.scale(personality().feDrainMultiplier(), chipQuality) * (1f - 0.04f * (skillLevel() - 1))));
    }

    /** Em multiplos de 10 ticks: a IA dele pensa a cada 10. */
    private boolean workTurn() {
        workTimer += 10;
        if (workTimer < personality().workIntervalTicks() * (1f - 0.05f * (skillLevel() - 1))) return false;
        workTimer = 0;
        return true;
    }

    private int reach() { return skillLevel() >= REACH_LEVEL ? 9 : 6; }

    private int workTimer;
    private int aiTimer;
    private int attackCooldown;
    private int alertCooldown;
    private int patrolIdx;
    @Nullable
    private BlockPos anchor;

    public AiAndroidEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        this.setPersistenceRequired();
        setMaxUpStep(1f);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 40.0)
                .add(Attributes.MOVEMENT_SPEED, 0.30)
                .add(Attributes.ARMOR, 6.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.4)
                .add(Attributes.FOLLOW_RANGE, 24.0);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(AI_NAME, "Unidade-01");
        entityData.define(AI_VERSION, 1);
        entityData.define(PERSONALITY, AiPersonality.ANALYST.id);
        entityData.define(PRIMARY_COLOR, AiPersonality.ANALYST.color);
        entityData.define(ACCENT_COLOR, 0xFFAFF4FF);
        entityData.define(BODY_COLOR, 0xFF262D38);
        entityData.define(TRIM_COLOR, 0xFF3E4858);
        entityData.define(SKIN_STYLE, 0);
        entityData.define(SKIN, "");
        entityData.define(TRAITS, RobotTraits.DEFAULT.save());
        entityData.define(BUSY, false);
        entityData.define(MODE, MODE_FOLLOW);
        entityData.define(ENERGY, MAX_ENERGY / 2);
        entityData.define(OWNER_UUID, Optional.empty());
        entityData.define(XP, 0);
        entityData.define(RIG, "");
        entityData.define(METAL, 1000);
        entityData.define(SWARM, 0);
        entityData.define(RESERVE, false);
    }

    // ------------------------------------------------------------------ metal liquido
    /** As pecas internas (metal, liga, avarias), as mesmas que o jogador usa quando esta dentro ({@link com.modtek.surgery.BodyArmor}). */
    private CompoundTag parts = new CompoundTag();

    public CompoundTag parts() { return parts; }

    public void setParts(CompoundTag t) {
        parts = t;
        syncMetal();
    }

    private ItemStack chest() { return com.modtek.surgery.BodyArmor.chestOf(parts); }

    private void syncMetal() { entityData.set(METAL, Math.round(com.modtek.sovereign.energy.MetalReserve.get(chest())) + (com.modtek.surgery.SkinLayer.off(chest()) ? SKIN_OFF : 0)); }

    /** Fracao do metal liquido, de 0 a 1. */
    public float metal() { return entityData.get(METAL) % SKIN_OFF / 1000f; }

    public boolean skinOff() { return entityData.get(METAL) >= SKIN_OFF; }

    public com.modtek.sovereign.energy.ForgedMetal metalKind() { return com.modtek.sovereign.energy.ForgedMetal.of(chest()); }

    public void addMetal(float units) {
        ItemStack c = chest();
        com.modtek.sovereign.energy.MetalReserve.set(c, com.modtek.sovereign.energy.MetalReserve.get(c) + units);
        syncMetal();
    }

    /** Gasta metal pela tabela, se houver o bastante. */
    public boolean spendMetal(float base) {
        float amount = base * com.modtek.sovereign.energy.MetalCosts.SCALE * metalKind().thirst();
        if (com.modtek.sovereign.energy.MetalReserve.get(chest()) < amount) return false;
        addMetal(-amount);
        return true;
    }

    public int swarm() { return entityData.get(SWARM); }

    public void setSwarm(int slot) {
        entityData.set(SWARM, slot);
        if (slot == 0) setNoGravity(false);
    }

    public boolean reserve() { return entityData.get(RESERVE); }

    public void setReserve(boolean v) {
        entityData.set(RESERVE, v);
        if (v) {
            setSwarm(0);
            setMode(MODE_GUARD);
            getNavigation().stop();
        }
    }

    /** O corpo cai desligado, com tudo que tem dentro, esperando resgate. */
    public void shutDown() {
        setReserve(false);
        setEnergy(0);
        setHealth(1);
    }

    public String aiName() { return entityData.get(AI_NAME); }
    public int aiVersion() { return entityData.get(AI_VERSION); }
    public AiPersonality personality() { return AiPersonality.byId(entityData.get(PERSONALITY)); }
    public int primaryColor() { return entityData.get(PRIMARY_COLOR); }
    public int accentColor() { return entityData.get(ACCENT_COLOR); }
    public int bodyColor() { return entityData.get(BODY_COLOR); }
    public int trimColor() { return entityData.get(TRIM_COLOR); }
    public int skinStyle() { return entityData.get(SKIN_STYLE); }
    public String skinId() { return entityData.get(SKIN); }
    public RobotTraits traits() { return RobotTraits.load(entityData.get(TRAITS)); }
    public void setTraits(RobotTraits t) { entityData.set(TRAITS, t.save()); }
    /** A IA esta trabalhando, ou no controle do corpo do jogador. */
    public boolean busy() { return entityData.get(BUSY); }
    private void updateBusy() { entityData.set(BUSY, job != null || task != null || pilot != null); }
    public void setSkinId(String id) { entityData.set(SKIN, BodySkin.valid(id) ? id : ""); }

    /** Ticks que o corpo ainda fica parado de pe na cabine da Estacao de Skin. */
    private int heldTicks;

    /** A cabine chama a cada tick enquanto segura o corpo. */
    public void hold(float yaw) {
        heldTicks = 5;
        getNavigation().stop();
        setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
        setYRot(yaw);
        setYBodyRot(yaw);
        setYHeadRot(yaw);
        setXRot(0);
    }

    public boolean held() { return heldTicks > 0; }

    public void applySkin(int body, int trim, int primary, int accent, int style) {
        entityData.set(BODY_COLOR, body | 0xFF000000);
        entityData.set(TRIM_COLOR, trim | 0xFF000000);
        entityData.set(PRIMARY_COLOR, primary | 0xFF000000);
        entityData.set(ACCENT_COLOR, accent | 0xFF000000);
        entityData.set(SKIN_STYLE, Math.floorMod(style, 4));
    }
    public int mode() { return entityData.get(MODE); }
    public int energy() { return entityData.get(ENERGY); }
    public void setEnergy(int fe) { entityData.set(ENERGY, Math.max(0, Math.min(maxEnergy(), fe))); }
    /** Carga maxima do nucleo montado; {@link #MAX_ENERGY} e a da bateria de fabrica. */
    public int maxEnergy() { return rig().power().capacity; }

    private String rigText = "";
    private com.modtek.surgery.Rig rig = com.modtek.surgery.Rig.NONE;

    /** Nucleo e modulos montados neste corpo. */
    public com.modtek.surgery.Rig rig() {
        String now = entityData.get(RIG);
        if (!now.equals(rigText)) {
            rigText = now;
            rig = com.modtek.surgery.Rig.load(now);
        }
        return rig = rig.withAi(aiVersion());
    }

    public void setRig(com.modtek.surgery.Rig r) {
        entityData.set(RIG, r.save());
        setEnergy(energy());
    }
    @Nullable public UUID ownerUuid() { return entityData.get(OWNER_UUID).orElse(null); }

    public Component modeName() { return Component.translatable("gui.modtek.android.mode." + mode()); }

    public void applyIdentity(String name, int version, AiPersonality p, int primary, int accent, @Nullable UUID owner) {
        entityData.set(AI_NAME, name == null || name.isBlank() ? "Unidade-01" : name);
        entityData.set(AI_VERSION, Math.max(1, Math.min(4, version)));
        entityData.set(PERSONALITY, (p != null ? p : AiPersonality.ANALYST).id);
        entityData.set(PRIMARY_COLOR, primary);
        entityData.set(ACCENT_COLOR, accent);
        if (owner != null) entityData.set(OWNER_UUID, Optional.of(owner));
        this.anchor = blockPosition();
        updateDisplayName();
    }

    /** A IA da base mora aqui tambem: a versao dela vale neste corpo, e um corpo sem nome recebe o dela. */
    public void sameMind(String name, int version) {
        if (aiName().equals(com.modtek.surgery.BodyLink.NEW_BODY)) entityData.set(AI_NAME, name);
        entityData.set(AI_VERSION, Math.max(aiVersion(), Math.min(4, version)));
        updateDisplayName();
    }

    public void setPersonality(AiPersonality p) {
        AiPersonality next = p != null ? p : AiPersonality.ANALYST;
        entityData.set(PERSONALITY, next.id);
        entityData.set(PRIMARY_COLOR, next.color);
        updateDisplayName();
    }

    public void setMode(int next) {
        int clamped = Math.floorMod(next, MODES);
        entityData.set(MODE, clamped);
        if (clamped == MODE_GUARD || clamped == MODE_SENTINEL || clamped == MODE_FARM || clamped == MODE_WORKER || clamped == MODE_LUMBER) {
            this.anchor = blockPosition();
        }
    }

    public int cycleMode() {
        int next = (mode() + 1) % MODES;
        setMode(next);
        return next;
    }

    private void updateDisplayName() {
        AiPersonality p = personality();
        setCustomName(Component.literal(aiName() + " v" + aiVersion() + ".0 · ").append(p.title()).withStyle(p.chatColor));
        setCustomNameVisible(true);
    }

    public boolean isOwner(Player player) {
        UUID oid = ownerUuid();
        return oid == null || (player != null && oid.equals(player.getUUID()));
    }

    /** Procura o Cubo de Energia ou Estacao de Drone mais proximo (ate 10m) para o Androide se recarregar sozinho. */
    @Nullable
    private BlockPos findChargerNearby() {
        BlockPos c = blockPosition();
        BlockPos best = null;
        double bestD = Double.MAX_VALUE;
        for (BlockPos p : BlockPos.betweenClosed(c.offset(-10, -3, -10), c.offset(10, 3, 10))) {
            var be = level().getBlockEntity(p);
            if (be instanceof DroneDockBlockEntity || be instanceof com.modtek.core.energy.EnergyCubeBlockEntity) {
                double d = p.distSqr(c);
                if (d < bestD) { bestD = d; best = p.immutable(); }
            }
        }
        return best;
    }

    /** Procura um Cubo de Energia ou Estacao de Drone num raio de 3 blocos e recarrega a bateria FE do Androide. */
    public int rechargeNearby() {
        if (energy() >= maxEnergy()) return 0;
        int need = Math.min(rig().power().rate, maxEnergy() - energy());
        BlockPos center = blockPosition();
        for (BlockPos p : BlockPos.betweenClosed(center.offset(-2, -1, -2), center.offset(2, 1, 2))) {
            var be = level().getBlockEntity(p);
            if (be == null) continue;
            if (be instanceof DroneDockBlockEntity || be instanceof com.modtek.core.energy.EnergyCubeBlockEntity) {
                int got = be.getCapability(net.minecraftforge.common.capabilities.ForgeCapabilities.ENERGY, null)
                        .map(e -> e.extractEnergy(need, false)).orElse(0);
                if (got <= 0) {
                    for (net.minecraft.core.Direction d : net.minecraft.core.Direction.values()) {
                        got = be.getCapability(net.minecraftforge.common.capabilities.ForgeCapabilities.ENERGY, d)
                                .map(e -> e.extractEnergy(need, false)).orElse(0);
                        if (got > 0) break;
                    }
                }
                if (got > 0) {
                    setEnergy(energy() + got);
                    return got;
                }
            }
        }
        return 0;
    }

    /** No modo SENTINELA, retorna a proxima camera com ameaca (ou a camera seguinte da patrulha) dentro do raio do chip. */
    @Nullable
    private BlockPos nextPatrolCamera() {
        BlockPos c = blockPosition();
        int r = personality().patrolRadius();
        java.util.List<com.modtek.datacenter.SecurityCameraBlock.SecurityCameraBlockEntity> cams = new java.util.ArrayList<>();
        for (BlockPos p : BlockPos.betweenClosed(c.offset(-r, -6, -r), c.offset(r, 6, r))) {
            if (level().getBlockEntity(p) instanceof com.modtek.datacenter.SecurityCameraBlock.SecurityCameraBlockEntity cam) {
                cams.add(cam);
            }
        }
        if (cams.isEmpty()) return null;
        for (var cam : cams) {
            if (cam.hostilesDetected() > 0 || cam.intrudersDetected() > 0) return cam.getBlockPos();
        }
        if (patrolIdx >= cams.size()) patrolIdx = 0;
        return cams.get(patrolIdx++).getBlockPos();
    }

    /** Insere um stack na mochila de 9 slots e retorna o que sobrou. */
    public ItemStack addToBackpack(ItemStack stack) {
        return backpack.addItem(stack);
    }

    /** Colhe uma plantacao madura num raio de 6 blocos e replanta automaticamente (age=0). */
    public boolean harvestNearbyCrop() {
        if (!(level() instanceof ServerLevel sl)) return false;
        BlockPos center = anchor != null ? anchor : blockPosition();
        for (BlockPos p : BlockPos.betweenClosed(center.offset(-reach(), -1, -reach()), center.offset(reach(), 2, reach()))) {
            if (harvest(sl, p)) return true;
        }
        return false;
    }

    /** Colhe este pe, se estiver maduro, e planta de novo. */
    boolean harvest(ServerLevel sl, BlockPos p) {
        {
            var st = sl.getBlockState(p);
            if (st.getBlock() instanceof net.minecraft.world.level.block.CropBlock crop && crop.isMaxAge(st)
                    && com.modtek.core.machine.Protection.canBreak(sl, p, st, ownerUuid())) {
                java.util.List<ItemStack> drops = net.minecraft.world.level.block.Block.getDrops(st, sl, p, null, this, ItemStack.EMPTY);
                sl.setBlock(p, crop.getStateForAge(0), net.minecraft.world.level.block.Block.UPDATE_ALL);
                for (ItemStack d : drops) {
                    ItemStack rem = addToBackpack(d);
                    if (!rem.isEmpty()) spawnAtLocation(rem);
                }
                setEnergy(energy() - cost(40));
                learn(1);
                com.modtek.core.ModSounds.play(sl, p, "mechanical_harvester.loop", 0.35f, 1.25f);
                return true;
            }
        }
        return false;
    }

    /** Corta um tronco de arvore natural (com folhas perto) num raio de 6; construcoes de madeira ficam em paz. */
    public boolean chopNearbyLog() {
        if (!(level() instanceof ServerLevel sl)) return false;
        BlockPos center = anchor != null ? anchor : blockPosition();
        for (BlockPos p : BlockPos.betweenClosed(center.offset(-reach(), -1, -reach()), center.offset(reach(), 10, reach()))) {
            var st = sl.getBlockState(p);
            if (!st.is(net.minecraft.tags.BlockTags.LOGS) || !nearLeaves(sl, p)
                    || !com.modtek.core.machine.Protection.canBreak(sl, p, st, ownerUuid())) continue;
            java.util.List<ItemStack> drops = net.minecraft.world.level.block.Block.getDrops(st, sl, p, null, this, ItemStack.EMPTY);
            sl.destroyBlock(p, false, this);
            for (ItemStack d : drops) {
                ItemStack rem = addToBackpack(d);
                if (!rem.isEmpty()) spawnAtLocation(rem);
            }
            setEnergy(energy() - cost(60));
            learn(1);
            return true;
        }
        return false;
    }

    private static boolean nearLeaves(ServerLevel level, BlockPos log) {
        for (int up = 0; up <= 8; up++) {                              // sobe pelo tronco ate achar a copa
            BlockPos p = log.above(up);
            for (net.minecraft.core.Direction d : net.minecraft.core.Direction.Plane.HORIZONTAL) {
                var st = level.getBlockState(p.relative(d));
                if (st.is(net.minecraft.tags.BlockTags.LEAVES) && st.hasProperty(net.minecraft.world.level.block.LeavesBlock.PERSISTENT)
                        && !st.getValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT)) return true;
            }
            if (!level.getBlockState(p).is(net.minecraft.tags.BlockTags.LOGS)) return false;
        }
        return false;
    }

    /** Descarrega itens da mochila no bau/container mais proximo num raio de 6 blocos. Retorna total de itens movidos. */
    public int depositToNearbyContainer() {
        boolean hasItem = false;
        for (int i = 0; i < backpack.getContainerSize(); i++) {
            if (!backpack.getItem(i).isEmpty()) { hasItem = true; break; }
        }
        if (!hasItem) return 0;
        BlockPos center = anchor != null ? anchor : blockPosition();
        int moved = 0;
        for (BlockPos p : BlockPos.betweenClosed(center.offset(-reach(), -2, -reach()), center.offset(reach(), 2, reach()))) {
            var be = level().getBlockEntity(p);
            if (be == null) continue;
            var handlerOpt = be.getCapability(net.minecraftforge.common.capabilities.ForgeCapabilities.ITEM_HANDLER, null);
            if (!handlerOpt.isPresent()) continue;
            var handler = handlerOpt.orElse(null);
            if (handler == null) continue;
            for (int i = 0; i < backpack.getContainerSize(); i++) {
                ItemStack stack = backpack.getItem(i);
                if (stack.isEmpty()) continue;
                int before = stack.getCount();
                ItemStack rem = net.minecraftforge.items.ItemHandlerHelper.insertItemStacked(handler, stack, false);
                moved += (before - rem.getCount());
                backpack.setItem(i, rem);
            }
            if (moved > 0) {
                if (mode() == MODE_WORKER) learn(1 + moved / 32);
                com.modtek.core.ModSounds.play(level(), p, "mechanical_arm.drop", 0.45f, 1.1f);
                return moved;
            }
        }
        return moved;
    }

    /** Coleta itens proximos no chao para o dono (ou para a mochila se o inventario estiver cheio / modo Operario). */
    private void collectNearbyDrops(@Nullable Player owner) {
        double r = personality().pickupRadius() + (skilled() ? 3 : 0);
        AABB box = new AABB(blockPosition()).inflate(r);
        for (net.minecraft.world.entity.item.ItemEntity ie : level().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, box)) {
            if (!ie.isAlive() || ie.hasPickUpDelay()) continue;
            ItemStack st = ie.getItem().copy();
            if (owner != null && mode() == MODE_FOLLOW && owner.getInventory().add(st.copy())) {
                level().playSound(null, owner.blockPosition(), SoundEvents.ITEM_PICKUP, SoundSource.NEUTRAL, 0.25f, 1.3f);
                ie.discard();
            } else {
                ItemStack rem = addToBackpack(st);
                if (rem.getCount() < st.getCount()) {
                    if (rem.isEmpty()) ie.discard();
                    else ie.setItem(rem);
                }
            }
        }
    }

    // ------------------------------------------------------------------ trabalho e piloto
    @Nullable
    private MineJob job;
    /** Jogador que assiste de dentro deste corpo enquanto a IA dirige. */
    @Nullable
    private UUID pilot;

    /** Tarefa com fim (casa, luta, colheita, ronda, obra); nunca junto com {@link #job}. */
    @Nullable
    private BodyTask task;
    /** O que a IA deste corpo aprendeu: inimigos e minerios. */
    private CompoundTag mind = new CompoundTag();

    public CompoundTag mind() { return mind; }
    @Nullable public BodyTask task() { return task; }
    public void setTask(@Nullable BodyTask t) {
        task = t;
        if (t != null) job = null;
        setNoGravity(false);
        updateBusy();
    }

    @Nullable public MineJob job() { return job; }
    public void setJob(@Nullable MineJob j) { job = j; if (j != null) setTask(null); updateBusy(); }
    @Nullable public UUID pilot() { return pilot; }
    public void setPilot(@Nullable UUID id) { pilot = id; updateBusy(); }

    void spend(int base) { setEnergy(energy() - cost(base)); }

    /** Quao rapido trabalha: nivel e chip Engenheiro. */
    float workSpeed() { return (1f + 0.05f * (skillLevel() - 1)) * (personality() == AiPersonality.ENGINEER ? 1.25f : 1f); }

    /** Dano de um golpe: versao da IA, chip e nivel. */
    float strike() {
        float base = switch (aiVersion()) {
            case 4 -> 10f;
            case 3 -> 7f;
            case 2 -> 5f;
            default -> 3f;
        };
        return base * com.modtek.ai.bench.BenchQuality.scale(personality().damageMultiplier(), chipQuality) * (skilled() ? 1.3f : 1f);
    }

    /** Golpeia se ja der tempo. */
    void attack(LivingEntity target) {
        if (attackCooldown > 0) return;
        float dmg = strike() * (spendMetal(com.modtek.sovereign.energy.MetalCosts.BLADE / 2) ? 1 : .6f);      // sem metal nao forma a lamina: bate com o punho
        if (personality() == AiPersonality.CHAOTIC && random.nextFloat() < 0.25f) dmg *= 1.5f;
        swing(InteractionHand.MAIN_HAND);
        target.hurt(damageSources().mobAttack(this), dmg);
        spend(120);
        learn(target.isAlive() ? 1 : 5);
        attackCooldown = job != null || task != null || swarm() > 0 ? 12 : 20;
        com.modtek.core.ModSounds.play(level(), blockPosition(), "laser_quarry.hit", 0.55f, 1.15f);
    }

    /** Golpe do enxame, que fica em outro pacote. */
    public void strikeNow(LivingEntity target) { attack(target); }

    private int stuckFor;

    /** Conta ha quantos ticks o corpo tenta chegar a um lugar. */
    public int stuckTicks(boolean far) { return stuckFor = far ? stuckFor + 1 : 0; }

    /** Fala com o dono, na cor da personalidade. */
    public void tellOwner(Component text) {
        Player p = ownerUuid() == null ? null : level().getPlayerByUUID(ownerUuid());
        if (p != null)
            p.displayClientMessage(personality().prefix().append(text).withStyle(personality().chatColor), false);
    }

    private void work(ServerLevel sl) {
        if (tickCount % 20 == 0 && energy() < maxEnergy()) rechargeNearby();
        if (energy() <= 0) return;
        if (tickCount % 40 == 0) spend(5);
        if (task != null) {
            task.tick(this, sl);
            if (!task.done()) return;
            Component told = task.report();
            setTask(null);
            handBack(sl, told);
            return;
        }
        job.tick(this, sl);
        if (!job.done()) return;
        MineJob j = job;
        job = null;
        updateBusy();
        handBack(sl, Component.translatable("ai.modtek.job.end." + (j.end().isEmpty() ? "stopped" : j.end()), j.ore.label(), j.got()));
    }

    /** Acabou: conta o que fez e, se ha alguem dentro, devolve o controle. */
    private void handBack(ServerLevel sl, Component text) {
        setMode(MODE_GUARD);
        if (pilot != null && sl.getPlayerByUUID(pilot) instanceof net.minecraft.server.level.ServerPlayer p)
            com.modtek.surgery.BodyPilot.stop(p, personality().prefix().append(text).withStyle(personality().chatColor));
        else tellOwner(text);
    }

    /** Mesmo amortecedor do corpo com o jogador dentro: a queda gasta bateria, nao vida. */
    @Override
    public boolean causeFallDamage(float distance, float multiplier, net.minecraft.world.damagesource.DamageSource source) {
        if (energy() <= 0) return super.causeFallDamage(distance, multiplier, source);
        if (distance > 3f) spend(Math.round(distance * 20));
        return false;
    }

    /** Nunca pula de penhasco atras de alguem. */
    @Override
    public int getMaxFallDistance() { return 3; }

    @Override
    public void die(net.minecraft.world.damagesource.DamageSource source) {
        if (!level().isClientSide && com.modtek.surgery.BodyPilot.onDeath(this)) return;
        if (!level().isClientSide && reserve()) com.modtek.surgery.Reserve.lost(this);
        super.die(source);
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (tickCount % 20 == 0) com.modtek.surgery.RigEffects.second(this);
        if (attackCooldown > 0) attackCooldown--;
        if (alertCooldown > 0) alertCooldown--;
        if (heldTicks > 0 && pilot == null && job == null && task == null) {
            heldTicks--;
            return;
        }
        if (pilot != null) {
            if (com.modtek.surgery.BodyPilot.stale(this)) {
                discard();
                return;
            }
            if (level().getPlayerByUUID(pilot) == null) return;                      // o dono caiu com a mente aqui: espera parado
        }
        if (reserve()) {
            if (tickCount % 20 == 0) {
                if (energy() < maxEnergy()) rechargeNearby();
                com.modtek.surgery.Reserve.second(this);
            }
            return;
        }
        if (swarm() > 0 && level() instanceof ServerLevel sl) {
            com.modtek.surgery.Swarm.tick(this, sl);
            return;
        }
        if ((job != null || task != null) && level() instanceof ServerLevel sl) {
            work(sl);
            return;
        }
        if (++aiTimer < 10) return;
        aiTimer = 0;

        AiPersonality chip = personality();

        // Real FE recharge near Drone Dock or Energy Cube + auto-walk to charger when battery < 15%!
        if (tickCount % 20 == 0 && energy() < maxEnergy()) {
            if (rechargeNearby() == 0 && energy() < maxEnergy() * 0.15) {
                BlockPos ch = findChargerNearby();
                if (ch != null) {
                    getNavigation().moveTo(ch.getX() + 0.5, ch.getY(), ch.getZ() + 0.5, 1.1);
                }
            }
        }

        int fe = energy();
        if (fe <= 0) {
            getNavigation().stop();
            return;
        }
        // Idle drain scaled by chip perk (ANALYST = -30%, CHAOTIC = +25%)
        if (tickCount % 40 == 0) {
            setEnergy(fe - cost(5));
        }

        // Proactive remote thermal alert (ANALYST alerts earlier at 70C!)
        if (alertCooldown <= 0 && tickCount % 80 == 0 && ownerUuid() != null) {
            Player owner = level().getPlayerByUUID(ownerUuid());
            if (owner != null && owner.level() == level()) {
                var cluster = com.modtek.datacenter.DataNetwork.adjacent(level(), blockPosition());
                if (cluster != null && cluster.maxTemp() >= chip.thermalAlertTemp()) {
                    alertCooldown = 600;
                    owner.displayClientMessage(Component.translatable("text.modtek.ai_android_entity.1", chip.prefix(), Math.round(cluster.maxTemp())).withStyle(ChatFormatting.RED), true);
                }
            }
        }

        if (skillLevel() >= REPAIR_LEVEL && getHealth() < getMaxHealth() && fe > 5_000 && tickCount % 40 < 10) {
            heal(1f);
            setEnergy(energy() - 200);
        }

        double speedMult = com.modtek.ai.bench.BenchQuality.scale(chip.moveSpeedMultiplier(), chipQuality);

        if (mode() == MODE_FOLLOW) {
            UUID oid = ownerUuid();
            if (oid != null) {
                Player owner = level().getPlayerByUUID(oid);
                if (owner != null && owner.level() == level()) {
                    double d2 = distanceToSqr(owner);
                    if (d2 > 24 * 24) {
                        teleportTo(owner.getX() + 1.2, owner.getY(), owner.getZ() + 1.2);
                    } else if (d2 > 3.5 * 3.5) {
                        getNavigation().moveTo(owner, 1.15 * speedMult);
                    } else {
                        getNavigation().stop();
                        getLookControl().setLookAt(owner, 30f, 30f);
                    }
                    if (d2 < 10 * 10) collectNearbyDrops(owner);
                    if (d2 < 16 * 16 && tickCount % 600 < 10) learn(1);                    // convivencia
                    // COMPANION perk: gentle heal for owner nearby
                    if (chip == AiPersonality.COMPANION && d2 < 6 * 6 && tickCount % 80 == 0 && owner.getHealth() < owner.getMaxHealth()) {
                        owner.heal(1.0f);
                        setEnergy(energy() - 50);
                    }
                }
            }
        } else if (mode() == MODE_GUARD) {
            getNavigation().stop();
            List<LivingEntity> foes = !skilled() || attackCooldown > 0 ? List.of()          // habilidade: defende o posto
                    : level().getEntitiesOfClass(LivingEntity.class, new AABB(blockPosition()).inflate(4.0), x -> x instanceof Enemy && x.isAlive());
            if (!foes.isEmpty()) {
                getLookControl().setLookAt(foes.get(0), 40f, 40f);
                foes.get(0).hurt(damageSources().mobAttack(this), 6f * chip.damageMultiplier());
                setEnergy(energy() - cost(120));
                attackCooldown = 20;
                learn(foes.get(0).isAlive() ? 1 : 5);
            } else if (tickCount % 1200 < 10) learn(1);
            if (anchor != null && distanceToSqr(anchor.getX() + 0.5, anchor.getY(), anchor.getZ() + 0.5) > 9.0) {
                getNavigation().moveTo(anchor.getX() + 0.5, anchor.getY(), anchor.getZ() + 0.5, speedMult);
            }
        } else if (mode() == MODE_FARM) {
            if (workTurn()) {
                for (int i = skilled() ? 3 : 1; i > 0 && harvestNearbyCrop(); i--) {}      // habilidade: 3 pes por vez
                depositToNearbyContainer();
            }
        } else if (mode() == MODE_WORKER) {
            collectNearbyDrops(null);
            if (workTurn()) depositToNearbyContainer();
        } else if (mode() == MODE_LUMBER) {
            collectNearbyDrops(null);
            if (workTurn()) {
                for (int i = skilled() ? 4 : 1; i > 0 && chopNearbyLog(); i--) {}          // habilidade: 4 troncos por vez
                depositToNearbyContainer();
            }
        } else if (mode() == MODE_SENTINEL) {
            AABB box = new AABB(blockPosition()).inflate(10.0);
            List<LivingEntity> threats = level().getEntitiesOfClass(LivingEntity.class, box, e -> e instanceof Enemy && e.isAlive());
            LivingEntity target = threats.isEmpty() ? null : threats.get(0);
            if (target != null) {
                getLookControl().setLookAt(target, 40f, 40f);
                if (distanceToSqr(target) > 2.6 * 2.6) {
                    getNavigation().moveTo(target, 1.25 * speedMult);
                } else if (attackCooldown <= 0) {
                    attack(target);
                }
            } else if (tickCount % 60 == 0) {
                BlockPos cam = nextPatrolCamera();
                if (cam != null) {
                    getNavigation().moveTo(cam.getX() + 0.5, cam.getY(), cam.getZ() + 0.5, speedMult);
                } else if (anchor != null && distanceToSqr(anchor.getX() + 0.5, anchor.getY(), anchor.getZ() + 0.5) > 16.0) {
                    getNavigation().moveTo(anchor.getX() + 0.5, anchor.getY(), anchor.getZ() + 0.5, speedMult);
                }
            }
        }
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level().isClientSide) return InteractionResult.SUCCESS;
        if (!isOwner(player)) {
            player.displayClientMessage(Component.translatable("text.modtek.ai_android_entity.2")
                    .withStyle(ChatFormatting.RED), true);
            return InteractionResult.CONSUME;
        }

        // Swap personality chip
        if (stack.getItem() instanceof PersonalityChipItem chip) {
            AiPersonality old = personality();
            boolean giveBack = chipInstalled;
            int oldQuality = chipQuality;
            chipInstalled = true;
            chipQuality = com.modtek.ai.bench.BenchQuality.of(stack);
            AiPersonality next = chip.personality();
            setPersonality(next);
            if (!player.getAbilities().instabuild) {
                stack.shrink(1);
                ItemStack oldChip = com.modtek.ai.bench.BenchQuality.put(new ItemStack(chipItemFor(old)), oldQuality);
                if (giveBack && !player.getInventory().add(oldChip)) player.drop(oldChip, false);
            }
            com.modtek.core.ModSounds.play(level(), blockPosition(), "surgery.done", 0.7f, 1.2f);
            player.displayClientMessage(next.prefix().append(next.greeting(aiName(), aiVersion(), energy() < 5000))
                    .withStyle(next.chatColor), false);
            return InteractionResult.CONSUME;
        }

        // Upload AI from Neural Drive
        if (stack.getItem() instanceof NeuralDriveItem && NeuralDriveItem.hasAi(stack)) {
            applyIdentity(NeuralDriveItem.aiName(stack), NeuralDriveItem.aiVersion(stack),
                    NeuralDriveItem.aiPersonality(stack), NeuralDriveItem.primaryColor(stack),
                    NeuralDriveItem.accentColor(stack), player.getUUID());
            if (NeuralDriveItem.xp(stack) > 0) setXp(NeuralDriveItem.xp(stack));
            if (stack.getTag() != null && stack.getTag().contains("Mind")) mind = stack.getTag().getCompound("Mind").copy();
            AiPersonality p = personality();
            if (player instanceof net.minecraft.server.level.ServerPlayer sp) {
                com.modtek.core.diary.Diary.event(sp, "android");
                if (skilled()) com.modtek.core.diary.Diary.event(sp, "android_level");
            }
            com.modtek.core.ModSounds.play(level(), blockPosition(), "surgery.start", 0.7f, 1.25f);
            player.displayClientMessage(p.prefix().append(Component.translatable("ai.modtek.uploaded")).append(" ").append(p.greeting(aiName(), aiVersion(), false))
                    .withStyle(p.chatColor), false);
            return InteractionResult.CONSUME;
        }

        // Sneak + Engineering Wrench -> pack safely back to items (drops backpack too!)
        if (player.isShiftKeyDown() && stack.is(ModItems.ENGINEERING_WRENCH.get())) {
            dropContents();
            if (builtFromChassis) spawnAtLocation(new ItemStack(ModItems.ANDROID_CHASSIS.get()));
            com.modtek.core.ModSounds.play(level(), blockPosition(), "mechanical_arm.grab", 0.65f, 0.95f);
            discard();
            return InteractionResult.CONSUME;
        }

        // Sneak + empty hand -> cycle mode
        if (player.isShiftKeyDown() && stack.isEmpty()) {
            cycleMode();
            AiPersonality p = personality();
            player.displayClientMessage(p.prefix().append(p.modeLine(modeName())).withStyle(p.chatColor), true);
            return InteractionResult.CONSUME;
        }

        // Normal right-click -> open Android GUI (9-slot backpack + HP/FE + mode buttons)
        if (stack.isEmpty()) {
            if (player instanceof net.minecraft.server.level.ServerPlayer sp) {
                net.minecraftforge.network.NetworkHooks.openScreen(sp, new net.minecraft.world.MenuProvider() {
                    @Override
                    public Component getDisplayName() {
                        return Component.literal(aiName() + " v" + aiVersion() + ".0");
                    }
                    @Override
                    public net.minecraft.world.inventory.AbstractContainerMenu createMenu(int id, net.minecraft.world.entity.player.Inventory inv, Player p) {
                        return new AndroidMenu(id, inv, AiAndroidEntity.this);
                    }
                }, buf -> buf.writeVarInt(getId()));
            }
            return InteractionResult.CONSUME;
        }
        return super.mobInteract(player, hand);
    }

    /** Montado com um Chassi (que volta ao recolher). So o Drive no chao nao devolve um chassi que ninguem gastou. */
    private boolean builtFromChassis = true;
    /** Um chip de verdade foi encaixado neste androide. */
    private boolean chipInstalled;
    private int chipQuality;

    public void setBuiltFromChassis(boolean v) { builtFromChassis = v; }

    /** Mochila, Drive com a IA (e a bateria que ela tinha) e o chip encaixado. */
    private void dropContents() {
        for (ItemStack bi : backpack.removeAllItems()) if (!bi.isEmpty()) spawnAtLocation(bi);
        ItemStack drive = new ItemStack(ModItems.NEURAL_DRIVE.get());
        NeuralDriveItem.writeAi(drive, aiName(), aiVersion(), personality(), primaryColor(), accentColor());
        NeuralDriveItem.writeEnergy(drive, energy());
        NeuralDriveItem.writeXp(drive, xp());
        drive.getOrCreateTag().put("Mind", mind.copy());
        spawnAtLocation(drive);
        if (chipInstalled) spawnAtLocation(com.modtek.ai.bench.BenchQuality.put(new ItemStack(chipItemFor(personality())), chipQuality));
        chipInstalled = false;
        chipQuality = 0;
        for (ItemStack r : com.modtek.surgery.RigWork.contents(this)) spawnAtLocation(r);
        setRig(com.modtek.surgery.Rig.NONE);
    }

    /** Destruido: perde o chassi, mas a IA e a mochila ficam. */
    @Override
    protected void dropEquipment() {
        super.dropEquipment();
        dropContents();
    }

    public static net.minecraft.world.item.Item chipItemFor(AiPersonality p) {
        return switch (p) {
            case ENGINEER -> ModItems.CHIP_ENGINEER.get();
            case SENTINEL -> ModItems.CHIP_SENTINEL.get();
            case CHAOTIC -> ModItems.CHIP_CHAOTIC.get();
            case COMPANION -> ModItems.CHIP_COMPANION.get();
            default -> ModItems.CHIP_ANALYST.get();
        };
    }

    @Override
    public boolean fireImmune() {
        return true;
    }

    @Override
    public boolean canBreatheUnderwater() {
        return true;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putString("AiName", aiName());
        tag.putInt("AiVersion", aiVersion());
        tag.putString("Personality", personality().id);
        tag.putInt("PrimaryColor", primaryColor());
        tag.putInt("AccentColor", accentColor());
        tag.putInt("BodyColor", bodyColor());
        tag.putInt("TrimColor", trimColor());
        tag.putInt("SkinStyle", skinStyle());
        tag.putString("Skin", skinId());
        tag.putString("Traits", traits().save());
        tag.putInt("Mode", mode());
        tag.putInt("Energy", energy());
        tag.putString("Rig", rig().save());
        if (!parts.isEmpty()) tag.put("Parts", parts.copy());
        if (reserve()) tag.putBoolean("Reserve", true);
        tag.putInt("Xp", xp());
        tag.putBoolean("FromChassis", builtFromChassis);
        tag.putBoolean("ChipInstalled", chipInstalled);
        tag.putInt("ChipQ", chipQuality);
        if (ownerUuid() != null) tag.putUUID("Owner", ownerUuid());
        if (anchor != null) tag.putLong("Anchor", anchor.asLong());
        tag.put("Backpack", backpack.createTag());
        if (job != null) tag.put("Job", job.save());
        if (task != null) tag.put("Task", task.save());
        tag.put("Mind", mind.copy());
        if (pilot != null) tag.putUUID("Pilot", pilot);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        entityData.set(AI_NAME, tag.getString("AiName"));
        entityData.set(AI_VERSION, Math.max(1, tag.getInt("AiVersion")));
        entityData.set(PERSONALITY, AiPersonality.byId(tag.getString("Personality")).id);
        if (tag.contains("PrimaryColor")) entityData.set(PRIMARY_COLOR, tag.getInt("PrimaryColor"));
        if (tag.contains("AccentColor")) entityData.set(ACCENT_COLOR, tag.getInt("AccentColor"));
        if (tag.contains("BodyColor")) entityData.set(BODY_COLOR, tag.getInt("BodyColor"));
        if (tag.contains("TrimColor")) entityData.set(TRIM_COLOR, tag.getInt("TrimColor"));
        if (tag.contains("SkinStyle")) entityData.set(SKIN_STYLE, Math.floorMod(tag.getInt("SkinStyle"), 4));
        setSkinId(tag.getString("Skin"));
        builtFromChassis = !tag.contains("FromChassis") || tag.getBoolean("FromChassis");
        chipInstalled = tag.getBoolean("ChipInstalled");
        chipQuality = tag.getInt("ChipQ");
        entityData.set(MODE, tag.getInt("Mode"));
        entityData.set(RIG, com.modtek.surgery.Rig.load(tag.getString("Rig")).save());                 // antes da carga: o nucleo diz quanto cabe
        setEnergy(tag.contains("Energy") ? tag.getInt("Energy") : MAX_ENERGY / 2);
        entityData.set(XP, tag.getInt("Xp"));
        setParts(tag.getCompound("Parts").copy());
        entityData.set(RESERVE, tag.getBoolean("Reserve"));
        setNoGravity(false);                                                                    // o enxame se desfaz quando o corpo descarrega
        if (tag.hasUUID("Owner")) entityData.set(OWNER_UUID, Optional.of(tag.getUUID("Owner")));
        if (tag.contains("Anchor")) anchor = BlockPos.of(tag.getLong("Anchor"));
        if (tag.contains("Backpack")) backpack.fromTag(tag.getList("Backpack", net.minecraft.nbt.Tag.TAG_COMPOUND));
        job = tag.contains("Job") ? MineJob.load(tag.getCompound("Job"), level().getMinBuildHeight()) : null;
        task = tag.contains("Task") ? BodyTask.load(tag.getCompound("Task")) : null;
        mind = tag.getCompound("Mind").copy();
        pilot = tag.hasUUID("Pilot") ? tag.getUUID("Pilot") : null;
        updateBusy();
        setTraits(RobotTraits.load(tag.getString("Traits")));
        updateDisplayName();
    }
}
