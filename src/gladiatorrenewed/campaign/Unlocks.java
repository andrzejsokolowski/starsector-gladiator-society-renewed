package gladiatorrenewed.campaign;

import java.util.HashSet;
import java.util.Set;

import com.fs.starfarer.api.EveryFrameScript;
import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.BaseCampaignEventListener;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.EngagementResultForFleetAPI;
import com.fs.starfarer.api.campaign.econ.MarketAPI;
import com.fs.starfarer.api.campaign.econ.SubmarketAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.combat.EngagementResultAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.impl.campaign.ids.Submarkets;
import com.fs.starfarer.api.util.IntervalUtil;

import gladiatorrenewed.Ids;
import gladiatorrenewed.Progress;
import gladiatorrenewed.Settings;
import gladiatorrenewed.content.BattleSpec;
import gladiatorrenewed.content.Catalog;

/**
 * Opens boss replays and the Abyss Pit. A boss opens when the player wins a battle (outside the arena) in which
 * one of its hulls was destroyed or disabled, or when one of its flags or skills is set (fights won before this
 * mod was installed). The Abyss Pit opens once the player has RAT's Abyssal Requiem skill and the Primordial
 * Core has been in the fleet cargo, a storage or a ship.
 */
public final class Unlocks extends BaseCampaignEventListener implements EveryFrameScript {

    private final IntervalUtil daily = new IntervalUtil(0.5f, 1f);
    private boolean firstCheck = true;

    public Unlocks() {
        super(false);
    }

    public static boolean bossOpen(BattleSpec boss) {
        return Settings.allBossesOpen || Progress.has("boss_open:" + boss.id);
    }

    public static boolean abyssOpen() {
        return Progress.has("abyss_open");
    }

    public static boolean ratOn() {
        return Catalog.modOn(Ids.RAT_ID);
    }

    @Override
    public void reportPlayerEngagement(EngagementResultAPI result) {
        try {
            if (result == null || !result.didPlayerWin()) return;
            // Arena fights never open a replay: the real boss has to be beaten in the campaign. (The result's
            // fleet is the battle's combined fleet, which does not carry the arena flag, so ask the arena.)
            if (gladiatorrenewed.battle.BattleState.current() != null) return;
            EngagementResultForFleetAPI loser = result.getLoserResult();
            if (loser == null) return;
            CampaignFleetAPI fleet = loser.getFleet();
            if (fleet != null && fleet.getMemoryWithoutUpdate().getBoolean(Ids.ARENA_FLEET_FLAG)) return;
            Set<String> hulls = new HashSet<>();
            for (FleetMemberAPI m : loser.getDestroyed()) addHulls(hulls, m);
            for (FleetMemberAPI m : loser.getDisabled()) addHulls(hulls, m);
            for (BattleSpec boss : Catalog.bosses()) {
                for (String hull : boss.unlockHulls) {
                    if (hulls.contains(hull)) {
                        open(boss);
                        break;
                    }
                }
            }
        } catch (Throwable t) {
            Global.getLogger(Unlocks.class).warn("Gladiator Society - Renewed: unlock check after a battle failed", t);
        }
    }

    /** The ship's own hull id (a skin's id for skins) and its base hull id. */
    private static void addHulls(Set<String> hulls, FleetMemberAPI m) {
        if (m == null || m.getHullSpec() == null) return;
        hulls.add(m.getHullSpec().getHullId());
        if (m.getHullSpec().getBaseHullId() != null) hulls.add(m.getHullSpec().getBaseHullId());
    }

    private static void open(BattleSpec boss) {
        if (Progress.mark("boss_open:" + boss.id)) {
            Global.getSector().getCampaignUI().addMessage("Gladiator Society: the " + boss.name + " replay is open in the arena.");
        }
    }

    /** Flags, skills and the Abyss Pit: on load and about once a day. */
    public static void checkAll() {
        MemoryAPI memory = Global.getSector().getMemoryWithoutUpdate();
        for (BattleSpec boss : Catalog.bosses()) {
            if (Progress.has("boss_open:" + boss.id)) continue;
            boolean open = false;
            for (String flag : boss.unlockFlags) {
                if (truthy(memory, flag)) {
                    open = true;
                    break;
                }
            }
            if (!open) {
                for (String skill : boss.unlockSkills) {
                    if (Global.getSector().getPlayerStats().getSkillLevel(skill) > 0) {
                        open = true;
                        break;
                    }
                }
            }
            if (open) open(boss);
        }
        checkAbyss();
    }

    static boolean truthy(MemoryAPI memory, String key) {
        if (key == null || !memory.contains(key)) return false;
        Object v = memory.get(key);
        if (v instanceof Boolean) return (Boolean) v;
        if (v instanceof Number) return ((Number) v).floatValue() > 0f;
        return v != null;
    }

    private static void checkAbyss() {
        if (!ratOn() || abyssOpen()) return;
        if (!Progress.has("primordial_core_seen") && coreSeen()) Progress.mark("primordial_core_seen");
        if (Progress.has("primordial_core_seen")
                && Global.getSector().getPlayerStats().getSkillLevel(Ids.RAT_REQUIEM_SKILL) > 0) {
            Progress.mark("abyss_open");
            Global.getSector().getCampaignUI().addMessage("Gladiator Society: the Abyss Pit is open in the arena.");
        }
    }

    private static boolean coreSeen() {
        CampaignFleetAPI player = Global.getSector().getPlayerFleet();
        if (player == null) return false;
        if (player.getCargo().getCommodityQuantity(Ids.RAT_PRIMORDIAL_CORE) > 0) return true;
        for (FleetMemberAPI m : player.getFleetData().getMembersListCopy()) {
            if (m.getCaptain() != null && Ids.RAT_PRIMORDIAL_CORE.equals(m.getCaptain().getAICoreId())) return true;
        }
        for (MarketAPI market : Global.getSector().getEconomy().getMarketsCopy()) {
            SubmarketAPI storage = market.getSubmarket(Submarkets.SUBMARKET_STORAGE);
            if (storage != null && storage.getCargo() != null
                    && storage.getCargo().getCommodityQuantity(Ids.RAT_PRIMORDIAL_CORE) > 0) return true;
        }
        return false;
    }

    // ---- the daily check (transient script, added on every load) ----

    @Override
    public boolean isDone() {
        return false;
    }

    @Override
    public boolean runWhilePaused() {
        return false;
    }

    @Override
    public void advance(float amount) {
        float days = Global.getSector().getClock().convertToDays(amount);
        daily.advance(days);
        if (firstCheck || daily.intervalElapsed()) {
            firstCheck = false;
            try {
                checkAll();
            } catch (Throwable t) {
                Global.getLogger(Unlocks.class).warn("Gladiator Society - Renewed: daily unlock check failed", t);
            }
        }
    }
}
