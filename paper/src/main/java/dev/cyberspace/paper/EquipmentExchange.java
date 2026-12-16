package dev.cyberspace.paper;
import java.io.IOException;
import java.util.*;
import java.util.function.Predicate;
import dev.cyberspace.core.CombatRules.Weapon;

/** Two-resident consensual exchange. Exact quote, transient token and atomic ownership/payment. */
public final class EquipmentExchange {
    public record Quote(UUID seller,UUID buyer,Weapon weapon,int price,int sellerBalance,int buyerBalance,int buyerUsed,int tier,int rawTier,int rawModule,int rawFinish){}
    public record Offer(Quote quote,UUID token,int expires){}
    private final ResidentStore s;private final ResidentEconomy e;private final StreetEquipment gear;
    private final Map<UUID,Offer> offers=new HashMap<>();
    public EquipmentExchange(ResidentStore s,ResidentEconomy e,StreetEquipment gear){this.s=s;this.e=e;this.gear=gear;}
    public Quote quote(UUID seller,UUID buyer,Weapon w,int price){
        synchronized(s){
            if(seller==null||buyer==null||seller.equals(buyer)||w==null||price<1||price>10000||!gear.owns(seller,w)||gear.owns(buyer,w)||
                gear.equipped(seller)==w||gear.storedMagazine(seller,w)!=0||!gear.mayReceive(buyer,w,gear.tier(seller,w))||e.intro(seller)!=ResidentEconomy.CLAIMED||
                gear.order(buyer)!=null&&gear.order(buyer).weapon()==w)return null;
            int a=e.credits(seller),b=e.credits(buyer),used=e.used(buyer);
            if(a>Integer.MAX_VALUE-price||b<price||used>=e.capacity(buyer))return null;
            return new Quote(seller,buyer,w,price,a,b,used,gear.tier(seller,w),s.get(seller,EquipmentTuning.tierKey(w)),s.get(seller,EquipmentTuning.moduleKey(w)),s.get(seller,StreetEquipment.finishKey(w)));
        }
    }
    public Offer offer(UUID seller,UUID buyer,Weapon w,int price,int tick){
        if(tick<0||tick>Integer.MAX_VALUE-600)return null;
        Quote q=quote(seller,buyer,w,price);if(q==null)return null;
        Offer o=new Offer(q,UUID.randomUUID(),tick+600);offers.put(seller,o);return o;
    }
    public boolean accept(UUID buyer,UUID seller,UUID token,int tick)throws IOException{
        synchronized(s){
            Offer o=offers.get(seller);
            if(o==null||!o.quote.buyer.equals(buyer)||!o.token.equals(token)||tick<o.expires-600||tick>=o.expires)return false;
            Quote q=o.quote;
            if(!q.equals(quote(seller,buyer,q.weapon,q.price))){offers.remove(seller);return false;}
            String k=StreetEquipment.key(q.weapon);
            String tier=EquipmentTuning.tierKey(q.weapon),module=EquipmentTuning.moduleKey(q.weapon),finish=StreetEquipment.finishKey(q.weapon);
            boolean ok=s.transactPair(seller,Map.of(k,1,"credits",q.sellerBalance,tier,q.rawTier,module,q.rawModule,finish,q.rawFinish),Map.of(k,0,"credits",q.sellerBalance+q.price,tier,0,module,0,finish,0),
                buyer,Map.of(k,0,"credits",q.buyerBalance,tier,s.get(buyer,tier),module,s.get(buyer,module),finish,s.get(buyer,finish)),Map.of(k,1,"credits",q.buyerBalance-q.price,tier,q.rawTier,module,q.rawModule,finish,q.rawFinish),Map.of(),Map.of());
            if(ok){revoke(seller);revoke(buyer);}
            return ok;
        }
    }
    public void revoke(UUID resident){offers.remove(resident);offers.entrySet().removeIf(row->row.getValue().quote.buyer.equals(resident));}
    public void expire(int tick,Predicate<UUID> present){offers.entrySet().removeIf(row->tick>=row.getValue().expires||tick<row.getValue().expires-600||!present.test(row.getKey())||!present.test(row.getValue().quote.buyer));}
    public void clear(){offers.clear();}
}
