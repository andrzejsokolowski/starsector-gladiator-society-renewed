package gladiatorrenewed.battle;

import com.fs.starfarer.api.impl.campaign.FleetEncounterContext;
import com.fs.starfarer.api.impl.campaign.FleetInteractionDialogPluginImpl;

/**
 * The vanilla fleet encounter with no experience: arena fights give the player and the officers no XP (and so no
 * new officer to hire, which needs XP gained). The vanilla dialog makes its encounter context in a field
 * initializer and never replaces it, so swapping it in the constructor is enough.
 */
public final class ArenaEncounter extends FleetInteractionDialogPluginImpl {

    /** The vanilla encounter context minus {@link #gainXP()}. */
    public static final class NoXpContext extends FleetEncounterContext {
        @Override
        public void gainXP() {
            // Not an XP farm: arena fights give no experience.
        }
    }

    public ArenaEncounter(FIDConfig config) {
        super(config);
        context = new NoXpContext();
    }
}
