package gladiatorrenewed;

/** Ids shared across the mod. Memory keys read by other mods (Achievements - Renewed rows) never change. */
public final class Ids {

    public static final String MOD_ID = "gladiator_society_renewed";

    public static final String SYSTEM_ID = "gsr_colosseum";
    public static final String STAR_ID = "gsr_colosseum_star";
    public static final String STATION_ID = "gsr_arena_station";
    public static final String MARKET_ID = "gsr_arena_market";

    /** Sector memory flag on every arena fleet: picks this mod's battle creation plugin. */
    public static final String ARENA_FLEET_FLAG = "$gsr_arenaFleet";
    /** Tag on every arena fleet, so it can be found and cleaned up. */
    public static final String ARENA_FLEET_TAG = "gsr_arena_fleet";

    /** Rule Book - Renewed 2.2.0 contract: battle-only combat rules (see RuleBookBridge). */
    public static final String RULEBOOK_BATTLE_RULES = "$rbr_battleRules";
    public static final String RULEBOOK_ID = "rulebook_renewed";

    public static final String RAT_ID = "assortment_of_things";
    public static final String RAT_REQUIEM_SKILL = "rat_abyssal_requiem";
    public static final String RAT_PRIMORDIAL_CORE = "rat_primordial_core";

    private Ids() {}
}
