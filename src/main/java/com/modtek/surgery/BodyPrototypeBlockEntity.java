package com.modtek.surgery;

import com.modtek.ai.AiPersonality;
import com.modtek.ai.ModNetworkSavedData;
import com.modtek.core.ModBlockEntities;
import com.modtek.core.ModEntities;
import com.modtek.core.ModItems;
import com.modtek.core.diary.Diary;
import com.modtek.machines.MonitoredPlant;
import com.modtek.robotics.AiAndroidEntity;
import com.modtek.robotics.NeuralDriveItem;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Containers;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * O primeiro corpo, montado aos poucos na oficina. Cada parte pede pecas de uma era; com a ultima ele desce do suporte e vira um
 * Androide. Enquanto esta ali, ajuda as maquinas por perto: 1 com o braco, 2 com o tronco, 3 com a cabeca.
 */
public class BodyPrototypeBlockEntity extends BlockEntity {
    public static final int NONE = 0, ARM = 1, TORSO = 2, HEAD = 3, LEGS = 4;
    private static final int RANGE = 4, LINES = 4;

    private int stage, said;
    private boolean busy;
    private ItemStack drive = ItemStack.EMPTY;

    public BodyPrototypeBlockEntity(BlockPos pos, BlockState s) { super(ModBlockEntities.BODY_PROTOTYPE.get(), pos, s); }

    public int stage() { return stage; }

    /** Ajudando alguma maquina agora. */
    public boolean busy() { return busy; }

    /** Pecas da parte {@code next}. */
    public static List<ItemStack> parts(int next) {
        return switch (next) {
            case ARM -> List.of(new ItemStack(ModItems.part("precision_shaft"), 2), new ItemStack(ModItems.part("bearing_ring"), 2), new ItemStack(ModItems.BRASS_INGOT.get(), 2));
            case TORSO -> List.of(new ItemStack(ModItems.CARBON_STEEL_INGOT.get(), 4), new ItemStack(ModItems.part("hardened_shaft"), 2), new ItemStack(ModItems.part("instrument_housing")));
            case HEAD -> List.of(new ItemStack(ModItems.NEURAL_DRIVE.get()), new ItemStack(ModItems.part("circuit_die")));
            case LEGS -> List.of(new ItemStack(ModItems.part("titanium_shaft"), 2), new ItemStack(ModItems.part("armored_bearing"), 2));
            default -> List.of();
        };
    }

    // ------------------------------------------------------------------ montar
    /** Com as pecas, monta a proxima parte. Sem elas, diz o que falta; com cabeca e mao vazia, ele conversa. */
    public void use(ServerPlayer p) {
        int next = stage + 1;
        MutableComponent missing = Component.empty();
        int n = 0;
        if (!p.getAbilities().instabuild) for (ItemStack s : parts(next)) {
            int lack = s.getCount() - p.getInventory().countItem(s.getItem());
            if (lack > 0) missing.append(n++ == 0 ? "" : ", ").append(lack + "x ").append(s.getHoverName());
        }
        if (n > 0) {
            if (stage == HEAD && !p.isShiftKeyDown() && p.getMainHandItem().isEmpty()) p.sendSystemMessage(Component.literal("<" + name(p) + "> ").append(Component.translatable("message.modtek.proto.say." + said++ % LINES)).withStyle(ChatFormatting.AQUA));
            p.displayClientMessage(Component.translatable("message.modtek.proto.missing", Component.translatable("message.modtek.proto.part." + next), missing).withStyle(ChatFormatting.GOLD), true);
            return;
        }
        if (!p.getAbilities().instabuild) for (ItemStack s : parts(next)) take(p, s.getItem(), s.getCount());
        if (next == HEAD && drive.isEmpty()) drive = new ItemStack(ModItems.NEURAL_DRIVE.get());
        stage = next;
        com.modtek.core.ModSounds.play(level, worldPosition, "build.place", .9f, .8f + .1f * next);
        ((ServerLevel) level).sendParticles(ParticleTypes.ELECTRIC_SPARK, worldPosition.getX() + .5, worldPosition.getY() + 1.3, worldPosition.getZ() + .5, 24, .35, .5, .35, .08);
        Diary.near(level, worldPosition, "prototype");
        if (stage == LEGS) wake(p);
        else p.displayClientMessage(Component.translatable("message.modtek.proto.done." + stage).withStyle(ChatFormatting.AQUA), false);
        sync();
    }

    /** O Drive com uma IA dentro vai primeiro, e ela fica na cabeca. */
    private void take(ServerPlayer p, Item it, int n) {
        var inv = p.getInventory();
        for (int pass = 0; pass < 2 && n > 0; pass++) for (int i = 0; i < inv.getContainerSize() && n > 0; i++) {
            ItemStack s = inv.getItem(i);
            if (!s.is(it) || pass == 0 && !NeuralDriveItem.hasAi(s)) continue;
            int k = Math.min(n, s.getCount());
            ItemStack got = s.split(k);
            if (got.is(ModItems.NEURAL_DRIVE.get())) drive = got;
            n -= k;
        }
    }

    private String name(ServerPlayer p) {
        if (NeuralDriveItem.hasAi(drive)) return NeuralDriveItem.aiName(drive);
        ModNetworkSavedData.Entry net = BodyLink.net(p.serverLevel(), worldPosition, p.getUUID());
        return net == null || net.name().isBlank() ? Component.translatable("diary.modtek.her").getString() : net.name();
    }

    /** Pronto: desce do suporte com a IA do Drive ou, sem uma, com a da base do dono. O suporte fica livre para outro. */
    private void wake(ServerPlayer p) {
        AiAndroidEntity b = ModEntities.AI_ANDROID.get().create(level);
        if (b == null) return;
        var face = getBlockState().getValue(BodyPrototypeBlock.FACING);
        BlockPos to = worldPosition.relative(face);
        if (!level.getBlockState(to).getCollisionShape(level, to).isEmpty()) to = worldPosition.above();
        b.moveTo(to.getX() + .5, to.getY(), to.getZ() + .5, face.toYRot(), 0);
        ModNetworkSavedData.Entry net = BodyLink.net(p.serverLevel(), worldPosition, p.getUUID());
        boolean own = NeuralDriveItem.hasAi(drive), any = own || net != null && net.version() > 0;
        AiPersonality chip = own ? NeuralDriveItem.aiPersonality(drive) : AiPersonality.ANALYST;
        b.applyIdentity(own ? NeuralDriveItem.aiName(drive) : any ? net.name() : BodyLink.NEW_BODY, own ? NeuralDriveItem.aiVersion(drive) : any ? net.version() : 1,
                chip, own ? NeuralDriveItem.primaryColor(drive) : chip.color, own ? NeuralDriveItem.accentColor(drive) : 0xFFAFF4FF, p.getUUID());
        b.setEnergy(AiAndroidEntity.MAX_ENERGY / 2);
        b.setXp(Math.max(AiAndroidEntity.xpFor(2), NeuralDriveItem.xp(drive)));                    // ja praticou na oficina
        if (own) b.mind().merge(drive.getTag().getCompound("Mind"));
        level.addFreshEntity(b);
        com.modtek.core.ModSounds.play(level, worldPosition, "surgery.done", 1, .9f);
        p.sendSystemMessage(Component.literal("<" + b.aiName() + "> ").append(Component.translatable("message.modtek.proto.awake")).withStyle(ChatFormatting.AQUA));
        if (any) Diary.event(p, "android");
        stage = NONE;
        drive = ItemStack.EMPTY;
    }

    public void dropParts() {
        if (level == null || level.isClientSide) return;
        for (int i = 1; i <= stage; i++) for (ItemStack s : parts(i))
            Containers.dropItemStack(level, worldPosition.getX() + .5, worldPosition.getY() + .5, worldPosition.getZ() + .5, s.is(ModItems.NEURAL_DRIVE.get()) && !drive.isEmpty() ? drive.copy() : s.copy());
    }

    // ------------------------------------------------------------------ ajudar
    void serverTick() {
        if (stage == NONE || (level.getGameTime() + worldPosition.asLong()) % 40 != 0) return;
        help();
    }

    /** 5% por parte, nas maquinas mais perto; uma por parte. Usinas ele nao alcanca: isso e trabalho do corpo pronto. */
    public void help() {
        List<BlockEntity> near = new ArrayList<>();
        for (BlockPos q : BlockPos.betweenClosed(worldPosition.offset(-RANGE, -1, -RANGE), worldPosition.offset(RANGE, 2, RANGE))) {
            BlockEntity be = level.isLoaded(q) ? level.getBlockEntity(q) : null;
            if (Docking.fits(be) && !(be instanceof MonitoredPlant)) near.add(be);
        }
        near.sort(Comparator.comparingDouble(b -> b.getBlockPos().distSqr(worldPosition)));
        for (int i = 0; i < Math.min(stage, near.size()); i++) Docking.help(near.get(i), .05f * stage, 60);
        if (busy == near.isEmpty()) {
            busy = !busy;
            sync();
        }
    }

    // ------------------------------------------------------------------ disco e tela
    private void sync() {
        setChanged();
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 2);
    }

    @Override
    protected void saveAdditional(CompoundTag t) {
        super.saveAdditional(t);
        t.putInt("Stage", stage);
        t.putBoolean("Busy", busy);
        if (!drive.isEmpty()) t.put("Drive", drive.save(new CompoundTag()));
    }

    @Override
    public void load(CompoundTag t) {
        super.load(t);
        stage = Math.max(0, Math.min(HEAD, t.getInt("Stage")));
        busy = t.getBoolean("Busy");
        drive = t.contains("Drive") ? ItemStack.of(t.getCompound("Drive")) : ItemStack.EMPTY;
    }

    @Override
    public CompoundTag getUpdateTag() {
        CompoundTag t = new CompoundTag();
        t.putInt("Stage", stage);
        t.putBoolean("Busy", busy);
        return t;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }

    @Override
    public AABB getRenderBoundingBox() { return new AABB(worldPosition).inflate(1).expandTowards(0, 1.5, 0); }
}
