package gladiatorrenewed.battle;

import java.util.HashMap;
import java.util.Map;

import org.json.JSONArray;
import org.json.JSONObject;

import com.fs.starfarer.api.Global;

import gladiatorrenewed.Ids;

/** Rule Book - Renewed rule names, read from its rules.csv when it is installed. */
final class RuleNames {

    private static Map<String, String> names;

    private RuleNames() {}

    static String name(String id) {
        if (names == null) load();
        String name = names.get(id);
        return name != null ? name : fallback(id);
    }

    private static void load() {
        names = new HashMap<>();
        if (!RuleBookBridge.ruleBookOn()) return;
        try {
            JSONArray rows = Global.getSettings().getMergedSpreadsheetDataForMod("id", "data/config/rulebook/rules.csv", Ids.RULEBOOK_ID);
            for (int i = 0; i < rows.length(); i++) {
                JSONObject row = rows.optJSONObject(i);
                if (row == null || row.isNull("id") || row.isNull("name")) continue;
                names.put(row.optString("id"), row.optString("name"));
            }
        } catch (Throwable t) {
            Global.getLogger(RuleNames.class).warn("Gladiator Society - Renewed: could not read Rule Book's rule names", t);
        }
    }

    private static String fallback(String id) {
        String s = id.startsWith("rbr_") ? id.substring(4) : id;
        StringBuilder sb = new StringBuilder();
        for (String part : s.split("_")) {
            if (part.isEmpty()) continue;
            if (sb.length() > 0) sb.append(' ');
            sb.append(Character.toUpperCase(part.charAt(0))).append(part.substring(1));
        }
        return sb.toString();
    }
}
