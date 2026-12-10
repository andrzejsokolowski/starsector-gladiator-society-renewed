package gladiatorrenewed.content;

import org.json.JSONObject;

/**
 * A unique prize, given the first time its fight is won in a save. Each prize also has an Achievements -
 * Renewed row ({@code gsr_prize_<id>}) so New Game Plus - Renewed can sell it in later saves.
 */
public final class Prize {

    public final String id;
    public final String name;
    public final String description;
    public final ItemEntry item;

    public Prize(String id, String name, String description, ItemEntry item) {
        this.id = id;
        this.name = name;
        this.description = description;
        this.item = item;
    }

    public static Prize from(JSONObject o) {
        JSONObject itemJson = o.optJSONObject("item");
        return new Prize(Json.str(o, "id", null), Json.str(o, "name", null), Json.str(o, "description", ""),
                itemJson == null ? null : ItemEntry.from(itemJson));
    }
}
