package gladiatorrenewed.content;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.json.JSONObject;

/** One arena fight as data: who you fight, in how many waves, with which rules and allies, for what pay. */
public final class BattleSpec {

    public enum Category { BOUNTY, BOSS, ENDLESS, FLEET, ABYSS, RIDICULOUS }

    /** Bounty kinds: a plain bounty, a Pitched Challenge battle (own fleet + rule set), a Pilot Test Challenge (given ships + rule set). */
    public static final String KIND_BOUNTY = "bounty";
    public static final String KIND_PITCHED = "pitched";
    public static final String KIND_PILOT = "pilot";

    public final String id;
    public final Category category;
    public final String name;
    public final String captainName;
    public final String source;
    public final String faction;
    public final List<String> requiresMods;
    public final String kind;
    public final String difficulty;
    public final String description;
    public final String greeting;
    public final List<WaveSpec> waves;
    public final List<ShipEntry> allies;
    public final List<ShipEntry> pilot;
    public final RuleSet rules;
    public final int credits;
    public final List<DropEntry> drops;
    public final List<ItemEntry> items;
    public final List<String> prizes;
    public final List<String> unlockHulls;
    public final List<String> unlockFlags;
    public final List<String> unlockSkills;
    public final boolean heat;
    /** A wave run (Endless Battle): a retreat ends the run as a win, pay follows the highest wave beaten. */
    public final boolean waveRun;
    /** No enemy ship of this fight can be recovered. */
    public final boolean noRecovery;
    /** Ridiculous Wave Mode: every enemy is refitted with exotic weapons, S-mods and a strong captain. */
    public final boolean ridiculous;

    public BattleSpec(String id, Category category, String name, String captainName, String source, String faction,
                      List<String> requiresMods, String kind, String difficulty, String description, String greeting,
                      List<WaveSpec> waves, List<ShipEntry> allies, List<ShipEntry> pilot, RuleSet rules, int credits,
                      List<DropEntry> drops, List<ItemEntry> items, List<String> prizes, List<String> unlockHulls,
                      List<String> unlockFlags, List<String> unlockSkills, boolean heat, boolean waveRun,
                      boolean noRecovery, boolean ridiculous) {
        this.id = id;
        this.category = category;
        this.name = name;
        this.captainName = captainName;
        this.source = source;
        this.faction = faction;
        this.requiresMods = Collections.unmodifiableList(requiresMods);
        this.kind = kind;
        this.difficulty = difficulty;
        this.description = description;
        this.greeting = greeting;
        this.waves = Collections.unmodifiableList(waves);
        this.allies = Collections.unmodifiableList(allies);
        this.pilot = Collections.unmodifiableList(pilot);
        this.rules = rules;
        this.credits = credits;
        this.drops = Collections.unmodifiableList(drops);
        this.items = Collections.unmodifiableList(items);
        this.prizes = Collections.unmodifiableList(prizes);
        this.unlockHulls = Collections.unmodifiableList(unlockHulls);
        this.unlockFlags = Collections.unmodifiableList(unlockFlags);
        this.unlockSkills = Collections.unmodifiableList(unlockSkills);
        this.heat = heat;
        this.waveRun = waveRun;
        this.noRecovery = noRecovery;
        this.ridiculous = ridiculous;
    }

    public static BattleSpec from(JSONObject o, Category category) {
        List<WaveSpec> waves = new ArrayList<>();
        for (JSONObject w : Json.objects(o, "waves")) waves.add(WaveSpec.from(w));
        List<ShipEntry> allies = ships(o, "allies");
        List<ShipEntry> pilot = ships(o, "pilot");
        List<DropEntry> drops = new ArrayList<>();
        for (JSONObject d : Json.objects(o, "drops")) drops.add(DropEntry.from(d));
        List<ItemEntry> items = new ArrayList<>();
        for (JSONObject i : Json.objects(o, "items")) items.add(ItemEntry.from(i));
        JSONObject unlock = o.optJSONObject("unlock");
        String kind = Json.str(o, "kind", KIND_BOUNTY);
        return new BattleSpec(
                Json.str(o, "id", null),
                category,
                Json.str(o, "name", "Unnamed fight"),
                Json.str(o, "captain", null),
                Json.str(o, "source", null),
                Json.str(o, "faction", "pirates"),
                Json.strings(o, "requiresMods"),
                kind,
                Json.str(o, "difficulty", null),
                Json.str(o, "description", ""),
                Json.str(o, "greeting", null),
                waves, allies, pilot,
                RuleSet.from(o.optJSONObject("rules")),
                Json.integer(o, "credits", 0),
                drops, items,
                Json.strings(o, "prizes"),
                Json.strings(unlock, "hulls"),
                Json.strings(unlock, "flags"),
                Json.strings(unlock, "skills"),
                Json.bool(o, "heat", category == Category.BOSS),
                Json.bool(o, "waveRun", category == Category.ENDLESS),
                Json.bool(o, "noRecovery", false),
                false);
    }

    private static List<ShipEntry> ships(JSONObject o, String key) {
        List<ShipEntry> out = new ArrayList<>();
        for (JSONObject s : Json.objects(o, key)) out.add(ShipEntry.from(s));
        return out;
    }

    public boolean isPilotTest() {
        return !pilot.isEmpty();
    }

    /** The menu line name: "Captain (fight name)" for bounties with a captain, else the fight name. */
    public String title() {
        return name;
    }

    /** A copy with other waves (Endless runs resolve "random" factions per run). */
    public BattleSpec withWaves(List<WaveSpec> newWaves) {
        return new BattleSpec(id, category, name, captainName, source, faction, requiresMods, kind, difficulty,
                description, greeting, newWaves, allies, pilot, rules, credits, drops, items, prizes, unlockHulls,
                unlockFlags, unlockSkills, heat, waveRun, noRecovery, ridiculous);
    }

    /** A copy with another rule set (boss heat). */
    public BattleSpec withRules(RuleSet newRules) {
        return new BattleSpec(id, category, name, captainName, source, faction, requiresMods, kind, difficulty,
                description, greeting, waves, allies, pilot, newRules, credits, drops, items, prizes, unlockHulls,
                unlockFlags, unlockSkills, heat, waveRun, noRecovery, ridiculous);
    }
}
