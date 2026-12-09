package justnickem;
import com.fs.starfarer.api.combat.BaseHullMod;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI;
public final class JnePayloadHullmod extends BaseHullMod {
    @Override public void applyEffectsBeforeShipCreation(ShipAPI.HullSize size, MutableShipStatsAPI stats, String id) {
        stats.getCargoMod().modifyMult(id,0f);
    }
    @Override public boolean isApplicableToShip(ShipAPI ship) { return false; }
}
