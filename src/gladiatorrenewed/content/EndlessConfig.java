package gladiatorrenewed.content;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.json.JSONObject;

/** Endless Battle: the waves of one run, the faction pool for random waves, and what each wave pays. */
public final class EndlessConfig {

    /** Something given when a wave is beaten: items every run, prizes only the first time. */
    public static final class Milestone {
        public final int wave;
        public final List<ItemEntry> items;
        public final List<String> prizes;

        Milestone(int wave, List<ItemEntry> items, List<String> prizes) {
            this.wave = wave;
            this.items = Collections.unmodifiableList(items);
            this.prizes = Collections.unmodifiableList(prizes);
        }
    }

    public final List<WaveSpec> waves;
    /** Faction ids for random waves; entries whose mod is missing were dropped at load. */
    public final List<String> factions;
    public final List<Milestone> milestones;
    /** Pay for the highest wave beaten: this times the wave number squared. */
    public final int creditsPerWaveSquared;
    /** Pay for beating every wave (replaces the formula). */
    public final int finalCredits;
    public final List<DropEntry> drops;

    public EndlessConfig(List<WaveSpec> waves, List<String> factions, List<Milestone> milestones,
                         int creditsPerWaveSquared, int finalCredits, List<DropEntry> drops) {
        this.waves = Collections.unmodifiableList(waves);
        this.factions = Collections.unmodifiableList(factions);
        this.milestones = Collections.unmodifiableList(milestones);
        this.creditsPerWaveSquared = creditsPerWaveSquared;
        this.finalCredits = finalCredits;
        this.drops = Collections.unmodifiableList(drops);
    }

    static EndlessConfig from(JSONObject o, List<String> factions) {
        List<WaveSpec> waves = new ArrayList<>();
        for (JSONObject w : Json.objects(o, "waves")) waves.add(WaveSpec.from(w));
        List<Milestone> milestones = new ArrayList<>();
        for (JSONObject m : Json.objects(o, "milestones")) {
            List<ItemEntry> items = new ArrayList<>();
            for (JSONObject i : Json.objects(m, "items")) items.add(ItemEntry.from(i));
            milestones.add(new Milestone(Json.integer(m, "wave", 0), items, Json.strings(m, "prizes")));
        }
        List<DropEntry> drops = new ArrayList<>();
        for (JSONObject d : Json.objects(o, "drops")) drops.add(DropEntry.from(d));
        return new EndlessConfig(waves, factions, milestones, Json.integer(o, "creditsPerWaveSquared", 1000),
                Json.integer(o, "finalCredits", 1000000), drops);
    }

    /** Credits for a run whose highest beaten wave is {@code wave}. */
    public int creditsFor(int wave) {
        if (wave <= 0) return 0;
        if (wave >= waves.size()) return finalCredits;
        return creditsPerWaveSquared * wave * wave;
    }
}
