package dev.cyberspace.paper;
import java.nio.file.*;
import java.util.*;
/** Deliberate funded fixture: conservation, account/site binding, stale quotes,
 * full bags, stock protection and a reload, with real purchase/consumption. */
public final class PortableRationTest{
    static int checks;
    static void check(boolean ok){if(!ok)throw new AssertionError("check "+(checks+1));checks++;}
    public static void main(String[] args)throws Exception{
        Path dir=Files.createTempDirectory("nd-portable-ration"),file=dir.resolve("ledger");
        ResidentStore s=new ResidentStore(file);ResidentEconomy e=new ResidentEconomy(s);Canteen c=new Canteen(s,e);
        UUID a=new UUID(1,1),b=new UUID(1,2),full=new UUID(1,3);
        check(s.transact(a,Map.of(),Map.of("credits",30,"intro",3),Map.of(),Map.of("night_rations",3)));
        check(s.transact(b,Map.of(),Map.of("credits",30,"intro",3),Map.of(),Map.of()));
        check(c.packedQuote(a,5999,false)==null&&c.packedQuote(a,18000,false)==null&&c.packedQuote(a,17999,true)==null&&c.packedQuote(a,23000,true)==null);
        var q=c.packedQuote(a,6000,false);check(q!=null&&!c.pack(b,q,6000,false)&&!c.pack(a,q,18000,true)&&!c.pack(a,q,30000,false));
        check(c.pack(a,q,6000,false)&&!c.pack(a,q,6001,false)&&c.rations()==19&&c.cash()==106&&e.credits(a)==24&&s.get(a,Canteen.PACKED_KEY)==1);
        check(c.pack(a,c.packedQuote(a,7000,false),7000,false)&&c.packedQuote(a,7001,false)==null&&e.used(a)==1&&c.rations()==18);
        check(!c.eatPacked(a)&&s.get(a,Canteen.PACKED_KEY)==2);
        // At full sprint two minutes cost two food points, not three.
        c.advance(a,60,60);c.advance(a,60,60);check(c.needs(a).hunger()==18&&c.needs(a).thirst()==12);
        c.advance(a,60,60);c.advance(a,60,60);check(c.needs(a).hunger()==16);
        int cash=c.cash(),balance=e.credits(a),xp=e.xp(a),thirst=c.needs(a).thirst();
        s=new ResidentStore(file);e=new ResidentEconomy(s);c=new Canteen(s,e);
        check(c.eatPacked(a)&&!c.eatPacked(a)&&c.needs(a).hunger()==20&&c.needs(a).thirst()==thirst&&s.get(a,Canteen.PACKED_KEY)==1);
        check(c.cash()==cash&&e.credits(a)==balance&&e.xp(a)==xp);
        var night=c.packedQuote(b,18000,true);
        check(night!=null&&c.pack(b,night,18000,true)&&c.nightRations()==2&&c.rations()==18&&c.packedQuote(b,18001,true)==null);
        c.advance(b,60,60);check(c.consumeNight(b,c.nightQuote(b,Canteen.Purchase.RATION,18001),18001)&&c.nightRations()==1);
        // Pack is compatible with generic resource transfers, and only one unit moves.
        MaterialExchange trade=new MaterialExchange(s,e);var offer=trade.offer(b,a,Canteen.PACKED_KEY,1,6,18100);
        check(offer!=null&&trade.accept(a,offer,18101)&&s.get(a,Canteen.PACKED_KEY)==2&&s.get(b,Canteen.PACKED_KEY)==0);
        Map<String,Integer> items=new HashMap<>(Map.of("credits",30));
        for(String key:ResidentEconomy.EXTRA)if(!key.equals(Canteen.PACKED_KEY)&&items.size()<10)items.put(key,1);
        check(s.transact(full,Map.of(),items,Map.of(),Map.of())&&e.used(full)==9&&c.packedQuote(full,6000,false)==null);
        check(MaterialArt.model(Canteen.PACKED_KEY)==727065&&Housing.resources().contains(Canteen.PACKED_KEY));
        Files.delete(file);Files.delete(dir);System.out.println("ND_PAPER_PORTABLE_RATION_PASS checks="+checks);
    }
}
