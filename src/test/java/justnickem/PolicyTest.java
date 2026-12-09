package justnickem;
import justnickem.Policy.Payload;
public class PolicyTest {
    static int checks;
    static void check(boolean b,String message){checks++; if(!b)throw new AssertionError(message);}
    public static void main(String[] args) {
        for(Payload p:Payload.values()) {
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
        check(!Policy.eligible(799.99f,800,false,false,false,false),"below");
        check(Policy.eligible(800,800,false,false,false,false),"exact");
        check(Policy.eligible(2000,800,false,false,false,false),"above");
        check(!Policy.eligible(900,800,true,false,false,false),"flagship");
        check(!Policy.eligible(900,800,false,true,false,false),"officer");
        check(!Policy.eligible(900,800,false,false,true,false),"special hull");
        check(!Policy.eligible(900,800,false,false,false,true),"already loaded");
        check(!Policy.eligible(Float.NaN,800,false,false,false,false),"invalid cargo");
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
