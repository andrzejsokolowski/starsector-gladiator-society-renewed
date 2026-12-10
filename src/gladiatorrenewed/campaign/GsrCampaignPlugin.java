package gladiatorrenewed.campaign;

import com.fs.starfarer.api.PluginPick;
import com.fs.starfarer.api.campaign.BaseCampaignPlugin;
import com.fs.starfarer.api.campaign.BattleCreationPlugin;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.CampaignPlugin.PickPriority;
import com.fs.starfarer.api.campaign.SectorEntityToken;

import gladiatorrenewed.Ids;
import gladiatorrenewed.battle.ArenaBattleCreationPlugin;

/** Picks the arena's battle setup for arena fleets. Registered on every load (transient). */
public final class GsrCampaignPlugin extends BaseCampaignPlugin {

    @Override
    public String getId() {
        return "gsr_campaign_plugin";
    }

    @Override
    public boolean isTransient() {
        return true;
    }

    @Override
    public PluginPick<BattleCreationPlugin> pickBattleCreationPlugin(SectorEntityToken opponent) {
        if (opponent instanceof CampaignFleetAPI && opponent.getMemoryWithoutUpdate().getBoolean(Ids.ARENA_FLEET_FLAG)) {
            return new PluginPick<BattleCreationPlugin>(new ArenaBattleCreationPlugin(), PickPriority.HIGHEST);
        }
        return null;
    }
}
