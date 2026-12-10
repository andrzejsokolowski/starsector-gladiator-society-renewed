package gladiatorrenewed.content;

import org.json.JSONObject;

/**
 * A vanilla drop group (data/campaign/procgen/drop_groups.csv) on the enemy fleet, rolled by the game's own
 * loot code after the fight: "chances" for a random drop, or "value" for a drop worth that many credits.
 */
public final class DropEntry {

    public final String group;
    public final int chances;
    public final int value;

    public DropEntry(String group, int chances, int value) {
        this.group = group;
        this.chances = chances;
        this.value = value;
    }

    public static DropEntry from(JSONObject o) {
        return new DropEntry(Json.str(o, "group", null), Json.integer(o, "chances", 0), Json.integer(o, "value", 0));
    }
}
