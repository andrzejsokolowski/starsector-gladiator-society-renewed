package gladiatorrenewed.battle;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.impl.campaign.FleetEncounterContext;

import gladiatorrenewed.Progress;
import gladiatorrenewed.content.BattleSpec;

/** Writes a finished fight into the save's arena records (and so into the achievement memory keys). */
final class Record {

    private Record() {}

    static void fight(BattleState st, boolean won, FleetEncounterContext context) {
        if (st.recorded) return;
        st.recorded = true;
        BattleSpec spec = st.spec;
        if (spec.waveRun) {
            if (st.beatenWaves <= 0) return;
            boolean ridiculous = spec.category == BattleSpec.Category.RIDICULOUS;
            Progress.add(ridiculous ? Progress.RIDICULOUS_RUNS : Progress.ENDLESS_RUNS, 1);
            Progress.atLeast(ridiculous ? Progress.RIDICULOUS_BEST : Progress.ENDLESS_BEST, st.beatenWaves);
            if (st.beatenWaves >= st.waveCount()) Progress.add(ridiculous ? Progress.RIDICULOUS_FULL : Progress.ENDLESS_FULL, 1);
            Progress.add(Progress.ARENA_WINS, 1);
            Progress.add(Progress.CREDITS_WON, st.creditsGiven);
            return;
        }
        if (!won) return;
        Progress.add(Progress.ARENA_WINS, 1);
        Progress.add(Progress.CREDITS_WON, st.creditsGiven);
        String key = ArenaBattle.progressKey(spec);
        boolean first = Progress.count(key) == 0;
        Progress.add(key, 1);
        switch (spec.category) {
            case BOUNTY:
                if (first) {
                    Progress.add(Progress.BOUNTIES_WON, 1);
                    if (BattleSpec.KIND_PITCHED.equals(spec.kind)) Progress.add(Progress.PITCHED_WON, 1);
                    if (BattleSpec.KIND_PILOT.equals(spec.kind)) Progress.add(Progress.PILOT_WON, 1);
                }
                break;
            case BOSS:
                Progress.add(Progress.BOSS_WINS, 1);
                if (first) Progress.add(Progress.BOSSES_BEATEN, 1);
                break;
            case FLEET:
                if (first) Progress.add(Progress.FLEET_BATTLES_WON, 1);
                break;
            case ABYSS:
                Progress.add(Progress.ABYSS_WINS, 1);
                break;
            default:
                break;
        }
        if (context != null && !st.isPilotTest()) {
            try {
                if (context.getDataFor(Global.getSector().getPlayerFleet()).getOwnCasualties().isEmpty()) {
                    Progress.add(Progress.NO_LOSS_WINS, 1);
                }
            } catch (Throwable ignored) {
            }
        }
    }
}
