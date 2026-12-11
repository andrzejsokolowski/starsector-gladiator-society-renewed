package gladiatorrenewed.dialog;

import java.awt.Color;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.InteractionDialogAPI;
import com.fs.starfarer.api.campaign.InteractionDialogPlugin;
import com.fs.starfarer.api.campaign.OptionPanelAPI;
import com.fs.starfarer.api.campaign.TextPanelAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.combat.EngagementResultAPI;
import com.fs.starfarer.api.impl.campaign.RuleBasedInteractionDialogPluginImpl;
import com.fs.starfarer.api.util.Misc;

import gladiatorrenewed.Progress;
import gladiatorrenewed.battle.ArenaBattle;
import gladiatorrenewed.battle.BattleState;
import gladiatorrenewed.battle.RuleBookBridge;
import gladiatorrenewed.battle.Rewards;
import gladiatorrenewed.campaign.Unlocks;
import gladiatorrenewed.content.BattleSpec;
import gladiatorrenewed.content.Catalog;
import gladiatorrenewed.content.EndlessConfig;
import gladiatorrenewed.content.EndlessRun;
import gladiatorrenewed.content.Prize;
import gladiatorrenewed.content.RuleSet;
import gladiatorrenewed.content.ShipEntry;
import gladiatorrenewed.content.WaveSpec;

/** The arena menu on the Gladiator Society Arena station. Opened from the station's market dialog. */
public final class ArenaDialog implements InteractionDialogPlugin, ArenaBattle.Return {

    private static final int PAGE_SIZE = 8;
    private static final String MAIN = "gsr_main";
    private static final String BACK_TO_STATION = "gsr_station";
    private static final String BACK_TO_MAIN = "gsr_back_main";
    private static final String BACK_TO_LIST = "gsr_back_list";
    private static final String NEXT_PAGE = "gsr_next";
    private static final String PREV_PAGE = "gsr_prev";
    private static final String FIGHT = "gsr_fight";
    private static final String ENDLESS = "gsr_endless";
    private static final String START_RUN = "gsr_start_run";
    private static final String RIDICULOUS = "gsr_ridiculous";
    private static final String RECORDS = "gsr_records";

    private final InteractionDialogPlugin stationPlugin;
    private final Map<String, MemoryAPI> memoryMap;
    private InteractionDialogAPI dialog;
    private TextPanelAPI text;
    private OptionPanelAPI options;
    private BattleSpec.Category listCategory;
    private int page;
    private BattleSpec selected;
    /** The wave run whose page is open (Endless or Ridiculous). */
    private BattleSpec.Category runCategory = BattleSpec.Category.ENDLESS;

    /** A menu choice that opens a list or a fight. */
    private static final class Pick {
        final BattleSpec.Category category;
        final BattleSpec spec;

        Pick(BattleSpec.Category category, BattleSpec spec) {
            this.category = category;
            this.spec = spec;
        }
    }

    public ArenaDialog(InteractionDialogPlugin stationPlugin, Map<String, MemoryAPI> memoryMap) {
        this.stationPlugin = stationPlugin;
        this.memoryMap = memoryMap;
    }

    @Override
    public void init(InteractionDialogAPI dialog) {
        this.dialog = dialog;
        this.text = dialog.getTextPanel();
        this.options = dialog.getOptionPanel();
        showVisual();
        text.addPara("The Gladiator Society runs fights for any captain with a fleet, and pays whoever wins.");
        showMain();
    }

    private void showVisual() {
        dialog.getVisualPanel().showImagePortion("illustrations", "space_bar", 640, 400, 0, 0, 480, 300);
    }

    // ---- pages ----

    private void showMain() {
        options.clearOptions();
        int bounties = openBounties().size();
        options.addOption("Bounty Board (" + bounties + " open)", new Pick(BattleSpec.Category.BOUNTY, null));
        int open = 0;
        for (BattleSpec b : Catalog.bosses()) if (Unlocks.bossOpen(b)) open++;
        options.addOption("Boss Replays (" + open + " of " + Catalog.bosses().size() + " open)", new Pick(BattleSpec.Category.BOSS, null));
        if (Catalog.endless() != null) {
            options.addOption("Endless Battle (best: wave " + Progress.count(Progress.ENDLESS_BEST) + " of " + Catalog.endless().waves.size() + ")", ENDLESS);
        }
        if (Catalog.ridiculous() != null && Unlocks.ridiculousOpen()) {
            options.addOption("Ridiculous Wave Mode (best: wave " + Progress.count(Progress.RIDICULOUS_BEST) + " of " + Catalog.ridiculous().waves.size() + ")", RIDICULOUS);
        }
        if (!Catalog.fleetBattles().isEmpty()) options.addOption("Fleet Battles", new Pick(BattleSpec.Category.FLEET, null));
        if (Unlocks.ratOn() && !Catalog.abyss().isEmpty()) {
            Pick abyss = new Pick(BattleSpec.Category.ABYSS, null);
            options.addOption("Abyss Pit", abyss);
            if (!Unlocks.abyssOpen()) {
                options.setEnabled(abyss, false);
                options.setTooltip(abyss, "Opens after you beat the Primordial in the abyss.");
            }
        }
        options.addOption("Arena records", RECORDS);
        options.addOption("Back to the station", BACK_TO_STATION);
        options.setShortcut(BACK_TO_STATION, org.lwjgl.input.Keyboard.KEY_ESCAPE, false, false, false, true);
    }

    private List<BattleSpec> openBounties() {
        List<BattleSpec> out = new ArrayList<>();
        for (BattleSpec b : Catalog.bounties()) {
            if (Progress.count("bounty:" + b.id) > 0) continue;
            out.add(b);
        }
        return out;
    }

    private List<BattleSpec> entries(BattleSpec.Category category) {
        switch (category) {
            case BOUNTY: return openBounties();
            case BOSS: return Catalog.bosses();
            case FLEET: return Catalog.fleetBattles();
            case ABYSS: return Catalog.abyss();
            default: return new ArrayList<>();
        }
    }

    private void showList(BattleSpec.Category category) {
        listCategory = category;
        options.clearOptions();
        List<BattleSpec> all = entries(category);
        if (all.isEmpty()) {
            text.addPara(category == BattleSpec.Category.BOUNTY ? "Every bounty on the board has been won." : "Nothing to fight here yet.");
        }
        int pages = Math.max(1, (all.size() + PAGE_SIZE - 1) / PAGE_SIZE);
        page = Math.max(0, Math.min(page, pages - 1));
        for (int i = page * PAGE_SIZE; i < Math.min(all.size(), (page + 1) * PAGE_SIZE); i++) {
            BattleSpec spec = all.get(i);
            Pick pick = new Pick(category, spec);
            if (category == BattleSpec.Category.BOSS && !Unlocks.bossOpen(spec)) {
                options.addOption("Locked: " + spec.name + (spec.source != null ? " (" + spec.source + ")" : ""), pick);
                options.setEnabled(pick, false);
                options.setTooltip(pick, "Opens after you beat this boss in your campaign.");
                continue;
            }
            options.addOption(lineFor(spec), pick);
        }
        if (page > 0) options.addOption("Previous page", PREV_PAGE);
        if (page < pages - 1) options.addOption("Next page", NEXT_PAGE);
        options.addOption("Back", BACK_TO_MAIN);
        options.setShortcut(BACK_TO_MAIN, org.lwjgl.input.Keyboard.KEY_ESCAPE, false, false, false, true);
    }

    private String lineFor(BattleSpec spec) {
        StringBuilder sb = new StringBuilder();
        if (BattleSpec.KIND_PITCHED.equals(spec.kind)) sb.append("Pitched Challenge: ");
        if (BattleSpec.KIND_PILOT.equals(spec.kind)) sb.append("Pilot Test Challenge: ");
        sb.append(spec.name);
        if (spec.difficulty != null) sb.append(" [").append(spec.difficulty).append("]");
        int wins = Progress.count(spec.category.name().toLowerCase() + ":" + spec.id);
        if (wins > 0 && spec.category != BattleSpec.Category.BOUNTY) sb.append(" - won ").append(wins).append(wins == 1 ? " time" : " times");
        return sb.toString();
    }

    private int heatSteps(BattleSpec spec) {
        if (spec.category != BattleSpec.Category.BOSS || !spec.heat) return 0;
        return RuleBookBridge.heatSteps(Progress.count("boss:" + spec.id));
    }

    private void showDetail(BattleSpec spec) {
        selected = spec;
        options.clearOptions();
        Color hl = Misc.getHighlightColor();
        text.addPara(spec.name, hl);
        if (spec.captainName != null) text.addPara("Captain: %s", hl, spec.captainName);
        if (spec.source != null) text.addPara("From: %s", hl, spec.source);
        if (spec.difficulty != null) text.addPara("Difficulty: %s", hl, spec.difficulty);
        if (spec.description != null && !spec.description.isEmpty()) text.addPara(spec.description);
        if (BattleSpec.KIND_PITCHED.equals(spec.kind)) {
            text.addPara("Pitched Challenge battle: your own fleet fights with the rule set below instead of your own combat rules.");
        }
        if (spec.isPilotTest()) {
            text.addPara("Pilot Test Challenge: you fly the ships below. Your own fleet sits this one out and risks nothing.");
            for (ShipEntry s : spec.pilot) text.addPara("  %s", hl, shipLine(s));
        }
        int ships = 0;
        for (WaveSpec w : spec.waves) for (ShipEntry s : w.ships) ships += s.count;
        if (spec.waves.size() > 1) text.addPara("Waves: %s", hl, String.valueOf(spec.waves.size()));
        if (ships > 0) text.addPara("Named enemy ships: %s, plus any escorts", hl, String.valueOf(ships));
        if (!spec.allies.isEmpty()) {
            text.addPara("Allied ships fight beside you:");
            for (ShipEntry s : spec.allies) text.addPara("  %s", hl, shipLine(s));
        }
        int heat = heatSteps(spec);
        RuleSet rules = RuleBookBridge.merge(spec.rules, heat > 0 ? RuleBookBridge.heatRules(heat) : null);
        if (rules != null && !rules.isEmpty() && RuleBookBridge.ruleBookOn()) {
            text.addPara(RuleSet.REPLACE.equals(rules.mode) ? "Rules for this fight (your own combat rules are off):"
                    : "Extra rules for this fight (on top of your own):");
            for (String line : RuleBookBridge.describe(rules)) text.addPara("  " + line, Misc.getNegativeHighlightColor());
            if (heat > 0) text.addPara("The Society raised this replay %s steps for your past wins.", hl, String.valueOf(heat));
        }
        if (spec.credits > 0) {
            text.addPara("Purse: %s", hl, Misc.getDGSCredits(spec.credits * gladiatorrenewed.Settings.creditMult));
        }
        text.addPara("Enemy ships beaten in an arena fight can be recovered %s of the time"
                + (spec.category == BattleSpec.Category.BOSS ? ", never the boss's own ships." : "."), hl,
                Math.round(gladiatorrenewed.Settings.recoveryChance * 100f) + "%");
        options.addOption("Fight", FIGHT);
        options.addOption("Back", BACK_TO_LIST);
        options.setShortcut(BACK_TO_LIST, org.lwjgl.input.Keyboard.KEY_ESCAPE, false, false, false, true);
    }

    private static String shipLine(ShipEntry s) {
        String name = s.variant;
        try {
            name = Global.getSettings().getVariant(s.variant).getHullSpec().getHullNameWithDashClass();
        } catch (Throwable ignored) {
        }
        return (s.count > 1 ? s.count + "x " : "") + name;
    }

    private void showRun(BattleSpec.Category category) {
        options.clearOptions();
        runCategory = category;
        EndlessConfig config = Catalog.waveRun(category);
        if (config == null) {
            showMain();
            return;
        }
        boolean ridiculous = category == BattleSpec.Category.RIDICULOUS;
        Color hl = Misc.getHighlightColor();
        int n = config.waves.size();
        if (ridiculous) {
            text.addPara("Ridiculous Wave Mode: one battle, %s waves. Every enemy carries Omega, Threat and abyssal weapons (and Superweapons Arsenal weapons when that mod is on), 4 or 5 S-mods, and an Omega core, a daemon core or a level 12 reckless officer.", hl,
                    String.valueOf(n));
            text.addPara("A wave comes in only when the one before it is gone, to the last ship.");
        } else {
            text.addPara("Endless Battle: one battle, %s waves. A wave comes in when the one before it is nearly beaten, or after a while. After an Omega wave, the next one waits until the last Omega ship is gone.", hl,
                    String.valueOf(n));
        }
        text.addPara("The run ends when you retreat or have nothing left to fight with. It counts as a win: you keep the field, recover your disabled ships and are paid for the highest wave you beat.");
        int first = Math.max(1, Math.round(n * 0.4f));
        int second = Math.max(first + 1, Math.round(n * 0.8f));
        float mult = gladiatorrenewed.Settings.creditMult;
        text.addPara("Pay: %s for wave " + first + ", %s for wave " + second + ", %s for all %s.", hl,
                Misc.getDGSCredits(config.creditsFor(first) * mult),
                Misc.getDGSCredits(config.creditsFor(second) * mult),
                Misc.getDGSCredits(config.creditsFor(n) * mult),
                String.valueOf(n));
        text.addPara("Some waves hide a prize the first time you beat them.");
        String best = ridiculous ? Progress.RIDICULOUS_BEST : Progress.ENDLESS_BEST;
        String runs = ridiculous ? Progress.RIDICULOUS_RUNS : Progress.ENDLESS_RUNS;
        text.addPara("Your best: wave %s. Runs finished: %s.", hl, String.valueOf(Progress.count(best)),
                String.valueOf(Progress.count(runs)));
        options.addOption("Start a run", START_RUN);
        options.addOption("Back", BACK_TO_MAIN);
        options.setShortcut(BACK_TO_MAIN, org.lwjgl.input.Keyboard.KEY_ESCAPE, false, false, false, true);
    }

    private void showRecords() {
        options.clearOptions();
        Color hl = Misc.getHighlightColor();
        text.addPara("Arena wins: %s", hl, String.valueOf(Progress.count(Progress.ARENA_WINS)));
        text.addPara("Bounties won: %s of %s", hl, String.valueOf(Progress.count(Progress.BOUNTIES_WON)), String.valueOf(Catalog.bounties().size()));
        text.addPara("Bosses beaten: %s, boss wins: %s", hl, String.valueOf(Progress.count(Progress.BOSSES_BEATEN)), String.valueOf(Progress.count(Progress.BOSS_WINS)));
        text.addPara("Fleet Battles won: %s", hl, String.valueOf(Progress.count(Progress.FLEET_BATTLES_WON)));
        text.addPara("Endless Battle best: wave %s, full runs: %s", hl, String.valueOf(Progress.count(Progress.ENDLESS_BEST)), String.valueOf(Progress.count(Progress.ENDLESS_FULL)));
        if (Unlocks.ridiculousOpen()) {
            text.addPara("Ridiculous Wave Mode best: wave %s, full runs: %s", hl, String.valueOf(Progress.count(Progress.RIDICULOUS_BEST)), String.valueOf(Progress.count(Progress.RIDICULOUS_FULL)));
        }
        if (Unlocks.ratOn()) text.addPara("Abyss Pit wins: %s", hl, String.valueOf(Progress.count(Progress.ABYSS_WINS)));
        text.addPara("Credits won in the arena: %s", hl, Misc.getDGSCredits(Progress.count(Progress.CREDITS_WON)));
        options.addOption("Back", BACK_TO_MAIN);
        options.setShortcut(BACK_TO_MAIN, org.lwjgl.input.Keyboard.KEY_ESCAPE, false, false, false, true);
    }

    // ---- choices ----

    @Override
    public void optionSelected(String optionText, Object data) {
        if (optionText != null && !(data instanceof Pick && ((Pick) data).spec == null)) text.addPara(optionText, Misc.getButtonTextColor());
        if (data instanceof Pick) {
            Pick pick = (Pick) data;
            if (pick.spec == null) {
                page = 0;
                text.addPara(optionText, Misc.getButtonTextColor());
                showList(pick.category);
            } else {
                showDetail(pick.spec);
            }
            return;
        }
        if (!(data instanceof String)) return;
        switch ((String) data) {
            case BACK_TO_MAIN:
            case MAIN:
                showMain();
                break;
            case BACK_TO_LIST:
                if (listCategory != null) showList(listCategory);
                else showMain();
                break;
            case NEXT_PAGE:
                page++;
                showList(listCategory);
                break;
            case PREV_PAGE:
                page--;
                showList(listCategory);
                break;
            case ENDLESS:
                showRun(BattleSpec.Category.ENDLESS);
                break;
            case RIDICULOUS:
                showRun(BattleSpec.Category.RIDICULOUS);
                break;
            case RECORDS:
                showRecords();
                break;
            case FIGHT:
                if (selected != null) startFight(selected, heatSteps(selected));
                break;
            case START_RUN: {
                BattleSpec run = EndlessRun.build(runCategory, new Random());
                if (run == null) {
                    text.addPara("The run could not be set up.", Misc.getNegativeHighlightColor());
                    showMain();
                } else {
                    startFight(run, 0);
                }
                break;
            }
            case BACK_TO_STATION:
                backToStation();
                break;
            default:
                break;
        }
    }

    private void startFight(BattleSpec spec, int heat) {
        if (spec.greeting != null) text.addPara("\"" + spec.greeting + "\"", Misc.getHighlightColor());
        if (!ArenaBattle.launch(dialog, spec, heat, this)) {
            text.addPara("The fight could not be set up. A mod it needs may be missing.", Misc.getNegativeHighlightColor());
            showMain();
        }
    }

    /** Called by the fight when the encounter is over; the dialog is this plugin again. */
    @Override
    public void back(InteractionDialogAPI dialog, BattleState state, boolean won) {
        this.dialog = dialog;
        this.text = dialog.getTextPanel();
        this.options = dialog.getOptionPanel();
        showVisual();
        Color hl = Misc.getHighlightColor();
        if (state.spec.waveRun) {
            text.addPara("The run is over: you beat %s of %s waves.", hl, String.valueOf(state.beatenWaves), String.valueOf(state.waveCount()));
        } else if (won) {
            text.addPara("You won: %s.", hl, state.spec.name);
        } else {
            text.addPara("No win this time.", Misc.getNegativeHighlightColor());
        }
        for (String line : state.rewardLines) text.addPara(line, hl);
        if (Rewards.runCounts(state) || won) Progress.syncMemory();
        if (state.pendingLoot != null && !state.pendingLoot.isEmpty()) {
            // Rewards the game had no loot screen for: one here, so loot never goes straight into the cargo.
            com.fs.starfarer.api.campaign.CargoAPI loot = state.pendingLoot;
            state.pendingLoot = null;
            dialog.getVisualPanel().showLoot("Arena prizes", loot, false, new com.fs.starfarer.api.campaign.CoreInteractionListener() {
                @Override
                public void coreUIDismissed() {
                    showVisual();
                }
            });
        }
        if (state.spec.category == BattleSpec.Category.ENDLESS && Catalog.ridiculous() != null && Unlocks.ridiculousOpen()
                && Progress.mark("ridiculous_announced")) {
            text.addPara("You beat every wave. The Society opens %s for you.", hl, "Ridiculous Wave Mode");
        }
        if (state.spec.waveRun) showRun(state.spec.category);
        else if (state.spec.category == BattleSpec.Category.BOUNTY && won) showList(BattleSpec.Category.BOUNTY);
        else showDetail(state.spec);
    }

    private void backToStation() {
        options.clearOptions();
        dialog.setPlugin(stationPlugin);
        if (stationPlugin instanceof RuleBasedInteractionDialogPluginImpl) {
            RuleBasedInteractionDialogPluginImpl rules = (RuleBasedInteractionDialogPluginImpl) stationPlugin;
            rules.updateMemory();
            rules.fireAll("PopulateOptions");
        } else {
            dialog.dismiss();
        }
    }

    // ---- unused hooks ----

    @Override
    public void optionMousedOver(String optionText, Object optionData) {}

    @Override
    public void advance(float amount) {}

    @Override
    public void backFromEngagement(EngagementResultAPI battleResult) {}

    @Override
    public Object getContext() {
        return null;
    }

    @Override
    public Map<String, MemoryAPI> getMemoryMap() {
        return memoryMap;
    }
}
