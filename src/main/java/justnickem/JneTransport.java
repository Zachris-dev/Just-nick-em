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
        return hasMarker(variant,p.marker);
    }
    private static boolean hasMarker(ShipVariantAPI variant,String id) {
        Set<String> permanent=variant.getPermaMods();
        return variant.hasHullMod(id) || permanent!=null && permanent.contains(id);
    }
    static boolean hasDestroyedMarker(ShipVariantAPI variant) {
        return hasMarker(variant,Policy.DESTROYED_INFRA)||hasMarker(variant,Policy.DESTROYED_SOLAR);
    }
    // Fail closed on even malformed/suppressed markers: a damaged or ambiguous transport
    // cannot load a second payload, and carried() separately rejects it for deployment.
    static boolean hasAnyMarker(ShipVariantAPI variant) {
        if(hasDestroyedMarker(variant)) return true;
        for(Payload p:Payload.values()) if(hasMarker(variant,p)) return true;
        return false;
    }
    static Payload carried(ShipVariantAPI variant) {
        if(hasDestroyedMarker(variant)) return null;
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
        // Do not mutate a possibly shared stock variant. REFIT prevents vanilla fleet
        // synchronization from rebuilding it as a stock variant and dropping the marker.
        final ShipVariantAPI loaded=previous.clone();
        loaded.setSource(VariantSource.REFIT);
        loaded.addPermaMod(payload.marker,false);
        tx.step(()->{
            ship.setVariant(loaded,false,true);
            refresh.run();
            verifyLoaded(ship,payload);
        },()->{ship.setVariant(previous,false,true);refresh.run();});
    }
    /** Replace the payload on a cloned variant. Never mutate the old variant or sync fleet lists mid-engagement. */
    static boolean destroyPayload(FleetMemberAPI ship,java.util.function.Consumer<ShipVariantAPI> markDamagedHull) {
        ShipVariantAPI previous=ship.getVariant();
        Payload payload=carried(previous);
        if(payload==null) return false;
        String damage=Policy.destroyedMarker(payload);
        ShipVariantAPI next=previous.clone();
        next.setSource(VariantSource.REFIT);
        next.removePermaMod(payload.marker);
        next.removeMod(payload.marker);
        next.addPermaMod(damage,false);
        markDamagedHull.accept(next);
        Policy.Transaction tx=new Policy.Transaction();
        try {
            tx.step(()->{
                ship.setVariant(next,false,true);
                ship.updateStats();
                ShipVariantAPI actual=ship.getVariant();
                if(hasMarker(actual,payload) || !actual.hasHullMod(damage) ||
                   actual.getPermaMods()==null || !actual.getPermaMods().contains(damage) ||
                   actual.getSuppressedMods()!=null && actual.getSuppressedMods().contains(damage) ||
                   actual.getSource()!=VariantSource.REFIT)
                    throw new IllegalStateException("Destroyed payload failed verification: "+describe(ship));
            },()->{ship.setVariant(previous,false,true);ship.updateStats();});
            tx.commit();
            return true;
        } catch(RuntimeException failure) {
            try { tx.rollback(); } catch(RuntimeException rollback) { failure.addSuppressed(rollback); }
            throw failure;
        }
    }
    static String describe(FleetMemberAPI ship) {
        ShipVariantAPI v=ship.getVariant();
        return ship.getShipName()+" ["+ship.getId()+"] variant="+v.getHullVariantId()+
            " source="+v.getSource()+" cargo="+ship.getCargoCapacity()+" hullmods="+v.getHullMods()+
            " permanent="+v.getPermaMods()+" suppressed="+v.getSuppressedMods();
    }
}
