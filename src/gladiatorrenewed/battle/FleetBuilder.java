package gladiatorrenewed.battle;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import org.apache.log4j.Logger;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.AICoreOfficerPlugin;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.FactionAPI;
import com.fs.starfarer.api.characters.PersonAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.fleet.FleetMemberType;
import com.fs.starfarer.api.impl.campaign.events.OfficerManagerEvent;
import com.fs.starfarer.api.impl.campaign.fleets.FleetFactoryV3;
import com.fs.starfarer.api.impl.campaign.fleets.FleetParamsV3;
import com.fs.starfarer.api.impl.campaign.ids.Tags;
import com.fs.starfarer.api.impl.campaign.world.TTBlackSite;
import com.fs.starfarer.api.loading.VariantSource;
import com.fs.starfarer.api.util.Misc;

import gladiatorrenewed.content.GroupEntry;
import gladiatorrenewed.content.ShipEntry;

/** Turns ship lists and generated groups into fleet members with captains. */
public final class FleetBuilder {

    private static final Logger LOG = Global.getLogger(FleetBuilder.class);

    private FleetBuilder() {}

    /** The faction if the game has it, else pirates. */
    public static FactionAPI faction(String id) {
        FactionAPI f = id == null ? null : Global.getSector().getFaction(id);
        return f != null ? f : Global.getSector().getFaction("pirates");
    }

    /** Members for one ship entry (its count of them), each with its own variant copy. */
    public static List<FleetMemberAPI> members(ShipEntry entry, String factionId, Random random) {
        List<FleetMemberAPI> out = new ArrayList<>();
        for (int i = 0; i < entry.count; i++) {
            FleetMemberAPI member;
            try {
                member = Global.getFactory().createFleetMember(FleetMemberType.SHIP, entry.variant);
            } catch (Throwable t) {
                LOG.error("Gladiator Society - Renewed: could not make a " + entry.variant, t);
                continue;
            }
            ownVariant(member);
            Refit.addHullMods(member.getVariant(), entry.hullmods);
            Refit.addSMods(member.getVariant(), entry.smods, random);
            PersonAPI captain = captain(entry.captain, entry.personality, factionId, member, random);
            if (captain != null) member.setCaptain(captain);
            if (entry.name != null) member.setShipName(entry.name);
            if (entry.flagship && i == 0) member.setFlagship(true);
            out.add(member);
        }
        return out;
    }

    /** Members made by the game's fleet generator for one group, already fitted, with their officers. */
    public static List<FleetMemberAPI> generate(GroupEntry group, Random random) {
        List<FleetMemberAPI> out = new ArrayList<>();
        FactionAPI faction = faction(group.faction);
        try {
            FleetParamsV3 params = new FleetParamsV3(null, null, faction.getId(), group.quality, group.fleetType,
                    group.points, 0f, 0f, 0f, 0f, 0f, 0f);
            params.ignoreMarketFleetSizeMult = true;
            params.random = random;
            params.officerLevelBonus = group.officerLevelBonus;
            if (group.smods > 0) params.averageSMods = group.smods;
            params.maxNumShips = group.maxShips;
            params.withOfficers = true;
            CampaignFleetAPI temp = FleetFactoryV3.createFleet(params);
            if (temp == null) return out;
            temp.inflateIfNeeded();
            for (FleetMemberAPI member : temp.getFleetData().getMembersListCopy()) {
                if (member.isFighterWing()) continue;
                temp.getFleetData().removeFleetMember(member);
                member.setFlagship(false);
                ownVariant(member);
                out.add(member);
            }
            if (group.core != null) {
                int cored = 0;
                int target = Math.round(out.size() * Math.max(0f, Math.min(1f, group.coreShare)));
                for (FleetMemberAPI member : out) {
                    if (cored >= target) break;
                    PersonAPI core = core(group.core, faction.getId(), random);
                    if (core != null) {
                        member.setCaptain(core);
                        cored++;
                    }
                }
            }
        } catch (Throwable t) {
            LOG.error("Gladiator Society - Renewed: could not generate a " + group.faction + " group of " + group.points, t);
        }
        return out;
    }

    /** Gives the member its own variant copy, so tags and changes never reach the shared variant. */
    static void ownVariant(FleetMemberAPI member) {
        ShipVariantAPI copy = member.getVariant().clone();
        copy.setSource(VariantSource.REFIT);
        member.setVariant(copy, false, true);
    }

    static void unboardable(FleetMemberAPI member) {
        member.getVariant().addTag(Tags.VARIANT_UNBOARDABLE);
    }

    /**
     * A captain from the spec: "none", "officer:&lt;level&gt;", "core:&lt;id&gt;", "ziggurat", "player". "player" is
     * handled by the battle plugin; here it gives null.
     */
    static PersonAPI captain(String spec, String personality, String factionId, FleetMemberAPI member, Random random) {
        PersonAPI person = null;
        if (spec == null || spec.equals("none")) {
            if (personality != null) {
                person = Global.getFactory().createPerson();
                person.setFaction(faction(factionId).getId());
                person.setPersonality(personality);
            }
            return person;
        }
        if (spec.equals("player")) return null;
        if (spec.equals("ziggurat")) {
            try {
                return TTBlackSite.createZigguratCaptain();
            } catch (Throwable t) {
                LOG.error("Gladiator Society - Renewed: no Ziggurat captain, using a level 7 officer", t);
                spec = "officer:7";
            }
        }
        if (spec.startsWith("core:")) {
            person = core(spec.substring(5), factionId, random);
        } else if (spec.startsWith("officer:")) {
            int level = 5;
            try {
                level = Integer.parseInt(spec.substring(8).trim());
            } catch (NumberFormatException ignored) {
            }
            person = OfficerManagerEvent.createOfficer(faction(factionId), Math.max(1, level), true);
        }
        if (person != null && personality != null && !person.isAICore()) person.setPersonality(personality);
        return person;
    }

    /** An AI core captain through the core's own plugin (vanilla, RAT, Omega...). Null if the game has no such core. */
    static PersonAPI core(String coreId, String factionId, Random random) {
        try {
            AICoreOfficerPlugin plugin = Misc.getAICoreOfficerPlugin(coreId);
            if (plugin == null) return null;
            return plugin.createPerson(coreId, faction(factionId).getId(), random);
        } catch (Throwable t) {
            LOG.error("Gladiator Society - Renewed: no AI core captain " + coreId, t);
            return null;
        }
    }
}
