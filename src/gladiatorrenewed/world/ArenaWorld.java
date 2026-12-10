package gladiatorrenewed.world;

import java.awt.Color;

import org.apache.log4j.Logger;
import org.lwjgl.util.vector.Vector2f;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CustomCampaignEntityAPI;
import com.fs.starfarer.api.campaign.PlanetAPI;
import com.fs.starfarer.api.campaign.SectorAPI;
import com.fs.starfarer.api.campaign.SectorEntityToken;
import com.fs.starfarer.api.campaign.StarSystemAPI;
import com.fs.starfarer.api.campaign.econ.MarketAPI;
import com.fs.starfarer.api.campaign.econ.SubmarketAPI;
import com.fs.starfarer.api.impl.campaign.ids.Conditions;
import com.fs.starfarer.api.impl.campaign.ids.Factions;
import com.fs.starfarer.api.impl.campaign.ids.Industries;
import com.fs.starfarer.api.impl.campaign.ids.Submarkets;
import com.fs.starfarer.api.impl.campaign.procgen.NebulaEditor;
import com.fs.starfarer.api.impl.campaign.submarkets.StoragePlugin;
import com.fs.starfarer.api.impl.campaign.terrain.HyperspaceTerrainPlugin;
import com.fs.starfarer.api.util.Misc;

import gladiatorrenewed.Ids;

/**
 * The Colosseum: one star system near the core worlds with one Independent station, the Gladiator Society Arena.
 * Made on a new game or on the first load of an existing save; never made twice.
 */
public final class ArenaWorld {

    private static final Logger LOG = Global.getLogger(ArenaWorld.class);
    public static final String SYSTEM_TAG = "gsr_colosseum";
    public static final String SYSTEM_NAME = "Colosseum";
    public static final String STATION_NAME = "Gladiator Society Arena";

    private ArenaWorld() {}

    public static StarSystemAPI system() {
        for (StarSystemAPI s : Global.getSector().getStarSystems()) {
            if (s.hasTag(SYSTEM_TAG)) return s;
        }
        return null;
    }

    public static SectorEntityToken station() {
        return Global.getSector().getEntityById(Ids.STATION_ID);
    }

    /** Makes the system if it is missing. Safe to call on every load. */
    public static void ensure() {
        SectorAPI sector = Global.getSector();
        if (system() != null && station() != null) return;
        try {
            if (system() == null) createSystem(sector);
            if (station() == null) createStation(system());
        } catch (Throwable t) {
            LOG.error("Gladiator Society - Renewed: could not make the Colosseum", t);
        }
    }

    private static void createSystem(SectorAPI sector) {
        Vector2f spot = findSpot(sector);
        StarSystemAPI system = sector.createStarSystem(SYSTEM_NAME);
        system.addTag(SYSTEM_TAG);
        system.setBackgroundTextureFilename("graphics/backgrounds/background4.jpg");
        system.getLocation().set(spot.x, spot.y);
        PlanetAPI star = system.initStar(Ids.STAR_ID, "star_orange", 600f, 450f);
        system.setLightColor(new Color(255, 225, 190));
        PlanetAPI sand = system.addPlanet("gsr_colosseum_sand", star, "Harena", "desert", 120f, 150f, 3200f, 160f);
        sand.setCustomDescriptionId("gsr_harena");
        createStation(system);
        system.autogenerateHyperspaceJumpPoints(true, false);
        clearNebula(system);
        LOG.info("Gladiator Society - Renewed: the Colosseum is at " + spot);
    }

    private static void createStation(StarSystemAPI system) {
        SectorEntityToken anchor = system.getEntityById("gsr_colosseum_sand");
        if (anchor == null) anchor = system.getStar();
        CustomCampaignEntityAPI station = system.addCustomEntity(Ids.STATION_ID, STATION_NAME, "station_side06", Factions.INDEPENDENT);
        station.setCircularOrbitPointingDown(anchor, 45f, 420f, 30f);
        station.setCustomDescriptionId(Ids.STATION_ID);

        MarketAPI market = Global.getFactory().createMarket(Ids.MARKET_ID, STATION_NAME, 4);
        market.setFactionId(Factions.INDEPENDENT);
        market.setPrimaryEntity(station);
        market.getConnectedEntities().add(station);
        market.setSurveyLevel(MarketAPI.SurveyLevel.FULL);
        market.setPlanetConditionMarketOnly(false);
        market.addCondition(Conditions.POPULATION_4);
        market.addIndustry(Industries.POPULATION);
        market.addIndustry(Industries.SPACEPORT);
        market.addSubmarket(Submarkets.SUBMARKET_OPEN);
        market.addSubmarket(Submarkets.SUBMARKET_STORAGE);
        station.setMarket(market);
        // Nexerelin: the arena is nobody's to take.
        market.getMemoryWithoutUpdate().set("$nex_uninvadable", true);
        Global.getSector().getEconomy().addMarket(market, true);
        SubmarketAPI storage = market.getSubmarket(Submarkets.SUBMARKET_STORAGE);
        if (storage != null && storage.getPlugin() instanceof StoragePlugin) {
            ((StoragePlugin) storage.getPlugin()).setPlayerPaidToUnlock(true);
        }
        market.reapplyConditions();
        market.reapplyIndustries();
    }

    /** A spot just outside the core worlds with no star system close by. */
    private static Vector2f findSpot(SectorAPI sector) {
        Vector2f center = Misc.getCoreCenter();
        Vector2f min = Misc.getCoreMin();
        Vector2f max = Misc.getCoreMax();
        float radius = Math.max(4000f, Vector2f.sub(max, min, new Vector2f()).length() / 2f) + 2500f;
        float halfW = Global.getSettings().getFloat("sectorWidth") / 2f - 3000f;
        float halfH = Global.getSettings().getFloat("sectorHeight") / 2f - 3000f;
        for (float extra = 0f; extra <= 9000f; extra += 1500f) {
            for (int step = 0; step < 24; step++) {
                float angle = 200f + step * 15f;
                Vector2f p = Misc.getUnitVectorAtDegreeAngle(angle);
                p.scale(radius + extra);
                Vector2f.add(p, center, p);
                if (Math.abs(p.x) > halfW || Math.abs(p.y) > halfH) continue;
                if (clear(sector, p, 2200f)) return p;
            }
        }
        return new Vector2f(center.x - radius, center.y - radius);
    }

    private static boolean clear(SectorAPI sector, Vector2f p, float distance) {
        for (StarSystemAPI s : sector.getStarSystems()) {
            if (Misc.getDistance(s.getLocation(), p) < distance) return false;
        }
        return true;
    }

    private static void clearNebula(StarSystemAPI system) {
        try {
            HyperspaceTerrainPlugin plugin = Misc.getHyperspaceTerrainPlugin();
            if (plugin == null) return;
            NebulaEditor editor = new NebulaEditor(plugin);
            float tile = plugin.getTileSize() * 2f;
            float radius = system.getMaxRadiusInHyperspace();
            editor.clearArc(system.getLocation().x, system.getLocation().y, 0, radius + tile * 0.5f, 0, 360f);
            editor.clearArc(system.getLocation().x, system.getLocation().y, 0, radius + tile, 0, 360f, 0.25f);
        } catch (Throwable t) {
            LOG.warn("Gladiator Society - Renewed: could not clear hyperspace around the Colosseum", t);
        }
    }
}
