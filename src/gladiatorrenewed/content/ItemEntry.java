package gladiatorrenewed.content;

import org.json.JSONObject;

/**
 * A reward that goes on the loot screen, or a ship that joins the fleet.
 *
 * <p>type: weapon, fighter, commodity, special (id, optional data), ship_bp, weapon_bp, fighter_bp, modspec,
 * ship (a variant that joins the fleet), pool (one random entry of the named pool in prizes.json).</p>
 */
public final class ItemEntry {

    public final String type;
    public final String id;
    public final String data;
    public final int count;
    public final float chance;
    public final String requiresMod;

    public ItemEntry(String type, String id, String data, int count, float chance, String requiresMod) {
        this.type = type;
        this.id = id;
        this.data = data;
        this.count = Math.max(1, count);
        this.chance = chance;
        this.requiresMod = requiresMod;
    }

    public static ItemEntry from(JSONObject o) {
        return new ItemEntry(
                Json.str(o, "type", "weapon"),
                Json.str(o, "id", null),
                Json.str(o, "data", null),
                Json.integer(o, "count", 1),
                Json.number(o, "chance", 1f),
                Json.str(o, "requiresMod", null));
    }
}
