package justnickem;

import java.util.Set;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.loading.VariantSource;
import justnickem.Policy.Payload;

/** Permanent transport state lives on the refitted ship variant, never on a fleet ID ledger. */
final class JneTransport {
    private JneTransport() {}
    static boolean hasMarker(ShipVariantAPI variant,Payload p) {
        Set<String> permanent=variant.getPermaMods();
        return variant.hasHullMod(p.marker) || permanent!=null && permanent.contains(p.marker);
    }
    static boolean hasAnyMarker(ShipVariantAPI variant) {
        for(Payload p:Payload.values()) if(hasMarker(variant,p)) return true;
        return false;
    }
    static Payload carried(ShipVariantAPI variant) {
        Payload found=null;
        for(Payload p:Payload.values()) if(hasMarker(variant,p)) {
            if(found!=null) return null;
            // Do not deploy from a non-permanent, missing, or suppressed marker.
            Set<String> permanent=variant.getPermaMods();
            Set<String> suppressed=variant.getSuppressedMods();
            if(permanent==null || !permanent.contains(p.marker) || !variant.hasHullMod(p.marker)
                || suppressed!=null && suppressed.contains(p.marker)) return null;
            found=p;
        }
        return found;
    }
    static void verifyLoaded(FleetMemberAPI ship,Payload payload) {
        ShipVariantAPI actual=ship.getVariant();
        if(carried(actual)!=payload || actual.getSource()!=VariantSource.REFIT ||
                !(ship.getCargoCapacity()<=0.01f))
            throw new IllegalStateException("Payload failed verification after synchronization: "+describe(ship));
    }
    static void load(Policy.Transaction tx,FleetMemberAPI ship,Payload payload,Runnable refresh) {
        final ShipVariantAPI previous=ship.getVariant();
        if(hasAnyMarker(previous)) throw new IllegalStateException("Transport already has a payload marker");
        final ShipVariantAPI loaded=previous.clone();
        loaded.setSource(VariantSource.REFIT);
        loaded.addPermaMod(payload.marker,false);
        tx.step(()->{
            ship.setVariant(loaded,false,true);
            refresh.run();
            verifyLoaded(ship,payload);
        },()->{ship.setVariant(previous,false,true);refresh.run();});
    }
    static String describe(FleetMemberAPI ship) {
        ShipVariantAPI v=ship.getVariant();
        return ship.getShipName()+" ["+ship.getId()+"] variant="+v.getHullVariantId()+
            " source="+v.getSource()+" cargo="+ship.getCargoCapacity()+" hullmods="+v.getHullMods()+
            " permanent="+v.getPermaMods()+" suppressed="+v.getSuppressedMods();
    }
}
