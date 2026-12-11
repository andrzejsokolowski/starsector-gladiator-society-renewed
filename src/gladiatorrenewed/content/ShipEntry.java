package gladiatorrenewed.content;

import java.util.Collections;
import java.util.List;

import org.json.JSONObject;

/**
 * One kind of ship in a wave, an allied group or a Pilot Test fleet.
 *
 * <p>captain: "none" (no officer), "officer:&lt;level&gt;", "core:&lt;ai core commodity id&gt;", "ziggurat" (the
 * vanilla Motes captain), "player" (Pilot Test flagship). personality applies to officers and to ships with no
 * captain (by a hidden personality hull mod). hullmods are added if the game has them; smods are random S-mods.
 * noRecover keeps the ship out of recovery whatever the setting. weapons "superweapons" makes Ridiculous Wave Mode
 * fill its large slots with Superweapons Arsenal weapons.</p>
 */
public final class ShipEntry {

    public final String variant;
    public final int count;
    public final String captain;
    public final String personality;
    public final String name;
    public final boolean flagship;
    public final int smods;
    public final boolean noRecover;
    public final List<String> hullmods;
    public final String weapons;

    public ShipEntry(String variant, int count, String captain, String personality, String name, boolean flagship,
                     int smods, boolean noRecover, List<String> hullmods, String weapons) {
        this.variant = variant;
        this.count = Math.max(1, count);
        this.captain = captain;
        this.personality = personality;
        this.name = name;
        this.flagship = flagship;
        this.smods = Math.max(0, smods);
        this.noRecover = noRecover;
        this.hullmods = Collections.unmodifiableList(hullmods);
        this.weapons = weapons;
    }

    public static ShipEntry from(JSONObject o) {
        return new ShipEntry(
                Json.str(o, "variant", null),
                Json.integer(o, "count", 1),
                Json.str(o, "captain", "none"),
                Json.str(o, "personality", null),
                Json.str(o, "name", null),
                Json.bool(o, "flagship", false),
                Json.integer(o, "smods", 0),
                Json.bool(o, "noRecover", false),
                Json.strings(o, "hullmods"),
                Json.str(o, "weapons", null));
    }

    /** One of this ship as an Endless guest: never the flagship, never recoverable. */
    public ShipEntry asGuest() {
        return new ShipEntry(variant, 1, captain, personality, name, false, smods, true, hullmods, weapons);
    }
}
