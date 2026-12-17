package dev.cyberspace.paper;
import java.io.IOException;
import java.util.*;
import java.util.function.Predicate;
/** Consensual exchange of actual carried resource lots. No NPC stock, extra XP,
 * tax, new currency or escrow. Offers are short-lived and never persist. */
final class MaterialExchange {
    static final int TTL=1200,MAX_INCOMING=8;
    record Quote(UUID seller,UUID buyer,String key,int quantity,int price,int sellerHeld,int buyerHeld,int sellerBalance,int buyerBalance,int buyerUsed){}
    record Offer(Quote quote,UUID token,int expires){}
    record Draft(UUID buyer,String key,int quantity,int price,int page){
        Draft{if(buyer==null||key==null||quantity<1||quantity>64||price<1||price>10000||page<0)throw new IllegalArgumentException("Trade draft");}
        Draft adjust(int quantityDelta,int priceDelta,int held){
            int limit=Math.max(1,Math.min(64,held));
            return new Draft(buyer,key,(int)Math.clamp((long)quantity+quantityDelta,1,limit),(int)Math.clamp((long)price+priceDelta,1,10000),page);
        }
        String view(){return "peerdraft:"+buyer+":"+key+":"+quantity+":"+price+":"+page;}
    }
    private final ResidentStore s;private final ResidentEconomy e;
    private final Map<UUID,Offer> offers=new HashMap<>();
    MaterialExchange(ResidentStore s,ResidentEconomy e){this.s=s;this.e=e;}
    Quote quote(UUID seller,UUID buyer,String key,int quantity,int price){
        synchronized(s){
            if(seller==null||buyer==null||seller.equals(buyer)||key==null||!Housing.resources().contains(key)||
                quantity<1||quantity>64||price<1||price>10000||e.intro(seller)!=ResidentEconomy.CLAIMED||e.intro(buyer)!=ResidentEconomy.CLAIMED)return null;
            int sh=s.get(seller,key),bh=s.get(buyer,key),sb=e.credits(seller),bb=e.credits(buyer),used=e.used(buyer);
            if(sh<quantity||bh>Integer.MAX_VALUE-quantity||sb>Integer.MAX_VALUE-price||bb<price||
                used-e.slots(bh)+e.slots(bh+quantity)>e.capacity(buyer))return null;
            return new Quote(seller,buyer,key,quantity,price,sh,bh,sb,bb,used);
        }
    }
    Offer offer(UUID seller,UUID buyer,String key,int quantity,int price,int tick){
        synchronized(s){
            if(tick<0||tick>Integer.MAX_VALUE-TTL)return null;
            Quote q=quote(seller,buyer,key,quantity,price);if(q==null)return null;
            offers.entrySet().removeIf(row->!validTime(row.getValue(),tick));
            if(offers.values().stream().filter(o->o.quote.buyer.equals(buyer)&&!o.quote.seller.equals(seller)).count()>=MAX_INCOMING)return null;
            Offer o=new Offer(q,UUID.randomUUID(),tick+TTL);offers.put(seller,o);return o;
        }
    }
    Offer offerExact(Quote expected,int tick){
        synchronized(s){
            if(expected==null||!expected.equals(quote(expected.seller,expected.buyer,expected.key,expected.quantity,expected.price)))return null;
            return offer(expected.seller,expected.buyer,expected.key,expected.quantity,expected.price,tick);
        }
    }
    private boolean validTime(Offer o,int tick){return tick>=o.expires-TTL&&tick<o.expires;}
    Offer outgoing(UUID seller,int tick){
        synchronized(s){Offer o=offers.get(seller);return o!=null&&validTime(o,tick)?o:null;}
    }
    List<Offer> incoming(UUID buyer,int tick){
        synchronized(s){return offers.values().stream().filter(o->o.quote.buyer.equals(buyer)&&validTime(o,tick))
            .sorted(Comparator.comparingInt(Offer::expires).thenComparing(o->o.quote.seller)).toList();}
    }
    boolean accept(UUID buyer,Offer expected,int tick)throws IOException{
        synchronized(s){
            if(expected==null||!expected.quote.buyer.equals(buyer)||!expected.equals(offers.get(expected.quote.seller))||!validTime(expected,tick))return false;
            Quote q=expected.quote;
            if(!q.equals(quote(q.seller,q.buyer,q.key,q.quantity,q.price))){offers.remove(q.seller);return false;}
            boolean done=s.transactPair(q.seller,Map.of(q.key,q.sellerHeld,"credits",q.sellerBalance),Map.of(q.key,q.sellerHeld-q.quantity,"credits",q.sellerBalance+q.price),
                q.buyer,Map.of(q.key,q.buyerHeld,"credits",q.buyerBalance),Map.of(q.key,q.buyerHeld+q.quantity,"credits",q.buyerBalance-q.price),Map.of(),Map.of());
            if(done){revoke(q.seller);revoke(q.buyer);}
            return done;
        }
    }
    boolean decline(UUID buyer,Offer expected){
        synchronized(s){return expected!=null&&expected.quote.buyer.equals(buyer)&&offers.remove(expected.quote.seller,expected);}
    }
    void cancelOutgoing(UUID seller){synchronized(s){offers.remove(seller);}}
    void revoke(UUID p){synchronized(s){offers.remove(p);offers.entrySet().removeIf(row->row.getValue().quote.buyer.equals(p));}}
    void expire(int tick,Predicate<UUID> present){
        synchronized(s){offers.entrySet().removeIf(row->!validTime(row.getValue(),tick)||!present.test(row.getKey())||!present.test(row.getValue().quote.buyer));}
    }
    void clear(){synchronized(s){offers.clear();}}
}
