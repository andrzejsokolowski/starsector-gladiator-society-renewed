package gladiatorrenewed.battle;

import java.util.HashMap;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CargoAPI;
import com.fs.starfarer.api.campaign.CargoAPI.CargoItemType;
import com.fs.starfarer.api.campaign.CargoStackAPI;
import com.fs.starfarer.api.campaign.FleetEncounterContextPlugin.DataForEncounterSide;
import com.fs.starfarer.api.campaign.FleetEncounterContextPlugin.FleetMemberData;
import com.fs.starfarer.api.campaign.FleetEncounterContextPlugin.Status;
import com.fs.starfarer.api.campaign.econ.CommoditySpecAPI;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.impl.campaign.FleetEncounterContext;

import gladiatorrenewed.content.Catalog;

/** What the player keeps from beaten arena ships: which can be recovered, and how much salvage is left. */
final class Recovery {

    private Recovery() {}

    /**
     * Ships that are never recoverable in the arena (arena.json): Omega, Threat, the Dweller, daemons, the arena's
     * own unique ships and other one-of-a-kind hulls, by hull tag or hull id (own id or base hull id).
     */
    static boolean never(FleetMemberAPI m) {
        ShipHullSpecAPI hull = m.getHullSpec();
        if (hull == null) return false;
        if (Catalog.neverRecoverHulls().contains(hull.getHullId())) return true;
        if (hull.getBaseHullId() != null && Catalog.neverRecoverHulls().contains(hull.getBaseHullId())) return true;
        for (String tag : Catalog.neverRecoverHullTags()) if (hull.hasTag(tag)) return true;
        return false;
    }

    /**
     * Cuts the salvage from beaten enemy ships to {@code share} of every stack (a fraction rounds up by chance).
     * The player's own things are never cut: what their own lost ships give back (weapons and fighter wings of the
     * ships the game strips into the loot), AI cores and special items (cores and hull mod items returned from
     * their ships land in the same loot). A carried prize weapon keeps at least one.
     */
    static void trim(CargoAPI salvage, float share, Set<String> keepWeapons, FleetEncounterContext context, Random random) {
        if (salvage == null || share >= 0.999f) return;
        Map<String, Float> own = ownReturns(context);
        for (CargoStackAPI stack : salvage.getStacksCopy()) {
            float size = stack.getSize();
            if (size <= 0f || keepWhole(stack)) continue;
            String key = key(stack);
            float spared = key == null ? 0f : Math.min(size, own.containsKey(key) ? own.get(key) : 0f);
            if (key != null && spared > 0f) own.put(key, own.get(key) - spared);
            float enemy = size - spared;
            float keep = enemy * share;
            int whole = (int) Math.floor(keep);
            if (random.nextFloat() < keep - whole) whole++;
            if (stack.isWeaponStack() && keepWeapons.contains(key == null ? "" : key.substring(2))) {
                whole = Math.max(1, whole);
            }
            float remove = enemy - whole;
            if (remove > 0f) salvage.removeItems(stack.getType(), stack.getData(), remove);
        }
        salvage.removeEmptyStacks();
    }

    /** Special items (hull mod items, blueprints) and AI cores are never cut. */
    private static boolean keepWhole(CargoStackAPI stack) {
        if (stack.getType() == CargoItemType.SPECIAL) return true;
        if (stack.isCommodityStack()) {
            try {
                CommoditySpecAPI spec = Global.getSettings().getCommoditySpec(stack.getCommodityId());
                return spec != null && "ai_cores".equals(spec.getDemandClass());
            } catch (Throwable t) {
                return false;
            }
        }
        return false;
    }

    private static String key(CargoStackAPI stack) {
        if (stack.isWeaponStack() && stack.getWeaponSpecIfWeapon() != null) return "W:" + stack.getWeaponSpecIfWeapon().getWeaponId();
        if (stack.isFighterWingStack() && stack.getFighterWingSpecIfWing() != null) return "F:" + stack.getFighterWingSpecIfWing().getId();
        return null;
    }

    /** Weapons and wings on the player's own ships lost in the fight: the game gives them back in the loot. */
    private static Map<String, Float> ownReturns(FleetEncounterContext context) {
        Map<String, Float> out = new HashMap<>();
        if (context == null) return out;
        try {
            DataForEncounterSide data = context.getDataFor(Global.getSector().getPlayerFleet());
            if (data == null) return out;
            for (FleetMemberData fmd : data.getOwnCasualties()) {
                if (fmd.getStatus() != Status.DISABLED && fmd.getStatus() != Status.DESTROYED) continue;
                FleetMemberAPI m = fmd.getMember();
                if (m == null || m.isAlly() || m.getVariant() == null) continue;
                ShipVariantAPI v = m.getVariant();
                for (String slot : v.getNonBuiltInWeaponSlots()) {
                    String w = v.getWeaponId(slot);
                    if (w != null) add(out, "W:" + w);
                }
                for (String wing : v.getNonBuiltInWings()) if (wing != null) add(out, "F:" + wing);
            }
        } catch (Throwable t) {
            Global.getLogger(Recovery.class).warn("Gladiator Society - Renewed: could not count the player's own losses", t);
        }
        return out;
    }

    private static void add(Map<String, Float> map, String key) {
        map.put(key, (map.containsKey(key) ? map.get(key) : 0f) + 1f);
    }
}
