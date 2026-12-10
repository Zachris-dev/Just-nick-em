package justnickem;
import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.BaseHullMod;
import justnickem.Policy.Payload;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.campaign.CampaignUIAPI.CoreUITradeMode;
import com.fs.starfarer.api.campaign.econ.MarketAPI;
import com.fs.starfarer.api.ui.TooltipMakerAPI;
/** The permanent carrying marker is both the persistent payload record and the source
 * of ship penalties. Cargo capacity alone is not proof of payload ownership. */
public final class JnePayloadHullmod extends BaseHullMod {
    @Override public void applyEffectsBeforeShipCreation(ShipAPI.HullSize size, MutableShipStatsAPI stats, String id) {
        stats.getCargoMod().modifyMult(id,0f);
        stats.getHullBonus().modifyMult(id,Policy.payloadHullMultiplier(id));
    }
    // A single description parameter selects the prose for the current context.
    // Mechanical effects are rendered separately, without raw percent signs.
    @Override public String getDescriptionParam(int index, ShipAPI.HullSize size) {
        if(index==0) return narrative(payload(),Global.CODEX_TOOLTIP_MODE);
        return index==1?Integer.toString(hullPenaltyPercent())+" percent":"";
    }
    private Payload payload() {
        if(spec!=null) for(Payload p:Payload.values()) if(p.marker.equals(spec.getId())) return p;
        return null;
    }
    static String narrative(Payload p,boolean codex) {
        if(p==null) return "A recovered Domain installation occupies this transport.";
        if(!codex) {
            if(p.solar()) return "The entire side of the ship was peeled away and the solar assembly was eased in. This ship is not long for this galaxy.";
            return "The "+p.label+" this ship carries did not fit through the standard cargo doors, so a large area of the hull was cut through to ease the delicate equipment in. This ship is fatally compromised.";
        }
        if(!p.solar()) {
            String name=p.label.toLowerCase(java.util.Locale.ROOT);
            int capacity=JneSettings.infrastructureCapacity();
            return "Recovering a Domain-era "+name+" requires a freighter with at least "+capacity+
                " units of cargo capacity. Extensive structural cutting is necessary to move the equipment, which is too large for the cargo doors, rendering the vessel unsuitable for conventional cargo transport. The vessel is dismantled when the "+name+" is installed at its destination.";
        }
        String subject=p==Payload.SHADE?"a delicate solar Shade":p==Payload.MIRROR?"delicate solar Mirrors":"a delicate solar Array";
        return "Recovering "+subject+" requires a very large transport with its whole side cut open to allow the wispy filament to be folded without too many twists. The resulting ship runs on duct tape and prayer, on its last journey.";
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
