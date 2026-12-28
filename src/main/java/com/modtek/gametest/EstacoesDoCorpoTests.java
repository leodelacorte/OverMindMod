package com.modtek.gametest;

import com.modtek.ModTek;
import com.modtek.core.ModBlocks;
import com.modtek.core.ModEntities;
import com.modtek.core.ModItems;
import com.modtek.core.MultiCellBlock;
import com.modtek.robotics.AiAndroidEntity;
import com.modtek.robotics.AndroidSkinStationBlockEntity;
import com.modtek.robotics.BodySkin;
import com.modtek.robotics.BodySkinStore;
import com.modtek.robotics.RobotTraits;
import com.modtek.surgery.AdvancedSurgeryStationBlockEntity;
import com.modtek.surgery.BodyUnit;
import com.modtek.surgery.CryoChamberBlockEntity;
import com.modtek.surgery.HumanBodyEntity;
import com.modtek.surgery.OriginalBody;
import com.modtek.surgery.PlayerBodyState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.List;

/** Mesa e camara de 2 blocos, cabine 3x3x3, corpo caido e skins de Minecraft no corpo robotico. */
@GameTestHolder(ModTek.MOD_ID)
@PrefixGameTestTemplate(false)
public final class EstacoesDoCorpoTests {
    private static final String BOX = "caixa_teste";
    private static final BlockPos C = new BlockPos(9, 2, 9);

    private EstacoesDoCorpoTests() {}

    private static void floor(GameTestHelper h) {
        for (int x = 0; x < 20; x++) for (int z = 0; z < 20; z++) h.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
    }

    /** O jogador poe o bloco no chao olhando para {@code look}. */
    private static boolean place(GameTestHelper h, ServerPlayer p, Block b, BlockPos at, Direction look) {
        p.setYRot(look.toYRot());
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(b));
        BlockPos under = h.absolutePos(at.below());
        return ((BlockItem) b.asItem()).place(new BlockPlaceContext(p, InteractionHand.MAIN_HAND, p.getMainHandItem(),
                new BlockHitResult(Vec3.atCenterOf(under).add(0, .5, 0), Direction.UP, under, false))).consumesAction();
    }

    private static int count(GameTestHelper h, Block b) {
        int n = 0;
        for (BlockPos q : BlockPos.betweenClosed(new BlockPos(2, 1, 2), new BlockPos(17, 6, 17))) if (h.getBlockState(q).is(b)) n++;
        return n;
    }

    private static void use(GameTestHelper h, ServerPlayer p, BlockPos at) {
        h.getBlockState(at).use(h.getLevel(), p, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(h.absolutePos(at)), Direction.UP, h.absolutePos(at), false));
    }

    private static List<HumanBodyEntity> bodies(GameTestHelper h) {
        return h.getLevel().getEntitiesOfClass(HumanBodyEntity.class, new AABB(h.absolutePos(C)).inflate(12));
    }

    /** Poe inteiro nas 4 direcoes, quebra inteiro por qualquer casa e devolve um item so. */
    @GameTest(template = BOX, timeoutTicks = 60)
    public static void blocosGrandesPoemEQuebramInteiros(GameTestHelper h) {
        floor(h);
        ServerPlayer p = PoderesTests.player(h, new BlockPos(9, 2, 2));
        for (var e : java.util.Map.of(ModBlocks.ADVANCED_SURGERY_STATION.get(), 2, ModBlocks.CRYO_CHAMBER.get(), 2, ModBlocks.ANDROID_SKIN_STATION.get(), 27).entrySet()) {
            MultiCellBlock b = (MultiCellBlock) e.getKey();
            for (Direction look : Direction.Plane.HORIZONTAL) {
                h.assertTrue(place(h, p, b, C, look) && count(h, b) == e.getValue(), b + " para " + look + ": " + count(h, b) + " casas");
                BlockPos master = b.masterPos(h.getBlockState(C), h.absolutePos(C));
                h.assertTrue(h.getLevel().getBlockEntity(master) != null, b + " sem a casa mestra");
                List<BlockPos> all = List.copyOf(b.cells(h.getBlockState(C), master).keySet());
                BlockPos hit = all.get((look.get2DDataValue() * 7) % all.size());
                h.getLevel().destroyBlock(hit, true);
                h.assertTrue(count(h, b) == 0, b + " sobrou pedaco");
                var drops = h.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(h.absolutePos(C)).inflate(8), i -> i.getItem().is(b.asItem()));
                h.assertTrue(drops.stream().mapToInt(i -> i.getItem().getCount()).sum() == 1, b + " devolveu " + drops.size());
                drops.forEach(ItemEntity::discard);
            }
            h.setBlock(C.above(b == ModBlocks.ANDROID_SKIN_STATION.get() ? 2 : 0).west(1), Blocks.STONE);     // sem espaco
            h.setBlock(C.above(b == ModBlocks.ANDROID_SKIN_STATION.get() ? 2 : 0).east(1), Blocks.STONE);
            boolean fit = place(h, p, b, C, Direction.SOUTH) | place(h, p, b, C, Direction.NORTH);
            h.assertTrue(!fit && count(h, b) == 0, b + " entrou sem espaco");
            h.setBlock(C.above(b == ModBlocks.ANDROID_SKIN_STATION.get() ? 2 : 0).west(1), Blocks.AIR);
            h.setBlock(C.above(b == ModBlocks.ANDROID_SKIN_STATION.get() ? 2 : 0).east(1), Blocks.AIR);
        }
        h.succeed();
    }

    /** O construtor e a lista de materiais contam o bloco grande como um item. */
    @GameTest(template = BOX)
    public static void blocoGrandeCustaUmItem(GameTestHelper h) {
        MultiCellBlock b = ModBlocks.ANDROID_SKIN_STATION.get();
        var s = b.defaultBlockState();
        h.assertTrue(com.modtek.simulation.BuildParts.partners(s).size() == 26, "faltam casas");
        int cost = b.cells(s, BlockPos.ZERO).values().stream().mapToInt(x -> com.modtek.simulation.BuildParts.cost(x).getCount()).sum();
        h.assertTrue(cost == 1, "custa " + cost);
        for (Rotation r : Rotation.values()) for (var e : b.cells(s, BlockPos.ZERO).entrySet()) {
            var turned = e.getValue().rotate(r);
            h.assertTrue(b.masterPos(turned, e.getKey().rotate(r)).equals(BlockPos.ZERO), "girou errado " + r);
        }
        h.succeed();
    }

    /** Passa a cena inteira da volta. */
    private static void wake(ServerPlayer p) { for (int k = 0; k < com.modtek.surgery.SurgeryScene.RETURN_AT; k++) com.modtek.surgery.SurgeryScene.tick(p); }

    /** Da cirurgia a camara: o corpo cai, so o dono pega (com Shift), leva, guarda e volta a ele. */
    @GameTest(template = BOX, timeoutTicks = 100)
    public static void corpoCaiEVaiParaACamara(GameTestHelper h) {
        floor(h);
        ServerPlayer p = PoderesTests.player(h, new BlockPos(9, 2, 6)), other = PoderesTests.player(h, new BlockPos(9, 2, 5));
        BlockPos cr = new BlockPos(13, 2, 9);
        h.assertTrue(place(h, p, ModBlocks.ADVANCED_SURGERY_STATION.get(), C, Direction.SOUTH) && place(h, p, ModBlocks.CRYO_CHAMBER.get(), cr, Direction.SOUTH), "nao colocou");
        p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        p.setYRot(0);
        var be = (AdvancedSurgeryStationBlockEntity) h.getBlockEntity(C);
        var chamber = (CryoChamberBlockEntity) h.getBlockEntity(cr);
        QuedasTests.online(h).put(p.getUUID(), p);
        try {
            be.loadChassis(PlayerBodyState.DEFAULT_BODY_ID);
            be.setLook(new PlayerBodyState.Skin(0xFF112233, 0xFF223344, 0xFF334455, 0xFF445566, 1));
            h.assertTrue(be.startTransfer(p.getUUID()), "nao comecou");
            for (int k = 0; k < AdvancedSurgeryStationBlockEntity.TRANSFER_DURATION; k++) PoderesTests.tick(h, be);
            h.assertTrue(PlayerBodyState.isSynthetic(p) && PlayerBodyState.getSkin(p).body() == 0xFF112233, "nao entrou no corpo pintado na maca");
            h.assertTrue(bodies(h).size() == 1 && OriginalBody.isOut(p), "o corpo humano nao caiu: " + bodies(h).size());
            use(h, p, cr);
            h.assertTrue(!chamber.hasBody(), "guardou sem trazer o corpo");
            HumanBodyEntity body = bodies(h).get(0);
            other.setShiftKeyDown(true);
            body.interact(other, InteractionHand.MAIN_HAND);
            body.interact(p, InteractionHand.MAIN_HAND);
            h.assertTrue(body.isAlive() && p.getMainHandItem().isEmpty(), "outro jogador pegou, ou pegou sem Shift");
            p.setShiftKeyDown(true);
            body.interact(p, InteractionHand.MAIN_HAND);
            h.assertTrue(!body.isAlive() && p.getMainHandItem().is(ModItems.HUMAN_BODY.get()), "o dono nao pegou");
            p.setShiftKeyDown(false);
            use(h, p, cr.west());                                                                // clique na outra metade da camara
            h.assertTrue(chamber.hasBody() && p.getMainHandItem().isEmpty() && PlayerBodyState.isOriginalPreserved(p), "nao guardou");
            p.setShiftKeyDown(true);
            use(h, p, cr);
            h.assertTrue(PlayerBodyState.isSynthetic(p) && com.modtek.surgery.SurgeryScene.busy(p), "trocou antes da cena");
            wake(p);
            h.assertTrue(!PlayerBodyState.isSynthetic(p) && !chamber.hasBody(), "nao voltou ao corpo humano");
            h.assertTrue(h.getLevel().getEntitiesOfClass(AiAndroidEntity.class, new AABB(h.absolutePos(C)).inflate(10), b -> b.isOwner(p) && b.bodyColor() == 0xFF112233).size() == 1, "o corpo robotico sumiu ou duplicou");
        } finally {
            QuedasTests.online(h).remove(p.getUUID());
        }
        h.succeed();
    }

    /** Cena interrompida: ninguem troca de corpo, o humano fica inteiro na mesa e da para tentar de novo. Em cena ninguem leva dano. */
    @GameTest(template = BOX, timeoutTicks = 100)
    public static void cenaInterrompidaNaoPerdeNada(GameTestHelper h) {
        floor(h);
        ServerPlayer p = PoderesTests.player(h, new BlockPos(9, 2, 6));
        h.assertTrue(place(h, p, ModBlocks.ADVANCED_SURGERY_STATION.get(), C, Direction.SOUTH), "nao colocou");
        p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        PlayerBodyState.enterBody(p, null);
        OriginalBody.drop(p, p.position(), 0);
        p.setShiftKeyDown(true);
        use(h, p, C);
        h.assertTrue(com.modtek.surgery.SurgeryScene.waiting(p), "a cena nao comecou");
        for (int k = 0; k < 50; k++) com.modtek.surgery.SurgeryScene.tick(p);
        var hit = new net.minecraftforge.event.entity.living.LivingAttackEvent(p, h.getLevel().damageSources().generic(), 5);
        com.modtek.surgery.SurgeryScene.onAttack(hit);
        h.assertTrue(hit.isCanceled(), "levou dano em plena cirurgia");
        Vec3 back = p.position();
        p.setPos(back.add(0, 0, 30));
        com.modtek.surgery.SurgeryScene.tick(p);
        h.assertTrue(PlayerBodyState.isSynthetic(p) && !com.modtek.surgery.SurgeryScene.busy(p), "trocou de corpo, ou ficou preso na cena");
        h.assertTrue(bodies(h).size() == 1 && OriginalBody.isOut(p), "o corpo humano sumiu ou duplicou: " + bodies(h).size());
        p.setPos(back);
        use(h, p, C);
        wake(p);
        h.assertTrue(!PlayerBodyState.isSynthetic(p) && bodies(h).isEmpty(), "a segunda tentativa falhou");
        h.succeed();
    }

    /** Jogado no chao o item vira o corpo; longe da maca nao volta; perto volta; copia com senha velha some. */
    @GameTest(template = BOX, timeoutTicks = 100)
    public static void corpoSoltoNaoDuplica(GameTestHelper h) {
        floor(h);
        ServerPlayer p = PoderesTests.player(h, new BlockPos(9, 2, 7));
        h.setBlock(C, ModBlocks.ADVANCED_SURGERY_STATION.get());
        PlayerBodyState.enterBody(p, null);
        HumanBodyEntity first = OriginalBody.drop(p, p.position(), 0);
        ItemStack carried = OriginalBody.item(p.getUUID(), "poder", first.token()), copy = carried.copy();
        first.discard();
        ItemEntity thrown = new ItemEntity(h.getLevel(), p.getX(), p.getY(), p.getZ(), carried);
        h.getLevel().addFreshEntity(thrown);
        QuedasTests.online(h).put(p.getUUID(), p);
        h.runAfterDelay(30, () -> {
            try {
                h.assertTrue(bodies(h).size() == 1, "o item jogado nao virou corpo: " + bodies(h).size());
                HumanBodyEntity e = bodies(h).get(0);
                Vec3 far = Vec3.atBottomCenterOf(h.absolutePos(C)).add(0, 0, 30);
                Vec3 near = e.position();
                e.setPos(far);
                p.setShiftKeyDown(true);
                use(h, p, C);
                h.assertTrue(PlayerBodyState.isSynthetic(p), "voltou com o corpo longe");
                e.setPos(near);
                use(h, p, C);
                h.assertTrue(e.isAlive() && PlayerBodyState.isSynthetic(p), "o corpo sumiu antes da troca");
                wake(p);
                h.assertTrue(!PlayerBodyState.isSynthetic(p) && !e.isAlive(), "nao voltou com o corpo do lado");
                p.getInventory().setItem(5, copy);
                p.tickCount = 20;
                p.getInventory().getItem(5).inventoryTick(h.getLevel(), p, 5, false);
                h.assertTrue(p.getInventory().getItem(5).isEmpty(), "a copia do corpo ficou");
            } finally {
                QuedasTests.online(h).remove(p.getUUID());
            }
            h.succeed();
        });
    }

    /** A cabine chama o corpo, segura no meio, aplica a skin nele, e a maca ligada usa esse corpo. */
    @GameTest(template = BOX, timeoutTicks = 100)
    public static void cabineSeguraEConversaComAMaca(GameTestHelper h) {
        floor(h);
        ServerPlayer p = PoderesTests.player(h, new BlockPos(9, 2, 5));
        BlockPos st = new BlockPos(14, 2, 10);
        h.assertTrue(place(h, p, ModBlocks.ANDROID_SKIN_STATION.get(), C, Direction.SOUTH), "nao colocou a cabine");
        h.setBlock(st, ModBlocks.ADVANCED_SURGERY_STATION.get());
        var be = (AndroidSkinStationBlockEntity) h.getBlockEntity(C.south());
        var table = (AdvancedSurgeryStationBlockEntity) h.getBlockEntity(st);
        AiAndroidEntity b = ModEntities.AI_ANDROID.get().create(h.getLevel());
        b.moveTo(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(6, 2, 5))));
        b.applyIdentity("Aurora", 2, com.modtek.ai.AiPersonality.ANALYST, 0xFF35D6F0, 0xFFAFF4FF, p.getUUID());
        h.getLevel().addFreshEntity(b);
        p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        p.setShiftKeyDown(true);
        use(h, p, C);
        h.runAfterDelay(45, () -> {
            h.assertTrue(b.position().distanceTo(be.stand()) < .1 && b.held(), "o corpo nao ficou no meio: " + b.position().distanceTo(be.stand()));
            h.assertTrue(be.table() == table && table.bodyNear(p) == b, "a maca e a cabine nao se ligaram");
            byte[] px = new byte[BodySkin.BYTES];
            java.util.Arrays.fill(px, (byte) 90);
            String id = BodySkinStore.put(h.getLevel().getServer(), px, true);
            h.assertTrue(be.apply(p, new PlayerBodyState.Skin(1, 2, 3, 4, 0, id), false) != null && b.skinId().equals(id), "a skin nao foi para o corpo");
            BodyUnit.enter(p, b);
            h.assertTrue(PlayerBodyState.getSkin(p).tex().equals(id), "a skin nao veio com o corpo");
            AiAndroidEntity out = BodyUnit.leaveNear(p, table.getBlockPos());
            h.assertTrue(out.skinId().equals(id) && be.body() == out, "o corpo nao voltou para a cabine com a skin");
            p.setShiftKeyDown(true);
            use(h, p, C);
            h.assertTrue(be.body() == null && out.position().distanceTo(be.stand()) > 1, "nao soltou");
            h.succeed();
        });
    }

    /** Skin: formatos aceitos, camada de baixo opaca, nome pelo conteudo, e nada de tamanho errado. */
    @GameTest(template = BOX)
    public static void skinDeMinecraftEhConferida(GameTestHelper h) {
        var server = h.getLevel().getServer();
        int[] modern = new int[64 * 64], old = new int[64 * 32], hd = new int[128 * 128];
        java.util.Arrays.fill(old, 0xFF336699);
        old[20 * 64 + 4] = 0xFFFF0000;                                                          // perna direita, frente, canto
        java.util.Arrays.fill(hd, 0xFF102030);
        byte[] a = BodySkin.fromImage(modern, 64, 64), b = BodySkin.fromImage(old, 64, 32);
        h.assertTrue(a != null && b != null && BodySkin.fromImage(hd, 128, 128) != null, "recusou formato de skin");
        h.assertTrue(BodySkin.fromImage(new int[50 * 50], 50, 50) == null && BodySkin.fromImage(new int[64 * 48], 64, 48) == null, "aceitou o que nao e skin");
        h.assertTrue((b[(52 * 64 + 23) * 4] & 255) == 255 && b[(52 * 64 + 23) * 4 + 1] == 0, "a perna esquerda da skin antiga nao espelhou");
        h.assertTrue(BodySkin.looksSlim(a) && !BodySkin.looksSlim(b), "errou o braco");
        h.assertTrue((BodySkin.clean(a)[3] & 255) == 255 && BodySkin.clean(a)[(4 * 64 + 40) * 4 + 3] == 0, "corpo invisivel passou, ou o chapeu ficou opaco");
        String id = BodySkinStore.put(server, a, false);
        h.assertTrue(BodySkin.valid(id) && id.equals(BodySkinStore.put(server, a, false)) && !id.equals(BodySkinStore.put(server, a, true)), "nome da skin");
        h.assertTrue(BodySkinStore.get(server, id) != null && BodySkinStore.put(server, new byte[100], false) == null, "guardou errado");
        for (String bad : new String[]{"", "../../level.dat", "w" + "z".repeat(40), id + "0"}) h.assertTrue(BodySkinStore.get(server, bad) == null, "aceitou o nome " + bad);
        var buf = new FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
        buf.writeByteArray(new byte[BodySkin.BYTES + 1]);
        boolean refused = false;
        try {
            buf.readByteArray(BodySkin.BYTES);
        } catch (io.netty.handler.codec.DecoderException e) {
            refused = true;
        }
        h.assertTrue(refused, "pacote maior que uma skin passou");
        PlayerBodyState.Skin s = new PlayerBodyState.Skin(1, 2, 3, 4, 2, id);
        h.assertTrue(PlayerBodyState.Skin.load(s.save()).equals(s), "a skin mudou ao salvar");
        h.succeed();
    }

    private static byte[] faceOf(int skin, int[]... dots) {
        int[] px = new int[64 * 64];
        java.util.Arrays.fill(px, 0xFF000000 | skin);
        for (int y = 0; y < 16; y++) for (int x = 32; x < 64; x++) px[y * 64 + x] = 0;
        for (int[] d : dots) px[(8 + d[1]) * 64 + 8 + d[0]] = 0xFF000000 | d[2];
        return BodySkin.fromImage(px, 64, 64);
    }

    /** Olhos: acha a iris por dentro ou por fora do branco, em qualquer linha, e nao inventa olho em rosto liso. */
    @GameTest(template = BOX)
    public static void achaOsOlhosDaSkin(GameTestHelper h) {
        int skin = 0xC68E6A, white = 0xFFFFFF, iris = 0x3A4FA0;
        long inner = 1L << 34 | 1L << 37, outer = 1L << 33 | 1L << 38;
        long a = RobotTraits.findEyes(faceOf(skin, new int[]{1, 4, white}, new int[]{2, 4, iris}, new int[]{5, 4, iris}, new int[]{6, 4, white}));
        h.assertTrue(a == inner, "iris por dentro: " + Long.toHexString(a));
        long b = RobotTraits.findEyes(faceOf(skin, new int[]{1, 4, 0x101010}, new int[]{6, 4, 0x101010}, new int[]{3, 6, 0x803030}, new int[]{4, 6, 0x803030}));
        h.assertTrue(b == outer, "olho de um ponto, com boca: " + Long.toHexString(b));
        h.assertTrue(RobotTraits.findEyes(faceOf(skin)) == 0, "viu olho em rosto liso");
        byte[] mask = faceOf(skin, new int[]{1, 4, 0x101010}, new int[]{6, 4, 0x101010});
        for (int x = 40; x < 48; x++) for (int y = 8; y < 16; y++) { int i = (y * 64 + x) * 4; mask[i] = mask[i + 1] = mask[i + 2] = 40; mask[i + 3] = (byte) 255; }
        h.assertTrue(RobotTraits.findEyes(mask) == 0, "a mascara cobre o rosto: nao ha olho a vista");
        h.succeed();
    }

    /** Olhos, luz e nivel: salvam, vao com o corpo para o jogador e voltam; texto estragado vira o padrao. */
    @GameTest(template = BOX)
    public static void tracosDoRoboAcompanhamOCorpo(GameTestHelper h) {
        floor(h);
        RobotTraits t = new RobotTraits(1L << 63 | 5, 0xFF3B30, RobotTraits.FACE);
        h.assertTrue(RobotTraits.load(t.save()).equals(t) && t.save().length() <= 32, "mudou ao salvar");
        h.assertTrue(RobotTraits.load(RobotTraits.DEFAULT.save()).equals(RobotTraits.DEFAULT), "o padrao mudou ao salvar");
        for (String bad : new String[]{null, "", "a,b", "zz,1,2", "1,2,3,4", "1".repeat(40)}) h.assertTrue(RobotTraits.load(bad).equals(RobotTraits.DEFAULT), "aceitou " + bad);
        h.assertTrue(RobotTraits.load("0,ff,99").level() == RobotTraits.FACE, "nivel fora do limite");
        ServerPlayer p = PoderesTests.player(h, new BlockPos(9, 2, 6));
        AiAndroidEntity b = h.spawn(com.modtek.core.ModEntities.AI_ANDROID.get(), new BlockPos(7, 2, 6));
        b.applyIdentity("Teste", 1, com.modtek.ai.AiPersonality.ANALYST, 1, 2, p.getUUID());
        b.setTraits(t);
        com.modtek.surgery.BodyUnit.enter(p, b);
        h.assertTrue(PlayerBodyState.getSkin(p).bot().equals(t), "nao veio com o corpo");
        h.assertTrue(com.modtek.surgery.BodyUnit.build(p, h.getLevel()).traits().equals(t), "nao voltou para o corpo");
        h.succeed();
    }
}
