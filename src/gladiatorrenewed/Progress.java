package gladiatorrenewed;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;

/**
 * What the player has done in the arena in this save: counts and flags in the save's persistent data, as plain
 * maps of strings and numbers. Every value is mirrored into sector memory as {@code $gsr_<key>} (":" becomes
 * "_"), which is what the Achievements - Renewed rows read. Those memory key names are a contract: never rename.
 */
public final class Progress {

    private static final String COUNTS_KEY = "gsr_counts";
    private static final String FLAGS_KEY = "gsr_flags";

    // Count keys.
    public static final String ARENA_WINS = "arenaWins";
    public static final String BOUNTIES_WON = "bountiesWon";
    public static final String PITCHED_WON = "pitchedWon";
    public static final String PILOT_WON = "pilotWon";
    public static final String BOSS_WINS = "bossWins";
    public static final String BOSSES_BEATEN = "bossesBeaten";
    public static final String FLEET_BATTLES_WON = "fleetBattlesWon";
    public static final String ENDLESS_BEST = "endlessBest";
    public static final String ENDLESS_RUNS = "endlessRuns";
    public static final String ENDLESS_FULL = "endlessFull";
    public static final String ABYSS_WINS = "abyssWins";
    public static final String CREDITS_WON = "creditsWon";
    public static final String NO_LOSS_WINS = "noLossWins";
    public static final String RIDICULOUS_BEST = "ridiculousBest";
    public static final String RIDICULOUS_RUNS = "ridiculousRuns";
    public static final String RIDICULOUS_FULL = "ridiculousFull";

    private Progress() {}

    @SuppressWarnings("unchecked")
    private static Map<String, Integer> counts() {
        Map<String, Object> data = Global.getSector().getPersistentData();
        Object stored = data.get(COUNTS_KEY);
        if (!(stored instanceof Map)) {
            stored = new HashMap<String, Integer>();
            data.put(COUNTS_KEY, stored);
        }
        return (Map<String, Integer>) stored;
    }

    @SuppressWarnings("unchecked")
    private static Set<String> flags() {
        Map<String, Object> data = Global.getSector().getPersistentData();
        Object stored = data.get(FLAGS_KEY);
        if (!(stored instanceof Set)) {
            stored = new HashSet<String>();
            data.put(FLAGS_KEY, stored);
        }
        return (Set<String>) stored;
    }

    public static int count(String key) {
        Integer v = counts().get(key);
        return v == null ? 0 : v;
    }

    public static void add(String key, int amount) {
        set(key, count(key) + amount);
    }

    public static void set(String key, int value) {
        counts().put(key, value);
        memory().set(memoryKey(key), value);
    }

    /** Raises a count to at least {@code value}. */
    public static void atLeast(String key, int value) {
        if (count(key) < value) set(key, value);
    }

    public static boolean has(String flag) {
        return flags().contains(flag);
    }

    /** Sets a flag; true when it was not set before. */
    public static boolean mark(String flag) {
        boolean added = flags().add(flag);
        memory().set(memoryKey(flag), true);
        return added;
    }

    /** Writes every value to sector memory again (on load: memory and persistent data are saved separately). */
    public static void syncMemory() {
        MemoryAPI memory = memory();
        for (Map.Entry<String, Integer> e : counts().entrySet()) memory.set(memoryKey(e.getKey()), e.getValue());
        for (String flag : flags()) memory.set(memoryKey(flag), true);
    }

    public static String memoryKey(String key) {
        return "$gsr_" + key.replace(':', '_');
    }

    private static MemoryAPI memory() {
        return Global.getSector().getMemoryWithoutUpdate();
    }
}
