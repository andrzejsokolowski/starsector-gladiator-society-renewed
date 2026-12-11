package gladiatorrenewed.battle;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import org.apache.log4j.Logger;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CargoAPI;
import com.fs.starfarer.api.campaign.SpecialItemData;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.fleet.FleetMemberType;

import gladiatorrenewed.Progress;
import gladiatorrenewed.Settings;
import gladiatorrenewed.content.BattleSpec;
import gladiatorrenewed.content.Catalog;
import gladiatorrenewed.content.EndlessConfig;
import gladiatorrenewed.content.ItemEntry;
import gladiatorrenewed.content.Prize;

/**
 * Pays a won fight: credits and items go on the loot screen (the cargo the game shows after the battle), ships join
 * the fleet. Unique prizes are given once per save.
 */
public final class Rewards {

    private static final Logger LOG = Global.getLogger(Rewards.class);

    private Rewards() {}

    /** Credits for the fight as it ended, with the player's multiplier. */
    public static int credits(BattleState st) {
        int base;
        if (st.spec.waveRun) {
            EndlessConfig run = Catalog.waveRun(st.spec.category);
            base = run == null ? 0 : run.creditsFor(st.beatenWaves);
        } else {
            base = st.spec.credits;
        }
        return Math.round(base * Settings.creditMult);
    }

    /** Puts every reward of a won fight into {@code loot} (or the fleet, for ships). Once per fight. */
    public static void give(BattleState st, CargoAPI loot) {
        if (st.rewardsGiven) return;
        st.rewardsGiven = true;
        Random random = new Random();
        int credits = credits(st);
        if (credits > 0) {
            // Paid straight to the player: the loot screen shows credits but never pays them.
            Global.getSector().getPlayerFleet().getCargo().getCredits().add(credits);
            st.creditsGiven = credits;
            st.rewardLines.add("Arena purse: " + com.fs.starfarer.api.util.Misc.getDGSCredits(credits));
        }
        List<ItemEntry> items = new ArrayList<>(st.spec.items);
        List<String> prizes = new ArrayList<>(st.spec.prizes);
        EndlessConfig run = st.spec.waveRun ? Catalog.waveRun(st.spec.category) : null;
        if (run != null) {
            for (EndlessConfig.Milestone m : run.milestones) {
                if (m.wave > st.beatenWaves) continue;
                items.addAll(m.items);
                prizes.addAll(m.prizes);
            }
        }
        // Prize weapons no ship could carry: given for beating the wave that should have carried them.
        for (java.util.Map.Entry<String, Integer> e : st.loosePrizes.entrySet()) {
            if (!st.spec.waveRun || st.beatenWaves > e.getValue()) prizes.add(e.getKey());
        }
        for (ItemEntry item : items) {
            if (random.nextFloat() > item.chance) continue;
            give(item, loot, random, st.rewardLines, 0);
        }
        for (String id : prizes) {
            Prize prize = Catalog.prize(id);
            if (prize == null || Progress.has("prize:" + id)) continue;
            if (give(prize.item, loot, random, st.rewardLines, 0)) {
                Progress.mark("prize:" + id);
                st.rewardLines.add("Unique prize won: " + prize.name);
            }
        }
    }

    /**
     * Unique prize weapons in the loot (dropped by the ships that carried them, or from a reward pool): each counts
     * as won the first time, which completes its achievement.
     */
    public static void claimDroppedPrizes(BattleState st, CargoAPI loot) {
        if (loot == null) return;
        for (Prize prize : Catalog.prizes().values()) {
            if (prize.item == null || !"weapon".equals(prize.item.type)) continue;
            if (Progress.has("prize:" + prize.id) || loot.getNumWeapons(prize.item.id) <= 0) continue;
            Progress.mark("prize:" + prize.id);
            st.rewardLines.add("Unique prize won: " + prize.name);
        }
    }

    /** One item into the loot (or a ship into the fleet). False when the game has no such thing. */
    static boolean give(ItemEntry item, CargoAPI loot, Random random, List<String> lines, int depth) {
        if (item == null || item.id == null || !Catalog.modOn(item.requiresMod)) return false;
        try {
            switch (item.type) {
                case "pool": {
                    if (depth > 2) return false;
                    List<ItemEntry> pool = new ArrayList<>(Catalog.pool(item.id));
                    while (!pool.isEmpty()) {
                        ItemEntry pick = pool.remove(random.nextInt(pool.size()));
                        if (give(withCount(pick, item.count), loot, random, lines, depth + 1)) return true;
                    }
                    return false;
                }
                // Some spec getters throw for an unknown id and some return null: both mean "skip".
                case "weapon":
                    if (Global.getSettings().getWeaponSpec(item.id) == null) return false;
                    loot.addWeapons(item.id, item.count);
                    return true;
                case "fighter":
                    if (Global.getSettings().getFighterWingSpec(item.id) == null) return false;
                    loot.addFighters(item.id, item.count);
                    return true;
                case "commodity":
                    if (Global.getSettings().getCommoditySpec(item.id) == null) return false;
                    loot.addCommodity(item.id, item.count);
                    return true;
                case "special":
                    if (Global.getSettings().getSpecialItemSpec(item.id) == null) return false;
                    loot.addSpecial(new SpecialItemData(item.id, item.data), item.count);
                    return true;
                case "ship_bp":
                    if (Global.getSettings().getHullSpec(item.id) == null) return false;
                    loot.addSpecial(new SpecialItemData("ship_bp", item.id), item.count);
                    return true;
                case "weapon_bp":
                    if (Global.getSettings().getWeaponSpec(item.id) == null) return false;
                    loot.addSpecial(new SpecialItemData("weapon_bp", item.id), item.count);
                    return true;
                case "fighter_bp":
                    if (Global.getSettings().getFighterWingSpec(item.id) == null) return false;
                    loot.addSpecial(new SpecialItemData("fighter_bp", item.id), item.count);
                    return true;
                case "modspec":
                    if (Global.getSettings().getHullModSpec(item.id) == null) return false;
                    loot.addSpecial(new SpecialItemData("modspec", item.id), item.count);
                    return true;
                case "ship": {
                    if (!Catalog.variantExists(item.id)) return false;
                    for (int i = 0; i < item.count; i++) {
                        FleetMemberAPI member = Global.getFactory().createFleetMember(FleetMemberType.SHIP, item.id);
                        member.getRepairTracker().setCR(member.getRepairTracker().getMaxCR());
                        Global.getSector().getPlayerFleet().getFleetData().addFleetMember(member);
                        lines.add("Joined your fleet: " + member.getHullSpec().getHullNameWithDashClass());
                    }
                    return true;
                }
                default:
                    LOG.warn("Gladiator Society - Renewed: unknown reward type " + item.type);
                    return false;
            }
        } catch (Throwable t) {
            LOG.warn("Gladiator Society - Renewed: reward " + item.type + " " + item.id + " is not in this game, skipped");
            return false;
        }
    }

    private static ItemEntry withCount(ItemEntry pick, int count) {
        if (count <= 1) return pick;
        return new ItemEntry(pick.type, pick.id, pick.data, pick.count * count, 1f, pick.requiresMod);
    }

    /** Whether this fight is a wave run that ended with at least one wave beaten. */
    public static boolean runCounts(BattleState st) {
        return st.spec.waveRun && st.beatenWaves > 0;
    }

    static boolean isBoss(BattleSpec spec) {
        return spec.category == BattleSpec.Category.BOSS;
    }
}
