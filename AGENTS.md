# Gladiator Society - Renewed

These instructions apply to this repository, including when it is opened without the parent mod workspace.
The workspace `AGENTS.md` one folder up still governs releases, packaging, Git identity and communication.

## Venolio

Tasks, history and test lists: the **Gladiator Society - Renewed board** in the author's Venolio app (space
Local files, page Starsector mods), database `5e8778f8-f7c4-46c6-b987-7fed273a99f3`, prefix GSR. The ticket
"Design Gladiator Society - Renewed 1.0" holds every decision (the author's words, 2026-12-10); "Analysis of the
original Gladiator Society" describes the mod this one remakes. Venolio shows no ticket numbers, so find a
ticket by its title. The Venolio tools (`mcp__venolio__*`) are deferred: load them with ToolSearch first.

## What it is

A remake of Gladiator Society (Snrasha, later NicoBBQ), from scratch: the original code is reference only.
id `gladiator_society_renewed`, package `gladiatorrenewed`, staging folder `GladiatorSocietyRenewed`, Java 17,
needs LunaLib. GitHub Release only, no forum post (an AI remake of another author's mod). The three ship
sprites are the original's, with credit; everything else is CC0.

Decisions (author, 2026-12-10):

- No custom faction: the arena station is Independent. One star system (the Colosseum), one station.
- Only the arena: no Salvage Pit, no quest giver, no extra markets.
- Modes: Bounty Board (each bounty won once; Pitched Challenge battles and Pilot Test Challenges need Rule
  Book - Renewed), Boss Replays (a replay opens after the real boss is beaten in that save; farmable without
  limit; real drops; with Rule Book, harder after each win, on top of the campaign's rules), Endless Battle (one
  battle, 25 waves; the run ends on retreat and counts as a win; pay by highest wave; wave 20 two Tesseracts,
  23 four, 24 a Tesseract with two JaydeePiracy Laplacians, 25 two Penroses; 1,000,000 credits for all 25),
  Ridiculous Wave Mode (after Endless 25: 10 authored waves, every enemy refitted with Omega, Threat, abyssal and
  Superweapons Arsenal weapons, 4 or 5 S-mods, an Omega core, archdaemon core or level 12 reckless officer;
  no wave stronger than wave 10), Fleet Battles (hand-made, some with allied NPC ships), Abyss Pit (RAT
  abyssal fleets; opens once the Primordial is beaten, nothing else).
- Every enemy ship beaten in the arena can be recovered 20% of the time (setting): bosses, the Penrose,
  daemons, Ridiculous ships and the arena's own ships included ("I wanted them to be able to be", author,
  2026-12-11, after 1.1.0 blocked them). Only superweapon carriers never (their prize must drop), plus what the
  game itself never lets anyone recover (Tesseracts, Threat, Dweller). No entry fee. No XP from any arena fight (author,
  2026-12-11: "This is not an XP farming mod"). Salvage from beaten ships is cut to 50% (setting).
- Endless: after an Omega wave the next wave waits until no enemy ship is left (fighters may stay). Strong
  factions only late (Legio Infernalis from wave 12 with its daemons), weak ones only early; boss flagships
  join some waves as guests. Wave names are just the faction names (the waves are random).
- Unique prizes once per save; the three ships, Superweapons Arsenal weapons (carried by enemy ships, which
  drop them), colony items. Never name a prize before it is won ("why spoil the surprise?", 2026-12-11).
- Achievements - Renewed rows: at most five Gladiator movie lines (generic-sounding ones), the rest memorable
  movie and game quotes with no character names. Prize achievements only for the 3 ships and 23 superweapons,
  1 career point each. New Game Plus - Renewed sells won prizes in a Gladiator Society tab (store rows here,
  gated by the prize achievements).
- Crab Shack bosses are left out ("memes").

## Build

`./gradlew releaseZip` compiles against the game and LunaLib (`starsectorPath` in gradle.properties), runs the
checks and writes `GladiatorSocietyRenewed.zip`. `checkNoForbiddenApis` fails on java.io, java.nio.file,
java.lang.reflect, game classes outside `api`, and LunaLib outside `LunaBridge`. `checkReleaseFiles` checks BOMs,
art paths, LunaSettings (no `%`) and that every `data/config/gsr/*.json` is strict JSON.

Content ids (variants, factions, rules, items, prizes) are not checked by the build: run the validator kept in
the board's skeleton ticket notes against the installed game after editing the JSON. The game itself leaves out
any fight whose mod or ship variant is missing (`Catalog.problem`, logged).

## How it works

- `world/ArenaWorld` makes the Colosseum on a new game or on the first load of an older save, at a free spot
  just outside the core worlds (`Misc.getCoreCenter`). Station `gsr_arena_station`, market `gsr_arena_market`
  (Independent, size 4, open market, free storage, `$nex_uninvadable`). `data/campaign/rules.csv` adds "Enter the
  arena" to the station dialog (its own PopulateOptions rule), which runs the rule command `GsrOpenArena` and
  hands the dialog to `dialog/ArenaDialog`; "Back to the station" hands it back and fires PopulateOptions.
- `content/` reads the fights from `data/config/gsr/` once at application load: bounties.json, bosses.json
  (with `heatLadder`), fleet_battles.json, endless.json, abyss.json, prizes.json (prizes and reward pools).
  A fight is a `BattleSpec`: waves of listed ships (`captain`: none, officer:N, core:<ai core id>, ziggurat,
  player) and generated groups (FleetFactoryV3, faction "random" in Endless), allies, pilot ships, a Rule Book
  set, credits, drop groups, items, prizes, unlock hulls/flags/skills. `requiresMod` "a|b" means either.
- `battle/ArenaBattle` builds the enemy fleet with every wave in it. Waves after the first are mothballed: the
  battle loader only takes combat-ready members (`FleetData.getCombatReadyMembers` skips mothballed ones,
  checked in the 0.98.5a code), so they wait outside the battle. It spawns the fleet next to the player and runs
  the vanilla `FleetInteractionDialogPluginImpl` with a delegate: no retreat for the enemy, no objectives, no
  reputation change, rewards in `postPlayerSalvageGeneration`, records and clean-up in `notifyLeave`.
- `campaign/GsrCampaignPlugin` (transient, registered on load) picks `battle/ArenaBattleCreationPlugin` for
  arena fleets (memory `$gsr_arenaFleet`). After the battle is defined it takes later waves out of the enemy
  reserve, swaps the player's reserve for the Pilot Test ships (the player deploys them), spawns allied NPC
  ships, and adds `battle/WavePlugin`.
- `WavePlugin`: the next wave comes in (un-mothballed, `spawnFleetMember`) when the current one is down to the
  "Next wave at" share of its strength or after the time limit; `setDoNotEndCombat` holds the battle open while
  waves remain. In a wave run a full retreat or an empty field ends the run: every enemy member that is not
  destroyed or disabled is removed from the source fleet, the combined fleet and the battle's member source map,
  then `endCombat(1.5f, PLAYER)`. `FleetEncounterContext.clearNoSourceMembers` drops them from the result, so the
  outcome is a total win: loot, and the player recovers disabled ships.
- Recovery: each enemy member gets its own variant copy; every member that misses the roll, every prize
  carrier and every `noRecover` ship (a fight-file flag, unused now) is tagged `VARIANT_UNBOARDABLE`. Hulls the
  game marks UNBOARDABLE stay unrecoverable on their own.
- No XP: `battle/ArenaEncounter` is the vanilla dialog with its `context` field swapped for a
  `FleetEncounterContext` whose `gainXP()` does nothing (no player, officer or new-officer XP).
- Salvage: `Recovery.trim` cuts the post-battle salvage to the "Salvage kept" share before the arena's own
  rewards are added. It never cuts what the player's own lost ships give back (their weapons and wings, counted
  from the player side's casualties), AI cores or special items (returned cores and hull mod items land in the
  same cargo). Trim and the prize check run on every salvage, rewards only on a win. Mods that add loot in
  `reportEncounterLootGenerated` (after the delegate) are not trimmed.
- Prize weapons: a wave's `carry` list mounts each unwon prize weapon (2 copies) on the biggest ships that take
  it (`Refit.mountCarriers`: a fitting slot, else a slot of the weapon's own type and size; never hulls tagged
  `no_battle_salvage`, which drop nothing) and tags them `VARIANT_CONSISTENT_WEAPON_DROPS`, so a beaten carrier
  always drops it. Consistent drops cover every weapon on the ship, so `Refit.stripOtherPrizes` swaps any other
  prize weapon off a carrier. No ship fits: the prize is given when that wave is beaten. Any prize weapon found
  in an arena loot screen counts as won (`Rewards.claimDroppedPrizes`).
- Hold-until-clear waves (`clearAll`) wait for every enemy ship that is not part of a later wave, at most three
  wave time limits after the wave's own ships are beaten (an unreachable leftover cannot hold a run forever).
- Endless and Ridiculous share `content/EndlessConfig` and `EndlessRun`: factions with `minWave`/`maxWave` and
  `mix` (a second faction with a share of the points), `guests` (a Boss Replay flagship of the listed difficulty
  joins that wave; never Omega, Threat, Dweller or the Primordial), waves with `requiresMod` and nested
  `fallback`, `clearAll`, `carry`. Ridiculous waves are refitted in `Refit.ridiculous` (weapons by tag: omega,
  threat without fragment weapons, rat_abyssals, plus the Superweapons pools).
- `battle/RuleBookBridge` writes sector memory `$rbr_battleRules` = `"<mode>;<rule id>=<level>;..."` (mode
  `replace` for challenges, `add` for boss heat) with a one-day expiry, just before the encounter opens, and
  clears it on leave and on every load. Rule Book - Renewed 2.2.0 reads it (`BattleRules` there). Never rename.
- `campaign/Unlocks` (transient listener and script) opens boss replays: a campaign battle won (not an arena
  fight) in which a listed hull (own id or base hull id) was destroyed or disabled, or a listed flag (sector
  memory: `$defeatedZiggurat`, `$defeatedHypershuntCount`, `$defeatedDweller_<hull>`) or skill (RAT's
  `rat_abyssal_requiem`). The Abyss Pit opens once the player has `rat_abyssal_requiem` (RAT gives it right
  after the Primordial is beaten). Ridiculous Wave Mode opens once `endlessFull` is above 0.
- `Progress` keeps counts and flags in persistent data (`gsr_counts`, `gsr_flags`) and mirrors each as sector
  memory `$gsr_<key>` (":" becomes "_"). Achievements - Renewed rows (`data/config/achievements_renewed/`) read
  those keys; never rename them. Prize flags are `prize:<id>`, so `$gsr_prize_<id>`, and the achievement is
  `gsr_prize_<id>`, which gates the New Game Plus store row `gsr_store_<id>` (`requiresAchievement`, New Game
  Plus - Renewed 1.2.0). Point values per achievement: `data/campaign/ngp_achievement_points.csv`.
- RAT: beating any `rat_abyssals_primordials` fleet makes RAT add a Primordial Core and Genesis weapons to the
  loot, so only the Genesis boss replay uses that faction.
- Ships: `gsr_night_fury` (phase skimmer), `gsr_samurai` (system `gsr_bushido`, `ships/BushidoStats`, AI type
  WEAPON_BOOST so the AI fires it in a fight), `gsr_cosmic_paragon` (`gsr_cosmic_drive`, +250 speed; hull 19000,
  armor 1550, flux 28000/1350, 380 OP: the original's numbers lowered a little). Codex descriptions in
  descriptions.csv. Tags no_dealer, no_drop, no_bp_drop.
- Settings (LunaLib): recovery chance, credit multiplier, salvage kept, next wave at, wave time limit, every
  boss open, heat on/off, wins per step, most steps.
