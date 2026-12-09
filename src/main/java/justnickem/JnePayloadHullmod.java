package justnickem;
import com.fs.starfarer.api.combat.BaseHullMod;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.campaign.CampaignUIAPI.CoreUITradeMode;
import com.fs.starfarer.api.campaign.econ.MarketAPI;
public final class JnePayloadHullmod extends BaseHullMod {
    @Override public void applyEffectsBeforeShipCreation(ShipAPI.HullSize size, MutableShipStatsAPI stats, String id) {
        stats.getCargoMod().modifyMult(id,0f);
        stats.getHullBonus().modifyMult(id,Policy.payloadHullMultiplier(id));
    }
    // Hidden and permanent, but valid on the ship. Never let the refit UI add/remove it.
    @Override public boolean isApplicableToShip(ShipAPI ship) { return true; }
    @Override public boolean canBeAddedOrRemovedNow(ShipAPI ship, MarketAPI marketOrNull, CoreUITradeMode mode) { return false; }
    @Override public String getCanNotBeInstalledNowReason(ShipAPI ship, MarketAPI marketOrNull, CoreUITradeMode mode) {
        return "Installed only when recovering Domain infrastructure.";
    }
}
