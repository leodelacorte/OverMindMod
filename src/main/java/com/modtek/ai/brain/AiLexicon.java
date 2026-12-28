package com.modtek.ai.brain;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.modtek.ModTek;
import com.modtek.ai.AiWords;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraftforge.registries.ForgeRegistries;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Nomes dos itens do mod em portugues e ingles, lidos dos arquivos de idioma do proprio mod (um servidor dedicado so
 * carrega o ingles). Acha o item que a frase cita, mesmo com plural, nome incompleto ou erro de digitacao.
 */
public final class AiLexicon {
    /** Palavras que nao dizem qual e o item. */
    static final Set<String> FILLER = new HashSet<>(List.of(("a o as os um uma uns umas de da do das dos no na nos nas em com para pra pro pros pras por ao e eu me mim meu minha meus minhas voce ia se "
            + "que isso esse essa este esta favor ai la aqui agora ja so mais muito bem tambem entao mano cara the an of to for my i you it is are in on and please now "
            + "fazer faz faco construir construo montar monto criar cria fabricar craftar craft conseguir consigo obter receita recipe make build get precisa preciso precisar falta faltam faltando "
            + "quanto quantos quantas quanta quero tenho tem ter material materiais item peca do can how what need serve uso usar").split(" ")));
    private static final Map<String, String> ALIAS = new HashMap<>();

    static {
        String[] a = {"acelerador", "accelerator_controller", "accelerator", "accelerator_controller", "acelerador particula", "accelerator_controller", "reator", "arc_reactor_controller",
                "reactor", "arc_reactor_controller", "reator arco", "arc_reactor_controller", "arc reactor", "arc_reactor_controller", "supercritico", "supercritical_controller",
                "supercritica", "supercritical_controller", "camara supercritica", "supercritical_controller", "eletroquimica", "electrochem_controller", "usina eletroquimica", "electrochem_controller",
                "torre cristalizacao", "crystallizer_controller", "cristalizador", "crystallizer_controller", "turbina", "wind_turbine", "turbine", "wind_turbine", "peltier", "peltier_generator",
                "piezo", "piezo_generator", "gerador piezo", "piezo_generator", "rack", "datacenter_rack", "servidor", "datacenter_rack", "server", "datacenter_rack", "pc", "pc_case_standard",
                "computador", "pc_case_standard", "computer", "pc_case_standard", "gabinete", "pc_case_standard", "androide", "android_chassis", "android", "android_chassis", "drone", "drone_dock",
                "quarry", "laser_quarry", "mineradora", "laser_quarry", "nobreak", "datacenter_ups", "ups", "datacenter_ups", "bateria", "energy_cube_t1", "battery", "energy_cube_t1",
                "latao", "brass_ingot", "brass", "brass_ingot", "aco", "carbon_steel_ingot", "aco carbono", "carbon_steel_ingot", "steel", "carbon_steel_ingot", "bronze", "bronze_ingot",
                "titanio", "titanium_ingot", "titanium", "titanium_ingot", "silicio", "silicon", "zinco", "zinc_ingot", "zinc", "zinc_ingot", "estanho", "tin_ingot", "tin", "tin_ingot",
                "liga titanio", "titanium_silicon_ingot", "liga latao", "brass_ingot", "liga bronze", "bronze_ingot", "liga aco", "carbon_steel_ingot", "terminal", "ai_terminal",
                "camera", "security_camera", "chave", "engineering_wrench", "wrench", "engineering_wrench", "forno", "induction_furnace", "furnace", "induction_furnace", "torno", "cnc_lathe",
                "lathe", "cnc_lathe", "rolamento", "axial_bearing_t1", "bearing", "axial_bearing_t1", "monitor", "pc_monitor", "placa mae", "motherboard_item", "motherboard", "motherboard_item",
                "criogenia", "cryo_plant", "sintetizador", "matter_synthesizer", "bancada", "engineering_workbench", "fibra", "fiber_optic_cable", "cabo energia", "energy_cable", "cabo rede", "network_cable",
                "cubo energia", "energy_cube_t1", "imas", "accelerator_supermagnet", "superima", "accelerator_supermagnet"};
        for (int i = 0; i < a.length; i += 2) ALIAS.put(a[i], a[i + 1]);
    }

    private record Name(Item item, List<String> words) {}

    public record Match(List<Item> items, int quantity) {
        public boolean none() { return items.isEmpty(); }
    }

    private static JsonObject pt, en;
    private static List<Name> names;
    private static Map<String, Integer> howMany;

    private AiLexicon() {}

    private static JsonObject read(String lang) {
        try (var in = AiLexicon.class.getResourceAsStream("/assets/" + ModTek.MOD_ID + "/lang/" + lang + ".json")) {
            return in == null ? new JsonObject() : JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (Exception e) {
            return new JsonObject();
        }
    }

    private static synchronized void load() {
        if (names != null) return;
        pt = read("pt_br");
        en = read("en_us");
        List<Name> list = new ArrayList<>();
        Map<String, Integer> count = new HashMap<>();
        for (Item i : ForgeRegistries.ITEMS) {
            var id = ForgeRegistries.ITEMS.getKey(i);
            if (id == null || !id.getNamespace().equals(ModTek.MOD_ID) || i == Items.AIR) continue;
            for (JsonObject o : List.of(pt, en)) {
                if (!o.has(i.getDescriptionId())) continue;
                List<String> w = words(AiWords.normalize(o.get(i.getDescriptionId()).getAsString().replace("₂", "2")));
                if (w.isEmpty()) continue;
                list.add(new Name(i, w));
                for (String s : new HashSet<>(w)) count.merge(s, 1, Integer::sum);
            }
        }
        howMany = count;
        names = list;
    }

    /** Nome normalizado de uma chave de traducao, nos dois idiomas. */
    public static String both(String key) {
        load();
        return (pt.has(key) ? AiWords.normalize(pt.get(key).getAsString()) : "") + " " + (en.has(key) ? AiWords.normalize(en.get(key).getAsString()) : "");
    }

    static Set<String> vocabulary() {
        load();
        return howMany.keySet();
    }

    static String singular(String w) {
        if (w.length() < 4 || !w.endsWith("s") || w.endsWith("ss")) return w;
        if (w.endsWith("oes")) return w.substring(0, w.length() - 3) + "ao";
        if (w.endsWith("ais")) return w.substring(0, w.length() - 2) + "l";
        if (w.endsWith("eis")) return w.substring(0, w.length() - 2) + "l";
        if (w.endsWith("res") || w.endsWith("zes")) return w.substring(0, w.length() - 2);
        if (w.endsWith("ns")) return w.substring(0, w.length() - 2) + "m";
        return w.substring(0, w.length() - 1);
    }

    static List<String> words(String normalized) {
        List<String> out = new ArrayList<>();
        for (String w : normalized.split(" ")) if (!w.isEmpty() && !FILLER.contains(w)) out.add(singular(w));
        return out;
    }

    private static double weight(String w) {
        return 1 / (1 + Math.log(Math.max(1, howMany.getOrDefault(w, 1))));
    }

    private static double alike(String asked, String name) {
        if (asked.equals(name)) return 1;
        if (asked.length() >= 4 && name.startsWith(asked)) return .9;
        int max = asked.length() >= 8 ? 2 : 1;
        return asked.length() >= 5 && AiUnderstanding.distance(asked, name) <= max ? .8 : 0;
    }

    /** O item (ou os empatados) que a frase cita; vazio se nenhum. O numero no comeco do pedido e a quantidade. */
    public static Match find(String text) {
        load();
        List<String> q = words(text);
        int amount = 1;
        if (q.size() > 1 && q.get(0).matches("\\d{1,2}")) amount = Math.max(1, Integer.parseInt(q.remove(0)));
        if (q.isEmpty()) return new Match(List.of(), 1);
        String alias = ALIAS.get(String.join(" ", q));
        if (alias != null) {
            Item i = ForgeRegistries.ITEMS.getValue(ModTek.id(alias));
            if (i != null && i != Items.AIR) return new Match(List.of(i), amount);
        }
        Map<Item, Double> best = new HashMap<>();
        double total = 0;
        for (String w : q) total += weight(w);
        for (Name n : names) {
            double asked = 0, named = 0, all = 0;
            for (String w : q) {
                double top = 0;
                for (String k : n.words) top = Math.max(top, alike(w, k));
                asked += top * weight(w);
            }
            if (asked / total < .6) continue;
            for (String k : n.words) {
                double top = 0;
                for (String w : q) top = Math.max(top, alike(w, k));
                named += top * weight(k);
                all += weight(k);
            }
            best.merge(n.item, .75 * asked / total + .25 * named / all, Math::max);
        }
        if (best.isEmpty()) return new Match(List.of(), amount);
        double top = best.values().stream().max(Comparator.naturalOrder()).orElse(0d);
        List<Item> out = best.entrySet().stream().filter(e -> e.getValue() >= top - .02)
                .sorted(Map.Entry.<Item, Double>comparingByValue().reversed().thenComparing(e -> Item.getId(e.getKey()))).map(Map.Entry::getKey).toList();
        return new Match(out, amount);
    }
}
