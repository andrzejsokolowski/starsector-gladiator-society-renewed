package gladiatorrenewed.content;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;

/**
 * Builds one wave run. Endless Battle: the configured waves, with a faction picked for every random group from the
 * factions allowed at that wave (strong factions only late, weak ones only early; some bring a second faction, as
 * Legio Infernalis brings its daemons), and a boss flagship from the Boss Replays as a guest in some waves.
 * Ridiculous Wave Mode: the authored waves as they are; the battle code refits every enemy.
 */
public final class EndlessRun {

    /** Hull tags of ships that never come as guests (they split, spawn others or need their own fight). */
    private static final String[] GUEST_BAD_TAGS = {"omega", "threat", "dweller", "monster"};

    private EndlessRun() {}

    public static BattleSpec build(BattleSpec.Category category, Random random) {
        EndlessConfig config = Catalog.waveRun(category);
        if (config == null || config.waves.isEmpty()) return null;
        boolean ridiculous = category == BattleSpec.Category.RIDICULOUS;
        List<WaveSpec> waves = new ArrayList<>();
        String last = null;
        for (int i = 0; i < config.waves.size(); i++) {
            WaveSpec wave = config.waves.get(i);
            int number = i + 1;
            EndlessConfig.FactionEntry picked = null;
            List<GroupEntry> groups = new ArrayList<>();
            for (GroupEntry g : wave.groups) {
                if (!"random".equals(g.faction)) {
                    groups.add(g);
                    continue;
                }
                if (picked == null) picked = pickFaction(config, number, last, random);
                float mainShare = 1f;
                for (EndlessConfig.Mix mix : picked.mixes) {
                    if (Global.getSector().getFaction(mix.faction) == null) continue;
                    groups.add(g.withFactionAndPoints(mix.faction, g.points * mix.share));
                    mainShare -= mix.share;
                }
                groups.add(g.withFactionAndPoints(picked.id, g.points * Math.max(0.1f, mainShare)));
            }
            if (picked != null) last = picked.id;
            String name = wave.name;
            if (name == null && picked != null) name = Global.getSector().getFaction(picked.id).getDisplayName();
            List<ShipEntry> ships = new ArrayList<>(wave.ships);
            EndlessConfig.Guest guest = config.guestFor(number);
            if (guest != null) {
                BattleSpec boss = pickGuest(config, guest, random);
                ShipEntry flagship = boss == null ? null : flagshipOf(boss);
                if (flagship != null) {
                    ships.add(flagship.asGuest());
                    name = (name == null ? "" : name + ", ") + "with " + boss.name;
                }
            }
            waves.add(wave.with(name, ships, groups));
        }
        String title = ridiculous ? "Ridiculous Wave Mode" : "Endless Battle";
        return new BattleSpec(ridiculous ? "ridiculous" : "endless", category, title, null, null, "pirates",
                Collections.<String>emptyList(), BattleSpec.KIND_BOUNTY, "Extreme",
                "One battle, " + waves.size() + " waves.", null, waves,
                Collections.<ShipEntry>emptyList(), Collections.<ShipEntry>emptyList(), null, 0,
                config.drops, Collections.<ItemEntry>emptyList(), Collections.<String>emptyList(),
                Collections.<String>emptyList(), Collections.<String>emptyList(), Collections.<String>emptyList(),
                false, true, ridiculous, ridiculous);
    }

    /** A faction allowed at this wave, not the same as the last wave's when there is a choice. */
    private static EndlessConfig.FactionEntry pickFaction(EndlessConfig config, int wave, String last, Random random) {
        List<EndlessConfig.FactionEntry> fits = new ArrayList<>();
        List<EndlessConfig.FactionEntry> any = new ArrayList<>();
        for (EndlessConfig.FactionEntry f : config.factions) {
            if (Global.getSector().getFaction(f.id) == null) continue;
            any.add(f);
            if (f.fits(wave)) fits.add(f);
        }
        List<EndlessConfig.FactionEntry> choices = !fits.isEmpty() ? fits : any;
        if (choices.isEmpty()) {
            return new EndlessConfig.FactionEntry("pirates", 1, 0, Collections.<EndlessConfig.Mix>emptyList());
        }
        if (choices.size() > 1 && last != null) {
            List<EndlessConfig.FactionEntry> other = new ArrayList<>();
            for (EndlessConfig.FactionEntry f : choices) if (!f.id.equals(last)) other.add(f);
            if (!other.isEmpty()) choices = other;
        }
        return choices.get(random.nextInt(choices.size()));
    }

    private static BattleSpec pickGuest(EndlessConfig config, EndlessConfig.Guest guest, Random random) {
        List<BattleSpec> choices = new ArrayList<>();
        for (BattleSpec boss : Catalog.bosses()) {
            if (config.guestExclude.contains(boss.id)) continue;
            if (boss.difficulty == null || !guest.difficulties.contains(boss.difficulty)) continue;
            ShipEntry flagship = flagshipOf(boss);
            if (flagship == null || !guestOk(flagship)) continue;
            choices.add(boss);
        }
        return choices.isEmpty() ? null : choices.get(random.nextInt(choices.size()));
    }

    /** The boss's own ship: the first-wave ship marked flagship, else the first listed ship. */
    static ShipEntry flagshipOf(BattleSpec boss) {
        if (boss.waves.isEmpty()) return null;
        WaveSpec first = boss.waves.get(0);
        for (ShipEntry s : first.ships) if (s.flagship) return s;
        return first.ships.isEmpty() ? null : first.ships.get(0);
    }

    private static boolean guestOk(ShipEntry ship) {
        if (ship.captain != null && (ship.captain.startsWith("core:omega") || ship.captain.startsWith("core:rat_primordial"))) return false;
        try {
            ShipHullSpecAPI hull = Global.getSettings().getVariant(ship.variant).getHullSpec();
            for (String tag : GUEST_BAD_TAGS) if (hull.hasTag(tag)) return false;
            return true;
        } catch (Throwable t) {
            return false;
        }
    }
}
