package gladiatorrenewed.content;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.apache.log4j.Logger;
import org.json.JSONObject;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.ModManagerAPI;

import gladiatorrenewed.Ids;

/**
 * Every arena fight, prize and pool, read once at game start from data/config/gsr/*.json. A fight whose mods are
 * missing, or which names a ship variant the game does not have, is left out (and logged), so a missing mod never
 * breaks the arena.
 */
public final class Catalog {

    private static final Logger LOG = Global.getLogger(Catalog.class);
    private static final String DIR = "data/config/gsr/";

    private static List<BattleSpec> bounties = Collections.emptyList();
    private static List<BattleSpec> bosses = Collections.emptyList();
    private static List<BattleSpec> fleetBattles = Collections.emptyList();
    private static List<BattleSpec> abyss = Collections.emptyList();
    private static EndlessConfig endless;
    private static Map<String, Prize> prizes = Collections.emptyMap();
    private static Map<String, List<ItemEntry>> pools = Collections.emptyMap();
    private static List<String> heatLadder = Collections.emptyList();

    private Catalog() {}

    public static void load() {
        bounties = loadFights("bounties.json", "bounties", BattleSpec.Category.BOUNTY);
        bosses = loadFights("bosses.json", "bosses", BattleSpec.Category.BOSS);
        fleetBattles = loadFights("fleet_battles.json", "battles", BattleSpec.Category.FLEET);
        abyss = loadFights("abyss.json", "fights", BattleSpec.Category.ABYSS);
        loadEndless();
        loadPrizes();
        loadHeat();
        LOG.info("Gladiator Society - Renewed: " + bounties.size() + " bounties, " + bosses.size() + " bosses, "
                + fleetBattles.size() + " fleet battles, " + abyss.size() + " abyss fights, "
                + (endless == null ? 0 : endless.waves.size()) + " endless waves, " + prizes.size() + " prizes");
    }

    public static List<BattleSpec> bounties() { return bounties; }
    public static List<BattleSpec> bosses() { return bosses; }
    public static List<BattleSpec> fleetBattles() { return fleetBattles; }
    public static List<BattleSpec> abyss() { return abyss; }
    public static EndlessConfig endless() { return endless; }
    public static Prize prize(String id) { return prizes.get(id); }
    public static Map<String, Prize> prizes() { return prizes; }
    public static List<ItemEntry> pool(String id) { List<ItemEntry> p = pools.get(id); return p == null ? Collections.<ItemEntry>emptyList() : p; }
    public static List<String> heatLadder() { return heatLadder; }

    public static BattleSpec find(BattleSpec.Category category, String id) {
        List<BattleSpec> list;
        switch (category) {
            case BOUNTY: list = bounties; break;
            case BOSS: list = bosses; break;
            case FLEET: list = fleetBattles; break;
            case ABYSS: list = abyss; break;
            default: return null;
        }
        for (BattleSpec s : list) if (s.id.equals(id)) return s;
        return null;
    }

    private static JSONObject read(String file) {
        try {
            return Global.getSettings().loadJSON(DIR + file, Ids.MOD_ID);
        } catch (Throwable t) {
            LOG.error("Gladiator Society - Renewed: could not read " + DIR + file, t);
            return null;
        }
    }

    private static List<BattleSpec> loadFights(String file, String key, BattleSpec.Category category) {
        JSONObject root = read(file);
        List<BattleSpec> out = new ArrayList<>();
        if (root == null) return out;
        for (JSONObject o : Json.objects(root, key)) {
            try {
                BattleSpec spec = BattleSpec.from(o, category);
                String problem = problem(spec);
                if (problem != null) {
                    LOG.info("Gladiator Society - Renewed: " + category + " " + spec.id + " left out: " + problem);
                    continue;
                }
                out.add(spec);
            } catch (Throwable t) {
                LOG.error("Gladiator Society - Renewed: a fight in " + file + " could not be read", t);
            }
        }
        return Collections.unmodifiableList(out);
    }

    /** Why a fight cannot be offered in this game, or null. */
    static String problem(BattleSpec spec) {
        if (spec.id == null) return "no id";
        for (String mod : spec.requiresMods) if (!modOn(mod)) return "needs mod " + mod;
        if (spec.waves.isEmpty() && spec.category != BattleSpec.Category.ENDLESS) return "no waves";
        for (WaveSpec w : spec.waves) {
            for (ShipEntry s : w.ships) if (!variantExists(s.variant)) return "no variant " + s.variant;
        }
        for (ShipEntry s : spec.allies) if (!variantExists(s.variant)) return "no ally variant " + s.variant;
        for (ShipEntry s : spec.pilot) if (!variantExists(s.variant)) return "no pilot variant " + s.variant;
        return null;
    }

    /** Whether a mod is on. "a|b" means either of them. Empty means no mod needed. */
    public static boolean modOn(String modId) {
        if (modId == null || modId.isEmpty()) return true;
        ModManagerAPI mods = Global.getSettings().getModManager();
        for (String one : modId.split("\\|")) {
            if (!one.trim().isEmpty() && mods.isModEnabled(one.trim())) return true;
        }
        return false;
    }

    public static boolean variantExists(String variant) {
        if (variant == null) return false;
        try {
            return Global.getSettings().doesVariantExist(variant);
        } catch (Throwable t) {
            return false;
        }
    }

    private static void loadEndless() {
        JSONObject root = read("endless.json");
        if (root == null) {
            endless = null;
            return;
        }
        List<String> factions = new ArrayList<>();
        for (JSONObject f : Json.objects(root, "factions")) {
            String id = Json.str(f, "id", null);
            if (id != null && modOn(Json.str(f, "requiresMod", null))) factions.add(id);
        }
        EndlessConfig config = EndlessConfig.from(root, factions);
        // Fixed ships of a missing mod: the wave falls back to its "fallback" entry, read here.
        List<WaveSpec> waves = new ArrayList<>();
        List<JSONObject> raw = Json.objects(root, "waves");
        for (int i = 0; i < config.waves.size(); i++) {
            WaveSpec wave = config.waves.get(i);
            JSONObject json = raw.get(i);
            boolean ok = modOn(Json.str(json, "requiresMod", null));
            for (ShipEntry s : wave.ships) if (!variantExists(s.variant)) ok = false;
            if (!ok) {
                JSONObject fallback = json.optJSONObject("fallback");
                wave = fallback == null ? new WaveSpec(wave.name, new ArrayList<ShipEntry>(), wave.groups) : WaveSpec.from(fallback);
                List<ShipEntry> kept = new ArrayList<>();
                for (ShipEntry s : wave.ships) if (variantExists(s.variant)) kept.add(s);
                wave = new WaveSpec(wave.name, kept, wave.groups);
            }
            waves.add(wave);
        }
        endless = new EndlessConfig(waves, factions, config.milestones, config.creditsPerWaveSquared,
                config.finalCredits, config.drops);
    }

    private static void loadPrizes() {
        JSONObject root = read("prizes.json");
        Map<String, Prize> map = new LinkedHashMap<>();
        Map<String, List<ItemEntry>> poolMap = new HashMap<>();
        if (root != null) {
            for (JSONObject o : Json.objects(root, "prizes")) {
                Prize p = Prize.from(o);
                if (p.id == null || p.item == null) continue;
                if (!modOn(p.item.requiresMod)) continue;
                map.put(p.id, p);
            }
            JSONObject poolsJson = root.optJSONObject("pools");
            if (poolsJson != null && poolsJson.names() != null) {
                for (int i = 0; i < poolsJson.names().length(); i++) {
                    String name = poolsJson.names().optString(i, null);
                    if (name == null) continue;
                    List<ItemEntry> entries = new ArrayList<>();
                    for (JSONObject e : Json.objects(poolsJson, name)) {
                        ItemEntry item = ItemEntry.from(e);
                        if (modOn(item.requiresMod)) entries.add(item);
                    }
                    poolMap.put(name, Collections.unmodifiableList(entries));
                }
            }
        }
        prizes = Collections.unmodifiableMap(map);
        pools = Collections.unmodifiableMap(poolMap);
    }

    private static void loadHeat() {
        JSONObject root = read("bosses.json");
        heatLadder = root == null ? Collections.<String>emptyList() : Collections.unmodifiableList(Json.strings(root, "heatLadder"));
    }
}
