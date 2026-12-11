package gladiatorrenewed.battle;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import org.apache.log4j.Logger;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.CargoAPI;
import com.fs.starfarer.api.campaign.FactionAPI;
import com.fs.starfarer.api.campaign.FleetAssignment;
import com.fs.starfarer.api.campaign.InteractionDialogAPI;
import com.fs.starfarer.api.campaign.SectorEntityToken;
import com.fs.starfarer.api.characters.PersonAPI;
import com.fs.starfarer.api.combat.BattleCreationContext;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.impl.campaign.FleetEncounterContext;
import com.fs.starfarer.api.impl.campaign.FleetInteractionDialogPluginImpl;
import com.fs.starfarer.api.impl.campaign.FleetInteractionDialogPluginImpl.BaseFIDDelegate;
import com.fs.starfarer.api.impl.campaign.FleetInteractionDialogPluginImpl.FIDConfig;
import com.fs.starfarer.api.impl.campaign.fleets.FleetFactoryV3;
import com.fs.starfarer.api.impl.campaign.ids.FleetTypes;
import com.fs.starfarer.api.impl.campaign.ids.MemFlags;

import gladiatorrenewed.Ids;
import gladiatorrenewed.Progress;
import gladiatorrenewed.Settings;
import gladiatorrenewed.content.BattleSpec;
import gladiatorrenewed.content.Catalog;
import gladiatorrenewed.content.DropEntry;
import gladiatorrenewed.content.GroupEntry;
import gladiatorrenewed.content.Prize;
import gladiatorrenewed.content.RuleSet;
import gladiatorrenewed.content.ShipEntry;
import gladiatorrenewed.content.WaveSpec;

/**
 * Starts an arena fight from the station dialog: builds the enemy fleet with every wave in it (waves after the
 * first are mothballed, so the game keeps them out of the battle until the wave plugin brings them in), places
 * it next to the player and opens the game's own fleet encounter with a delegate that pays and records the fight.
 */
public final class ArenaBattle {

    private static final Logger LOG = Global.getLogger(ArenaBattle.class);
    /** Copies of a unique prize weapon mounted on the enemy ships that carry it. */
    private static final int CARRIED_COPIES = 2;

    /** What the arena menu does when the encounter is over. */
    public interface Return {
        void back(InteractionDialogAPI dialog, BattleState state, boolean won);
    }

    private ArenaBattle() {}

    /** Builds the fight's enemy fleet. Null when nothing could be made. */
    static BattleState build(BattleSpec spec, int heatSteps) {
        Random random = new Random();
        FactionAPI faction = FleetBuilder.faction(spec.faction);
        CampaignFleetAPI fleet = FleetFactoryV3.createEmptyFleet(faction.getId(), FleetTypes.PATROL_LARGE, null);
        BattleState state = new BattleState(spec, fleet, heatSteps);
        FleetMemberAPI flagship = null;
        Refit.Pools pools = spec.ridiculous ? Refit.Pools.build() : null;
        for (int w = 0; w < spec.waves.size(); w++) {
            WaveSpec wave = spec.waves.get(w);
            List<FleetMemberAPI> members = new ArrayList<>();
            Set<FleetMemberAPI> noRecover = Collections.newSetFromMap(new IdentityHashMap<FleetMemberAPI, Boolean>());
            Map<FleetMemberAPI, ShipEntry> entryOf = new IdentityHashMap<>();
            for (ShipEntry ship : wave.ships) {
                List<FleetMemberAPI> made = FleetBuilder.members(ship, faction.getId(), random);
                if (ship.noRecover) noRecover.addAll(made);
                for (FleetMemberAPI m : made) entryOf.put(m, ship);
                members.addAll(made);
            }
            for (GroupEntry group : wave.groups) members.addAll(FleetBuilder.generate(group, random));
            if (members.isEmpty()) {
                // A faction that cannot build a fleet would leave the wave empty: pirates fight it instead.
                for (GroupEntry group : wave.groups) members.addAll(FleetBuilder.generate(group.withFaction("pirates"), random));
            }
            if (members.isEmpty()) continue;
            int index = state.waveCount();
            if (pools != null) {
                for (FleetMemberAPI m : members) {
                    try {
                        Refit.ridiculous(m, entryOf.get(m), pools, random);
                    } catch (Throwable t) {
                        LOG.warn("Gladiator Society - Renewed: could not refit " + m.getHullId(), t);
                    }
                }
            }
            carry(state, wave, members, noRecover, index, pools, random);
            boolean firstWave = index == 0;
            boolean waitForAll = wave.clearAll || spec.ridiculous;
            for (FleetMemberAPI m : members) {
                // Adding a member to a fleet clears its flagship mark: remember the one the fight file asked for.
                if (firstWave && flagship == null && m.isFlagship()) flagship = m;
                fleet.getFleetData().addFleetMember(m);
                m.setFlagship(false);
                // Members are made on the player's side; the battle loader moves only the first wave, so every
                // wave is put on the enemy side here.
                m.setOwner(1);
                m.getRepairTracker().setCR(m.getRepairTracker().getMaxCR());
                if (!firstWave) m.getRepairTracker().setMothballed(true);
                if (m.getHullSpec().hasTag("omega")) waitForAll = true;
                // Every enemy can be recovered at the setting's chance (bosses, Omega and Ridiculous ships too; the
                // game itself still refuses hulls it never lets anyone recover). Prize carriers never: their prize
                // has to drop.
                if (spec.noRecovery || noRecover.contains(m) || random.nextFloat() >= Settings.recoveryChance) {
                    FleetBuilder.unboardable(m);
                }
            }
            state.addWave(members, waitForAll, wave.name);
        }
        if (state.waveCount() == 0) return null;
        if (flagship == null) flagship = state.waves.get(0).get(0);
        flagship.setFlagship(true);
        PersonAPI commander = flagship.getCaptain() != null && !flagship.getCaptain().isDefault() ? flagship.getCaptain() : null;
        if (commander == null) {
            for (FleetMemberAPI m : state.waves.get(0)) {
                if (m.getCaptain() != null && !m.getCaptain().isDefault()) {
                    commander = m.getCaptain();
                    break;
                }
            }
        }
        if (commander != null) fleet.setCommander(commander);

        for (ShipEntry ally : spec.allies) state.allies.addAll(FleetBuilder.members(ally, "independent", random));
        for (ShipEntry ship : spec.pilot) state.pilot.addAll(FleetBuilder.members(ship, Global.getSector().getPlayerFaction().getId(), random));

        for (DropEntry drop : spec.drops) {
            if (drop.group == null) continue;
            if (drop.value > 0) fleet.addDropValue(drop.group, drop.value);
            if (drop.chances > 0) fleet.addDropRandom(drop.group, drop.chances);
        }
        fleet.setNoFactionInName(true);
        fleet.setName(spec.captainName != null ? spec.captainName + "'s fleet" : spec.name);
        fleet.addTag(Ids.ARENA_FLEET_TAG);
        fleet.getMemoryWithoutUpdate().set(Ids.ARENA_FLEET_FLAG, true);
        fleet.getMemoryWithoutUpdate().set(MemFlags.MEMORY_KEY_MAKE_HOSTILE, true);
        fleet.getMemoryWithoutUpdate().set(MemFlags.MEMORY_KEY_MAKE_AGGRESSIVE, true);
        fleet.getMemoryWithoutUpdate().set(MemFlags.MEMORY_KEY_NO_JUMP, true);
        fleet.getMemoryWithoutUpdate().set(MemFlags.FLEET_IGNORES_OTHER_FLEETS, true);
        fleet.getMemoryWithoutUpdate().set(MemFlags.FLEET_IGNORED_BY_OTHER_FLEETS, true);
        fleet.getFleetData().setSyncNeeded();
        fleet.getFleetData().syncIfNeeded();
        return state;
    }

    /**
     * Unique prize weapons this wave carries: mounted on its biggest ships that can take them (never recoverable),
     * so they drop when those ships are beaten. A prize no ship can carry is given when the wave is beaten instead.
     * Prizes already won are not carried again.
     */
    private static void carry(BattleState state, WaveSpec wave, List<FleetMemberAPI> members,
                              Set<FleetMemberAPI> noRecover, int index, Refit.Pools pools, Random random) {
        for (String prizeId : wave.carry) {
            Prize prize = Catalog.prize(prizeId);
            if (prize == null || prize.item == null || Progress.has("prize:" + prizeId)) continue;
            if (state.carriedWeapons.containsValue(prizeId) || state.loosePrizes.containsKey(prizeId)) continue;
            List<FleetMemberAPI> carriers = "weapon".equals(prize.item.type)
                    ? Refit.mountCarriers(members, Refit.weapon(prize.item.id), CARRIED_COPIES)
                    : new ArrayList<FleetMemberAPI>();
            if (carriers.isEmpty()) {
                state.loosePrizes.put(prizeId, index);
            } else {
                state.carriedWeapons.put(prize.item.id, prizeId);
                noRecover.addAll(carriers);
                // A carrier drops every weapon it has: it carries no other prize weapon, so one ship gives one prize.
                for (FleetMemberAPI c : carriers) Refit.stripOtherPrizes(c, prize.item.id, pools, random);
            }
        }
    }

    /** The fight's rules: its own set plus boss heat. */
    static RuleSet rulesFor(BattleSpec spec, int heatSteps) {
        RuleSet heat = heatSteps > 0 ? RuleBookBridge.heatRules(heatSteps) : null;
        return RuleBookBridge.merge(spec.rules, heat);
    }

    /** Opens the fight. False (and nothing changed) when the fleet could not be built. */
    public static boolean launch(final InteractionDialogAPI dialog, BattleSpec spec, int heatSteps, final Return onReturn) {
        final BattleState state;
        try {
            state = build(spec, heatSteps);
        } catch (Throwable t) {
            LOG.error("Gladiator Society - Renewed: could not build fight " + spec.id, t);
            return false;
        }
        if (state == null) return false;

        final CampaignFleetAPI player = Global.getSector().getPlayerFleet();
        final SectorEntityToken station = dialog.getInteractionTarget();
        final CampaignFleetAPI fleet = state.fleet;
        player.getContainingLocation().addEntity(fleet);
        fleet.setLocation(player.getLocation().x + 250f, player.getLocation().y + 250f);
        fleet.getAI().addAssignment(FleetAssignment.HOLD, fleet, 1000000f, null);

        BattleState.begin(state);
        RuleBookBridge.set(rulesFor(spec, heatSteps));

        final FIDConfig config = new FIDConfig();
        config.leaveAlwaysAvailable = true;
        config.showCommLinkOption = false;
        config.showEngageText = true;
        config.showFleetAttitude = false;
        config.showTransponderStatus = false;
        config.showWarningDialogWhenNotHostile = false;
        config.alwaysAttackVsAttack = true;
        config.impactsAllyReputation = false;
        config.impactsEnemyReputation = false;
        config.pullInAllies = false;
        config.pullInEnemies = false;
        config.pullInStations = false;
        config.lootCredits = false;
        config.withSalvage = true;
        config.dismissOnLeave = false;
        config.printXPToDialog = false;
        config.firstTimeEngageOptionText = "Begin the fight";
        config.afterFirstTimeEngageOptionText = "Fight on";
        config.noSalvageLeaveOptionText = "Back to the arena";
        config.salvageRandom = new Random();

        final FleetInteractionDialogPluginImpl plugin = new ArenaEncounter(config);
        final com.fs.starfarer.api.campaign.InteractionDialogPlugin original = dialog.getPlugin();
        config.delegate = new BaseFIDDelegate() {
            @Override
            public void battleContextCreated(InteractionDialogAPI dialog, BattleCreationContext bcc) {
                bcc.aiRetreatAllowed = false;
                bcc.fightToTheLast = true;
                bcc.objectivesAllowed = false;
                bcc.enemyDeployAll = true;
            }

            @Override
            public void postPlayerSalvageGeneration(InteractionDialogAPI dialog, FleetEncounterContext context, CargoAPI salvage) {
                // Salvage exists only when the player kept the field: cut it and check it for dropped prizes
                // every time (a wave run can end with a carrier beaten but no whole wave beaten). The arena's
                // own rewards come only with a win.
                try {
                    Recovery.trim(salvage, Settings.lootShare, state.carriedWeapons.keySet(), context, new Random());
                } catch (Throwable t) {
                    LOG.warn("Gladiator Society - Renewed: could not trim the salvage", t);
                }
                if (won(context, state)) Rewards.give(state, salvage);
                Rewards.claimDroppedPrizes(state, salvage);
                if (state.creditsGiven > 0) {
                    dialog.getTextPanel().addPara("The arena pays %s.", com.fs.starfarer.api.util.Misc.getHighlightColor(),
                            com.fs.starfarer.api.util.Misc.getDGSCredits(state.creditsGiven));
                }
            }

            @Override
            public void notifyLeave(InteractionDialogAPI dialog) {
                boolean won = false;
                try {
                    won = won(plugin.getContext() instanceof FleetEncounterContext ? (FleetEncounterContext) plugin.getContext() : null, state);
                    if (won && !state.rewardsGiven) {
                        // The game showed no loot screen: the items wait for one back at the arena.
                        CargoAPI extra = Global.getFactory().createCargo(true);
                        Rewards.give(state, extra);
                        Rewards.claimDroppedPrizes(state, extra);
                        if (!extra.isEmpty()) state.pendingLoot = extra;
                    }
                    Record.fight(state, won, plugin.getContext() instanceof FleetEncounterContext ? (FleetEncounterContext) plugin.getContext() : null);
                } catch (Throwable t) {
                    LOG.error("Gladiator Society - Renewed: could not finish fight " + state.spec.id, t);
                } finally {
                    cleanUp(fleet);
                    RuleBookBridge.clear();
                    BattleState.end();
                    dialog.setPlugin(original);
                    dialog.setInteractionTarget(station);
                    onReturn.back(dialog, state, won);
                }
            }
        };
        dialog.setInteractionTarget(fleet);
        dialog.setPlugin(plugin);
        try {
            plugin.init(dialog);
        } catch (Throwable t) {
            LOG.error("Gladiator Society - Renewed: could not open fight " + spec.id, t);
            cleanUp(fleet);
            RuleBookBridge.clear();
            BattleState.end();
            dialog.setPlugin(original);
            dialog.setInteractionTarget(station);
            return false;
        }
        return true;
    }

    static boolean won(FleetEncounterContext context, BattleState state) {
        if (state.spec.waveRun) return state.beatenWaves > 0;
        return context != null && context.didPlayerWinEncounterOutright();
    }

    /** Removes an arena fleet from the map. */
    public static void cleanUp(CampaignFleetAPI fleet) {
        if (fleet == null) return;
        try {
            fleet.getMemoryWithoutUpdate().clear();
            fleet.clearAssignments();
            if (fleet.getContainingLocation() != null) fleet.getContainingLocation().removeEntity(fleet);
            fleet.despawn();
        } catch (Throwable t) {
            LOG.warn("Gladiator Society - Renewed: arena fleet clean-up", t);
        }
    }

    /** Arena fleets left behind by a crash or an old version: removed on load. */
    public static void cleanUpStrays() {
        for (com.fs.starfarer.api.campaign.LocationAPI loc : Global.getSector().getAllLocations()) {
            for (CampaignFleetAPI f : new ArrayList<>(loc.getFleets())) {
                if (f.hasTag(Ids.ARENA_FLEET_TAG)) cleanUp(f);
            }
        }
    }

    /** For the menu: whether a spec's ships all exist right now. */
    public static boolean available(BattleSpec spec) {
        for (String mod : spec.requiresMods) if (!Catalog.modOn(mod)) return false;
        return true;
    }

    static int playerFleetPoints() {
        return Global.getSector().getPlayerFleet().getFleetPoints();
    }

    static String progressKey(BattleSpec spec) {
        return spec.category.name().toLowerCase() + ":" + spec.id;
    }

    static int wins(BattleSpec spec) {
        return Progress.count(progressKey(spec));
    }
}
