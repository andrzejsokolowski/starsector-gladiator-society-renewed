package gladiatorrenewed.content;

import org.json.JSONObject;

/**
 * Ships made by the game's fleet generator for one faction: an escort, a random wave, an abyssal fleet.
 * faction "random" means a faction picked from the Endless Battle pool when the fight is built.
 */
public final class GroupEntry {

    public final String faction;
    public final float points;
    public final float quality;
    public final String core;
    public final float coreShare;
    public final String fleetType;
    public final int officerLevelBonus;
    public final int smods;
    public final int maxShips;

    public GroupEntry(String faction, float points, float quality, String core, float coreShare, String fleetType,
                      int officerLevelBonus, int smods, int maxShips) {
        this.faction = faction;
        this.points = points;
        this.quality = quality;
        this.core = core;
        this.coreShare = coreShare;
        this.fleetType = fleetType;
        this.officerLevelBonus = officerLevelBonus;
        this.smods = smods;
        this.maxShips = maxShips;
    }

    public static GroupEntry from(JSONObject o) {
        return new GroupEntry(
                Json.str(o, "faction", "pirates"),
                Json.number(o, "points", 50f),
                Json.number(o, "quality", 0.7f),
                Json.str(o, "core", null),
                Json.number(o, "coreShare", 1f),
                Json.str(o, "type", "patrolLarge"),
                Json.integer(o, "officerLevelBonus", 0),
                Json.integer(o, "smods", 0),
                Json.integer(o, "maxShips", 30));
    }

    public GroupEntry withFaction(String newFaction) {
        return new GroupEntry(newFaction, points, quality, core, coreShare, fleetType, officerLevelBonus, smods, maxShips);
    }

    public GroupEntry withFactionAndPoints(String newFaction, float newPoints) {
        return new GroupEntry(newFaction, newPoints, quality, core, coreShare, fleetType, officerLevelBonus, smods, maxShips);
    }
}
