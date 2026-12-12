package dev.cyberspace.paper;
import java.nio.file.*;
import java.util.*;
public final class ResidentStoreTest {
    public static void main(String[] args)throws Exception{
        Path dir=Files.createTempDirectory("nd-paper-test");Path file=dir.resolve("ledger");
        UUID a=UUID.randomUUID(),b=UUID.randomUUID();
        ResidentStore s=new ResidentStore(file);
        check(s.recover(a,"0",1000,90,2,9,0));
        check(!s.recover(b,"0",1001,90,2,9,0));
        check(s.recover(b,"0",1090,90,2,9,0));
        check(s.get(a,"scrap")==2&&s.get(b,"scrap")==2);
        check(s.transact(a,Map.of("scrap",2,"welcome",0),Map.of("scrap",0,"welcome",1),Map.of("market_scrap",0),Map.of("market_scrap",2)));
        check(!s.transact(a,Map.of("welcome",0),Map.of("welcome",1),Map.of(),Map.of()));
        check(!s.recover(a,"1",1200,90,10,9,0));
        ResidentStore loaded=new ResidentStore(file);
        check(loaded.get(a,"welcome")==1&&loaded.get(b,"scrap")==2&&loaded.global("market_scrap")==2);
        check(!loaded.recover(a,"0",1100,90,1,9,0));
        check(loaded.recover(a,"0",1180,90,1,9,0));
        Files.delete(file);Files.delete(dir);
        System.out.println("ND_PAPER_LEDGER_PASS checks=10");
    }
    static void check(boolean ok){if(!ok)throw new AssertionError();}
}
