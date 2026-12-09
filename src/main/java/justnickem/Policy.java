package justnickem;
public final class Policy {
    private Policy() {}
    public enum Payload {
        RELAY("comm_relay","Comm Relay"), SENSOR("sensor_array","Sensor Array"), NAV("nav_buoy","Nav Buoy");
        public final String domain, makeshift, marker, label;
        Payload(String domain,String label) {
            this.domain=domain; this.makeshift=domain+"_makeshift"; this.marker="jne_payload_"+domain; this.label=label;
        }
    }
    public static Payload domain(String type) { for(Payload p:Payload.values()) if(p.domain.equals(type)) return p; return null; }
    public static Payload makeshift(String type) { for(Payload p:Payload.values()) if(p.makeshift.equals(type)) return p; return null; }
    public static boolean canRecover(Payload p, boolean inhabited, boolean protectedTarget, boolean live) {
        return p!=null && !inhabited && !protectedTarget && live;
    }
    public static boolean canDeploy(Payload expected, Payload carried, boolean protectedTarget, boolean live) {
        return expected!=null && expected==carried && !protectedTarget && live;
    }
    public static boolean eligible(float cargo, int required, boolean flagship, boolean officer, boolean special, boolean loaded) {
        return required>0 && cargo>=required && !flagship && !officer && !special && !loaded;
    }
    public interface Step { void run(); }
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
