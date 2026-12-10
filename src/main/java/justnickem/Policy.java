package justnickem;
/** Pure, game-independent rules. Keep this layer free of Starsector and LunaLib APIs so
 * policy tests can run without proprietary game binaries. */
public final class Policy {
    private Policy() {}
    public enum Payload {
        RELAY("comm_relay","Comm Relay"), SENSOR("sensor_array","Sensor Array"), NAV("nav_buoy","Nav Buoy"),
        MIRROR("mirror_array","Mirror Array"), SHADE("shade_array","Shade Array"), MIXED("mixed_array","Mixed Solar Array");
        public final String domain, makeshift, marker, label;
        public boolean solar() { return this==MIRROR || this==SHADE || this==MIXED; }
        public boolean mirrors() { return this==MIRROR || this==MIXED; }
        public boolean shades() { return this==SHADE || this==MIXED; }
        Payload(String domain,String label) {
            this.domain=domain; this.makeshift=domain+"_makeshift"; this.marker="jne_payload_"+domain; this.label=label;
        }
    }
    public static Payload domain(String type) { for(Payload p:Payload.values()) if(!p.solar() && p.domain.equals(type)) return p; return null; }
    public static Payload makeshift(String type) { for(Payload p:Payload.values()) if(!p.solar() && p.makeshift.equals(type)) return p; return null; }
    public static boolean canRecover(Payload p, boolean inhabited, boolean protectedTarget, boolean live) {
        return p!=null && !p.solar() && !inhabited && !protectedTarget && live;
    }
    /** Deployment scope does not relax ordinary target or payload restrictions.
     * Unknown and missing values use the restrictive default. */
    public static boolean deploymentAllowed(String scope,boolean playerControlled,boolean neutral) {
        if(scope!=null && "all".equalsIgnoreCase(scope.trim())) return true;
        if(playerControlled) return true;
        return scope!=null && "neutral_or_player".equalsIgnoreCase(scope.trim()) && neutral;
    }
    public static boolean canDeploy(Payload expected, Payload carried, boolean protectedTarget, boolean live) {
        return expected!=null && !expected.solar() && expected==carried && !protectedTarget && live;
    }
    public static Payload solarType(boolean mirrors, boolean shades) {
        return mirrors ? (shades ? Payload.MIXED : Payload.MIRROR) : (shades ? Payload.SHADE : null);
    }
    public static boolean canRecoverSolar(Payload p, boolean operational, boolean inhabited, boolean protectedTarget, boolean live) {
        return p!=null && p.solar() && operational && !inhabited && !protectedTarget && live;
    }
    public static boolean canDeploySolar(Payload p, boolean existing, boolean hot, boolean poorLight, boolean agriculture) {
        return p!=null && p.solar() && !existing && (agriculture || p.shades() && hot || p.mirrors() && poorLight);
    }
    public static final String DESTROYED_INFRA="jne_destroyed_infrastructure";
    public static final String DESTROYED_SOLAR="jne_destroyed_solar";
    public static boolean destroyedMarker(String id) { return DESTROYED_INFRA.equals(id)||DESTROYED_SOLAR.equals(id); }
    public static String destroyedMarker(Payload p) { return p.solar()?DESTROYED_SOLAR:DESTROYED_INFRA; }
    public static boolean losesPayload(boolean destroyed,float roll,float disabledProbability) {
        return destroyed || roll<Math.max(0f,Math.min(1f,disabledProbability));
    }
    public static float payloadHullMultiplier(String marker) {
        if(DESTROYED_INFRA.equals(marker)) return 0.8f;
        if(DESTROYED_SOLAR.equals(marker)) return 0.5f;
        for(Payload p:Payload.values()) if(p.marker.equals(marker)) return p.solar()?0.5f:0.8f;
        return 1f;
    }
    public static int foodBonus(Payload p) { return p==null || !p.solar()?0:p==Payload.MIXED?2:1; }
    public static Payload missingSolar(Payload existing,Payload carried) {
        if(existing==null || !existing.solar() || carried==null || !carried.solar()) return null;
        return solarType(carried.mirrors()&&!existing.mirrors(),carried.shades()&&!existing.shades());
    }
    public static boolean canCompleteSolar(Payload existing,Payload carried,boolean hot,boolean light,boolean agriculture) {
        Payload missing=missingSolar(existing,carried);
        return missing!=null && (agriculture || missing.shades()&&hot || missing.mirrors()&&light);
    }
    public static boolean suppresses(Payload p, String id) {
        return p!=null && p.solar() && (p.shades() && "hot".equals(id) || p.mirrors() && "poor_light".equals(id));
    }
    public static int requiredCapacity(Payload payload,int infrastructure,int solar) {
        return payload==null?0:payload.solar()?solar:infrastructure;
    }
    public static boolean eligible(float cargo, int required, boolean flagship, boolean officer, boolean special, boolean loaded) {
        return required>0 && cargo>=required && !flagship && !officer && !special && !loaded;
    }
    public interface Step { void run(); }
    /** Compensation, not an engine/database transaction. Register undo before each step
     * because the engine can throw after partially mutating state. Undo in reverse order;
     * continue trying remaining steps even if a compensation fails. */
    public static final class Transaction {
        private final java.util.List<Step> undo=new java.util.ArrayList<Step>();
        public void step(Step action, Step rollback) { undo.add(rollback); action.run(); }
        public void commit() { undo.clear(); }
        public void rollback() {
            RuntimeException failure=null;
            for(int i=undo.size()-1;i>=0;i--) try { undo.get(i).run(); }
            catch(RuntimeException e) { if(failure==null) failure=e; else failure.addSuppressed(e); }
            undo.clear();
            if(failure!=null) throw failure;
        }
    }
}
