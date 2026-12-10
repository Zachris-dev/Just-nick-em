package justnickem;
import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.BaseHullMod;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.campaign.CampaignUIAPI.CoreUITradeMode;
import com.fs.starfarer.api.campaign.econ.MarketAPI;
import com.fs.starfarer.api.ui.TooltipMakerAPI;

/** Native restorable D-mod; only the casualty listener assigns it. The CSV intentionally
 * uses dmod but not damage or destroyedDamageAlways, so ordinary random D-mod generation
 * should not produce it. It blocks reloading until native restoration removes it. */
public final class JneDestroyedPayloadHullmod extends BaseHullMod {
    @Override public void applyEffectsBeforeShipCreation(ShipAPI.HullSize size,MutableShipStatsAPI stats,String id) {
        stats.getCargoMod().modifyMult(id,0.9f);
        stats.getHullBonus().modifyMult(id,Policy.payloadHullMultiplier(id));
    }
    @Override public String getDescriptionParam(int index,ShipAPI.HullSize size) {
        if(index!=0) return "";
        return Global.CODEX_TOOLTIP_MODE?
            "While the remains of the destroyed Domain machinery have been cleared from the cargo holds, the extensive structural alterations remain. Reinforcements and compromised internal bulkheads reduce the usable cargo space. Only a hull restoration can repair the damage.":
            "What was once delicate Domain machinery is now so much rubble. What remains is the savagery you did to your ship to get it inside intact. You could weep.";
    }
    @Override public void addPostDescriptionSection(TooltipMakerAPI tooltip,ShipAPI.HullSize size,ShipAPI ship,float width,boolean isForModSpec) {
        tooltip.addPara("Cargo capacity reduced by 10 percent.",10f);
        int penalty=spec==null?0:Math.round(100f*(1f-Policy.payloadHullMultiplier(spec.getId())));
        if(penalty>0) tooltip.addPara("Maximum hull points reduced by "+penalty+" percent.",5f);
        tooltip.addPara("The equipment is destroyed and cannot be deployed. This ship cannot recover another installation until the damage is restored.",5f);
    }
    @Override public boolean isApplicableToShip(ShipAPI ship) { return true; }
    @Override public boolean hasSModEffect() { return false; }
    @Override public boolean canBeAddedOrRemovedNow(ShipAPI ship,MarketAPI market,CoreUITradeMode mode) { return false; }
    @Override public String getCanNotBeInstalledNowReason(ShipAPI ship,MarketAPI market,CoreUITradeMode mode) {
        return "Caused by destruction of transported Domain equipment. Repair through hull restoration.";
    }
}
