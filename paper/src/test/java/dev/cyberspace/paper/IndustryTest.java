package dev.cyberspace.paper;
import java.nio.file.*;
import java.util.*;
import static dev.cyberspace.paper.ResidentEconomy.Material.*;
import static dev.cyberspace.paper.ResidentEconomy.Career.*;
public final class IndustryTest {
    static int checks;
    static void check(boolean ok){checks++;if(!ok)throw new AssertionError("check "+checks);}
    public static void main(String[] args)throws Exception{
        Path dir=Files.createTempDirectory("nd-industry"),file=dir.resolve("ledger");
        ResidentStore s=new ResidentStore(file);ResidentEconomy e=new ResidentEconomy(s);
        UUID a=UUID.randomUUID(),b=UUID.randomUUID();
        check(e.start(a)&&e.mechanicOffer(a,20,6000)&&e.reserveMechanic(a,20,6000));
        check(e.workshopStock()==2&&e.workshopComponents()==1&&e.workshopCash()==586&&e.workshopKits()==0);
        var job=e.mechanic(a);
        check(!e.reserveMechanic(b,20,6000)&&!e.completeMechanic(b,job,20,6080)&&!e.completeMechanic(a,job,20,6079));
        check(e.deliveryOffer(a,20)==0);
        ResidentEconomy loaded=new ResidentEconomy(new ResidentStore(file));
        check(loaded.mechanic(a).equals(job)&&loaded.completeMechanic(a,job,20,6080)&&!loaded.completeMechanic(a,job,20,6081));
        check(loaded.workshopKits()==1&&loaded.credits(a)==14&&loaded.intro(a)==2&&loaded.remaining(a,20)==2);
        check(loaded.claim(a)&&loaded.choose(a,MECHANIC)&&!loaded.mechanicOffer(a,20,6081));
        check(loaded.reserveRookKit(0)&&!loaded.reserveRookKit(0)&&loaded.rookCargo()&&loaded.deliverRookKit(0)&&!loaded.deliverRookKit(0)&&loaded.marketKits()==3&&loaded.workshopKits()==0&&loaded.treasury()==368);
        check(loaded.export(0)&&!loaded.export(0)&&loaded.marketKits()==1&&loaded.workshopCash()==600);
        check(loaded.reserveMechanic(a,20,30000));var next=loaded.mechanic(a);
        check(loaded.completeMechanic(a,next,20,30080)&&loaded.professionalXp(a)>0);
        check(loaded.workshopStock()==0&&loaded.workshopComponents()==0&&loaded.workshopKits()==1);
        Files.delete(file);Files.delete(dir);System.out.println("ND_PAPER_INDUSTRY_PASS checks="+checks);
    }
}
