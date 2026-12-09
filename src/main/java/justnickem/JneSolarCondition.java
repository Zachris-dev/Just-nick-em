package justnickem;

import com.fs.starfarer.api.campaign.SectorEntityToken;
import com.fs.starfarer.api.campaign.econ.Industry;
import com.fs.starfarer.api.impl.campaign.econ.SolarArray;
import com.fs.starfarer.api.impl.campaign.ids.Conditions;
import com.fs.starfarer.api.ui.TooltipMakerAPI;
import justnickem.Policy.Payload;

/** Retains the native condition ID and raid objective. Untouched arrays behave exactly as vanilla. */
public final class JneSolarCondition extends SolarArray {
    static final String TYPE_KEY = "$jne_solar_type";
    private boolean ownsHot, ownsLight;
    private Payload subtype() {
        SectorEntityToken planet=market.getPrimaryEntity();
        if(planet==null) return null;
        Object value=planet.getMemoryWithoutUpdate().get(TYPE_KEY);
        for(Payload p:Payload.values()) if(p.solar() && p.domain.equals(value)) return p;
        return null;
    }
    @Override public void apply(String id) {
        Payload p=subtype();
        if(p==null) { super.apply(id); return; }
        if(Policy.suppresses(p,Conditions.HOT) && !market.isConditionSuppressed(Conditions.HOT)) {
            market.suppressCondition(Conditions.HOT); ownsHot=true;
        }
        if(Policy.suppresses(p,Conditions.POOR_LIGHT) && !market.isConditionSuppressed(Conditions.POOR_LIGHT)) {
            market.suppressCondition(Conditions.POOR_LIGHT); ownsLight=true;
        }
        Industry industry=getIndustry();
        if(industry!=null) industry.getSupplyBonusFromOther().modifyFlat(id,FARMING_BONUS,p.label);
    }
    @Override public void unapply(String id) {
        if(subtype()==null) { super.unapply(id); return; }
        if(ownsHot) { market.unsuppressCondition(Conditions.HOT); ownsHot=false; }
        if(ownsLight) { market.unsuppressCondition(Conditions.POOR_LIGHT); ownsLight=false; }
        Industry industry=getIndustry();
        if(industry!=null) industry.getSupplyBonusFromOther().unmodifyFlat(id);
    }
    @Override protected void createTooltipAfterDescription(TooltipMakerAPI tooltip, boolean expanded) {
        Payload p=subtype();
        if(p==null) { super.createTooltipAfterDescription(tooltip,expanded); return; }
        String effects=p==Payload.MIXED?"Hot and Poor Light":p==Payload.MIRROR?"Poor Light":"Hot";
        tooltip.addPara(p.label+": counters "+effects+". Increases Farming or Aquaculture food production by "+FARMING_BONUS+".",10f);
    }
}
