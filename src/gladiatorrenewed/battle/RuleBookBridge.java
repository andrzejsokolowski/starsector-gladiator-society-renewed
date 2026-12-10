package gladiatorrenewed.battle;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.fs.starfarer.api.Global;

import gladiatorrenewed.Ids;
import gladiatorrenewed.Settings;
import gladiatorrenewed.content.Catalog;
import gladiatorrenewed.content.RuleSet;

/**
 * The contract with Rule Book - Renewed 2.2.0 or newer: sector memory {@code $rbr_battleRules}, a string
 * {@code "<mode>;<rule id>=<level>;..."} with mode {@code replace} or {@code add}. Rule Book reads it only in
 * combat and in its pre-battle preparation, and only for rules of its Combat section; it never writes the
 * campaign's own picks. Gladiator sets it just before an arena encounter opens and clears it when the encounter
 * ends and on every game load. Never rename the key or change the format: Rule Book reads it by name.
 */
public final class RuleBookBridge {

    private RuleBookBridge() {}

    public static boolean ruleBookOn() {
        return Catalog.modOn(Ids.RULEBOOK_ID);
    }

    public static void set(RuleSet rules) {
        if (rules == null || rules.isEmpty() || !ruleBookOn()) {
            clear();
            return;
        }
        StringBuilder sb = new StringBuilder(rules.mode);
        for (Map.Entry<String, Integer> e : rules.rules.entrySet()) {
            if (e.getValue() == null || e.getValue() <= 0) continue;
            sb.append(';').append(e.getKey()).append('=').append(e.getValue());
        }
        // One day: no game time passes during an encounter or a battle, so it lasts the fight and can never
        // outlive it, even if the game stops in between. Rule Book also ignores it outside a battle.
        Global.getSector().getMemoryWithoutUpdate().set(Ids.RULEBOOK_BATTLE_RULES, sb.toString(), 1f);
    }

    public static void clear() {
        if (Global.getSector() != null) Global.getSector().getMemoryWithoutUpdate().unset(Ids.RULEBOOK_BATTLE_RULES);
    }

    /** Heat steps for a boss after {@code wins} wins (0 without Rule Book or with the setting off). */
    public static int heatSteps(int wins) {
        if (!Settings.heat || !ruleBookOn() || Catalog.heatLadder().isEmpty()) return 0;
        return Math.min(Settings.heatMaxSteps, wins / Math.max(1, Settings.heatWinsPerStep));
    }

    /** The heat rules for {@code steps}: each step raises the next rule of the ladder by one level, to at most 3. */
    public static RuleSet heatRules(int steps) {
        List<String> ladder = Catalog.heatLadder();
        Map<String, Integer> set = new LinkedHashMap<>();
        if (steps <= 0 || ladder.isEmpty()) return new RuleSet(RuleSet.ADD, set);
        int maxSteps = ladder.size() * 3;
        for (int s = 0; s < Math.min(steps, maxSteps); s++) {
            String rule = ladder.get(s % ladder.size());
            Integer level = set.get(rule);
            set.put(rule, level == null ? 1 : level + 1);
        }
        return new RuleSet(RuleSet.ADD, set);
    }

    /** The rule set, merged: the spec's own rules plus heat (heat raises a rule the spec already has). */
    public static RuleSet merge(RuleSet own, RuleSet heat) {
        if (heat == null || heat.isEmpty()) return own;
        if (own == null || own.isEmpty()) return heat;
        Map<String, Integer> set = new LinkedHashMap<>(own.rules);
        for (Map.Entry<String, Integer> e : heat.rules.entrySet()) {
            Integer level = set.get(e.getKey());
            set.put(e.getKey(), Math.min(3, (level == null ? 0 : level) + e.getValue()));
        }
        return new RuleSet(own.mode, set);
    }

    /** Lines for the fight's detail page: "Rule name level". Rule names come from Rule Book's CSV. */
    public static List<String> describe(RuleSet rules) {
        List<String> out = new ArrayList<>();
        if (rules == null) return out;
        for (Map.Entry<String, Integer> e : rules.rules.entrySet()) {
            out.add(RuleNames.name(e.getKey()) + " " + roman(e.getValue()));
        }
        return out;
    }

    static String roman(int level) {
        switch (level) {
            case 1: return "I";
            case 2: return "II";
            case 3: return "III";
            case 4: return "(golden)";
            default: return String.valueOf(level);
        }
    }
}
