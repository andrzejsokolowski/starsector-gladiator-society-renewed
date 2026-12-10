package gladiatorrenewed.battle;

import org.apache.log4j.Logger;
import org.lwjgl.util.vector.Vector2f;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.CombatFleetManagerAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.impl.combat.BattleCreationPluginImpl;
import com.fs.starfarer.api.mission.FleetSide;

/**
 * The vanilla battle map, plus the arena's setup after the battle is defined and before anything deploys: later
 * waves out of the enemy reserve, Pilot Test ships in place of the player's fleet, allied NPC ships, and the wave
 * plugin. Picked by {@link gladiatorrenewed.campaign.GsrCampaignPlugin} for arena fleets only.
 */
public final class ArenaBattleCreationPlugin extends BattleCreationPluginImpl {

    private static final Logger LOG = Global.getLogger(ArenaBattleCreationPlugin.class);

    @Override
    public void afterDefinitionLoad(CombatEngineAPI engine) {
        super.afterDefinitionLoad(engine);
        BattleState st = BattleState.current();
        if (st == null || !engine.isInCampaign()) return;
        FleetMemberAPI pilotFlagship = null;
        try {
            CombatFleetManagerAPI em = engine.getFleetManager(FleetSide.ENEMY);
            // Waves that have not come in yet stay out (in a second engagement, survivors of waves that already
            // came in fight again).
            for (FleetMemberAPI m : em.getReservesCopy()) {
                if (st.waveOf(m) >= st.spawnedWaves) em.removeFromReserves(m);
            }
            CombatFleetManagerAPI pm = engine.getFleetManager(FleetSide.PLAYER);
            float height = engine.getMapHeight();
            if (st.isPilotTest()) {
                // The player's own ships leave the reserve and the given ships take their place, so the
                // deployment screen offers only those (and Rule Book can set them up like any reserve ship).
                for (FleetMemberAPI m : pm.getReservesCopy()) pm.removeFromReserves(m);
                for (int k = 0; k < st.pilot.size(); k++) {
                    FleetMemberAPI m = st.pilot.get(k);
                    if (st.pilotLost.contains(m)) continue;
                    m.setOwner(0);
                    if (k == 0) {
                        m.setCaptain(Global.getSector().getPlayerPerson());
                        m.setFlagship(true);
                        pilotFlagship = m;
                    }
                    m.getRepairTracker().setCR(m.getRepairTracker().getMaxCR());
                    pm.addToReserves(m);
                }
            }
            int n = st.allies.size();
            for (int k = 0; k < n; k++) {
                FleetMemberAPI m = st.allies.get(k);
                m.setOwner(0);
                m.setAlly(true);
                m.getRepairTracker().setCR(m.getRepairTracker().getMaxCR());
                ShipAPI ship = pm.spawnFleetMember(m, new Vector2f((k - (n - 1) / 2f) * 800f, -height / 2f + 1800f), 90f, 1.5f);
                if (ship != null) ship.setAlly(true);
            }
        } catch (Throwable t) {
            LOG.error("Gladiator Society - Renewed: arena battle setup failed", t);
        }
        engine.addPlugin(new WavePlugin(st, pilotFlagship));
    }
}
