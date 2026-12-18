package dev.cyberspace.paper;
import java.nio.file.*;
import java.util.*;
import static dev.cyberspace.paper.ResidentEconomy.Career.*;
/** Separate shared plot ownership and independently quoted real recipes. */
public final class FosaCooperativeTest{
 static int checks;
 static void check(boolean ok){if(!ok)throw new AssertionError("check "+(checks+1));checks++;}
 public static void main(String[] args)throws Exception{
    Path dir=Files.createTempDirectory("nd-fosa-grow"),file=dir.resolve("ledger");
    ResidentStore s=new ResidentStore(file);ResidentEconomy e=new ResidentEconomy(s);UtilityService u=new UtilityService(s,e);Canteen c=new Canteen(s,e);
    UUID cook=new UUID(1,1),grower=new UUID(1,2),trader=new UUID(1,3);
    check(s.transact(cook,Map.of(),Map.of("intro",3,"credits",30,"rat_body",8,"beet1",4),Map.of(),Map.of())&&e.choose(cook,COOK));
    check(s.transact(grower,Map.of(),Map.of("intro",3,"seed",2,"clean_water",2),Map.of(),Map.of())&&e.choose(grower,CHEMIST));
    check(s.transact(trader,Map.of(),Map.of("intro",3,"seed",2,"clean_water",2),Map.of(),Map.of())&&e.choose(trader,TRADER));
    check(UtilityService.annex(4)&&!UtilityService.secure(4)&&!u.authorized(trader,4)&&!u.plant(trader,4,6000,false,99));
    check(u.plant(grower,4,6000,false,99)&&u.plant(grower,5,6000,false,99)&&!u.plant(grower,4,6001,false,99));
    var plot=u.plot(4);check(plot!=null&&u.owns(grower,4,plot)&&!u.harvest(cook,4,plot,plot.ready(),20)&&!u.harvest(grower,4,plot,plot.ready()-1,20)&&!u.raid(4,plot.ready()));
    check(u.harvest(grower,4,plot,plot.ready(),20)&&!u.harvest(grower,4,plot,plot.ready(),20)&&s.get(grower,"seed")==1);
    check(u.plot(5)!=null&&u.plot(0)==null&&u.plot(2)==null);
    check(c.annexQuote(cook,5999)==null&&c.annexQuote(cook,18000)==null&&c.annexQuote(trader,7000)==null);
    int initial=c.rations(),cash=c.cash(),xp=e.xp(cook),jobs=e.completedJobs(cook);
    var annex=c.annexMixedQuote(cook,7000);
    var main=c.mixedQuote(cook,7000,false);
    check(annex!=null&&main!=null&&annex.annex()&&!main.annex()&&!c.preparePrivate(cook,annex,7000,false)&&!c.prepareAnnex(cook,main,7000));
    check(c.prepareAnnex(cook,annex,7000)&&!c.prepareAnnex(cook,annex,7001)&&c.annexQuote(cook,7599)==null);
    check(e.credits(cook)==28&&s.get(cook,"rat_body")==6&&s.get(cook,"beet1")==2&&s.get(cook,Canteen.PACKED_KEY)==4&&c.cash()==cash+2&&c.rations()==initial);
    // Another real station may be used by another cook (or this one after
    // travelling); the domain tracks location identity, runtime checks reach.
    var central=c.privateQuote(cook,7000,false);
    check(central!=null&&c.preparePrivate(cook,central,7000,false)&&c.rations()==initial);
    s=new ResidentStore(file);e=new ResidentEconomy(s);u=new UtilityService(s,e);c=new Canteen(s,e);
    check(c.annexQuote(cook,7599)==null&&c.annexQuote(cook,7600)!=null&&u.plot(5)!=null&&e.xp(cook)==xp&&e.completedJobs(cook)==jobs&&c.cash()==cash+4);
    check(u.harvest(grower,5,u.plot(5),u.plot(5).ready(),20)&&s.get(grower,"seed")==2);
    Files.delete(file);Files.delete(dir);System.out.println("ND_PAPER_FOSA_COOPERATIVE_PASS checks="+checks);
 }
}
