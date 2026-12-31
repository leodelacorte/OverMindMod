package com.modtek.factory;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.modtek.ai.AiWords;
import com.modtek.ai.brain.AiLexicon;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.Nullable;

/** O PC comanda os bracos: "faz 50 motores", "status da fabrica", "cancela a fabrica". So codigo local, por palavras. */
public final class FactoryOrders {
    public static final int RANGE = 32, MAX = 9999;
    private static final Pattern ORDER = Pattern.compile("\\b(?:quero|queria|preciso de|preciso|produza|produz|produzir|fabrique|fabrica|fabricar|faca|faz|fazer|i want|i need|make|produce|craft|build)\\s+(\\d{1,4}|um|uma|a|one)\\s+(?:de\\s+)?(.+?)\\W*$");
    private static final Pattern STATUS = Pattern.compile("^(?:(?:como (?:esta|vai|anda)|status d[ae]?) )?(?:a )?(?:fabrica|bracos|factory|arms)(?: status)?\\W*$");
    private static final Pattern CANCEL = Pattern.compile("\\b(?:cancela|cancelar|cancel|para|pare|stop)\\b.*\\b(?:fabrica|bracos|factory|arms)\\b");

    private static final Pattern STOCK = Pattern.compile("^(?:(?:como (?:esta|vai|anda)|status d[oe]?|ver|mostra) )?(?:o )?(?:meu )?(?:estoque|armazem|stock|warehouse)\\W*$");

    private static final Pattern WHY = Pattern.compile("\\b(?:por que|porque|por q|why)\\b.*\\b(?:fabrica|braco|bracos|linha|factory|arm|arms|line)\\b");

    private static final Pattern KNOWS = Pattern.compile("\\b(?:fabrica|cerebro|factory|brain)\\b.*\\b(?:sabe|aprendeu|aprende|knows?|learned|learnt)\\b|\\b(?:sabe|aprendeu|knows?|learned|learnt)\\b.*\\b(?:fabrica|cerebro|factory|brain)\\b");

    /** O que o Cerebro da Fabrica perto daqui ja aprendeu, ou null se nao ha nenhum ligado. */
    @Nullable
    private static List<Component> knows(ServerLevel level, BlockPos near) {
        FactoryBrainBlockEntity b = FactoryBrainBlockEntity.near(level, near);
        if (b == null) return null;
        List<Component> out = new ArrayList<>();
        out.add(Component.translatable("ai.modtek.factory.knows", b.known().size(), b.linked()));
        b.known().stream().limit(8).forEach(e -> {
            Item i = ForgeRegistries.ITEMS.getValue(e.getKey());
            if (i != null) out.add(Component.translatable("ai.modtek.factory.knows.item", i.getDescription(), FactoryBrainBlockEntity.levelName(FactoryBrainBlockEntity.levelOf(e.getValue())), e.getValue() / FactoryBrainBlockEntity.POINT));
        });
        return out;
    }

    private FactoryOrders() {}

    /** A IA aponta cada braco parado, onde esta e o motivo. */
    @Nullable
    private static List<Component> why(List<RobotArmBlockEntity> arms) {
        if (arms.isEmpty()) return null;
        List<Component> out = new ArrayList<>();
        for (RobotArmBlockEntity a : arms) {
            if (a.state() < 2 || out.size() >= 8) continue;
            BlockPos p = a.getBlockPos();
            out.add(Component.translatable("ai.modtek.factory.at", p.getX(), p.getY(), p.getZ(), a.report()));
        }
        if (out.isEmpty()) out.add(Component.translatable("ai.modtek.factory.fine", arms.size()));
        return out;
    }

    /** O que ha nos armazens por perto, ou null se nao ha nenhum. */
    @Nullable
    private static List<Component> stock(ServerLevel level, BlockPos near) {
        List<Component> out = new ArrayList<>();
        for (int x = (near.getX() - RANGE) >> 4; x <= (near.getX() + RANGE) >> 4; x++)
            for (int z = (near.getZ() - RANGE) >> 4; z <= (near.getZ() + RANGE) >> 4; z++) {
                var chunk = level.getChunkSource().getChunkNow(x, z);
                if (chunk == null) continue;
                for (BlockEntity be : chunk.getBlockEntities().values()) {
                    if (!(be instanceof WarehouseBlockEntity w) || near.distSqr(be.getBlockPos()) > RANGE * RANGE || out.size() > 20) continue;
                    var list = w.stock();
                    out.add(Component.translatable("ai.modtek.factory.stock", list.size(), w.inventories()));
                    list.stream().limit(8).forEach(e -> out.add(Component.literal(e.count() + "x ").append(e.item().getHoverName())));
                }
            }
        return out.isEmpty() ? null : out;
    }

    /** A resposta, ou null se a frase nao e sobre os bracos (ou nao ha braco por perto que atenda). */
    @Nullable
    public static List<Component> hear(ServerLevel level, BlockPos near, String raw, int version) {
        String t = Normalizer.normalize(raw.toLowerCase(Locale.ROOT), Normalizer.Form.NFD).replaceAll("\\p{M}", "").trim();
        boolean rate = t.contains("por minuto") || t.contains("por min") || t.contains("per minute");
        boolean cancel = CANCEL.matcher(t).find(), status = !cancel && STATUS.matcher(t).find();
        if (STOCK.matcher(t).find()) return stock(level, near);
        if (KNOWS.matcher(t).find()) return knows(level, near);
        if (WHY.matcher(t).find()) return why(arms(level, near));
        Matcher m = ORDER.matcher(t);
        boolean asked = !cancel && !status && !rate && m.find();
        if (!asked && !cancel && !status) return null;
        List<RobotArmBlockEntity> arms = arms(level, near);
        if (arms.isEmpty()) return null;
        if (cancel) {
            arms.forEach(RobotArmBlockEntity::cancel);
            return List.of(Component.translatable("ai.modtek.factory.cancel", arms.size()));
        }
        if (status) return report(arms);
        List<Item> found = new ArrayList<>(vanilla(AiWords.normalize(m.group(2))));
        if (found.isEmpty()) found.addAll(AiLexicon.find(AiWords.normalize(m.group(2))).items());
        String n = m.group(1);
        int want = Math.min(MAX, Character.isDigit(n.charAt(0)) ? Integer.parseInt(n) : 1);
        for (Item item : found) {
            List<Component> out = order(level, arms, item, want);
            if (out == null) continue;
            int boost = version >= 4 ? 2 : version >= 2 ? 1 : 0;                       // IA melhor, fabrica mais rapida
            if (boost > 0) {
                arms.stream().filter(a -> a.quota() > 0).forEach(a -> a.boost(boost));
                out = new ArrayList<>(out);
                out.add(Component.translatable("ai.modtek.factory.boost", boost * 50));
            }
            return out;
        }
        return null;
    }

    /** Itens do jogo base em portugues (o servidor so conhece os nomes em ingles). */
    private static final String PT = "balde:bucket,tocha:torch,bau:chest,funil:hopper,trilho:rail,pistao:piston,pao:bread,vidraca:glass_pane,"
            + "escada:ladder,graveto:stick,papel:paper,livro:book,flecha:arrow,fornalha:furnace,bancada:crafting_table,barril:barrel,"
            + "lanterna:lantern,corrente:chain,balista:crossbow,arco:bow,escudo:shield,tesoura:shears,relogio:clock,bussola:compass,"
            + "carrinho:minecart,observador:observer,ejetor:dropper,liberador:dispenser,repetidor:repeater,comparador:comparator,alavanca:lever,"
            + "barra de ferro:iron_bars,porta de ferro:iron_door,bloco de ferro:iron_block,bigorna:anvil,caldeirao:cauldron,tnt:tnt,cama:white_bed";

    /** Nome em portugues do jogo base, ou o nome em ingles de qualquer item; vazio se nenhum. */
    private static List<Item> vanilla(String asked) {
        String one = asked.endsWith("oes") ? asked.substring(0, asked.length() - 3) + "ao" : asked.endsWith("s") ? asked.substring(0, asked.length() - 1) : asked;
        for (String pair : PT.split(",")) {
            String[] p = pair.split(":");
            if (p[0].equals(asked) || p[0].equals(one)) return List.of(ForgeRegistries.ITEMS.getValue(new ResourceLocation(p[1])));
        }
        for (Item i : ForgeRegistries.ITEMS) {
            String name = AiWords.normalize(i.getDescription().getString());
            if (name.equals(asked) || name.equals(one)) return List.of(i);
        }
        return List.of();
    }

    /** Primeiro os bracos de linha que ja fazem o item (e as etapas antes dele); senao, divide entre os livres. */
    @Nullable
    private static List<Component> order(ServerLevel level, List<RobotArmBlockEntity> arms, Item item, int want) {
        java.util.Map<Item, Integer> need = new java.util.HashMap<>();
        need.put(item, want);
        for (int i = LineRecipes.ALL.size() - 1; i >= 0; i--) {                         // quem consome vem depois de quem produz
            LineRecipes.Step r = LineRecipes.ALL.get(i);
            Integer n = need.get(r.resultItem());
            if (n == null || arms.stream().noneMatch(a -> a.step() == r)) continue;
            need.merge(r.baseItem(), n, Integer::sum);
            need.merge(r.partItem(), n * r.count(), Integer::sum);                      // peca tambem feita na linha
        }
        int line = 0;
        for (RobotArmBlockEntity a : arms) {
            LineRecipes.Step r = a.step();
            Integer n = r != null ? need.get(r.resultItem()) : a.craft().is(item) && !a.pc() ? Integer.valueOf(want) : null;
            if (n == null) continue;
            a.order(null, n);
            line++;
        }
        Component name = item.getDescription();
        if (line > 0) return List.of(Component.translatable("ai.modtek.factory.line", want, name, line));
        var crafts = Recipes.of(level, item);
        List<RobotArmBlockEntity> free = arms.stream().filter(RobotArmBlockEntity::pc).filter(a -> a.quota() <= 0 || a.craft().isEmpty()).toList();
        if (crafts.isEmpty()) return null;
        if (free.isEmpty()) return List.of(Component.translatable("ai.modtek.factory.no_arm", name));
        int per = crafts.get(0).result().getCount(), batches = (want + per - 1) / per, used = Math.min(free.size(), batches);
        for (int i = 0; i < used; i++) free.get(i).order(item, (batches / used + (i < batches % used ? 1 : 0)) * per);
        return List.of(Component.translatable("ai.modtek.factory.craft", batches * per, name, used));
    }

    private static List<Component> report(List<RobotArmBlockEntity> arms) {
        List<Component> out = new ArrayList<>();
        long working = arms.stream().filter(a -> a.state() == 1).count(), stuck = arms.stream().filter(a -> a.state() >= 2).count();
        out.add(Component.translatable("ai.modtek.factory.status", arms.size(), working, stuck));
        arms.stream().filter(a -> a.quota() > 0).limit(6).forEach(a -> out.add(a.report()));
        return out;
    }

    private static List<RobotArmBlockEntity> arms(ServerLevel level, BlockPos near) {
        List<RobotArmBlockEntity> out = new ArrayList<>();
        for (int x = (near.getX() - RANGE) >> 4; x <= (near.getX() + RANGE) >> 4; x++)
            for (int z = (near.getZ() - RANGE) >> 4; z <= (near.getZ() + RANGE) >> 4; z++) {
                var chunk = level.getChunkSource().getChunkNow(x, z);
                if (chunk == null) continue;
                for (BlockEntity be : chunk.getBlockEntities().values())
                    if (be instanceof RobotArmBlockEntity a && near.distSqr(be.getBlockPos()) <= RANGE * RANGE) out.add(a);
            }
        return out;
    }
}
