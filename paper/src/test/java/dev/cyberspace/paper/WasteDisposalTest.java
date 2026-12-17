package dev.cyberspace.paper;
import java.nio.file.*;
import java.util.*;
public final class WasteDisposalTest{
    static int checks;
    static void check(boolean ok){if(!ok)throw new AssertionError("check "+(checks+1));checks++;}
    public static void main(String[] args)throws Exception{
        Path dir=Files.createTempDirectory("nd-disposal"),file=dir.resolve("ledger");
        ResidentStore s=new ResidentStore(file);ResidentEconomy e=new ResidentEconomy(s);WasteDisposal d=new WasteDisposal(s);
        UUID a=UUID.randomUUID(),b=UUID.randomUUID();
        check(s.transact(a,Map.of(),Map.of("scrap",65,"scrap_retail",2,"credits",40,"xp",30,"profession_xp",10,"wrench_owned",1,"stash_scrap",7),Map.of(),Map.of()));
        check(s.transact(b,Map.of(),Map.of("scrap",65),Map.of(),Map.of()));
        int slots=e.used(a),cash=e.treasury(),stock=e.stock(ResidentEconomy.Material.SCRAP);
        var q=d.quote(a,"scrap",true);
        check(q.amount()==64&&!d.settle(b,q)&&d.settle(a,q)&&!d.settle(a,q));
        check(e.used(a)==slots-1&&s.get(a,"scrap")==1&&s.get(a,"scrap_retail")==2&&s.get(b,"scrap")==65);
        check(e.credits(a)==40&&e.xp(a)==30&&e.professionalXp(a)==10&&e.treasury()==cash&&e.stock(ResidentEconomy.Material.SCRAP)==stock);
        check(d.quote(a,"wrench_owned",false)==null&&d.quote(a,"stash_scrap",false)==null&&d.quote(a,"credits",false)==null&&d.quote(a,"clean_water",false)==null);
        check(s.transact(a,Map.of(),Map.of("scrap",65),Map.of(),Map.of()));
        check(!d.settle(a,q)); // ABA: even if holdings return to the original amount, serial differs
        var stale=d.quote(a,"scrap_retail",false);
        check(s.transact(a,Map.of(),Map.of("scrap_retail",3),Map.of(),Map.of())&&!d.settle(a,stale));
        ResidentStore loaded=new ResidentStore(file);WasteDisposal restored=new WasteDisposal(loaded);
        check(!restored.settle(a,q)&&restored.settle(a,restored.quote(a,"scrap_retail",true))&&loaded.get(a,"scrap_retail")==0);
        check(loaded.get(a,"stash_scrap")==7&&loaded.get(a,"wrench_owned")==1);
        Files.delete(file);Files.delete(dir);System.out.println("ND_PAPER_DISPOSAL_PASS checks="+checks);
    }
}
