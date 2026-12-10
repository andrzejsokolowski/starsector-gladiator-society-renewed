package gladiatorrenewed.content;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.json.JSONObject;

/** One wave of enemies: listed ships and generated groups. The first wave starts the fight. */
public final class WaveSpec {

    public final String name;
    public final List<ShipEntry> ships;
    public final List<GroupEntry> groups;

    public WaveSpec(String name, List<ShipEntry> ships, List<GroupEntry> groups) {
        this.name = name;
        this.ships = Collections.unmodifiableList(ships);
        this.groups = Collections.unmodifiableList(groups);
    }

    public static WaveSpec from(JSONObject o) {
        List<ShipEntry> ships = new ArrayList<>();
        for (JSONObject s : Json.objects(o, "ships")) ships.add(ShipEntry.from(s));
        List<GroupEntry> groups = new ArrayList<>();
        for (JSONObject g : Json.objects(o, "generated")) groups.add(GroupEntry.from(g));
        return new WaveSpec(Json.str(o, "name", null), ships, groups);
    }

    public boolean isEmpty() {
        return ships.isEmpty() && groups.isEmpty();
    }
}
