package gladiatorrenewed.ships;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.loading.WeaponSlotAPI;
import com.fs.starfarer.api.impl.combat.BaseShipSystemScript;

/**
 * Samurai, "It's Time!": ballistic weapons fire twice as fast for half the flux, and the ship moves faster while
 * it lasts. Set up as a weapon boost so the AI uses it when it fights (the original was set up as plain
 * maneuvering jets, so the AI only used it to move).
 */
public class BushidoStats extends BaseShipSystemScript {

    public static final float ROF_BONUS = 1f;
    public static final float FLUX_REDUCTION = 50f;
    public static final float SPEED_BONUS = 40f;

    @Override
    public void apply(MutableShipStatsAPI stats, String id, State state, float effectLevel) {
        if (stats.getEntity() instanceof ShipAPI && Global.getCombatEngine() != null) {
            ShipAPI ship = (ShipAPI) stats.getEntity();
            String key = "gsr_bushido_flares_" + ship.getId();
            CombatEngineAPI engine = Global.getCombatEngine();
            if (state == State.IN && effectLevel > 0.2f && !engine.getCustomData().containsKey(key)) {
                engine.getCustomData().put(key, Boolean.TRUE);
                for (WeaponSlotAPI slot : ship.getHullSpec().getAllWeaponSlotsCopy()) {
                    if (!slot.isSystemSlot()) continue;
                    engine.spawnProjectile(ship, null, "flarelauncher1", slot.computePosition(ship),
                            slot.getAngle() + ship.getFacing(), ship.getVelocity());
                }
            } else if (state == State.OUT) {
                engine.getCustomData().remove(key);
            }
        }
        stats.getBallisticRoFMult().modifyMult(id, 1f + ROF_BONUS * effectLevel);
        stats.getBallisticWeaponFluxCostMod().modifyMult(id, 1f - FLUX_REDUCTION / 100f * effectLevel);
        stats.getMaxSpeed().modifyFlat(id, SPEED_BONUS * effectLevel);
        stats.getAcceleration().modifyPercent(id, 100f * effectLevel);
        stats.getMaxTurnRate().modifyPercent(id, 50f * effectLevel);
    }

    @Override
    public void unapply(MutableShipStatsAPI stats, String id) {
        stats.getBallisticRoFMult().unmodify(id);
        stats.getBallisticWeaponFluxCostMod().unmodify(id);
        stats.getMaxSpeed().unmodify(id);
        stats.getAcceleration().unmodify(id);
        stats.getMaxTurnRate().unmodify(id);
    }

    @Override
    public StatusData getStatusData(int index, State state, float effectLevel) {
        if (index == 0) return new StatusData("ballistic rate of fire +" + (int) (ROF_BONUS * 100f * effectLevel) + "%", false);
        if (index == 1) return new StatusData("ballistic flux use -" + (int) (FLUX_REDUCTION * effectLevel) + "%", false);
        if (index == 2) return new StatusData("top speed +" + (int) (SPEED_BONUS * effectLevel), false);
        return null;
    }
}
