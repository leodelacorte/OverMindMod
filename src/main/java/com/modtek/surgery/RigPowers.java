package com.modtek.surgery;

import com.modtek.ModTek;
import com.modtek.core.ModNetwork;
import com.modtek.core.machine.Protection;
import com.modtek.robotics.AiAndroidEntity;
import com.modtek.sovereign.artillery.ArtilleryServer;
import com.modtek.surgery.Rig.Module;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TieredItem;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.ForgeHooks;
import net.minecraftforge.common.Tags;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Modulos da Fase 2: os que o jogador aciona pela tecla e os que agem sozinhos. O servidor decide tudo; o cliente so pede. */
@Mod.EventBusSubscriber(modid = ModTek.MOD_ID)
public final class RigPowers {
    private static final String WAIT = "ModTekModWait", MODE = "ModTekDrill", SPRINT = "ModTekSprint", ARMED = "ModTekBlast";
    public static final String HOME = "ModTekHome";
    static final String GROUND = "ModTekGround";
    /** Modos da broca: desligada, 3x3, veio. */
    public static final int OFF = 0, AREA = 1, VEIN = 2;
    private static final int[] VEIN_MAX = {0, 0, 32, 64, 128}, HOME_FE = {0, 400_000, 300_000, 200_000, 100_000}, HOME_WAIT = {0, 1200, 900, 600, 300},
            CHARGE = {0, 1_000, 5_000, 25_000, 100_000};
    private static final float[] PLASMA = {0, 8, 14, 22, 34};
    public static final int RESCUE_FE = 500_000;
    /** Efeitos vistos por quem esta perto. */
    public static final int FX_PLASMA = 0, FX_CLAW = 1, FX_WELD = 2, FX_BLINK = 3, FX_BLAST = 4, FX_SLAM = 5, FX_DOCK = 6, FX_ECHO = 7;

    private static boolean digging;

    private RigPowers() {}

    public static int magnetRange(int lv) { return lv == 0 ? 0 : 2 + 3 * lv; }

    public static int aimRange(int lv) { return 16 * lv; }

    public static int clawRange(int lv) { return 8 + 8 * lv; }

    public static int blinkRange(int lv) { return 2 + 6 * lv; }

    // ------------------------------------------------------------------ tecla
    /** O jogador acionou o modulo. Devolve a chave do aviso, ou null se fez (ou ja avisou). */
    public static String use(ServerPlayer p, Module m) {
        if (!PlayerBodyState.isSynthetic(p) || !p.isAlive() || p.isSpectator() || SurgeryScene.busy(p) || BodyPilot.active(p)) return null;
        int lv = RigEffects.active(p, m);
        if (lv == 0) return Rig.of(p).active(m) > 0 ? "no_power" : "empty";
        CompoundTag waits = p.getPersistentData().getCompound(WAIT);
        long now = p.level().getGameTime(), until = waits.getLong(m.id());
        if (until > now && until < now + 2400) return "wait";
        int wait = 4;
        String no = null;
        switch (m) {
            case DRILL -> drillMode(p, lv);
            case PLASMA -> {
                no = plasma(p, lv);
                wait = 12;
            }
            case CLAW -> {
                no = claw(p, lv);
                wait = 10;
            }
            case WELDER -> no = weld(p, lv);
            case BLINK -> {
                no = blink(p, lv);
                wait = 20;
            }
            case HOME -> {
                boolean mark = p.isShiftKeyDown();
                no = home(p, lv);
                wait = mark ? 10 : HOME_WAIT[lv];
            }
            case BLAST -> no = blast(p, lv);
            case LIGHT -> {
                no = BodyWaves.light(p, lv);
                wait = 10;
            }
            case WAVE -> {
                no = BodyWaves.wave(p, lv);
                wait = 50;
            }
            case ECHO -> {
                no = BodyWaves.echo(p, lv);
                wait = 100;
            }
            default -> no = "bad";
        }
        if (no != null) return no;
        waits.putLong(m.id(), now + wait);
        p.getPersistentData().put(WAIT, waits);
        return null;
    }

    static void say(ServerPlayer p, String key, Object... a) { p.displayClientMessage(Component.translatable("message.modtek.rig." + key, a).withStyle(ChatFormatting.AQUA), true); }

    public static float plasma(int lv) { return PLASMA[lv]; }

    /** Metal liquido que cada poder tira do corpo para se formar (tabela de {@link com.modtek.sovereign.energy.MetalCosts}). */
    public static float metal(Module m, int lv) {
        return switch (m) {
            case PLASMA -> 14 + 6 * lv;
            case CLAW -> 8;
            case WELDER -> 5;
            case BLINK -> 15;
            case LIGHT -> 6;
            case WAVE -> 8;
            case ECHO -> 12;
            case HOME -> 60;
            case BLAST -> 200;
            case DRILL -> .4f;
            default -> 0;
        };
    }

    /** Paga carga e metal juntos: ou os dois, ou nada. Devolve a chave do aviso, ou null. */
    static String pay(ServerPlayer p, int fe, float metal) {
        if (!p.getAbilities().instabuild && RigEffects.stored(p) < fe) return "no_power";
        if (!com.modtek.sovereign.energy.MetalReserve.spend(p, metal)) return "no_metal";
        RigEffects.spend(p, fe);
        return null;
    }

    public static void fx(LivingEntity p, int kind, Vec3 to) {
        ModNetwork.CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> p), new ModNetwork.RigFxPacket(kind, p.getId(), to, Rig.of(p).power().color));
    }

    static HitResult aim(Player p, double range, boolean items) {
        Vec3 eye = p.getEyePosition(), end = eye.add(p.getLookAngle().scale(range));
        BlockHitResult b = p.level().clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        if (b.getType() != HitResult.Type.MISS) end = b.getLocation();
        EntityHitResult e = ProjectileUtil.getEntityHitResult(p.level(), p, eye, end, new AABB(eye, end).inflate(1.5),
                x -> x != p && !x.isSpectator() && x.isAlive() && (x instanceof LivingEntity || items && x instanceof ItemEntity), .35f);
        if (e == null) return b;
        Vec3 stop = end;                                                                          // onde a mira toca o alvo, e nao o pe dele
        return new EntityHitResult(e.getEntity(), e.getEntity().getBoundingBox().inflate(.35).clip(eye, stop).orElse(e.getEntity().getBoundingBox().getCenter()));
    }

    // ------------------------------------------------------------------ bracos
    private static String plasma(ServerPlayer p, int lv) {
        String no = pay(p, 3_000 * lv, metal(Module.PLASMA, lv));
        if (no != null) return no;
        HitResult h = aim(p, 48, false);
        float hit = PLASMA[lv] * (RigEffects.marked(p, Docking.Mark.ARC) ? 1.25f : 1);
        Vec3 at = h.getLocation();
        if (h instanceof EntityHitResult e && e.getEntity() instanceof LivingEntity t && ArtilleryServer.canHit(p, t)) {
            t.invulnerableTime = 0;
            t.hurt(p.damageSources().playerAttack(p), hit);
            t.setSecondsOnFire(2 + lv);
        }
        for (LivingEntity t : p.level().getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(2.2), x -> ArtilleryServer.canHit(p, x)))
            if (!(h instanceof EntityHitResult e && e.getEntity() == t)) t.hurt(p.damageSources().playerAttack(p), hit * .4f);
        fx(p, FX_PLASMA, at);
        return null;
    }

    private static String claw(ServerPlayer p, int lv) {
        HitResult h = aim(p, clawRange(lv), true);
        if (h.getType() == HitResult.Type.MISS) return "no_target";
        if (h instanceof EntityHitResult eh) {
            Entity e = eh.getEntity();
            if (e instanceof LivingEntity t && (!ArtilleryServer.canHit(p, t) || t.getMaxHealth() > 100 * lv)) return "too_heavy";
            String no = pay(p, 1_500, metal(Module.CLAW, lv));
            if (no != null) return no;
            Vec3 d = p.getEyePosition().subtract(0, .4, 0).subtract(e.position());
            double n = d.length();
            e.setDeltaMovement(d.normalize().scale(Math.min(2.6, .45 + n * .13)).add(0, Math.min(.5, .12 + n * .018), 0));
            e.fallDistance = 0;
            e.hurtMarked = true;
            fx(p, FX_CLAW, e.position().add(0, e.getBbHeight() / 2, 0));
            return null;
        }
        BlockPos at = ((BlockHitResult) h).getBlockPos();
        ServerLevel l = p.serverLevel();
        BlockState s = l.getBlockState(at);
        float hard = s.getDestroySpeed(l, at);
        if (hard < 0 || hard > 5 * lv || l.getBlockEntity(at) != null || !p.mayBuild() || !l.mayInteract(p, at)) return "too_heavy";
        if (!Protection.canBreak(l, at, s, p.getUUID())) return "protected";
        String no = pay(p, 1_500, metal(Module.CLAW, lv));
        if (no != null) return no;
        List<ItemStack> drops = Block.getDrops(s, l, at, null, p, new ItemStack(net.minecraft.world.item.Items.NETHERITE_PICKAXE));
        l.levelEvent(2001, at, Block.getId(s));
        l.removeBlock(at, false);
        for (ItemStack d : drops) net.minecraftforge.items.ItemHandlerHelper.giveItemToPlayer(p, d);
        fx(p, FX_CLAW, Vec3.atCenterOf(at));
        return null;
    }

    /** Solda: um robo ou golem na mira; o que gasta dentro de uma maquina; ou o item da outra mao. */
    private static String weld(ServerPlayer p, int lv) {
        if (com.modtek.sovereign.energy.MetalReserve.fraction(p) <= 0) return "no_metal";
        HitResult h = aim(p, 6, false);
        if (h instanceof EntityHitResult eh && (eh.getEntity() instanceof AiAndroidEntity || eh.getEntity() instanceof IronGolem)) {
            LivingEntity t = (LivingEntity) eh.getEntity();
            if (t.getHealth() >= t.getMaxHealth()) return "intact";
            String no = pay(p, 1_000 * lv, metal(Module.WELDER, lv));
            if (no != null) return no;
            t.heal(2 * lv);
            fx(p, FX_WELD, h.getLocation());
            return null;
        }
        if (h.getType() == HitResult.Type.BLOCK) {
            var be = p.level().getBlockEntity(((BlockHitResult) h).getBlockPos());
            var items = be == null ? null : be.getCapability(ForgeCapabilities.ITEM_HANDLER).orElse(null);
            if (items != null && p.level().mayInteract(p, be.getBlockPos())) for (int i = 0; i < items.getSlots(); i++) {
                String done = mend(p, items.getStackInSlot(i), lv);
                if (done.equals("intact")) continue;
                if (done.equals("no_power")) return done;
                be.setChanged();
                p.level().sendBlockUpdated(be.getBlockPos(), be.getBlockState(), be.getBlockState(), 2);
                fx(p, FX_WELD, h.getLocation());
                return null;
            }
        }
        ItemStack held = p.getOffhandItem().isDamaged() ? p.getOffhandItem() : p.getMainHandItem();
        String done = mend(p, held, lv);
        if (!done.isEmpty()) return done;
        fx(p, FX_WELD, p.getEyePosition().add(p.getLookAngle().scale(.7)).subtract(0, .35, 0));
        return null;
    }

    /** 5% por Mk a cada uso, 60 FE por ponto. As pecas do proprio corpo so se reparam com metal. */
    private static String mend(LivingEntity p, ItemStack s, int lv) {
        if (!s.isDamaged() || s.getItem() instanceof com.modtek.sovereign.item.SovereignArmorItem) return "intact";
        int n = Math.min(s.getDamageValue(), Math.max(1, s.getMaxDamage() * lv / 20));
        if (!RigEffects.spend(p, n * 60)) return "no_power";
        SkinLayer.drain(p, metal(Module.WELDER, lv));
        s.setDamageValue(s.getDamageValue() - n);
        return "";
    }

    /** Conserta de uma vez as pecas gastas dentro desta maquina. */
    public static boolean mendInside(LivingEntity who, net.minecraft.world.level.block.entity.BlockEntity be, int lv) {
        var items = be.getCapability(ForgeCapabilities.ITEM_HANDLER).orElse(null);
        if (items == null || be instanceof net.minecraft.world.level.block.entity.BaseContainerBlockEntity) return false;      // bau e do dono: nao mexe
        boolean any = false;
        for (int i = 0; i < items.getSlots(); i++) for (int k = 0; k < 20 && mend(who, items.getStackInSlot(i), lv).isEmpty(); k++) any = true;
        if (any) be.setChanged();
        return any;
    }

    // ------------------------------------------------------------------ broca
    public static int drill(Player p) { return Math.min(p.getPersistentData().getInt(MODE), RigEffects.active(p, Module.DRILL) >= 2 ? VEIN : RigEffects.active(p, Module.DRILL)); }

    private static void drillMode(ServerPlayer p, int lv) {
        int next = (drill(p) + 1) % (lv >= 2 ? 3 : 2);
        p.getPersistentData().putInt(MODE, next);
        say(p, "drill." + next);
        p.playNotifySound(com.modtek.sovereign.registry.ModSounds.SERVO_OPEN.get(), net.minecraft.sounds.SoundSource.PLAYERS, .4f, 1.2f + next * .2f);
    }

    private static boolean bare(Player p) { return !(p.getMainHandItem().getItem() instanceof TieredItem) && p.getMainHandItem().getItem().getDestroySpeed(p.getMainHandItem(), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState()) <= 1; }

    /** De mao vazia a broca fura como uma picareta de netherite. */
    @SubscribeEvent
    public static void onHarvest(PlayerEvent.HarvestCheck e) {
        if (!e.canHarvest() && RigEffects.active(e.getEntity(), Module.DRILL) > 0 && bare(e.getEntity())) e.setCanHarvest(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onSpeed(PlayerEvent.BreakSpeed e) {
        int lv = RigEffects.active(e.getEntity(), Module.DRILL);
        if (lv > 0 && bare(e.getEntity())) e.setNewSpeed(Math.max(e.getNewSpeed(), e.getOriginalSpeed() * (6 + 2 * lv)));
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onBreak(BlockEvent.BreakEvent e) {
        if (digging || !(e.getPlayer() instanceof ServerPlayer p) || !PlayerBodyState.isSynthetic(p) || p.isShiftKeyDown()) return;
        int mode = drill(p), lv = RigEffects.active(p, Module.DRILL);
        if (mode == OFF || !ForgeHooks.isCorrectToolForDrops(e.getState(), p)) return;
        List<BlockPos> more = mode == AREA ? area(p, e.getPos(), e.getState()) : vein(p, e.getPos(), e.getState(), VEIN_MAX[lv]);
        digging = true;
        try {
            for (BlockPos q : more) {
                if (pay(p, 100, metal(Module.DRILL, lv)) != null) break;
                p.gameMode.destroyBlock(q);                                                      // passa por tudo: protecao, ferramenta, sorte
            }
        } finally {
            digging = false;
        }
    }

    private static List<BlockPos> area(ServerPlayer p, BlockPos at, BlockState from) {
        Direction.Axis a = p.pick(p.getBlockReach() + 1, 1, false) instanceof BlockHitResult h && h.getType() == HitResult.Type.BLOCK && h.getBlockPos().equals(at) ? h.getDirection().getAxis()
                : Direction.getNearest(p.getLookAngle().x, p.getLookAngle().y, p.getLookAngle().z).getAxis();
        List<BlockPos> out = new ArrayList<>();
        float hard = Math.max(1.5f, from.getDestroySpeed(p.level(), at));
        for (int i = -1; i <= 1; i++) for (int j = -1; j <= 1; j++) {
            if (i == 0 && j == 0) continue;
            BlockPos q = a == Direction.Axis.Y ? at.offset(i, 0, j) : a == Direction.Axis.X ? at.offset(0, i, j) : at.offset(i, j, 0);
            BlockState s = p.level().getBlockState(q);
            float k = s.getDestroySpeed(p.level(), q);
            if (!s.isAir() && k >= 0 && k <= hard * 2.5f && p.level().getBlockEntity(q) == null && ForgeHooks.isCorrectToolForDrops(s, p)) out.add(q);
        }
        return out;
    }

    /** So minerio e tronco: o mesmo bloco, encostado, ate o limite do Mk. */
    private static List<BlockPos> vein(ServerPlayer p, BlockPos at, BlockState from, int max) {
        List<BlockPos> out = new ArrayList<>();
        if (!from.is(Tags.Blocks.ORES) && !from.is(BlockTags.LOGS)) return out;
        Set<BlockPos> seen = new HashSet<>(Set.of(at));
        ArrayDeque<BlockPos> open = new ArrayDeque<>(List.of(at));
        while (!open.isEmpty() && out.size() < max) {
            BlockPos c = open.poll();
            for (BlockPos n : BlockPos.betweenClosed(c.offset(-1, -1, -1), c.offset(1, 1, 1))) {
                if (out.size() >= max || !seen.add(n.immutable()) || !p.level().getBlockState(n).is(from.getBlock())) continue;
                out.add(n.immutable());
                open.add(n.immutable());
            }
        }
        return out;
    }

    // ------------------------------------------------------------------ costas
    private static String blink(ServerPlayer p, int lv) {
        Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
        double range = blinkRange(lv);
        BlockHitResult h = p.level().clip(new ClipContext(eye, eye.add(look.scale(range)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        double far = h.getType() == HitResult.Type.MISS ? range : h.getLocation().distanceTo(eye);
        for (double d = far; d >= 2; d -= .5) {                                                  // recua pela propria mira ate caber
            Vec3 at = eye.add(look.scale(d)).subtract(0, p.getEyeHeight(), 0);
            for (double up = 0; up <= 1; up += .5) {
                Vec3 to = at.add(0, up, 0);
                if (!p.level().isLoaded(BlockPos.containing(to)) || !p.level().getWorldBorder().isWithinBounds(to.x, to.z)
                        || !p.level().noCollision(p, p.getDimensions(p.getPose()).makeBoundingBox(to))) continue;
                String no = pay(p, (int) (d * 400), metal(Module.BLINK, lv));
                if (no != null) return no;
                Vec3 from = p.position();
                p.stopRiding();
                p.teleportTo(to.x, to.y, to.z);
                p.fallDistance = 0;
                fx(p, FX_BLINK, from.add(0, 1, 0));
                return null;
            }
        }
        return "no_room";
    }

    /** Agachado marca a base aqui; em pe volta para ela. Do Mk3 em diante, de qualquer dimensao. */
    private static String home(ServerPlayer p, int lv) {
        CompoundTag d = p.getPersistentData();
        if (p.isShiftKeyDown()) {
            CompoundTag t = new CompoundTag();
            t.putString("Dim", p.level().dimension().location().toString());
            t.putDouble("X", p.getX());
            t.putDouble("Y", p.getY());
            t.putDouble("Z", p.getZ());
            d.put(HOME, t);
            say(p, "home_set");
            return null;
        }
        if (!d.contains(HOME)) return "home_none";
        CompoundTag t = d.getCompound(HOME);
        ResourceLocation id = ResourceLocation.tryParse(t.getString("Dim"));
        ServerLevel to = id == null ? null : p.server.getLevel(ResourceKey.create(Registries.DIMENSION, id));
        if (to == null) return "home_none";
        if (to != p.level() && lv < 3) return "home_far";
        Vec3 at = new Vec3(t.getDouble("X"), t.getDouble("Y"), t.getDouble("Z"));
        to.getChunkAt(BlockPos.containing(at));
        int up = 0;
        while (up < 4 && !to.noCollision(p.getDimensions(p.getPose()).makeBoundingBox(at.add(0, up, 0)))) up++;
        if (up == 4) return "no_room";
        String no = pay(p, HOME_FE[lv], metal(Module.HOME, lv));
        if (no != null) return no.equals("no_power") ? "home_power" : no;
        fx(p, FX_BLINK, p.position().add(0, 1, 0));
        p.stopRiding();
        p.teleportTo(to, at.x, at.y + up, at.z, p.getYRot(), p.getXRot());
        p.fallDistance = 0;
        fx(p, FX_BLINK, at.add(0, 1, 0));
        say(p, "home_ok");
        return null;
    }

    // ------------------------------------------------------------------ tronco
    /** Pede confirmacao. Gasta toda a carga e deixa o corpo por um fio, mas nao quebra blocos nem mata quem usa. */
    private static String blast(ServerPlayer p, int lv) {
        long now = p.level().getGameTime(), armed = p.getPersistentData().getLong(ARMED);
        if (RigEffects.stored(p) < RobotBody.capacity(p) / 2 && !p.getAbilities().instabuild) return "blast_power";
        if (armed < now || armed > now + 60) {
            p.getPersistentData().putLong(ARMED, now + 60);
            say(p, "blast_arm");
            com.modtek.core.ModSounds.play(p.level(), p.blockPosition(), "alarm.warn", 1, 1.4f);
            return null;
        }
        p.getPersistentData().remove(ARMED);
        SkinLayer.drain(p, metal(Module.BLAST, lv));
        double r = 6 + 2 * lv;
        for (LivingEntity t : p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(r), x -> ArtilleryServer.canHit(p, x) && x.distanceTo(p) <= r)) {
            t.invulnerableTime = 0;
            t.hurt(p.damageSources().playerAttack(p), 25f * lv * (float) (1.1 - t.distanceTo(p) / r * .6));
            Vec3 d = t.position().subtract(p.position()).normalize();
            t.push(d.x * 1.4, .6, d.z * 1.4);
        }
        if (!p.getAbilities().instabuild) {
            RobotBody.setBattery(p, 0);
            p.setHealth(Math.min(p.getHealth(), 2));
        }
        fx(p, FX_BLAST, p.position().add(0, 1, 0));
        return null;
    }

    /** Blindagem: Mk1 fogo e lava, Mk2 frio e magia, Mk3 definhar e metade das explosoes, Mk4 resgate do vazio. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onAttack(LivingAttackEvent e) {
        LivingEntity who = e.getEntity();
        if (who.level().isClientSide) return;
        int lv = suit(who);
        if (lv == 0) return;
        var src = e.getSource();
        boolean stop = src.is(DamageTypeTags.IS_FIRE) || lv >= 2 && (src.is(DamageTypeTags.IS_FREEZING) || src.is(DamageTypes.MAGIC) || src.is(DamageTypes.INDIRECT_MAGIC)) || lv >= 3 && src.is(DamageTypes.WITHER);
        if (stop && RigEffects.spend(who, 100)) e.setCanceled(true);
        else if (lv >= 4 && src.is(DamageTypes.FELL_OUT_OF_WORLD) && who instanceof ServerPlayer p && rescue(p)) e.setCanceled(true);
    }

    private static int suit(LivingEntity e) { return e instanceof Player || e instanceof AiAndroidEntity ? RigEffects.active(e, Module.SUIT) : 0; }

    private static boolean rescue(ServerPlayer p) {
        CompoundTag t = p.getPersistentData().getCompound(GROUND);
        if (!t.getString("Dim").equals(p.level().dimension().location().toString()) || !RigEffects.spend(p, RESCUE_FE)) return false;
        p.teleportTo(t.getDouble("X"), t.getDouble("Y") + .1, t.getDouble("Z"));
        p.setDeltaMovement(Vec3.ZERO);
        p.hurtMarked = true;
        p.fallDistance = 0;
        fx(p, FX_BLINK, p.position().add(0, 1, 0));
        say(p, "rescued");
        return true;
    }

    /** Mira: pelas costas, cada Mk soma 15% de dano. Blindagem Mk3: metade da explosao. */
    @SubscribeEvent
    public static void onHurt(LivingHurtEvent e) {
        if (e.getEntity().level().isClientSide) return;
        if (e.getSource().is(DamageTypeTags.IS_EXPLOSION) && suit(e.getEntity()) >= 3 && RigEffects.spend(e.getEntity(), 1_000)) e.setAmount(e.getAmount() * .5f);
        if (e.getSource().getEntity() instanceof ServerPlayer p && PlayerBodyState.isSynthetic(p)) {
            int lv = RigEffects.active(p, Module.TARGET);
            if (lv > 0 && behind(p, e.getEntity())) e.setAmount(e.getAmount() * (1 + .15f * lv));
        }
    }

    /** Este jogador esta nas costas do alvo? */
    public static boolean behind(Player p, LivingEntity t) {
        Vec3 d = p.position().subtract(t.position());
        float yaw = t.yBodyRot * Mth.DEG_TO_RAD;
        double n = Math.hypot(d.x, d.z);
        return n > .1 && (-Mth.sin(yaw) * d.x + Mth.cos(yaw) * d.z) / n < -.35;
    }

    private static void magnet(ServerPlayer p, int lv) {
        double r = magnetRange(lv);
        for (ItemEntity i : p.level().getEntitiesOfClass(ItemEntity.class, p.getBoundingBox().inflate(r), x -> x.isAlive() && !x.hasPickUpDelay() && !x.getPersistentData().getBoolean("PreventRemoteMovement"))) {
            Vec3 d = p.position().add(0, .6, 0).subtract(i.position());
            if (d.length() < 1.2 || p.getInventory().getSlotWithRemainingSpace(i.getItem()) < 0 && p.getInventory().getFreeSlot() < 0) continue;
            i.setDeltaMovement(d.normalize().scale(.45));
            i.hasImpulse = true;
        }
    }

    /** Carrega o que esta na mochila; nunca deixa o corpo abaixo de 10%. */
    private static void charger(ServerPlayer p, int lv) {
        int left = Math.min(CHARGE[lv], RigEffects.stored(p) - RobotBody.capacity(p) / 10), start = left;
        if (left <= 0) return;
        var inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize() && left > 0; i++) {
            int max = left;
            left -= inv.getItem(i).getCapability(ForgeCapabilities.ENERGY).map(s -> s.canReceive() ? s.receiveEnergy(max, false) : 0).orElse(0);
        }
        if (left < start) RigEffects.spend(p, start - left);
    }

    // ------------------------------------------------------------------ a cada tick
    /** Uma vez por tick, no servidor. */
    public static void tick(ServerPlayer p) {
        int t = p.tickCount;
        BodyWaves.tick(p);
        if (p.isOnFire() && RigEffects.active(p, Module.SUIT) > 0 && RigEffects.spend(p, 5)) p.clearFire();
        int mag = t % 2 == 0 && !p.isShiftKeyDown() ? RigEffects.active(p, Module.MAGNET) : 0;
        if (mag > 0) magnet(p, mag);
        if (t % 20 == 0) {
            int ch = RigEffects.active(p, Module.CHARGER);
            if (ch > 0) charger(p, ch);
            if (p.onGround() && p.level().getBlockState(p.blockPosition().below()).isCollisionShapeFullBlock(p.level(), p.blockPosition().below())) {
                CompoundTag g = new CompoundTag();
                g.putString("Dim", p.level().dimension().location().toString());
                g.putDouble("X", p.getX());
                g.putDouble("Y", p.getY());
                g.putDouble("Z", p.getZ());
                p.getPersistentData().put(GROUND, g);
            }
        }
        if (t % 5 == 0) {                                                                         // super corrida: embala em 3 segundos
            int lv = p.isSprinting() && !p.getAbilities().flying ? RigEffects.active(p, Module.DASH) : 0;
            int run = lv == 0 ? 0 : Math.min(12, p.getPersistentData().getInt(SPRINT) + 1);
            p.getPersistentData().putInt(SPRINT, run);
            if (run > 2 && !RigEffects.spend(p, 10 * lv)) run = 0;
            RigEffects.dash(p, run <= 2 ? 0 : lv * .4 * run / 12);
        }
    }

    /** Aderencia: roda nos dois lados, porque quem anda e o cliente. Mk1 agua, Mk2 parede, Mk3 lava, Mk4 parede mais rapido. */
    @SubscribeEvent
    public static void onMove(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        Player p = e.player;
        int lv = p.isSpectator() || p.getAbilities().flying || p.isPassenger() ? 0 : RigEffects.active(p, Module.GRIP);
        if (lv == 0) return;
        Vec3 v = p.getDeltaMovement();
        if (!p.isShiftKeyDown() && v.y <= .05) {
            BlockPos at = BlockPos.containing(p.getX(), p.getY() + .1, p.getZ());
            var f = p.level().getFluidState(at);
            if (f.isEmpty()) f = p.level().getFluidState(at = at.below());
            boolean ok = f.is(FluidTags.WATER) || lv >= 3 && f.is(FluidTags.LAVA);
            double top = at.getY() + f.getHeight(p.level(), at);
            if (ok && p.level().getFluidState(at.above()).isEmpty() && p.getY() <= top + .12 && p.getY() > top - .55) {
                p.setDeltaMovement(v.x, Math.max(0, Math.min(.12, (top - p.getY()) * .5)), v.z);
                p.setOnGround(true);
                p.fallDistance = 0;
                return;
            }
        }
        if (lv >= 2 && p.horizontalCollision && !p.onGround() && p.level().isClientSide && p.isLocalPlayer()) {
            p.setDeltaMovement(v.x, p.isShiftKeyDown() ? 0 : .16 + .05 * lv, v.z);
            p.fallDistance = 0;
        }
    }
}
