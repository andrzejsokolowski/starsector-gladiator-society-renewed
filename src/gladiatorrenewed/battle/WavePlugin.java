package gladiatorrenewed.battle;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.apache.log4j.Logger;
import org.lwjgl.util.vector.Vector2f;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.BattleAPI;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.combat.BaseEveryFrameCombatPlugin;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.CombatFleetManagerAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.input.InputEventAPI;
import com.fs.starfarer.api.mission.FleetSide;
import com.fs.starfarer.api.util.Misc;

import gladiatorrenewed.Settings;

/**
 * Runs the waves of an arena fight. A wave comes in when the one before it is nearly beaten (setting) or after a
 * time limit (setting); while waves remain the battle cannot end. When the player retreats or has nothing left to
 * fight with, a wave run (Endless Battle) ends as a win: every enemy that is not destroyed or disabled is taken out
 * of the enemy fleets first, so the game counts a total victory and the player keeps the field. Any other fight is
 * simply let go, so the game ends it as usual.
 */
public final class WavePlugin extends BaseEveryFrameCombatPlugin {

    private static final Logger LOG = Global.getLogger(WavePlugin.class);

    private final BattleState st;
    private final FleetMemberAPI pilotFlagship;
    private boolean pilotTaken;
    private final float[] strength;
    private CombatEngineAPI engine;
    private float sinceSpawn;
    /** Seconds since a hold-until-clear wave's own ships were all beaten (-1: not yet). */
    private float sinceWaveDown = -1f;
    private boolean announced;
    private boolean holdingEnd;
    /** The player is out of a fight that is not a wave run: no more waves come in. */
    private boolean released;

    WavePlugin(BattleState st, FleetMemberAPI pilotFlagship) {
        this.st = st;
        this.pilotFlagship = pilotFlagship;
        this.strength = new float[st.waveCount()];
        for (int i = 0; i < st.waveCount(); i++) {
            float sum = 0f;
            for (FleetMemberAPI m : st.waves.get(i)) sum += Math.max(1f, m.getFleetPointCost());
            strength[i] = sum;
        }
    }

    @Override
    public void init(CombatEngineAPI engine) {
        this.engine = engine;
        if (st.spawnedWaves < st.waveCount()) {
            engine.setDoNotEndCombat(true);
            holdingEnd = true;
        }
    }

    @Override
    public void advance(float amount, List<InputEventAPI> events) {
        if (engine == null || st.runEnded) return;
        try {
            takePilotShip();
            if (!announced) {
                announced = true;
                if (st.waveCount() > 1) message("Wave " + st.spawnedWaves + " of " + st.waveCount(), waveName(st.spawnedWaves - 1));
            }
            if (st.isPilotTest()) notePilotLosses();
            if (engine.isPaused()) return;
            sinceSpawn += amount;
            Set<FleetMemberAPI> beaten = beatenEnemies();
            updateBeaten(beaten);
            if (playerOut()) {
                if (st.spec.waveRun) {
                    endRun(beaten);
                    return;
                }
                release();
            }
            if (!released && st.spawnedWaves < st.waveCount()) {
                int current = st.spawnedWaves - 1;
                float left = strengthLeft(current, beaten);
                boolean ready;
                if (st.clearAll(current)) {
                    // Omega ships split into smaller ones when destroyed: the next wave waits for the last of them.
                    // A leftover that cannot be reached would hold the run forever, so after the wave's own ships
                    // are gone it waits three wave time limits at most.
                    if (left > 0.01f) {
                        sinceWaveDown = -1f;
                        ready = false;
                    } else {
                        if (sinceWaveDown < 0f) sinceWaveDown = 0f;
                        sinceWaveDown += amount;
                        ready = !enemyLeft(current) || sinceWaveDown >= Settings.waveTimer * 3f;
                    }
                } else {
                    ready = left <= strength[current] * Settings.waveLeft + 0.01f || sinceSpawn >= Settings.waveTimer;
                }
                if (ready) spawnNext();
            } else if (holdingEnd) {
                release();
            }
        } catch (Throwable t) {
            LOG.error("Gladiator Society - Renewed: wave plugin failed, releasing the battle end", t);
            engine.setDoNotEndCombat(false);
            holdingEnd = false;
            released = true;
        }
    }

    /** Pilot Test: once the given flagship is on the field, the player flies it. */
    private void takePilotShip() {
        if (pilotFlagship == null || pilotTaken) return;
        ShipAPI ship = engine.getFleetManager(FleetSide.PLAYER).getShipFor(pilotFlagship);
        if (ship != null && ship.isAlive()) {
            pilotTaken = true;
            if (engine.getPlayerShip() != ship) engine.setPlayerShipExternal(ship);
        }
    }

    /** Pilot Test ships lost in this engagement stay lost if the player fights on. */
    private void notePilotLosses() {
        CombatFleetManagerAPI pm = engine.getFleetManager(FleetSide.PLAYER);
        for (FleetMemberAPI m : pm.getDestroyedCopy()) if (st.pilot.contains(m)) st.pilotLost.add(m);
        for (FleetMemberAPI m : pm.getDisabledCopy()) if (st.pilot.contains(m)) st.pilotLost.add(m);
    }

    private void release() {
        released = true;
        if (holdingEnd) {
            engine.setDoNotEndCombat(false);
            holdingEnd = false;
        }
    }

    private String waveName(int index) {
        return st.waveName(index);
    }

    private void message(String head, String tail) {
        if (engine.getCombatUI() == null) return;
        if (tail == null || tail.isEmpty()) {
            engine.getCombatUI().addMessage(1, Misc.getHighlightColor(), head);
        } else {
            engine.getCombatUI().addMessage(1, Misc.getHighlightColor(), head, Misc.getTextColor(), ": " + tail);
        }
    }

    private CombatFleetManagerAPI enemy() {
        return engine.getFleetManager(FleetSide.ENEMY);
    }

    /** Enemy members destroyed or disabled so far (their ships are no longer found through getShipFor). */
    private Set<FleetMemberAPI> beatenEnemies() {
        CombatFleetManagerAPI em = enemy();
        Set<FleetMemberAPI> out = new HashSet<>(em.getDestroyedCopy());
        out.addAll(em.getDisabledCopy());
        return out;
    }

    /** Fleet points of a wave still fighting: ships alive (weighted by hull) plus ships not yet on the field. */
    private float strengthLeft(int wave, Set<FleetMemberAPI> beaten) {
        CombatFleetManagerAPI em = enemy();
        List<FleetMemberAPI> reserves = em.getReservesCopy();
        float sum = 0f;
        for (FleetMemberAPI m : st.waves.get(wave)) {
            if (beaten.contains(m)) continue;
            if (reserves.contains(m)) {
                sum += Math.max(1f, m.getFleetPointCost());
                continue;
            }
            ShipAPI ship = em.getShipFor(m);
            if (ship != null && ship.isAlive() && !ship.isHulk()) {
                sum += Math.max(1f, m.getFleetPointCost()) * Math.max(0.1f, ship.getHullLevel());
            }
        }
        return sum;
    }

    /**
     * Whether an enemy ship (not a fighter, drone, module or escape pod) is still fighting that is not part of a
     * later wave: ships of this wave or earlier ones, and ships the battle made (Omega shards, Threat spawns).
     */
    private boolean enemyLeft(int wave) {
        for (ShipAPI ship : engine.getShips()) {
            if (ship.getOwner() != 1 || ship.isFighter() || ship.isDrone() || ship.isStationModule() || ship.isShuttlePod()) continue;
            if (!ship.isAlive() || ship.isHulk()) continue;
            FleetMemberAPI m = ship.getFleetMember();
            if (st.waveOf(m) > wave) continue;
            return true;
        }
        return false;
    }

    private void updateBeaten(Set<FleetMemberAPI> beaten) {
        int count = 0;
        for (int i = 0; i < st.spawnedWaves; i++) {
            if (strengthLeft(i, beaten) > 0f) break;
            // A hold-until-clear wave counts once nothing of it is left, or once the next wave came in anyway.
            if (st.clearAll(i) && st.spawnedWaves <= i + 1 && enemyLeft(i)) break;
            count++;
        }
        if (count > st.beatenWaves) {
            st.beatenWaves = count;
            if (st.spec.waveRun && count < st.waveCount()) message("Wave " + count + " beaten", null);
        }
    }

    private void spawnNext() {
        int index = st.spawnedWaves;
        List<FleetMemberAPI> members = st.waves.get(index);
        CombatFleetManagerAPI em = enemy();
        float width = engine.getMapWidth();
        float height = engine.getMapHeight();
        int n = members.size();
        float spacing = Math.min(900f, width * 0.8f / Math.max(1, n));
        for (int k = 0; k < n; k++) {
            FleetMemberAPI m = members.get(k);
            m.setOwner(1);
            m.getRepairTracker().setMothballed(false);
            m.getRepairTracker().setCR(m.getRepairTracker().getMaxCR());
            em.removeFromReserves(m);
            float x = (k - (n - 1) / 2f) * spacing;
            float y = height / 2f - 1500f - (k % 2) * 500f;
            try {
                em.spawnFleetMember(m, new Vector2f(x, y), 270f, 2f);
            } catch (Throwable t) {
                LOG.error("Gladiator Society - Renewed: could not bring in " + m.getHullId(), t);
            }
        }
        st.spawnedWaves++;
        sinceSpawn = 0f;
        sinceWaveDown = -1f;
        message("Wave " + st.spawnedWaves + " of " + st.waveCount(), waveName(index));
        if (st.spawnedWaves >= st.waveCount()) release();
    }

    /** The player has ordered a full retreat, or has no ship left on the field or in reserve. */
    private boolean playerOut() {
        CombatFleetManagerAPI pm = engine.getFleetManager(FleetSide.PLAYER);
        if (pm.getTaskManager(false) != null && pm.getTaskManager(false).isInFullRetreat()) return true;
        if (engine.getTotalElapsedTime(false) < 5f) return false;
        for (ShipAPI ship : engine.getShips()) {
            if (ship.getOwner() != 0 || ship.isAlly() || ship.isFighter() || ship.isStationModule() || ship.isShuttlePod()) continue;
            if (ship.isAlive() && !ship.isHulk() && !ship.isRetreating()) return false;
        }
        for (FleetMemberAPI m : pm.getReservesCopy()) {
            if (!m.isAlly()) return false;
        }
        return true;
    }

    /** Ends a wave run as the player's win. */
    private void endRun(Set<FleetMemberAPI> beaten) {
        st.runEnded = true;
        updateBeaten(beaten);
        removeLeftovers(beaten);
        release();
        message("The run ends at wave " + st.beatenWaves + " of " + st.waveCount(), null);
        engine.endCombat(1.5f, FleetSide.PLAYER);
    }

    /** Takes every enemy that is not destroyed or disabled out of the campaign fleets and the battle. */
    private void removeLeftovers(Set<FleetMemberAPI> beaten) {
        CombatFleetManagerAPI em = enemy();
        BattleAPI battle = Global.getSector().getPlayerFleet().getBattle();
        CampaignFleetAPI combined = battle == null ? null : battle.getCombinedFor(st.fleet);
        for (List<FleetMemberAPI> wave : st.waves) {
            for (FleetMemberAPI m : wave) {
                if (beaten.contains(m)) continue;
                em.removeFromReserves(m);
                if (battle != null) battle.getMemberSourceMap().remove(m);
                if (combined != null && combined != st.fleet) combined.getFleetData().removeFleetMember(m);
                st.fleet.getFleetData().removeFleetMember(m);
            }
        }
    }
}
