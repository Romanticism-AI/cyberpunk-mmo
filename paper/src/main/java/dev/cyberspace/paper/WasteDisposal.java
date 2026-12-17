package dev.cyberspace.paper;
import java.io.IOException;
import java.util.*;
/** Voluntary disposal is a terminal material sink, not a sale or cleanup contract.
 * Exact lots only; no equipped gear, cargo, rewards or physical item entities. */
final class WasteDisposal {
    record Quote(UUID owner,String key,int amount,int held,int serial){}
    private final ResidentStore s;
    WasteDisposal(ResidentStore s){this.s=s;}
    Quote quote(UUID p,String key,boolean stack){
        synchronized(s){
            if(key==null||!Housing.resources().contains(key))return null;
            int held=s.get(p,key),serial=s.get(p,"disposal_serial");
            if(held<=0||serial==Integer.MAX_VALUE)return null;
            return new Quote(p,key,stack?Math.min(64,held):1,held,serial);
        }
    }
    boolean settle(UUID p,Quote q)throws IOException{
        synchronized(s){
            if(q==null||!p.equals(q.owner())||q.amount()<=0||q.amount()>64)return false;
            Quote current=quote(p,q.key(),q.amount()>1);
            if(!q.equals(current))return false;
            return s.transact(p,Map.of(q.key(),q.held(),"disposal_serial",q.serial()),
                Map.of(q.key(),q.held()-q.amount(),"disposal_serial",q.serial()+1),Map.of(),Map.of());
        }
    }
}
