package com.modtek.powers.echo;

import com.modtek.core.ModBlockEntities;
import com.modtek.core.ModParticles;
import com.modtek.datacenter.DataNetwork;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Containers;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemHandlerHelper;
import net.minecraftforge.items.ItemStackHandler;

import javax.annotation.Nullable;

/**
 * Toca a gravacao: um quadro a cada {@link EchoRecording#STEP} ticks, executando as acoes do quadro; ao fim espera 2 s
 * e recomeca. Regras: vaga de RAM na rede ({@value #GB_PER_ECHO} GB por Eco, {@link DataNetwork#claim}); acoes so a
 * ate {@value #RANGE} blocos da bobina; o Eco nao cria itens (inventario de 9 casas da bobina); CPU < 40 faz o Eco
 * errar 10% das acoes (fidelidade).
 */
public class EchoCoilBlockEntity extends BlockEntity {
    public static final int GB_PER_ECHO = 16, RANGE = 24;
    public static final int OK = 0, NO_DISC = 1, NO_RAM = 2, NO_NET = 3;
    private ItemStack disc = ItemStack.EMPTY;
    private EchoRecording rec = new EchoRecording();
    private final ItemStackHandler hands = new ItemStackHandler(9) {
        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
        }
    };
    private int frame, wait, status = NO_DISC;
    // cliente
    private int clientFrame;
    private float sub;

    public EchoCoilBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.ECHO_COIL.get(), pos, state);
    }

    public boolean insert(ItemStack s) {
        if (!disc.isEmpty() || EchoDiscItem.recording(s)) return false;
        EchoRecording r = EchoDiscItem.recordingOf(s);
        if (r.isEmpty()) return false;
        disc = s.copyWithCount(1);
        rec = r;
        frame = 0;
        sync();
        return true;
    }

    public ItemStack eject() {
        ItemStack d = disc;
        disc = ItemStack.EMPTY;
        rec = new EchoRecording();
        status = NO_DISC;
        sync();
        return d;
    }

    public void dropAll() {
        if (level == null) return;
        SimpleContainer c = new SimpleContainer(10);
        for (int i = 0; i < 9; i++) c.setItem(i, hands.getStackInSlot(i));
        c.setItem(9, disc);
        Containers.dropContents(level, worldPosition, c);
    }

    public Component statusLine() {
        return Component.translatable("message.modtek.coil.status." + status, rec.frames.size() * EchoRecording.STEP / 20, rec.actions.size())
                .withStyle(status == OK ? ChatFormatting.LIGHT_PURPLE : ChatFormatting.RED);
    }

    // =============================================================================================
    void serverTick(Level level) {
        if (rec.isEmpty()) {
            status = NO_DISC;
            return;
        }
        if (level.getGameTime() % 20 == 0) {
            DataNetwork.Cluster c = DataNetwork.scan(level, worldPosition);
            int slots = (int) (c.ramGb() / com.modtek.core.ModConfig.ECHO_RAM.get());
            int st = c.racks().isEmpty() ? NO_NET : DataNetwork.claim(level, worldPosition, "echo", worldPosition, slots) ? OK : NO_RAM;
            if (st != status) {
                status = st;
                sync();
            }
        }
        if (status != OK || level.getGameTime() % EchoRecording.STEP != 0) return;
        if (frame == 0 && wait == 0) com.modtek.core.diary.Diary.near(level, worldPosition, "echo");
        if (wait > 0) {
            wait--;
            return;
        }
        boolean sloppy = DataNetwork.scan(level, worldPosition).cpuScore() < 40;
        for (EchoRecording.Action a : rec.actions) {
            if (a.frame() != frame || a.pos().distSqr(worldPosition) > RANGE * RANGE) continue;
            if (sloppy && level.random.nextFloat() < 0.1f) continue;
            act((ServerLevel) level, a);
        }
        frame++;
        if (frame >= rec.frames.size()) {
            frame = 0;
            wait = 10;
        }
        if (frame % 5 == 0) sync();
    }

    private void act(ServerLevel level, EchoRecording.Action a) {
        switch (a.type()) {
            case TAKE -> {
                IItemHandler h = handler(level, a.pos(), Direction.DOWN);
                if (h == null) return;
                int want = a.count();
                for (int s = 0; s < h.getSlots() && want > 0; s++) {
                    if (!h.getStackInSlot(s).is(a.item())) continue;
                    ItemStack got = h.extractItem(s, want, true);
                    ItemStack rest = ItemHandlerHelper.insertItemStacked(hands, got, true);
                    int n = got.getCount() - rest.getCount();
                    if (n <= 0) break;
                    ItemHandlerHelper.insertItemStacked(hands, h.extractItem(s, n, false), false);
                    want -= n;
                }
            }
            case PUT -> {
                IItemHandler h = handler(level, a.pos(), Direction.UP);
                if (h == null) return;
                int left = a.count();
                for (int s = 0; s < hands.getSlots() && left > 0; s++) {
                    if (!hands.getStackInSlot(s).is(a.item())) continue;
                    ItemStack give = hands.extractItem(s, left, false);
                    ItemStack rest = ItemHandlerHelper.insertItemStacked(h, give, false);
                    left -= give.getCount() - rest.getCount();
                    if (!rest.isEmpty()) ItemHandlerHelper.insertItemStacked(hands, rest, false);
                }
            }
            case BREAK -> {
                BlockState st = level.getBlockState(a.pos());
                if (st.isAir() || st.getBlock().asItem() != a.item() || st.getDestroySpeed(level, a.pos()) < 0) return;
                if (!com.modtek.core.machine.Protection.canBreak(level, a.pos(), st, null)) return;
                if (st.getBlock() instanceof CropBlock crop && !crop.isMaxAge(st)) return;   // so colhe o maduro
                for (ItemStack d : Block.getDrops(st, level, a.pos(), level.getBlockEntity(a.pos()))) {
                    ItemStack rest = ItemHandlerHelper.insertItemStacked(hands, d, false);
                    if (!rest.isEmpty()) Block.popResource(level, a.pos(), rest);
                }
                level.removeBlock(a.pos(), false);
                level.sendParticles(ModParticles.DATA_PIXEL.get(), a.pos().getX() + .5, a.pos().getY() + .5, a.pos().getZ() + .5, 6, .3, .3, .3, 0);
            }
            case PLACE -> {
                if (!level.getBlockState(a.pos()).canBeReplaced() || !(a.item() instanceof BlockItem bi)) return;
                for (int s = 0; s < hands.getSlots(); s++) {
                    if (!hands.getStackInSlot(s).is(a.item())) continue;
                    BlockState place = bi.getBlock().defaultBlockState();
                    if (!place.canSurvive(level, a.pos()) || !com.modtek.core.machine.Protection.canPlace(level, a.pos(), null)) return;
                    level.setBlock(a.pos(), place, Block.UPDATE_ALL);
                    hands.extractItem(s, 1, false);
                    return;
                }
            }
        }
    }

    @Nullable
    private static IItemHandler handler(Level level, BlockPos pos, Direction side) {
        BlockEntity be = level.getBlockEntity(pos);
        if (be == null) return null;
        IItemHandler h = be.getCapability(ForgeCapabilities.ITEM_HANDLER, side).orElse(null);
        return h != null ? h : be.getCapability(ForgeCapabilities.ITEM_HANDLER, null).orElse(null);
    }

    // =============================================================================================
    void clientTick() {
        if (status != OK || rec.isEmpty()) return;
        sub += 1f / EchoRecording.STEP;
        if (sub >= 1f) {
            sub -= 1f;
            clientFrame = (clientFrame + 1) % rec.frames.size();
        }
        if (level != null && level.random.nextInt(4) == 0) {
            EchoRecording.Frame f = rec.frames.get(clientFrame);
            level.addParticle(ModParticles.DATA_PIXEL.get(), f.x() + (level.random.nextDouble() - .5) * .6, f.y() + level.random.nextDouble() * 1.8,
                    f.z() + (level.random.nextDouble() - .5) * .6, 0, 0.01, 0);
        }
    }

    public boolean playing() {
        return status == OK && !rec.isEmpty();
    }

    /** Posicao/direcao do Eco interpoladas: x, y, z, yaw, passo (para o balanco das pernas). */
    @Nullable
    public float[] echoPose(float pt) {
        if (!playing()) return null;
        int n = rec.frames.size();
        EchoRecording.Frame a = rec.frames.get(clientFrame % n), b = rec.frames.get((clientFrame + 1) % n);
        float t = Math.min(1f, sub + pt / EchoRecording.STEP);
        float yaw = a.yaw() + net.minecraft.util.Mth.wrapDegrees(b.yaw() - a.yaw()) * t;
        float dist = (float) Math.hypot(b.x() - a.x(), b.z() - a.z());
        return new float[]{a.x() + (b.x() - a.x()) * t, a.y() + (b.y() - a.y()) * t, a.z() + (b.z() - a.z()) * t, yaw,
                (clientFrame + t) * Math.min(1f, dist * 4f)};
    }

    // =============================================================================================
    private void sync() {
        setChanged();
        if (level != null && !level.isClientSide) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.put("Disc", disc.save(new CompoundTag()));
        tag.put("Hands", hands.serializeNBT());
        tag.putInt("Frame", frame);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        disc = ItemStack.of(tag.getCompound("Disc"));
        rec = disc.isEmpty() ? new EchoRecording() : EchoDiscItem.recordingOf(disc);
        hands.deserializeNBT(tag.getCompound("Hands"));
        frame = tag.getInt("Frame");
    }

    @Override
    public CompoundTag getUpdateTag() {
        CompoundTag t = super.getUpdateTag();
        t.put("Rec", rec.save());
        t.putInt("Status", status);
        t.putInt("Frame", frame);
        return t;
    }

    @Override
    public void handleUpdateTag(CompoundTag t) {
        rec = EchoRecording.load(t.getCompound("Rec"));
        status = t.getInt("Status");
        int f = t.getInt("Frame");
        if (Math.abs(f - clientFrame) > 3) clientFrame = f;
    }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void onDataPacket(net.minecraft.network.Connection net, ClientboundBlockEntityDataPacket pkt) {
        if (pkt.getTag() != null) handleUpdateTag(pkt.getTag());
    }

    @Override
    public AABB getRenderBoundingBox() {
        return new AABB(worldPosition).inflate(RANGE);
    }
}
