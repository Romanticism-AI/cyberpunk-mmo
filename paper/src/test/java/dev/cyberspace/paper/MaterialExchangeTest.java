package dev.cyberspace.paper;
import java.nio.file.*;
import java.util.*;
public final class MaterialExchangeTest{
    static int checks;
    static void check(boolean ok){if(!ok)throw new AssertionError("check "+(checks+1));checks++;}
    static void resident(ResidentStore s,UUID p,Map<String,Integer> items)throws Exception{
        var next=new HashMap<>(items);next.put("intro",ResidentEconomy.CLAIMED);
        check(s.transact(p,Map.of(),next,Map.of(),Map.of()));
    }
    public static void main(String[] args)throws Exception{
        Path dir=Files.createTempDirectory("nd-peertrade"),file=dir.resolve("ledger");
        ResidentStore s=new ResidentStore(file);ResidentEconomy e=new ResidentEconomy(s);MaterialExchange m=new MaterialExchange(s,e);
        UUID a=UUID.randomUUID(),b=UUID.randomUUID(),c=UUID.randomUUID();
        resident(s,a,Map.of("scrap",20,"scrap_retail",3,"credits",5,"xp",50,"profession_xp",20));
        resident(s,b,Map.of("credits",200,"xp",10));
        resident(s,c,Map.of("credits",200));
        int cash=e.treasury(),stock=e.stock(ResidentEconomy.Material.SCRAP);
        check(m.quote(a,b,"credits",1,1)==null&&m.quote(a,a,"scrap",1,1)==null&&m.quote(a,b,"scrap",65,1)==null&&m.quote(a,b,"scrap",1,0)==null);
        check(m.quote(a,UUID.randomUUID(),"scrap",1,1)==null);
        var offer=m.offer(a,b,"scrap",5,30,1000);
        check(offer!=null&&m.incoming(b,1000).equals(List.of(offer))&&m.incoming(c,1000).isEmpty());
        check(!m.accept(c,offer,1001)&&m.accept(b,offer,1001)&&!m.accept(b,offer,1002));
        check(e.credits(a)==35&&e.credits(b)==170&&s.get(a,"scrap")==15&&s.get(b,"scrap")==5&&s.get(a,"scrap_retail")==3);
        check(e.xp(a)==50&&e.xp(b)==10&&e.professionalXp(a)==20&&e.treasury()==cash&&e.stock(ResidentEconomy.Material.SCRAP)==stock);
        var retail=m.offer(a,b,"scrap_retail",2,8,1100);
        check(retail!=null&&m.accept(b,retail,1101)&&s.get(b,"scrap")==5&&s.get(b,"scrap_retail")==2);
        var stale=m.offer(a,b,"scrap",2,12,1200);
        check(s.transact(a,Map.of(),Map.of("scrap",14),Map.of(),Map.of())&&!m.accept(b,stale,1201)&&m.outgoing(a,1201)==null);
        var first=m.offer(a,b,"scrap",1,6,1300);var second=m.offer(a,c,"scrap",1,6,1301);
        check(first!=null&&second!=null&&!m.accept(b,first,1302)&&!m.decline(b,second)&&m.decline(c,second)&&!m.accept(c,second,1303));
        var expired=m.offer(a,b,"scrap",1,6,1400);
        check(expired!=null&&!m.accept(b,expired,2600));
        var leave=m.offer(a,b,"scrap",1,6,2700);m.expire(2701,p->!p.equals(a));check(!m.accept(b,leave,2701));
        // No full inventory bypass, but merging an existing stack is legal.
        var full=new HashMap<String,Integer>();for(String k:Housing.resources())if(!k.equals("scrap")&&!k.equals("scrap_retail")&&full.size()<16)full.put(k,1);
        check(s.transact(b,Map.of(),full,Map.of(),Map.of())&&e.used(b)==18);
        check(m.quote(a,b,"scrap",1,6)!=null);
        String absent=Housing.resources().stream().filter(k->s.get(b,k)==0).findFirst().orElseThrow();
        check(s.transact(a,Map.of(),Map.of(absent,1),Map.of(),Map.of())&&m.quote(a,b,absent,1,6)==null);
        // Incoming spam is bounded per buyer; no ninth simultaneous seller.
        for(int i=0;i<MaterialExchange.MAX_INCOMING;i++){
            UUID seller=new UUID(3,i+1);resident(s,seller,Map.of("scrap",1));check(m.offer(seller,c,"scrap",1,1,3000)!=null);
        }
        check(m.offer(a,c,"scrap",1,1,3000)==null&&m.incoming(c,3000).size()==MaterialExchange.MAX_INCOMING);
        var draft=new MaterialExchange.Draft(b,"scrap",1,1,0);
        check(draft.adjust(-64,-1000,14).equals(draft));
        var increased=draft.adjust(64,100000,14);check(increased.quantity()==14&&increased.price()==10000&&increased.view().startsWith("peerdraft:"));
        var preview=m.quote(a,b,"scrap",1,6);
        check(preview!=null&&s.transact(a,Map.of(),Map.of("scrap",13),Map.of(),Map.of())&&m.offerExact(preview,3099)==null);
        var pending=m.offerExact(m.quote(a,b,"scrap",1,6),3100);check(pending!=null);
        ResidentStore loaded=new ResidentStore(file);MaterialExchange restored=new MaterialExchange(loaded,new ResidentEconomy(loaded));
        check(!restored.accept(b,pending,3101)&&loaded.get(a,"credits")==43&&loaded.get(b,"credits")==162);
        Files.delete(file);Files.delete(dir);System.out.println("ND_PAPER_MATERIAL_EXCHANGE_PASS checks="+checks);
    }
}
