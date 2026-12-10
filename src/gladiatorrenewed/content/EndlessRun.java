package gladiatorrenewed.content;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

import com.fs.starfarer.api.Global;

/** Builds one Endless Battle run: the configured waves, with a faction picked for every random group. */
public final class EndlessRun {

    private EndlessRun() {}

    public static BattleSpec build(Random random) {
        EndlessConfig config = Catalog.endless();
        if (config == null || config.waves.isEmpty()) return null;
        List<String> pool = new ArrayList<>();
        for (String f : config.factions) if (Global.getSector().getFaction(f) != null) pool.add(f);
        if (pool.isEmpty()) pool.add("pirates");
        List<WaveSpec> waves = new ArrayList<>();
        String last = null;
        for (WaveSpec wave : config.waves) {
            String picked = null;
            List<GroupEntry> groups = new ArrayList<>();
            for (GroupEntry g : wave.groups) {
                if ("random".equals(g.faction)) {
                    if (picked == null) {
                        List<String> choices = new ArrayList<>(pool);
                        if (choices.size() > 1 && last != null) choices.remove(last);
                        picked = choices.get(random.nextInt(choices.size()));
                    }
                    groups.add(g.withFaction(picked));
                } else {
                    groups.add(g);
                }
            }
            if (picked != null) last = picked;
            String name = wave.name;
            if (name == null && picked != null) name = Global.getSector().getFaction(picked).getDisplayName();
            waves.add(new WaveSpec(name, wave.ships, groups));
        }
        return new BattleSpec("endless", BattleSpec.Category.ENDLESS, "Endless Battle", null, null, "pirates",
                Collections.<String>emptyList(), BattleSpec.KIND_BOUNTY, "Extreme",
                "One battle, " + waves.size() + " waves.", null, waves,
                Collections.<ShipEntry>emptyList(), Collections.<ShipEntry>emptyList(), null, 0,
                config.drops, Collections.<ItemEntry>emptyList(), Collections.<String>emptyList(),
                Collections.<String>emptyList(), Collections.<String>emptyList(), Collections.<String>emptyList(),
                false, true);
    }
}
