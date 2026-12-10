package justnickem;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.SectorEntityToken;
import com.fs.starfarer.api.campaign.econ.Industry;
import com.fs.starfarer.api.impl.campaign.econ.SolarArray;
import com.fs.starfarer.api.impl.campaign.ids.Conditions;
import com.fs.starfarer.api.ui.TooltipMakerAPI;
import justnickem.Policy.Payload;

/** Retains the native condition ID and raid objective. Untouched arrays behave exactly as vanilla. */
public final class JneSolarCondition extends SolarArray {
    static final String TYPE_KEY = "$jne_solar_type";
    // Track only suppressions introduced by this plugin; unapply must not clear a
    // suppression already owned by another effect. Concurrent third-party changes are
    // still a compatibility risk; these flags are not a global suppression registry.
    private boolean ownsHot, ownsLight;
    Payload subtype() {
        if(market==null) return null;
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
        if(industry!=null) industry.getSupplyBonusFromOther().modifyFlat(id,Policy.foodBonus(p),p.label);
    }
    @Override public void unapply(String id) {
        if(subtype()==null) { super.unapply(id); return; }
        if(ownsHot) { market.unsuppressCondition(Conditions.HOT); ownsHot=false; }
        if(ownsLight) { market.unsuppressCondition(Conditions.POOR_LIGHT); ownsLight=false; }
        Industry industry=getIndustry();
        if(industry!=null) industry.getSupplyBonusFromOther().unmodifyFlat(id);
    }
    @Override public String getName() {
        Payload p=subtype();
        return p==null?super.getName():p.label;
    }

    /** Replace the entire description, not just the vanilla post-description effect section. */
    @Override public void createTooltip(TooltipMakerAPI tooltip, boolean expanded) {
        Payload p=subtype();
        if(p==null) { super.createTooltip(tooltip,expanded); return; }
        if(!Global.CODEX_TOOLTIP_MODE) tooltip.addTitle(p.label,market.getTextColorForFactionOrPlanet());
        if(p==Payload.MIRROR) {
            tooltip.addPara("Orbital mirrors redirect stellar light toward the planet's surface.",10f);
            tooltip.addPara("Suppresses the Poor Light condition when present.",10f);
        } else if(p==Payload.SHADE) {
            tooltip.addPara("Orbital shades reduce the amount of stellar radiation reaching the planet's surface.",10f);
            tooltip.addPara("Suppresses the Hot condition when present.",10f);
        } else {
            tooltip.addPara("A combined network of orbital mirrors and shades regulates stellar illumination and heating.",10f);
            tooltip.addPara("Suppresses the Hot and Poor Light conditions when present.",10f);
        }
        tooltip.addPara("Increases Farming or Aquaculture food production by "+Policy.foodBonus(p)+".",10f);
    }
}
