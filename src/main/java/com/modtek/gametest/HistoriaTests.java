package com.modtek.gametest;

import com.modtek.ModTek;
import com.modtek.ai.AiMemorySavedData;
import com.modtek.ai.AiPersonality;
import com.modtek.ai.ModNetworkSavedData;
import com.modtek.core.ModBlocks;
import com.modtek.core.ModEntities;
import com.modtek.core.ModItems;
import com.modtek.core.diary.Diary;
import com.modtek.powers.photonic.SolidLightBlock;
import com.modtek.robotics.AiAndroidEntity;
import com.modtek.robotics.NeuralDriveItem;
import com.modtek.sovereign.energy.MetalReserve;
import com.modtek.surgery.BodyArmor;
import com.modtek.surgery.BodyLink;
import com.modtek.surgery.BodyMind;
import com.modtek.surgery.BodyPrototypeBlockEntity;
import com.modtek.surgery.BodyUnit;
import com.modtek.surgery.BodyWaves;
import com.modtek.surgery.Docking;
import com.modtek.surgery.Docking.Mark;
import com.modtek.surgery.ImplantType;
import com.modtek.surgery.PlayerBodyState;
import com.modtek.surgery.PlayerImplants;
import com.modtek.surgery.Rig;
import com.modtek.surgery.Rig.Module;
import com.modtek.surgery.RigEffects;
import com.modtek.surgery.RigPowers;
import com.modtek.surgery.RobotBody;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.UUID;

/** "A IA quer um corpo": base e corpo com uma mente so, implantes, marcas das usinas, luz, onda, eco e o Prototipo. */
@GameTestHolder(ModTek.MOD_ID)
@PrefixGameTestTemplate(false)
public final class HistoriaTests {
    private static final String BOX = "caixa_teste";

    private HistoriaTests() {}

    private static ServerPlayer someone(GameTestHelper h, BlockPos at) {
        ServerPlayer p = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "historia")) {
            @Override public void teleportTo(double x, double y, double z) { setPos(x, y, z); }

            @Override public void teleportTo(ServerLevel l, double x, double y, double z, float yaw, float pitch) { setPos(x, y, z); }
        };
        p.getAbilities().instabuild = false;
        var v = h.absolutePos(at).getCenter();
        p.moveTo(v.x, v.y - .5, v.z, 0, 0);
        return p;
    }

    private static ServerPlayer robot(GameTestHelper h, BlockPos at, Rig r) {
        ServerPlayer p = someone(h, at);
        PlayerBodyState.enterBody(p, null);
        BodyUnit.of(p).putInt("AiVersion", r.ai());
        Rig.set(p, r);
        RobotBody.setBattery(p, 350_000_000);
        MetalReserve.set(chest(p), 1000);
        return p;
    }

    private static ItemStack chest(ServerPlayer p) { return BodyArmor.part(p, EquipmentSlot.CHEST); }

    /** Rede do jogador num lugar que nao esta carregado: vale o emprestimo minimo. */
    private static ModNetworkSavedData.Entry net(GameTestHelper h, ServerPlayer p, String name, int version, boolean online) {
        var d = ModNetworkSavedData.get(h.getLevel().getServer());
        BlockPos far = new BlockPos(2_000_000 + p.getUUID().hashCode() % 100_000, 64, 2_000_000);
        String dim = h.getLevel().dimension().location().toString();
        var e = new ModNetworkSavedData.Entry(name, version, dim, far.asLong(), online, false, new long[]{p.blockPosition().asLong()});
        d.put(e);
        d.setOwner(dim, far.asLong(), p.getUUID());
        return e;
    }

    private static void forget(GameTestHelper h, ServerPlayer p, ModNetworkSavedData.Entry e) { net(h, p, e.name(), e.version(), false); }

    // ------------------------------------------------------------------ uma mente so
    @GameTest(template = BOX)
    public static void rigGuardaBaseImplantesEMarcas(GameTestHelper h) {
        Rig r = Rig.NONE.withAi(4).withCore(2).with(Module.PLASMA, 2, true).linked(9, 1 << Module.LEGS.ordinal()).mark(Mark.FLOW).mark(Mark.COLLIDER);
        Rig b = Rig.load(r.save());
        h.assertTrue(b.equals(r), r.save() + " voltou " + b.save());
        h.assertTrue(b.has(Mark.FLOW) && b.has(Mark.COLLIDER) && !b.has(Mark.ARC) && b.extra() == 9 && b.knows(Module.LEGS), "perdeu algo");
        h.assertTrue(b.active(Module.LEGS) == 1 && b.used() == r.used(), "so o implante ja deveria valer um Mk1, de graca");
        StringBuilder all = new StringBuilder();
        Rig full = new Rig(4, 3, "4".repeat(Module.values().length), Rig.MAX_EXTRA, -1, 31);
        h.assertTrue(all.append(full.save()).length() <= Rig.TEXT, "nao cabe no pacote: " + full.save().length());
        h.succeed();
    }

    /** Com a base, mais modulos; sem ela, dormem e nao somem; ela volta, eles acordam. */
    @GameTest(template = BOX)
    public static void semABaseOsModulosDormem(GameTestHelper h) {
        ServerPlayer p = robot(h, new BlockPos(3, 2, 3), Rig.NONE.withAi(1).withCore(1));
        int alone = Rig.of(p).cpu();
        var e = net(h, p, "Vigia", 1, true);
        RigEffects.second(p);
        h.assertTrue(Rig.of(p).cpu() > alone, "a base nao emprestou nada: " + Rig.of(p).save());
        Rig r = Rig.of(p);
        for (Module m : new Module[]{Module.SOLAR, Module.LEGS, Module.SENSOR, Module.TURBO}) while (r.level(m) < 4 && r.used() + m.cpu <= r.cpu()) r = r.with(m, r.level(m) + 1, true);
        Rig.set(p, r);
        h.assertTrue(BodyLink.asleep(Rig.of(p)) == 0, "dormiu com a base ligada");
        forget(h, p, e);
        RigEffects.second(p);
        h.assertTrue(Rig.of(p).extra() == 0 && BodyLink.asleep(Rig.of(p)) > 0, "deveria dormir algum: " + Rig.of(p).save());
        h.assertTrue(Rig.of(p).mods().equals(r.mods()), "o modulo sumiu");
        net(h, p, "Vigia", 1, true);
        RigEffects.second(p);
        h.assertTrue(BodyLink.asleep(Rig.of(p)) == 0, "nao acordou");
        forget(h, p, e);
        h.succeed();
    }

    /** O que o corpo aprendeu chega na base e o contrario; a versao e o nome dela valem no corpo. */
    @GameTest(template = BOX)
    public static void corpoEBaseSaoUmaMenteSo(GameTestHelper h) {
        ServerPlayer p = robot(h, new BlockPos(3, 2, 3), Rig.NONE.withAi(1));
        BodyUnit.of(p).putString("AiName", BodyLink.NEW_BODY);
        String name = "Mente" + p.getUUID().toString().substring(0, 6);
        var e = net(h, p, name, 3, true);
        var d = AiMemorySavedData.get(h.getLevel().getServer());
        CompoundTag base = new CompoundTag(), foes = new CompoundTag(), mine = new CompoundTag();
        foes.putInt("minecraft:zombie", 40);
        base.put("Foes", foes);
        d.past(name).put(BodyLink.SHARED, base);
        mine.putInt("minecraft:husk", 7);
        BodyMind.mind(p).put("Foes", mine);
        BodyLink.share(p, e);
        h.assertTrue(BodyMind.mind(p).getCompound("Foes").getInt("minecraft:zombie") == 40, "o corpo nao aprendeu com a base");
        h.assertTrue(d.past(name).getCompound(BodyLink.SHARED).getCompound("Foes").getInt("minecraft:husk") == 7, "a base nao aprendeu com o corpo");
        h.assertTrue(BodyMind.version(p) == 3 && BodyUnit.of(p).getString("AiName").equals(name), "versao " + BodyMind.version(p) + " nome " + BodyUnit.of(p).getString("AiName"));
        BodyLink.share(p, new ModNetworkSavedData.Entry(name, 2, e.dimension(), e.pos(), true, false, new long[0]));
        h.assertTrue(BodyMind.version(p) == 3, "uma base mais nova rebaixou o corpo");
        AiAndroidEntity b = ModEntities.AI_ANDROID.get().create(h.getLevel());
        b.applyIdentity(BodyLink.NEW_BODY, 1, AiPersonality.ANALYST, -1, -1, p.getUUID());
        BodyLink.share(b, e);
        h.assertTrue(b.aiVersion() == 3 && b.aiName().equals(name) && b.mind().getCompound("Foes").getInt("minecraft:zombie") == 40, "o corpo solto ficou de fora");
        forget(h, p, e);
        h.succeed();
    }

    @GameTest(template = BOX)
    public static void implanteViraUmNivelAMais(GameTestHelper h) {
        ServerPlayer p = robot(h, new BlockPos(3, 2, 3), Rig.NONE.withAi(4).withCore(3).with(Module.LEGS, 2, true));
        h.assertTrue(RigEffects.active(p, Module.LEGS) == 2, "nivel errado sem implante");
        PlayerImplants.set(p, ImplantType.EXO_SERVO, true);
        PlayerImplants.set(p, ImplantType.NEURAL_LINK, true);
        RigEffects.second(p);
        h.assertTrue(RigEffects.active(p, Module.LEGS) == 3, "o implante nao ajudou: " + Rig.of(p).save());
        h.assertTrue(Rig.of(p).extra() == BodyLink.NEURAL && Rig.of(p).used() == 2, "Link Neural: " + Rig.of(p).save());
        for (ImplantType t : ImplantType.values()) h.assertTrue(t == ImplantType.NEURAL_LINK || BodyLink.module(t) != null, "implante sem modulo: " + t);
        h.succeed();
    }

    // ------------------------------------------------------------------ trabalho na fabrica
    @GameTest(template = BOX)
    public static void corpoLigadoFazAMaquinaRender(GameTestHelper h) {
        BlockPos at = new BlockPos(4, 2, 4);
        h.setBlock(at, ModBlocks.INDUCTION_FURNACE.get());
        ServerPlayer p = robot(h, new BlockPos(4, 2, 2), Rig.NONE.withAi(4));
        var be = h.getBlockEntity(at);
        h.assertTrue(Docking.boost(be) == 1 && Docking.toggle(p, h.absolutePos(at)), "nao ligou");
        h.assertTrue(Math.abs(Docking.boost(be) - 1.3f) < .001f, "v4 deveria render +30%: " + Docking.boost(be));
        Docking.help(be, .1f, 40);
        h.assertTrue(Math.abs(Docking.boost(be) - 1.3f) < .001f, "ajuda menor trocou a maior");
        p.setPos(p.getX() + 9, p.getY(), p.getZ());
        RigEffects.second(p);
        h.assertTrue(Docking.of(p) == null, "longe demais e continua ligado");
        h.assertTrue(!Docking.toggle(someone(h, new BlockPos(4, 2, 2)), h.absolutePos(at)), "corpo humano nao se liga");
        h.runAfterDelay(50, () -> {
            h.assertTrue(Docking.boost(be) == 1, "a ajuda nao acabou");
            h.succeed();
        });
    }

    /** Usina montada e ligada: um minuto com o corpo encostado rende mais, carrega o corpo e deixa a marca. */
    @GameTest(template = BOX)
    public static void usinaDeVerdadeDeixaAMarca(GameTestHelper h) {
        var be = (com.modtek.machines.crystallizer.CrystallizerControllerBlockEntity) UsinasTests.build(h, ModBlocks.CRYSTALLIZER_CONTROLLER.get(), 1,
                ModBlocks.CRYSTALLIZER_FLUID_IN.get(), ModBlocks.CRYSTALLIZER_ENERGY_PORT.get());
        be.serverTick(h.getLevel());
        UsinasTests.pour(h, UsinasTests.port(0, 1), net.minecraft.world.level.material.Fluids.WATER, 8000);
        be.items().setStackInSlot(0, new ItemStack(net.minecraft.world.item.Items.QUARTZ, 8));
        be.pressButton(0);
        for (int i = 0; i < 1000; i++) be.serverTick(h.getLevel());
        float plain = be.plantOutput();
        h.assertTrue(be.plantRunning() && plain > 0, "a usina nao ligou");
        ServerPlayer p = robot(h, UsinasTests.AT.north(2), Rig.NONE.withAi(4).withCore(3));
        h.assertTrue(Docking.toggle(p, h.absolutePos(UsinasTests.AT)), "nao ligou no terminal");
        be.serverTick(h.getLevel());
        h.assertTrue(be.plantOutput() > plain * 1.2f, "com o corpo " + be.plantOutput() + ", sem " + plain);
        RobotBody.setBattery(p, 100_000_000);
        for (int i = 1; i < Docking.MARK_SECONDS; i++) RigEffects.second(p);
        h.assertTrue(!Rig.of(p).has(Mark.CRYSTAL) && RobotBody.battery(p) > 100_000_000, "marca cedo demais, ou nao carregou: " + RobotBody.battery(p));
        RigEffects.second(p);
        h.assertTrue(Rig.of(p).has(Mark.CRYSTAL), "um minuto e nada de marca");
        h.setBlock(UsinasTests.AT, Blocks.AIR);                                    // ligada, cumpriria a meta da IA do teste vizinho
        h.succeed();
    }

    /** Servidores de verdade ligados ao Terminal emprestam; sem energia, param de emprestar. */
    @GameTest(template = BOX, timeoutTicks = 120)
    public static void servidoresEmprestamProcessamento(GameTestHelper h) {
        BlockPos t = new BlockPos(2, 2, 2);
        h.setBlock(t, ModBlocks.AI_TERMINAL.get());
        h.setBlock(t.above(), ModBlocks.NETWORK_CABLE.get());
        h.setBlock(t.above().south(), ModBlocks.DATACENTER_RACK.get());
        var rack = (com.modtek.datacenter.DatacenterRackBlockEntity) h.getBlockEntity(t.above().south());
        for (var item : net.minecraftforge.registries.ForgeRegistries.ITEMS) {
            ItemStack left = new ItemStack(item);
            if (com.modtek.datacenter.HardwarePart.of(left) == null) continue;
            for (int i = 0; i < rack.items().getSlots() && !left.isEmpty(); i++) left = rack.items().insertItem(i, left, false);
        }
        rack.getCapability(net.minecraftforge.common.capabilities.ForgeCapabilities.ENERGY, null).ifPresent(e -> { for (int i = 0; i < 50; i++) e.receiveEnergy(1_000_000, false); });
        ServerPlayer p = robot(h, new BlockPos(5, 2, 5), Rig.NONE.withAi(1));
        String dim = h.getLevel().dimension().location().toString();
        var e = new ModNetworkSavedData.Entry("Servidores", 1, dim, h.absolutePos(t).asLong(), true, false, new long[]{p.blockPosition().asLong()});
        h.runAfterDelay(10, () -> {
            var c = com.modtek.datacenter.DataNetwork.scan(h.getLevel(), h.absolutePos(t));
            h.assertTrue(rack.isRunning() && c.runningRacks() == 1, "rack " + rack.isRunning() + ", na rede " + c.runningRacks());
            var d = ModNetworkSavedData.get(h.getLevel().getServer());
            d.put(e);
            d.setOwner(dim, e.pos(), p.getUUID());
            RigEffects.second(p);
            h.assertTrue(Rig.of(p).extra() == BodyLink.lend(1, c.cpuScore()) && Rig.of(p).extra() >= 2, "emprestou " + Rig.of(p).extra());
            h.setBlock(t.above(), Blocks.AIR);
            com.modtek.datacenter.DataNetwork.invalidate();                        // no jogo, quebrar o cabo ja avisa
            h.runAfterDelay(3, () -> {
                d.put(e);
                RigEffects.second(p);
                h.assertTrue(Rig.of(p).extra() == 0, "cabo cortado e ainda empresta " + Rig.of(p).extra());
                d.remove(dim, e.pos());
                h.succeed();
            });
        });
    }

    /** Cada marca muda o corpo de verdade. */
    @GameTest(template = BOX)
    public static void marcasMudamOCorpo(GameTestHelper h) {
        ServerPlayer p = robot(h, new BlockPos(3, 2, 3), Rig.NONE.withAi(4).withCore(3).with(Module.SHIELD, 2, true));
        float plain = RigEffects.shieldMax(p);
        Rig.set(p, Rig.of(p).mark(Mark.CRYSTAL));
        h.assertTrue(plain > 0 && Math.abs(RigEffects.shieldMax(p) - plain * 1.25f) < 1.01f, "escudo " + plain + " -> " + RigEffects.shieldMax(p));
        MetalReserve.set(chest(p), 500);
        RigEffects.second(p);
        float before = MetalReserve.get(chest(p));
        Rig.set(p, Rig.of(p).mark(Mark.ELECTRO));
        RigEffects.second(p);
        h.assertTrue(MetalReserve.get(chest(p)) > before, "o metal nao se refez");
        h.assertTrue(BodyMind.foeName("minecraft:husk") != null && Rig.of(p).marks() == 0b1010, "marcas: " + Rig.of(p).marks());
        h.succeed();
    }

    // ------------------------------------------------------------------ luz, onda e eco
    @GameTest(template = BOX)
    public static void luzOndaEEco(GameTestHelper h) {
        ServerPlayer p = robot(h, new BlockPos(3, 2, 1), Rig.NONE.withAi(4).withCore(3).with(Module.LIGHT, 1, true).with(Module.WAVE, 1, true).with(Module.ECHO, 1, true));
        for (int z = 2; z < 6; z++) h.setBlock(new BlockPos(3, 1, z), Blocks.AIR);
        h.assertTrue(RigPowers.use(p, Module.LIGHT) == null, "luz nao saiu");
        AABB box = new AABB(h.absolutePos(new BlockPos(0, 0, 0)), h.absolutePos(new BlockPos(8, 5, 8)));
        h.assertTrue(BlockPos.betweenClosedStream(box).anyMatch(q -> h.getLevel().getBlockState(q).getBlock() instanceof SolidLightBlock), "nenhuma luz no lugar");
        h.assertTrue(MetalReserve.get(chest(p)) < 1000, "luz de graca");

        h.setBlock(new BlockPos(6, 2, 6), Blocks.DIAMOND_BLOCK);
        h.assertTrue(BodyWaves.same(p, Blocks.DIAMOND_BLOCK.defaultBlockState(), 12).contains(h.absolutePos(new BlockPos(6, 2, 6))), "a onda nao achou o igual");
        Husk z = h.spawn(EntityType.HUSK, new BlockPos(5, 2, 2));
        p.setShiftKeyDown(true);
        p.getPersistentData().remove("ModTekModWait");
        h.assertTrue(RigPowers.use(p, Module.WAVE) == null && z.getHealth() < z.getMaxHealth() && !z.getActiveEffects().isEmpty(), "a onda nao atordoou");
        p.setShiftKeyDown(false);

        p.getPersistentData().remove("ModTekModWait");
        h.assertTrue(RigPowers.use(p, Module.ECHO) == null, "a onda e um golpe: deveria ter o que repetir");
        float left = z.getHealth();
        h.runAfterDelay(10, () -> {
            RigPowers.tick(p);
            h.assertTrue(z.getHealth() < left, "o eco nao bateu");
            p.getPersistentData().remove("ModTekModWait");
            h.assertTrue("echo_none".equals(RigPowers.use(p, Module.ECHO)), "o eco gravou a si mesmo");
            h.succeed();
        });
    }

    // ------------------------------------------------------------------ prototipo
    @GameTest(template = BOX)
    public static void prototipoViraOCorpoDela(GameTestHelper h) {
        BlockPos at = new BlockPos(4, 2, 4);
        h.setBlock(at, ModBlocks.BODY_PROTOTYPE.get());
        h.setBlock(new BlockPos(6, 2, 4), ModBlocks.INDUCTION_FURNACE.get());
        var be = (BodyPrototypeBlockEntity) h.getBlockEntity(at);
        ServerPlayer p = someone(h, new BlockPos(4, 2, 2));
        be.use(p);
        h.assertTrue(be.stage() == 0, "montou sem pecas");
        ItemStack drive = new ItemStack(ModItems.NEURAL_DRIVE.get());
        for (int s = 1; s <= 4; s++) {
            for (ItemStack i : BodyPrototypeBlockEntity.parts(s)) p.getInventory().add(i.copy());
            be.use(p);
            for (ItemStack i : BodyPrototypeBlockEntity.parts(s)) h.assertTrue(p.getInventory().countItem(i.getItem()) == 0, "nao gastou " + i);
            if (s == 4) break;
            h.assertTrue(be.stage() == s, "parte " + s + " nao entrou");
            be.help();
            h.assertTrue(Math.abs(Docking.boost(h.getBlockEntity(new BlockPos(6, 2, 4))) - 1 - .05f * s) < .001f, "ajuda errada na parte " + s);
            BodyPrototypeBlockEntity copy = new BodyPrototypeBlockEntity(be.getBlockPos(), be.getBlockState());
            copy.load(be.saveWithoutMetadata());
            h.assertTrue(copy.stage() == s, "nao voltou do disco");
        }
        List<AiAndroidEntity> made = h.getLevel().getEntitiesOfClass(AiAndroidEntity.class, new AABB(be.getBlockPos()).inflate(3));
        h.assertTrue(be.stage() == 0 && made.size() == 1 && p.getUUID().equals(made.get(0).ownerUuid()), "corpos: " + made.size());
        h.assertTrue(made.get(0).skillLevel() == 2, "nivel " + made.get(0).skillLevel());
        h.assertTrue(!NeuralDriveItem.hasAi(drive), "drive novo vem vazio");
        made.get(0).discard();
        h.succeed();
    }

    /** Quebrar o suporte devolve tudo o que foi posto nele. */
    @GameTest(template = BOX)
    public static void prototipoDevolveAsPecas(GameTestHelper h) {
        BlockPos at = new BlockPos(4, 2, 4);
        h.setBlock(at, ModBlocks.BODY_PROTOTYPE.get());
        ServerPlayer p = someone(h, new BlockPos(4, 2, 2));
        for (ItemStack i : BodyPrototypeBlockEntity.parts(1)) p.getInventory().add(i.copy());
        ((BodyPrototypeBlockEntity) h.getBlockEntity(at)).use(p);
        h.setBlock(at, Blocks.AIR);
        for (ItemStack i : BodyPrototypeBlockEntity.parts(1)) h.assertItemEntityCountIs(i.getItem(), at, 3, i.getCount());
        h.succeed();
    }

    // ------------------------------------------------------------------ diario
    /** Quem ja fez algo antes da hora nao refaz, e um mundo antigo nao volta para a oficina. */
    @GameTest(template = BOX)
    public static void diarioReconheceOQueJaFoiFeito(GameTestHelper h) {
        ServerPlayer p = someone(h, new BlockPos(3, 2, 3));
        CompoundTag old = new CompoundTag(), keep = new CompoundTag();
        for (Diary.Step s : Diary.Step.values()) if (s.chapter < Diary.HER_BODY && s != Diary.Step.PROTO) old.putBoolean(s.name(), true);
        old.putInt("Path", -1);
        keep.put("ModTekDiary", old);
        p.getPersistentData().put(net.minecraft.world.entity.player.Player.PERSISTED_NBT_TAG, keep);
        h.assertTrue(Diary.current(Diary.state(p)) == Diary.Step.IMPLANT, "voltou para " + Diary.current(Diary.state(p)));
        h.assertTrue(!Diary.claim(p, Diary.Step.ENERGY), "mundo antigo ganhou os premios de novo");
        PlayerImplants.set(p, ImplantType.OPTIC_HUD, true);
        Diary.check(p);
        h.assertTrue(Diary.current(Diary.state(p)) == Diary.Step.UNIT, "nao viu o implante: " + Diary.current(Diary.state(p)));
        h.succeed();
    }
}
