package gladiatorrenewed.battle;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Random;

import org.apache.log4j.Logger;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.characters.PersonAPI;
import com.fs.starfarer.api.combat.ShieldAPI.ShieldType;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponSize;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponType;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.impl.campaign.events.OfficerManagerEvent;
import com.fs.starfarer.api.impl.campaign.ids.Tags;
import com.fs.starfarer.api.loading.WeaponGroupSpec;
import com.fs.starfarer.api.loading.WeaponGroupType;
import com.fs.starfarer.api.loading.WeaponSlotAPI;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import com.fs.starfarer.api.util.Misc;

import gladiatorrenewed.content.Catalog;
import gladiatorrenewed.content.ItemEntry;
import gladiatorrenewed.content.ShipEntry;

/**
 * Changes to enemy loadouts: unique prize weapons mounted on carrier ships, random S-mods, and the Ridiculous Wave
 * Mode refit (exotic weapons in every slot, 4 or 5 S-mods, a strong captain).
 */
final class Refit {

    private static final Logger LOG = Global.getLogger(Refit.class);

    /** S-mods any ship can take. */
    private static final String[] SMODS = {"heavyarmor", "reinforcedhull", "armoredweapons", "fluxdistributor",
            "fluxcoil", "eccm", "auxiliarythrusters", "magazines", "missleracks"};
    private static final String[] SHIELD_SMODS = {"hardenedshieldemitter", "stabilizedshieldemitter"};
    private static final String TARGETING_UNIT = "targetingunit";

    /** Weapon tags for the Ridiculous refit: Omega, Threat and RAT abyssal weapons. */
    private static final String[] EXOTIC_TAGS = {"omega", "threat", "rat_abyssals"};
    /** Threat weapons that only work on Threat hulls (they fire the hull's fragments). */
    private static final String FRAGMENT_TAG = "fragment";
    /** The pools in prizes.json that hold the Superweapons Arsenal weapons. */
    private static final String[] SUPERWEAPON_POOLS = {"superweapons_easy", "superweapons_hard"};

    private Refit() {}

    // ---- unique prize carriers ----

    /**
     * Mounts {@code copies} of a prize weapon on the biggest ships that can take it, one per ship first. A slot
     * that takes the weapon is used first; otherwise a slot of the weapon's own type and size. The carriers drop
     * every weapon they carry when beaten (vanilla consistent drops). Returns the carriers, empty if none fit.
     */
    static List<FleetMemberAPI> mountCarriers(List<FleetMemberAPI> members, WeaponSpecAPI spec, int copies) {
        List<FleetMemberAPI> carriers = new ArrayList<>();
        if (spec == null || copies <= 0) return carriers;
        List<FleetMemberAPI> sorted = new ArrayList<>();
        // Hulls that leave no battle salvage (the Dweller) would never drop the prize.
        for (FleetMemberAPI m : members) if (!m.getHullSpec().hasTag(Tags.NO_BATTLE_SALVAGE)) sorted.add(m);
        Collections.sort(sorted, new Comparator<FleetMemberAPI>() {
            @Override
            public int compare(FleetMemberAPI a, FleetMemberAPI b) {
                int s = b.getHullSpec().getHullSize().ordinal() - a.getHullSpec().getHullSize().ordinal();
                return s != 0 ? s : Float.compare(b.getFleetPointCost(), a.getFleetPointCost());
            }
        });
        int placed = 0;
        // One per ship, then more slots on the same ships.
        for (int pass = 0; pass < 2 && placed < copies; pass++) {
            for (FleetMemberAPI m : pass == 0 ? sorted : new ArrayList<>(carriers)) {
                if (placed >= copies) break;
                String slot = freeSlot(m.getVariant(), spec);
                if (slot == null) continue;
                try {
                    ShipVariantAPI v = m.getVariant();
                    v.clearSlot(slot);
                    v.addWeapon(slot, spec.getWeaponId());
                    ensureGroup(v, slot);
                    v.addTag(Tags.VARIANT_CONSISTENT_WEAPON_DROPS);
                    if (!carriers.contains(m)) carriers.add(m);
                    placed++;
                } catch (Throwable t) {
                    LOG.warn("Gladiator Society - Renewed: could not mount " + spec.getWeaponId() + " on " + m.getHullId(), t);
                }
            }
        }
        return carriers;
    }

    /**
     * Swaps every other unique prize weapon on a carrier for a non-prize weapon from the exotic pool (Ridiculous)
     * or empties the slot, so a carrier, which drops all its weapons, gives only its own prize.
     */
    static void stripOtherPrizes(FleetMemberAPI carrier, String keepId, Pools pools, Random random) {
        java.util.Set<String> prizeWeapons = new java.util.HashSet<>();
        for (gladiatorrenewed.content.Prize p : Catalog.prizes().values()) {
            if (p.item != null && "weapon".equals(p.item.type)) prizeWeapons.add(p.item.id);
        }
        prizeWeapons.remove(keepId);
        ShipVariantAPI v = carrier.getVariant();
        List<WeaponSpecAPI> plain = new ArrayList<>();
        if (pools != null) for (WeaponSpecAPI s : pools.exotic) if (!prizeWeapons.contains(s.getWeaponId())) plain.add(s);
        boolean changed = false;
        for (WeaponSlotAPI slot : v.getHullSpec().getAllWeaponSlotsCopy()) {
            if (!usable(slot)) continue;
            String id = v.getWeaponId(slot.getId());
            if (id == null || !prizeWeapons.contains(id)) continue;
            WeaponSpecAPI pick = plain.isEmpty() ? null : pickFor(slot, plain, random);
            v.clearSlot(slot.getId());
            if (pick != null) v.addWeapon(slot.getId(), pick.getWeaponId());
            changed = true;
        }
        if (changed) v.autoGenerateWeaponGroups();
    }

    /** A slot for the weapon that does not already hold it: one that takes it, else one of its own type and size. */
    private static String freeSlot(ShipVariantAPI v, WeaponSpecAPI spec) {
        String loose = null;
        for (WeaponSlotAPI slot : v.getHullSpec().getAllWeaponSlotsCopy()) {
            if (!usable(slot) || slot.getSlotSize() != spec.getSize()) continue;
            if (spec.getWeaponId().equals(v.getWeaponId(slot.getId()))) continue;
            if (slot.weaponFits(spec)) return slot.getId();
            if (loose == null && (slot.getWeaponType() == spec.getType() || slot.getWeaponType() == WeaponType.UNIVERSAL)) {
                loose = slot.getId();
            }
        }
        return loose;
    }

    private static boolean usable(WeaponSlotAPI slot) {
        return slot.isWeaponSlot() && !slot.isBuiltIn() && !slot.isDecorative() && !slot.isSystemSlot()
                && !slot.isStationModule() && !slot.isHidden();
    }

    /** A weapon in a slot that no weapon group lists would never fire: give it a group of its own. */
    private static void ensureGroup(ShipVariantAPI v, String slotId) {
        for (WeaponGroupSpec g : v.getWeaponGroups()) if (g.getSlots().contains(slotId)) return;
        WeaponGroupSpec group = new WeaponGroupSpec(WeaponGroupType.LINKED);
        group.addSlot(slotId);
        v.addWeaponGroup(group);
    }

    // ---- S-mods ----

    /** Up to {@code count} random S-mods the ship does not have yet. */
    static void addSMods(ShipVariantAPI v, int count, Random random) {
        if (count <= 0) return;
        ShipHullSpecAPI hull = v.getHullSpec();
        List<String> options = new ArrayList<>();
        for (String id : SMODS) if (canAdd(v, id)) options.add(id);
        if (hull.getShieldType() == ShieldType.FRONT || hull.getShieldType() == ShieldType.OMNI) {
            for (String id : SHIELD_SMODS) if (canAdd(v, id)) options.add(id);
        }
        if (hull.getHullSize() != HullSize.FRIGATE && hull.getHullSize() != HullSize.FIGHTER
                && !v.hasHullMod("dedicated_targeting_core") && canAdd(v, TARGETING_UNIT)) {
            options.add(TARGETING_UNIT);
        }
        Collections.shuffle(options, random);
        for (int i = 0; i < Math.min(count, options.size()); i++) v.addPermaMod(options.get(i), true);
    }

    private static boolean canAdd(ShipVariantAPI v, String id) {
        try {
            if (Global.getSettings().getHullModSpec(id) == null) return false;
        } catch (Throwable t) {
            return false;
        }
        return !v.hasHullMod(id) && !v.getHullSpec().isBuiltInMod(id);
    }

    /** Hull mods from a fight file (a mod's own hull mod, for example), when the game has them. */
    static void addHullMods(ShipVariantAPI v, List<String> ids) {
        for (String id : ids) {
            try {
                if (Global.getSettings().getHullModSpec(id) != null && !v.hasHullMod(id)) v.addMod(id);
            } catch (Throwable ignored) {
                // A hull mod of a missing mod: skipped.
            }
        }
    }

    // ---- Ridiculous Wave Mode ----

    /** The weapon lists for one Ridiculous fight. */
    static final class Pools {
        final List<WeaponSpecAPI> exotic = new ArrayList<>();
        final List<WeaponSpecAPI> superweapons = new ArrayList<>();

        static Pools build() {
            Pools p = new Pools();
            for (WeaponSpecAPI spec : Global.getSettings().getAllWeaponSpecs()) {
                if (!mountable(spec) || spec.hasTag(FRAGMENT_TAG)) continue;
                for (String tag : EXOTIC_TAGS) {
                    if (spec.hasTag(tag)) {
                        p.exotic.add(spec);
                        break;
                    }
                }
            }
            for (String pool : SUPERWEAPON_POOLS) {
                for (ItemEntry item : Catalog.pool(pool)) {
                    if (!"weapon".equals(item.type) || !Catalog.modOn(item.requiresMod)) continue;
                    WeaponSpecAPI spec = weapon(item.id);
                    if (spec != null && mountable(spec) && !p.superweapons.contains(spec)) p.superweapons.add(spec);
                }
            }
            p.exotic.addAll(p.superweapons);
            return p;
        }

        private static boolean mountable(WeaponSpecAPI spec) {
            WeaponType t = spec.getType();
            return t != WeaponType.DECORATIVE && t != WeaponType.SYSTEM && t != WeaponType.BUILT_IN
                    && t != WeaponType.LAUNCH_BAY && t != WeaponType.STATION_MODULE;
        }
    }

    static WeaponSpecAPI weapon(String id) {
        try {
            return Global.getSettings().getWeaponSpec(id);
        } catch (Throwable t) {
            return null;
        }
    }

    /**
     * The Ridiculous refit: every free weapon slot gets a weapon from the exotic pool (large slots of ships marked
     * "superweapons" get Superweapons Arsenal weapons first), 4 or 5 S-mods, and a captain unless the fight file
     * names one: an Omega core, a Tahlan archdaemon core, or a level 12 reckless officer (crewed ships only).
     */
    static void ridiculous(FleetMemberAPI m, ShipEntry entry, Pools pools, Random random) {
        ShipVariantAPI v = m.getVariant();
        boolean superFirst = entry != null && "superweapons".equals(entry.weapons) && !pools.superweapons.isEmpty();
        for (WeaponSlotAPI slot : v.getHullSpec().getAllWeaponSlotsCopy()) {
            if (!usable(slot)) continue;
            WeaponSpecAPI pick = null;
            if (superFirst && slot.getSlotSize() == WeaponSize.LARGE) pick = pickFor(slot, pools.superweapons, random);
            if (pick == null) pick = pickFor(slot, pools.exotic, random);
            if (pick == null) continue;
            v.clearSlot(slot.getId());
            v.addWeapon(slot.getId(), pick.getWeaponId());
        }
        v.autoGenerateWeaponGroups();
        addSMods(v, 4 + random.nextInt(2), random);
        v.addTag(Tags.VARIANT_UNBOARDABLE);
        boolean named = entry != null && entry.captain != null && !"none".equals(entry.captain);
        if (!named) {
            PersonAPI captain = ridiculousCaptain(m, random);
            if (captain != null) m.setCaptain(captain);
        }
    }

    /** A weapon that takes the slot: same size first, one size smaller if none. */
    private static WeaponSpecAPI pickFor(WeaponSlotAPI slot, List<WeaponSpecAPI> pool, Random random) {
        List<WeaponSpecAPI> same = new ArrayList<>();
        List<WeaponSpecAPI> smaller = new ArrayList<>();
        for (WeaponSpecAPI spec : pool) {
            if (!slot.weaponFits(spec)) continue;
            if (spec.getSize() == slot.getSlotSize()) same.add(spec);
            else if (spec.getSize().ordinal() == slot.getSlotSize().ordinal() - 1) smaller.add(spec);
        }
        List<WeaponSpecAPI> from = !same.isEmpty() ? same : smaller;
        return from.isEmpty() ? null : from.get(random.nextInt(from.size()));
    }

    private static PersonAPI ridiculousCaptain(FleetMemberAPI m, Random random) {
        List<String> picks = new ArrayList<>();
        picks.add("omega");
        if (Catalog.modOn("tahlan")) picks.add("daemon");
        if (!Misc.isAutomated(m)) picks.add("human");
        String pick = picks.get(random.nextInt(picks.size()));
        PersonAPI person = null;
        if ("daemon".equals(pick)) person = FleetBuilder.core("tahlan_archdaemoncore", "tahlan_legioinfernalis", random);
        if ("human".equals(pick)) {
            try {
                person = OfficerManagerEvent.createOfficer(FleetBuilder.faction("independent"), 12,
                        OfficerManagerEvent.SkillPickPreference.ANY, true, null, true, true, -1, random);
                person.setPersonality("reckless");
            } catch (Throwable t) {
                LOG.warn("Gladiator Society - Renewed: no level 12 officer", t);
                person = null;
            }
        }
        if (person == null) person = FleetBuilder.core("omega_core", "omega", random);
        return person;
    }
}
