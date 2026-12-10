package gladiatorrenewed.battle;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;

import gladiatorrenewed.content.BattleSpec;

/**
 * The arena fight in progress, from the moment its fleet is made until the player leaves the encounter. Kept in
 * a static field only: nothing here is saved (no save can happen during a dialog or a battle).
 */
public final class BattleState {

    private static BattleState current;

    public final BattleSpec spec;
    public final CampaignFleetAPI fleet;
    /** Enemy members per wave, wave 0 first. */
    public final List<List<FleetMemberAPI>> waves = new ArrayList<>();
    private final Map<FleetMemberAPI, Integer> waveOf = new IdentityHashMap<>();
    /** Pilot Test ships, made for the fight only (never in the player's fleet). */
    public final List<FleetMemberAPI> pilot = new ArrayList<>();
    /** Pilot Test ships lost in an engagement: not offered again if the player fights on. */
    public final java.util.Set<FleetMemberAPI> pilotLost = new java.util.HashSet<>();
    /** Allied NPC ships, made for the fight only. */
    public final List<FleetMemberAPI> allies = new ArrayList<>();
    /** Rewards that could not go on the post-battle loot screen: shown on a loot screen back at the arena. */
    public com.fs.starfarer.api.campaign.CargoAPI pendingLoot;
    /** Heat steps applied to this fight (boss replays). */
    public final int heatSteps;

    /** Waves that have entered the fight (1 at the start). */
    public int spawnedWaves = 1;
    /** Waves fully beaten, counted from the first. */
    public int beatenWaves;
    /** A wave run that the player ended (retreat, or nothing left on the field). */
    public boolean runEnded;
    public boolean rewardsGiven;
    public boolean recorded;
    public int creditsGiven;
    public final List<String> rewardLines = new ArrayList<>();

    BattleState(BattleSpec spec, CampaignFleetAPI fleet, int heatSteps) {
        this.spec = spec;
        this.fleet = fleet;
        this.heatSteps = heatSteps;
    }

    public static BattleState current() {
        return current;
    }

    static void begin(BattleState state) {
        current = state;
    }

    /** Forgets the fight in progress (after it ends, and on every game load). */
    public static void end() {
        current = null;
    }

    void addWave(List<FleetMemberAPI> members) {
        int index = waves.size();
        waves.add(members);
        for (FleetMemberAPI m : members) waveOf.put(m, index);
    }

    /** The wave (0-based) of an enemy member, or -1. */
    public int waveOf(FleetMemberAPI member) {
        Integer w = member == null ? null : waveOf.get(member);
        return w == null ? -1 : w;
    }

    public int waveCount() {
        return waves.size();
    }

    public boolean isPilotTest() {
        return !pilot.isEmpty();
    }
}
