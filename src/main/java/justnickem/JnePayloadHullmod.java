package justnickem;
import com.fs.starfarer.api.combat.BaseHullMod;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.campaign.CampaignUIAPI.CoreUITradeMode;
import com.fs.starfarer.api.campaign.econ.MarketAPI;
import com.fs.starfarer.api.ui.TooltipMakerAPI;
public final class JnePayloadHullmod extends BaseHullMod {
    @Override public void applyEffectsBeforeShipCreation(ShipAPI.HullSize size, MutableShipStatsAPI stats, String id) {
        stats.getCargoMod().modifyMult(id,0f);
        stats.getHullBonus().modifyMult(id,Policy.payloadHullMultiplier(id));
    }
    // The CSV contains narrative prose only. Render the effects separately, including in the
    // Codex (where ship, market and campaign state need not exist). No raw percent format tokens.
    @Override public String getDescriptionParam(int index, ShipAPI.HullSize size) {
        return index==0?"zero":index==1?Integer.toString(hullPenaltyPercent())+" percent":"";
    }
    private int hullPenaltyPercent() {
        return spec==null?0:Math.round(100f*(1f-Policy.payloadHullMultiplier(spec.getId())));
    }
    @Override public void addPostDescriptionSection(TooltipMakerAPI tooltip, ShipAPI.HullSize size,
            ShipAPI ship, float width, boolean isForModSpec) {
        tooltip.addPara("Cargo capacity reduced to zero.",10f);
        if(hullPenaltyPercent()>0) tooltip.addPara("Maximum hull points reduced by "+hullPenaltyPercent()+" percent.",5f);
        tooltip.addPara("The transport is dismantled when the installation is deployed.",5f);
    }
    @Override public boolean hasSModEffect() { return false; }
    // Hidden and permanent, but valid on the ship. Never let the refit UI add/remove it.
    @Override public boolean isApplicableToShip(ShipAPI ship) { return true; }
    @Override public boolean canBeAddedOrRemovedNow(ShipAPI ship, MarketAPI marketOrNull, CoreUITradeMode mode) { return false; }
    @Override public String getCanNotBeInstalledNowReason(ShipAPI ship, MarketAPI marketOrNull, CoreUITradeMode mode) {
        return "Installed only when recovering Domain infrastructure.";
    }
}
