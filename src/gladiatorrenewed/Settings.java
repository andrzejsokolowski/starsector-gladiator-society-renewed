package gladiatorrenewed;

import com.fs.starfarer.api.Global;
import org.apache.log4j.Logger;

/**
 * The player's choices from LunaLib's settings screen (read at start, on every load and whenever they change).
 * The defaults below apply until LunaLib answers.
 */
public final class Settings {

    private static final Logger LOG = Global.getLogger(Settings.class);

    /** Chance, 0 to 1, that a beaten enemy ship can be recovered after an arena fight. */
    public static volatile float recoveryChance = 0.2f;
    /** Every arena credit reward times this. */
    public static volatile float creditMult = 1f;
    /** Share, 0 to 1, of the salvage from beaten ships that stays on the loot screen. */
    public static volatile float lootShare = 0.5f;
    /** Seconds before the next wave comes in even when the current one still fights. */
    public static volatile float waveTimer = 150f;
    /** The next wave comes in when this share (0 to 1) of the current wave's strength is left. */
    public static volatile float waveLeft = 0.2f;
    /** Every boss replay open from the start. */
    public static volatile boolean allBossesOpen = false;
    /** Bosses get harder with every win (Rule Book - Renewed). */
    public static volatile boolean heat = true;
    /** Wins against one boss per heat step. */
    public static volatile int heatWinsPerStep = 1;
    /** Most heat steps a boss can reach. */
    public static volatile int heatMaxSteps = 9;

    private static boolean listening;

    private Settings() {}

    public static synchronized void load() {
        try {
            if (!listening) {
                listening = true;
                LunaBridge.listen();
            }
            recoveryChance = clamp(integer("gsr_recoveryChance", 20), 0, 100) / 100f;
            creditMult = clamp(number("gsr_creditMult", 1f), 0.1f, 10f);
            lootShare = clamp(integer("gsr_lootPercent", 50), 0, 100) / 100f;
            waveTimer = clamp(integer("gsr_waveTimer", 150), 20, 900);
            waveLeft = clamp(integer("gsr_waveLeft", 20), 0, 90) / 100f;
            allBossesOpen = bool("gsr_allBossesOpen", false);
            heat = bool("gsr_heat", true);
            heatWinsPerStep = (int) clamp(integer("gsr_heatWinsPerStep", 1), 1, 20);
            heatMaxSteps = (int) clamp(integer("gsr_heatMaxSteps", 9), 0, 40);
        } catch (Throwable t) {
            LOG.error("Gladiator Society - Renewed: could not read LunaLib settings, using the defaults", t);
        }
    }

    private static boolean bool(String key, boolean fallback) {
        Boolean v = LunaBridge.bool(key);
        return v == null ? fallback : v;
    }

    private static float number(String key, float fallback) {
        Double v = LunaBridge.number(key);
        return v == null ? fallback : v.floatValue();
    }

    private static float integer(String key, int fallback) {
        Integer v = LunaBridge.integer(key);
        return v == null ? fallback : v;
    }

    private static float clamp(float v, float min, float max) {
        return Math.max(min, Math.min(max, v));
    }
}
