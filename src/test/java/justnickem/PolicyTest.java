package justnickem;
import justnickem.Policy.Payload;
public class PolicyTest {
    static int checks;
    static void check(boolean b,String message){checks++; if(!b)throw new AssertionError(message);}
    public static void main(String[] args) {
        for(String scope:new String[]{"all","neutral_or_player","player_only",null,"invalid"}) {
            check(Policy.deploymentAllowed(scope,true,false),"player always allowed");
            check(Policy.deploymentAllowed(scope,false,true)==("all".equals(scope)||"neutral_or_player".equals(scope)),"neutral scope "+scope);
            check(Policy.deploymentAllowed(scope,false,false)=="all".equals(scope),"third-party scope "+scope);
        }
        for(Payload p:Payload.values()) {
            if(p.solar()) continue;
            check(Policy.domain(p.domain)==p,"domain");
            check(Policy.makeshift(p.makeshift)==p,"makeshift");
            check(Policy.domain(p.makeshift)==null,"not Domain");
            check(Policy.canRecover(p,false,false,true),"abandoned");
            check(!Policy.canRecover(p,true,false,true),"inhabited");
            check(!Policy.canRecover(p,false,true,true),"protected");
            check(!Policy.canRecover(p,false,false,false),"stale");
            check(Policy.canDeploy(p,p,false,true),"matching destination");
            check(!Policy.canDeploy(p,p,true,true),"protected destination");
            check(!Policy.canDeploy(p,p,false,false),"stale destination");
            check(!Policy.canDeploy(p,null,false,true),"missing payload");
            for(Payload q:Payload.values()) if(p!=q)check(!Policy.canDeploy(p,q,false,true),"wrong type");
        }
        check(Policy.domain("stable_location")==null,"empty location");
        check(Policy.domain("stellar_mirror")==null,"solar out of scope");
        check(!Policy.eligible(779.99f,780,false,false,false,false),"below");
        check(Policy.eligible(780,780,false,false,false,false),"exact");
        check(Policy.eligible(2000,780,false,false,false,false),"above");
        check(!Policy.eligible(900,780,true,false,false,false),"flagship");
        check(!Policy.eligible(900,780,false,true,false,false),"officer");
        check(!Policy.eligible(900,780,false,false,true,false),"special hull");
        check(!Policy.eligible(900,780,false,false,false,true),"already loaded");
        check(!Policy.eligible(Float.NaN,780,false,false,false,false),"invalid cargo");
        for(Payload p:Payload.values()) {
            int required=Policy.requiredCapacity(p,780,2000);
            check(required==(p.solar()?2000:780),"payload-specific capacity");
            check(Policy.eligible(2000,required,false,false,false,false),"pristine Atlas");
            check(Policy.eligible(1500,required,false,false,false,false)==!p.solar(),"compromised Atlas");
            check(!Policy.eligible(required-0.01f,required,false,false,false,false),"just below threshold");
            check(Policy.eligible(required,required,false,false,false,false),"exact payload threshold");
        }
        for(Payload p:Payload.values()) check(Policy.payloadHullMultiplier(p.marker)==(p.solar()?0.5f:0.8f),"payload hull multiplier");
        check(Policy.payloadHullMultiplier("unknown")==1f,"unknown marker no hull penalty");
        for(Payload p:Payload.values()) {
            check(Policy.destroyedMarker(p).equals(p.solar()?Policy.DESTROYED_SOLAR:Policy.DESTROYED_INFRA),"destroyed subtype");
            check(Policy.payloadHullMultiplier(Policy.destroyedMarker(p))==Policy.payloadHullMultiplier(p.marker),"same structural penalty");
        }
        check(Policy.losesPayload(true,0.99f,0f),"destroyed always loses cargo");
        check(Policy.losesPayload(false,0.649f,0.65f),"disabled below boundary");
        check(!Policy.losesPayload(false,0.65f,0.65f),"disabled at boundary");
        check(!Policy.losesPayload(false,0f,0f),"disabled zero chance");
        check(Policy.losesPayload(false,0.999f,1f),"disabled certain");
        for(Payload first:new Payload[]{Payload.MIRROR,Payload.SHADE,Payload.MIXED}) {
            check(Policy.foodBonus(first)==(first==Payload.MIXED?2:1),"food subtype");
            for(Payload carried:Payload.values()) {
                Payload missing=Policy.missingSolar(first,carried);
                boolean expected=carried.solar() && (carried.mirrors()&&!first.mirrors() || carried.shades()&&!first.shades());
                check((missing!=null)==expected,"missing component");
                check(Policy.canCompleteSolar(first,carried,false,false,true)==expected,"food-only upgrade");
                check(!Policy.canCompleteSolar(first,carried,false,false,false),"no upgrade benefit");
            }
        }
        check(Policy.solarType(false,false)==null,"no pieces");
        check(Policy.solarType(true,false)==Payload.MIRROR,"mirror subtype");
        check(Policy.solarType(false,true)==Payload.SHADE,"shade subtype");
        check(Policy.solarType(true,true)==Payload.MIXED,"mixed subtype");
        for(Payload p:Payload.values()) if(p.solar()) {
            check(Policy.canRecoverSolar(p,true,false,false,true),"operational array");
            check(!Policy.canRecoverSolar(p,false,false,false,true),"destroyed array");
            check(!Policy.canRecoverSolar(p,true,true,false,true),"inhabited array");
            check(!Policy.canRecoverSolar(p,true,false,true,true),"protected array");
            check(!Policy.canRecoverSolar(p,true,false,false,false),"stale array");
            for(int mask=0;mask<8;mask++) {
                boolean hot=(mask&1)!=0,light=(mask&2)!=0,food=(mask&4)!=0;
                boolean expected=food || (p!=Payload.MIRROR && hot) || (p!=Payload.SHADE && light);
                check(Policy.canDeploySolar(p,false,hot,light,food)==expected,"benefit matrix "+p+" "+mask);
                check(!Policy.canDeploySolar(p,true,hot,light,food),"existing array");
            }
            check(Policy.suppresses(p,"hot")== (p!=Payload.MIRROR),"heat effect");
            check(Policy.suppresses(p,"poor_light")== (p!=Payload.SHADE),"light effect");
            for(String other:new String[]{"cold","very_hot","very_cold","darkness","high_gravity","farmland_rich"})
                check(!Policy.suppresses(p,other),"unrelated condition "+other);
            check(!Policy.canDeploy(p,p,false,true),"solar cannot upgrade objective");
        }
        check(!Policy.canRecoverSolar(null,true,false,false,true),"condition without pieces");
        int[] state={1,0,1,0}; // original, loaded, ship, destination
        Policy.Transaction tx=new Policy.Transaction();
        tx.step(()->state[1]++,()->state[1]--);
        tx.step(()->state[0]--,()->state[0]++);
        tx.commit();
        check(state[0]+state[1]+state[3]==1,"recovery conservation");
        tx=new Policy.Transaction();
        try {
            tx.step(()->state[3]++,()->state[3]--);
            tx.step(()->{state[2]--;throw new IllegalStateException("simulated failure");},()->state[2]++);
        }catch(IllegalStateException ex){tx.rollback();}
        check(state[0]==0&&state[1]==1&&state[2]==1&&state[3]==0,"failed deployment rollback");
        tx=new Policy.Transaction();
        tx.step(()->state[3]++,()->state[3]--);
        tx.step(()->state[2]--,()->state[2]++);
        tx.step(()->state[1]--,()->state[1]++);
        tx.commit();
        check(state[0]+state[1]+state[3]==1&&state[2]==0,"deployment conservation and sacrifice");
        tx.rollback(); check(state[3]==1,"committed transactions cannot undo");
        System.out.println("PASS: "+checks+" policy/transaction checks");
    }
}
