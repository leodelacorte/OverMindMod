package com.modtek.robotics;

import com.modtek.sovereign.energy.ForgedMetal;
import com.modtek.surgery.RigWork;
import com.modtek.surgery.SurgeryScene;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import com.modtek.ai.AiPersonality;
import com.modtek.core.ModBlockEntities;
import com.modtek.core.ModEntities;
import com.modtek.surgery.AdvancedSurgeryStationBlockEntity;
import com.modtek.surgery.CryoChamberBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.Comparator;
import java.util.UUID;

/** Cabine da Estacao de Skin: segura o corpo robotico de pe no meio e acha a maca e a camara criogenica por perto. */
public class AndroidSkinStationBlockEntity extends BlockEntity {
    /** Alcance do cabo, do meio da cabine ate a maca ou a camara. */
    public static final int LINK = 7;
    private static final int PAINT_TICKS = 50;

    @Nullable
    private UUID body;
    private int missing;
    @Nullable
    private BlockPos table, cryo;
    private int age;
    /** Metal derretido no tanque da frente. */
    public static final int METAL_MAX = 4000;
    /** Quanto dura o reparo; o filme do cliente acompanha. */
    public static final int REPAIR_TICKS = 130;
    private ForgedMetal metal = ForgedMetal.IRON;
    private float units;
    @Nullable
    private LivingEntity patient;
    private int repairing;
    private float pace, credit;
    /** Montagem de modulo em andamento: a troca de verdade, feita quase no fim. */
    @Nullable
    private java.util.function.BooleanSupplier work;
    public static final int RIG_TICKS = 84;
    /** So no cliente: quanto dura o trabalho dos bracos, e se e montagem em vez de metal. */
    private int span = REPAIR_TICKS;
    private boolean rigging;
    /** So no cliente: nivel do tanque, subindo e descendo suave. */
    private float shown = -1, shownOld;
    /** So no cliente: os bracos estao pintando. */
    private int painting;

    public AndroidSkinStationBlockEntity(BlockPos pos, BlockState state) { super(ModBlockEntities.ANDROID_SKIN_STATION.get(), pos, state); }

    public static float yaw(BlockState s) { return s.getValue(HorizontalDirectionalBlock.FACING).toYRot(); }

    /** Onde os pes do corpo ficam: em cima do disco. */
    public Vec3 stand() { return new Vec3(worldPosition.getX() + .5, worldPosition.getY() + 6 / 16.0, worldPosition.getZ() + .5); }

    /** O corpo na cabine, ou null. */
    @Nullable
    public AiAndroidEntity body() {
        return body != null && level instanceof ServerLevel sl && sl.getEntity(body) instanceof AiAndroidEntity b && b.isAlive() ? b : null;
    }

    @Nullable
    public AdvancedSurgeryStationBlockEntity table() { return level != null && table != null && level.getBlockEntity(table) instanceof AdvancedSurgeryStationBlockEntity t ? t : null; }

    @Nullable
    public CryoChamberBlockEntity cryo() { return level != null && cryo != null && level.getBlockEntity(cryo) instanceof CryoChamberBlockEntity c ? c : null; }

    /** Poe este corpo de pe no meio. */
    public boolean dock(AiAndroidEntity b) {
        if (body() != null || b.pilot() != null || !b.isAlive()) return false;
        body = b.getUUID();
        missing = 0;
        hold(b);
        setChanged();
        return true;
    }

    /** Chama o corpo livre deste jogador que estiver mais perto (8 m). */
    public boolean call(Player p) {
        if (level == null) return false;
        return level.getEntitiesOfClass(AiAndroidEntity.class, new AABB(worldPosition).inflate(8), b -> b.isAlive() && b.ownerUuid() != null && b.isOwner(p) && b.pilot() == null && b.job() == null && !b.held())
                .stream().min(Comparator.comparingDouble(b -> b.distanceToSqr(stand()))).map(this::dock).orElse(false);
    }

    /** Monta um corpo novo com o Chassi, ja no meio da cabine. */
    public boolean deploy(Player p, ItemStack chassis) {
        if (body() != null || !(level instanceof ServerLevel sl)) return false;
        AiAndroidEntity b = ModEntities.AI_ANDROID.get().create(sl);
        if (b == null) return false;
        b.applyIdentity("Unidade-01", 1, AiPersonality.ANALYST, AiPersonality.ANALYST.color, 0xFFAFF4FF, p.getUUID());
        b.setEnergy(AiAndroidEntity.MAX_ENERGY / 2);
        b.setPos(stand());
        sl.addFreshEntity(b);
        dock(b);
        if (!p.getAbilities().instabuild) chassis.shrink(1);
        return true;
    }

    /** Solta o corpo: ele desce pela frente e volta a obedecer. */
    public void release() {
        AiAndroidEntity b = body();
        body = null;
        setChanged();
        if (b == null) return;
        Vec3 out = Vec3.atBottomCenterOf(worldPosition.relative(getBlockState().getValue(HorizontalDirectionalBlock.FACING), 2));
        AABB box = b.getDimensions(b.getPose()).makeBoundingBox(out);
        if (level != null && level.noCollision(b, box)) b.teleportTo(out.x, out.y, out.z);
    }

    private void hold(AiAndroidEntity b) {
        Vec3 at = stand();
        if (b.distanceToSqr(at) > 1e-4) b.teleportTo(at.x, at.y, at.z);
        b.hold(yaw(getBlockState()));
    }

    public void tick() {
        if (level == null) return;
        if (painting > 0) painting--;
        if (level.isClientSide) {
            if (repairing > 0) repairing--;
            shownOld = shown < 0 ? units : shown;
            shown = shownOld + (units - shownOld) * .12f;
            if (repairing > 16 && repairing < span - 12) sparks();
        } else if (repairing > 0) repairTick();
        if (age++ % 40 == 0) findLinks();
        if (!level.isClientSide && age % 100 == 0 && getBlockState().getBlock() instanceof AndroidSkinStationBlock b) b.fill(level, getBlockState(), worldPosition);   // estacao de 1 bloco de um mundo antigo
        if (level.isClientSide || body == null) return;
        AiAndroidEntity b = body();
        if (b == null || b.pilot() != null || b.job() != null) {                              // saiu, morreu, ou ainda esta carregando
            if (b != null || ++missing > 100) {
                body = null;
                setChanged();
            }
            return;
        }
        missing = 0;
        hold(b);
    }

    // ------------------------------------------------------------------ metal e reparo
    public ForgedMetal metal() { return metal; }

    public float units() { return units; }

    public float shownUnits(float pt) { return shown < 0 ? units : shownOld + (shown - shownOld) * pt; }

    /** 0 = parado; de 0 a 1 enquanto conserta. */
    public float repairProgress(float pt) { return repairing <= 0 ? 0 : 1 - (repairing - pt) / span; }

    public boolean rigging() { return rigging && repairing > 0; }

    /** Derrete um item no tanque. Devolve a chave do aviso; "metal_in" = entrou. */
    public String insert(Player p, ItemStack held) {
        ForgedMetal.Melt m = ForgedMetal.melt(held.getItem());
        if (m == null || m.metal().detailOnly()) return "metal_bad";
        if (units >= 1 && m.metal() != metal) return "metal_other";
        if (units + m.units() > METAL_MAX) return "metal_full";
        metal = m.metal();
        units += m.units();
        if (!p.getAbilities().instabuild) held.shrink(1);
        sync();
        return "metal_in";
    }

    /** Pela tela: derrete ate {@code max} itens deste tipo tirados da mochila. Devolve "metal_in" ou por que nao entrou. */
    public String melt(Player p, net.minecraft.world.item.Item item, int max) {
        String key = "metal_missing";
        int n = 0;
        for (ItemStack s : p.getInventory().items) {
            while (n < max && s.is(item)) {
                key = insert(p, s);
                if (!key.equals("metal_in")) return n > 0 ? "metal_in" : key;
                n++;
            }
        }
        return key;
    }

    /** Esvazia o tanque em lingotes; a sobra menor que um lingote se perde. */
    public ItemStack drain() {
        ItemStack out = metal.ingot().copyWithCount((int) (units / metal.unitsPerIngot()));
        units = 0;
        sync();
        return out;
    }

    /** Comeca o reparo do corpo na cabine, ou da armadura (ou do corpo) deste jogador, que vai para o meio. Devolve a chave do aviso. */
    public String startRepair(ServerPlayer p) {
        if (repairing > 0 || SurgeryScene.busy(p)) return "repair_busy";
        AiAndroidEntity b = body();
        if (b != null) {
            if (!b.isOwner(p)) return "not_yours";
            float need = MetalRepair.need(b, metal);
            if (need < 1) return "repair_occupied";
            if (units < 1) return "metal_empty";
            begin(b, need);
            return "repair_start";
        }
        ForgedMetal want = MetalRepair.wants(p);
        if (want == null) return "repair_none";
        float need = MetalRepair.need(p);
        if (need < 1) return "repair_fine";
        if (units < 1) return "metal_empty";
        if (want != metal) return "metal_wrong";
        seat(p);
        begin(p, need);
        SurgeryScene.show(p, SurgeryScene.REPAIR, worldPosition, stand(), 0, REPAIR_TICKS + 6);
        return "repair_start";
    }

    /** Poe o jogador de pe no meio, de frente. */
    private void seat(ServerPlayer p) {
        p.stopRiding();
        p.getAbilities().flying = false;
        p.onUpdateAbilities();
        Vec3 at = stand();
        p.connection.teleport(at.x, at.y, at.z, yaw(getBlockState()), 0);
        p.setYHeadRot(yaw(getBlockState()));
    }

    private void unseat(ServerPlayer p) {
        Vec3 out = Vec3.atBottomCenterOf(worldPosition.relative(getBlockState().getValue(HorizontalDirectionalBlock.FACING), 2));
        if (level.noCollision(p, p.getDimensions(net.minecraft.world.entity.Pose.STANDING).makeBoundingBox(out))) p.connection.teleport(out.x, out.y, out.z, yaw(getBlockState()), 0);
    }

    // ------------------------------------------------------------------ modulos
    /**
     * Monta ou desmonta no corpo em uso, ou no que esta na cabine (o seu mais perto entra nela). Devolve a chave do aviso, ou
     * null se comecou. Ligar e desligar e na hora; o resto os bracos soldam, e a troca acontece quase no fim.
     */
    @Nullable
    public String rig(ServerPlayer p, int action, int i) {
        if (repairing > 0 || SurgeryScene.busy(p)) return "busy";
        LivingEntity who = p;
        if (!com.modtek.surgery.PlayerBodyState.isSynthetic(p)) {
            if (body() == null) call(p);
            who = body();
            if (who == null) return "nobody";
            if (!body().isOwner(p)) return "not_yours";
        }
        String no = RigWork.check(p, com.modtek.surgery.Rig.of(who), action, i);
        if (no != null) return no;
        if (action == RigWork.TOGGLE) {
            RigWork.commit(p, who, action, i);
            return null;
        }
        if (who == p) seat(p);
        LivingEntity body = who;
        patient = who;
        work = () -> {
            boolean ok = p.isAlive() && !p.hasDisconnected() && RigWork.commit(p, body, action, i);
            p.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.modtek.rig." + (ok ? action == RigWork.REMOVE ? "removed" : "done" : "failed"))
                    .withStyle(ok ? net.minecraft.ChatFormatting.GREEN : net.minecraft.ChatFormatting.GOLD), true);
            return ok;
        };
        repairing = RIG_TICKS;
        level.blockEvent(worldPosition, getBlockState().getBlock(), 3, RIG_TICKS);
        level.playSound(null, worldPosition, com.modtek.sovereign.registry.ModSounds.LIQUID_HISS.get(), SoundSource.BLOCKS, .5f, 1.2f);
        if (who == p) SurgeryScene.show(p, SurgeryScene.MODULE, worldPosition, stand(), action == RigWork.CORE ? 100 + i : i, RIG_TICKS + 6);
        return null;
    }

    private void rigTick(LivingEntity who) {
        if (repairing > 14 && repairing % 9 == 0) level.playSound(null, worldPosition, com.modtek.sovereign.registry.ModSounds.LIQUID_HISS.get(), SoundSource.BLOCKS, .4f, 1.6f + level.random.nextFloat() * .3f);
        if (repairing == 14 && work.getAsBoolean()) level.playSound(null, worldPosition, com.modtek.sovereign.registry.ModSounds.CHIME.get(), SoundSource.BLOCKS, .8f, 1.2f);
        if (repairing > 0) return;
        work = null;
        patient = null;
        if (who instanceof ServerPlayer p) unseat(p);
    }

    private void begin(LivingEntity who, float need) {
        patient = who;
        repairing = REPAIR_TICKS;
        credit = 0;
        pace = need / (REPAIR_TICKS - 40) + .02f;
        level.blockEvent(worldPosition, getBlockState().getBlock(), 2, REPAIR_TICKS);
        level.playSound(null, worldPosition, com.modtek.sovereign.registry.ModSounds.LIQUID_POUR.get(), SoundSource.BLOCKS, .8f, .9f);
    }

    private void repairTick() {
        repairing--;
        LivingEntity who = patient != null && !patient.isRemoved() && patient.level() == level && patient.isAlive() && patient.distanceToSqr(stand()) < 36 ? patient : null;
        if (who == null || who instanceof ServerPlayer p && p.isSpectator()) {
            cancelRepair();
            return;
        }
        if (who instanceof ServerPlayer p) SurgeryScene.hold(p, stand());
        if (work != null) {
            rigTick(who);
            return;
        }
        if (repairing < REPAIR_TICKS - 20 && repairing > 12 && units > 0) {
            credit = Math.min(units, credit + pace);
            float spent = who instanceof Player p ? MetalRepair.step(p, credit) : heal(who, credit);
            credit -= spent;
            units = Math.max(0, units - spent);
            if (repairing % 5 == 0) sync();
            if (repairing % 14 == 0) level.playSound(null, worldPosition, com.modtek.sovereign.registry.ModSounds.LIQUID_HISS.get(), SoundSource.BLOCKS, .35f, 1.5f + level.random.nextFloat() * .3f);
        }
        if (repairing > 0) return;
        patient = null;
        sync();
        level.playSound(null, worldPosition, com.modtek.sovereign.registry.ModSounds.CHIME.get(), SoundSource.BLOCKS, .8f, 1);
        if (!(who instanceof ServerPlayer p)) return;
        boolean all = MetalRepair.need(p) < 5;
        p.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.modtek.skin_station." + (all ? "repair_done" : "repair_partial"))
                .withStyle(all ? net.minecraft.ChatFormatting.GREEN : net.minecraft.ChatFormatting.GOLD), true);
        unseat(p);
    }

    private float heal(LivingEntity e, float budget) {
        float hp = Math.min(e.getMaxHealth() - e.getHealth(), budget / MetalRepair.PER_HEALTH);
        e.setHealth(e.getHealth() + hp);
        float left = budget - hp * MetalRepair.PER_HEALTH;
        if (left > 0 && e instanceof AiAndroidEntity b && b.metalKind().refill() == metal) {
            float fill = Math.min(left, (1 - b.metal()) * com.modtek.sovereign.energy.MetalReserve.MAX);
            b.addMetal(fill);
            left -= fill;
        }
        return budget - left;
    }

    /** Cabine quebrada, ou quem estava nela saiu: para tudo. O metal ja gasto ficou na armadura. */
    public void cancelRepair() {
        if (repairing <= 0 && patient == null) return;
        if (patient instanceof ServerPlayer p) SurgeryScene.stop(p);
        repairing = 0;
        patient = null;
        work = null;
        sync();
        level.blockEvent(worldPosition, getBlockState().getBlock(), 2, 0);
    }

    /** So no cliente: faiscas de solda em volta do corpo. */
    private void sparks() {
        var r = level.random;
        if (r.nextInt(3) != 0) return;
        double a = r.nextDouble() * Math.PI * 2;
        Vec3 at = stand().add(Math.cos(a) * .32, .4 + r.nextDouble() * 1.4, Math.sin(a) * .32);
        for (int i = 0; i < 3; i++) level.addParticle(net.minecraft.core.particles.ParticleTypes.WAX_ON, at.x, at.y, at.z, Math.cos(a) * .5 + r.nextGaussian() * .3, .2, Math.sin(a) * .5 + r.nextGaussian() * .3);
    }

    private void sync() {
        setChanged();
        if (level != null && !level.isClientSide) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 2);
    }

    @Override
    public CompoundTag getUpdateTag() { return saveWithoutMetadata(); }

    @Override
    public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getUpdatePacket() { return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this); }

    public void findLinks() {
        table = nearest(level, worldPosition, AdvancedSurgeryStationBlockEntity.class);
        cryo = nearest(level, worldPosition, CryoChamberBlockEntity.class);
    }

    /** A estacao deste tipo mais perto de {@code from}, no alcance do cabo. */
    @Nullable
    public static BlockPos nearest(Level level, BlockPos from, Class<? extends BlockEntity> type) {
        BlockPos best = null;
        for (int cx = SectionPos.blockToSectionCoord(from.getX() - LINK); cx <= SectionPos.blockToSectionCoord(from.getX() + LINK); cx++) {
            for (int cz = SectionPos.blockToSectionCoord(from.getZ() - LINK); cz <= SectionPos.blockToSectionCoord(from.getZ() + LINK); cz++) {
                if (!level.hasChunk(cx, cz)) continue;
                for (BlockEntity be : level.getChunk(cx, cz).getBlockEntities().values()) {
                    BlockPos p = be.getBlockPos();
                    if (type.isInstance(be) && !be.isRemoved() && Math.abs(p.getX() - from.getX()) <= LINK && Math.abs(p.getZ() - from.getZ()) <= LINK && Math.abs(p.getY() - from.getY()) <= 2
                            && (best == null || p.distSqr(from) < best.distSqr(from))) best = p;
                }
            }
        }
        return best;
    }

    /**
     * Aplica a skin: no corpo em uso, no que esta na cabine, no mais perto do jogador, ou no chassi deitado na maca ligada.
     * Devolve o aviso para o jogador, ou null se nao ha corpo nenhum.
     */
    @Nullable
    public net.minecraft.network.chat.Component apply(Player p, com.modtek.surgery.PlayerBodyState.Skin s, boolean self) {
        if (level == null) return null;
        if (self && com.modtek.surgery.PlayerBodyState.isSynthetic(p)) {
            com.modtek.surgery.PlayerBodyState.setSkin(p, s);
            return net.minecraft.network.chat.Component.translatable("text.modtek.mod_network.1");
        }
        AiAndroidEntity b = body();
        if (b == null || !b.isOwner(p)) b = level.getEntitiesOfClass(AiAndroidEntity.class, new AABB(worldPosition).inflate(8), x -> x.isAlive() && x.isOwner(p))
                .stream().min(Comparator.comparingDouble(x -> x.distanceToSqr(stand()))).orElse(null);
        if (b != null) {
            b.applySkin(s.body(), s.trim(), s.primary(), s.accent(), s.style());
            b.setSkinId(s.tex());
            b.setTraits(s.bot());
            return net.minecraft.network.chat.Component.translatable("text.modtek.mod_network.3", b.aiName());
        }
        findLinks();
        AdvancedSurgeryStationBlockEntity t = table();
        if (t == null || !t.hasChassis()) return null;
        t.setLook(s);
        return net.minecraft.network.chat.Component.translatable("message.modtek.skin_station.on_table");
    }

    /** Os bracos dao uma volta pintando. */
    public void paint() {
        if (level != null) level.blockEvent(worldPosition, getBlockState().getBlock(), 1, PAINT_TICKS);
    }

    @Override
    public boolean triggerEvent(int id, int param) {
        if (id == 2 || id == 3) {
            if (level != null && level.isClientSide) {
                repairing = param;
                span = Math.max(1, param);
                rigging = id == 3;
            }
            return true;
        }
        if (id != 1) return super.triggerEvent(id, param);
        painting = param;
        return true;
    }

    /** 0 = parado; de 0 a 1 enquanto pinta. */
    public float paintProgress(float pt) { return painting <= 0 ? 0f : 1f - (painting - pt) / PAINT_TICKS; }

    @Override
    public AABB getRenderBoundingBox() { return new AABB(worldPosition).inflate(LINK + 1, 3, LINK + 1); }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        if (body != null) tag.putUUID("Body", body);
        tag.putString("Metal", metal.name());
        tag.putFloat("Units", units);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        body = tag.hasUUID("Body") ? tag.getUUID("Body") : null;
        units = Math.max(0, Math.min(METAL_MAX, tag.getFloat("Units")));
        for (ForgedMetal m : ForgedMetal.values()) if (m.name().equals(tag.getString("Metal"))) metal = m;
    }
}
