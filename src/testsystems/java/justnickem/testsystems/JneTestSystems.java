package justnickem.testsystems;

import java.util.*;
import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.*;
import com.fs.starfarer.api.campaign.econ.MarketAPI;
import com.fs.starfarer.api.campaign.econ.MarketConditionAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.impl.campaign.DModManager;
import com.fs.starfarer.api.impl.campaign.DerelictShipEntityPlugin.DerelictShipData;
import com.fs.starfarer.api.impl.campaign.ids.Entities;
import com.fs.starfarer.api.impl.campaign.ids.HullMods;
import com.fs.starfarer.api.impl.campaign.procgen.themes.BaseThemeGenerator;
import com.fs.starfarer.api.impl.campaign.rulecmd.salvage.special.ShipRecoverySpecial.PerShipData;
import com.fs.starfarer.api.impl.campaign.rulecmd.salvage.special.ShipRecoverySpecial.ShipCondition;
import com.fs.starfarer.api.impl.campaign.rulecmd.salvage.special.ShipRecoverySpecial.ShipRecoverySpecialData;
import com.fs.starfarer.api.impl.campaign.ids.Conditions;
import com.fs.starfarer.api.impl.campaign.procgen.NebulaEditor;
import com.fs.starfarer.api.impl.campaign.terrain.HyperspaceTerrainPlugin;
import com.fs.starfarer.api.util.Misc;
import org.lwjgl.util.vector.Vector2f;

/** Deterministic new-game fixtures. Compiled only into the development companion mod. */
final class JneTestSystems {
    static final String SOURCES="JNE Recovery Range";
    static final String TARGETS="JNE Deployment Range";
    private static final String PREFIX="jne_test_";
    private static final String FIXTURES_KEY="$jne_test_range_logistics_v1";
    private JneTestSystems() {}
    private enum Payload {
        MIRROR, SHADE, MIXED;
        boolean mirrors() { return this==MIRROR || this==MIXED; }
        boolean shades() { return this==SHADE || this==MIXED; }
    }

    static void generate(SectorAPI sector) {
        if(sector.getStarSystem(SOURCES)!=null || sector.getStarSystem(TARGETS)!=null) return;
        // Search AFTER procedural generation, so even modded systems are considered.
        StarSystemAPI corvus=sector.getStarSystem("Corvus");
        Vector2f anchor=corvus==null?new Vector2f(0f,0f):new Vector2f(corvus.getLocation());
        StarSystemAPI source=create(sector,SOURCES,"source",anchor);
        PlanetAPI sourceStar=source.getStar();
        PlanetAPI mirror=planet(source,sourceStar,"source_mirror","Source - Mirror","barren",0,Conditions.POOR_LIGHT);
        originalArray(source,mirror,Payload.MIRROR,true);
        PlanetAPI shade=planet(source,sourceStar,"source_shade","Source - Shade","barren",1,Conditions.HOT);
        originalArray(source,shade,Payload.SHADE,true);
        PlanetAPI mixed=planet(source,sourceStar,"source_mixed","Source - Mixed","terran",2,
            Conditions.HOT,Conditions.POOR_LIGHT,Conditions.FARMLAND_RICH,Conditions.HIGH_GRAVITY);
        originalArray(source,mixed,Payload.MIXED,true);
        PlanetAPI wreck=planet(source,sourceStar,"source_wreck","Source - Destroyed Array","barren",3,
            Conditions.HOT,Conditions.POOR_LIGHT);
        originalArray(source,wreck,Payload.MIXED,false);
        finish(source);

        StarSystemAPI target=create(sector,TARGETS,"target",anchor);
        PlanetAPI star=target.getStar();
        planet(target,star,"target_hot","Target - Hot Only","barren",0,Conditions.HOT);
        planet(target,star,"target_light","Target - Poor Light Only","barren",1,Conditions.POOR_LIGHT);
        planet(target,star,"target_both","Target - Hot and Poor Light","barren",2,
            Conditions.HOT,Conditions.POOR_LIGHT,Conditions.HIGH_GRAVITY);
        planet(target,star,"target_none","Target - No Benefit","barren",3,Conditions.COLD,Conditions.HIGH_GRAVITY);
        planet(target,star,"target_farm_poor","Target - Poor Farmland","terran",4,Conditions.FARMLAND_POOR);
        planet(target,star,"target_farm_adequate","Target - Adequate Farmland","terran",5,Conditions.FARMLAND_ADEQUATE);
        planet(target,star,"target_farm_rich","Target - Rich Farmland","terran",6,Conditions.FARMLAND_RICH);
        planet(target,star,"target_farm_bountiful","Target - Bountiful Farmland","terran",7,Conditions.FARMLAND_BOUNTIFUL);
        planet(target,star,"target_water","Target - Aquaculture","water",8,Conditions.WATER_SURFACE);
        PlanetAPI blocked=planet(target,star,"target_clearance","Target - Insufficient Clearance","barren",9,Conditions.HOT,Conditions.POOR_LIGHT);
        PlanetAPI moon=target.addPlanet(PREFIX+"target_close_moon",blocked,"Clearance Test Moon","barren",30f,40f,350f,20f);
        conditions(moon,Conditions.HIGH_GRAVITY);
        planet(target,star,"target_extreme","Target - Extreme Heat","barren",10,Conditions.VERY_HOT);
        finish(target);
        addLogisticsFixtures(sector);
        Global.getLogger(JneTestSystems.class).info("JNE test systems created: "+SOURCES+" "+source.getLocation()
            +"; "+TARGETS+" "+target.getLocation());
    }

    /**
     * Install the additional fixtures once, including in an older test campaign.
     * Never create systems in an ordinary existing campaign, and never respawn used ships/objectives.
     */
    static void addLogisticsFixtures(SectorAPI sector) {
        if(sector.getMemoryWithoutUpdate().getBoolean(FIXTURES_KEY)) return;
        StarSystemAPI source=sector.getStarSystem(SOURCES), target=sector.getStarSystem(TARGETS);
        if(source==null || target==null) return;
        // These IDs also prevent duplicate installations if a test campaign is migrated more than once.
        PlanetAPI[] planets=new PlanetAPI[4];
        String[] keys={"source_mirror","source_shade","source_mixed","source_wreck"};
        for(int i=0;i<keys.length;i++) {
            SectorEntityToken e=source.getEntityById(PREFIX+keys[i]);
            if(!(e instanceof PlanetAPI)) return;
            planets[i]=(PlanetAPI)e;
        }
        objective(source,"source_relay",Entities.COMM_RELAY,0);
        objective(source,"source_nav",Entities.NAV_BUOY,1);
        objective(source,"source_sensor",Entities.SENSOR_ARRAY,2);
        for(int i=0;i<3;i++) objective(target,"target_stable_"+(i+1),Entities.STABLE_LOCATION,i);
        for(int i=0;i<planets.length;i++) atlas(source,planets[i],i,i==3);
        sector.getMemoryWithoutUpdate().set(FIXTURES_KEY,true);
        Global.getLogger(JneTestSystems.class).info("JNE test logistics fixtures added: three Domain objectives, three stable locations, four Atlas wrecks.");
    }

    private static void objective(StarSystemAPI system,String id,String type,int slot) {
        if(system.getEntityById(PREFIX+id)!=null) return;
        SectorEntityToken entity=system.addCustomEntity(PREFIX+id,null,type,"neutral");
        entity.setCircularOrbitPointingDown(system.getStar(),45f+slot*120f,1500f,75f);
    }

    private static void atlas(StarSystemAPI system,PlanetAPI planet,int index,boolean damaged) {
        String name="JNE Test Atlas "+(index+1)+(damaged?" - Compromised Storage":"");
        // Use the stable fleet member ID to identify this specific fixture in the recovery payload.
        String id=PREFIX+"atlas_"+(index+1);
        if(Global.getSector().getMemoryWithoutUpdate().getBoolean("$"+id)) return;
        ShipVariantAPI variant=Global.getSettings().getVariant("atlas_Standard").clone();
        if(damaged) {
            DModManager.setDHull(variant);
            variant.addPermaMod(HullMods.COMP_STORAGE);
        }
        PerShipData ship=new PerShipData(variant,ShipCondition.PRISTINE,name,"independent",0f);
        ship.addDmods=false;
        ship.pruneWeapons=false;
        ship.nameAlwaysKnown=true;
        ship.fleetMemberId=id;
        DerelictShipData params=new DerelictShipData(ship,false);
        SectorEntityToken wreck=BaseThemeGenerator.addSalvageEntity(system,Entities.WRECK,"neutral",params);
        wreck.setCircularOrbit(planet,90f,planet.getRadius()+650f,55f);
        wreck.setDiscoverable(false);
        ShipRecoverySpecialData recovery=new ShipRecoverySpecialData(null);
        recovery.storyPointRecovery=false;
        recovery.addShip(ship.clone());
        Misc.setSalvageSpecial(wreck,recovery);
        Global.getSector().getMemoryWithoutUpdate().set("$"+id,true);
    }

    private static Vector2f freeLocation(SectorAPI sector,Vector2f anchor) {
        // At least 4,000 hyperspace units between centres, and more beside larger systems.
        // Expanding rings avoid fixed-coordinate collisions and keep fixtures as close to Corvus as possible.
        for(int radius=3000;radius<=30000;radius+=500) {
            for(int step=0;step<72;step++) {
                double angle=Math.toRadians(step*5.0);
                float x=anchor.x+(float)(radius*Math.cos(angle)),y=anchor.y+(float)(radius*Math.sin(angle));
                boolean clear=true;
                for(StarSystemAPI other:sector.getStarSystems()) {
                    float min=Math.max(4000f,other.getMaxRadiusInHyperspace()+2500f);
                    double dx=x-other.getLocation().x,dy=y-other.getLocation().y;
                    if(dx*dx+dy*dy<min*min) { clear=false; break; }
                }
                if(clear) return new Vector2f(x,y);
            }
        }
        throw new IllegalStateException("No collision-free near-Core position found for JNE test system");
    }

    private static StarSystemAPI create(SectorAPI sector,String name,String id,Vector2f anchor) {
        Vector2f location=freeLocation(sector,anchor);
        StarSystemAPI system=sector.createStarSystem(name);
        system.getLocation().set(location);
        system.setBackgroundTextureFilename("graphics/backgrounds/background4.jpg");
        system.initStar(PREFIX+id+"_star","star_yellow",450f,250f);
        return system;
    }

    private static PlanetAPI planet(StarSystemAPI system,PlanetAPI star,String id,String name,String visual,int slot,String... ids) {
        // Three planets per ring, 120 degrees apart, with the same period so they never converge.
        int ring=slot/3;
        float angle=(slot%3)*120f+ring*15f;
        PlanetAPI p=system.addPlanet(PREFIX+id,star,name,visual,angle,100f,2400f+ring*1800f,100f+ring*75f);
        conditions(p,ids);
        return p;
    }

    private static void conditions(PlanetAPI p,String... ids) {
        // Explicit condition-only markets: never add them to the sector economy.
        Misc.initConditionMarket(p);
        MarketAPI market=p.getMarket();
        for(String id:ids) market.addCondition(id);
        survey(market);
    }

    private static void survey(MarketAPI market) {
        market.setSurveyLevel(MarketAPI.SurveyLevel.FULL);
        for(MarketConditionAPI c:market.getConditions()) c.setSurveyed(true);
        market.reapplyConditions();
    }

    private static void originalArray(StarSystemAPI system,PlanetAPI p,Payload type,boolean operational) {
        if(type.mirrors()) {
            piece(system,p,"stellar_mirror","Stellar Mirror Beta",-30f,270f);
            piece(system,p,"stellar_mirror","Stellar Mirror Gamma",0f,270f);
            piece(system,p,"stellar_mirror","Stellar Mirror Delta",30f,270f);
        }
        if(type.shades()) piece(system,p,"stellar_shade","Stellar Shade Psi",180f,295f);
        // No JNE subtype key: these are original Domain arrays, with vanilla condition behaviour.
        // A destroyed source has identical physical components but no operational condition.
        if(operational) p.getMarket().addCondition(Conditions.SOLAR_ARRAY);
        survey(p.getMarket());
    }

    private static void piece(StarSystemAPI system,PlanetAPI p,String id,String name,float offset,float distance) {
        SectorEntityToken e=system.addCustomEntity(null,name,id,"neutral");
        e.setCircularOrbitPointingDown(p,p.getCircularOrbitAngle()+offset,p.getRadius()+distance,p.getCircularOrbitPeriod());
    }

    private static void finish(StarSystemAPI system) {
        // The third parameter is false to preserve precisely controlled market conditions.
        system.autogenerateHyperspaceJumpPoints(false,true,false);
        CampaignTerrainAPI terrain=Misc.getHyperspaceTerrain();
        if(terrain!=null && terrain.getPlugin() instanceof HyperspaceTerrainPlugin) {
            HyperspaceTerrainPlugin plugin=(HyperspaceTerrainPlugin)terrain.getPlugin();
            NebulaEditor editor=new NebulaEditor(plugin);
            editor.clearArc(system.getLocation().x,system.getLocation().y,0f,
                system.getMaxRadiusInHyperspace()+300f,0f,360f);
        }
    }
}
