package gladiatorrenewed.content;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

import org.json.JSONObject;

/**
 * Rule Book - Renewed combat rules for one fight. "replace": the campaign's combat rules are off for the fight and
 * only these count (challenges). "add": these go on top of the campaign's own (boss heat).
 */
public final class RuleSet {

    public static final String REPLACE = "replace";
    public static final String ADD = "add";

    public final String mode;
    /** Rule id to level, in file order. */
    public final Map<String, Integer> rules;

    public RuleSet(String mode, Map<String, Integer> rules) {
        this.mode = REPLACE.equals(mode) ? REPLACE : ADD;
        this.rules = Collections.unmodifiableMap(new LinkedHashMap<>(rules));
    }

    public static RuleSet from(JSONObject o) {
        if (o == null) return null;
        return new RuleSet(Json.str(o, "mode", REPLACE), Json.intMap(o, "set"));
    }

    public boolean isEmpty() {
        return rules.isEmpty();
    }
}
