package gladiatorrenewed.content;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.json.JSONObject;

/**
 * A wave run (Endless Battle, Ridiculous Wave Mode): the waves of one run, the faction pool for random waves, guest
 * bosses, and what each wave pays.
 */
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

    /** Another faction fighting beside a random wave's faction, with a share of its points. */
    public static final class Mix {
        public final String faction;
        public final float share;

        Mix(String faction, float share) {
            this.faction = faction;
            this.share = Math.max(0f, Math.min(0.9f, share));
        }
    }

    /** A faction for random waves, from wave {@code minWave} to {@code maxWave} (0: no limit). */
    public static final class FactionEntry {
        public final String id;
        public final int minWave;
        public final int maxWave;
        public final List<Mix> mixes;

        FactionEntry(String id, int minWave, int maxWave, List<Mix> mixes) {
            this.id = id;
            this.minWave = minWave;
            this.maxWave = maxWave;
            this.mixes = Collections.unmodifiableList(mixes);
        }

        public boolean fits(int wave) {
            return wave >= minWave && (maxWave <= 0 || wave <= maxWave);
        }
    }

    /** A boss flagship from the Boss Replays that joins a wave, picked by the boss's difficulty. */
    public static final class Guest {
        public final int wave;
        public final List<String> difficulties;

        Guest(int wave, List<String> difficulties) {
            this.wave = wave;
            this.difficulties = Collections.unmodifiableList(difficulties);
        }
    }

    public final List<WaveSpec> waves;
    /** Factions for random waves; entries whose mod is missing were dropped at load. */
    public final List<FactionEntry> factions;
    public final List<Guest> guests;
    /** Boss replay ids that never come as guests. */
    public final List<String> guestExclude;
    public final List<Milestone> milestones;
    /** Pay for the highest wave beaten: this times the wave number squared. */
    public final int creditsPerWaveSquared;
    /** Pay for beating every wave (replaces the formula). */
    public final int finalCredits;
    public final List<DropEntry> drops;

    public EndlessConfig(List<WaveSpec> waves, List<FactionEntry> factions, List<Guest> guests, List<String> guestExclude,
                         List<Milestone> milestones, int creditsPerWaveSquared, int finalCredits, List<DropEntry> drops) {
        this.waves = Collections.unmodifiableList(waves);
        this.factions = Collections.unmodifiableList(factions);
        this.guests = Collections.unmodifiableList(guests);
        this.guestExclude = Collections.unmodifiableList(guestExclude);
        this.milestones = Collections.unmodifiableList(milestones);
        this.creditsPerWaveSquared = creditsPerWaveSquared;
        this.finalCredits = finalCredits;
        this.drops = Collections.unmodifiableList(drops);
    }

    /** Reads a run; {@code waves} are already resolved (fallbacks applied) by the caller. */
    static EndlessConfig from(JSONObject o, List<WaveSpec> waves) {
        List<FactionEntry> factions = new ArrayList<>();
        for (JSONObject f : Json.objects(o, "factions")) {
            String id = Json.str(f, "id", null);
            if (id == null || !Catalog.modOn(Json.str(f, "requiresMod", null))) continue;
            List<Mix> mixes = new ArrayList<>();
            for (JSONObject m : Json.objects(f, "mix")) {
                String mf = Json.str(m, "faction", null);
                if (mf != null && Catalog.modOn(Json.str(m, "requiresMod", null))) mixes.add(new Mix(mf, Json.number(m, "share", 0.3f)));
            }
            factions.add(new FactionEntry(id, Json.integer(f, "minWave", 1), Json.integer(f, "maxWave", 0), mixes));
        }
        List<Guest> guests = new ArrayList<>();
        for (JSONObject g : Json.objects(o, "guests")) guests.add(new Guest(Json.integer(g, "wave", 0), Json.strings(g, "difficulty")));
        List<Milestone> milestones = new ArrayList<>();
        for (JSONObject m : Json.objects(o, "milestones")) {
            List<ItemEntry> items = new ArrayList<>();
            for (JSONObject i : Json.objects(m, "items")) items.add(ItemEntry.from(i));
            milestones.add(new Milestone(Json.integer(m, "wave", 0), items, Json.strings(m, "prizes")));
        }
        List<DropEntry> drops = new ArrayList<>();
        for (JSONObject d : Json.objects(o, "drops")) drops.add(DropEntry.from(d));
        return new EndlessConfig(waves, factions, guests, Json.strings(o, "guestExclude"), milestones,
                Json.integer(o, "creditsPerWaveSquared", 1000), Json.integer(o, "finalCredits", 1000000), drops);
    }

    /** Credits for a run whose highest beaten wave is {@code wave}. */
    public int creditsFor(int wave) {
        if (wave <= 0) return 0;
        if (wave >= waves.size()) return finalCredits;
        return creditsPerWaveSquared * wave * wave;
    }

    public Guest guestFor(int waveNumber) {
        for (Guest g : guests) if (g.wave == waveNumber) return g;
        return null;
    }
}
