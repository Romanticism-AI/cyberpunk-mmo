package dev.cyberspace.paper;
import java.nio.file.*;
import java.util.*;
import static dev.cyberspace.paper.ResidentEconomy.Material.SCRAP;
import static dev.cyberspace.paper.ResidentEconomy.Career.*;
public final class OnboardingTest{
    static int checks;
    static void check(boolean ok){if(!ok)throw new AssertionError("check "+(checks+1));checks++;}
    public static void main(String[] args)throws Exception{
        Path dir=Files.createTempDirectory("nd-onboarding"),file=dir.resolve("ledger");
        ResidentStore s=new ResidentStore(file);DistrictClock clock=new DistrictClock(s);
        clock.startAtOpening();check(clock.hour()==6&&clock.day()==0&&new DistrictClock(new ResidentStore(file)).hour()==6);
        ResidentEconomy e=new ResidentEconomy(s);UUID a=UUID.randomUUID(),b=UUID.randomUUID();
        check(Onboarding.next(e,a,1,6).destination()==DistrictWayfinding.Destination.MARA);
        check(e.start(a)&&Onboarding.next(e,a,1,6).destination()==DistrictWayfinding.Destination.STARTER_SALVAGE);
        check(e.recover(a,SCRAP,"starter",1000,0,1)>=2&&Onboarding.next(e,a,1,6).destination()==DistrictWayfinding.Destination.MARA);
        check(s.transact(a,Map.of(),Map.of(),Map.of(),Map.of("market_scrap",28,"cargo_reserved",2)));
        int credits=e.credits(a),cash=e.treasury(),held=e.count(a,SCRAP,false);
        check(e.favor(a,1)&&!e.favor(a,1)&&e.count(a,SCRAP,false)==held-2&&e.stock(SCRAP)==28&&s.global("welcome_repair")==2&&e.credits(a)==credits&&e.treasury()==cash);
        // Nine genuinely occupied slots must not prevent claiming extra capacity.
        Map<String,Integer> full=new HashMap<>();for(String k:ResidentEconomy.EXTRA.subList(0,9))full.put(k,1);
        full.put("scrap",0);check(s.transact(a,Map.of(),full,Map.of(),Map.of())&&e.used(a)==9);
        check(e.claim(a)&&!e.claim(a)&&e.capacity(a)==18&&e.used(a)==9);
        check(e.choose(a,RECOVERY)&&!e.choose(a,COOK)&&Onboarding.next(e,a,1,6).destination()==DistrictWayfinding.Destination.STARTER_SALVAGE);
        check(e.start(b)&&e.recover(b,SCRAP,"other",1000,0,1)>=2);
        check(s.transact(b,Map.of(),Map.of(),Map.of(),Map.of("market_scrap",27)));
        check(e.favor(b,1)&&e.stock(SCRAP)==27&&s.global("welcome_repair")==4);
        check(e.claim(b)&&e.choose(b,CHEMIST)&&Onboarding.next(e,b,1,6).destination()==DistrictWayfinding.Destination.LAB);
        for(var career:ResidentEconomy.Career.values())check(!Onboarding.description(career).isBlank()&&Onboarding.destination(career)!=null);
        boolean denied=false;try{new DistrictClock(s).startAtOpening();}catch(java.io.IOException ex){denied=true;}check(denied);
        ResidentStore saved=new ResidentStore(file);check(saved.global("welcome_repair")==4&&new ResidentEconomy(saved).career(a)==RECOVERY);
        Files.delete(file);Files.delete(dir);System.out.println("ND_PAPER_ONBOARDING_PASS checks="+checks);
    }
}
