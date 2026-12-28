"""Itens 12 a 16: modos novos dos poderes, androide lenhador, receitas novas e injecoes. Rodar uma vez."""
import glob, json
from lib import *

G = "powers/photonic/PrismGauntletItem.java"
sub(G, 'MODES = {"bridge", "wall", "platform", "spikes"};', 'MODES = {"bridge", "wall", "platform", "spikes", "stairs", "dome"};')
sub(G, """            default -> {                                                   // espinhos 3x3 onde a mira bate""",
"""            case 4 -> {                                                    // escada: sobe 1 a cada bloco a frente
                int len = 5 + Math.round(calib * 5);
                for (int i = 1; i <= len; i++) out.add(feet.relative(f, i).above(i - 1));
            }
            case 5 -> {                                                    // domo: casca de raio 2 em volta
                for (BlockPos q : BlockPos.betweenClosed(feet.offset(-2, 0, -2), feet.offset(2, 2, 2))) {
                    if (Math.max(Math.abs(q.getX() - feet.getX()), Math.abs(q.getZ() - feet.getZ())) == 2 || q.getY() == feet.getY() + 2) {
                        out.add(q.immutable());
                    }
                }
            }
            default -> {                                                   // espinhos 3x3 onde a mira bate""")

T = "powers/cymatic/TuningForkItem.java"
sub(T, 'MODES = {"scan", "loosen", "wave", "counter"};', 'MODES = {"scan", "loosen", "wave", "counter", "pull"};')
sub(T, "COST = {400, 150, 800, 1200};", "COST = {400, 150, 800, 1200, 500};")
sub(T, "            case 3 -> counter(sp, s);\n", "            case 3 -> counter(sp, s);\n            case 4 -> pull(sp, s);\n")
sub(T, """    @Override
    public boolean isFoil(ItemStack s) {""", """    /** Puxa para perto os itens soltos e as criaturas da frequencia afinada. */
    private static void pull(ServerPlayer p, ItemStack s) {
        if (!ready(p, s, COST[4])) return;
        int hz = freq(s);
        double r = 8 + 6 * calib(p);
        AABB area = new AABB(p.blockPosition()).inflate(r);
        for (var item : p.level().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, area)) {
            if (item.getItem().getItem() instanceof net.minecraft.world.item.BlockItem bi && Resonance.of(bi.getBlock()) == hz) {
                item.setPos(p.getX(), p.getY() + 0.2, p.getZ());
                item.setNoPickUpDelay();
            }
        }
        for (LivingEntity e : p.level().getEntitiesOfClass(LivingEntity.class, area, e -> e != p)) {
            if (Resonance.of(e.getType()) != hz) continue;
            Vec3 d = e.position().subtract(p.position()).normalize();
            e.knockback(1.2, d.x, d.z);                             // direcao invertida: vem para o jogador
            e.hurtMarked = true;
        }
        var hum = com.modtek.core.ModSounds.get("resonant_bell.ring");
        if (hum != null) p.level().playSound(null, p.blockPosition(), hum, SoundSource.PLAYERS, 0.8f, 0.4f + hz / 1000f);
    }

    @Override
    public boolean isFoil(ItemStack s) {""")

R = "powers/echo/EchoReelItem.java"
sub(R, 'MODES = {"impact", "mark"};', 'MODES = {"impact", "mark", "burst"};')
sub(R, """        } else {
            if (!pd.contains("ModTekMarkPos")) {""", """        } else if (mode(s) == 2) {                                              // pulso: a forca guardada vira onda
            float stored = pd.getFloat("ModTekImpact");
            if (stored <= 0) {
                sp.displayClientMessage(Component.translatable("message.modtek.reel.empty").withStyle(ChatFormatting.GRAY), true);
            } else {
                var area = new net.minecraft.world.phys.AABB(sp.blockPosition()).inflate(6);
                for (var e : level.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, area, e -> e != sp)) {
                    Vec3 d = e.position().subtract(sp.position()).normalize();
                    e.hurt(level.damageSources().playerAttack(sp), Math.min(16f, stored * 0.6f));
                    e.knockback(1.4, -d.x, -d.z);
                }
                pd.putFloat("ModTekImpact", 0);
                level.playSound(null, sp.blockPosition(), SoundEvents.WARDEN_SONIC_BOOM, SoundSource.PLAYERS, 0.6f, 1.3f);
                ((ServerLevel) level).sendParticles(ModParticles.DATA_PIXEL.get(), sp.getX(), sp.getY() + 1, sp.getZ(), 60, 2.5, .8, 2.5, 0.1);
            }
        } else {
            if (!pd.contains("ModTekMarkPos")) {""")
sub(R, "if (mode(s) == 0) {\n            float stored", "if (mode(s) == 0) {\n            float stored")

N = "robotics/AiAndroidEntity.java"
sub(N, "MODE_FARM = 3, MODE_WORKER = 4;", "MODE_FARM = 3, MODE_WORKER = 4, MODE_LUMBER = 5, MODES = 6;")
sub(N, "int clamped = Math.floorMod(next, 5);", "int clamped = Math.floorMod(next, MODES);")
sub(N, "clamped == MODE_FARM || clamped == MODE_WORKER) {", "clamped == MODE_FARM || clamped == MODE_WORKER || clamped == MODE_LUMBER) {")
sub(N, "int next = (mode() + 1) % 5;", "int next = (mode() + 1) % MODES;")
sub(N, 'case MODE_WORKER -> "OPERÁRIO";', 'case MODE_WORKER -> "OPERÁRIO";\n            case MODE_LUMBER -> "LENHADOR";')
sub(N, "        } else if (mode() == MODE_SENTINEL) {\n", """        } else if (mode() == MODE_LUMBER) {
            collectNearbyDrops(null);
            if (tickCount % chip.workIntervalTicks() == 0) {
                chopNearbyLog();
                depositToNearbyContainer();
            }
        } else if (mode() == MODE_SENTINEL) {
""")
sub(N, """    /** Descarrega itens da mochila""", """    /** Corta um tronco de arvore natural (com folhas perto) num raio de 6; construcoes de madeira ficam em paz. */
    public boolean chopNearbyLog() {
        if (!(level() instanceof ServerLevel sl)) return false;
        BlockPos center = anchor != null ? anchor : blockPosition();
        for (BlockPos p : BlockPos.betweenClosed(center.offset(-6, -1, -6), center.offset(6, 10, 6))) {
            var st = sl.getBlockState(p);
            if (!st.is(net.minecraft.tags.BlockTags.LOGS) || !nearLeaves(sl, p)
                    || !com.modtek.core.machine.Protection.canBreak(sl, p, st, ownerUuid())) continue;
            java.util.List<ItemStack> drops = net.minecraft.world.level.block.Block.getDrops(st, sl, p, null, this, ItemStack.EMPTY);
            sl.destroyBlock(p, false, this);
            for (ItemStack d : drops) {
                ItemStack rem = addToBackpack(d);
                if (!rem.isEmpty()) spawnAtLocation(rem);
            }
            setEnergy(energy() - Math.max(1, Math.round(60 * personality().feDrainMultiplier())));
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

    /** Descarrega itens da mochila""")
sub("robotics/AndroidMenu.java", "id >= 0 && id < 5 &&", "id >= 0 && id < AiAndroidEntity.MODES &&")
C = "robotics/client/AndroidScreen.java"
sub(C, "// 5 clickable mode buttons\n        for (int i = 0; i < 5; i++) {\n            int bx = 7 + i * 33;", "// 6 clickable mode buttons\n        for (int i = 0; i < AiAndroidEntity.MODES; i++) {\n            int bx = 7 + i * 28;")
sub(C, "i == 3 || i == 4 ? AMBAR : CIANO", "i >= 3 ? AMBAR : CIANO")
sub(C, "button(g, x + bx, y + 44, 31, 13, mode == i, in(mx, my, bx, 44, 31, 13), col);", "button(g, x + bx, y + 44, 26, 13, mode == i, in(mx, my, bx, 44, 26, 13), col);")
sub(C, "x + bx + 15, y + 48, TEXTO, .42f", "x + bx + 13, y + 48, TEXTO, .36f")
sub(C, "for (int i = 0; i < 5; i++) {\n                int bx = 7 + i * 33;\n                if (in(mx, my, bx, 44, 31, 13)) {", "for (int i = 0; i < AiAndroidEntity.MODES; i++) {\n                int bx = 7 + i * 28;\n                if (in(mx, my, bx, 44, 26, 13)) {")

# ---- receitas novas do Torno e do Corte (so combinacoes material+perfil ainda livres)
used = set()
for f in glob.glob(D + "/recipes/*/*.json"):
    d = json.load(open(f, encoding="utf-8"))
    if d.get("type") in ("modtek:lathe", "modtek:arc_cutting"):
        used.add((d["type"], json.dumps(d["input"], sort_keys=True), d["profile"]))


def shape(folder, kind, name, inp, profile, result, count, time, tier=1, scrap="metal_shavings"):
    key = ("modtek:" + kind, json.dumps(ing(inp), sort_keys=True), profile)
    assert key not in used, (name, key)
    used.add(key)
    wj(D + "/recipes/%s/%s.json" % (folder, name), {"type": "modtek:" + kind, "input": ing(inp), "count": 1, "profile": profile, "tier": tier,
       "time": time, "result": {"item": ing(result)["item"], "count": count}, "byproduct": {"item": "modtek:" + scrap}, "chance": 0.3})


shape("lathe", "lathe", "brass_rod", "#forge:ingots/brass", "shaft", "minecraft:lightning_rod", 2, 8)
shape("lathe", "lathe", "copper_screw", "#forge:ingots/copper", "thread", "micrometric_screw", 1, 8)
shape("lathe", "lathe", "bronze_bushing", "#forge:ingots/bronze", "bushing", "conductive_bushing", 3, 6)
shape("lathe", "lathe", "gold_pin", "#forge:ingots/gold", "pin", "contact_pin", 6, 5)
shape("lathe", "lathe", "titanium_housing", "#forge:ingots/titanium", "housing", "instrument_housing", 3, 14, 2)
shape("arc_cutting", "arc_cutting", "gold_strip", "#forge:ingots/gold", "strips", "copper_contact_strip", 8, 5, 1, "metal_scrap")
shape("arc_cutting", "arc_cutting", "brass_grille", "#forge:ingots/brass", "perforated", "steel_vent_grille", 2, 8, 1, "metal_scrap")
shape("arc_cutting", "arc_cutting", "bronze_panel", "#forge:ingots/bronze", "cabinet", "server_panel", 2, 10, 1, "metal_scrap")

# ---- injecoes no survival (item 16)
bench("injection_artillery", ["GHG", "PXP", "GSG"], dict(G="borosilicate_glass", H="instrument_housing", P="contact_pin", X="exotic_isotope", S="champagne_gold_ingot"))
bench("injection_warrior", ["GHG", "PXP", "GSG"], dict(G="borosilicate_glass", H="hardened_shaft", P="micrometric_screw", X="exotic_isotope", S="titanium_ingot"))

lang({
    "item.modtek.prism_gauntlet.mode.stairs": ("Modo: Escada de Luz", "Mode: Light Stairs"),
    "item.modtek.prism_gauntlet.mode.dome": ("Modo: Domo", "Mode: Dome"),
    "item.modtek.tuning_fork.mode.pull": ("Modo: Atrair", "Mode: Attract"),
    "item.modtek.echo_reel.mode.burst": ("Modo: Pulso de impacto", "Mode: Impact burst"),
    "message.modtek.reel.empty": ("Nenhum impacto guardado", "No stored impact"),
})
