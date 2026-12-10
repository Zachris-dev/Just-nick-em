package justnickem;

import java.util.*;
import java.util.function.Consumer;
import java.util.function.DoubleSupplier;
import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.BaseCampaignEventListener;
import com.fs.starfarer.api.campaign.EngagementResultForFleetAPI;
import com.fs.starfarer.api.combat.EngagementResultAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.impl.campaign.DModManager;

/** Invoked before FleetEncounterContext applies casualties and prepares recovery. */
final class JneEngagementListener extends BaseCampaignEventListener {
    // Transient result deduplication: the same engagement callback must not cause a
    // second chance roll. Weak keys avoid retaining completed battle objects.
    private final Map<EngagementResultAPI,Boolean> seen=new WeakHashMap<>();
    private final Random random=new Random();
    JneEngagementListener() { super(false); }
    @Override public void reportPlayerEngagement(EngagementResultAPI result) {
        if(result==null || seen.put(result,Boolean.TRUE)!=null) return;
        float probability=JneSettings.disabledLossProbability();
        process(result,probability,random::nextDouble,DModManager::setDHull,(ship,destroyed,lost)->{
            Global.getLogger(JneEngagementListener.class).info("JNE payload casualty: "+ship.getShipName()+
                " ["+ship.getId()+"] destroyed="+destroyed+" payloadLost="+lost+" "+JneTransport.describe(ship));
        });
    }
    interface Reporter { void report(FleetMemberAPI ship,boolean destroyed,boolean lost); }
    static void process(EngagementResultAPI result,float probability,DoubleSupplier roll,
                        Consumer<ShipVariantAPI> markDamagedHull,Reporter reporter) {
        // Process both sides: ships sold with cargo can also appear as casualties.
        // Destroyed takes precedence even if a mod reports the same casualty twice.
        Map<String,FleetMemberAPI> destroyed=new LinkedHashMap<>(), disabled=new LinkedHashMap<>();
        for(EngagementResultForFleetAPI side:new EngagementResultForFleetAPI[]{result.getWinnerResult(),result.getLoserResult()}) {
            if(side==null) continue;
            collect(destroyed,side.getDestroyed());
            collect(disabled,side.getDisabled());
        }
        for(FleetMemberAPI ship:destroyed.values()) casualty(ship,true,probability,roll,markDamagedHull,reporter);
        for(Map.Entry<String,FleetMemberAPI> entry:disabled.entrySet())
            if(!destroyed.containsKey(entry.getKey())) casualty(entry.getValue(),false,probability,roll,markDamagedHull,reporter);
    }
    private static void collect(Map<String,FleetMemberAPI> output,List<FleetMemberAPI> members) {
        if(members!=null) for(FleetMemberAPI ship:members) if(ship!=null) output.put(ship.getId(),ship);
    }
    private static void casualty(FleetMemberAPI ship,boolean destroyed,float probability,DoubleSupplier roll,
                                 Consumer<ShipVariantAPI> markDamagedHull,Reporter reporter) {
        if(JneTransport.carried(ship.getVariant())==null) return;
        try {
            boolean lost=Policy.losesPayload(destroyed,destroyed?0f:(float)roll.getAsDouble(),probability);
            if(lost) JneTransport.destroyPayload(ship,markDamagedHull);
            reporter.report(ship,destroyed,lost);
        } catch(RuntimeException ex) {
            // Do not crash the entire battle/recovery dialog if an incompatible variant refuses modification.
            Global.getLogger(JneEngagementListener.class).error("JNE payload casualty replacement failed for "+ship.getId(),ex);
        }
    }
}
