package justnickem;

import java.lang.reflect.*;
import java.util.*;
import java.awt.Color;
import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.SettingsAPI;
import com.fs.starfarer.api.campaign.*;
import com.fs.starfarer.api.campaign.econ.*;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.combat.EngagementResultAPI;
import com.fs.starfarer.api.combat.MutableStat;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.impl.campaign.DModManager;
import com.fs.starfarer.api.combat.StatBonus;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.loading.HullModSpecAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.loading.VariantSource;
import com.fs.starfarer.api.ui.TooltipMakerAPI;
import com.fs.starfarer.api.impl.campaign.ids.Conditions;
import com.fs.starfarer.api.impl.campaign.graid.SolarArrayGroundRaidObjectivePluginImpl;
import justnickem.Policy.Payload;

/** Runs production methods and the vanilla raid class, with stateful campaign API doubles.
 * Not a substitute for in-game acceptance: no rendering, save engine or economy engine is running. */
public final class SolarLifecycleTest {
    private static int checks;
    private static void check(boolean value,String why) { checks++; if(!value) throw new AssertionError(why); }
    private static Object zero(Class<?> type) {
        if(type==boolean.class) return false;
        if(type==int.class) return 0;
        if(type==float.class) return 0f;
        if(type==double.class) return 0d;
        if(type==long.class) return 0L;
        return null;
    }
    private static <T> T proxy(Class<T> type,InvocationHandler handler) {
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(),new Class<?>[]{type},(p,m,a)->{
            if(m.getName().equals("equals")) return p==a[0];
            if(m.getName().equals("hashCode")) return System.identityHashCode(p);
            if(m.getName().equals("toString")) return type.getSimpleName()+"@"+System.identityHashCode(p);
            return handler.invoke(p,m,a);
        }));
    }
    private static final class Fixture {
        final Map<String,SectorEntityToken> entities=new LinkedHashMap<>();
        final Map<String,MarketConditionAPI> conditions=new LinkedHashMap<>();
        final Set<String> suppressed=new HashSet<>();
        final Map<String,Object> memory=new HashMap<>();
        final MutableStat food=new MutableStat(0f);
        final Industry farm=proxy(Industry.class,(p,m,a)->m.getName().equals("getSupplyBonusFromOther")?food:zero(m.getReturnType()));
        final MemoryAPI mem=proxy(MemoryAPI.class,(p,m,a)->{
            switch(m.getName()) {
                case "get": return memory.get(a[0]);
                case "getBoolean": return Boolean.TRUE.equals(memory.get(a[0]));
                case "set": memory.put((String)a[0],a[1]); return null;
                case "unset": memory.remove(a[0]); return null;
                default: return zero(m.getReturnType());
            }
        });
        final StarSystemAPI system;
        final PlanetAPI star,planet;
        final MarketAPI market;
        int nextId;
        boolean inEconomy,playerOwned;
        String factionId="neutral";
        FactionAPI faction() {
            return proxy(FactionAPI.class,(p,m,a)->m.getName().equals("getId")?factionId:zero(m.getReturnType()));
        }
        Fixture(String... base) {
            system=proxy(StarSystemAPI.class,(p,m,a)->{
                switch(m.getName()) {
                    case "getAllEntities": return new ArrayList<>(entities.values());
                    case "getEntityById": return entities.get(a[0]);
                    case "getPlanets":
                        List<PlanetAPI> planets=new ArrayList<>();
                        for(SectorEntityToken e:entities.values()) if(e instanceof PlanetAPI) planets.add((PlanetAPI)e);
                        return planets;
                    case "addCustomEntity": return piece((String)a[2]);
                    case "removeEntity": entities.remove(((SectorEntityToken)a[0]).getId()); return zero(m.getReturnType());
                    case "addEntity": SectorEntityToken e=(SectorEntityToken)a[0]; entities.put(e.getId(),e); return zero(m.getReturnType());
                    default: return zero(m.getReturnType());
                }
            });
            star=planetProxy("star",true);
            planet=planetProxy("planet",false);
            market=proxy(MarketAPI.class,(p,m,a)->{
                switch(m.getName()) {
                    case "getPrimaryEntity": return planet;
                    case "isInEconomy": return inEconomy;
                    case "isPlayerOwned": return playerOwned;
                    case "getFaction": return faction();
                    case "getName": return "Test Planet";
                    case "getConditions": return new ArrayList<>(conditions.values());
                    case "getCondition": return conditions.get(a[0]);
                    case "hasCondition": return conditions.containsKey(a[0]);
                    case "isConditionSuppressed": return suppressed.contains(a[0]);
                    case "suppressCondition": suppressed.add((String)a[0]); return zero(m.getReturnType());
                    case "unsuppressCondition": suppressed.remove(a[0]); return zero(m.getReturnType());
                    case "getIndustry": return "farming".equals(a[0]) || "aquaculture".equals(a[0])?farm:null;
                    case "addCondition": add((String)a[0]); return a[0];
                    case "removeCondition":
                        MarketConditionAPI old=conditions.remove(a[0]);
                        if(old!=null && old.getPlugin()!=null) old.getPlugin().unapply((String)a[0]);
                        return zero(m.getReturnType());
                    case "reapplyConditions":
                        MarketConditionAPI c=conditions.get(Conditions.SOLAR_ARRAY);
                        if(c!=null) { c.getPlugin().unapply(Conditions.SOLAR_ARRAY); if(c.isSurveyed())c.getPlugin().apply(Conditions.SOLAR_ARRAY); }
                        return null;
                    default: return zero(m.getReturnType());
                }
            });
            entities.put(star.getId(),star); entities.put(planet.getId(),planet);
            for(String id:base) add(id);
        }
        PlanetAPI star(){return star;} PlanetAPI planet(){return planet;}
        MarketAPI market(){return market;}
        PlanetAPI planetProxy(String id,boolean stellar) {
            return proxy(PlanetAPI.class,(p,m,a)->{
                switch(m.getName()) {
                    case "getId": return id;
                    case "isStar": return stellar;
                    case "isMoon": return false;
                    case "getContainingLocation": return system;
                    case "getOrbitFocus": return stellar?null:star();
                    case "getCircularOrbitPeriod": return 300f;
                    case "getCircularOrbitAngle": return 45f;
                    case "getRadius": return 100f;
                    case "getMarket": return stellar?null:market();
                    case "getMemoryWithoutUpdate": return mem;
                    default: return zero(m.getReturnType());
                }
            });
        }
        void moon(float orbitRadius) {
            PlanetAPI moon=proxy(PlanetAPI.class,(p,m,a)->{
                switch(m.getName()) {
                    case "getId": return "moon";
                    case "getName": return "Test Moon";
                    case "isMoon": return true;
                    case "getOrbitFocus": return planet;
                    case "getCircularOrbitRadius": return orbitRadius;
                    case "getRadius": return 50f;
                    default: return zero(m.getReturnType());
                }
            });
            entities.put(moon.getId(),moon);
        }
        SectorEntityToken piece(String type) {
            final String id="piece"+(++nextId);
            final SectorEntityToken[] focus={planet};
            final float[] orbital={0f,0f,0f};
            SectorEntityToken e=proxy(CustomCampaignEntityAPI.class,(p,m,a)->{
                switch(m.getName()) {
                    case "getId": return id;
                    case "getCustomEntityType": return type;
                    case "getOrbitFocus": return focus[0];
                    case "getContainingLocation": return system;
                    case "getMemoryWithoutUpdate": return mem;
                    case "getCircularOrbitAngle": return orbital[0];
                    case "getCircularOrbitRadius": return orbital[1];
                    case "getCircularOrbitPeriod": return orbital[2];
                    case "setCircularOrbitPointingDown":
                        focus[0]=(SectorEntityToken)a[0]; orbital[0]=(Float)a[1]; orbital[1]=(Float)a[2]; orbital[2]=(Float)a[3]; return null;
                    default: return zero(m.getReturnType());
                }
            });
            entities.put(id,e);
            return e;
        }
        void add(String id) {
            final boolean[] surveyed={true};
            final JneSolarCondition plugin=Conditions.SOLAR_ARRAY.equals(id)?new JneSolarCondition():null;
            MarketConditionAPI c=proxy(MarketConditionAPI.class,(p,m,a)->{
                switch(m.getName()) {
                    case "getId": case "getIdForPluginModifications": return id;
                    case "getName": return "Solar Array";
                    case "isSurveyed": return surveyed[0];
                    case "setSurveyed": surveyed[0]=(Boolean)a[0]; return null;
                    case "getPlugin": return plugin;
                    default: return zero(m.getReturnType());
                }
            });
            conditions.put(id,c);
            if(plugin!=null) { plugin.init(market,c); plugin.apply(id); }
        }
        void deploy(Payload type) {
            Policy.Transaction tx=new Policy.Transaction(); JneSolar.deploy(tx,planet,type); tx.commit();
        }
        void recover() {
            Policy.Transaction tx=new Policy.Transaction(); JneSolar.recover(tx,planet); tx.commit();
        }
        void raid() {
            SolarArrayGroundRaidObjectivePluginImpl raid=new SolarArrayGroundRaidObjectivePluginImpl(market);
            raid.setMarinesAssigned(1);
            check(raid.performRaid(null,new Random(0),1f,null)>0,"vanilla raid succeeded");
        }
        void verify(Payload type) {
            check(JneSolar.raw(market,Conditions.SOLAR_ARRAY),"native condition present");
            JneSolarCondition plugin=(JneSolarCondition)market.getCondition(Conditions.SOLAR_ARRAY).getPlugin();
            check(plugin.getName().equals(type.label),"subtype-specific displayed name");
            List<String> rendered=new ArrayList<>();
            TooltipMakerAPI tooltip=proxy(TooltipMakerAPI.class,(p,m,a)->{
                if((m.getName().equals("addPara") || m.getName().equals("addTitle")) && a!=null && a.length>0)
                    rendered.add(String.valueOf(a[0]));
                return zero(m.getReturnType());
            });
            plugin.createTooltip(tooltip,false);
            String content=String.join(" ",rendered).toLowerCase(Locale.ROOT);
            check(content.contains("poor light")==type.mirrors(),"tooltip light effect");
            check(content.contains("hot")==type.shades(),"tooltip heat effect");
            check(content.contains("mirrors")==type.mirrors(),"tooltip physical mirrors");
            check(content.contains("shades")==type.shades(),"tooltip physical shades");
            check(content.contains("food production by "+Policy.foodBonus(type)),"tooltip food bonus");
            check(suppressed.contains(Conditions.HOT)==type.shades(),"selective heat");
            check(suppressed.contains(Conditions.POOR_LIGHT)==type.mirrors(),"selective light");
            check(!suppressed.contains("high_gravity"),"unrelated gravity active");
            check(food.getModifiedValue()==Policy.foodBonus(type),"food bonus matches subtype");
            check(JneSolar.type(JneSolar.components(planet))==type,"physical subtype matches");
            check(JneSolar.components(planet).size()==(type.mirrors()?3:0)+(type.shades()?1:0),"physical count");
            for(SectorEntityToken e:JneSolar.components(planet)) {
                check(e.getOrbitFocus()==planet,"planet-local focus");
                check(e.getCircularOrbitPeriod()==planet.getCircularOrbitPeriod(),"synchronized period");
            }
        }
        void verifyRemoved(boolean wreckage) {
            check(!JneSolar.raw(market,Conditions.SOLAR_ARRAY),"condition gone");
            check(!suppressed.contains(Conditions.HOT) && !suppressed.contains(Conditions.POOR_LIGHT),"restored environment");
            check(food.getModifiedValue()==0f,"food bonus gone");
            check(JneSolar.raw(market,Conditions.HOT) && JneSolar.raw(market,Conditions.POOR_LIGHT) && JneSolar.raw(market,"high_gravity") && JneSolar.raw(market,"farmland_rich"),"all original conditions retained");
            check(JneSolar.components(planet).isEmpty()!=wreckage,"expected visible pieces");
            check(JneSolar.recoverable(planet,false)==null,"no functioning array to recover");
        }
    }
    // A variant double that distinguishes stock from refit variants and permanent markers.
    static ShipVariantAPI transportVariant(VariantSource initial,Set<String> mods,Set<String> permanent) {
        final VariantSource[] source={initial};
        final Set<String> active=new HashSet<>(mods), perma=new HashSet<>(permanent);
        final Set<String> suppressed=new HashSet<>();
        return proxy(ShipVariantAPI.class,(p,m,a)->{
            switch(m.getName()) {
                case "clone": return transportVariant(source[0],active,perma);
                case "setSource": source[0]=(VariantSource)a[0]; return null;
                case "getSource": return source[0];
                case "addPermaMod": active.add((String)a[0]); perma.add((String)a[0]); return null;
                case "removePermaMod": perma.remove(a[0]); return null;
                case "removeMod": active.remove(a[0]); return null;
                case "getHullSpec": return proxy(ShipHullSpecAPI.class,(hp,hm,ha)->{
                    if(hm.getName().equals("getBuiltInMods")) return Collections.emptyList();
                    return zero(hm.getReturnType());
                });
                case "hasHullMod": return active.contains(a[0]);
                case "getHullMods": return active;
                case "getPermaMods": return perma;
                case "getSuppressedMods": return suppressed;
                case "getHullVariantId": return "atlas_Standard";
                default: return zero(m.getReturnType());
            }
        });
    }
    static void transportChecks(JneCommand command) {
        for(Payload type:Payload.values()) {
            ShipVariantAPI stock=transportVariant(VariantSource.STOCK,Collections.emptySet(),Collections.emptySet());
            ShipVariantAPI[] actual={stock};
            boolean[] stripOnSync={false};
            boolean[] skipCargoPenalty={false};
            FleetMemberAPI ship=proxy(FleetMemberAPI.class,(p,m,a)->{
                switch(m.getName()) {
                    case "getVariant": return actual[0];
                    case "setVariant": actual[0]=(ShipVariantAPI)a[0]; return null;
                    case "getCargoCapacity":
                        float capacity=JneTransport.hasAnyMarker(actual[0])&&!skipCargoPenalty[0]?0f:2000f;
                        if(m.getReturnType()==int.class) return Integer.valueOf((int)capacity);
                        return Float.valueOf(capacity);
                    case "getShipName": return "Test Atlas";
                    case "getId": return "atlas_1";
                    default: return zero(m.getReturnType());
                }
            });
            Runnable sync=()->{
                // Simulate fleet rebuilding a stock variant, or an unexpected loss of marker.
                if(actual[0].getSource()!=VariantSource.REFIT || stripOnSync[0]) actual[0]=stock;
                else actual[0]=actual[0].clone();
            };
            check(command.eligibleRecovery(ship,type),"empty transport eligible");
            Policy.Transaction tx=new Policy.Transaction();
            JneTransport.load(tx,ship,type,sync);
            check(actual[0].getSource()==VariantSource.REFIT,"persistent refit source");
            check(actual[0].getPermaMods().contains(type.marker),"permanent subtype");
            check(JneTransport.carried(actual[0])==type,"read subtype after sync");
            check(ship.getCargoCapacity()==0f,"cargo penalty");
            for(Payload second:Payload.values()) check(!command.eligibleRecovery(ship,second),"no second recovery "+second);
            tx.commit();
            sync.run();
            check(JneTransport.carried(actual[0])==type,"marker persists through simulated later sync");
            actual[0]=stock;
            // Simulate loss before source destruction. The next step must never execute.
            for(int failure=0;failure<2;failure++) {
                stripOnSync[0]=failure==0;
                skipCargoPenalty[0]=failure==1;
                final boolean[] removed={false};
                Policy.Transaction bad=new Policy.Transaction();
                boolean refused=false;
                try {
                    JneTransport.load(bad,ship,type,sync);
                    bad.step(()->removed[0]=true,()->removed[0]=false);
                    bad.commit();
                } catch(IllegalStateException expected) { refused=true; bad.rollback(); }
                check(refused,"refuse unsafe recovery");
                check(!removed[0],"source array never removed");
                check(actual[0]==stock,"restore previous variant");
                stripOnSync[0]=false; skipCargoPenalty[0]=false;
            }
        }
        check(new JnePayloadHullmod().isApplicableToShip(null),"payload compatible");
    }
    static FleetMemberAPI casualtyShip(String id,Payload p) {
        Set<String> mods=new HashSet<>(Arrays.asList("ordinary_dmod","ordinary_smod"));
        if(p!=null) mods.add(p.marker);
        ShipVariantAPI[] actual={transportVariant(VariantSource.REFIT,mods,mods)};
        return proxy(FleetMemberAPI.class,(proxy,method,args)->{
            switch(method.getName()) {
                case "getVariant": return actual[0];
                case "setVariant": actual[0]=(ShipVariantAPI)args[0]; return null;
                case "getId": case "getShipName": return id;
                case "getCargoCapacity":
                    float capacity=JneTransport.hasDestroyedMarker(actual[0])?2250f:JneTransport.carried(actual[0])!=null?0f:2500f;
                    if(method.getReturnType()==int.class) return Integer.valueOf((int)capacity);
                    return Float.valueOf(capacity);
                default: return zero(method.getReturnType());
            }
        });
    }
    static void casualtyChecks(JneCommand command) {
        for(Payload p:Payload.values()) {
            FleetMemberAPI destroyed=casualtyShip("destroyed",p), disabledLost=casualtyShip("disabledLost",p),
                disabledSaved=casualtyShip("disabledSaved",p), survived=casualtyShip("survived",p), ordinary=casualtyShip("ordinary",null);
            ShipVariantAPI old=destroyed.getVariant();
            EngagementResultForFleetAPI side=proxy(EngagementResultForFleetAPI.class,(x,m,a)->{
                if(m.getName().equals("getDestroyed")) return Arrays.asList(destroyed,ordinary);
                if(m.getName().equals("getDisabled")) return Arrays.asList(destroyed,disabledLost,disabledSaved,disabledLost);
                if(m.getName().equals("getDeployed")) return Arrays.asList(survived);
                return zero(m.getReturnType());
            });
            EngagementResultAPI result=proxy(EngagementResultAPI.class,(x,m,a)->m.getName().equals("getWinnerResult")?side:zero(m.getReturnType()));
            int[] rolls={0}, reports={0};
            JneEngagementListener.process(result,0.65f,()->rolls[0]++==0?0.649:0.65,v->{},(s,d,l)->reports[0]++);
            check(rolls[0]==2&&reports[0]==3,"one roll per disabled loaded casualty; destroyed takes precedence");
            for(FleetMemberAPI ship:Arrays.asList(destroyed,disabledLost)) {
                ShipVariantAPI v=ship.getVariant();
                String marker=Policy.destroyedMarker(p);
                check(JneTransport.carried(v)==null && JneTransport.hasDestroyedMarker(v),"ruined not deployable");
                check(v.getPermaMods().contains(marker)&&v.hasHullMod(marker)&&!v.hasHullMod(p.marker)&&!v.getPermaMods().contains(p.marker),"atomic replacement");
                check(v.getPermaMods().contains("ordinary_smod")&&v.getPermaMods().contains("ordinary_dmod"),"unrelated permanent mods preserved");
                for(Payload q:Payload.values()) check(!command.eligibleRecovery(ship,q),"ruined transport not eligible despite cargo");
                check(!JneTransport.destroyPayload(ship,v2->{}),"repeat destruction no-op");
                // Exercise vanilla removal method for a non-built-in damage mod.
                DModManager.removeDMod(v,marker);
                check(!JneTransport.hasAnyMarker(v)&&command.eligibleRecovery(ship,p),"restoration clears transport restriction");
            }
            check(old.hasHullMod(p.marker)&&old.getPermaMods().contains(p.marker),"original variant untouched");
            check(JneTransport.carried(disabledSaved.getVariant())==p&&JneTransport.carried(survived.getVariant())==p,"intact payload preserved");
            check(!JneTransport.hasAnyMarker(ordinary.getVariant()),"unloaded ship unchanged");
        }
        for(String marker:Arrays.asList(Policy.DESTROYED_INFRA,Policy.DESTROYED_SOLAR)) {
            StatBonus cargo=new StatBonus(), hull=new StatBonus();
            MutableShipStatsAPI stats=proxy(MutableShipStatsAPI.class,(p,m,a)->m.getName().equals("getCargoMod")?cargo:m.getName().equals("getHullBonus")?hull:zero(m.getReturnType()));
            JneDestroyedPayloadHullmod mod=new JneDestroyedPayloadHullmod();
            mod.init(proxy(HullModSpecAPI.class,(p,m,a)->m.getName().equals("getId")?marker:zero(m.getReturnType())));
            mod.applyEffectsBeforeShipCreation(ShipAPI.HullSize.CAPITAL_SHIP,stats,marker);
            check(Math.abs(cargo.computeEffective(2000f)-1800f)<0.01f,"ruined cargo penalty");
            check(Math.abs(hull.computeEffective(10000f)-(marker.equals(Policy.DESTROYED_SOLAR)?5000f:8000f))<0.01f,"ruined hull penalty");
            boolean old=Global.CODEX_TOOLTIP_MODE;
            try {
                Global.CODEX_TOOLTIP_MODE=false;
                check(mod.getDescriptionParam(0,ShipAPI.HullSize.CAPITAL_SHIP).contains("You could weep."),"ruined narrative");
                Global.CODEX_TOOLTIP_MODE=true;
                check(mod.getDescriptionParam(0,ShipAPI.HullSize.CAPITAL_SHIP).contains("hull restoration"),"ruined Codex");
                List<String> rendered=new ArrayList<>();
                TooltipMakerAPI tip=proxy(TooltipMakerAPI.class,(p,m,a)->{if(m.getName().equals("addPara"))rendered.add(String.valueOf(a[0]));return zero(m.getReturnType());});
                mod.addPostDescriptionSection(tip,ShipAPI.HullSize.CAPITAL_SHIP,null,400f,true);
                for(String paragraph:rendered) String.format(Locale.ROOT,paragraph);
                check(String.join(" ",rendered).contains("10 percent"),"ruined tooltip");
            } finally { Global.CODEX_TOOLTIP_MODE=old; }
        }
    }
    static void deploymentScopeChecks() {
        Fixture f=new Fixture(Conditions.HOT);
        for(String scope:new String[]{"all","neutral_or_player","player_only"}) {
            f.inEconomy=false; f.playerOwned=false; f.factionId="neutral";
            check(JneCommand.deploymentAllowed(f.planet,scope)!=scope.equals("player_only"),"uncolonized planet "+scope);
            f.inEconomy=true; f.factionId="hegemony";
            check(JneCommand.deploymentAllowed(f.planet,scope)==scope.equals("all"),"NPC colony "+scope);
            f.playerOwned=true; f.factionId="player";
            check(JneCommand.deploymentAllowed(f.planet,scope),"player colony "+scope);
            for(String id:new String[]{"neutral","player","hegemony"}) {
                FactionAPI faction=proxy(FactionAPI.class,(p,m,a)->m.getName().equals("getId")?id:zero(m.getReturnType()));
                SectorEntityToken installation=proxy(CustomCampaignEntityAPI.class,(p,m,a)->{
                    if(m.getName().equals("getCustomEntityType")) return "comm_relay_makeshift";
                    if(m.getName().equals("getFaction")) return faction;
                    return zero(m.getReturnType());
                });
                check(JneCommand.deploymentAllowed(installation,scope)==(scope.equals("all")||id.equals("player")||scope.equals("neutral_or_player")&&id.equals("neutral")),"makeshift faction "+id+" scope "+scope);
            }
        }
    }
    static void pickerSelectionChecks() {
        FleetMemberAPI first=casualtyShip("picker_first",null), second=casualtyShip("picker_second",null);
        Map<FleetMemberAPI,com.fs.starfarer.api.ui.ButtonAPI> buttons=new LinkedHashMap<>();
        for(FleetMemberAPI ship:Arrays.asList(first,second)) {
            boolean[] checked={false};
            buttons.put(ship,proxy(com.fs.starfarer.api.ui.ButtonAPI.class,(p,m,a)->{
                if(m.getName().equals("isChecked")) return checked[0];
                if(m.getName().equals("setChecked")) { checked[0]=(Boolean)a[0]; return null; }
                return zero(m.getReturnType());
            }));
        }
        check(JneShipPicker.resolveSelection(buttons,null)==null,"no default ship selection");
        buttons.get(first).setChecked(true);
        check(JneShipPicker.resolveSelection(buttons,null)==first,"icon native checkbox selects first");
        JneShipPicker.applySelection(buttons,first);
        buttons.get(second).setChecked(true);
        check(JneShipPicker.resolveSelection(buttons,first)==second,"new icon selection replaces old");
        JneShipPicker.applySelection(buttons,second);
        check(!buttons.get(first).isChecked()&&buttons.get(second).isChecked(),"exclusive selection");
        buttons.get(second).setChecked(false);
        check(JneShipPicker.resolveSelection(buttons,second)==null,"deselection clears selection");
    }
    static void hullPenaltyChecks() {
        for(Payload type:Payload.values()) {
            StatBonus cargo=new StatBonus(), hull=new StatBonus();
            MutableShipStatsAPI stats=proxy(MutableShipStatsAPI.class,(p,m,a)->{
                if(m.getName().equals("getCargoMod")) return cargo;
                if(m.getName().equals("getHullBonus")) return hull;
                return zero(m.getReturnType());
            });
            JnePayloadHullmod plugin=new JnePayloadHullmod();
            plugin.init(proxy(HullModSpecAPI.class,(p,m,a)->m.getName().equals("getId")?type.marker:zero(m.getReturnType())));
            for(ShipAPI.HullSize size:ShipAPI.HullSize.values()) {
                List<String> rendered=new ArrayList<>();
                TooltipMakerAPI tooltip=proxy(TooltipMakerAPI.class,(p,m,a)->{
                    if(m.getName().equals("addPara")) rendered.add(String.valueOf(a[0]));
                    return zero(m.getReturnType());
                });
                plugin.addPostDescriptionSection(tooltip,size,null,400f,true);
                for(String paragraph:rendered) String.format(Locale.ROOT,paragraph);
                String desc=String.join(" ",rendered);
                check(desc.contains("zero") && desc.contains(type.solar()?"50 percent":"20 percent"),"codex no-ship tooltip "+type);
                boolean oldMode=Global.CODEX_TOOLTIP_MODE;
                try {
                    Global.CODEX_TOOLTIP_MODE=false;
                    String refit=String.format(Locale.ROOT,"%s",plugin.getDescriptionParam(0,size));
                    Global.CODEX_TOOLTIP_MODE=true;
                    String codex=String.format(Locale.ROOT,"%s",plugin.getDescriptionParam(0,size));
                    check(!refit.equals(codex),"separate Codex and refit prose "+type);
                    check(refit.contains(type.solar()?"not long for this galaxy":"fatally compromised"),"original refit narrative "+type);
                    check(codex.contains(type.solar()?"duct tape and prayer":"780 units of cargo capacity"),"Codex narrative "+type);
                    String.format(Locale.ROOT,refit);
                    String.format(Locale.ROOT,codex);
                } finally { Global.CODEX_TOOLTIP_MODE=oldMode; }
                check(!plugin.hasSModEffect(),"no S-mod effect");
                check(plugin.getDescriptionParam(1,size).equals(type.solar()?"50 percent":"20 percent"),"description parameter");
            }
            plugin.applyEffectsBeforeShipCreation(ShipAPI.HullSize.CAPITAL_SHIP,stats,type.marker);
            check(cargo.computeEffective(2000f)==0f,"payload cargo penalty "+type);
            check(Math.abs(hull.computeEffective(10000f)-(type.solar()?5000f:8000f))<0.01f,"payload hull penalty "+type);
            plugin.applyEffectsBeforeShipCreation(ShipAPI.HullSize.CAPITAL_SHIP,stats,type.marker);
            check(Math.abs(hull.computeEffective(10000f)-(type.solar()?5000f:8000f))<0.01f,"no penalty stacking "+type);
        }
    }
    static void wanderingArrayChecks() {
        for(String type:Arrays.asList("stellar_mirror","stellar_shade")) {
            Fixture f=new Fixture(Conditions.HOT);
            SectorEntityToken part=f.piece(type), nonPlanet=f.piece("unrelated");
            check(!JneSolar.wandering(f.planet) && !JneSolar.wandering(f.star) &&
                !JneSolar.wandering(nonPlanet) && !JneSolar.wandering(null),"only solar components can wander");
            check(!JneSolar.wandering(part) && JneSolar.destroyed(part),"planetary wreckage is not wandering");
            f.market.addCondition(Conditions.SOLAR_ARRAY);
            check(!JneSolar.wandering(part) && !JneSolar.destroyed(part),"operational planetary array is not wandering");
            f.suppressed.add(Conditions.SOLAR_ARRAY);
            check(!JneSolar.wandering(part) && !JneSolar.destroyed(part),"suppressed planetary array is not wandering");
            f.suppressed.remove(Conditions.SOLAR_ARRAY);
            for(SectorEntityToken focus:Arrays.asList(null,f.star,nonPlanet,f.planet)) {
                part.setCircularOrbitPointingDown(focus,0f,100f,100f);
                boolean wandering=focus!=f.planet;
                check(JneSolar.wandering(part)==wandering,"wandering classification "+type);
                List<String> options=new ArrayList<>();
                List<Object> disabled=new ArrayList<>();
                OptionPanelAPI panel=proxy(OptionPanelAPI.class,(p,m,a)->{
                    if(m.getName().equals("addOption")) {
                        options.add((String)a[0]); options.add((String)a[1]);
                    } else if(m.getName().equals("setEnabled") && Boolean.FALSE.equals(a[1])) disabled.add(a[0]);
                    return zero(m.getReturnType());
                });
                InteractionDialogAPI dialog=proxy(InteractionDialogAPI.class,(p,m,a)->
                    m.getName().equals("getOptionPanel")?panel:zero(m.getReturnType()));
                check(JneCommand.wanderingArrayOption(dialog,part)==wandering,"wandering option eligibility "+type);
                if(wandering) {
                    check(!JneSolar.destroyed(part),"wanderer not planetary wreckage");
                    check(options.equals(Arrays.asList("This array has wandered off and is too damaged to use",
                        "jne_wandering_array")),"exact wandering option text and id");
                    check(disabled.equals(Collections.singletonList("jne_wandering_array")),"wandering option disabled");
                } else check(options.isEmpty() && disabled.isEmpty(),"no wandering option on planetary array");
            }
        }
    }
    public static void main(String[] args) {
        // Vanilla raid constructor reads UI colors from Global settings.
        Global.setSettings(proxy(SettingsAPI.class,(p,m,a)->{
            if(m.getName().equals("getColor")) return Color.WHITE;
            if(m.getName().equals("getInt")) {
                if("jneInfrastructureTransportCapacity".equals(a[0])) return 780;
                if("jneSolarTransportCapacity".equals(a[0])) return 2000;
            }
            return zero(m.getReturnType());
        }));
        hullPenaltyChecks();
        // Exercise the real campaign command's capacity filter with the same API the ship picker uses.
        JneCommand command=new JneCommand();
        transportChecks(command);
        casualtyChecks(command);
        pickerSelectionChecks();
        deploymentScopeChecks();
        wanderingArrayChecks();
        ShipVariantAPI emptyVariant=proxy(ShipVariantAPI.class,(p,m,a)->zero(m.getReturnType()));
        for(float cargo:new float[]{779f,780f,781f,799f,800f,900f,1500f,1999f,2000f,2500f}) {
            FleetMemberAPI transport=proxy(FleetMemberAPI.class,(p,m,a)->{
                if(m.getName().equals("getCargoCapacity")) {
                    if(m.getReturnType()==int.class) return Integer.valueOf((int)cargo);
                    return Float.valueOf(cargo);
                }
                if(m.getName().equals("getVariant")) return emptyVariant;
                return zero(m.getReturnType());
            });
            for(Payload type:Payload.values())
                check(command.eligibleRecovery(transport,type)==(cargo>=(type.solar()?2000:780)),
                    "production filter "+cargo+" "+type);
        }
        for(Payload type:Payload.values()) if(type.solar()) {
            Fixture f=new Fixture(Conditions.HOT,Conditions.POOR_LIGHT,"farmland_rich","high_gravity");
            SectorEntityToken unrelated=f.piece("unrelated");
            check(JneSolar.deployable(f.planet,type),"beneficial target");
            f.deploy(type); f.verify(type);
            f.market.reapplyConditions(); f.verify(type);
            check(!JneSolar.deployable(f.planet,type),"cannot stack");
            check(JneSolar.recoverable(f.planet,false)==type,"recover operational");
            check(JneSolar.recoverable(f.planet,true)==null,"inhabited denied");
            Policy.Transaction recovery=new Policy.Transaction();
            JneSolar.recover(recovery,f.planet); f.verifyRemoved(false); recovery.rollback(); f.verify(type);
            f.recover(); f.verifyRemoved(false);
            check(f.entities.containsKey(unrelated.getId()),"unrelated entity survives");
            f.deploy(type); f.verify(type); f.raid(); f.verifyRemoved(true);
            Policy.Transaction deploy=new Policy.Transaction();
            JneSolar.deploy(deploy,f.planet,type); f.verify(type); deploy.rollback(); f.verifyRemoved(true);
            f.deploy(type); f.verify(type); f.recover(); f.verifyRemoved(false);
            Fixture barren=new Fixture("high_gravity");
            check(!JneSolar.deployable(barren.planet,type),"no benefit");
            check(JneSolar.deploymentBlock(barren.planet,type).contains("no additional"),"explain no benefit");
            Fixture cramped=new Fixture("farmland_rich");
            cramped.moon(469f);
            check(!JneSolar.deployable(cramped.planet,type),"insufficient clearance");
            String reason=JneSolar.deploymentBlock(cramped.planet,type);
            check(reason.contains("Insufficient orbital clearance") && reason.contains("Test Moon"),"explain nearby moon");
            Fixture clear=new Fixture("farmland_rich");
            clear.moon(470f);
            check(JneSolar.deployable(clear.planet,type),"clearance boundary allowed");
            check(JneSolar.deploymentBlock(clear.planet,type)==null,"no block at boundary");
            check(JneSolar.deployable(new Fixture(Conditions.HOT).planet,type)==type.shades(),"hot only");
            check(JneSolar.deployable(new Fixture(Conditions.POOR_LIGHT).planet,type)==type.mirrors(),"light only");
            for(String agriculture:new String[]{"farmland_poor","farmland_adequate","farmland_rich","farmland_bountiful",Conditions.WATER_SURFACE})
                check(JneSolar.deployable(new Fixture(agriculture).planet,type),"potential agriculture "+agriculture);
        }
        // Complete either single-type array using the complementary or mixed payload.
        for(Payload first:new Payload[]{Payload.MIRROR,Payload.SHADE}) {
            Payload other=first==Payload.MIRROR?Payload.SHADE:Payload.MIRROR;
            for(Payload incoming:new Payload[]{other,Payload.MIXED}) {
                Fixture f=new Fixture(Conditions.HOT,Conditions.POOR_LIGHT,"farmland_rich","high_gravity");
                f.deploy(first); f.verify(first);
                List<SectorEntityToken> oldPieces=JneSolar.components(f.planet);
                MarketConditionAPI originalCondition=f.market.getCondition(Conditions.SOLAR_ARRAY);
                for(SectorEntityToken part:oldPieces) check(JneSolar.planet(part)==f.planet,"direct component parent");
                check(!JneSolar.deployable(f.planet,first),"duplicate component rejected");
                check(JneSolar.deployable(f.planet,incoming),"complementary payload allowed");
                check(JneSolar.benefits(f.planet,incoming).contains("+1 additional food"),"preview incremental bonus");
                Policy.Transaction tx=new Policy.Transaction();
                JneSolar.deploy(tx,f.planet,incoming); f.verify(Payload.MIXED);
                check(JneSolar.components(f.planet).containsAll(oldPieces),"existing components retained");
                check(f.market.getCondition(Conditions.SOLAR_ARRAY)==originalCondition,"same native condition");
                tx.rollback(); f.verify(first);
                check(JneSolar.components(f.planet).equals(oldPieces),"rollback restores original components");
                f.deploy(incoming); f.verify(Payload.MIXED);
                f.market.reapplyConditions(); f.verify(Payload.MIXED);
                check(JneSolar.recoverable(f.planet,false)==Payload.MIXED,"completed array recovers mixed");
                for(SectorEntityToken part:JneSolar.components(f.planet)) check(JneSolar.planet(part)==f.planet,"either mixed component finds parent");
                f.raid(); f.verifyRemoved(true);
                check(JneSolar.recoverable(f.planet,false)==null,"destroyed mixed not recoverable");
                check(JneSolar.destroyed(f.planet),"destroyed array shown on planet");
                for(SectorEntityToken part:JneSolar.components(f.planet))
                    check(JneSolar.destroyed(part),"destroyed array shown on each remaining component");
            }
            Fixture farmOnly=new Fixture("farmland_rich");
            farmOnly.deploy(first);
            check(JneSolar.deployable(farmOnly.planet,other),"agricultural upgrade alone allowed");
            farmOnly.deploy(other);
            check(farmOnly.food.getModifiedValue()==2f,"agricultural upgrade two total");
            Fixture noBenefit=new Fixture(first==Payload.MIRROR?Conditions.POOR_LIGHT:Conditions.HOT);
            noBenefit.deploy(first);
            check(!JneSolar.deployable(noBenefit.planet,other),"no added benefit rejected");
        }
        Fixture original=new Fixture(Conditions.HOT,Conditions.POOR_LIGHT,"farmland_rich","high_gravity");
        original.piece("stellar_mirror"); original.market.addCondition(Conditions.SOLAR_ARRAY);
        check(original.suppressed.contains(Conditions.HOT)&&original.suppressed.contains(Conditions.POOR_LIGHT),"untouched vanilla behaviour");
        check(original.food.getModifiedValue()==2f,"vanilla food remains two");
        check(!JneSolar.deployable(original.planet,Payload.SHADE),"untouched Domain cannot be upgraded");
        check(!JneSolar.destroyed(original.planet),"operational array not destroyed");
        original.suppressed.add(Conditions.SOLAR_ARRAY);
        check(!JneSolar.destroyed(original.planet),"suppressed array not destroyed");
        original.suppressed.remove(Conditions.SOLAR_ARRAY);
        original.recover(); original.verifyRemoved(false);
        check(!JneSolar.destroyed(original.planet),"no wreckage after recovery");
        check(!JneSolar.destroyed(new Fixture(Conditions.HOT).planet),"planet without array not destroyed");
        Fixture existing=new Fixture(Conditions.HOT,Conditions.POOR_LIGHT,"farmland_rich");
        existing.suppressed.add(Conditions.HOT);
        existing.deploy(Payload.SHADE); existing.raid();
        check(existing.suppressed.contains(Conditions.HOT),"pre-existing suppression retained");
        System.out.println("PASS: "+checks+" solar lifecycle/API-double checks (including native raid)");
    }
}
