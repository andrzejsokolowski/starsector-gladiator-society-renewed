package gladiatorrenewed.content;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.json.JSONObject;

/**
 * One wave of enemies: listed ships and generated groups. The first wave starts the fight.
 *
 * <p>carry: unique prize weapons mounted on ships of this wave, which drop when those ships are beaten.
 * clearAll: the next wave waits until no enemy ship is left on the field (Omega ships split into smaller ones when
 * destroyed). requiresMod and fallback: the wave used when a mod or a listed ship is missing (Endless and
 * Ridiculous waves).</p>
 */
public final class WaveSpec {

    public final String name;
    public final List<ShipEntry> ships;
    public final List<GroupEntry> groups;
    public final List<String> carry;
    public final boolean clearAll;
    public final String requiresMod;
    public final WaveSpec fallback;

    public WaveSpec(String name, List<ShipEntry> ships, List<GroupEntry> groups, List<String> carry, boolean clearAll,
                    String requiresMod, WaveSpec fallback) {
        this.name = name;
        this.ships = Collections.unmodifiableList(ships);
        this.groups = Collections.unmodifiableList(groups);
        this.carry = Collections.unmodifiableList(carry);
        this.clearAll = clearAll;
        this.requiresMod = requiresMod;
        this.fallback = fallback;
    }

    public WaveSpec(String name, List<ShipEntry> ships, List<GroupEntry> groups) {
        this(name, ships, groups, Collections.<String>emptyList(), false, null, null);
    }

    public static WaveSpec from(JSONObject o) {
        List<ShipEntry> ships = new ArrayList<>();
        for (JSONObject s : Json.objects(o, "ships")) ships.add(ShipEntry.from(s));
        List<GroupEntry> groups = new ArrayList<>();
        for (JSONObject g : Json.objects(o, "generated")) groups.add(GroupEntry.from(g));
        JSONObject fb = o.optJSONObject("fallback");
        return new WaveSpec(Json.str(o, "name", null), ships, groups, Json.strings(o, "carry"),
                Json.bool(o, "clearAll", false), Json.str(o, "requiresMod", null), fb == null ? null : from(fb));
    }

    /** The same wave with other ships, groups and name; carry and clearAll stay. */
    public WaveSpec with(String newName, List<ShipEntry> newShips, List<GroupEntry> newGroups) {
        return new WaveSpec(newName, newShips, newGroups, carry, clearAll, null, null);
    }

    public boolean isEmpty() {
        return ships.isEmpty() && groups.isEmpty();
    }
}
