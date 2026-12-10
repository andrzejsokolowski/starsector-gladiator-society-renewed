package gladiatorrenewed;

import com.fs.starfarer.api.BaseModPlugin;
import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.SectorAPI;

import gladiatorrenewed.battle.ArenaBattle;
import gladiatorrenewed.battle.RuleBookBridge;
import gladiatorrenewed.campaign.GsrCampaignPlugin;
import gladiatorrenewed.campaign.Unlocks;
import gladiatorrenewed.content.Catalog;
import gladiatorrenewed.world.ArenaWorld;

public final class GsrModPlugin extends BaseModPlugin {

    @Override
    public void onApplicationLoad() {
        Settings.load();
        Catalog.load();
    }

    @Override
    public void onNewGameAfterEconomyLoad() {
        ArenaWorld.ensure();
    }

    @Override
    public void onGameLoad(boolean newGame) {
        Settings.load();
        SectorAPI sector = Global.getSector();
        ArenaWorld.ensure();
        gladiatorrenewed.battle.BattleState.end();
        RuleBookBridge.clear();
        ArenaBattle.cleanUpStrays();
        sector.registerPlugin(new GsrCampaignPlugin());
        Unlocks unlocks = new Unlocks();
        sector.addTransientListener(unlocks);
        sector.addTransientScript(unlocks);
        Progress.syncMemory();
    }
}
