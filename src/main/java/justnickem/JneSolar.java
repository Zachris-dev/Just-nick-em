package justnickem;

import java.util.*;
import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.*;
import com.fs.starfarer.api.campaign.econ.*;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.impl.campaign.ids.Conditions;
import com.fs.starfarer.api.util.Misc;
import justnickem.Policy.Payload;

/** Planet-local array discovery, eligibility, and compensating changes. */
final class JneSolar {
    private static final String MIRROR="stellar_mirror", SHADE="stellar_shade";
    static boolean component(SectorEntityToken e) {
        return e!=null && (MIRROR.equals(e.getCustomEntityType()) || SHADE.equals(e.getCustomEntityType()));
    }
    static PlanetAPI planet(SectorEntityToken target) {
        if(component(target)) {
            SectorEntityToken parent=target.getOrbitFocus();
            if(target.getContainingLocation()==null ||
                target.getContainingLocation().getEntityById(target.getId())!=target ||
                parent==null || parent.getContainingLocation()!=target.getContainingLocation()) return null;
            target=parent;
        }
        if(!(target instanceof PlanetAPI)) return null;
        PlanetAPI p=(PlanetAPI)target;
        return !p.isStar() && p.getMarket()!=null && p.getContainingLocation() instanceof StarSystemAPI &&
            p.getContainingLocation().getEntityById(p.getId())==p ? p:null;
    }
    /** Unattached components are not planetary wreckage: they have no valid planet to recover from. */
    static boolean wandering(SectorEntityToken target) {
        return component(target) && planet(target)==null;
    }
    // Physical components belong to their actual orbital parent, not every planet in the
    // system. Both the condition and pieces must agree for recovery or completion.
    static List<SectorEntityToken> components(PlanetAPI p) {
        List<SectorEntityToken> result=new ArrayList<SectorEntityToken>();
        if(p!=null) for(SectorEntityToken e:p.getContainingLocation().getAllEntities())
            if(e.getOrbitFocus()==p && component(e)) result.add(e);
        return result;
    }
    static Payload type(List<SectorEntityToken> pieces) {
        boolean mirrors=false,shades=false;
        for(SectorEntityToken e:pieces) { mirrors|=MIRROR.equals(e.getCustomEntityType()); shades|=SHADE.equals(e.getCustomEntityType()); }
        return Policy.solarType(mirrors,shades);
    }
    static boolean protectedObject(SectorEntityToken e) {
        return e.hasTag("story_critical") || e.hasTag("fading_out_and_expiring") ||
            e.getMemoryWithoutUpdate().getBoolean("$story_critical") ||
            e.getMemoryWithoutUpdate().getBoolean("$missionImportant");
    }
    static boolean protectedArray(PlanetAPI p) {
        if(protectedObject(p) || p.hasTag("non_clickable")) return true;
        for(SectorEntityToken e:components(p)) {
            if(protectedObject(e)) return true;
            // Do not remove anything that is itself an orbital focus.
            for(SectorEntityToken other:p.getContainingLocation().getAllEntities())
                if(other!=e && other.getOrbitFocus()==e) return true;
        }
        return false;
    }
    static boolean raw(MarketAPI m,String id) {
        for(MarketConditionAPI c:m.getConditions()) if(id.equals(c.getId())) return true;
        return false;
    }
    static boolean active(MarketAPI m,String id) { return raw(m,id) && !m.isConditionSuppressed(id); }
    /** A raid destroys the condition but leaves its physical orbital structures.
     * Suppressed but still present conditions are not destroyed arrays. */
    static boolean destroyed(SectorEntityToken target) {
        PlanetAPI p=planet(target);
        return p!=null && !raw(p.getMarket(),Conditions.SOLAR_ARRAY) && !components(p).isEmpty();
    }
    static Payload recoverable(PlanetAPI p,boolean inhabited) {
        if(p==null) return null;
        Payload type=type(components(p));
        return Policy.canRecoverSolar(type,active(p.getMarket(),Conditions.SOLAR_ARRAY),inhabited,protectedArray(p),true)?type:null;
    }
    static boolean agricultural(MarketAPI m) {
        return active(m,Conditions.WATER_SURFACE) || active(m,"farmland_poor") ||
            active(m,"farmland_adequate") || active(m,"farmland_rich") || active(m,"farmland_bountiful");
    }
    /** Only our own operational arrays can be completed; original Domain arrays retain vanilla effects. */
    static Payload installedSubtype(PlanetAPI p) {
        if(p==null || !active(p.getMarket(),Conditions.SOLAR_ARRAY)) return null;
        MarketConditionAPI c=p.getMarket().getCondition(Conditions.SOLAR_ARRAY);
        if(c==null || !(c.getPlugin() instanceof JneSolarCondition)) return null;
        Payload installed=((JneSolarCondition)c.getPlugin()).subtype();
        return installed!=null && installed==type(components(p))?installed:null;
    }
    static boolean deployable(PlanetAPI p,Payload type) {
        return deploymentBlock(p,type)==null;
    }
    /** A single source of truth for both eligibility and the player-facing explanation. */
    static String deploymentBlock(PlanetAPI p,Payload type) {
        if(p==null) return "No suitable planet selected.";
        if(type==null || !type.solar()) return "No solar array payload.";
        if(protectedArray(p)) return "This planet or its orbital infrastructure is protected.";
        if(p.isMoon()) return "Solar array deployment around moons is not supported.";
        if(!(p.getOrbitFocus() instanceof PlanetAPI) ||
            !((PlanetAPI)p.getOrbitFocus()).isStar() || !(p.getCircularOrbitPeriod()>0f))
            return "The planet has no suitable stellar orbit for a synchronized array.";
        for(PlanetAPI other:((StarSystemAPI)p.getContainingLocation()).getPlanets()) {
            if(other.getOrbitFocus()==p && other.getCircularOrbitRadius()<p.getRadius()+other.getRadius()+320f) {
                String name=other.getName();
                return "Insufficient orbital clearance: "+(name==null || name.isEmpty()?"a nearby moon":name)+" orbits too close to the planet for safe array deployment.";
            }
        }
        MarketAPI m=p.getMarket();
        if(raw(m,Conditions.SOLAR_ARRAY)) {
            Payload existing=installedSubtype(p);
            if(existing==null) return "The existing solar array is a Domain installation, suppressed, or has inconsistent components.";
            if(existing==Payload.MIXED) return "This planet already has a complete mixed solar array.";
            if(Policy.missingSolar(existing,type)==null) return "This payload contains no missing component for the existing "+existing.label+".";
            if(!Policy.canCompleteSolar(existing,type,active(m,Conditions.HOT),active(m,Conditions.POOR_LIGHT),agricultural(m)))
                return "Completing this array would provide no additional environmental or agricultural benefit.";
            return null;
        }
        if(!Policy.canDeploySolar(type,false,active(m,Conditions.HOT),active(m,Conditions.POOR_LIGHT),agricultural(m)))
            return "This "+type.label.toLowerCase(Locale.ROOT)+" would provide no additional environmental or agricultural benefit.";
        return null;
    }
    static String benefits(PlanetAPI p,Payload type) {
        MarketAPI m=p.getMarket();
        Payload existing=installedSubtype(p);
        Payload adding=existing==null?type:Policy.missingSolar(existing,type);
        if(adding==null) return "";
        List<String> result=new ArrayList<String>();
        if(existing!=null) result.add("completes "+existing.label+" as a Mixed Solar Array");
        if(adding.shades() && active(m,Conditions.HOT)) result.add("suppresses Hot");
        if(adding.mirrors() && active(m,Conditions.POOR_LIGHT)) result.add("suppresses Poor Light");
        if(agricultural(m)) result.add(existing==null?"+"+Policy.foodBonus(type)+" food production":"+1 additional food production (+2 total)");
        if(existing!=null && type==Payload.MIXED) result.add("redundant components are expended");
        return String.join("; ",result);
    }
    private static void removePieces(Policy.Transaction tx,PlanetAPI p) {
        final LocationAPI loc=p.getContainingLocation();
        for(final SectorEntityToken e:components(p))
            tx.step(()->loc.removeEntity(e),()->{if(loc.getEntityById(e.getId())==null)loc.addEntity(e);});
    }
    private static void setType(Policy.Transaction tx,PlanetAPI p,Payload type) {
        final MemoryAPI mem=p.getMemoryWithoutUpdate();
        final Object old=mem.get(JneSolarCondition.TYPE_KEY);
        tx.step(()->{if(type==null)mem.unset(JneSolarCondition.TYPE_KEY);else mem.set(JneSolarCondition.TYPE_KEY,type.domain);},
            ()->{if(old==null)mem.unset(JneSolarCondition.TYPE_KEY);else mem.set(JneSolarCondition.TYPE_KEY,old);});
    }
    static void recover(Policy.Transaction tx,PlanetAPI p) {
        final MarketAPI m=p.getMarket();
        final boolean surveyed=m.getCondition(Conditions.SOLAR_ARRAY).isSurveyed();
        tx.step(()->{m.removeCondition(Conditions.SOLAR_ARRAY);m.reapplyConditions();},()->{
            if(!raw(m,Conditions.SOLAR_ARRAY)) {
                m.addCondition(Conditions.SOLAR_ARRAY);
                m.getCondition(Conditions.SOLAR_ARRAY).setSurveyed(surveyed);
            }
            m.reapplyConditions();
        });
        setType(tx,p,null);
        removePieces(tx,p);
    }
    private static void addPiece(Policy.Transaction tx,PlanetAPI p,String id,String name,float offset,float distance) {
        final LocationAPI loc=p.getContainingLocation();
        final SectorEntityToken[] piece={null};
        tx.step(()->{
            piece[0]=loc.addCustomEntity(null,name,id,"neutral");
            piece[0].setCircularOrbitPointingDown(p,p.getCircularOrbitAngle()+offset,p.getRadius()+distance,p.getCircularOrbitPeriod());
        },()->{if(piece[0]!=null)loc.removeEntity(piece[0]);});
    }
    static void deploy(Policy.Transaction tx,PlanetAPI p,Payload type) {
        final MarketAPI m=p.getMarket();
        if(!deployable(p,type)) throw new IllegalStateException(deploymentBlock(p,type));
        final Payload existing=installedSubtype(p);
        final Payload adding=existing==null?type:Policy.missingSolar(existing,type);
        if(existing==null) {
            // Replacing a destroyed array clears its inert superstructure.
            removePieces(tx,p);
            setType(tx,p,type);
        }
        if(adding.mirrors()) {
            addPiece(tx,p,MIRROR,"Stellar Mirror Beta",-30f,270f);
            addPiece(tx,p,MIRROR,"Stellar Mirror Gamma",0f,270f);
            addPiece(tx,p,MIRROR,"Stellar Mirror Delta",30f,270f);
        }
        if(adding.shades()) addPiece(tx,p,SHADE,"Stellar Shade Psi",180f,295f);
        if(existing!=null) {
            // Keep the condition object and existing pieces. Reapply under the new subtype.
            // Undo changes metadata BEFORE reapplying, so ownership and food restore correctly.
            final MemoryAPI mem=p.getMemoryWithoutUpdate();
            tx.step(()->{
                mem.set(JneSolarCondition.TYPE_KEY,Payload.MIXED.domain);
                m.reapplyConditions();
                if(installedSubtype(p)!=Payload.MIXED) throw new IllegalStateException("Mixed upgrade failed");
            },()->{
                mem.set(JneSolarCondition.TYPE_KEY,existing.domain);
                m.reapplyConditions();
            });
            return;
        }
        tx.step(()->{
            m.addCondition(Conditions.SOLAR_ARRAY);
            MarketConditionAPI condition=m.getCondition(Conditions.SOLAR_ARRAY);
            if(!(condition.getPlugin() instanceof JneSolarCondition))
                throw new IllegalStateException("Solar array plugin override not active");
            condition.setSurveyed(true);
            m.reapplyConditions();
        },()->{if(raw(m,Conditions.SOLAR_ARRAY))m.removeCondition(Conditions.SOLAR_ARRAY);m.reapplyConditions();});
    }
}
