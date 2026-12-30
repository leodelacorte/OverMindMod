package com.modtek.core;

import net.minecraft.nbt.CompoundTag;

import java.util.function.Supplier;

import com.modtek.ModTek;
import com.modtek.ai.AiAssistant;
import com.modtek.ai.AiSiteDesign;
import com.modtek.ai.AiTerminalBlockEntity;
import com.modtek.ai.AiTerminalMenu;
import com.modtek.ai.ModNetworkSavedData;
import com.modtek.datacenter.DatacenterRackBlockEntity;
import com.modtek.datacenter.PcMonitorMenu;
import com.modtek.datacenter.os.OsClientCache;
import com.modtek.datacenter.os.OsState;
import com.modtek.surgery.ImplantType;
import com.modtek.surgery.PlayerImplants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

/**
 * Canal de rede do ModTek (SimpleChannel). Os botoes simples das maquinas continuam por clickMenuButton; aqui
 * passam os dados ricos do PC: estado do Sistema Operacional (servidor -> cliente) e acoes do usuario no OS
 * (cliente -> servidor: comando ao Assistente, controle remoto de usina, otimizacao automatica).
 */
public final class ModNetwork {
    private static final String VERSION = "12";
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(ModTek.id("main"), () -> VERSION, VERSION::equals, VERSION::equals);
    private static final java.util.Map<java.util.UUID, Long> LAST_OS_ACTION = new java.util.concurrent.ConcurrentHashMap<>();
    private static final java.util.Map<java.util.UUID, Long> LAST_SITE_SAVE = new java.util.concurrent.ConcurrentHashMap<>();
    private static final java.util.Map<java.util.UUID, Long> LAST_BUILD_TOGGLE = new java.util.concurrent.ConcurrentHashMap<>();

    private static boolean allowRate(java.util.Map<java.util.UUID, Long> map, ServerPlayer player, int minTicks) {
        long now = player.level().getGameTime();
        Long prev = map.get(player.getUUID());
        if (prev != null && now - prev < minTicks) return false;
        map.put(player.getUUID(), now);
        return true;
    }

    private ModNetwork() {}

    public static void register() {
        CHANNEL.messageBuilder(OsStatePacket.class, 0, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(OsStatePacket::encode).decoder(OsStatePacket::decode).consumerMainThread(OsStatePacket::handle).add();
        CHANNEL.messageBuilder(BatteryPacket.class, 18, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(BatteryPacket::encode).decoder(BatteryPacket::decode).consumerMainThread(BatteryPacket::handle).add();
        CHANNEL.messageBuilder(MarketPacket.class, 19, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(MarketPacket::encode).decoder(MarketPacket::decode).consumerMainThread(MarketPacket::handle).add();
        CHANNEL.messageBuilder(RecipeCardPacket.class, 20, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(RecipeCardPacket::encode).decoder(RecipeCardPacket::decode).consumerMainThread(RecipeCardPacket::handle).add();
        CHANNEL.messageBuilder(OpenBodyPacket.class, 21, NetworkDirection.PLAY_TO_SERVER)
                .encoder((p, b) -> { }).decoder(b -> new OpenBodyPacket()).consumerMainThread(OpenBodyPacket::handle).add();
        CHANNEL.messageBuilder(OsActionPacket.class, 1, NetworkDirection.PLAY_TO_SERVER)
                .encoder(OsActionPacket::encode).decoder(OsActionPacket::decode).consumerMainThread(OsActionPacket::handle).add();
        CHANNEL.messageBuilder(SaveSitePacket.class, 2, NetworkDirection.PLAY_TO_SERVER)
                .encoder(SaveSitePacket::encode).decoder(SaveSitePacket::decode).consumerMainThread(SaveSitePacket::handle).add();
        CHANNEL.messageBuilder(SyncImplantsPacket.class, 3, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(SyncImplantsPacket::encode).decoder(SyncImplantsPacket::decode).consumerMainThread(SyncImplantsPacket::handle).add();
        CHANNEL.messageBuilder(ProbeBlockPacket.class, 4, NetworkDirection.PLAY_TO_SERVER)
                .encoder(ProbeBlockPacket::encode).decoder(ProbeBlockPacket::decode).consumerMainThread(ProbeBlockPacket::handle).add();
        CHANNEL.messageBuilder(ProbeResultPacket.class, 5, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(ProbeResultPacket::encode).decoder(ProbeResultPacket::decode).consumerMainThread(ProbeResultPacket::handle).add();
        CHANNEL.messageBuilder(SimLibraryPacket.class, 6, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(SimLibraryPacket::encode).decoder(SimLibraryPacket::decode).consumerMainThread(SimLibraryPacket::handle).add();
        CHANNEL.messageBuilder(SelectSimPacket.class, 7, NetworkDirection.PLAY_TO_SERVER)
                .encoder(SelectSimPacket::encode).decoder(SelectSimPacket::decode).consumerMainThread(SelectSimPacket::handle).add();
        CHANNEL.messageBuilder(ResonanceScanPacket.class, 8, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(ResonanceScanPacket::encode).decoder(ResonanceScanPacket::decode).consumerMainThread(ResonanceScanPacket::handle).add();
        CHANNEL.messageBuilder(BuildSimPacket.class, 9, NetworkDirection.PLAY_TO_SERVER)
                .encoder(BuildSimPacket::encode).decoder(BuildSimPacket::decode).consumerMainThread(BuildSimPacket::handle).add();
        CHANNEL.messageBuilder(PipeFlowPacket.class, 10, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(PipeFlowPacket::encode).decoder(PipeFlowPacket::decode).consumerMainThread(PipeFlowPacket::handle).add();
        CHANNEL.messageBuilder(CableFlowPacket.class, 11, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(CableFlowPacket::encode).decoder(CableFlowPacket::decode).consumerMainThread(CableFlowPacket::handle).add();
        CHANNEL.messageBuilder(FluidFlowPacket.class, 12, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(FluidFlowPacket::encode).decoder(FluidFlowPacket::decode).consumerMainThread(FluidFlowPacket::handle).add();
        CHANNEL.messageBuilder(ApplyAndroidSkinPacket.class, 13, NetworkDirection.PLAY_TO_SERVER)
                .encoder(ApplyAndroidSkinPacket::encode).decoder(ApplyAndroidSkinPacket::decode).consumerMainThread(ApplyAndroidSkinPacket::handle).add();
        CHANNEL.messageBuilder(SyncPlayerBodyPacket.class, 14, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(SyncPlayerBodyPacket::encode).decoder(SyncPlayerBodyPacket::decode).consumerMainThread(SyncPlayerBodyPacket::handle).add();
        CHANNEL.messageBuilder(UploadSkinPacket.class, 22, NetworkDirection.PLAY_TO_SERVER)
                .encoder(UploadSkinPacket::encode).decoder(UploadSkinPacket::decode).consumerMainThread(UploadSkinPacket::handle).add();
        CHANNEL.messageBuilder(AskSkinPacket.class, 23, NetworkDirection.PLAY_TO_SERVER)
                .encoder((p, b) -> b.writeUtf(p.id, 64)).decoder(b -> new AskSkinPacket(b.readUtf(64))).consumerMainThread(AskSkinPacket::handle).add();
        CHANNEL.messageBuilder(SkinDataPacket.class, 24, NetworkDirection.PLAY_TO_CLIENT)
                .encoder((p, b) -> b.writeUtf(p.id, 64).writeByteArray(p.rgba)).decoder(b -> new SkinDataPacket(b.readUtf(64), b.readByteArray(com.modtek.robotics.BodySkin.BYTES))).consumerMainThread(SkinDataPacket::handle).add();
        CHANNEL.messageBuilder(BodyPartsPacket.class, 25, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(BodyPartsPacket::encode).decoder(BodyPartsPacket::decode).consumerMainThread(BodyPartsPacket::handle).add();
        CHANNEL.messageBuilder(ScenePacket.class, 26, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(ScenePacket::encode).decoder(ScenePacket::decode).consumerMainThread(ScenePacket::handle).add();
        CHANNEL.messageBuilder(StationMetalPacket.class, 27, NetworkDirection.PLAY_TO_SERVER)
                .encoder((p, b) -> b.writeBlockPos(p.pos).writeByte(p.action).writeInt(p.item)).decoder(b -> new StationMetalPacket(b.readBlockPos(), b.readByte(), b.readInt())).consumerMainThread(StationMetalPacket::handle).add();
        CHANNEL.messageBuilder(RigPacket.class, 28, NetworkDirection.PLAY_TO_SERVER)
                .encoder((p, b) -> b.writeBlockPos(p.pos).writeByte(p.action).writeByte(p.index)).decoder(b -> new RigPacket(b.readBlockPos(), b.readByte(), b.readByte())).consumerMainThread(RigPacket::handle).add();
        CHANNEL.messageBuilder(ModulePacket.class, 29, NetworkDirection.PLAY_TO_SERVER)
                .encoder((p, b) -> b.writeByte(p.module)).decoder(b -> new ModulePacket(b.readByte())).consumerMainThread(ModulePacket::handle).add();
        CHANNEL.messageBuilder(RigFxPacket.class, 30, NetworkDirection.PLAY_TO_CLIENT)
                .encoder((p, b) -> b.writeVarInt(p.kind).writeVarInt(p.who).writeDouble(p.to.x).writeDouble(p.to.y).writeDouble(p.to.z).writeInt(p.color))
                .decoder(b -> new RigFxPacket(b.readVarInt(), b.readVarInt(), new net.minecraft.world.phys.Vec3(b.readDouble(), b.readDouble(), b.readDouble()), b.readInt())).consumerMainThread(RigFxPacket::handle).add();
        CHANNEL.messageBuilder(BodyVoicePacket.class, 31, NetworkDirection.PLAY_TO_CLIENT)
                .encoder((p, b) -> { b.writeVarInt(p.kind); b.writeInt(p.color); b.writeUtf(p.who); b.writeComponent(p.text); }).decoder(b -> new BodyVoicePacket(b.readVarInt(), b.readInt(), b.readUtf(), b.readComponent())).consumerMainThread(BodyVoicePacket::handle).add();
        CHANNEL.messageBuilder(BodyAiPacket.class, 32, NetworkDirection.PLAY_TO_SERVER)
                .encoder((p, b) -> b.writeUtf(p.op, 16).writeUtf(p.arg, 200)).decoder(b -> new BodyAiPacket(b.readUtf(16), b.readUtf(200))).consumerMainThread(BodyAiPacket::handle).add();
        CHANNEL.messageBuilder(BodyViewPacket.class, 33, NetworkDirection.PLAY_TO_CLIENT)
                .encoder((p, b) -> b.writeNbt(p.data)).decoder(b -> new BodyViewPacket(b.readNbt())).consumerMainThread(BodyViewPacket::handle).add();
        CHANNEL.messageBuilder(BodyFormPacket.class, 34, NetworkDirection.PLAY_TO_CLIENT)
                .encoder((p, b) -> { b.writeUUID(p.who); b.writeByte(p.form); b.writeVarInt(p.age); b.writeVarInt(p.ticks); }).decoder(b -> new BodyFormPacket(b.readUUID(), b.readByte(), b.readVarInt(), b.readVarInt())).consumerMainThread(BodyFormPacket::handle).add();
        CHANNEL.messageBuilder(DiaryPacket.class, 15, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(DiaryPacket::encode).decoder(DiaryPacket::decode).consumerMainThread(DiaryPacket::handle).add();
        CHANNEL.messageBuilder(DiaryClaimPacket.class, 35, NetworkDirection.PLAY_TO_SERVER)
                .encoder((p, b) -> b.writeVarInt(p.step)).decoder(b -> new DiaryClaimPacket(b.readVarInt())).consumerMainThread(DiaryClaimPacket::handle).add();
        CHANNEL.messageBuilder(BenchPacket.class, 36, NetworkDirection.PLAY_TO_SERVER)
                .encoder((p, b) -> b.writeBlockPos(p.pos).writeByte(p.op).writeByte(p.arg)).decoder(b -> new BenchPacket(b.readBlockPos(), b.readByte(), b.readByte())).consumerMainThread(BenchPacket::handle).add();
        CHANNEL.messageBuilder(WarehousePacket.class, 38, NetworkDirection.PLAY_TO_SERVER)
                .encoder((p, b) -> {
                    b.writeBlockPos(p.pos).writeByte(p.op);
                    b.writeItem(p.item).writeVarInt(p.amount);
                })
                .decoder(b -> new WarehousePacket(b.readBlockPos(), b.readByte(), b.readItem(), b.readVarInt())).consumerMainThread(WarehousePacket::handle).add();
        CHANNEL.messageBuilder(StockPacket.class, 39, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(StockPacket::write).decoder(StockPacket::read).consumerMainThread(StockPacket::handle).add();
        CHANNEL.messageBuilder(HwPacket.class, 37, NetworkDirection.PLAY_TO_SERVER)
                .encoder((p, b) -> b.writeBlockPos(p.pos).writeByte(p.op).writeByte(p.arg)).decoder(b -> new HwPacket(b.readBlockPos(), b.readByte(), b.readByte())).consumerMainThread(HwPacket::handle).add();
        CHANNEL.messageBuilder(FillAssemblyPacket.class, 17, NetworkDirection.PLAY_TO_SERVER)
                .encoder(FillAssemblyPacket::encode).decoder(FillAssemblyPacket::decode).consumerMainThread(FillAssemblyPacket::handle).add();
    }

    /** Servidor -> cliente: progresso do Diario do Engenheiro; finished = etapa que acabou de fechar (-1 nenhuma). */
    public record BatteryPacket(int id, int pct, int fe, int shield, int shieldMax) {
        static void encode(BatteryPacket p, FriendlyByteBuf b) { b.writeVarInt(p.id).writeVarInt(p.pct).writeVarInt(p.fe).writeVarInt(p.shield).writeVarInt(p.shieldMax); }

        static BatteryPacket decode(FriendlyByteBuf b) { return new BatteryPacket(b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt()); }

        static void handle(BatteryPacket p, Supplier<NetworkEvent.Context> ctx) {
            net.minecraftforge.fml.DistExecutor.unsafeRunWhenOn(net.minecraftforge.api.distmarker.Dist.CLIENT, () -> () -> com.modtek.surgery.client.RobotBodyClient.receive(p.id, p.pct, p.fe, p.shield, p.shieldMax));
        }
    }

    /** Cliente -> servidor: abre o painel do corpo robotico em uso (mochila, chip e trabalhos da IA). */
    public record OpenBodyPacket() {
        static void handle(OpenBodyPacket p, Supplier<NetworkEvent.Context> ctx) {
            ServerPlayer sp = ctx.get().getSender();
            if (sp == null || !sp.isAlive() || sp.isSpectator() || !com.modtek.surgery.PlayerBodyState.isSynthetic(sp)) return;
            net.minecraftforge.network.NetworkHooks.openScreen(sp, new net.minecraft.world.SimpleMenuProvider((id, inv, who) -> com.modtek.robotics.AndroidMenu.ofBody(id, inv),
                    net.minecraft.network.chat.Component.translatable("gui.modtek.android.my_body")), b -> {
                b.writeVarInt(-1);
                b.writeNbt(com.modtek.surgery.BodyUnit.of(sp));
            });
        }
    }

    /** Servidor -> cliente: a IA mostra na tela como se faz este item. {@code build} = abrir ja na montagem em 3D. */
    public record RecipeCardPacket(net.minecraft.resources.ResourceLocation item, int quantity, boolean build) {
        static void encode(RecipeCardPacket p, FriendlyByteBuf b) {
            b.writeResourceLocation(p.item);
            b.writeVarInt(p.quantity);
            b.writeBoolean(p.build);
        }

        static RecipeCardPacket decode(FriendlyByteBuf b) { return new RecipeCardPacket(b.readResourceLocation(), b.readVarInt(), b.readBoolean()); }

        static void handle(RecipeCardPacket p, Supplier<NetworkEvent.Context> ctx) {
            net.minecraftforge.fml.DistExecutor.unsafeRunWhenOn(net.minecraftforge.api.distmarker.Dist.CLIENT, () -> () -> com.modtek.ai.client.RecipeCardScreen.show(p));
        }
    }

    /** Servidor -> cliente: loja e correio do jogador, so enquanto a pagina esta aberta. */
    public record MarketPacket(java.util.List<com.modtek.ai.MarketData.Offer> offers, java.util.List<String> mail, java.util.List<String> names, int waiting) {
        static void encode(MarketPacket p, FriendlyByteBuf b) {
            b.writeCollection(p.offers, (x, o) -> o.write(x));
            b.writeCollection(p.mail, (x, s) -> x.writeUtf(s));
            b.writeCollection(p.names, (x, s) -> x.writeUtf(s));
            b.writeVarInt(p.waiting);
        }

        static MarketPacket decode(FriendlyByteBuf b) {
            return new MarketPacket(b.readList(com.modtek.ai.MarketData.Offer::read), b.readList(FriendlyByteBuf::readUtf), b.readList(FriendlyByteBuf::readUtf), b.readVarInt());
        }

        static void handle(MarketPacket p, Supplier<NetworkEvent.Context> ctx) {
            net.minecraftforge.fml.DistExecutor.unsafeRunWhenOn(net.minecraftforge.api.distmarker.Dist.CLIENT, () -> () -> com.modtek.datacenter.client.MarketPages.data = p);
        }
    }

    public record DiaryPacket(CompoundTag state, int finished, boolean open) {
        static void encode(DiaryPacket p, FriendlyByteBuf b) {
            b.writeNbt(p.state);
            b.writeVarInt(p.finished);
            b.writeBoolean(p.open);
        }

        static DiaryPacket decode(FriendlyByteBuf b) {
            CompoundTag t = b.readNbt();
            return new DiaryPacket(t == null ? new CompoundTag() : t, b.readVarInt(), b.readBoolean());
        }

        static void handle(DiaryPacket p, Supplier<NetworkEvent.Context> ctx) {
            net.minecraftforge.fml.DistExecutor.unsafeRunWhenOn(net.minecraftforge.api.distmarker.Dist.CLIENT, () -> () -> com.modtek.core.diary.client.DiaryScreen.receive(p.state, p.finished, p.open));
        }
    }

    /** Cliente -> servidor: apertou o carimbo de uma pagina do Diario. */
    public record DiaryClaimPacket(int step) {
        static void handle(DiaryClaimPacket p, Supplier<NetworkEvent.Context> ctx) {
            ServerPlayer sp = ctx.get().getSender();
            com.modtek.core.diary.Diary.Step[] all = com.modtek.core.diary.Diary.Step.values();
            if (sp != null && sp.isAlive() && p.step >= 0 && p.step < all.length) com.modtek.core.diary.Diary.claim(sp, all[p.step]);
        }
    }

    /** Cliente -> servidor: o que a mao fez na Bancada Neural ({@link com.modtek.ai.bench.NeuralBenchBlockEntity}). */
    public record BenchPacket(BlockPos pos, int op, int arg) {
        static void handle(BenchPacket p, Supplier<NetworkEvent.Context> ctx) {
            ServerPlayer sp = ctx.get().getSender();
            if (sp != null && sp.level().isLoaded(p.pos) && sp.level().getBlockEntity(p.pos) instanceof com.modtek.ai.bench.NeuralBenchBlockEntity be) be.handle(sp, p.op, p.arg);
        }
    }

    /** Cliente -> servidor: Armazem Central (0 = contar, 1 = pegar, 2 = guardar a mochila). */
    public record WarehousePacket(BlockPos pos, int op, net.minecraft.world.item.ItemStack item, int amount) {
        static void handle(WarehousePacket p, Supplier<NetworkEvent.Context> ctx) {
            ServerPlayer sp = ctx.get().getSender();
            if (sp == null || !sp.level().isLoaded(p.pos) || sp.distanceToSqr(p.pos.getX() + .5, p.pos.getY() + .5, p.pos.getZ() + .5) > 64
                    || !(sp.level().getBlockEntity(p.pos) instanceof com.modtek.factory.WarehouseBlockEntity be)) return;
            if (p.op == 1 && p.amount > 0 && !p.item.isEmpty()) be.withdraw(sp, p.item, p.amount);
            else if (p.op == 2) be.deposit(sp);
            var items = be.items();
            int used = 0, slots = items.getSlots();
            for (int i = 0; i < slots; i++) if (!items.getStackInSlot(i).isEmpty()) used++;
            var stock = be.stock();
            CHANNEL.send(net.minecraftforge.network.PacketDistributor.PLAYER.with(() -> sp), new StockPacket(p.pos, stock.subList(0, Math.min(600, stock.size())), used, slots));
        }
    }

    /** Servidor -> cliente: a contagem do armazem. */
    public record StockPacket(BlockPos pos, java.util.List<com.modtek.factory.WarehouseBlockEntity.Entry> stock, int used, int slots) {
        void write(net.minecraft.network.FriendlyByteBuf b) {
            b.writeBlockPos(pos);
            b.writeVarInt(used).writeVarInt(slots).writeVarInt(stock.size());
            stock.forEach(e -> b.writeItem(e.item()).writeVarInt(e.count()));
        }

        static StockPacket read(net.minecraft.network.FriendlyByteBuf b) {
            BlockPos pos = b.readBlockPos();
            int used = b.readVarInt(), slots = b.readVarInt(), n = b.readVarInt();
            java.util.List<com.modtek.factory.WarehouseBlockEntity.Entry> list = new java.util.ArrayList<>();
            for (int i = 0; i < n; i++) list.add(new com.modtek.factory.WarehouseBlockEntity.Entry(b.readItem(), b.readVarInt()));
            return new StockPacket(pos, list, used, slots);
        }

        static void handle(StockPacket p, Supplier<NetworkEvent.Context> ctx) {
            net.minecraftforge.fml.DistExecutor.unsafeRunWhenOn(net.minecraftforge.api.distmarker.Dist.CLIENT,
                    () -> () -> com.modtek.factory.client.WarehouseScreen.receive(p.pos, p.stock, p.used, p.slots));
        }
    }

    /** Cliente -> servidor: Bancada de Hardware ({@link com.modtek.hardware.HwBenchBlockEntity}). */
    public record HwPacket(BlockPos pos, int op, int arg) {
        static void handle(HwPacket p, Supplier<NetworkEvent.Context> ctx) {
            ServerPlayer sp = ctx.get().getSender();
            if (sp != null && sp.level().isLoaded(p.pos) && sp.level().getBlockEntity(p.pos) instanceof com.modtek.hardware.HwBenchBlockEntity be) be.handle(sp, p.op, p.arg);
        }
    }

    /** Cliente -> servidor: encher a grade da Bancada com esta receita, ou montar varias de uma vez (times > 0). */
    public record FillAssemblyPacket(net.minecraft.resources.ResourceLocation recipe, int times) {
        static void encode(FillAssemblyPacket p, FriendlyByteBuf b) {
            b.writeResourceLocation(p.recipe);
            b.writeVarInt(p.times);
        }

        static FillAssemblyPacket decode(FriendlyByteBuf b) { return new FillAssemblyPacket(b.readResourceLocation(), b.readVarInt()); }

        static void handle(FillAssemblyPacket p, Supplier<NetworkEvent.Context> ctx) {
            ServerPlayer player = ctx.get().getSender();
            if (player != null && player.containerMenu instanceof com.modtek.machines.workbench.WorkbenchMenu m && m.stillValid(player)) m.request(p.recipe, p.times);
        }
    }

    public static void sendTo(ServerPlayer player, Object msg) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), msg);
    }

    /** Manda so para quem esta a ate {@code r} blocos. */
    public static void near(net.minecraft.world.level.Level level, BlockPos at, double r, Object msg) {
        CHANNEL.send(PacketDistributor.NEAR.with(PacketDistributor.TargetPoint.p(at.getX() + .5, at.getY() + .5, at.getZ() + .5, r, level.dimension())), msg);
    }

    /** Servidor -> cliente: um item andou por este caminho de tubos (so visual). */
    public record PipeFlowPacket(net.minecraft.world.item.ItemStack item, java.util.List<BlockPos> path) {
        static void encode(PipeFlowPacket p, FriendlyByteBuf b) {
            b.writeItem(p.item);
            b.writeCollection(p.path, FriendlyByteBuf::writeBlockPos);
        }

        static PipeFlowPacket decode(FriendlyByteBuf b) {
            return new PipeFlowPacket(b.readItem(), b.readList(FriendlyByteBuf::readBlockPos));
        }

        static void handle(PipeFlowPacket p, Supplier<NetworkEvent.Context> ctx) {
            net.minecraftforge.fml.DistExecutor.unsafeRunWhenOn(net.minecraftforge.api.distmarker.Dist.CLIENT, () -> () -> com.modtek.core.client.FlowFx.item(p.item, p.path));
        }
    }

    /** Servidor -> cliente: um gole de fluido andou por este caminho de tubos (so visual). */
    public record FluidFlowPacket(net.minecraftforge.fluids.FluidStack fluid, java.util.List<BlockPos> path) {
        static void encode(FluidFlowPacket p, FriendlyByteBuf b) {
            b.writeFluidStack(p.fluid);
            b.writeCollection(p.path, FriendlyByteBuf::writeBlockPos);
        }

        static FluidFlowPacket decode(FriendlyByteBuf b) {
            return new FluidFlowPacket(b.readFluidStack(), b.readList(FriendlyByteBuf::readBlockPos));
        }

        static void handle(FluidFlowPacket p, Supplier<NetworkEvent.Context> ctx) {
            net.minecraftforge.fml.DistExecutor.unsafeRunWhenOn(net.minecraftforge.api.distmarker.Dist.CLIENT, () -> () -> com.modtek.core.client.FlowFx.fluid(p.fluid, p.path));
        }
    }

    /** Servidor -> cliente: passou energia por estes cabos no ultimo segundo (so visual). */
    public record CableFlowPacket(long[] pos, byte[] dist, float power) {
        static void encode(CableFlowPacket p, FriendlyByteBuf b) {
            b.writeLongArray(p.pos);
            b.writeByteArray(p.dist);
            b.writeFloat(p.power);
        }

        static CableFlowPacket decode(FriendlyByteBuf b) {
            return new CableFlowPacket(b.readLongArray(), b.readByteArray(), b.readFloat());
        }

        static void handle(CableFlowPacket p, Supplier<NetworkEvent.Context> ctx) {
            net.minecraftforge.fml.DistExecutor.unsafeRunWhenOn(net.minecraftforge.api.distmarker.Dist.CLIENT, () -> () -> com.modtek.core.client.FlowFx.cables(p.pos, p.dist, p.power));
        }
    }

    /** Servidor -> cliente: estado do OS. */
    public record OsStatePacket(OsState state) {
        static void encode(OsStatePacket p, FriendlyByteBuf b) {
            p.state.write(b);
        }

        static OsStatePacket decode(FriendlyByteBuf b) {
            return new OsStatePacket(OsState.read(b));
        }

        static void handle(OsStatePacket p, Supplier<NetworkEvent.Context> ctx) {
            OsClientCache.state = p.state;
        }
    }

    /** Cliente -> servidor: 0 = texto para o Assistente, 1 = liga/desliga usina (arg = posicao), 2 = otimizacao automatica. */
    public record OsActionPacket(int action, long arg, String text) {
        static void encode(OsActionPacket p, FriendlyByteBuf b) {
            b.writeVarInt(p.action);
            b.writeLong(p.arg);
            b.writeUtf(p.text, 256);
        }

        static OsActionPacket decode(FriendlyByteBuf b) {
            return new OsActionPacket(b.readVarInt(), b.readLong(), b.readUtf(256));
        }

        static void handle(OsActionPacket p, Supplier<NetworkEvent.Context> ctx) {
            ServerPlayer player = ctx.get().getSender();
            if (player != null && allowRate(LAST_OS_ACTION, player, 3)
                    && player.containerMenu instanceof PcMonitorMenu menu && menu.stillValid(player)) {
                menu.handleAction(player, p.action, p.arg, p.text);
            }
        }
    }

    /** Cliente -> servidor: salva o design visual (no-code) do site no Terminal de IA. */
    public record SaveSitePacket(BlockPos pos, AiSiteDesign site) {
        static void encode(SaveSitePacket p, FriendlyByteBuf b) {
            b.writeBlockPos(p.pos);
            p.site.write(b);
        }

        static SaveSitePacket decode(FriendlyByteBuf b) {
            return new SaveSitePacket(b.readBlockPos(), AiSiteDesign.read(b));
        }

        static void handle(SaveSitePacket p, Supplier<NetworkEvent.Context> ctx) {
            ServerPlayer player = ctx.get().getSender();
            if (player != null && allowRate(LAST_SITE_SAVE, player, 10)
                    && player.containerMenu instanceof AiTerminalMenu menu && menu.stillValid(player)
                    && menu.pos().equals(p.pos)
                    && player.level().getBlockEntity(p.pos) instanceof AiTerminalBlockEntity be) {
                if (!be.allows(player)) {
                    player.displayClientMessage(com.modtek.ai.AiCommands.denied(), true);
                    return;
                }
                be.publishSite(p.site);
                AdvancementHelper.award(player, "site_published");
                player.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.modtek.ai.site_saved", be.site().domain()), true);
            }
        }
    }

    /** Servidor -> cliente: sincroniza os implantes instalados + ativos no jogador (para o Visor Optico e PC). */
    public record SyncImplantsPacket(CompoundTag data) {
        public static SyncImplantsPacket of(ServerPlayer p) {
            return new SyncImplantsPacket(PlayerImplants.data(p).serializeNBT());
        }

        static void encode(SyncImplantsPacket p, FriendlyByteBuf b) {
            b.writeNbt(p.data);
        }

        static SyncImplantsPacket decode(FriendlyByteBuf b) {
            CompoundTag t = b.readNbt();
            return new SyncImplantsPacket(t == null ? new CompoundTag() : t);
        }

        static void handle(SyncImplantsPacket p, Supplier<NetworkEvent.Context> ctx) {
            net.minecraftforge.fml.DistExecutor.unsafeRunWhenOn(net.minecraftforge.api.distmarker.Dist.CLIENT, () -> () -> com.modtek.core.client.ClientPackets.implants(p.data));
        }
    }

    /** Cliente -> servidor: Visor Optico pede telemetria real (FE / temp) do bloco mirado. */
    public record ProbeBlockPacket(BlockPos pos, Direction face) {
        static void encode(ProbeBlockPacket p, FriendlyByteBuf b) {
            b.writeBlockPos(p.pos);
            b.writeEnum(p.face);
        }

        static ProbeBlockPacket decode(FriendlyByteBuf b) {
            return new ProbeBlockPacket(b.readBlockPos(), b.readEnum(Direction.class));
        }

        static void handle(ProbeBlockPacket p, Supplier<NetworkEvent.Context> ctx) {
            ServerPlayer sp = ctx.get().getSender();
            if (sp == null || !PlayerImplants.has(sp, ImplantType.OPTIC_HUD)) return;
            if (sp.blockPosition().distSqr(p.pos) > 100) return;
            BlockEntity be = sp.level().getBlockEntity(p.pos);
            String line1 = "", line2 = "";
            if (be != null) {
                net.minecraftforge.energy.IEnergyStorage es = be.getCapability(ForgeCapabilities.ENERGY, p.face).orElse(null);
                if (es == null) es = be.getCapability(ForgeCapabilities.ENERGY, null).orElse(null);
                if (es != null) line1 = es.getEnergyStored() + " / " + es.getMaxEnergyStored() + " FE";
                if (be instanceof DatacenterRackBlockEntity rack) {
                    line2 = String.format("%.0f°C · %s", rack.temperature(), rack.isRunning() ? "ON" : "OFF");
                } else if (be instanceof AiTerminalBlockEntity ai) {
                    line2 = ai.networkName() + " · " + (ai.isOnline() ? ai.effectiveVersion().label() : "OFFLINE");
                }
            }
            sendTo(sp, new ProbeResultPacket(p.pos, line1, line2));
        }
    }

    /** Servidor -> cliente: resposta ao Visor Optico com FE e status reais do servidor. */
    public record ProbeResultPacket(BlockPos pos, String line1, String line2) {
        static void encode(ProbeResultPacket p, FriendlyByteBuf b) {
            b.writeBlockPos(p.pos);
            b.writeUtf(p.line1, 64);
            b.writeUtf(p.line2, 64);
        }

        static ProbeResultPacket decode(FriendlyByteBuf b) {
            return new ProbeResultPacket(b.readBlockPos(), b.readUtf(64), b.readUtf(64));
        }

        static void handle(ProbeResultPacket p, Supplier<NetworkEvent.Context> ctx) {
            net.minecraftforge.fml.DistExecutor.unsafeRunWhenOn(net.minecraftforge.api.distmarker.Dist.CLIENT, () -> () ->
                    com.modtek.core.client.ClientPackets.probe(p.pos, p.line1, p.line2));
        }
    }

    /** Servidor -> cliente: biblioteca de simulacao inteira (login e /reload). */
    public record SimLibraryPacket(java.util.List<com.modtek.simulation.Simulation> sims) {
        static void encode(SimLibraryPacket p, FriendlyByteBuf b) {
            b.writeVarInt(p.sims.size());
            p.sims.forEach(s -> s.write(b));
        }

        static SimLibraryPacket decode(FriendlyByteBuf b) {
            int n = b.readVarInt();
            java.util.List<com.modtek.simulation.Simulation> l = new java.util.ArrayList<>(n);
            for (int i = 0; i < n; i++) l.add(com.modtek.simulation.Simulation.read(b));
            return new SimLibraryPacket(l);
        }

        static void handle(SimLibraryPacket p, Supplier<NetworkEvent.Context> ctx) {
            net.minecraftforge.fml.DistExecutor.unsafeRunWhenOn(net.minecraftforge.api.distmarker.Dist.CLIENT, () -> () ->
                    com.modtek.core.client.ClientPackets.library(p.sims));
        }
    }

    /** Cliente -> servidor: o Projetor Holografico em {@code pos} passa a projetar {@code id} ("" = desliga). */
    public record SelectSimPacket(BlockPos pos, String id, int rotation) {
        static void encode(SelectSimPacket p, FriendlyByteBuf b) {
            b.writeBlockPos(p.pos);
            b.writeUtf(p.id, 128);
            b.writeVarInt(p.rotation);
        }

        static SelectSimPacket decode(FriendlyByteBuf b) {
            return new SelectSimPacket(b.readBlockPos(), b.readUtf(128), b.readVarInt());
        }

        static void handle(SelectSimPacket p, Supplier<NetworkEvent.Context> ctx) {
            ServerPlayer player = ctx.get().getSender();
            if (player == null || !player.mayBuild() || !allowRate(LAST_BUILD_TOGGLE, player, 5) || player.distanceToSqr(p.pos.getCenter()) >= 100) return;
            var be = player.level().getBlockEntity(p.pos);
            if (!(be instanceof com.modtek.simulation.SimTarget target)) return;
            if (!p.id.isEmpty()) {                    // GPU da rede limita o tamanho (Fase 3, item 3)
                var sim = com.modtek.simulation.SimulationManager.byId(p.id).orElse(null);
                int limit = com.modtek.datacenter.DataNetwork.gpuLimit(com.modtek.datacenter.DataNetwork.adjacent(player.level(), p.pos));
                if (sim != null && Math.max(sim.size().getX(), Math.max(sim.size().getY(), sim.size().getZ())) > limit) {
                    player.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.modtek.sim.too_big",
                            limit).withStyle(net.minecraft.ChatFormatting.RED), true);
                    return;
                }
            }
            target.select(p.id, p.rotation);
        }
    }

    /** Cliente -> servidor: botao Construir/Pausar/Retomar do Projetor Holografico (Fase 6). */
    public record BuildSimPacket(BlockPos pos) {
        static void encode(BuildSimPacket p, FriendlyByteBuf b) {
            b.writeBlockPos(p.pos);
        }

        static BuildSimPacket decode(FriendlyByteBuf b) {
            return new BuildSimPacket(b.readBlockPos());
        }

        static void handle(BuildSimPacket p, Supplier<NetworkEvent.Context> ctx) {
            ServerPlayer player = ctx.get().getSender();
            if (player == null || !player.mayBuild() || !allowRate(LAST_BUILD_TOGGLE, player, 5)
                    || player.distanceToSqr(p.pos.getCenter()) >= 100) return;
            if (player.level().getBlockEntity(p.pos) instanceof com.modtek.simulation.HoloProjectorBlockEntity be) be.toggleBuild(player);
        }
    }

    /** Servidor -> cliente: blocos achados pelo escaneamento do Diapasao (contorno por 10 s). */
    public record ResonanceScanPacket(java.util.List<BlockPos> hits) {
        static void encode(ResonanceScanPacket p, FriendlyByteBuf b) {
            b.writeCollection(p.hits, FriendlyByteBuf::writeBlockPos);
        }

        static ResonanceScanPacket decode(FriendlyByteBuf b) {
            return new ResonanceScanPacket(b.readList(FriendlyByteBuf::readBlockPos));
        }

        static void handle(ResonanceScanPacket p, Supplier<NetworkEvent.Context> ctx) {
            net.minecraftforge.fml.DistExecutor.unsafeRunWhenOn(net.minecraftforge.api.distmarker.Dist.CLIENT, () -> () ->
                    com.modtek.core.client.ClientPackets.scan(p.hits));
        }
    }

    /** Cliente -> servidor: aplica cores e silhueta customizadas no Androide proximo ou no Meu Corpo Cibernetico. */
    public record ApplyAndroidSkinPacket(BlockPos pos, int body, int trim, int primary, int accent, int style, boolean targetSelf, String tex, String bot) {
        static void encode(ApplyAndroidSkinPacket p, FriendlyByteBuf b) {
            b.writeBlockPos(p.pos);
            b.writeInt(p.body);
            b.writeInt(p.trim);
            b.writeInt(p.primary);
            b.writeInt(p.accent);
            b.writeVarInt(p.style);
            b.writeBoolean(p.targetSelf);
            b.writeUtf(p.tex, 64);
            b.writeUtf(p.bot, 32);
        }

        static ApplyAndroidSkinPacket decode(FriendlyByteBuf b) {
            return new ApplyAndroidSkinPacket(b.readBlockPos(), b.readInt(), b.readInt(), b.readInt(), b.readInt(), b.readVarInt(), b.readBoolean(), b.readUtf(64), b.readUtf(32));
        }

        static void handle(ApplyAndroidSkinPacket p, Supplier<NetworkEvent.Context> ctx) {
            ServerPlayer player = ctx.get().getSender();
            if (player == null || player.distanceToSqr(p.pos.getCenter()) > 100
                    || !(player.level().getBlockEntity(p.pos) instanceof com.modtek.robotics.AndroidSkinStationBlockEntity station)) return;
            String tex = p.tex.isEmpty() || com.modtek.robotics.BodySkinStore.get(player.server, p.tex) != null ? p.tex : null;
            if (tex == null) {                                                                   // o servidor nao recebeu os pontos
                player.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.modtek.skin_station.retry").withStyle(net.minecraft.ChatFormatting.GOLD), true);
                return;
            }
            var skin = new com.modtek.surgery.PlayerBodyState.Skin(p.body, p.trim, p.primary, p.accent, p.style, tex, com.modtek.robotics.RobotTraits.load(p.bot));
            net.minecraft.network.chat.Component done = station.apply(player, skin, p.targetSelf);
            if (done == null) {
                player.displayClientMessage(net.minecraft.network.chat.Component.translatable("text.modtek.mod_network.2").withStyle(net.minecraft.ChatFormatting.GOLD), true);
                return;
            }
            station.paint();
            ModSounds.play(player.level(), p.pos, "shaping.done", 0.7f, 1.2f);
            player.displayClientMessage(done.copy().withStyle(net.minecraft.ChatFormatting.GREEN), true);
        }
    }

    /** Cliente -> servidor, aba Reparo da cabine: 10 + n = derreter n itens (item: numero dele no registro), 1 = esvaziar o tanque, 2 = reparar. */
    public record StationMetalPacket(BlockPos pos, int action, int item) {
        static void handle(StationMetalPacket p, Supplier<NetworkEvent.Context> ctx) {
            ServerPlayer player = ctx.get().getSender();
            if (player == null || !player.isAlive() || player.isSpectator() || player.distanceToSqr(p.pos.getCenter()) > 100
                    || !(player.level().getBlockEntity(p.pos) instanceof com.modtek.robotics.AndroidSkinStationBlockEntity be)) return;
            String key;
            if (p.action > 10) {
                be.melt(player, net.minecraft.core.registries.BuiltInRegistries.ITEM.byId(p.item), Math.min(64, p.action - 10));      // a tela mostra o resultado
                return;
            }
            if (p.action == 1) {
                if (be.repairProgress(0) > 0) key = "repair_busy";
                else {
                    net.minecraft.world.item.ItemStack out = be.drain();
                    if (!out.isEmpty() && !player.getInventory().add(out)) player.drop(out, false);
                    key = "metal_out";
                }
            } else key = be.startRepair(player);
            boolean good = key.equals("metal_out") || key.equals("repair_start");
            if (key.startsWith("metal") && good) ModSounds.play(player.level(), p.pos, "build.place", .6f, 1.3f);
            var want = com.modtek.robotics.MetalRepair.wants(player);
            var name = key.equals("metal_wrong") && want != null ? want : be.metal();
            player.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.modtek.skin_station." + key, net.minecraft.network.chat.Component.translatable("metal.modtek." + name.id()),
                    Math.round(be.units()), com.modtek.robotics.AndroidSkinStationBlockEntity.METAL_MAX).withStyle(good ? net.minecraft.ChatFormatting.AQUA : net.minecraft.ChatFormatting.GOLD), true);
        }
    }

    /** Servidor -> cliente: sincroniza estado e skin customizada do Corpo Cibernetico no multiplayer. */
    public record SyncPlayerBodyPacket(java.util.UUID playerId, boolean synthetic, int body, int trim, int primary, int accent, int style, String tex, String bot, String rig) {
        public static void encode(SyncPlayerBodyPacket p, FriendlyByteBuf b) {
            b.writeUUID(p.playerId);
            b.writeBoolean(p.synthetic);
            b.writeInt(p.body);
            b.writeInt(p.trim);
            b.writeInt(p.primary);
            b.writeInt(p.accent);
            b.writeVarInt(p.style);
            b.writeUtf(p.tex, 64);
            b.writeUtf(p.bot, 32);
            b.writeUtf(p.rig, com.modtek.surgery.Rig.TEXT);
        }

        public static SyncPlayerBodyPacket decode(FriendlyByteBuf b) {
            return new SyncPlayerBodyPacket(b.readUUID(), b.readBoolean(), b.readInt(), b.readInt(), b.readInt(), b.readInt(), b.readVarInt(), b.readUtf(64), b.readUtf(32), b.readUtf(com.modtek.surgery.Rig.TEXT));
        }

        public static void handle(SyncPlayerBodyPacket p, Supplier<NetworkEvent.Context> ctx) {
            net.minecraftforge.fml.DistExecutor.unsafeRunWhenOn(net.minecraftforge.api.distmarker.Dist.CLIENT, () -> () ->
                    com.modtek.surgery.client.PlayerBodyClientCache.put(p.playerId, p.synthetic, p.body, p.trim, p.primary, p.accent, p.style, p.tex, p.bot, p.rig));
        }
    }

    /** Cliente -> servidor: monta, desmonta ou liga um modulo, ou troca o nucleo ({@link com.modtek.surgery.RigWork}). */
    public record RigPacket(BlockPos pos, int action, int index) {
        static void handle(RigPacket p, Supplier<NetworkEvent.Context> ctx) {
            ServerPlayer sp = ctx.get().getSender();
            if (sp == null || !sp.isAlive() || sp.isSpectator() || sp.distanceToSqr(net.minecraft.world.phys.Vec3.atCenterOf(p.pos)) > 100 || !sp.level().isLoaded(p.pos)) return;
            if (!(sp.level().getBlockEntity(p.pos) instanceof com.modtek.robotics.AndroidSkinStationBlockEntity be)) return;
            String no = be.rig(sp, p.action, p.index);
            if (no != null) sp.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.modtek.rig." + no).withStyle(net.minecraft.ChatFormatting.GOLD), true);
        }
    }

    /** Servidor -> cliente: a IA do corpo fala no visor. */
    public record BodyVoicePacket(int kind, int color, String who, net.minecraft.network.chat.Component text) {
        static void handle(BodyVoicePacket p, Supplier<NetworkEvent.Context> ctx) {
            net.minecraftforge.fml.DistExecutor.unsafeRunWhenOn(net.minecraftforge.api.distmarker.Dist.CLIENT, () -> () -> com.modtek.surgery.client.BodyVoice.hear(p));   // who = nome|chip
        }
    }

    /** Servidor -> cliente: alguem entrou ou saiu de uma forma (-1 = nenhuma). */
    public record BodyFormPacket(java.util.UUID who, int form, int age, int ticks) {
        static void handle(BodyFormPacket p, Supplier<NetworkEvent.Context> ctx) {
            net.minecraftforge.fml.DistExecutor.unsafeRunWhenOn(net.minecraftforge.api.distmarker.Dist.CLIENT, () -> () -> com.modtek.surgery.client.FormFx.receive(p));
        }
    }

    /** Servidor -> cliente: o painel do corpo ("Base" so quando pedida). */
    public record BodyViewPacket(net.minecraft.nbt.CompoundTag data) {
        static void handle(BodyViewPacket p, Supplier<NetworkEvent.Context> ctx) {
            net.minecraftforge.fml.DistExecutor.unsafeRunWhenOn(net.minecraftforge.api.distmarker.Dist.CLIENT, () -> () -> com.modtek.surgery.client.BodyAiScreen.receive(p.data));
        }
    }

    private static final java.util.Map<java.util.UUID, Long> LAST_BODY_OP = new java.util.concurrent.ConcurrentHashMap<>();

    /** Cliente -> servidor: um botao do painel do corpo. Tudo e conferido de novo aqui. */
    public record BodyAiPacket(String op, String arg) {
        static void handle(BodyAiPacket p, Supplier<NetworkEvent.Context> ctx) {
            ServerPlayer sp = ctx.get().getSender();
            if (sp == null || !sp.isAlive() || sp.isSpectator() || !com.modtek.surgery.PlayerBodyState.isSynthetic(sp)) return;
            long now = sp.level().getGameTime(), last = LAST_BODY_OP.getOrDefault(sp.getUUID(), -99L);
            if (now >= last && now - last < 3) return;                                            // um clique por vez
            LAST_BODY_OP.put(sp.getUUID(), now);
            java.util.function.Consumer<net.minecraft.network.chat.Component> say = t -> com.modtek.surgery.BodyMind.say(sp, com.modtek.surgery.BodyMind.INFO, t);
            var mind = com.modtek.surgery.BodyMind.mind(sp);
            boolean base = p.op.equals("base") || p.op.equals("plant") || p.op.equals("fetch");
            try {
                switch (p.op) {
                    case "task" -> com.modtek.robotics.BodyOrders.give(sp, new com.modtek.robotics.BodyOrders.Order(null, 0, -3, com.modtek.robotics.BodyTask.Kind.valueOf(p.arg), ""), null, say);
                    case "build" -> com.modtek.robotics.BodyOrders.give(sp, new com.modtek.robotics.BodyOrders.Order(null, 0, -3, com.modtek.robotics.BodyTask.Kind.BUILD, p.arg), null, say);
                    case "mine" -> {
                        var ore = com.modtek.robotics.MineJob.Ore.valueOf(p.arg);
                        com.modtek.robotics.BodyOrders.give(sp, new com.modtek.robotics.BodyOrders.Order(ore, ore.amount, -1), null, say);
                    }
                    case "mode" -> {
                        int mode = Integer.parseInt(p.arg);
                        if (mode >= com.modtek.robotics.AiAndroidEntity.MODE_SENTINEL && mode < com.modtek.robotics.AiAndroidEntity.MODES)
                            com.modtek.robotics.BodyOrders.give(sp, new com.modtek.robotics.BodyOrders.Order(null, 0, mode), null, say);
                    }
                    case "say" -> com.modtek.surgery.BodyMind.talk(sp, p.arg);
                    case "accept" -> com.modtek.surgery.BodyMind.accept(sp);
                    case "skin" -> say.accept(net.minecraft.network.chat.Component.translatable("ai.modtek.body." + com.modtek.surgery.SkinLayer.toggle(sp)));
                    case "form" -> say.accept(com.modtek.surgery.BodyForms.use(sp, p.arg.isEmpty() ? null : com.modtek.surgery.BodyForms.Form.valueOf(p.arg)));
                    case "swarm" -> say.accept(switch (p.arg) {
                        case "attack" -> com.modtek.surgery.Swarm.attack(sp);
                        case "off" -> com.modtek.surgery.Swarm.dismiss(sp);
                        default -> com.modtek.surgery.Swarm.call(sp);
                    });
                    case "reserve" -> say.accept(com.modtek.surgery.Reserve.toggle(sp));
                    case "goal" -> com.modtek.surgery.BodyBase.goal(sp, Math.min(1_000_000_000L, Long.parseLong(p.arg)), say);
                    case "quiet" -> com.modtek.surgery.BodyMind.quiet(sp, !mind.getBoolean("Quiet"));
                    case "reflex" -> mind.putBoolean("NoReflex", !mind.getBoolean("NoReflex"));
                    case "plant" -> com.modtek.surgery.BodyBase.toggle(sp, Long.parseLong(p.arg));
                    case "fetch" -> {
                        int cut = p.arg.indexOf(' ');
                        String no = com.modtek.surgery.BodyBase.fetch(sp, p.arg.substring(cut + 1), Integer.parseInt(p.arg.substring(0, cut)));
                        say.accept(net.minecraft.network.chat.Component.translatable("ai.modtek.base." + (no == null ? "sent" : no)));
                    }
                    default -> { }
                }
            } catch (IllegalArgumentException | StringIndexOutOfBoundsException bad) {
                return;
            }
            if (com.modtek.surgery.BodyPilot.active(sp) || p.op.equals("accept")) return;
            var view = com.modtek.surgery.BodyMind.view(sp);
            if (base) view.put("Base", com.modtek.surgery.BodyBase.view(sp));
            if (p.op.equals("plan") || p.op.equals("goal")) view.put("Plan", com.modtek.surgery.BodyBase.plan(sp));
            view.putBoolean("Open", p.op.equals("open"));
            sendTo(sp, new BodyViewPacket(view));
        }
    }

    /** Cliente -> servidor: a tecla de modulo. O servidor confere carga, espera e alcance. */
    public record ModulePacket(int module) {
        static void handle(ModulePacket p, Supplier<NetworkEvent.Context> ctx) {
            ServerPlayer sp = ctx.get().getSender();
            var all = com.modtek.surgery.Rig.Module.values();
            if (sp == null || p.module < 0 || p.module >= all.length) return;
            String no = com.modtek.surgery.RigPowers.use(sp, all[p.module]);
            if (no != null) sp.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.modtek.rig." + no).withStyle(net.minecraft.ChatFormatting.GOLD), true);
        }
    }

    /** Servidor -> clientes por perto: o efeito de um modulo acionado. */
    public record RigFxPacket(int kind, int who, net.minecraft.world.phys.Vec3 to, int color) {
        static void handle(RigFxPacket p, Supplier<NetworkEvent.Context> ctx) {
            net.minecraftforge.fml.DistExecutor.unsafeRunWhenOn(net.minecraftforge.api.distmarker.Dist.CLIENT, () -> () -> com.modtek.surgery.client.RigVision.effect(p));
        }
    }

    private static final java.util.Map<java.util.UUID, Long> LAST_SKIN_UP = new java.util.concurrent.ConcurrentHashMap<>(), LAST_SKIN_ASK = new java.util.concurrent.ConcurrentHashMap<>();

    /** Cliente -> servidor: os pontos de uma skin 64x64 que o jogador escolheu no computador dele. Tamanho fixo; o servidor confere e guarda. */
    public record UploadSkinPacket(byte[] rgba, boolean slim) {
        static void encode(UploadSkinPacket p, FriendlyByteBuf b) {
            b.writeByteArray(p.rgba);
            b.writeBoolean(p.slim);
        }

        static UploadSkinPacket decode(FriendlyByteBuf b) { return new UploadSkinPacket(b.readByteArray(com.modtek.robotics.BodySkin.BYTES), b.readBoolean()); }

        static void handle(UploadSkinPacket p, Supplier<NetworkEvent.Context> ctx) {
            ServerPlayer sp = ctx.get().getSender();
            if (sp != null && allowRate(LAST_SKIN_UP, sp, 10)) com.modtek.robotics.BodySkinStore.put(sp.server, p.rgba, p.slim);
        }
    }

    /** Cliente -> servidor: ainda nao tenho os pontos desta skin. */
    public record AskSkinPacket(String id) {
        static void handle(AskSkinPacket p, Supplier<NetworkEvent.Context> ctx) {
            ServerPlayer sp = ctx.get().getSender();
            if (sp == null || !com.modtek.robotics.BodySkin.valid(p.id) || !allowRate(LAST_SKIN_ASK, sp, 1)) return;
            byte[] data = com.modtek.robotics.BodySkinStore.get(sp.server, p.id);
            if (data != null) sendTo(sp, new SkinDataPacket(p.id, data));
        }
    }

    /** Servidor -> cliente: os pontos de uma skin. */
    public record SkinDataPacket(String id, byte[] rgba) {
        static void handle(SkinDataPacket p, Supplier<NetworkEvent.Context> ctx) {
            net.minecraftforge.fml.DistExecutor.unsafeRunWhenOn(net.minecraftforge.api.distmarker.Dist.CLIENT, () -> () -> com.modtek.robotics.client.BodySkins.receive(p.id, p.rgba));
        }
    }

    /** Servidor -> cliente: metal, armas e avarias do corpo robotico de um jogador (vazio = nao e robo). */
    public record BodyPartsPacket(java.util.UUID id, net.minecraft.nbt.CompoundTag body) {
        static void encode(BodyPartsPacket p, FriendlyByteBuf b) {
            b.writeUUID(p.id);
            b.writeNbt(p.body);
        }

        static BodyPartsPacket decode(FriendlyByteBuf b) {
            java.util.UUID id = b.readUUID();
            net.minecraft.nbt.CompoundTag t = b.readNbt();
            return new BodyPartsPacket(id, t == null ? new net.minecraft.nbt.CompoundTag() : t);
        }

        static void handle(BodyPartsPacket p, Supplier<NetworkEvent.Context> ctx) {
            com.modtek.surgery.BodyArmor.receive(p.id, p.body);
        }
    }

    /** Servidor -> cliente: comeca (ou, com {@code kind} vazio, encerra) a cena de uma cirurgia. {@code to}: o corpo de destino. */
    public record ScenePacket(String kind, net.minecraft.core.BlockPos at, net.minecraft.world.phys.Vec3 to, int data) {
        static void encode(ScenePacket p, FriendlyByteBuf b) {
            b.writeUtf(p.kind, 32);
            b.writeBlockPos(p.at);
            b.writeDouble(p.to.x);
            b.writeDouble(p.to.y);
            b.writeDouble(p.to.z);
            b.writeVarInt(p.data);
        }

        static ScenePacket decode(FriendlyByteBuf b) {
            return new ScenePacket(b.readUtf(32), b.readBlockPos(), new net.minecraft.world.phys.Vec3(b.readDouble(), b.readDouble(), b.readDouble()), b.readVarInt());
        }

        static void handle(ScenePacket p, Supplier<NetworkEvent.Context> ctx) {
            net.minecraftforge.fml.DistExecutor.unsafeRunWhenOn(net.minecraftforge.api.distmarker.Dist.CLIENT, () -> () -> com.modtek.surgery.client.SurgeryScenes.start(p));
        }
    }
}
